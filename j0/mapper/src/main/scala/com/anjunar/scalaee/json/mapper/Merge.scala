package com.anjunar.scalaee.json.mapper

import scala.collection.immutable.{VectorBuilder, VectorMap}
import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, ObjectAccess, ObjectState, ReferenceRequest, Resolution}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.{Arguments, ObjectDescriptor}
import com.anjunar.scalaee.validation.{Change, ChangeScope, Validator}

/** The input rules of 9.2: `lenient` ignores and notes, `strict` reports. */
final class InputRules private (val strict: Boolean):
  override def toString: String = if strict then "strict" else "lenient"
object InputRules:
  val lenient: InputRules = new InputRules(false)
  val strict: InputRules  = new InputRules(true)

final case class MergeOptions(rules: InputRules = InputRules.lenient, target: ObjectState = ObjectState.Existing, groups: Seq[Class[?]] = Nil)
object MergeOptions:
  val default: MergeOptions = MergeOptions()

/** One planned write (9.7): per object and logical property, the value phase 1 saw and the value planned. */
final class PlannedChange private[mapper] (val owner: AnyRef, val ownerPath: Vector[Any], val property: BoundProperty, val before: Any, val after: Any):
  def path: Vector[Any] = ownerPath :+ property.name
  override def toString: String =
    s"${path.mkString("/", "/", "")} ${property.kindName}: ${PlannedChange.show(before)} -> ${PlannedChange.show(after)}"

object PlannedChange:
  def show(v: Any): String = v match
    case null          => "null"
    case s: String     => "\"" + s + "\""
    case v: scala.collection.Seq[?]     => v.map(show).mkString("[", ", ", "]")
    case m: scala.collection.Map[?, ?] => m.map((k, x) => s"$k: ${show(x)}").mkString("{", ", ", "}")
    case Some(x)       => s"Some(${show(x)})"
    case d: Double     => com.anjunar.scalaee.json.Numbers.formatDouble(d)
    case e: scala.reflect.Enum => e.toString
    case o: AnyRef if !o.getClass.getName.startsWith("java.") && !o.getClass.getName.startsWith("scala.") =>
      com.anjunar.scalaee.reflection.Reflection.ofInstance(o) match
        case None => o.toString
        case Some(d) =>
          val id = d.properties.find(_.isAnnotated[com.anjunar.scalaee.json.mapper.annotation.JsonId]).map { p =>
            p.asInstanceOf[com.anjunar.scalaee.reflection.Property[Any, Any]].get(o) match
              case h: com.anjunar.scalaee.property.ReadOnlyProperty[?] => h.get
              case v                                                   => v
          }
          if d.modifiers.isCase then o.asInstanceOf[Product].productIterator.map(show).mkString(d.name + "(", ", ", ")")
          else id.fold(s"<${d.name}>")(i => s"<${d.name} ${String.valueOf(i).takeRight(4)}>")
    case other         => other.toString

final class Applied[T] private[mapper] (val target: T, val changes: Vector[PlannedChange])

/** Phase 1's result (9.7). `apply()` is phase 2: the stale check, then one `Property.batch`. */
final class PreparedChange[T] private[mapper] (
    val target: T,
    val problems: Problems,
    val notes: Vector[Note],
    val changes: Vector[PlannedChange],
    val created: Vector[AnyRef],
    val rounds: Int,
    val requests: Int
):
  private var applied = false
  def isEmpty: Boolean = changes.isEmpty && created.isEmpty
  def orThrow(): PreparedChange[T] =
    if problems.nonEmpty then throw JsonMappingException(problems)
    this

  def apply(): Applied[T] =
    orThrow()
    if applied then throw IllegalStateException("a prepared change is applied at most once")
    applied = true
    for c <- changes do
      if c.property.isBound(c.owner) then throw StaleChangeException(s"${c.path.mkString("/", "/", "")} is bound now")
      val now = c.property.readValue(c.owner)
      if now != c.before then
        throw StaleChangeException(s"${c.path.mkString("/", "/", "")} changed since phase 1: ${PlannedChange.show(c.before)} is now ${PlannedChange.show(now)}")
    Property.batch {
      changes.foreach(c => c.property.writeValue(c.owner, c.after))
    }
    new Applied(target, changes)

