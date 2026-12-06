package com.anjunar.scalaee.json.mapper.internal

import scala.collection.immutable.{ArraySeq, VectorMap}
import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.json.mapper.{Inclusion, InputRules, Note, PlannedChange, PreparedChange, Problem, Problems}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, ObjectAccess, ObjectState, ReferenceRequest, Resolution, Unwrapper}
import com.anjunar.scalaee.reflection.{Arguments, ClassKind, ObjectDescriptor}

/** What one call of phase 1 is configured with. */
private[mapper] final class ReadConfig(
    val typeKey: String,
    val typeKeyEverywhere: Boolean,
    val unwrapper: Unwrapper | Null,
    val access: AccessControl,
    val resolver: EntityResolver,
    val rules: InputRules,
    val show: Any => String
)

// The decoded document (docs/ARCHITECTURE.md 9.1): what phase 1 knows before the resolver has answered and before the
// objects the document adds exist. Realized into values once every round is done.

private[mapper] sealed abstract class D
private[mapper] final class DValue(val v: Any) extends D
private[mapper] final class DExisting(val obj: AnyRef) extends D
private[mapper] final class DSome(val inner: D) extends D
/** Elements and how to build their collection; `dedups` if the build drops elements equal to an earlier one (a set). */
private[mapper] final class DSeq(val elements: Array[D], val build: Vector[Any] => Any, val dedups: Boolean) extends D
private[mapper] final class DMap(val keys: Array[Any], val values: Array[D], val build: Vector[(Any, Any)] => Any) extends D
private[mapper] final class DPending(val request: ReferenceRequest) extends D:
  var answer: D = DFailed

/** An object the document adds, or the rebuild of the immutable value `base` (6.6). Constructed after the rounds. */
private[mapper] final class DNew(val binding: BindingImpl, at: Array[AnyRef], val base: AnyRef | Null) extends D:
  val fields               = ArrayBuffer.empty[(BoundPropertyImpl, D)]
  var built: AnyRef | Null = null
  var done                 = false
  var placed               = false

  def path: Vector[Any] = Vector.from(ArraySeq.unsafeWrapArray(at))

  /** The position of `p` among the fields the document gives, or -1. */
  def indexOf(p: BoundPropertyImpl): Int =
    var i = 0
    while i < fields.size do
      if fields(i)._1 eq p then return i
      i += 1
    -1
private[mapper] object DFailed extends D

/** A write phase 1 may plan: decided once the resolver has answered and new objects exist (9.2). */
private[mapper] final class Candidate(
    val owner: AnyRef,
    val ownerPath: Vector[Any],
    val property: BoundPropertyImpl,
    val before: Any,
    val decoded: D
)

/** Phase 1 of one call (9.1): decode the document beside the target with binding, view and access control; put every
  * identity to the resolver, a round at a time; construct what the document adds; plan the writes. It reads existing
  * objects and writes none: only the objects it constructs, which nothing existing refers to yet. One instance per call.
  */
