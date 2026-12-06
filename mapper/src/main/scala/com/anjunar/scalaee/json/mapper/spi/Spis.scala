package com.anjunar.scalaee.json.mapper.spi

import com.anjunar.scalaee.json.Json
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