/** The decoded document, before the resolver's answers and before new objects exist (9.1). */
private[mapper] sealed trait D
private[mapper] final class DValue(val v: Any) extends D
private[mapper] final class DExisting(val obj: AnyRef) extends D
private[mapper] final class DSome(val inner: D) extends D
private[mapper] final class DSeq(val elements: Vector[D], val build: Vector[Any] => Any) extends D
private[mapper] final class DMap(val entries: Vector[(Any, D)], val build: Vector[(Any, Any)] => Any) extends D
private[mapper] final class DPending(val request: ReferenceRequest) extends D:
  var answer: D = null
private[mapper] final class DNew(val binding: Binding, val path: Vector[Any], val base: AnyRef | Null) extends D:
  val fields         = ArrayBuffer.empty[(BoundProperty, D)]
  var built: AnyRef  = null
  var failed         = false
private[mapper] object DFailed extends D

/** A write that phase 1 may plan, decided once the resolver has answered (9.2). */
private[mapper] final class Candidate(
    val owner: AnyRef,
    val ownerPath: Vector[Any],
    val access: ObjectAccess,
    val property: BoundProperty,
    val selected: Boolean,
    val before: Any,
    val decoded: D
)

/** Phase 1 of one call (9.1): decode, resolve in rounds, create, plan, validate. Reads existing objects and writes none.
  * The rounds are driven by a callback, so that a resolver that answers later (A-J10) uses the same code.
  */
