package com.anjunar.scalaee.json.mapper

import scala.collection.immutable.VectorBuilder

import com.anjunar.scalaee.json.Json

/** A model compared with the document it agreed with last (12.2). Nothing is registered on the model. */
final class Tracked[T] private[mapper] (val model: T, write: () => Json, form: Form, typeKey: String, always: Set[String]):
  private var base: Json = write()
  def baseline: Json     = base
  def reset(): Unit      = base = write()

  /** What differs now, as a document `merge` understands (12.3). */
  def changes: Json      = Tracked.diff(base, write(), form, typeKey, always, root = true).getOrElse(Json.Obj.empty)
  def isChanged: Boolean = base != write()

object Tracked:
  /** The difference of two documents of one form, walked beside the bindings, because the rules of 12.3 depend on what
    * a position is: an identified object keeps its identity and type key, a list, set or map that differs is sent whole
    * (a document states the whole collection, 9.5), with identified elements reduced to their identity and their own
    * differences. `None` if nothing differs.
    */
  def diff(before: Json, now: Json, form: Form, typeKey: String, always: Set[String], root: Boolean): Option[Json] =
    form match
      case o: Form.Obj =>
        (before, now) match
          case (b: Json.Obj, n: Json.Obj) =>
            val binding = n.get(typeKey) match
              case Some(Json.Str(name)) => o.bindingNamed(name).orNull
              case _                    => if o.polymorphic then null else o.onlyBinding
            if binding == null then (if b == n then None else Some(n))
            else
              val idName = if binding.identity == null then null else binding.identity.nn.name
              if idName != null && b.get(idName) != n.get(idName) then Some(n) // another object
              else if idName == null && b.get(typeKey) != n.get(typeKey) then Some(n)
              else
                val f       = new VectorBuilder[(String, Json)]
                var changed = false
                for (k, v) <- n.fields do
                  if k == typeKey || k == idName || (root && always.contains(k)) then f += k -> v
                  else
                    val p = binding.property(k)
                    b.get(k) match
                      case None => f += k -> v; changed = true
                      case Some(old) if p == null => if old != v then { f += k -> v; changed = true }
                      case Some(old) =>
                        val d = p.nn.kind match
                          case BoundProperty.ListK | BoundProperty.SetK => whole(old, v, p.nn.form, typeKey, always)
                          case BoundProperty.MapK                       => if old == v then None else Some(v)
                          case _                                        => diff(old, v, p.nn.form, typeKey, always, root = false)
                        d.foreach { x => f += k -> x; changed = true }
                if changed || root then Some(new Json.Obj(f.result())) else None
          case _ => if before == now then None else Some(now)
      case op: Form.Opt =>
        if before == Json.Null || now == Json.Null then (if before == now then None else Some(now))
        else diff(before, now, op.inner, typeKey, always, root = false)
      case c: Form.Coll => whole(before, now, c.element, typeKey, always)
      case _            => if before == now then None else Some(now)

  /** A collection that differs, whole; identified elements that were there before as their identity and differences. */
  private def whole(before: Json, now: Json, element: Form, typeKey: String, always: Set[String]): Option[Json] =
    if before == now then None
    else
      (before, now, element) match
        case (Json.Arr(olds), Json.Arr(news), o: Form.Obj) if o.identity != null =>
          val idName = o.identity.nn.name
          Some(Json.Arr(news.map {
            case e: Json.Obj if e.get(idName).exists(_ != Json.Null) =>
              olds.collectFirst { case b: Json.Obj if b.get(idName) == e.get(idName) => b } match
                case Some(b) =>
                  diff(b, e, o, typeKey, always, root = false)
                    .getOrElse(new Json.Obj(e.fields.filter((k, _) => k == typeKey || k == idName)))
                case None => e
            case e => e
          }))
        case _ => Some(now)
