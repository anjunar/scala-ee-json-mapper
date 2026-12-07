package com.anjunar.scalaee.json.mapper.internal

import com.anjunar.scalaee.json.Json

/** The difference of 12.3 (docs/ARCHITECTURE.md): a document that `merge` reads as it would the whole one. It walks the
  * bindings beside the two trees, because only a binding says which keys are identities and type keys and where a
  * collection must be sent whole (E-J3, F-J9).
  *
  * | Position | In the difference |
  * |---|---|
  * | the root | its type key and identity, the properties `always` selects, what follows |
  * | a value that differs | the new value |
  * | an identified object, the same identity | its type key, its identity and what differs below; left out if nothing does |
  * | an identified object replaced, or one without an identity that differs | the new object whole |
  * | a list, set or map in which nothing differs | left out |
  * | a list, set or map in which anything differs | every element: an identified element the baseline holds as its identity and what differs in it, any other whole |
  * | an inlined map in which anything differs | every entry; the map under its own name, empty, where none is left |
  *
  * An object without an identity has no counterpart a document could name, so it is sent whole where it differs; a
  * document states it whole as well. The trees come from the same writer, so equal values have equal text.
  */
private[mapper] final class Tracking(typeKey: String):

  def root(base: Json, now: Json, form: Form, always: ViewNode): Json =
    form match
      case o: Form.Obj =>
        (base, now) match
          case (b: Json.Obj, n: Json.Obj) if sameObject(b, n, o) => obj(b, n, o, always, root = true).getOrElse(n)
          case _                                                  => now
      case other => value(base, now, other).getOrElse(now)

  /** The binding of a written object at `form`: by its type key at a polymorphic position, else the one class. */
  private def bindingOf(n: Json.Obj, form: Form.Obj): BindingImpl | Null =
    if !form.polymorphic then form.onlyBinding
    else
      n.get(typeKey) match
        case Some(Json.Str(name)) => form.bindingNamed(name).orNull
        case _                    => form.concreteDeclaredBinding

  /** Whether two written objects at `form` are one object: the same type key and, if identified, the same identity. */
  private def sameObject(b: Json.Obj, n: Json.Obj, form: Form.Obj): Boolean =
    b.get(typeKey) == n.get(typeKey) && {
      val bind = bindingOf(n, form)
      bind != null && {
        val id = bind.identityImpl
        id == null || b.get(id.name) == n.get(id.name)
      }
    }

  private def identified(n: Json.Obj, form: Form.Obj): Boolean =
    val bind = bindingOf(n, form)
    bind != null && bind.identityImpl != null && n.get(bind.identityImpl.nn.name).exists(_ != Json.Null)

  /** The difference inside one object; `None` where nothing differs and it is not the root. */
  private def obj(b: Json.Obj, n: Json.Obj, form: Form.Obj, always: ViewNode, root: Boolean): Option[Json] =
    val bind = bindingOf(n, form)
    if bind == null then return if b == n then None else Some(n)
    val node    = always.forClass(bind.descriptor)
    val idName  = if bind.identityImpl == null then null else bind.identityImpl.nn.name
    val out     = Vector.newBuilder[(String, Json)]
    var differs = false
    var inlineDiffers = false
    val inlined = Option(bind.inlineInput)
    for (k, v) <- n.fields do
      if k == typeKey || k == idName then out += k -> v
      else
        val p = bind.propertyImpl(k)
        if p == null then
          if inlined.isDefined && !b.get(k).contains(v) then inlineDiffers = true
        else if node.selects(p.memberName) then out += k -> v
        else
          property(b.get(k).getOrElse(Json.Null), v, p) match
            case Some(d) =>
              differs = true
              out += k -> d
            case None => ()
    if inlined.isDefined then
      // An entry the baseline had and the model no longer has is a removal: every entry is sent.
      if b.fields.exists((k, _) => k != typeKey && k != idName && bind.propertyImpl(k) == null && !n.contains(k)) then inlineDiffers = true
      if inlineDiffers then
        differs = true
        val entries = n.fields.filter((k, _) => k != typeKey && k != idName && bind.propertyImpl(k) == null)
        // No entry left: the map is named by its own name, which input reads as the map's whole content (6.9).
        if entries.isEmpty then out += inlined.get.name -> Json.Obj() else entries.foreach(out += _)
    if differs || root then Some(Json.Obj(out.result()*)) else None

  private def property(b: Json, n: Json, p: BoundPropertyImpl): Option[Json] =
    p.kind match
      case BoundPropertyImpl.ListK | BoundPropertyImpl.SetK => array(b, n, p.valueForm)
      case BoundPropertyImpl.MapK                          => map(b, n, p.valueForm)
      case _                                               => value(b, n, p.valueForm)

  private def value(b: Json, n: Json, form: Form): Option[Json] =
    if b == n then None
    else
      form match
        case o: Form.Opt => value(b, n, o.inner)
        case o: Form.Obj =>
          (b, n) match
            case (bo: Json.Obj, no: Json.Obj) if sameObject(bo, no, o) && identified(no, o) => obj(bo, no, o, ViewNode.Nothing, root = false)
            case _                                                                          => Some(n)
        case c: Form.Coll => array(b, n, c.element)
        case m: Form.MapF => map(b, n, m.value)
        case _            => Some(n)

  private def objectForm(f: Form): Form.Obj | Null = f match
    case o: Form.Obj => o
    case o: Form.Opt => objectForm(o.inner)
    case _           => null

  /** An element as the difference sends it: an identified element the baseline holds by its identity, else whole. */
  private def element(e: Json, form: Form, baseline: Iterable[Json]): Json =
    val of = objectForm(form)
    e match
      case no: Json.Obj if of != null && identified(no, of) =>
        baseline.collectFirst { case bo: Json.Obj if sameObject(bo, no, of) => bo } match
          case Some(bo) => obj(bo, no, of, ViewNode.Nothing, root = false).getOrElse(identityOnly(no, of))
          case None     => e
      case _ => e

  private def identityOnly(n: Json.Obj, form: Form.Obj): Json =
    val bind   = bindingOf(n, form)
    val idName = if bind == null || bind.identityImpl == null then null else bind.identityImpl.nn.name
    Json.Obj(n.fields.filter((k, _) => k == typeKey || k == idName)*)

  private def array(b: Json, n: Json, elementForm: Form): Option[Json] =
    if b == n then None
    else
      (b, n) match
        case (Json.Arr(bs), Json.Arr(ns)) => Some(Json.Arr(ns.map(e => element(e, elementForm, bs))))
        case _                            => Some(n)

  private def map(b: Json, n: Json, valueForm: Form): Option[Json] =
    if b == n then None
    else
      (b, n) match
        case (bo: Json.Obj, no: Json.Obj) =>
          Some(Json.Obj(no.fields.map((k, v) => k -> element(v, valueForm, bo.get(k).toList))*))
        case _ => Some(n)