private[mapper] final class Phase1(mapper: JsonMapper, options: MergeOptions):
  private val typeKey    = mapper.typeKey
  private val problems   = new VectorBuilder[Problem]
  private var failed     = false
  private val notes      = new VectorBuilder[Note]
  private val candidates = ArrayBuffer.empty[Candidate]
  private val queue      = ArrayBuffer.empty[(DPending, Resolution => Unit)]
  private val newObjects = ArrayBuffer.empty[DNew]
  private var rounds     = 0
  private var requests   = 0

  private def problem(path: Vector[Any], code: String, message: String): D =
    failed = true
    problems += Problem(path, code, message)
    DFailed

  private def ignored(path: Vector[Any], code: String, message: String): Unit =
    if options.rules.strict then problem(path, code, message)
    else notes += Note(path, s"ignored ($code): $message")

  // ---------------------------------------------------------------------------------------------------------------
  // Entry points

  /** Merging into `target` (existing, or declared new by the caller). */
  def existing(json: Json, target: AnyRef, form: Form.Obj, node: ViewNode): Unit =
    json match
      case o: Json.Obj =>
        val b = form.bindingFor(target)
        if b == null then problem(Vector.empty, "not-described", s"${target.getClass.getName} is not described")
        else if b.immutable then problem(Vector.empty, "read-only", s"${b.typeName} is immutable: a merge has no place to put the rebuilt value; read creates one (6.6)")
        else
          o.get(typeKey) match
            case Some(Json.Str(name)) if name != b.typeName =>
              problem(Vector(typeKey), "type-change", s"the target is a ${b.typeName}, the document names $name")
            case _ => ()
          val id = b.identity
          if id != null then
            o.get(id.name).foreach { j =>
              identityOf(id, j, Vector(id.name)).foreach { docId =>
                if docId != id.readValue(target) then problem(Vector(id.name), "identity-mismatch", "the document names another object than the target")
              }
            }
          val access = mapper.access.root(target, b.model, options.target)
          mergeInto(target, b, o, node, access, options.target, Vector.empty)
      case _ => problem(Vector.empty, "type-mismatch", "expected an object")

  /** Creating the root from the document. The root is not resolved (9.4, rule 2): a new root takes the document's id. */
  def created(json: Json, form: Form, node: ViewNode): D = (json, form) match
    case (o: Json.Obj, f: Form.Obj) =>
      o.get(typeKey) match
        case Some(Json.Str(name)) =>
          f.bindingNamed(name) match
            case Some(b) => createNew(o, b, Vector.empty, node, null, null, null)
            case None    => problem(Vector(typeKey), "unknown-subtype", s"$name is not a ${f.declaredClass.name}")
        case _ =>
          if f.polymorphic then problem(Vector.empty, "missing-type", s"a ${f.declaredClass.name} needs $typeKey")
          else createNew(o, f.onlyBinding, Vector.empty, node, null, null, null)
    case (j, f) => decodeForm(j, f, null, Vector.empty, node, null, null, null)

  // ---------------------------------------------------------------------------------------------------------------
  // Decoding

  /** A non-leaf property, outside the view or not bound for input, is not walked: its document is not merged. */
  private def hasObjects(f: Form): Boolean = f match
    case _: Form.Obj  => true
    case o: Form.Opt  => hasObjects(o.inner)
    case c: Form.Coll => hasObjects(c.element)
    case m: Form.MapF => hasObjects(m.value)
    case _            => false

  private def mergeInto(o: AnyRef, b: Binding, json: Json.Obj, node: ViewNode, access: ObjectAccess, state: ObjectState, path: Vector[Any]): Unit =
    for (key, jv) <- json.fields do
      if key != typeKey then
        val p     = b.property(key)
        val kpath = path :+ key
        if p == null || !access.mayRead(p.logical) then ignored(kpath, "unknown-property", s"$key is not a property of ${b.typeName}")
        else if p.isIdentity then () // the identity of an existing object is never changed (6.8, rule 1)
        else
          val selected = p.always || node.selects(p.memberName)
          if hasObjects(p.form) && !selected then ignored(kpath, "not-accepted", "not selected by the view")
          else if hasObjects(p.form) && !p.input then ignored(kpath, "not-accepted", "not bound for input")
          else
            val before = p.readValue(o)
            val d      = decodeProperty(jv, p, o, before, kpath, node.below(p.memberName), access)
            candidates += Candidate(o, path, access, p, selected, before, d)

  private def decodeProperty(jv: Json, p: BoundProperty, owner: AnyRef | Null, before: Any, path: Vector[Any], node: ViewNode, access: ObjectAccess | Null): D =
    p.kind match
      case BoundProperty.ListK | BoundProperty.SetK =>
        jv match
          case Json.Null =>
            if options.rules.strict then problem(path, "null-not-allowed", "null for a collection")
            else
              notes += Note(path, "null for a collection: cleared")
              DValue(Vector.empty)
          case Json.Arr(es) => decodeElements(es, p.form, before.asInstanceOf[Vector[Any]], path, node, access, p, owner, identity)
          case _            => problem(path, "type-mismatch", "expected an array")
      case BoundProperty.MapK =>
        jv match
          case o: Json.Obj =>
            val current = Option(before.asInstanceOf[VectorMap[Any, Any]]).getOrElse(VectorMap.empty)
            val entries = o.fields.map { (k, v) =>
              val key = decodeKey(k, p.keyForm.nn, path :+ k)
              key -> decodeForm(v, p.form, current.getOrElse(key, null), path :+ k, node, access, p, owner)
            }
            DMap(entries, es => VectorMap.from(es))
          case _ => problem(path, "type-mismatch", "expected an object")
      case _ => decodeForm(jv, p.form, before, path, node, access, p, owner)

  private def decodeKey(k: String, form: Form, path: Vector[Any]): Any = form match
    case Form.Str     => k
    case l: Form.Leaf => l.decode(Json.Str(k)).orElse(l.decode(Json.Num(k))).fold(e => { problem(path, e._1, e._2); k }, identity)
    case e: Form.Enum => e.decode(Json.Str(k)).fold(e => { problem(path, e._1, e._2); k }, identity)
    case _            => k

  private def identityOf(id: BoundProperty, j: Json, path: Vector[Any]): Option[Any] = j match
    case Json.Null      => None
    case Json.Str("")   => None // "no identity yet" (6.8, rule 4)
    case _ =>
      val form = id.form match
        case o: Form.Opt => o.inner
        case f           => f
      form match
        case l: Form.Leaf => l.decode(j).fold(e => { problem(path, e._1, e._2); None }, v => Some(v))
        case _            => None

  private def decodeForm(jv: Json, form: Form, current: Any, path: Vector[Any], node: ViewNode, access: ObjectAccess | Null, p: BoundProperty | Null, owner: AnyRef | Null): D =
    form match
      case o: Form.Opt =>
        if jv == Json.Null then DValue(None)
        else
          val inner = current match
            case Some(x) => x
            case _       => null
          decodeForm(jv, o.inner, inner, path, node, access, p, owner) match
            case v: DValue => DValue(Some(v.v))
            case DFailed   => DFailed
            case d         => DSome(d)
      case _ if jv == Json.Null && form != Form.AnyJson => problem(path, "null-not-allowed", "null for a property that is not optional")
      case l: Form.Leaf => l.decode(jv).fold(e => problem(path, e._1, e._2), v => DValue(v))
      case e: Form.Enum => e.decode(jv).fold(e => problem(path, e._1, e._2), v => DValue(v))
      case o: Form.Obj =>
        val cur = current.asInstanceOf[AnyRef]
        decodeObject(jv, o, cur, if cur == null then null else (id: Any) => if idOf(o, cur) == id then cur else null, path, node, access, p, owner)
      case c: Form.Coll =>
        jv match
          case Json.Arr(es) =>
            val cur = current match
              case it: Iterable[?] => it.toVector.asInstanceOf[Vector[Any]]
              case _               => null
            decodeElements(es, c.element, cur, path, node, access, p, owner, c.kind.build)
          case _ => problem(path, "type-mismatch", "expected an array")
      case m: Form.MapF =>
        jv match
          case o: Json.Obj =>
            val cur = current match
              case mm: scala.collection.Map[?, ?] => mm.asInstanceOf[scala.collection.Map[Any, Any]]
              case _                              => scala.collection.Map.empty[Any, Any]
            DMap(o.fields.map((k, v) => { val key = decodeKey(k, m.key, path :+ k); key -> decodeForm(v, m.value, cur.getOrElse(key, null), path :+ k, node, access, p, owner) }), es => es.toMap)
          case _ => problem(path, "type-mismatch", "expected an object")

  private def idOf(form: Form.Obj, o: AnyRef): Any =
    val b = form.bindingFor(o)
    if b == null || b.identity == null then null else b.identity.nn.readValue(o)

  /** Elements (9.5): identified objects by identity, embedded objects by position, values decoded anew. */
  private def decodeElements(es: Vector[Json], element: Form, current: Vector[Any] | Null, path: Vector[Any], node: ViewNode, access: ObjectAccess | Null, p: BoundProperty | Null, owner: AnyRef | Null, build: Vector[Any] => Any): D =
    val cur = if current == null then Vector.empty[Any] else current
    element match
      case o: Form.Obj =>
        val byId = scala.collection.mutable.HashMap.empty[Any, AnyRef]
        cur.foreach { e =>
          val id = idOf(o, e.asInstanceOf[AnyRef])
          if id != null then byId(id) = e.asInstanceOf[AnyRef]
        }
        val seen = scala.collection.mutable.HashSet.empty[Any]
        val ds = es.zipWithIndex.map { (j, i) =>
          val epath = path :+ i
          // the same identity twice in one array (9.5)
          val docId = j match
            case jo: Json.Obj =>
              val b = jo.get(typeKey).collect { case Json.Str(n) => n }.flatMap(o.bindingNamed).orElse(if o.polymorphic then None else Some(o.onlyBinding))
              b.flatMap(b => Option(b.identity)).flatMap(id => jo.get(id.nn.name).flatMap(identityOf(id.nn, _, epath :+ id.nn.name)))
            case _ => None
          if docId.exists(id => !seen.add(id)) then problem(epath, "duplicate-identity", s"${docId.get} twice in one array")
          else
            val positional = if byId.isEmpty && i < cur.size then cur(i).asInstanceOf[AnyRef] else null
            decodeObject(j, o, positional, (id: Any) => byId.getOrElse(id, null), epath, node, access, p, owner)
        }
        DSeq(ds, build)
      case other =>
        DSeq(es.zipWithIndex.map((j, i) => decodeForm(j, other, null, path :+ i, node, access, p, owner)), build)

  private def decodeObject(jv: Json, form: Form.Obj, current: AnyRef | Null, byId: (Any => AnyRef | Null) | Null, path: Vector[Any], node: ViewNode, access: ObjectAccess | Null, p: BoundProperty | Null, owner: AnyRef | Null): D =
    jv match
      case o: Json.Obj =>
        val binding: Binding | Null = o.get(typeKey) match
          case Some(Json.Str(name)) =>
            form.bindingNamed(name).orNull match
              case null => problem(path :+ typeKey, "unknown-subtype", s"$name is not a ${form.declaredClass.name}"); null
              case b    => b
          case Some(_) => problem(path :+ typeKey, "type-mismatch", "expected a string"); null
          case None =>
            if !form.polymorphic then form.onlyBinding
            else if current != null then form.bindingFor(current)
            else
              val held = heldByIdentity(o, form, byId, path)
              if held != null then form.bindingFor(held)
              else { problem(path, "missing-type", s"a ${form.declaredClass.name} needs $typeKey"); null }
        if binding == null then DFailed
        else
          val b  = binding.nn
          val id = b.identity
          val docId = if id == null then None else o.get(id.nn.name).flatMap(identityOf(id.nn, _, path :+ id.nn.name))
          docId match
            case Some(idValue) =>
              val held = if byId == null then null else byId.nn(idValue)
              if held != null && (held.getClass ne b.descriptor.runtimeClass) && o.contains(typeKey) then
                problem(path :+ typeKey, "type-change", "an object does not change its class")
              else
                val request = new ReferenceRequest(form.declaredClass, b.descriptor, idValue, Option(held), Option(owner), if p == null then null else p.nn.logical, path)
                val pending = DPending(request)
                queue += pending -> {
                  case Resolution.Existing(v) =>
                    if !b.descriptor.isInstance(v) || id.nn.readValue(v) != idValue then
                      throw IllegalStateException(s"the resolver answered $v for $request")
                    val vb  = form.bindingFor(v).nn
                    val acc = if access == null then mapper.access.root(v, vb.model, ObjectState.Existing) else access.nn.nested(p.nn.logical, v, vb.model, ObjectState.Existing)
                    mergeInto(v, vb, o, node, acc, ObjectState.Existing, path)
                    pending.answer = DExisting(v)
                  case Resolution.New =>
                    pending.answer = createNew(o, b, path, node, access, p, null)
                  case Resolution.Refused(_) =>
                    pending.answer = problem(path, "reference-refused", "the reference was refused")
                }
                pending
            case None =>
              if current != null && (current.getClass eq b.descriptor.runtimeClass) && id == null then
                if b.immutable then createNew(o, b, path, node, access, p, current)
                else
                  val acc = if access == null then mapper.access.root(current, b.model, ObjectState.Existing) else access.nn.nested(p.nn.logical, current, b.model, ObjectState.Existing)
                  mergeInto(current, b, o, node, acc, ObjectState.Existing, path)
                  DExisting(current)
              else createNew(o, b, path, node, access, p, null)
      case Json.Null => problem(path, "null-not-allowed", "null for a property that is not optional")
      case _         => problem(path, "type-mismatch", "expected an object")

  /** Without the type key, merging means the existing object's class (6.7): found by the identity the hierarchy shares. */
  private def heldByIdentity(o: Json.Obj, form: Form.Obj, byId: (Any => AnyRef | Null) | Null, path: Vector[Any]): AnyRef | Null =
    val id = form.identity
    if byId == null || id == null then null
    else o.get(id.nn.name).flatMap(identityOf(id.nn, _, path :+ id.nn.name)).map(v => byId.nn(v)).orNull

  /** A new object (6.6, 9.3), or the rebuild of an immutable value `base`. Built after the rounds, children first. */
  private def createNew(o: Json.Obj, b: Binding, path: Vector[Any], node: ViewNode, parent: ObjectAccess | Null, p: BoundProperty | Null, base: AnyRef | Null): D =
    val state  = if base == null then ObjectState.New else ObjectState.Existing
    val access =
      if parent == null then mapper.access.root(base, b.model, state)
      else parent.nn.nested(p.nn.logical, base, b.model, state)
    val n = DNew(b, path, base)
    if b.isObject then return n
    if b.constructor.isEmpty then return problem(path, "construction-failed", s"${b.descriptor.name} has no constructor Reflection describes")
    for (key, jv) <- o.fields do
      if key != typeKey then
        val bp    = b.property(key)
        val kpath = path :+ key
        if bp == null || !access.mayRead(bp.logical) then ignored(kpath, "unknown-property", s"$key is not a property of ${b.typeName}")
        else if bp.isIdentity then
          // A new object takes the document's identity if it may be written (6.8, rule 3).
          if base == null && access.mayWrite(bp.logical) && (bp.writable || bp.ctorParam.isDefined) then
            n.fields += bp -> decodeProperty(jv, bp, null, null, kpath, node.below(bp.memberName), access)
        else if !(bp.always || node.selects(bp.memberName)) then ignored(kpath, "not-accepted", "not selected by the view")
        else if !bp.input then ignored(kpath, "not-accepted", "not bound for input")
        else if !(bp.writable || bp.ctorParam.isDefined) then ignored(kpath, "read-only", s"${bp.name} is read-only")
        else if !access.mayWrite(bp.logical) then ignored(kpath, "denied", s"${bp.name} may not be written")
        else
          val before = if base == null then null else bp.readValue(base)
          n.fields += bp -> decodeProperty(jv, bp, null, before, kpath, node.below(bp.memberName), access)
    if base == null then
      for c <- b.constructor; param <- c.parameters do
        val bp       = b.properties.find(_.ctorParam.exists(_.name == param.name)).orNull
        val provided = bp != null && n.fields.exists(_._1 eq bp)
        val optional = bp != null && (bp.form.isInstanceOf[Form.Opt] || bp.form.isInstanceOf[Form.Coll] || bp.form.isInstanceOf[Form.MapF])
        if !provided && !param.hasDefault && !optional then
          problem(path :+ (if bp == null then param.name else bp.name), "required", s"${b.typeName} needs ${param.name}")
    newObjects += n
    n

  // ---------------------------------------------------------------------------------------------------------------
  // Rounds, creation, plan, validation

  /** Runs the rounds: all pending requests of a round in one call (9.4, rule 5); requests below an answer belong to the
    * next round. `resolveRound` may answer at once or later.
    */
  def rounds(resolveRound: (Seq[ReferenceRequest], Seq[Resolution] => Unit) => Unit)(done: () => Unit): Unit =
    if queue.isEmpty then done()
    else
      val batch = queue.toVector
      queue.clear()
      rounds += 1
      requests += batch.size
      resolveRound(
        batch.map(_._1.request),
        answers =>
          if answers.size != batch.size then throw IllegalStateException(s"the resolver answered ${answers.size} of ${batch.size} requests")
          batch.lazyZip(answers).foreach((b, a) => b._2(a))
          this.rounds(resolveRound)(done)
      )

  private def realize(d: D): Any = d match
    case v: DValue    => v.v
    case e: DExisting => e.obj
    case p: DPending  => realize(p.answer)
    case s: DSome     => Some(realize(s.inner))
    case s: DSeq      => s.build(s.elements.map(realize))
    case m: DMap      => m.build(m.entries.map((k, x) => k -> realize(x)))
    case n: DNew      => construct(n)
    case DFailed      => throw IllegalStateException("a failed decode was realized")

  private val createdObjects = ArrayBuffer.empty[(AnyRef, Vector[Any])]

  private def construct(n: DNew): AnyRef =
    if n.built != null then return n.built
    val b = n.binding
    if b.isObject then
      n.built = b.descriptor.asInstanceOf[ObjectDescriptor[Any]].instance.asInstanceOf[AnyRef]
      return n.built
    val values = n.fields.map((bp, d) => bp -> realize(d)).toVector
    val ctor   = b.constructor.get
    val args = ctor.parameters.flatMap { param =>
      val bp = b.properties.find(_.ctorParam.exists(_.name == param.name)).orNull
      values.find(v => bp != null && (v._1 eq bp)) match
        case Some((_, v)) => Some(param.name -> v)
        case None =>
          if n.base != null && bp != null then Some(param.name -> bp.readValue(n.base))
          else if param.hasDefault then None
          else if bp != null then
            bp.form match
              case _: Form.Opt  => Some(param.name -> None)
              case c: Form.Coll => Some(param.name -> c.kind.build(Vector.empty))
              case _: Form.MapF => Some(param.name -> Map.empty)
              case _            => None
          else None
    }
    val obj =
      try ctor.newInstanceWith(Arguments.named(args*)).asInstanceOf[AnyRef]
      catch
        case e: IllegalArgumentException =>
          problem(n.path, "construction-failed", String.valueOf(e.getMessage))
          n.failed = true
          null
    if obj != null then
      for (bp, v) <- values if bp.ctorParam.isEmpty do bp.writeValue(obj, v)
      if n.base != null && obj == n.base then n.built = n.base
      else
        n.built = obj
        createdObjects += obj -> n.path
    n.built

  /** The plan (9.2): a value equal to the current one asks for nothing; otherwise the input rules decide. */
  def finish[T](root: () => T, validator: Option[Validator], rootNew: Boolean): PreparedChange[T] =
    val plan = ArrayBuffer.empty[PlannedChange]
    var target: T = null.asInstanceOf[T]
    if !failed then
      target = root()
      for c <- candidates if !failed do
        val after = realize(c.decoded)
        val p     = c.property
        if after != c.before then
          val where = c.ownerPath :+ p.name
          if !c.selected then ignored(where, "not-accepted", "not selected by the view")
          else if !p.input then ignored(where, "not-accepted", "not bound for input")
          else if !p.writable then ignored(where, "read-only", s"${p.name} is read-only")
          else if p.isBound(c.owner) then ignored(where, "bound", s"${p.name} is bound")
          else if !c.access.mayWrite(p.logical) then ignored(where, "denied", s"${p.name} may not be written")
          else plan += PlannedChange(c.owner, c.ownerPath, p, c.before, after)
      // Created objects that no planned write places are not part of the change: a collection the caller may not
      // write, a read-only property. They are noted, and not validated (J0 finding).
      val placed = ArrayBuffer.empty[AnyRef]
      def isCreated(o: AnyRef) = createdObjects.exists(_._1 eq o)
      def mark(v: Any): Unit = v match
        case null                                                            => ()
        case Some(x)                                                         => mark(x)
        case (_, x)                                                          => mark(x)
        case it: Iterable[?]                                                 => it.foreach(mark)
        case o: AnyRef if isCreated(o) && !placed.exists(_ eq o) =>
          placed += o
          newObjects.find(_.built eq o).foreach(n => n.fields.foreach((_, d) => mark(realize(d))))
        case _ => ()
      mark(target)
      plan.foreach(c => mark(c.after))
      for (o, path) <- createdObjects if !placed.exists(_ eq o) do notes += Note(path, s"created and not placed: ${PlannedChange.show(o)}")
      createdObjects.filterInPlace((o, _) => placed.exists(_ eq o))
      // Validation per object, without cascading (10.1)
      for v <- validator if !failed do
        val owners = ArrayBuffer.empty[(AnyRef, Vector[Any], ArrayBuffer[PlannedChange])]
        for c <- plan do
          owners.find(_._1 eq c.owner) match
            case Some(e) => e._3 += c
            case None    => owners += ((c.owner, c.ownerPath, ArrayBuffer(c)))
        for (owner, path, cs) <- owners do
          val changes = cs.iterator.map(c => c.property.memberName -> Change.Set(c.after)).toMap
          val scope   = if rootNew && path.isEmpty then ChangeScope.All else ChangeScope.Affected
          violations(path, v.validateChanges(owner, changes, scope, options.groups*))
        for (obj, path) <- createdObjects do violations(path, v.validate(obj, options.groups*))
    new PreparedChange[T](target, Problems(problems.result()), notes.result(), plan.toVector, createdObjects.map(_._1).toVector, rounds, requests)

  private def violations(at: Vector[Any], vs: com.anjunar.scalaee.validation.Violations): Unit =
    for v <- vs.all do
      failed = true
      problems += Problem(at ++ v.path.segments, "constraint", v.message, Some(v))

  def realizeRoot(d: D): AnyRef = if failed then null else realize(d).asInstanceOf[AnyRef]
