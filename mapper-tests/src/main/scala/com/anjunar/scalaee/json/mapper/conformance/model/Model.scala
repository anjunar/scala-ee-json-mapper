package com.anjunar.scalaee.json.mapper.conformance.model

import java.util.UUID

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.annotation.*
import com.anjunar.scalaee.json.mapper.spi.JsonCodec
import com.anjunar.scalaee.property.*

// The models of the mapper's conformance program (docs/ARCHITECTURE.md 21.2, J2): the only classes the program has
// Reflection describe (reflectionInclude), as an application's would be. The shapes of J0 (a class of holders,
// constructor vars with defaults, immutable case classes, sealed and open hierarchies, generic containers, an enum) and
// what J2 adds: every form of 6.4, codecs, @JsonInline, @JsonAlways, a def and a lazy val opted in, cycles. Identities
// are deterministic, so that every platform prints the same log. The classes that must fail are in `bad`.

/** Identities assigned at construction, as ORM draft 0.2 assigns UUIDv7 ids; a counter here, for a stable log. */
object Ids:
  private var n                   = 1000
  def next(): UUID                = { n += 1; new UUID(0L, n.toLong) }
  def reset(to: Int = 1000): Unit = n = to

enum Role:
  case Admin, Editor, Guest

final case class Money(amount: BigDecimal, currency: String = "EUR")
final case class Point(x: Double, y: Double)
final case class Link(rel: String, href: String)

/** A codec for a type (6.5): `Temperature` as `"21.5C"`. */
final case class Temperature(celsius: Double)
object TemperatureCodec extends JsonCodec[Temperature]:
  def encode(t: Temperature): Json = Json.Str(s"${Json.Num(t.celsius).lexeme}C")
  def decode(j: Json): Either[String, Temperature] = j match
    case Json.Str(s) if s.endsWith("C") => s.dropRight(1).toDoubleOption.map(Temperature(_)).toRight(s"$s is no temperature")
    case _                              => Left("expected a string such as 21.5C")
  override def schema: Json = Json.Obj("type" -> Json.Str("string"), "pattern" -> Json.Str("^-?[0-9.]+C$"))

/** A codec for one property (6.5): upper case on output; refuses text with digits, as a codec that throws. */
object ShoutCodec extends JsonCodec[String]:
  def encode(s: String): Json =
    require(!s.exists(_.isDigit), s"\"$s\" has digits")
    Json.Str(s.toUpperCase)
  def decode(j: Json): Either[String, String] = j match
    case Json.Str(s) => Right(s.toLowerCase)
    case _           => Left("expected a string")

// Shape 1: a class of holders
final class Address:
  val street = Property("")
  val city   = Property("")
  val zip    = Property[Option[String]](None)

final class Customer:
  @JsonId val id = Property(Ids.next())
  val name       = Property("")
  val email      = Property("")
  val role       = Property(Role.Guest)
  val vip        = Property(false)
  val home       = Property(Address())
  val tags       = ListProperty[String]()
  val roles      = SetProperty[Role]()
  val scores     = MapProperty[String, Int]()
  val balance    = Property(Money(BigDecimal("0.00")))
  val ratio      = Property(0.1)
  val version    = Property(0L)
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
    @JsonIgnore var secret: String = "hidden",
    @JsonIgnore(output = false) var shownOnly: String = "out",
    @JsonIgnore(input = false) var takenOnly: String = "in"
)

