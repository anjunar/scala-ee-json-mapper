package com.anjunar.scalaee.json.j0.model

import java.util.UUID

import com.anjunar.scalaee.json.mapper.annotation.*
import com.anjunar.scalaee.property.*
import com.anjunar.scalaee.validation.Valid
import com.anjunar.scalaee.validation.constraints.*

// The models of J0 (docs/ARCHITECTURE.md 21.1, scope 1): the only classes the conformance program has Reflection
// describe (reflectionInclude). Six shapes: a class of holders, constructor vars with defaults as in the browser, an
// immutable case class, a sealed and an open hierarchy, generic Data[T] and Page[T], an enum. Identities are
// deterministic (Ids), so that every platform prints the same log.

/** Identities assigned at construction, as ORM draft 0.2 assigns UUIDv7 ids; a counter here, for a stable log. */
object Ids:
  private var n                 = 1000
  def next(): UUID              = { n += 1; new UUID(0L, n.toLong) }
  def of(k: Int): UUID          = new UUID(0L, k.toLong)
  def reset(to: Int = 1000): Unit = n = to

// Shape 6: an enum with singleton cases
enum Role:
  case Admin, Editor, Guest

// Shape 3: immutable case classes
final case class Money(amount: BigDecimal, currency: String = "EUR")
final case class Point(x: Double, y: Double)
final case class Link(rel: String, href: String)

// Shape 1: classes of holders
final class Address:
  val street = Property("")
  val city   = Property("")
  val zip    = Property[Option[String]](None)

final class Customer:
  @JsonId val id = Property(Ids.next())
  @NotBlank @Size(max = 40)
  val name    = Property("")
  @NotBlank
  val email   = Property("")
  val role    = Property(Role.Guest)
  val vip     = Property(false)
  val home    = Property(Address())
  val tags    = ListProperty[String]()
  val roles   = SetProperty[Role]()
  val scores  = MapProperty[String, Int]()
  val balance = Property(Money(BigDecimal("0.00")))
  val ratio   = Property(0.1)
  val version = Property(0L)
  /** Derived and read-only: written, never read back (6.2). */
  val label: ReadOnlyProperty[String] = computed { s"${name()} <${email()}>" }

// Shape 2: constructor vars with defaults, as the browser's models are (2.3); A-J7 on the annotated parameters
final class Person(
    @JsonId var id: UUID = Ids.next(),
    var name: String = "",
    var age: Int = 0,
    @JsonProperty("e_mail") var email: Option[String] = None,
    var nicknames: List[String] = Nil,
    var location: Point = Point(0, 0),
    var big: Long = 0L,
    @JsonIgnore(output = true, input = true) var secret: String = "hidden"
)

// Shape 4a: sealed hierarchies, immutable and mutable
sealed trait Shape
final case class Circle(center: Point, radius: Double) extends Shape
final case class Rect(corner: Point, width: Double, height: Double) extends Shape
case object NoShape extends Shape

sealed abstract class Payment:
  @JsonId val id = Property(Ids.next())
  val amount     = Property(Money(BigDecimal("0")))
final class Card extends Payment:
  val number = Property("")
final class Transfer extends Payment:
  val iban = Property("")

// Shape 4b: an open hierarchy, found by registry.subtypesOf (A-J2)
abstract class Media:
  @JsonId val id = Property(Ids.next())
  val title      = Property("")
class Image extends Media:
  val width = Property(0)
class Photo extends Image:
  val camera = Property("")
@JsonTypeName("clip") class Video extends Media:
  val seconds = Property(0L)

final class Gallery:
  @JsonId val id = Property(Ids.next())
  val items      = ListProperty[Media]()
  val cover      = Property[Option[Media]](None)
  val shapes     = ListProperty[Shape]()
  val payments   = ListProperty[Payment]()

// Shape 5: generic containers
final class Data[T](val data: T, val links: Vector[Link] = Vector.empty)
final class Page[T](var items: Vector[T] = Vector.empty, var total: Long = 0L)

// Identity, rounds and validation (21.1, scopes 2 and 3)
final class Product:
  @JsonId val id = Property(Ids.next())
  @NotBlank
  val name       = Property("")
  val price      = Property(Money(BigDecimal("0")))

final class OrderLine:
  @JsonId val id = Property(Ids.next())
  @Min(1)
  val quantity   = Property(1)
  val product    = Property[Option[Product]](None)

final class Order:
  @JsonId val id = Property(Ids.next())
  val number     = Property("")
  /** No @Valid: 10.3, finding 1. */
  val customer   = Property[Option[Customer]](None)
  /** @Valid: 10.3, finding 2. */
  @Valid val lines = ListProperty[OrderLine]()
  @Valid val buyer = Property[Option[Customer]](None)
  val note         = Property("")

// Access control (21.1, scope 4): the pilot policy's shapes, with inherited members and an owner
abstract class Entity:
  @JsonId val id = Property(Ids.next())
  val version    = Property(0L)
final class Member extends Entity:
  val userId   = Property(0L)
  val nickName = Property("")
  val email    = Property("")
  val notes    = ListProperty[MemberNote]()
final class MemberNote extends Entity:
  val text   = Property("")
  val secret = Property("")

// Change tracking (21.1, scope 6): a form model shaped as the browser's
final class Contact(var kind: String = "mail", var value: String = "")
final class Profile(
    @JsonId var id: UUID = Ids.next(),
    var name: String = "",
    var age: Int = 0,
    var contacts: Vector[Contact] = Vector.empty,
    var settings: Map[String, String] = Map.empty,
    var version: Long = 0L
)
