package com.anjunar.scalaee.json.mapper.internal

import scala.collection.immutable.{ArraySeq, VectorMap}
import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.json.mapper.{Inclusion, InputRules, Note, PlannedChange, PreparedChange, Problem, ProblemMessages, Problems, UnknownType, ValidationScope}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, Found, ObjectAccess, ObjectState, ObjectValidator, ReferenceRequest, Resolution, Unwrapper}
import com.anjunar.scalaee.reflection.{Arguments, ClassDescriptor, ClassKind, ObjectDescriptor}

/** What one call of phase 1 is configured with. */
private[mapper] final class ReadConfig(
    val typeKey: String,
    val typeKeyEverywhere: Boolean,
    val unwrapper: Unwrapper | Null,
    val access: AccessControl,
    val resolver: EntityResolver,
    val rules: InputRules,
    val show: Any => String,
    val validator: ObjectValidator | Null,
    val groups: Seq[Class[?]],
    val scope: ValidationScope,
    /** The access field of 13.3, ignored on input. */
    val accessField: String = "$access",
    /** The language of the problems and notes (14.2; 1.1). */
    val messages: ProblemMessages = ProblemMessages.english
)

// The decoded document (docs/ARCHITECTURE.md 9.1): what phase 1 knows before the resolver has answered and before the
// objects the document adds exist. Realized into values once every round is done.

private[mapper] sealed abstract class D
private[mapper] final class DValue(val v: Any) extends D
private[mapper] final class DExisting(val obj: AnyRef) extends D
private[mapper] final class DSome(val inner: D, val opt: Form.Opt) extends D
/** Elements and how to build their collection; `dedups` if it leaves out elements equal to an earlier one (a set). Then
  * `built` is the collection once it is realized, and `repeated` the elements left out, `null` for none.
  */
private[mapper] final class DSeq(val elements: Array[D], val build: Vector[Any] => Any, val dedups: Boolean) extends D:
  var built: Any | Null                 = null
  var repeated: java.util.BitSet | Null = null
/** A map's entries; `superseded` are those whose key a later entry gives again, `null` for none. */
private[mapper] final class DMap(val keys: Array[Any], val values: Array[D], val superseded: java.util.BitSet | Null, val build: Vector[(Any, Any)] => Any) extends D
/** An identity put to the resolver. For a reference (8.4, XR-O4) `places` is `null`: a reference is no place of its
  * target, which the document never merges into.
  */
private[mapper] final class DPending(val request: ReferenceRequest, val form: Form.Obj, val places: Places | Null, val node: ViewNode) extends D:
  var answer: D = DFailed

/** An object the document adds, or the rebuild of the immutable value `base` (6.6). Constructed after the rounds. */
private[mapper] final class DNew(val binding: BindingImpl, at: Array[AnyRef], val base: AnyRef | Null) extends D:
  val fields               = ArrayBuffer.empty[(BoundPropertyImpl, D)]
  var built: AnyRef | Null = null
  var done                 = false
  var building             = false // while its constructor arguments are realized
  var placed               = false
  var failed               = false // it cannot be built: a problem in what it takes, or in its construction
  var skip                 = false // built, but not validated: a problem at one of its own keys (10.1)

  def path: Vector[Any] = Vector.from(ArraySeq.unsafeWrapArray(at))

  /** The position of `p` among the fields the document gives, or -1. */
  def indexOf(p: BoundPropertyImpl): Int =
    var i = 0
    while i < fields.size do
      if fields(i)._1 eq p then return i
      i += 1
    -1
private[mapper] object DFailed extends D

/** An existing object the document writes into, for its validation (10.1): its first position, its planned writes by
  * member name, and whether it is validated whole (a root the caller declared new) or skipped (a problem at one of its
  * own keys).
  */
private[mapper] final class Subject(val obj: AnyRef, val path: Vector[Any], val all: Boolean):
  val changes = ArrayBuffer.empty[(String, Any)]
  var skip    = false

/** The places of one class and identity in a document (9.4, Q-J16): one object in a call. `d` is that object once a
  * place is decoded into it and `early` an object that an answer of the current round names for it. What a second place
  * needs, what the places give ([[Given]]) and the names decoded into the object, exists from the second place on.
  */
private[mapper] final class Places(first: Json.Obj, at: Array[AnyRef], budget: Budget):
  private val paths                      = ArrayBuffer(at)
  private var given_ : Given | Null      = null
  private var bound: List[Json.Obj]      = Nil // decoded into the object, their names not yet in `names`
  private var names: ValueIndex | Null   = null
  var d: D | Null                        = null
  var early: AnyRef | Null               = null

  /** Adds the place `at` with the document `o`, or answers where an earlier place gives another value: that place's
    * path and the path below both.
    */
  def add(o: Json.Obj, at: Array[AnyRef], idName: String): (Array[AnyRef], List[Any]) | Null =
    if given_ == null then given_ = new Given(0, first, budget)
    val c = given_.nn.conflict(o, idName)
    if c != null then (paths(c.place), c.at)
    else
      given_.nn.add(o, paths.size, idName)
      paths += at
      null

  /** The place with the document `o` is decoded into the object: a later place does not decode its names again. */
  def bind(o: Json.Obj): Unit = bound = o :: bound

  /** Whether a place decoded into the object gives the name `key`. */
  def gives(key: String): Boolean =
    if bound.nonEmpty then
      if names == null then names = new ValueIndex(budget)
      bound.foreach(o => o.keys.foreach { k => val _ = names.nn.add(k) })
      bound = Nil
    names != null && names.nn.find(key) >= 0

/** A write phase 1 may plan: decided once the resolver has answered and new objects exist (9.2). */
private[mapper] final class Candidate(
    val owner: AnyRef,
    val ownerPath: Vector[Any],
    val property: BoundPropertyImpl,
    val before: Any,
    val decoded: D,
    /** Write-only for the caller (11.6, point 1): planned without a comparison, `before` not disclosed. */
    val undisclosed: Boolean
)

/** Phase 1 of one call (9.1): decode the document beside the target with binding, view and access control; put every
  * identity to the resolver, a round at a time; construct what the document adds; plan the writes. It reads existing
  * objects and writes none: only the objects it constructs, which nothing existing refers to yet. One instance per call.
  */