// Every form of 6.4 in plain members
final class Forms(
    var s: String = "text",
    var b: Boolean = true,
    var i8: Byte = -128,
    var i16: Short = 32767,
    var i32: Int = -2147483648,
    var i64: Long = 9007199254740993L,
    var f32: Float = 0.1f,
    var f64: Double = 1e21,
    var bigD: BigDecimal = BigDecimal("1E+3"),
    var bigI: BigInt = BigInt("123456789012345678901234567890"),
    var c: Char = 'é',
    var uuid: UUID = new UUID(0x0123456789abcdefL, 0x0fedcba987654321L),
    var role: Role = Role.Admin,
    var maybe: Option[Int] = None,
    var some: Option[String] = Some("x"),
    var nested: Option[Option[Int]] = Some(None),
    var raw: Json = Json.Obj("any" -> Json.Arr(Vector(Json.True, Json.Null))),
    var bytes: Array[Byte] = Array[Byte](0, 1, 2, -1),
    var list: List[Int] = List(1, 2),
    var vector: Vector[String] = Vector("a"),
    var seq: Seq[Point] = Seq(Point(1, 2)),
    var indexed: IndexedSeq[Boolean] = IndexedSeq(false),
    var iterable: Iterable[Long] = Iterable(3L),
    var set: Set[Role] = Set(Role.Guest),
    var byName: Map[String, Int] = Map("one" -> 1),
    var byRole: Map[Role, String] = Map(Role.Editor -> "e"),
    var byId: Map[UUID, Int] = Map(new UUID(0L, 7L) -> 7),
    var byNumber: Map[Int, String] = Map(-5 -> "minus five"),
    var temperature: Temperature = Temperature(21.5),
    @JsonWith(ShoutCodec) var shout: String = "quiet"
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

// Shape 4b: an open hierarchy, found by registry.subtypesOf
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
  val photos     = ListProperty[Photo]()

// Shape 5: generic containers
final class Data[T](val data: T, val links: Vector[Link] = Vector.empty)
final class Page[T](var items: Vector[T] = Vector.empty, var total: Long = 0L)

// Views, access control and cycles: a blog as the application's
abstract class Entity:
  @JsonId val id = Property(Ids.next())
  val version    = Property(0L)

final class User extends Entity:
  val nickName = Property("")
  val email    = Property("")
  val posts    = ListProperty[BlogPost]()

final class Tag extends Entity:
  val label = Property("")

final class BlogPost extends Entity:
  val title   = Property("")
  val content = Property("")
  val author  = Property[Option[User]](None)
  val tags    = ListProperty[Tag]()
  @JsonAlways val links = Property(Vector.empty[Link])
  /** Opted in: a def runs code and is bound only with @JsonProperty (6.2). */
  @JsonProperty("words") def wordCount: Int = content.get.split("\\s+").count(_.nonEmpty)
  @JsonProperty lazy val slug: String = "post"
  /** Not opted in: not bound. */
  def summary: String = title.get.take(3)

final class Admin extends Entity:
  val nickName    = Property("")
  val permissions = SetProperty[String]()

final class Board:
  val members = ListProperty[Entity]()

/** An embedded (unidentified) node that can point back at itself: a cycle is the problem `cycle` (8.5). */
final class Node(var name: String = "", var next: Option[Node] = None)

/** Extra fields: two inlined maps (6.9), written and not read, since input cannot tell their keys apart. */
final class Labelled(
    var name: String = "",
    @JsonInline @JsonIgnore(output = false) var extra: Map[String, String] = Map.empty,
    @JsonInline @JsonIgnore(output = false) val more: MapProperty[String, Int] = MapProperty[String, Int]()
)

/** One inlined map that input takes (6.9): a document's unknown keys are its entries. */
final class Tagged(var name: String = "", @JsonInline var extra: Map[String, String] = Map.empty)

/** Annotated binding mode (6.2, Q-J14): only `shown` and `ident` carry mapper annotations. */
final class Legacy(
    @JsonId var ident: Long = 1L,
    @JsonProperty var shown: String = "a",
    var hidden: String = "b"
)

/** For the builder's identity (6.8): no annotation; `.identity[Keyed](_.key)` makes `key` the identity. */
abstract class Keyed:
  val key = Property("")
final class Document extends Keyed:
  val body = Property("")
  val parent = Property[Option[Document]](None)

/** For naming (6.3). */
final class Account(var accountNumber: String = "DE1", var createdAt: Long = 0L, @JsonProperty("$links") var links: Vector[Link] = Vector.empty)
