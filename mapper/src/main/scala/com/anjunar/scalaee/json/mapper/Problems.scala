package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.json.{Json, JsonSyntaxException}

/** One thing a document or a value does wrong (docs/ARCHITECTURE.md 14.1). `path` is a document position: JSON names,
  * array indices and a map's keys in their string form, from the root. `code` is stable (14.2).
  */
final class Problem(val path: Vector[Any], val code: String, val message: String, val parameters: Map[String, Any] = Map.empty):
  def pathText: String = if path.isEmpty then "/" else path.mkString("/", "/", "")

  /** The JSON form of 14.3 (without a violation, which J4 adds). */
  def toJson: Json =
    val params = parameters.toVector.sortBy(_._1).map((k, v) => k -> Problem.value(v))
    Json.Obj(
      "path"       -> Json.Arr(path.map(Problem.value)),
      "code"       -> Json.Str(code),
      "message"    -> Json.Str(message),
      "parameters" -> new Json.Obj(params)
    )
  override def toString: String = s"$pathText $code: $message"

object Problem:
  private def value(v: Any): Json = v match
    case i: Int     => Json.Num(i)
    case l: Long    => Json.Num(l)
    case b: Boolean => if b then Json.True else Json.False
    case j: Json    => j
    case other      => Json.Str(String.valueOf(other))

/** The problems of one call, in document order (14.1). */
final class Problems(val all: Vector[Problem]):
  def isEmpty: Boolean                  = all.isEmpty
  def nonEmpty: Boolean                 = all.nonEmpty
  def at(path: Any*): Vector[Problem]   = all.filter(_.path == path.toVector)
  def toJson: Json                      = Json.Arr(all.map(_.toJson))
  override def toString: String         = all.mkString("[", "; ", "]")

object Problems:
  val none: Problems = new Problems(Vector.empty)

  /** A syntax error as the problem `syntax` at the root, so that a glue can answer in one form (14.4). */
  def of(e: JsonSyntaxException): Problems =
    new Problems(Vector(new Problem(Vector.empty, "syntax", e.getMessage, Map("line" -> e.line, "column" -> e.column))))

/** The problems of a call that throws (14.4): `orThrow()` and the calls that include it (`read`, `merge`, `patch`), and
  * `write` for `not-described`, `cycle`, `not-finite` and `invalid-value`. An `IllegalArgumentException`, as the old
  * mapper's `ErrorRequestException` is, so that handlers written for it keep catching it.
  */
final class JsonMappingException(val problems: Problems) extends IllegalArgumentException(problems.toString)

/** What the input rules ignored (9.2, refinement 3), and what phase 1 created and nothing placed (9.3). A note is not a
  * problem. `code` is the problem's code the strict rule would give (`unknown-property`, `not-accepted`, `denied`,
  * `read-only`, `bound`), `cleared` for `null` given for a collection, or `not-placed`.
  */
final class Note(val path: Vector[Any], val code: String, val message: String):
  def pathText: String          = if path.isEmpty then "/" else path.mkString("/", "/", "")
  override def toString: String = s"$pathText $code: $message"

/** `apply()` found a planned property changed or bound since phase 1 (9.7); nothing was written. */
final class StaleChangeException(message: String) extends RuntimeException(message)

/** A class that cannot be bound, a view that cannot be resolved (6.10): at startup with `preload`, else at first use. */
final class BindingException(message: String, cause: Throwable | Null = null) extends RuntimeException(message, cause)