private[mapper] final class Reader(config: ReadConfig):
  import BoundPropertyImpl.*
  import Reader.*

  private val typeKey    = config.typeKey
  private val accessKey  = config.accessField
  private val rules      = config.rules
  private val problems   = ArrayBuffer.empty[Problem]
  private val notes      = ArrayBuffer.empty[Note]
  private val candidates = ArrayBuffer.empty[Candidate]
  private val queue      = ArrayBuffer.empty[(DPending, Resolution => Unit)]
  private val created    = ArrayBuffer.empty[DNew]
  private var newRoot: D = DFailed // what createRoot decoded
  private var rounds     = 0
  private var requests   = 0
  private val budget     = new Budget
  // One object per class and identity in a call (9.4, Q-J16); created only for a document with an identity.
  private var identities: ValueIndex | Null = null
  private val places                        = ArrayBuffer.empty[Places] // by the position in `identities`
  private val waiting = ArrayBuffer.empty[DNew] // new objects with an identity: `required` once every place is decoded
  private var cyclic  = false
  // Validation per object (10.1), only with a validator: the objects the document writes into (`Subject`) or creates
  // (`DNew`) in the order phase 1 meets them; existing ones once each, found by identity, which only a validating call
  // pays for.
  private val validating = config.validator != null
  private val subjects   = if validating then ArrayBuffer.empty[AnyRef] else null
  private val byObject   = if validating then new java.util.IdentityHashMap[AnyRef, Subject]() else null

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

  /** The call `body`, which ends with the problem `hash-collisions` where the document's values use up the budget of
    * [[Budget]]: thousands of different values of one hash code, which only a sender who means to stall the server writes
    * (9.5).
    */
  def guarded[T](body: => PreparedChange[T]): PreparedChange[T] =
    try body
    catch
      case _: Budget.Exhausted =>
        problem("hash-collisions", "the document holds too many different values of one hash code (9.5)")
        result(null.asInstanceOf[T], Vector.empty, Vector.empty)

  private def problem(code: String, message: String, parameters: Map[String, Any] = Map.empty): D =
    problems += new Problem(here(), code, message, parameters)
    DFailed

  private def problemAt(key: Any, code: String, message: String, parameters: Map[String, Any] = Map.empty): D =
    push(key)
    problem(code, message, parameters)
    pop()
    DFailed

  /** A value refused by its form (14.2): its code, message and parameters. */
  private def refuse(r: Form.Refusal): D = problem(r.code, r.message, r.parameters)

  private def refuseAt(key: Any, r: Form.Refusal): D = problemAt(key, r.code, r.message, r.parameters)

  /** A case of 9.2 that the rules either report or ignore and note. */
  private def ignored(strict: Boolean, code: String, message: String, parameters: Map[String, Any]): Unit =
    if strict then problems += new Problem(here(), code, message, parameters)
    else notes += new Note(here(), code, message, parameters)

  /** A problem since `from` at a key of the object being decoded: at the depth `depth`, which the key's own path has. */
  private def direct(from: Int, depth: Int): Boolean =
    var i = from
    while i < problems.size do
      if problems(i).path.size == depth then return true
      i += 1
    false

  private def subjectOf(o: AnyRef, path: Vector[Any], all: Boolean): Subject =
    val s = byObject.nn.get(o)
    if s != null then s
    else
      val n = new Subject(o, path, all)
      byObject.nn.put(o, n)
      subjects.nn += n
      n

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
        val p0 = problems.size
        val t  = unwrap(target)
        val b  = form.bindingFor(t)
        if b == null then
          val why = form.notAdmitted(t)
          problem("not-described", if why != null then why else s"${t.getClass.getName} is not described by Scala EE Reflection, or not a class this position admits", Map("class" -> t.getClass.getName))
        else if b.immutableValue then
          problem("read-only", s"${b.typeName} is immutable: a merge has no place to put the rebuilt value; read creates one (6.6)", Map("reason" -> "immutable", "class" -> b.typeName))
        else
          o.get(typeKey) match
            case Some(Json.Str(name)) if name != b.typeName =>
              problemAt(typeKey, "type-change", s"the target is a ${b.typeName}, the document names $name (6.7)", Map("class" -> b.typeName, "name" -> name))
            case Some(Json.Str(_)) | None => ()
            case Some(other)              => refuseAt(typeKey, Form.refusal("a string", "string", other))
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
          // A place below that names the root's identity is the root (Q-J16).
          val ps = rootPlaces(b, o, if state == ObjectState.Existing then b.identityOf(t) else documentIdentity(b, o))
          if ps != null then
            ps.d = new DExisting(t)
            ps.bind(o)
          mergeInto(t, b, o, node.forClass(b.descriptor), config.access.root(t, b.model, state), state == ObjectState.New, null)
          // The root's identity or type key at fault: the document is not about this object, which is not validated.
          if validating && direct(p0, 1) then subjectOf(t, Vector.empty, state == ObjectState.New).skip = true
      case other => refuse(Form.refusal("an object", "object", other))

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
            if b == null then DFailed else createNew(o, b, node, null, null, null, rootPlaces(b, o, documentIdentity(b, o)))
          case Json.Null => problem("null-not-allowed", "null for the root, which is not optional", Map("position" -> "root"))
          case other     => refuse(Form.refusal("an object", "object", other))
      case other => decodeForm(json, other, null, node, null, null, null, ownerNew = true)
    newRoot

  // ---------------------------------------------------------------------------------------------------------------
  // One object per class and identity (9.4, Q-J16)

  /** The position of `b`'s identity `id` in `places`, its size for a new one. */
  private def placeOf(b: BindingImpl, id: Any): Int =
    if identities == null then identities = new ValueIndex(budget)
    identities.nn.add((b, id))

  /** The identity a root object's document gives, decoded; `null` without one or with one of the wrong form, which
    * decoding the root reports.
    */
  private def documentIdentity(b: BindingImpl, o: Json.Obj): Any =
    val idp = b.identityImpl
    if idp == null then null
    else
      o.get(idp.name) match
        case Some(j) =>
          identityOf(idp, j, report = false) match
            case Bad => null
            case x   => x
        case None => null

  /** The places of the root's identity: the root is the first (9.4, rule 2, is unchanged: it is not resolved). */
  private def rootPlaces(b: BindingImpl, o: Json.Obj, id: Any): Places | Null =
    if id == null then null
    else
      val _  = placeOf(b, id) // the first
      val ps = new Places(o, at(), budget)
      places += ps
      ps

  /** The places of `b`'s identity `id` with the one at the current path added, or `null` after the problem
    * `identity-conflict` if this place gives a value that an earlier place gives otherwise.
    */
  private def register(b: BindingImpl, id: Any, o: Json.Obj, idName: String): Places | Null =
    val k = placeOf(b, id)
    if k == places.size then
      places += new Places(o, at(), budget)
      places(k)
    else
      val ps = places(k)
      ps.add(o, at(), idName) match
        case null => ps
        case (path, rel) =>
          val first = text(Vector.from(ArraySeq.unsafeWrapArray(path)) ++ rel)
          rel.foreach(push)
          problem("identity-conflict", s"$first gives ${b.typeName} $id another value: one identity is one object (9.4)", Map("id" -> id, "first" -> first))
          rel.foreach(_ => pop())
          null

  /** A place of an identity whose object exists: the first is decoded into it, a later one gives only the names no
    * earlier one gives (they agree, `register` checked that).
    */
  private def bindExisting(v: AnyRef, vb: BindingImpl, o: Json.Obj, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, ps: Places): D =
    val e = ps.d match
      case x: DExisting => x
      case _ =>
        val x = new DExisting(v)
        ps.d = x
        x
    mergeInto(v, vb, o, node.forClass(vb.descriptor), accessFor(acc, p, v, vb, ObjectState.Existing), isNew = false, ps)
    ps.bind(o)
    e

  /** A later place of an identity the document adds: the names no earlier place gives, for the same new object. */
  private def bindNew(n: DNew, o: Json.Obj, b: BindingImpl, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, ps: Places): D =
    if b.descriptor.kind != ClassKind.Object then
      newFields(n, o, b, node.forClass(b.descriptor), accessFor(acc, p, null, b, ObjectState.New), null, ps)
    ps.bind(o)
    n

  // ---------------------------------------------------------------------------------------------------------------
  // Decoding

  /** The keys of an existing object (9.2): a missing key leaves the property, the rules decide on the others. Names
    * that a place decoded before gives, of those in `given`, are decoded there (Q-J16).
    */
  private def mergeInto(o: AnyRef, b: BindingImpl, json0: Json.Obj, node: ViewNode, acc: ObjectAccess, isNew: Boolean, before: Places | Null): Unit =
    val json      = b.gatherInline(json0, typeKey, accessKey)
    val ownerPath = here()
    val subject   = if validating then subjectOf(o, ownerPath, isNew) else null
    val fields    = json.fields
    val distinct  = json.distinctNames
    var i         = 0
    while i < fields.size do
      val (key, jv) = fields(i)
      if key != typeKey && key != accessKey && (distinct || json.isLast(i)) && (before == null || !before.nn.gives(key)) then
        val p0 = problems.size
        push(key)
        val p = b.propertyImpl(key)
        // Refinement 2: what the caller may neither read nor write does not exist for the caller.
        if p == null || (!acc.mayRead(p.logical) && !writeOnly(p, acc)) then
          ignored(rules.unknownProperty, "unknown-property", s"$key is not a property of ${b.typeName}", Map("property" -> key, "class" -> b.typeName))
        else if !acc.mayRead(p.logical) then
          // Write-only (11.6, point 1; Q-J18): planned without comparing it with the value, which the caller may not see.
          val reason = refusal(o, p, node, acc)
          if reason == 0 then
            candidates += new Candidate(o, ownerPath, p, p.current(o), decodeProperty(jv, p, null, ViewNode.Nothing, acc, o, isNew), undisclosed = true)
          else refusedUnseen(p, reason)
        else if p.isIdentity && (!isNew || noIdentity(jv)) then ()
        // A version is never written; on an existing object a stale one is refused (6.8, Builder.version).
        else if p.isVersion then { if !isNew then version(o, p, jv, acc) }
        // The identity of an existing object never changes (6.8, rule 1): it is the one matching chose, or the root's
        // mismatch. A root declared new takes the document's if the caller may write it (rule 3).
        else
          val below  = if p.isIdentity then ViewNode.All else node.below(p.memberName)
          val reason = refusal(o, p, node, acc)
          if reason == 0 then
            val current = p.current(o)
            candidates += new Candidate(o, ownerPath, p, current, decodeProperty(jv, p, current, below, acc, o, isNew), undisclosed = false)
          else refused(o, p, jv, below, acc, reason)
        if subject != null && direct(p0, depth) then subject.skip = true
        pop()
      i += 1

  /** A version in a document that writes into an existing object (6.8, `Builder.version`; the ORM's request of
    * 2026-12-08): never written; `null` asks nothing; a value other than the current one is `stale` under every input
    * rule, the document having been written against an older state. A value of the wrong form is reported as such.
    */
  private def version(o: AnyRef, p: BoundPropertyImpl, jv: Json, acc: ObjectAccess): Unit =
    if jv != Json.Null then
      val before = problems.size
      val d      = decodeProperty(jv, p, null, ViewNode.Nothing, acc, o, ownerNew = false)
      if problems.size == before then
        val sent = realize(d)
        if !isFailed(sent) then
          val current = p.current(o)
          if !p.same(current, sent) then
            val _ = problem(
              "stale",
              s"${p.name}: the document was written against ${String.valueOf(sent)}, the object is at ${String.valueOf(current)} (6.8)",
              Map("property" -> p.name, "version" -> sent, "current" -> current)
            )

  /** Why a property of an existing object may not be written, or 0 (9.2). */
  private def refusal(o: AnyRef, p: BoundPropertyImpl, node: ViewNode, acc: ObjectAccess): Int =
    if p.ownerPointer then ReadOnly // never read from a document (XR-O6)
    else if !(p.isIdentity || p.always || node.selects(p.memberName)) then NotSelected
    else if !p.input then NotInput
    else if !p.writable then ReadOnly
    else if p.isBound(o) then Bound
    else if !acc.mayWrite(p.logical) then Denied
    else 0

  /** A property the caller may write and not read (11.6, point 1; Q-J18): one that holds no objects and is no identity.
    * Merging into objects would compare them, and an identity is matched against the stored one.
    */
  private def writeOnly(p: BoundPropertyImpl, acc: ObjectAccess): Boolean =
    !p.holdsObjects && !p.isIdentity && acc.mayWrite(p.logical)

  /** A write-only property that may not be written here: the rules decide without refinement 1, whose comparison would
    * tell the caller whether the value equals the stored one.
    */
  private def refusedUnseen(p: BoundPropertyImpl, reason: Int): Unit =
    reason match
      case NotSelected => ignored(rules.notAccepted, "not-accepted", s"${p.name} is not selected by the view", Map("property" -> p.name, "reason" -> "view"))
      case NotInput    => ignored(rules.notAccepted, "not-accepted", s"${p.name} is not bound for input", Map("property" -> p.name, "reason" -> "input"))
      case ReadOnly    => ignored(rules.readOnly, "read-only", readOnly(p), Map("property" -> p.name))
      case Bound       => ignored(rules.bound, "bound", s"${p.name} is bound", Map("property" -> p.name))
      case _           => ignored(rules.denied, "denied", s"${p.name} may not be written", Map("property" -> p.name))

  /** A property that may not be written (9.2): a value equal to the current one asks for nothing (refinement 1), else the
    * rules decide. A property that holds objects is not decoded, which would merge, create and ask the resolver for a
    * write that is refused anyway: its document is compared with its current value as written under the same view.
    */
  private def refused(o: AnyRef, p: BoundPropertyImpl, jv: Json, below: ViewNode, acc: ObjectAccess, reason: Int): Unit =
    val equal =
      if p.holdsObjects then
        val w       = new Writer(new WriteConfig(typeKey, config.typeKeyEverywhere, Inclusion.All, config.unwrapper, config.access), ViewNode.Nothing)
        val written = w.propertyValue(o, p, below, acc)
        written != null && covers(jv, written.nn, typeKey, accessKey)
      else
        quietly(decodeProperty(jv, p, null, below, acc, o, ownerNew = false)) match
          case null => false
          case d    => p.same(p.current(o), realize(d.nn))
    if !equal then
      reason match
        case NotSelected => ignored(rules.notAccepted, "not-accepted", s"${p.name} is not selected by the view", Map("property" -> p.name, "reason" -> "view"))
        case NotInput    => ignored(rules.notAccepted, "not-accepted", s"${p.name} is not bound for input", Map("property" -> p.name, "reason" -> "input"))
        case ReadOnly    => ignored(rules.readOnly, "read-only", readOnly(p), Map("property" -> p.name))
        case Bound       => ignored(rules.bound, "bound", s"${p.name} is bound", Map("property" -> p.name))
        case _           => ignored(rules.denied, "denied", s"${p.name} may not be written", Map("property" -> p.name))

  /** What the read-only case of 9.2 says of `p`. */
  private def readOnly(p: BoundPropertyImpl): String =
    if p.ownerPointer then s"${p.name} points at the owner, which sets it; a document does not (8.5, XR-O6)"
    else s"${p.name} is read-only"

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
            decodeElements(es, p.valueForm, cur, node, acc, p, owner, ownerNew, vector, p.kind == SetK)
          case Json.Null => nullCollection(Vector.empty)
          case other     => refuse(Form.refusal("an array", "array", other))
      case MapK =>
        jv match
          case o: Json.Obj =>
            val cur = if before == null then null else before.asInstanceOf[scala.collection.Map[Any, Any]]
            decodeEntries(o, p.keyForm.nn, p.valueForm, cur, node, acc, p, owner, ownerNew)
          case Json.Null => nullCollection(VectorMap.empty[Any, Any])
          case other     => refuse(Form.refusal("an object", "object", other))
      case _ => decodeForm(jv, p.valueForm, before, node, acc, p, owner, ownerNew)

  private def nullCollection(empty: Any): D =
    if rules.nullCollection then problem("null-not-allowed", "null for a collection", Map("position" -> "collection"))
    else
      notes += new Note(here(), "cleared", "null for a collection: cleared", Map.empty)
      new DValue(empty)

  private def decodeForm(jv: Json, form: Form, current: Any, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean): D =
    form match
      case o: Form.Opt =>
        if jv == Json.Null then new DValue(o.none)
        else
          val inner = o.toOption(current).orNull
          decodeForm(jv, o.inner, inner, node, acc, p, owner, ownerNew) match
            case v: DValue => new DValue(o.some(v.v))
            case DFailed   => DFailed
            case d         => new DSome(d, o)
      case r: Form.Ref => decodeRef(jv, r, current, p, owner)
      case _ if jv == Json.Null && (form ne Form.AnyJson) => problem("null-not-allowed", "null for a property that is not optional", Map("position" -> "property"))
      case l: Form.Leaf =>
        l.decode(jv) match
          case Right(v)            => new DValue(v)
          case Left(r)            => refuse(r)
      case o: Form.Obj =>
        val cur = current.asInstanceOf[AnyRef]
        decodeObject(jv, o, if cur == null then null else unwrap(cur), null, node, acc, p, owner, ownerNew, element = false)
      case c: Form.Coll =>
        jv match
          case Json.Arr(es) =>
            val it  = c.iterable(current)
            val cur = if it == null then Vector.empty[Any] else it.toVector
            decodeElements(es, c.element, cur, node, acc, p, owner, ownerNew, v => c.build(v), c.kind == Form.CollKind.Set)
          case other => refuse(Form.refusal("an array", "array", other))
      case m: Form.MapF =>
        jv match
          case o: Json.Obj =>
            val cur = current match
              case mm: scala.collection.Map[?, ?] => mm.asInstanceOf[scala.collection.Map[Any, Any]]
              case _                              => null
            decodeEntries(o, m.key, m.value, cur, node, acc, p, owner, ownerNew)
          case other => refuse(Form.refusal("an object", "object", other))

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
        case Left(r) =>
          keys(i) = k
          values(i) = refuse(r)
        case Right(key) =>
          keys(i) = key
          val cur = if current == null then null else current.getOrElse(key, null)
          values(i) = decodeForm(jv, valueForm, cur, node, acc, p, owner, ownerNew)
      pop()
      i += 1
    new DMap(keys, values, ValueIndex.superseded(keys, budget), vectorMap)

  /** Elements (9.5): identified objects by identity, embedded objects by position, values decoded anew. */
  private def decodeElements(es: Vector[Json], element: Form, current: Vector[Any], node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean, build: Vector[Any] => Any, dedups: Boolean): D =
    val n   = es.size
    val out = new Array[D](n)
    element match
      case r: Form.Ref =>
        // A reference the target holds with the same identity is kept: it asks for nothing (9.2, refinement 1).
        val byId: java.util.HashMap[Any, Any] | Null =
          if current.isEmpty then null
          else
            val m = new java.util.HashMap[Any, Any]()
            current.foreach { e =>
              val id = r.idOf(e)
              if id != null then m.put(id, e)
            }
            m
        var i = 0
        while i < n do
          push(i)
          val cur: Any =
            if byId == null then null
            else
              peekReference(es(i), r) match
                case null => null
                case id   => byId.nn.get(id)
          out(i) = decodeRef(es(i), r, cur, p, owner)
          pop()
          i += 1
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
        val seen = new ValueIndex(budget)
        var i    = 0
        while i < n do
          push(i)
          val docId = peekIdentity(es(i), o)
          out(i) =
            if docId != null && { val known = seen.size; seen.add(docId) < known } then problem("duplicate-identity", s"$docId occurs twice in one array (9.5)", Map("id" -> docId))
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

  /** The identity a reference in the document names, for matching; nothing is reported here. */
  private def peekReference(j: Json, r: Form.Ref): Any = j match
    case bare @ (_: Json.Str | _: Json.Num) =>
      identityOf(r.identity, bare, report = false) match
        case Bad => null
        case x   => x
    case o: Json.Obj =>
      o.get(r.identity.name) match
        case Some(v) =>
          identityOf(r.identity, v, report = false) match
            case Bad => null
            case x   => x
        case None => null
    case _ => null

  /** A reference (8.4, XR-O4). `null` is the empty reference. An object names its target by the identity alone, and the
    * resolver answers it in its rounds like any identity (9.4): `Existing` gives a reference to the object, `New` the
    * problem `reference-not-found`, since a document does not create the target of a reference, `Refused` the problem
    * `reference-refused`. The same identity as the reference held, `current`, asks for nothing (9.2, refinement 1). The
    * document never merges into the target: a key beside the identity and the type key is `not-accepted`, which the
    * rules note or refuse. Since 1.1 (the ORM's F-W7-1) a bare identity, a string or a number, is read as an object with
    * that identity alone, the form the ORM's 1.0 codec wrote; a problem with it is at the reference's position.
    */
  private def decodeRef(jv: Json, r: Form.Ref, current: Any, p: BoundPropertyImpl | Null, owner: AnyRef | Null): D =
    jv match
      case Json.Null => new DValue(r.adapter.empty)
      case bare @ (_: Json.Str | _: Json.Num) =>
        r.check()
        val declared = r.target.declaredClass
        if noIdentity(bare) then
          problem("reference-not-found", s"a reference names an existing ${declared.name} by its identity; without one it would be new, and a document does not create the target of a reference (8.4)", Map("class" -> declared.name))
        else
          identityOf(r.identity, bare, report = true) match
            case Bad => DFailed
            case id  => ask(id, declared, r, current, p, owner)
      case o: Json.Obj =>
        r.check()
        val idp                         = r.identity
        var actual: ClassDescriptor[?] = r.target.declaredClass
        var bad                        = false
        o.get(typeKey) match
          case Some(Json.Str(name)) =>
            r.target.bindingNamed(name) match
              case Some(b) => actual = b.descriptor
              case None =>
                if rules.unknownType == UnknownType.Declared then
                  push(typeKey)
                  notes += new Note(here(), "unknown-subtype", s"${r.target.unknownSubtype(name)}, read as ${r.target.declaredClass.name} (6.7)", Map("name" -> name, "readAs" -> r.target.declaredClass.name))
                  pop()
                else
                  problemAt(typeKey, "unknown-subtype", s"${r.target.unknownSubtype(name)} (6.7)", Map("name" -> name))
                  bad = true
          case Some(other) =>
            refuseAt(typeKey, Form.refusal("a string", "string", other))
            bad = true
          case None => ()
        val fields = o.fields
        var i      = 0
        while i < fields.size do
          val k = fields(i)._1
          if k != typeKey && k != accessKey && k != idp.name && o.isLast(i) then
            push(k)
            ignored(rules.notAccepted, "not-accepted", s"$k belongs to the target, which a document does not change through a reference (8.4)", Map("property" -> k, "reason" -> "reference"))
            pop()
          i += 1
        val idJson = o.get(idp.name)
        if idJson.isEmpty || noIdentity(idJson.get) then
          problem("reference-not-found", s"a reference names an existing ${actual.name} by its identity; without one it would be new, and a document does not create the target of a reference (8.4)", Map("class" -> actual.name))
        else
          push(idp.name)
          val id = identityOf(idp, idJson.get, report = true)
          pop()
          if id == Bad || bad then DFailed
          else ask(id, actual, r, current, p, owner)
      case other => refuse(Form.refusal(s"null, an identity or an object with the identity of ${r.target.declaredClass.name} (a reference)", "reference", other, "type" -> r.target.declaredClass.name))

  /** A reference's identity `id`, of the class `actual` its document names: the held reference where it has the same
    * identity, else a question to the resolver in its rounds (8.4).
    */
  private def ask(id: Any, actual: ClassDescriptor[?], r: Form.Ref, current: Any, p: BoundPropertyImpl | Null, owner: AnyRef | Null): D =
    if current != null && r.idOf(current) == id then
      // The same target: nothing to ask. A type key that names another class than a loaded target's is still a
      // class change (6.7); an unloaded target's class is not known here and not asked for.
      r.adapter.loaded(current) match
        case Some(t) if !actual.isInstance(unwrap(t)) =>
          val vb = r.target.bindingFor(unwrap(t))
          problemAt(typeKey, "type-change", s"the reference names a ${actual.name}, and $id is a ${if vb == null then unwrap(t).getClass.getName else vb.typeName} (6.7)", Map("class" -> (if vb == null then unwrap(t).getClass.getName else vb.typeName), "name" -> actual.name))
        case _ => new DValue(current)
    else
      val req     = new ReferenceRequest(r.target.declaredClass, actual, id, None, Option(owner), if p == null then None else Some(p.logical), here())
      val pending = new DPending(req, r.target, null, ViewNode.Nothing)
      queue += pending -> { (answer: Resolution) =>
        setPath(req.path)
        pending.answer = answer match
          case Resolution.Existing(found) => referenceTo(found, req, r)
          case Resolution.New =>
            problem("reference-not-found", s"no ${actual.name} with this identity: a reference names an existing object, and a document does not create one (8.4)", Map("id" -> id, "class" -> actual.name))
          case Resolution.Refused(reason) => problem("reference-refused", "the reference was refused", Map("reason" -> reason))
          case null                       => throw IllegalStateException(s"the resolver answered null for $req (9.4)")
        clearPath()
      }
      pending

  /** The reference an answer `Existing` gives (8.4): to the object, an instance of the target's class with the requested
    * identity; or the answer itself where it is a reference to that identity, which a resolver builds when it accepts the
    * identity without loading the target. An `IllegalStateException` if it breaks the contract (9.4, rule 6).
    */
  private def referenceTo(found: AnyRef | Null, req: ReferenceRequest, r: Form.Ref): D =
    if found == null then throw IllegalStateException(s"the resolver answered Existing(null) for $req (9.4, rule 6)")
    if r.adapter.referenceClass.isInstance(found) then
      if r.idOf(found) != req.id then
        throw IllegalStateException(s"the resolver answered a reference to ${String.valueOf(r.idOf(found))} for $req (9.4, rule 6)")
      new DValue(found)
    else
      val v  = unwrap(found)
      val vb = r.target.bindingFor(v)
      if vb == null || !r.target.declaredClass.isInstance(v) || vb.identityOf(v) != req.id then
        throw IllegalStateException(s"the resolver answered a ${v.getClass.getName} with the identity ${if vb == null then "?" else String.valueOf(vb.identityOf(v))} for $req (9.4, rule 6)")
      if !req.actual.isInstance(v) then
        problemAt(typeKey, "type-change", s"the reference names a ${req.actual.name}, and ${req.id} is a ${vb.typeName} (6.7)", Map("class" -> vb.typeName, "name" -> req.actual.name))
      else new DValue(r.adapter.of(v))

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
            case Left(r) =>
              if report then refuse(r)
              Bad
        case _ => Bad

  /** The class of an object in the document (6.7): the type key's, the only one, or that of `fallback`, the object held
    * at the position, which a client sends back without the type key. Under `UnknownType.Declared` an unknown or missing
    * key is read as a concrete declared class, noted.
    */
  private def bindingByKey(o: Json.Obj, form: Form.Obj, fallback: AnyRef | Null): BindingImpl | Null =
    o.get(typeKey) match
      case Some(Json.Str(name)) =>
        form.bindingNamed(name) match
          case Some(b) => b
          case None =>
            val declared = declaredFor(form)
            if declared != null then
              push(typeKey)
              notes += new Note(here(), "unknown-subtype", s"${form.unknownSubtype(name)}, read as ${form.declaredClass.name} (6.7)", Map("name" -> name, "readAs" -> form.declaredClass.name))
              pop()
              declared
            else
              problemAt(typeKey, "unknown-subtype", s"${form.unknownSubtype(name)} (6.7)", Map("name" -> name))
              null
      case Some(other) =>
        refuseAt(typeKey, Form.refusal("a string", "string", other))
        null
      case None =>
        if !form.polymorphic then form.onlyBinding
        else if fallback != null then
          val b = form.bindingFor(fallback)
          if b == null then problem("not-described", s"${fallback.getClass.getName} is not a class this position admits", Map("class" -> fallback.getClass.getName))
          b
        else
          val declared = declaredFor(form)
          if declared != null then
            notes += new Note(here(), "missing-type", s"${form.declaredClass.name} without $typeKey, read as ${form.declaredClass.name} (6.7)", Map("class" -> form.declaredClass.name, "key" -> typeKey, "readAs" -> form.declaredClass.name))
            declared
          else
            problem("missing-type", s"${form.declaredClass.name} needs $typeKey here (6.7)", Map("class" -> form.declaredClass.name, "key" -> typeKey))
            null

  /** The declared class's binding where the rules read an unknown or missing type key as it and it is concrete. */
  private def declaredFor(form: Form.Obj): BindingImpl | Null =
    if rules.unknownType == UnknownType.Declared then form.concreteDeclaredBinding else null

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
              problemAt(typeKey, "type-change", s"an object does not change its class: ${b.typeName} named for a ${h.getClass.getSimpleName} (6.7)", Map("class" -> h.getClass.getSimpleName, "name" -> b.typeName))
            else
              val ps = register(b, docId, o, idp.nn.name)
              if ps == null then DFailed else request(o, form, b, docId, h, node, acc, p, owner, ownerNew, ps)
          else if current != null && (form.bindingFor(current) eq b) then
            if b.identityImpl != null && b.identityOf(current) != null then
              createNew(o, b, node, acc, p, null, null) // rule 3: an object without an identity is new
            else if b.immutableValue then createNew(o, b, node, acc, p, if element then null else current, null)
            else
              val state = if ownerNew then ObjectState.New else ObjectState.Existing
              val a     = accessFor(acc, p, current, b, state)
              mergeInto(current, b, o, node.forClass(b.descriptor), a, ownerNew, null)
              new DExisting(current)
          else createNew(o, b, node, acc, p, null, null)
      case Json.Null => problem("null-not-allowed", "null for a property that is not optional", Map("position" -> "property"))
      case other     => refuse(Form.refusal("an object", "object", other))

  /** An identity for the resolver (9.4); decoding below it continues with its answer, in the next round. Every place
    * is asked (rule 1); the places of one class and identity are one object (Q-J16): one that an answer names as
    * existing, else the one the first `New` creates.
    */
  private def request(o: Json.Obj, form: Form.Obj, b: BindingImpl, id: Any, held: AnyRef | Null, node: ViewNode, acc: ObjectAccess | Null, p: BoundPropertyImpl | Null, owner: AnyRef | Null, ownerNew: Boolean, ps: Places): D =
    val req = new ReferenceRequest(form.declaredClass, b.descriptor, id, Option(held), Option(owner), if p == null then None else Some(p.logical), here())
    val pending = new DPending(req, form, ps, node)
    def typeChange(vb: BindingImpl): D =
      problemAt(typeKey, "type-change", s"an object does not change its class: ${b.typeName} named for a ${vb.typeName} (6.7)", Map("class" -> vb.typeName, "name" -> b.typeName))
    def existing(v: AnyRef): D =
      // The contract is the declared class and the identity; a class other than the one named is `type-change`.
      val vb = form.bindingFor(v).nn
      if o.contains(typeKey) && (vb ne b) then typeChange(vb)
      else bindExisting(v, vb, o, node, acc, p, ps)
    queue += pending -> { (answer: Resolution) =>
      setPath(req.path)
      pending.answer = answer match
        case Resolution.Existing(found) =>
          val v = checked(found, req, form)
          ps.d match
            case n: DNew =>
              val first = text(n.path)
              problem("identity-conflict", s"${b.typeName} $id is new at $first and existing here: one identity is one object (9.4)", Map("id" -> id, "first" -> first))
            case e: DExisting if !(e.obj eq v) =>
              // Another object than an earlier answer named: the resolver's, merged into on its own.
              val vb = form.bindingFor(v).nn
              if o.contains(typeKey) && (vb ne b) then typeChange(vb)
              else
                mergeInto(v, vb, o, node.forClass(vb.descriptor), accessFor(acc, p, v, vb, ObjectState.Existing), isNew = false, null)
                new DExisting(v)
            case _ => existing(v)
        case Resolution.New =>
          ps.d match
            case n: DNew      => bindNew(n, o, b, node, acc, p, ps)
            case e: DExisting => existing(e.obj)
            case _ =>
              val early = ps.early
              if early != null then existing(early) else createNew(o, b, node, acc, p, null, ps)
        case Resolution.Refused(reason) => problem("reference-refused", "the reference was refused", Map("reason" -> reason))
        case null                       => throw IllegalStateException(s"the resolver answered null for $req (9.4)")
      clearPath()
    }
    pending

  /** The object of an answer `Existing`, unwrapped; an `IllegalStateException` if it breaks the contract (9.4, rule 6). */
  private def checked(found: AnyRef | Null, req: ReferenceRequest, form: Form.Obj): AnyRef =
    if found == null then throw IllegalStateException(s"the resolver answered Existing(null) for $req (9.4, rule 6)")
    val v  = unwrap(found)
    val vb = form.bindingFor(v)
    if vb == null || !form.declaredClass.isInstance(v) || vb.identityOf(v) != req.id then
      throw IllegalStateException(s"the resolver answered a ${v.getClass.getName} with the identity ${if vb == null then "?" else String.valueOf(vb.identityOf(v))} for $req (9.4, rule 6)")
    v

  /** A new object (6.6, 9.3), or the rebuild of the immutable value `base`: what the document gives, checked by the
    * rules; constructed after the rounds, children first. With `ps` it is the object of an identity's places (Q-J16),
    * whose later places add what they give: its required properties are checked after the rounds.
    */
  private def createNew(o: Json.Obj, b: BindingImpl, node: ViewNode, parent: ObjectAccess | Null, p: BoundPropertyImpl | Null, base: AnyRef | Null, ps: Places | Null): D =
    if !b.creatable then
      return problem(
        "construction-failed",
        s"${b.descriptor.name} cannot be created: ${if Bindings.isConcrete(b.descriptor) then "Reflection describes no primary constructor" else "it is abstract"} (6.6)",
        Map("class" -> b.typeName)
      )
    val state = if base == null then ObjectState.New else ObjectState.Existing
    val a     = accessFor(parent, p, base, b, state)
    val n     = new DNew(b, at(), base)
    if ps != null then
      ps.d = n
      ps.bind(o)
    if b.descriptor.kind == ClassKind.Object then return n
    if validating then subjects.nn += n
    newFields(n, o, b, node.forClass(b.descriptor), a, base, null)
    if base == null then
      if ps == null then required(n) else waiting += n
      if !b.immutableValue then created += n
    n

  /** The properties a new object takes from the document at one place, but for the names an earlier of `places` gives. */
  private def newFields(n: DNew, o0: Json.Obj, b: BindingImpl, nodeC: ViewNode, a: ObjectAccess, base: AnyRef | Null, earlier: Places | Null): Unit =
    val o        = b.gatherInline(o0, typeKey, accessKey)
    val fields   = o.fields
    val distinct = o.distinctNames
    var i        = 0
    while i < fields.size do
      val (key, jv) = fields(i)
      if key != typeKey && key != accessKey && (distinct || o.isLast(i)) && (earlier == null || !earlier.nn.gives(key)) then
        val p0 = problems.size
        push(key)
        val bp = b.propertyImpl(key)
        if bp == null || (!a.mayRead(bp.logical) && !writeOnly(bp, a)) then
          ignored(rules.unknownProperty, "unknown-property", s"$key is not a property of ${b.typeName}", Map("property" -> key, "class" -> b.typeName))
        else if base != null && !a.mayRead(bp.logical) then
          // A rebuilt value's write-only property (11.6, point 1): taken without comparing, or refused unseen.
          val reason = createRefusal(bp, nodeC, a)
          if reason == 0 then n.fields += bp -> decodeProperty(jv, bp, null, ViewNode.Nothing, a, null, ownerNew = true)
          else refusedUnseen(bp, reason)
        // An identity of `null` or `""` is "no identity yet" (6.8, rule 4): the class's own value stays.
        else if bp.isIdentity && (base != null || noIdentity(jv)) then ()
        // A new or rebuilt object keeps its own version (6.8, Builder.version).
        else if bp.isVersion then ()
        else
          val below  = if bp.isIdentity then ViewNode.All else nodeC.below(bp.memberName)
          val reason = createRefusal(bp, nodeC, a)
          if reason == 0 then
            val before = if base == null then null else bp.current(base)
            n.fields += bp -> decodeProperty(jv, bp, before, below, a, null, ownerNew = true)
          else if base != null then refused(base, bp, jv, below, a, reason)
          else
            reason match
              case NotSelected => ignored(rules.notAccepted, "not-accepted", s"${bp.name} is not selected by the view", Map("property" -> bp.name, "reason" -> "view"))
              case NotInput    => ignored(rules.notAccepted, "not-accepted", s"${bp.name} is not bound for input", Map("property" -> bp.name, "reason" -> "input"))
              case ReadOnly    => ignored(rules.readOnly, "read-only", readOnly(bp), Map("property" -> bp.name))
              case _           => ignored(rules.denied, "denied", s"${bp.name} may not be written", Map("property" -> bp.name))
        if validating && direct(p0, depth) then n.skip = true
        pop()
      i += 1

  /** `required` for each constructor parameter without a default that the document does not give (6.6). */
  private def required(n: DNew): Unit =
    val b        = n.binding
    val required = b.ctorRequired
    var j        = 0
    while j < required.length do
      val bp = b.ctorBound(required(j))
      if bp == null || n.indexOf(bp) < 0 then
        val name = if bp == null then b.ctorParams(required(j)).name else bp.name
        problemAt(name, "required", s"${b.typeName} needs $name (6.6)", Map("property" -> name, "class" -> b.typeName))
        n.failed = true
      j += 1

  /** Why a property of an object being created may not be taken from the document, or 0 (6.6, 9.2). */
  private def createRefusal(p: BoundPropertyImpl, node: ViewNode, acc: ObjectAccess): Int =
    if p.ownerPointer then ReadOnly // never read from a document (XR-O6)
    else if !(p.isIdentity || p.always || node.selects(p.memberName)) then NotSelected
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
      val as = answers.toIndexedSeq
      // An identity that an answer of the round names as existing is that object at each of its places (Q-J16), also
      // at one answered `New` before it.
      var i = 0
      while i < batch.size do
        as(i) match
          case Resolution.Existing(found) =>
            val pd = batch(i)._1
            val ps = pd.places
            if ps != null && ps.d == null && ps.early == null then ps.early = checked(found, pd.request, pd.form)
          case _ => ()
        i += 1
      found(batch, as)
      i = 0
      while i < batch.size do
        batch(i)._2(as(i))
        i += 1
    // The places of an identity are all decoded: what a new object still lacks is missing.
    var k = 0
    while k < waiting.size do
      setPath(waiting(k).path)
      required(waiting(k))
      k += 1
    clearPath()

  /** The access control's turn after a round (11.6, point 2): the objects the round's answers name as existing, before
    * any of them is asked about, each with what the call reaches below its place. Answers that break the contract are
    * left out here; their continuation reports them.
    */
  private def found(batch: Vector[(DPending, Resolution => Unit)], as: IndexedSeq[Resolution]): Unit =
    val out = Vector.newBuilder[Found]
    var i   = 0
    while i < batch.size do
      as(i) match
        case Resolution.Existing(v) if v != null =>
          val pd = batch(i)._1
          // A reference's target is not merged into, so nothing below it is asked about (8.4).
          if pd.places != null then
            val o  = unwrap(v)
            val vb = pd.form.bindingFor(o)
            if vb != null then out += new Found(o, pd.request, vb, pd.node)
        case _ => ()
      i += 1
    val all = out.result()
    if all.nonEmpty then config.access.found(all)

  /** The value of `d`, or [[Failed]] if a part of it cannot be realized: a decode that failed, an answer that failed, a
    * new object that cannot be built. Without a validator this happens only within a call that already failed.
    */
  private def realize(d: D): Any = d match
    case v: DValue    => v.v
    case e: DExisting => e.obj
    case p: DPending  => realize(p.answer)
    case s: DSome =>
      val x = realize(s.inner)
      if isFailed(x) then Failed else s.opt.some(x)
    case s: DSeq =>
      if s.built != null then return s.built
      val n   = s.elements.length
      val out = new Array[Any](n)
      var i   = 0
      while i < n do
        val x = realize(s.elements(i))
        if isFailed(x) then return Failed
        out(i) = x
        i += 1
      val all = Vector.from(ArraySeq.unsafeWrapArray(out))
      if !s.dedups then s.build(all)
      else
        val again = ValueIndex.repeated(all, budget)
        s.repeated = again
        s.built = s.build(if again == null then all else all.indices.iterator.filterNot(again.nn.get).map(all).toVector)
        s.built
    case m: DMap =>
      val n = m.keys.length
      val b = Vector.newBuilder[(Any, Any)]
      b.sizeHint(n)
      var i = 0
      while i < n do
        val x = realize(m.values(i))
        if isFailed(x) then return Failed
        b += m.keys(i) -> x
        i += 1
      m.build(b.result())
    case n: DNew => construct(n)
    case DFailed => Failed

  /** Constructs a new object (6.6): constructor parameters from the document, else their defaults, else `None` or
    * empty; then the rest, written into the new object directly. A rebuilt value equal to its base is the base. The
    * rest is realized once the object exists, so that a cycle through it closes on the object; a cycle through a
    * constructor parameter cannot be constructed: the problem `cycle` (Q-J16). [[Failed]] if the object cannot be built.
    */
  private def construct(n: DNew): Any =
    if n.failed then return Failed
    if n.done then
      if n.building then
        cycle(n)
        return Failed
      return if n.built == null then Failed else n.built
    n.done = true
    val b = n.binding
    if b.descriptor.kind == ClassKind.Object then
      n.built = b.descriptor.asInstanceOf[ObjectDescriptor[Any]].instance.asInstanceOf[AnyRef]
      return n.built
    val k      = n.fields.size
    val params = b.ctorParams
    val passed = new Array[Boolean](k)
    var j      = 0
    while j < params.length do
      val bp = b.ctorBound(j)
      if bp != null then
        val f = n.indexOf(bp)
        if f >= 0 && (bp.kind == Plain || !params(j).hasDefault || !bp.writable) then passed(f) = true
      j += 1
    val values = new Array[Any](k)
    n.building = true
    var i = 0
    while i < k && !n.failed do
      if passed(i) then
        values(i) = realize(n.fields(i)._2)
        if isFailed(values(i)) then n.failed = true
      i += 1
    n.building = false
    if n.failed then return Failed
    // By position: a parameter without a value takes its default (Reflection 7.3).
    val args = new Array[Any](params.length)
    j = 0
    while j < params.length do
      val bp = b.ctorBound(j)
      val f  = if bp == null then -1 else n.indexOf(bp)
      args(j) =
        if f >= 0 then if passed(f) then bp.argument(values(f)) else Arguments.Omitted
        else if n.base != null && bp != null then bp.argument(bp.current(n.base))
        else if !params(j).hasDefault && b.ctorEmpty(j).isDefined then bp.argument(b.ctorEmpty(j).get)
        else Arguments.Omitted
      j += 1
    val obj =
      try b.descriptor.primaryConstructor.get.newInstanceWith(Arguments(ArraySeq.unsafeWrapArray(args)*)).asInstanceOf[AnyRef]
      catch
        case e: IllegalArgumentException =>
          setPath(n.path)
          problem("construction-failed", String.valueOf(e.getMessage), Map("class" -> b.typeName, "reason" -> String.valueOf(e.getMessage)))
          clearPath()
          null
    if obj == null then
      n.failed = true
      return Failed
    n.built = obj
    i = 0
    while i < k && !n.failed do
      if !passed(i) then
        val v = realize(n.fields(i)._2)
        if isFailed(v) then n.failed = true
        else n.fields(i)._1.write(obj, v)
      i += 1
    if n.failed then return Failed
    if n.base != null && obj == n.base then n.built = n.base
    n.built

  private def cycle(n: DNew): Unit =
    if !cyclic then
      cyclic = true
      setPath(n.path)
      problem("cycle", s"a new ${n.binding.typeName} refers to itself through constructor parameters: it cannot be constructed (9.4)", Map("class" -> n.binding.typeName))
      clearPath()

  /** The plan (9.2, 9.7): per candidate the value the document asks for; equal to the current one, it asks for nothing.
    * Then the validation of every object written into or created (10.1), and what was created and nothing places (9.3).
    *
    * With a validator the plan is made also when phase 1 found problems, from what could be realized, so that the
    * objects whose own keys decoded are validated and their violations reported with the other problems; nothing of it
    * is returned. Without one a call that failed stops here.
    */
  def finish[T](root: () => T): PreparedChange[T] =
    val validator = config.validator
    if failed && validator == null then return result(null.asInstanceOf[T], Vector.empty, Vector.empty)
    val target = root()
    place(newRoot)
    val plan = Vector.newBuilder[PlannedChange]
    var i    = 0
    while i < candidates.size && (validating || !failed) do
      val c       = candidates(i)
      val decoded = realize(c.decoded)
      if isFailed(decoded) then
        // One of the object's own keys asks for a value that does not exist: the object is not validated.
        if validating then byObject.nn.get(c.owner).skip = true
      else
        var old: Set[Any] | Null = null
        // A set holder keeps the elements it keeps in place and appends new ones (Prop. 7.5): the plan says what it will hold.
        val after =
          if c.property.kind != SetK then decoded
          else
            val was = c.before.asInstanceOf[Vector[Any]]
            val now = decoded.asInstanceOf[Vector[Any]]
            val in  = now.toSet
            old = was.toSet
            was.filter(in.contains) ++ now.filterNot(old.nn.contains)
        if c.undisclosed || !c.property.same(c.before, after) then
          plan += new PlannedChange(c.owner, c.ownerPath, c.property, c.before, after, config.show, c.undisclosed)
          if validating then byObject.nn.get(c.owner).changes += c.property.memberName -> after
          c.decoded match
            case s: DSeq if old != null => placeElements(s, old)
            case d                      => place(d)
      i += 1
    if validator != null then validateAll(validator)
    if failed then return result(null.asInstanceOf[T], Vector.empty, Vector.empty)
    val kept = Vector.newBuilder[AnyRef]
    for n <- created if n.built != null do
      if n.placed then kept += n.built.nn
      else notes += new Note(n.path, "not-placed", s"created and not placed: ${config.show(n.built)}", Map("class" -> n.binding.typeName))
    result(target, plan.result(), kept.result())

  /** The calls of 10.1, in the order phase 1 met the objects; each call's problems at the object's position (10.4). An
    * existing object with planned writes, or one the caller declared new, gets `validateChanges`; an object phase 1
    * created and the plan places gets `validate`, and a rebuilt value `validateChanges` with what the document gives
    * it. An object with a problem at one of its own keys is not validated: its constraints would judge a state the
    * document does not describe.
    */
  private def validateAll(v: ObjectValidator): Unit =
    val groups = config.groups
    var i      = 0
    while i < subjects.nn.size do
      subjects.nn(i) match
        case s: Subject =>
          if !s.skip && (s.all || s.changes.nonEmpty) then
            val scope = if s.all then ValidationScope.All else config.scope
            report(s.path, v.validateChanges(s.obj, VectorMap.from(s.changes), scope, groups))
        case n: DNew =>
          if n.placed && !n.failed && !n.skip && n.built != null then
            val obj = n.built.nn
            if n.base == null then report(n.path, v.validate(obj, groups))
            else
              val gives = VectorMap.newBuilder[String, Any]
              var k     = 0
              while k < n.fields.size do
                gives += n.fields(k)._1.memberName -> realize(n.fields(k)._2)
                k += 1
              report(n.path, v.validateChanges(obj, gives.result(), config.scope, groups))
        case _ => ()
      i += 1

  private def report(at: Vector[Any], found: Seq[Problem]): Unit =
    val it = found.iterator
    while it.hasNext do problems += it.next().under(at)

  /** Marks the objects created in `d` that its value holds, as `realize` built it (9.3): a set keeps the first of equal
    * elements, a map the last value of a key, and a rebuilt value equal to its base is the base. Walks the decoded
    * document, not the objects, so that nothing is hashed by identity.
    */
  private def place(d: D): Unit = d match
    case n: DNew =>
      if !n.placed && !n.failed && n.built != null && !(n.base != null && (n.built eq n.base)) then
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
        if m.superseded == null || !m.superseded.nn.get(i) then place(m.values(i))
        i += 1
    case _ => ()

  /** The elements of `s` its collection keeps, without those equal to one of `old` (a set holder's kept elements). */
  private def placeElements(s: DSeq, old: Set[Any] | Null): Unit =
    val again =
      if !s.dedups then null
      else if s.built != null then s.repeated
      else ValueIndex.repeated(s.elements.toVector.map(realize), budget) // a part of it failed
    var i = 0
    while i < s.elements.length do
      val e = s.elements(i)
      if !s.dedups then place(e)
      else if again == null || !again.nn.get(i) then
        val v = realize(e)
        if !isFailed(v) && (old == null || !old.nn.contains(v)) then place(e)
      i += 1

  private def result[T](target: T, changes: Vector[PlannedChange], made: Vector[AnyRef]): PreparedChange[T] =
    new PreparedChange[T](target, new Problems(problems.toVector).in(config.messages), notes.toVector.map(_.in(config.messages)), changes, made, rounds, requests)

  /** The created root of `prepareNew`, after the rounds; `null` if it cannot be built. */
  def realizeRoot(d: D): Any =
    val x = realize(d)
    if isFailed(x) then null else x

