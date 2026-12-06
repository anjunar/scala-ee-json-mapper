package com.anjunar.scalaee.json.mapper.spi

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{Problem, ValidationScope}
import com.anjunar.scalaee.reflection.ClassDescriptor

/** The JSON form of one type or one property (docs/ARCHITECTURE.md 6.5). Its value is a leaf: the mapper does not look
  * inside it.
  */
trait JsonCodec[T]:
  def encode(value: T): Json

  /** `Left` with the reason, which the mapper reports at the value's path (`invalid-value`). */
  def decode(json: Json): Either[String, T]

  /** What schema export (13.1) says of the value; by default nothing. */
  def schema: Json = Json.Obj.empty

/** The JSON name of a member without `@JsonProperty` (6.3). */
trait NamingStrategy:
  def name(owner: ClassDescriptor[?], member: String): String

object NamingStrategy:
  /** The member's name. */
  val identity: NamingStrategy = new NamingStrategy:
    def name(owner: ClassDescriptor[?], member: String): String = member
    override def toString: String                               = "NamingStrategy.identity"

  /** `createdAt` as `created_at`. */
  val snakeCase: NamingStrategy = new NamingStrategy:
    def name(owner: ClassDescriptor[?], member: String): String =
      val b = new java.lang.StringBuilder(member.length + 4)
      var i = 0
      while i < member.length do
        val c = member.charAt(i)
        if Character.isUpperCase(c) then
          if i > 0 then b.append('_')
          b.append(Character.toLowerCase(c))
        else b.append(c)
        i += 1
      b.toString
    override def toString: String = "NamingStrategy.snakeCase"

/** The instance behind a proxy (8.1, 15.3): the same shape as Validation's `Unwrapper`, so that one object can serve
  * both.
  */
trait Unwrapper:
  def unwrap(value: AnyRef): AnyRef

/** Validation of the objects a document writes into or creates (docs/ARCHITECTURE.md 10, 15.3). The mapper calls it in
  * phase 1, after the plan, once per object and without cascading: its walk of the document is the cascade. Each call
  * gives the object's problems with paths from the object, which the mapper puts its document position in front of
  * (10.4); a problem from a validator has the code `constraint`. Without one nothing is validated and schemas carry no
  * constraints. `scala-ee-json-mapper-validation` implements it on Scala EE Validation.
  */
trait ObjectValidator:
  /** An existing object with planned writes, or a root the caller declared new (`ValidationScope.All`): `changes` maps
    * member names to the logical values planned, a `Vector` for a list or set holder and a `VectorMap` for a map
    * holder (10.2).
    */
  def validateChanges(obj: AnyRef, changes: Map[String, Any], scope: ValidationScope, groups: Seq[Class[?]]): Seq[Problem]

  /** An object phase 1 created: all its constraints (10.1). */
  def validate(obj: AnyRef, groups: Seq[Class[?]]): Seq[Problem]

  /** What the constraints of `owner`'s member say in a schema (13.1); [[ConstraintFacts.none]] if nothing. */
  def constraints(owner: ClassDescriptor[?], member: String): ConstraintFacts

/** What one constraint says in a schema (13.1), in the mapper's terms: the mapper turns it into keywords by the JSON
  * form it describes, so that one table maps a constraint for strings, arrays and objects alike.
  */
enum SchemaFact:
  /** The length of a string, the items of an array, the properties of an object; `max` is `Int.MaxValue` for none. */
  case Size(min: Int, max: Int)
  case Minimum(value: BigDecimal, exclusive: Boolean)
  case Maximum(value: BigDecimal, exclusive: Boolean)
  /** A regular expression the whole string matches (the mapper anchors it). */
  case Pattern(regex: String)
  case Format(name: String)
  case Const(value: Json)

/** What the constraints of one property say in a schema (13.1): about its value, about the elements of a list or set,
  * about a map's keys and its values, each level with its own nested levels, and whether creating an object requires
  * the property (`@NotNull`, `@NotBlank`, `@NotEmpty`).
  */
final class ConstraintFacts(
    val value: Vector[SchemaFact],
    val elements: ConstraintFacts | Null,
    val keys: ConstraintFacts | Null,
    val values: ConstraintFacts | Null,
    val required: Boolean
):
  def isEmpty: Boolean = value.isEmpty && elements == null && keys == null && values == null && !required
  override def toString: String =
    val parts = Vector(
      if value.isEmpty then "" else value.mkString(" "),
      if elements == null then "" else s"elements(${elements})",
      if keys == null then "" else s"keys(${keys})",
      if values == null then "" else s"values(${values})",
      if required then "required" else ""
    ).filter(_.nonEmpty)
    parts.mkString("ConstraintFacts(", ", ", ")")

object ConstraintFacts:
  val none: ConstraintFacts = new ConstraintFacts(Vector.empty, null, null, null, false)
