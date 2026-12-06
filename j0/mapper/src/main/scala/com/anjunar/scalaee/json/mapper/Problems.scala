package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.validation.Violation

/** Everything a document does wrong (14.1). Paths are document positions: JSON names and array indices. */
final class Problem(val path: Vector[Any], val code: String, val message: String, val violation: Option[Violation] = None):
  def pathText: String = if path.isEmpty then "/" else path.mkString("/", "/", "")
  override def toString: String = s"$pathText $code: $message"

final class Problems(val all: Vector[Problem]):
  def isEmpty: Boolean  = all.isEmpty
  def nonEmpty: Boolean = all.nonEmpty
  def toJson: Json = Json.Arr(all.map { p =>
    val fields = Vector(
      "path"    -> Json.Arr(p.path.map { case i: Int => Json.Num(i); case other => Json.Str(other.toString) }),
      "code"    -> Json.Str(p.code),
      "message" -> Json.Str(p.message)
    ) ++ p.violation.toVector.flatMap(v => Vector("template" -> Json.Str(v.messageTemplate), "constraint" -> Json.Str(v.constraint.name)))
    new Json.Obj(fields)
  })
  override def toString: String = all.mkString("[", "; ", "]")

/** Input the rules ignored (9.2, refinement 3). */
final class Note(val path: Vector[Any], val reason: String):
  override def toString: String = s"${if path.isEmpty then "/" else path.mkString("/", "/", "")} $reason"

final class JsonMappingException(val problems: Problems) extends RuntimeException(problems.toString)
final class BindingException(message: String) extends RuntimeException(message)
final class StaleChangeException(message: String) extends RuntimeException(message)
