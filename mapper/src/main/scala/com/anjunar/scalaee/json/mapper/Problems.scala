package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.json.{Json, JsonSyntaxException}

/** One thing a document or a value does wrong (docs/ARCHITECTURE.md 14.1). `path` is a document position: JSON names,
  * array indices and a map's keys in their string form, from the root. `code` is stable (14.2).
  *
  * A problem with the code `constraint` (10) also has the violation's message `template` and the name of its
  * `constraint`, which its JSON form adds (14.3), and the value it was made from as `source`: Validation's violation,
  * which `scala-ee-json-mapper-validation` hands out typed (`problem.violation`). The core does not depend on
  * Validation (4.1).
  */
final class Problem(
    val path: Vector[Any],
    val code: String,
    val message: String,
    val parameters: Map[String, Any] = Map.empty,
    val template: String | Null = null,
    val constraint: String | Null = null,
    val source: AnyRef | Null = null
):
  def pathText: String = if path.isEmpty then "/" else path.mkString("/", "/", "")

  /** The same problem at `prefix ++ path`: a validated object's position in front of its violation's path (10.4). */
  def under(prefix: Vector[Any]): Problem =
    if prefix.isEmpty then this else new Problem(prefix ++ path, code, message, parameters, template, constraint, source)

  /** The same problem with the message `messages` makes of its code and parameters, this message as the English one
    * (14.2). A violation (`constraint`) keeps Validation's message, which Validation localises. Since 1.1.
    */
  def in(messages: ProblemMessages): Problem =
    if code == "constraint" || (messages eq ProblemMessages.english) then this
    else new Problem(path, code, messages.message(code, parameters, message), parameters, template, constraint, source)

  /** The JSON form of 14.3: `path`, `code`, `message`, for a violation `template` and `constraint`, then `parameters`
    * by name. A parameter that is no JSON scalar is written as text (Val. 7.3).
    */
  def toJson: Json =
    val params = parameters.toVector.sortBy(_._1).map((k, v) => k -> Problem.value(v))
    val head = Vector(
      "path"    -> Json.Arr(path.map(Problem.value)),
      "code"    -> Json.Str(code),
      "message" -> Json.Str(message)
    )
    val violation =
      if template == null && constraint == null then Vector.empty
      else Vector("template" -> Json.Str(String.valueOf(template)), "constraint" -> Json.Str(String.valueOf(constraint)))
    new Json.Obj((head ++ violation) :+ ("parameters" -> new Json.Obj(params)))
  override def toString: String = s"$pathText $code: $message"

object Problem:
  /** The inverse of `toJson` (14.3), so that the form is written and read in one place: a client shows a server's
    * problems at their members, or in its own words from the code and the parameters (`in`). `None` for what is no
    * problem: anything but an object, an object without a string `message`, or without a `code` unless it has the
    * `constraint` of Validation's own form (Val. 7.3), whose code is `constraint`. A path element and a parameter are
    * read as `scalar` reads them; the problem has no `source`. Since 1.1.
    */
  def fromJson(json: Json): Option[Problem] = json match
    case o: Json.Obj =>
      def text(name: String): Option[String] = o.get(name).collect { case Json.Str(s) => s }
      val constraint = text("constraint")
      for
        message <- text("message")
        code    <- text("code").orElse(constraint.map(_ => "constraint"))
      yield
        val path = o.get("path") match
          case Some(Json.Arr(elements)) => elements.map(scalar)
          case _                        => Vector.empty
        val parameters = o.get("parameters") match
          case Some(p: Json.Obj) => p.fields.iterator.map((k, v) => k -> scalar(v)).toMap
          case _                 => Map.empty[String, Any]
        new Problem(path, code, message, parameters, text("template").getOrElse(null), constraint.getOrElse(null))
    case _ => None

  /** A value of the JSON form as `toJson` wrote it: a string; a number as an `Int`, a `Long` or a `BigInt` where it is
    * whole, the first that holds it, else a `BigDecimal`; a `Boolean`; `null`; an array or an object as its tree.
    */
  private def scalar(json: Json): Any = json match
    case Json.Str(s)  => s
    case n: Json.Num  =>
      val l = n.lexeme
      l.toIntOption.orElse(l.toLongOption).getOrElse {
        if n.isIntegerLexeme then BigInt(l)
        else
          try n.toBigDecimal
          catch case _: NumberFormatException => n
      }
    case Json.Bool(b) => b
    case Json.Null    => null
    case other        => other

  /** A value as JSON: numbers, booleans, strings, `null` and trees as they are, an `Option`'s content, anything else as
    * text that is the same on every platform: a sequence or an array as its elements, a class as its name.
    */
  private[mapper] def value(v: Any): Json = v match
    case null                    => Json.Null
    case s: String               => Json.Str(s)
    case i: Int                  => Json.Num(i)
    case l: Long                 => Json.Num(l)
    case s: Short                => Json.Num(s.toInt)
    case b: Byte                 => Json.Num(b.toInt)
    case b: Boolean              => if b then Json.True else Json.False
    case d: Double if !d.isNaN && !d.isInfinite => Json.Num(d)
    case f: Float if !f.isNaN && !f.isInfinite  => Json.Num(f)
    case b: BigInt               => Json.Num(b)
    case b: BigDecimal           => Json.Num(b)
    case b: java.math.BigDecimal => Json.Num(BigDecimal(b))
    case b: java.math.BigInteger => Json.Num(BigInt(b))
    case j: Json                 => j
    case Some(x)                 => value(x)
    case None                    => Json.Null
    case c: Class[?]             => Json.Str(c.getName)
    case a: Array[?]             => Json.Str(a.iterator.map(text).mkString("[", ", ", "]"))
    case it: Iterable[?]         => Json.Str(it.iterator.map(text).mkString("[", ", ", "]"))
    case other                   => Json.Str(String.valueOf(other))

  private def text(v: Any): String = value(v) match
    case Json.Str(s) => s
    case j           => j.render

