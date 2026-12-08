package com.anjunar.scalaee.json.mapper.conformance.model

import java.util.UUID

import com.anjunar.scalaee.json.mapper.annotation.*
import com.anjunar.scalaee.property.*

// The models J3 adds (docs/ARCHITECTURE.md 21.2): a shop whose references go to the resolver in rounds, browser-style
// models with embedded objects in plain collections, and classes whose creation fails.

final class Article:
  @JsonId val id = Property(Ids.next())
  val name       = Property("")
  val price      = Property(Money(BigDecimal("0")))

final class OrderLine:
  @JsonId val id = Property(Ids.next())
  val quantity   = Property(1)
  val article    = Property[Option[Article]](None)

final class Order:
  @JsonId val id = Property(Ids.next())
  val number     = Property("")
  val lines      = ListProperty[OrderLine]()
  val remarks    = MapProperty[String, Remark]()
  val shipTo     = Property[Option[Address]](None)

/** An embedded mutable object in a map's values. */
final class Remark(var text: String = "", var pinned: Boolean = false)

/** Embedded objects in a plain Vector, matched by position (9.5), as the browser's models hold them. */
final class Contact(var kind: String = "", var value: String = "")
final class Profile(
    var name: String = "",
    var contacts: Vector[Contact] = Vector.empty,
    var settings: Map[String, String] = Map.empty,
    var location: Point = Point(0, 0),
    var home: Option[Address] = None
)

/** A constructor parameter without a default: `required` when a document creates one without it (6.6). */
final class Coupon(val code: String, var percent: Int = 10)

/** A constructor that rejects its arguments: `construction-failed` (6.6). */
final class Percent(val value: Int):
  require(value >= 0 && value <= 100, s"$value is not a percentage")

final class Discount(var name: String = "", var rate: Percent = Percent(0), var coupons: List[Coupon] = Nil)

/** A holder as a constructor parameter, with and without a default (6.6). */
final class Held(val title: Property[String], val tags: ListProperty[String] = ListProperty[String]())

/** A class with a `val` in its constructor and mutable members: merged in place; the `val` is read-only (6.6). */
final class Mixed(val kind: String = "plain", var count: Int = 0)

/** An identity that is a constructor `val` with `Option` (6.8, rule 4): `None` is "no identity yet". */
final class Draft(@JsonId var id: Option[UUID] = None, var text: String = "")
final class Notebook:
  val current = Property[Option[Draft]](None)
  val drafts  = ListProperty[Draft]()

/** A map with `Int` keys: `"0"` and `"-0"` are one key; the value of the first is created and not placed (9.3). */
final class Agenda:
  val slots = MapProperty[Int, Remark]()

/** An identity, a required label and a reference as constructor `val`s (9.4, Q-J16): a later place of an identity may
  * give the label the first lacks; new chains that refer to each other in a cycle cannot be constructed (`cycle`).
  */
final class Chain(@JsonId val id: Long, val label: String, val next: Option[Chain] = None, var note: String = "")

/** XR-O3 (docs/ARCHITECTURE.md 8.1, 9.3, 9.4): a shelf whose plain collections the program fills with sequences that
  * load on first use, as the ORM's collections load on access; a library refers to a shelf through the resolver. Not
  * entities: an `Entity` would join the subtypes of `Board.members`.
  */
final class Shelf:
  @JsonId val id          = Property(Ids.next())
  val name                = Property("")
  var books: Seq[Book]    = Vector.empty
  var labels: Seq[String] = Vector.empty

final class Book(var title: String = "", var pages: Int = 0)

final class Library:
  @JsonId val id = Property(Ids.next())
  val featured   = Property[Option[Shelf]](None)