private[mapper] object Reader:
  final val NotSelected = 1
  final val NotInput    = 2
  final val ReadOnly    = 3
  final val Bound       = 4
  final val Denied      = 5

  /** An identity of the wrong form. */
  object Bad

  /** What `realize` gives for a value that cannot be realized. */
  object Failed

  def isFailed(x: Any): Boolean = x.asInstanceOf[AnyRef] eq Failed

  /** `null` or `""` for an identity: "no identity yet" (6.8, rule 4). */
  def noIdentity(j: Json): Boolean = j == Json.Null || j == Json.Str("")

  val vector: Vector[Any] => Any           = v => v
  val vectorMap: Vector[(Any, Any)] => Any = es => VectorMap.from(es)

  def text(path: Vector[Any]): String = if path.isEmpty then "/" else path.mkString("/", "/", "")

  /** A map's key from its string form (6.4). */
  def decodeKey(k: String, form: Form.Leaf): Either[Form.Refusal, Any] =
    if form eq Form.Str then Right(k)
    else
      form.decode(Json.Str(k)) match
        case r @ Right(_) => r
        case l @ Left(_) =>
          if Numbers.isValidLexeme(k) then
            form.decode(Json.Num(k)) match
              case r @ Right(_) => r
              case _            => Left(Form.keyRefusal(k, form))
          else Left(Form.keyRefusal(k, form))

  /** Whether the document `in` asks for nothing beyond `written` (9.2, refinement 1): an object's keys are a subset with
    * equal values (a missing key leaves a property), an array has the same elements, a value is equal. A type key that
    * `written` lacks is not a difference: the position is not polymorphic, and the class is the current one's.
    */
  def covers(in: Json, written: Json, typeKey: String, accessKey: String): Boolean = (in, written) match
    case (a: Json.Obj, b: Json.Obj) =>
      a.fields.forall((k, v) => b.get(k).fold(k == typeKey || k == accessKey)(x => covers(v, x, typeKey, accessKey)))
    case (Json.Arr(xs), Json.Arr(ys)) =>
      xs.size == ys.size && xs.indices.forall(i => covers(xs(i), ys(i), typeKey, accessKey))
    case _ => in == written