/** The problems of one call, in document order (14.1). */
final class Problems(val all: Vector[Problem]):
  def isEmpty: Boolean                  = all.isEmpty
  def nonEmpty: Boolean                 = all.nonEmpty
  def at(path: Any*): Vector[Problem]   = all.filter(_.path == path.toVector)
  def toJson: Json                      = Json.Arr(all.map(_.toJson))
  override def toString: String         = all.mkString("[", "; ", "]")

  /** Every problem in `messages` (`Problem.in`), such as a glue does per request. Since 1.1. */
  def in(messages: ProblemMessages): Problems =
    if messages eq ProblemMessages.english then this else new Problems(all.map(_.in(messages)))

object Problems:
  val none: Problems = new Problems(Vector.empty)

  /** A syntax error as the problem `syntax` at the root, so that a glue can answer in one form (14.4). */
  def of(e: JsonSyntaxException): Problems =
    new Problems(Vector(new Problem(Vector.empty, "syntax", e.getMessage, Map("line" -> e.line, "column" -> e.column))))

  /** The inverse of `toJson` (14.3): the problems of an array in that form, in its order. An element that is no problem
    * (`Problem.fromJson`) is left out, and anything but an array gives none; a glue that wraps the array, such as
    * RFC 9457's problem details with the member `errors`, unwraps it first. Since 1.1.
    */
  def fromJson(json: Json): Problems = json match
    case Json.Arr(items) => new Problems(items.flatMap(Problem.fromJson))
    case _               => none

/** The problems of a call that throws (14.4): `orThrow()` and the calls that include it (`read`, `merge`, `patch`), and
  * `write` for `not-described`, `cycle`, `not-finite` and `invalid-value`. An `IllegalArgumentException`, as the old
  * mapper's `ErrorRequestException` is, so that handlers written for it keep catching it.
  */
final class JsonMappingException(val problems: Problems) extends IllegalArgumentException(problems.toString)

/** What the input rules ignored (9.2, refinement 3), and what phase 1 created and nothing placed (9.3). A note is not a
  * problem. `code` is the problem's code the strict rule would give (`unknown-property`, `not-accepted`, `denied`,
  * `read-only`, `bound`), `cleared` for `null` given for a collection, or `not-placed`. Since 1.1 it has the parameters
  * its message is made of, as a problem has (14.2).
  */
final class Note(val path: Vector[Any], val code: String, val message: String, val parameters: Map[String, Any]):
  // The constructor of 1.0.
  def this(path: Vector[Any], code: String, message: String) = this(path, code, message, Map.empty)

  def pathText: String          = if path.isEmpty then "/" else path.mkString("/", "/", "")
  override def toString: String = s"$pathText $code: $message"

  /** The same note with the message `messages` makes of its code and parameters (`Problem.in`). Since 1.1. */
  def in(messages: ProblemMessages): Note =
    if messages eq ProblemMessages.english then this else new Note(path, code, messages.message(code, parameters, message), parameters)

/** `apply()` found a planned property changed or bound since phase 1 (9.7); nothing was written. */
final class StaleChangeException(message: String) extends RuntimeException(message)

/** A class that cannot be bound, a view that cannot be resolved (6.10): at startup with `preload`, else at first use. */
final class BindingException(message: String, cause: Throwable | Null = null) extends RuntimeException(message, cause)