private[mapper] final class Reader(config: ReadConfig):
  import BoundPropertyImpl.*
  import Reader.*

  private val typeKey    = config.typeKey
  private val rules      = config.rules
  private val problems   = ArrayBuffer.empty[Problem]
  private val notes      = ArrayBuffer.empty[Note]
  private val candidates = ArrayBuffer.empty[Candidate]
  private val queue      = ArrayBuffer.empty[(DPending, Resolution => Unit)]
  private val created    = ArrayBuffer.empty[DNew]
  private var newRoot: D = DFailed // what createRoot decoded
  private var rounds     = 0
  private var requests   = 0

  // The document position of what is decoded: a stack, materialized only for a problem, a note, an object's path or a
  // request, so that decoding a property allocates no path.
  private var path  = new Array[AnyRef](16)
  private var depth = 0

  private def at(): Array[AnyRef] = java.util.Arrays.copyOf(path, depth)
  private def here(): Vector[Any] =
    if depth == 0 then Vector.empty else Vector.from(ArraySeq.unsafeWrapArray(at()))
  private def push(k: Any): Unit =
    if depth == path.length then path = java.util.Arrays.copyOf(path, depth * 2)
    path(depth) = k.asInstanceOf[AnyRef]
    depth += 1
  private def pop(): Unit = depth -= 1
  private def setPath(p: Vector[Any]): Unit =
    depth = 0
    p.foreach(push)
  private def clearPath(): Unit = depth = 0

  def failed: Boolean = problems.nonEmpty

  private def problem(code: String, message: String, parameters: Map[String, Any] = Map.empty): D =
    problems += new Problem(here(), code, message, parameters)
    DFailed

  private def problemAt(key: Any, code: String, message: String, parameters: Map[String, Any] = Map.empty): D =
    push(key)
    problem(code, message, parameters)
    pop()
    DFailed

  /** A case of 9.2 that the rules either report or ignore and note. */
  private def ignored(strict: Boolean, code: String, message: String): Unit =
    if strict then problems += new Problem(here(), code, message)
    else notes += new Note(here(), code, message)

  private def unwrap(o: AnyRef): AnyRef =
    val u = config.unwrapper
    if u == null then o else u.unwrap(o)

  private def accessFor(parent: ObjectAccess | Null, p: BoundPropertyImpl | Null, value: AnyRef | Null, b: BindingImpl, state: ObjectState): ObjectAccess =
    if parent == null || p == null then config.access.root(value, b.model, state)
    else parent.nested(p.logical, value, b.model, state)

  // ---------------------------------------------------------------------------------------------------------------
  // Entry points

  /** Merging into `target` (9.1): an existing root, or one the caller constructed and declares new (9.3). The root is
    * not resolved (9.4, rule 2): an identity in the document that is not the target's is `identity-mismatch` (6.8).
    */
  def mergeRoot(json: Json, target: AnyRef, form: Form.Obj, node: ViewNode, state: ObjectState): Unit =
    json match
      case o: Json.Obj =>
        val t = unwrap(target)
        val b = form.bindingFor(t)
        if b == null then
          problem("not-described", s"${t.getClass.getName} is not described by Scala EE Reflection, or not a class this position admits", Map("class" -> t.getClass.getName))
        else if b.immutableValue then
          problem("read-only", s"${b.typeName} is immutable: a merge has no place to put the rebuilt value; read creates one (6.6)")
        else
          o.get(typeKey) match
            case Some(Json.Str(name)) if name != b.typeName =>
              problemAt(typeKey, "type-change", s"the target is a ${b.typeName}, the document names $name (6.7)")
            case Some(Json.Str(_)) | None => ()
            case Some(other)              => problemAt(typeKey, "type-mismatch", s"expected a string, found ${Form.found(other)}")
          val id = b.identityImpl
          if id != null && state == ObjectState.Existing then
            o.get(id.name).foreach { j =>
              push(id.name)
              identityOf(id, j, report = true) match
                case Bad | null => ()
                case docId =>
                  if docId != b.identityOf(t) then problem("identity-mismatch", "the document names another object than the target (6.8, rule 2)")
              pop()
            }
          mergeInto(t, b, o, node.forClass(b.descriptor), config.access.root(t, b.model, state), state == ObjectState.New)
      case other => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")

  /** Creating the root from the document (6.6). A root object is not resolved (9.4, rule 2): it takes the document's
    * identity if the caller may write it on a new object. Other roots (a list, an `Option`, a value) are decoded as
    * any position is.
    */
  def createRoot(json: Json, form: Form, node: ViewNode): D =
    newRoot = form match
      case f: Form.Obj =>
        json match
          case o: Json.Obj =>
            val b = bindingByKey(o, f, null)
            if b == null then DFailed else createNew(o, b, node, null, null, null)
          case Json.Null => problem("null-not-allowed", "null for the root, which is not optional")
          case other     => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")
      case other => decodeForm(json, other, null, node, null, null, null, ownerNew = true)
    newRoot

  // ---------------------------------------------------------------------------------------------------------------
  // Decoding

  /** The keys of an existing object (9.2): a missing key leaves the property, the rules decide on the others. */
  private def mergeInto(o: AnyRef, b: BindingImpl, json: Json.Obj, node: ViewNode, acc: ObjectAccess, isNew: Boolean): Unit =
    val ownerPath = here()
    val fields    = json.fields
    val distinct  = json.distinctNames
    var i         = 0
    while i < fields.size do
      val (key, jv) = fields(i)
      if key != typeKey && (distinct || isLast(fields, i)) then
        push(key)
        val p = b.propertyImpl(key)
        // Refinement 2: what the caller may not read does not exist for the caller.
        if p == null || !acc.mayRead(p.logical) then
          ignored(rules.unknownProperty, "unknown-property", s"$key is not a property of ${b.typeName}")
        else if p.isIdentity && (!isNew || noIdentity(jv)) then ()
        // The identity of an existing object never changes (6.8, rule 1): it is the one matching chose, or the root's
        // mismatch. A root declared new takes the document's if the caller may write it (rule 3).
        else
          val below  = if p.isIdentity then ViewNode.All else node.below(p.memberName)
          val reason = refusal(o, p, node, acc)
          if reason == 0 then
            val before = p.current(o)
            candidates += new Candidate(o, ownerPath, p, before, decodeProperty(jv, p, before, below, acc, o, isNew))
          else refused(o, p, jv, below, acc, reason)
        pop()
      i += 1

  /** Why a property of an existing object may not be written, or 0 (9.2). */
  private def refusal(o: AnyRef, p: BoundPropertyImpl, node: ViewNode, acc: ObjectAccess): Int =
    if !(p.isIdentity || p.always || node.selects(p.memberName)) then NotSelected
    else if !p.input then NotInput
    else if !p.writable then ReadOnly
    else if p.isBound(o) then Bound
    else if !acc.mayWrite(p.logical) then Denied
    else 0

  /** A property that may not be written (9.2): a value equal to the current one asks for nothing (refinement 1), else the
    * rules decide. A property that holds objects is not decoded, which would merge, create and ask the resolver for a
    * write that is refused anyway: its document is compared with its current value as written under the same view.
    */
  private def refused(o: AnyRef, p: BoundPropertyImpl, jv: Json, below: ViewNode, acc: ObjectAccess, reason: Int): Unit =
    val equal =
      if p.holdsObjects then
        val w       = new Writer(new WriteConfig(typeKey, config.typeKeyEverywhere, Inclusion.All, config.unwrapper, config.access), ViewNode.Nothing)
        val written = w.propertyValue(o, p, below, acc)
        written != null && covers(jv, written.nn, typeKey)
      else
        quietly(decodeProperty(jv, p, null, below, acc, o, ownerNew = false)) match
          case null => false
          case d    => p.same(p.current(o), realize(d.nn))
    if !equal then
      reason match
        case NotSelected => ignored(rules.notAccepted, "not-accepted", s"${p.name} is not selected by the view")
        case NotInput    => ignored(rules.notAccepted, "not-accepted", s"${p.name} is not bound for input")
        case ReadOnly    => ignored(rules.readOnly, "read-only", s"${p.name} is read-only")
        case Bound       => ignored(rules.bound, "bound", s"${p.name} is bound")
        case _           => ignored(rules.denied, "denied", s"${p.name} may not be written")

  /** `body` without what it reports: its value, or `null` if it found a problem. */
  private def quietly(body: => D): D | Null =
    val p = problems.size
    val n = notes.size
    val d = body
    val ok = problems.size == p
    problems.dropRightInPlace(problems.size - p)
    notes.dropRightInPlace(notes.size - n)
    if ok then d else null

  private def decodeProperty(jv: Json, p: BoundPropertyImpl, before: Any, node: ViewNode, acc: ObjectAccess | Null, owner: AnyRef | Null, ownerNew: Boolean): D =
    p.kind match
      case ListK | SetK =>
        jv match
          case Json.Arr(es) =>
            val cur = if before == null then Vector.empty else before.asInstanceOf[Vector[Any]]
            decodeElements(es, p.valueForm, cur, node, acc, p, owner, ownerNew, if p.kind == SetK then distinct else vector, p.kind == SetK)
          case Json.Null => nullCollection(Vector.empty)
          case other     => problem("type-mismatch", s"expected an array, found ${Form.found(other)}")
      case MapK =>
        jv match
          case o: Json.Obj =>
            val cur = if before == null then null else before.asInstanceOf[scala.collection.Map[Any, Any]]
            decodeEntries(o, p.keyForm.nn, p.valueForm, cur, node, acc, p, owner, ownerNew)
          case Json.Null => nullCollection(VectorMap.empty[Any, Any])
          case other     => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")
      case _ => decodeForm(jv, p.valueForm, before, node, acc, p, owner, ownerNew)

  private def nullCollection(empty: Any): D =
    if rules.nullCollection then problem("null-not-allowed", "null for a collection")
    else
      notes += new Note(here(), "cleared", "null for a collection: cleared")
      new DValue(empty)

  private def decodeForm(jv: Json, form: Form, current: Any, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean): D =
    form match
      case o: Form.Opt =>
        if jv == Json.Null then new DValue(None)
        else
          val inner = current match
            case Some(x) => x
            case _       => null
          decodeForm(jv, o.inner, inner, node, acc, p, owner, ownerNew) match
            case v: DValue => new DValue(Some(v.v))
            case DFailed   => DFailed
            case d         => new DSome(d)
      case _ if jv == Json.Null && (form ne Form.AnyJson) => problem("null-not-allowed", "null for a property that is not optional")
      case l: Form.Leaf =>
        l.decode(jv) match
          case Right(v)            => new DValue(v)
          case Left((code, cause)) => problem(code, cause)
      case o: Form.Obj =>
        val cur = current.asInstanceOf[AnyRef]
        decodeObject(jv, o, if cur == null then null else unwrap(cur), null, node, acc, p, owner, ownerNew, element = false)
      case c: Form.Coll =>
        jv match
          case Json.Arr(es) =>
            val cur = current match
              case it: Iterable[?] => it.toVector.asInstanceOf[Vector[Any]]
              case _               => Vector.empty
            decodeElements(es, c.element, cur, node, acc, p, owner, ownerNew, v => Form.build(c.kind, v), c.kind == Form.CollKind.Set)
          case other => problem("type-mismatch", s"expected an array, found ${Form.found(other)}")
      case m: Form.MapF =>
        jv match
          case o: Json.Obj =>
            val cur = current match
              case mm: scala.collection.Map[?, ?] => mm.asInstanceOf[scala.collection.Map[Any, Any]]
              case _                              => null
            decodeEntries(o, m.key, m.value, cur, node, acc, p, owner, ownerNew)
          case other => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")

  /** A map's entries by key (9.5): an existing key's value is merged into or replaced, a new key added, one the document
    * does not list removed.
    */
  private def decodeEntries(o: Json.Obj, keyForm: Form.Leaf, valueForm: Form, current: scala.collection.Map[Any, Any] | Null, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean): D =
    val n      = o.fields.size
    val keys   = new Array[Any](n)
    val values = new Array[D](n)
    var i      = 0
    while i < n do
      val (k, jv) = o.fields(i)
      push(k)
      decodeKey(k, keyForm) match
        case Left((code, cause)) =>
          keys(i) = k
          values(i) = problem(code, cause)
        case Right(key) =>
          keys(i) = key
          val cur = if current == null then null else current.getOrElse(key, null)
          values(i) = decodeForm(jv, valueForm, cur, node, acc, p, owner, ownerNew)
      pop()
      i += 1
    new DMap(keys, values, vectorMap)

  /** Elements (9.5): identified objects by identity, embedded objects by position, values decoded anew. */
  private def decodeElements(es: Vector[Json], element: Form, current: Vector[Any], node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean, build: Vector[Any] => Any, dedups: Boolean): D =
    val n   = es.size
    val out = new Array[D](n)
    element match
      case o: Form.Obj if identityProperty(o) != null =>
        val byId: java.util.HashMap[Any, AnyRef] | Null =
          if current.isEmpty then null
          else
            val m = new java.util.HashMap[Any, AnyRef]()
            current.foreach { e =>
              if e != null then
                val u = unwrap(e.asInstanceOf[AnyRef])
                val b = o.bindingFor(u)
                if b != null then
                  val id = b.identityOf(u)
                  if id != null then m.put(id, u)
            }
            m
        val seen = new java.util.HashSet[Any]()
        var i    = 0
        while i < n do
          push(i)
          val docId = peekIdentity(es(i), o)
          out(i) =
            if docId != null && !seen.add(docId) then problem("duplicate-identity", s"$docId occurs twice in one array (9.5)", Map("id" -> docId))
            else decodeObject(es(i), o, null, if docId == null || byId == null then null else byId.nn.get(docId), node, acc, p, owner, ownerNew, element = true)
          pop()
          i += 1
      case o: Form.Obj =>
        var i = 0
        while i < n do
          push(i)
          val cur = if i < current.size && current(i) != null then unwrap(current(i).asInstanceOf[AnyRef]) else null
          out(i) = decodeObject(es(i), o, cur, null, node, acc, p, owner, ownerNew, element = true)
          pop()
          i += 1
      case other =>
        var i = 0
        while i < n do
          push(i)
          out(i) = decodeForm(es(i), other, null, node, acc, p, owner, ownerNew)
          pop()
          i += 1
    new DSeq(out, build, dedups)

  /** The identity through which a position matches its objects (6.8, rule 6): the declared type's at a polymorphic
    * position, the one class's otherwise.
    */
  private def identityProperty(form: Form.Obj): BoundPropertyImpl | Null =
    if form.polymorphic then form.identity else form.onlyBinding.identityImpl

  /** The identity an element names, for matching and duplicates; nothing is reported here. */
  private def peekIdentity(j: Json, form: Form.Obj): Any = j match
    case o: Json.Obj =>
      val id = identityProperty(form)
      if id == null then null
      else
        o.get(id.name) match
          case Some(v) =>
            identityOf(id, v, report = false) match
              case Bad => null
              case x   => x
          case None => null
    case _ => null

  /** An identity decoded by its form (6.8): `null` for `null` and `""` ("no identity yet", rule 4), `Bad` for a value of
    * the wrong form, which is reported at the current path if `report`.
    */
  private def identityOf(id: BoundPropertyImpl, j: Json, report: Boolean): Any = j match
    case Json.Null    => null
    case Json.Str("") => null
    case _ =>
      val form = id.valueForm match
        case o: Form.Opt => o.inner
        case f           => f
      form match
        case l: Form.Leaf =>
          l.decode(j) match
            case Right(v) => Bindings.identityValue(v)
            case Left((code, cause)) =>
              if report then problem(code, cause)
              Bad
        case _ => Bad

  /** The class of an object in the document (6.7): the type key's, the only one, or that of `fallback`, the object held
    * at the position, which a client sends back without the type key.
    */
  private def bindingByKey(o: Json.Obj, form: Form.Obj, fallback: AnyRef | Null): BindingImpl | Null =
    o.get(typeKey) match
      case Some(Json.Str(name)) =>
        form.bindingNamed(name) match
          case Some(b) => b
          case None =>
            problemAt(typeKey, "unknown-subtype", s"$name is no subtype of ${form.declaredClass.name} (6.7)", Map("name" -> name))
            null
      case Some(other) =>
        problemAt(typeKey, "type-mismatch", s"expected a string, found ${Form.found(other)}")
        null
      case None =>
        if !form.polymorphic then form.onlyBinding
        else if fallback != null then
          val b = form.bindingFor(fallback)
          if b == null then problem("not-described", s"${fallback.getClass.getName} is not a class this position admits")
          b
        else
          problem("missing-type", s"${form.declaredClass.name} needs $typeKey here (6.7)")
          null

  /** One object of the document at a position that holds `current` (a scalar position) or whose element with the same
    * identity is `held` (a collection's). With an identity it goes to the resolver (9.4); without one it is merged into
    * the current object of the same class, a mutable one in place and an immutable value rebuilt (6.6), or created.
    */
  private def decodeObject(jv: Json, form: Form.Obj, current: AnyRef | Null, held: AnyRef | Null, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean, element: Boolean): D =
    jv match
      case o: Json.Obj =>
        val idp   = identityProperty(form)
        var docId: Any = null
        if idp != null then
          o.get(idp.name) match
            case Some(j) =>
              push(idp.name)
              docId = identityOf(idp, j, report = true)
              pop()
            case None => ()
        if docId == Bad then DFailed
        else
          val same =
            current != null && docId != null && {
              val cb = form.bindingFor(current)
              cb != null && cb.identityOf(current) == docId
            }
          val h: AnyRef | Null = if held != null then held else if same then current else null
          val b                = bindingByKey(o, form, if h != null then h else if docId == null then current else null)
          if b == null then DFailed
          else if docId != null then
            if h != null && (form.bindingFor(h) ne b) then
              problemAt(typeKey, "type-change", s"an object does not change its class: ${b.typeName} named for a ${h.getClass.getSimpleName} (6.7)")
            else request(o, form, b, docId, h, node, acc, p, owner, ownerNew)
          else if current != null && (form.bindingFor(current) eq b) then
            if b.identityImpl != null && b.identityOf(current) != null then
              createNew(o, b, node, acc, p, null) // rule 3: an object without an identity is new
            else if b.immutableValue then createNew(o, b, node, acc, p, if element then null else current)
            else
              val state = if ownerNew then ObjectState.New else ObjectState.Existing
              val a     = accessFor(acc, p, current, b, state)
              mergeInto(current, b, o, node.forClass(b.descriptor), a, ownerNew)
              new DExisting(current)
          else createNew(o, b, node, acc, p, null)
      case Json.Null => problem("null-not-allowed", "null for a property that is not optional")
      case other     => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")

  /** An identity for the resolver (9.4); decoding below it continues with its answer, in the next round. */
  private def request(o: Json.Obj, form: Form.Obj, b: BindingImpl, id: Any, held: AnyRef | Null, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean): D =
    val req = new ReferenceRequest(form.declaredClass, b.descriptor, id, Option(held), Option(owner), if p == null then None else Some(p.logical), here())
    val pending = new DPending(req)
    queue += pending -> { (answer: Resolution) =>
      setPath(req.path)
      pending.answer = answer match
        case Resolution.Existing(found) =>
          if found == null then throw IllegalStateException(s"the resolver answered Existing(null) for $req (9.4, rule 6)")
          val v  = unwrap(found)
          val vb = form.bindingFor(v)
          // The contract is the declared class and the identity; a class other than the one named is `type-change`.
          if vb == null || !form.declaredClass.isInstance(v) || vb.identityOf(v) != id then
            throw IllegalStateException(s"the resolver answered a ${v.getClass.getName} with the identity ${if vb == null then "?" else String.valueOf(vb.identityOf(v))} for $req (9.4, rule 6)")
          if o.contains(typeKey) && (vb ne b) then
            problemAt(typeKey, "type-change", s"an object does not change its class: ${b.typeName} named for a ${vb.typeName} (6.7)")
          else
            mergeInto(v, vb, o, node.forClass(vb.descriptor), accessFor(acc, p, v, vb, ObjectState.Existing), isNew = false)
            new DExisting(v)
        case Resolution.New             => createNew(o, b, node, acc, p, null)
        case Resolution.Refused(reason) => problem("reference-refused", "the reference was refused", Map("reason" -> reason))
        case null                       => throw IllegalStateException(s"the resolver answered null for $req (9.4)")
      clearPath()
    }
    pending

  /** A new object (6.6, 9.3), or the rebuild of the immutable value `base`: what the document gives, checked by the
    * rules; constructed after the rounds, children first.
    */
  private def createNew(o: Json.Obj, b: BindingImpl, node: ViewNode, parent: ObjectAccess | Null, p: BoundPropertyImpl | Null, base: AnyRef | Null): D =
    if !b.creatable then
      return problem(
        "construction-failed",
        s"${b.descriptor.name} cannot be created: ${if Bindings.isConcrete(b.descriptor) then "Reflection describes no primary constructor" else "it is abstract"} (6.6)"
      )
    val state = if base == null then ObjectState.New else ObjectState.Existing
    val a     = accessFor(parent, p, base, b, state)
    val n     = new DNew(b, at(), base)
    if b.descriptor.kind == ClassKind.Object then return n
    val nodeC  = node.forClass(b.descriptor)
    val fields   = o.fields
    val distinct = o.distinctNames
    var i        = 0
    while i < fields.size do
      val (key, jv) = fields(i)
      if key != typeKey && (distinct || isLast(fields, i)) then
        push(key)
        val bp = b.propertyImpl(key)
        if bp == null || !a.mayRead(bp.logical) then
          ignored(rules.unknownProperty, "unknown-property", s"$key is not a property of ${b.typeName}")
        // An identity of `null` or `""` is "no identity yet" (6.8, rule 4): the class's own value stays.
        else if bp.isIdentity && (base != null || noIdentity(jv)) then ()
        else
          val below  = if bp.isIdentity then ViewNode.All else nodeC.below(bp.memberName)
          val reason = createRefusal(bp, nodeC, a)
          if reason == 0 then
            val before = if base == null then null else bp.current(base)
            n.fields += bp -> decodeProperty(jv, bp, before, below, a, null, ownerNew = true)
          else if base != null then refused(base, bp, jv, below, a, reason)
          else
            reason match
              case NotSelected => ignored(rules.notAccepted, "not-accepted", s"${bp.name} is not selected by the view")
              case NotInput    => ignored(rules.notAccepted, "not-accepted", s"${bp.name} is not bound for input")
              case ReadOnly    => ignored(rules.readOnly, "read-only", s"${bp.name} is read-only")
              case _           => ignored(rules.denied, "denied", s"${bp.name} may not be written")
        pop()
      i += 1
    if base == null then
      val required = b.ctorRequired
      var j        = 0
      while j < required.length do
        val bp = b.ctorBound(required(j))
        if bp == null || n.indexOf(bp) < 0 then
          val name = if bp == null then b.ctorParams(required(j)).name else bp.name
          problemAt(name, "required", s"${b.typeName} needs $name (6.6)")
        j += 1
      if !b.immutableValue then created += n
    n

  /** Why a property of an object being created may not be taken from the document, or 0 (6.6, 9.2). */
  private def createRefusal(p: BoundPropertyImpl, node: ViewNode, acc: ObjectAccess): Int =
    if !(p.isIdentity || p.always || node.selects(p.memberName)) then NotSelected
    else if !p.input then NotInput
    else if !(p.writable || p.ctorParam.isDefined) then ReadOnly
    else if !acc.mayWrite(p.logical) then Denied
    else 0

  // ---------------------------------------------------------------------------------------------------------------
  // Rounds, creation, plan

  /** The rounds of 9.4: all requests pending at the end of a round in one call; answers continue the decoding, and the
    * identities below them are the next round's.
    */
  def resolveRounds(): Unit =
    while queue.nonEmpty do
      val batch = queue.toVector
      queue.clear()
      rounds += 1
      requests += batch.size
      val answers = config.resolver.resolve(batch.map(_._1.request))
      if answers == null || answers.size != batch.size then
        throw IllegalStateException(s"the resolver answered ${if answers == null then "null" else answers.size.toString} for ${batch.size} requests (9.4)")
      val it = answers.iterator
      var i  = 0
      while i < batch.size do
        batch(i)._2(it.next())
        i += 1

  private def realize(d: D): Any = d match
    case v: DValue    => v.v
    case e: DExisting => e.obj
    case p: DPending  => realize(p.answer)
    case s: DSome     => Some(realize(s.inner))
    case s: DSeq =>
      val n   = s.elements.length
      val out = new Array[Any](n)
      var i   = 0
      while i < n do
        out(i) = realize(s.elements(i))
        i += 1
      s.build(Vector.from(ArraySeq.unsafeWrapArray(out)))
    case m: DMap =>
      val n = m.keys.length
      val b = Vector.newBuilder[(Any, Any)]
      b.sizeHint(n)
      var i = 0
      while i < n do
        b += m.keys(i) -> realize(m.values(i))
        i += 1
      m.build(b.result())
    case n: DNew => construct(n)
    case DFailed => throw IllegalStateException("a failed decode was realized")

  /** Constructs a new object (6.6): constructor parameters from the document, else their defaults, else `None` or
    * empty; then the rest, written into the new object directly. A rebuilt value equal to its base is the base.
    */
  private def construct(n: DNew): AnyRef | Null =
    if n.done then return n.built
    n.done = true
    val b = n.binding
    if b.descriptor.kind == ClassKind.Object then
      n.built = b.descriptor.asInstanceOf[ObjectDescriptor[Any]].instance.asInstanceOf[AnyRef]
      return n.built
    val k      = n.fields.size
    val values = new Array[Any](k)
    val passed = new Array[Boolean](k)
    var i      = 0
    while i < k do
      values(i) = realize(n.fields(i)._2)
      i += 1
    // By position: a parameter without a value takes its default (Reflection 7.3).
    val params = b.ctorParams
    val args   = new Array[Any](params.length)
    var j      = 0
    while j < params.length do
      val param = params(j)
      val bp    = b.ctorBound(j)
      val f     = if bp == null then -1 else n.indexOf(bp)
      args(j) =
        if f >= 0 then
          if bp.kind == Plain || !param.hasDefault || !bp.writable then
            passed(f) = true
            bp.argument(values(f))
          else Arguments.Omitted
        else if n.base != null && bp != null then bp.argument(bp.current(n.base))
        else if !param.hasDefault && b.ctorEmpty(j).isDefined then bp.argument(b.ctorEmpty(j).get)
        else Arguments.Omitted
      j += 1
    val obj =
      try b.descriptor.primaryConstructor.get.newInstanceWith(Arguments(ArraySeq.unsafeWrapArray(args)*)).asInstanceOf[AnyRef]
      catch
        case e: IllegalArgumentException =>
          setPath(n.path)
          problem("construction-failed", String.valueOf(e.getMessage))
          clearPath()
          null
    if obj != null then
      i = 0
      while i < k do
        if !passed(i) then n.fields(i)._1.write(obj, values(i))
        i += 1
      n.built = if n.base != null && obj == n.base then n.base else obj
    n.built

  /** The plan (9.2, 9.7): per candidate the value the document asks for; equal to the current one, it asks for nothing.
    * Then what was created and nothing places (9.3).
    */
  def finish[T](root: () => T): PreparedChange[T] =
    if failed then return result(null.asInstanceOf[T], Vector.empty, Vector.empty)
    val target = root()
    if !failed then place(newRoot)
    val plan = Vector.newBuilder[PlannedChange]
    var i    = 0
    while i < candidates.size && !failed do
      val c       = candidates(i)
      val decoded = realize(c.decoded)
      var old: Set[Any] | Null = null
      // A set holder keeps the elements it keeps in place and appends new ones (Prop. 7.5): the plan says what it will hold.
      val after =
        if c.property.kind != SetK || failed then decoded
        else
          val was = c.before.asInstanceOf[Vector[Any]]
          val now = decoded.asInstanceOf[Vector[Any]]
          val in  = now.toSet
          old = was.toSet
          was.filter(in.contains) ++ now.filterNot(old.nn.contains)
      if !failed && !c.property.same(c.before, after) then
        plan += new PlannedChange(c.owner, c.ownerPath, c.property, c.before, after, config.show)
        c.decoded match
          case s: DSeq if old != null => placeElements(s, old)
          case d                      => place(d)
      i += 1
    if failed then return result(null.asInstanceOf[T], Vector.empty, Vector.empty)
    val kept = Vector.newBuilder[AnyRef]
    for n <- created if n.built != null do
      if n.placed then kept += n.built.nn
      else notes += new Note(n.path, "not-placed", s"created and not placed: ${config.show(n.built)}")
    result(target, plan.result(), kept.result())

  /** Marks the objects created in `d` that its value holds, as `realize` built it (9.3): a set keeps the first of equal
    * elements, a map the last value of a key, and a rebuilt value equal to its base is the base. Walks the decoded
    * document, not the objects, so that nothing is hashed by identity.
    */
  private def place(d: D): Unit = d match
    case n: DNew =>
      if !n.placed && n.built != null && !(n.base != null && (n.built eq n.base)) then
        n.placed = true
        var i = 0
        while i < n.fields.size do
          place(n.fields(i)._2)
          i += 1
    case p: DPending => place(p.answer)
    case s: DSome    => place(s.inner)
    case s: DSeq     => placeElements(s, null)
    case m: DMap =>
      var i = 0
      while i < m.keys.length do
        if !laterKey(m.keys, i) then place(m.values(i))
        i += 1
    case _ => ()

  /** The elements of `s` its collection keeps, without those equal to one of `old` (a set holder's kept elements). */
  private def placeElements(s: DSeq, old: Set[Any] | Null): Unit =
    val seen = if s.dedups then scala.collection.mutable.HashSet.empty[Any] else null
    var i    = 0
    while i < s.elements.length do
      val e = s.elements(i)
      if seen == null then place(e)
      else
        val v = realize(e)
        if seen.nn.add(v) && (old == null || !old.nn.contains(v)) then place(e)
      i += 1

  private def result[T](target: T, changes: Vector[PlannedChange], made: Vector[AnyRef]): PreparedChange[T] =
    new PreparedChange[T](target, new Problems(problems.toVector), notes.toVector, changes, made, rounds, requests)

  /** The created root of `prepareNew`, after the rounds. */
  def realizeRoot(d: D): Any = if failed then null else realize(d)

