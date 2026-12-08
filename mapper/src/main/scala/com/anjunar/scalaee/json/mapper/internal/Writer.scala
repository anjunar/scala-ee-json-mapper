package com.anjunar.scalaee.json.mapper.internal

import scala.collection.immutable.VectorBuilder

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{Inclusion, JsonMappingException, Problem, ProblemMessages, Problems}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, ObjectAccess, ObjectState, Unwrapper}

/** What one `write` is configured with. */
private[mapper] final class WriteConfig(
    val typeKey: String,
    val typeKeyEverywhere: Boolean,
    val inclusion: Inclusion,
    val unwrapper: Unwrapper | Null,
    val access: AccessControl,
    /** Only the properties input takes, and identities: the baseline of change tracking (12.2). */
    val inputOnly: Boolean = false,
    /** The name of the access field to add to every object, or `null` for none (13.3). */
    val accessField: String | Null = null,
    /** The language of the problems (14.2; 1.1). */
    val messages: ProblemMessages = ProblemMessages.english
)

/** The walk of docs/ARCHITECTURE.md 8.1: the object graph beside the binding of each object's run-time class, the
  * view's node for the position and the access control's answer for the object. One instance per call; problems are
  * collected and thrown together (14.4).
  */
private[mapper] final class Writer(config: WriteConfig, required: ViewNode):
  import BoundPropertyImpl.*

  private val onPath   = new java.util.ArrayList[AnyRef]()
  private val path     = new java.util.ArrayList[Any]()
  private val problems = new VectorBuilder[Problem]
  private var failed   = false

  /** The fields of an object or the elements of an array while they are written: one growing array per depth of the
    * walk, reused, so that each `Json.Obj` and `Json.Arr` gets a vector of its exact size and the walk allocates no
    * builder per object (18.1, B-J3).
    */
  private final class Frame:
    var items = new Array[AnyRef](16)
    var size  = 0
    def +=(x: AnyRef): Unit =
      if size == items.length then items = java.util.Arrays.copyOf(items, size * 2)
      items(size) = x
      size += 1

  private val frames = new java.util.ArrayList[Frame]()
  private var depth  = 0

  private def open(): Frame =
    if depth == frames.size then frames.add(new Frame)
    val f = frames.get(depth)
    f.size = 0
    depth += 1
    f

  private def close[T](f: Frame): Vector[T] =
    depth -= 1
    val n = f.size
    if n == 0 then Vector.empty
    else
      val exact = java.util.Arrays.copyOf(f.items, n)
      java.util.Arrays.fill(f.items, 0, n, null)
      Vector.from(scala.collection.immutable.ArraySeq.unsafeWrapArray(exact)).asInstanceOf[Vector[T]]

  private def problem(code: String, message: String, parameters: Map[String, Any] = Map.empty): Json =
    failed = true
    problems += new Problem(Vector.from(path.toArray), code, message, parameters)
    Json.Null

  def result(json: Json): Json =
    if failed then throw JsonMappingException(new Problems(problems.result()).in(config.messages))
    json

  /** The value of `p` of `o` as `write` gives it under `node` (9.2, refinement 1); `null` if writing it fails. */
  def propertyValue(o: AnyRef, p: BoundPropertyImpl, node: ViewNode, access: ObjectAccess): Json | Null =
    val v = property(o, p, node, ViewNode.Nothing, access)
    if failed then null else v

  def root(rootValue: Any, form: Form, node: ViewNode): Json =
    form match
      case o: Form.Obj =>
        if rootValue == null then Json.Null
        else
          val obj = unwrap(rootValue.asInstanceOf[AnyRef])
          val b   = o.bindingFor(obj)
          if b == null then notDescribed(obj, o)
          else writeObject(obj, b, o, node, required, config.access.root(obj, b.model, ObjectState.Existing))
      case other => value(rootValue, other, node, required, null, null)

  private def unwrap(o: AnyRef): AnyRef =
    val u = config.unwrapper
    if u == null then o else u.unwrap(o)

  private def notDescribed(o: AnyRef, form: Form.Obj): Json =
    val why = form.notAdmitted(o)
    val message = if why != null then why else s"${o.getClass.getName} is not described by Scala EE Reflection, or not a class this position admits"
    problem("not-described", message, Map("class" -> o.getClass.getName))

  private def onPathContains(o: AnyRef): Boolean =
    var i = 0
    while i < onPath.size do
      if onPath.get(i) eq o then return true
      i += 1
    false

  private def writesTypeKey(b: BindingImpl, at: Form.Obj): Boolean =
    at.polymorphic || config.typeKeyEverywhere && b.inHierarchy

  private def writeObject(o: AnyRef, b: BindingImpl, at: Form.Obj, viewNode: ViewNode, requiredNode: ViewNode, access: ObjectAccess): Json =
    val node = viewNode.forClass(b.descriptor)
    val id   = b.identityImpl
    if onPathContains(o) then
      // 8.5: met again on its own path.
      if id == null then problem("cycle", s"a cycle through ${b.descriptor.name}, which has no identity", Map("class" -> b.descriptor.name))
      else identityOnly(o, b, at, id, access)
    else
      onPath.add(o)
      val fields = open()
      if writesTypeKey(b, at) then fields += config.typeKey -> Json.Str(b.typeName)
      val props = b.ordered
      var i     = 0
      while i < props.length do
        val p = props(i)
        if p.output && p.selectedBy(node) && (!config.inputOnly || p.isIdentity || b.takesInput(p) && p.inputOnCreate) && access.mayRead(p.logical) then
          path.add(p.name)
          p.checkPositions()
          val below = if p.always then ViewNode.All else node.below(p.memberName)
          val req   = requiredNode.below(p.memberName)
          if p.inline then inlineEntries(o, p, below, req, access, fields)
          else
            val v = property(o, p, below, req, access)
            if p.isIdentity || requiredNode.selects(p.memberName) || included(v) then fields += p.name -> v
          path.remove(path.size - 1)
        i += 1
      val af = config.accessField
      if af != null then fields += af -> writableNames(b, node, access)
      onPath.remove(onPath.size - 1)
      new Json.Obj(close(fields))

  /** The access field of 13.3: the JSON names of the bound, selected properties this object writes that input takes on
    * an existing object and the caller may write, in the binding's order. An inlined map's entries are not named.
    */
  private def writableNames(b: BindingImpl, node: ViewNode, access: ObjectAccess): Json =
    val names = Vector.newBuilder[Json]
    for p <- b.ordered do
      if p.output && !p.isIdentity && !p.inline && (p.always || node.selects(p.memberName)) && p.inputOnUpdate &&
        access.mayRead(p.logical) && access.mayWrite(p.logical)
      then names += Json.Str(p.name)
    Json.Arr(names.result())

  /** 8.2: what the inclusion mode leaves out. */
  private def included(v: Json): Boolean = config.inclusion match
    case Inclusion.All     => true
    case Inclusion.NonNull => v != Json.Null
    case Inclusion.NonEmpty =>
      v match
        case Json.Null      => false
        case Json.Str(s)    => s.nonEmpty
        case Json.Bool(b)   => b
        case Json.Arr(xs)   => xs.nonEmpty
        case o: Json.Obj    => o.size > 0
        case _              => true

  /** 6.9: the entries of an inlined map, as fields of the owner. */
  private def inlineEntries(o: AnyRef, p: BoundPropertyImpl, node: ViewNode, req: ViewNode, access: ObjectAccess, into: Frame): Unit =
    val it: Iterator[(Any, Any)] =
      if p.kind == MapK then p.entries(o)
      else
        val m = p.read(o)
        if m == null then Iterator.empty else m.asInstanceOf[Iterable[(Any, Any)]].iterator
    val valueForm = p.valueForm match
      case mf: Form.MapF if p.kind != MapK => mf.value
      case f                               => f
    path.remove(path.size - 1)
    while it.hasNext do
      val (k, x) = it.next()
      val key    = k.asInstanceOf[String]
      path.add(key)
      val v = value(x, valueForm, node, req, access, p)
      if included(v) then into += key -> v
      path.remove(path.size - 1)
    path.add(p.name)

  private def property(o: AnyRef, p: BoundPropertyImpl, node: ViewNode, req: ViewNode, access: ObjectAccess): Json =
    if p.ownerPointer then ownerPointer(p.read(o), p, access)
    else
      p.kind match
        case MapK =>
          val f  = open()
          val it = p.entries(o)
          while it.hasNext do
            val (k, v) = it.next()
            val key    = Form.keyText(k, p.keyForm.nn)
            path.add(key)
            f += key -> value(v, p.valueForm, node, req, access, p)
            path.remove(path.size - 1)
          new Json.Obj(close(f))
        case ListK | SetK =>
          val a  = open()
          val it = p.elements(o)
          var i  = 0
          while it.hasNext do
            path.add(i)
            a += value(it.next(), p.valueForm, node, req, access, p)
            path.remove(path.size - 1)
            i += 1
          Json.Arr(close(a))
        case _ => value(p.read(o), p.valueForm, node, req, access, p)

  /** An owner pointer (8.5, XR-O6): `null` for none, else the owner as a reference, its identity and, at a polymorphic
    * position, its type key, never nested. The owner's identity only if the caller may read it, as for any object.
    */
  private def ownerPointer(v: Any, p: BoundPropertyImpl, access: ObjectAccess): Json =
    val owner = Form.Opt.toOption(v).orNull
    if owner == null then Json.Null
    else
      val at  = p.ownerForm.nn
      val obj = unwrap(owner.asInstanceOf[AnyRef])
      val b   = at.bindingFor(obj)
      if b == null then notDescribed(obj, at)
      else
        p.checkPositions()
        identityOnly(obj, b, at, p.ownerIdentity.nn, access.nested(p.logical, obj, b.model, ObjectState.Existing))

  /** A reference (8.4, XR-O4): `null` for an empty one; its target through the view where the target is loaded and the
    * view continues through the reference (`_.customer.get.get.name`); else the target's identity, `{"id": …}`. A view
    * that selects everything below the reference, `View.all` or a path that ends at it, writes the identity: what lies
    * beyond belongs to another aggregate and is loaded or not. Writing never loads; the baseline of change tracking
    * writes the identity, which is all a document gives a reference.
    */
  private def reference(v: Any, r: Form.Ref, node: ViewNode, req: ViewNode, access: ObjectAccess | Null, p: BoundPropertyImpl | Null): Json =
    val id = r.idOf(v)
    if id == null then Json.Null
    else
      val loaded = if config.inputOnly || !r.expands(node) then None else r.adapter.loaded(v)
      loaded match
        case Some(target) if target != null =>
          value(target, r.target, node.below(r.adapter.targetMember), req.below(r.adapter.targetMember), access, p)
        case _ =>
          val idp = r.identity
          r.check()
          val f   = open()
          path.add(idp.name)
          val encoded =
            try r.identityLeaf.encode(id)
            catch case e: IllegalArgumentException => problem("invalid-value", s"the identity has no JSON form: ${e.getMessage}", Map("reason" -> String.valueOf(e.getMessage)))
          f += idp.name -> encoded
          path.remove(path.size - 1)
          new Json.Obj(close(f))

  /** An object as a reference (8.5): its type key where the position writes it, and its identity if the caller may read
    * it.
    */
  private def identityOnly(o: AnyRef, b: BindingImpl, at: Form.Obj, id: BoundPropertyImpl, access: ObjectAccess): Json =
    val f = open()
    if writesTypeKey(b, at) then f += config.typeKey -> Json.Str(b.typeName)
    if access.mayRead(id.logical) then
      path.add(id.name)
      f += id.name -> property(o, id, ViewNode.All, ViewNode.Nothing, access)
      path.remove(path.size - 1)
    new Json.Obj(close(f))

  private def value(v: Any, form: Form, node: ViewNode, req: ViewNode, access: ObjectAccess | Null, p: BoundPropertyImpl | Null): Json =
    if v == null then Json.Null
    else
      form match
        case l: Form.Leaf =>
          try l.encode(v)
          catch
            case e: IllegalArgumentException =>
              l match
                case _: Form.Codec => problem("invalid-value", s"the codec refused the value: ${e.getMessage}", Map("reason" -> String.valueOf(e.getMessage)))
                case _             => problem("not-finite", s"$v has no JSON form", Map("value" -> v.toString))
        case o: Form.Opt =>
          o.toOption(v) match
            case None    => Json.Null
            case Some(x) => value(x, o.inner, node, req, access, p)
        case o: Form.Obj =>
          val obj = unwrap(v.asInstanceOf[AnyRef])
          val b   = o.bindingFor(obj)
          if b == null then notDescribed(obj, o)
          else
            val nested =
              if access == null then config.access.root(obj, b.model, ObjectState.Existing)
              else access.nested(p.nn.logical, obj, b.model, ObjectState.Existing)
            writeObject(obj, b, o, node, req, nested)
        case r: Form.Ref => reference(v, r, node, req, access, p)
        case c: Form.Coll =>
          val a  = open()
          val it = c.iterable(v).nn.iterator
          var i  = 0
          while it.hasNext do
            path.add(i)
            a += value(it.next(), c.element, node, req, access, p)
            path.remove(path.size - 1)
            i += 1
          Json.Arr(close(a))
        case m: Form.MapF =>
          val f  = open()
          val it = v.asInstanceOf[Iterable[(Any, Any)]].iterator
          while it.hasNext do
            val (k, x) = it.next()
            val key    = Form.keyText(k, m.key)
            path.add(key)
            f += key -> value(x, m.value, node, req, access, p)
            path.remove(path.size - 1)
          new Json.Obj(close(f))
