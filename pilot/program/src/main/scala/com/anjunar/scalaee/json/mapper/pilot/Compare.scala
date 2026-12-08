package com.anjunar.scalaee.json.mapper.pilot

import com.anjunar.scalaee.json.Json

/** One way the new document differs from the old one, at a document position ("/answers/0/value"). */
enum Difference:
  case Missing(path: String, old: String)
  case Added(path: String, now: String)
  case Value(path: String, old: String, now: String)
  case Order(path: String, old: String, now: String)
  case Length(path: String, old: Int, now: Int)

  def path: String

  override def toString: String = this match
    case Missing(p, o)   => s"missing $p (old $o)"
    case Added(p, n)     => s"added $p: $n"
    case Value(p, o, n)  => s"value $p: old $o, new $n"
    case Order(p, o, n)  => s"order $p: old $o, new $n"
    case Length(p, o, n) => s"length $p: old $o, new $n"

/** The structural difference of two documents: keys missing and added, values, the order of an object's common keys
  * and the length of arrays, whose common elements are compared by position.
  */
object Compare:
  def differences(old: Json, now: Json): Vector[Difference] =
    val out = Vector.newBuilder[Difference]
    def at(path: String, k: Any): String = s"$path/$k"
    def walk(path: String, a: Json, b: Json): Unit = (a, b) match
      case (x: Json.Obj, y: Json.Obj) =>
        val oldKeys = x.fields.map(_._1)
        val newKeys = y.fields.map(_._1)
        for (k, v) <- x.fields do
          y.get(k) match
            case Some(w) => walk(at(path, k), v, w)
            case None    => out += Difference.Missing(at(path, k), v.render)
        for (k, w) <- y.fields if x.get(k).isEmpty do out += Difference.Added(at(path, k), w.render)
        val commonOld = oldKeys.filter(newKeys.contains)
        val commonNew = newKeys.filter(oldKeys.contains)
        if commonOld != commonNew then
          out += Difference.Order(if path.isEmpty then "/" else path, commonOld.mkString(","), commonNew.mkString(","))
      case (Json.Arr(xs), Json.Arr(ys)) =>
        if xs.size != ys.size then out += Difference.Length(if path.isEmpty then "/" else path, xs.size, ys.size)
        xs.zip(ys).zipWithIndex.foreach { case ((v, w), i) => walk(at(path, i), v, w) }
      case _ =>
        if a.render != b.render then out += Difference.Value(if path.isEmpty then "/" else path, a.render, b.render)
    walk("", old, now)
    out.result()

/** The differences the pilot accepts, each with the deviation that explains it (docs/j7/report.md, section 4). A
  * difference that none of them explains is a failure.
  */
object Deviations:
  private val ErrorField = "^/errors/\\d+/(code|parameters|template|constraint)$".r
  private val ErrorText  = "^/errors/\\d+/message$".r
  private val Stamp      = "^(/answers/\\d+)?/(created|modified)$".r
  private val Minute     = "^\"(\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d):00\"$".r

  def explain(scenario: String, d: Difference): Option[String] = d match
    // D1 (14.3): the problem form keeps path and message and adds the code and what the message was made from.
    case Difference.Added(ErrorField(_), _) => Some("D1 the problem form adds fields, 14.3")
    // D2 (14.2): the messages are the mapper's and Scala EE Validation's; a client localises by code.
    case Difference.Value(ErrorText(), _, _) => Some("D2 messages of the mapper and of Scala EE Validation, 14.2")
    // D3 (6.4, F-J4-6, F-J7-3): json-mapper 1.2.0 cut a local time to the minute and always wrote ":00"; the new codec
    // writes the type's own ISO form, which keeps the seconds and leaves them out when they are zero. Both forms are
    // what `LocalDateTime.parse` reads, as the old client does (scalajs-ui's JavaTimeBridge).
    case Difference.Value(Stamp(_, _), Minute(minute), now) if now.startsWith("\"" + minute + ":") =>
      Some("D3 a time keeps its seconds, 6.4")
    case Difference.Value(Stamp(_, _), Minute(minute), now) if now == "\"" + minute + "\"" =>
      Some("D3 a time without seconds is written without them, 6.4")
    // D4 (6.7): the type key is written on the classes of a hierarchy only (typeKeyEverywhere); the old mapper wrote it
    // on every object. A submission's classes belong to none.
    case Difference.Missing(p, _) if p.endsWith("/@type") && scenario.startsWith("submit") =>
      Some("D4 no type key on a class outside a hierarchy, 6.7")
    // D5 (8.3): an object's keys in the binding's order, the type key first; JSON objects are unordered (RFC 8259 4).
    case Difference.Order(_, _, _) => Some("D5 key order, 8.3")
    case _                         => None