private[mapper] object Reader:
  final val NotSelected = 1
  final val NotInput    = 2
  final val ReadOnly    = 3
  final val Bound       = 4
  final val Denied      = 5

  /** An identity of the wrong form. */
  object Bad

  /** `null` or `""` for an identity: "no identity yet" (6.8, rule 4). */
  def noIdentity(j: Json): Boolean = j == Json.Null || j == Json.Str("")

  val vector: Vector[Any] => Any                 = v => v
  val distinct: Vector[Any] => Any               = v => v.distinct
  val vectorMap: Vector[(Any, Any)] => Any       = es => VectorMap.from(es)

  /** Whether a later key equals the key at `i`: a map keeps the last value of a key. */
  def laterKey(keys: Array[Any], i: Int): Boolean =
    var j = i + 1
    while j < keys.length do
      if keys(j) == keys(i) then return true
      j += 1
    false

  /** Whether `i` is the last field of its name: where a tree has a name twice, the last counts, as `get` answers. */
  def isLast(fields: Vector[(String, Json)], i: Int): Boolean =
    val k = fields(i)._1
    var j = i + 1
    while j < fields.size do
      if fields(j)._1 == k then return false
      j += 1
    true

  /** A map's key from its string form (6.4). */
  def decodeKey(k: String, form: Form.Leaf): Either[(String, String), Any] =
    if form eq Form.Str then Right(k)
    else
      form.decode(Json.Str(k)) match
        case r @ Right(_) => r
        case l @ Left(_) =>
          if Numbers.isValidLexeme(k) then
            form.decode(Json.Num(k)) match
              case r @ Right(_) => r
              case _            => Left(("type-mismatch", s"$k is not a key of the form ${form.label}"))
          else Left(("type-mismatch", s"$k is not a key of the form ${form.label}"))

  /** Whether the document `in` asks for nothing beyond `written` (9.2, refinement 1): an object's keys are a subset with
    * equal values (a missing key leaves a property), an array has the same elements, a value is equal. A type key that
    * `written` lacks is not a difference: the position is not polymorphic, and the class is the current one's.
    */
  def covers(in: Json, written: Json, typeKey: String): Boolean = (in, written) match
    case (a: Json.Obj, b: Json.Obj) =>
      a.fields.forall((k, v) => b.get(k).fold(k == typeKey)(x => covers(v, x, typeKey)))
    case (Json.Arr(xs), Json.Arr(ys)) =>
      xs.size == ys.size && xs.indices.forall(i => covers(xs(i), ys(i), typeKey))
    case _ => in == written
