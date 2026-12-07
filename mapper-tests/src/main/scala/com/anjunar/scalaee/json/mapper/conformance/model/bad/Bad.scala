package com.anjunar.scalaee.json.mapper.conformance.model.bad

import com.anjunar.scalaee.json.mapper.annotation.*
import com.anjunar.scalaee.json.mapper.conformance.model.{Point, ShoutCodec}
import com.anjunar.scalaee.property.*

// One class per startup error of docs/ARCHITECTURE.md 6.10: each is a BindingException when its binding or a position
// of its type is built, never a silent default. Nothing in the good models reaches these.

/** A type without a form or a codec: a tuple. */
final class NoForm(var pair: (Int, String) = (1, "a"))

/** Two properties with one JSON name. */
final class SameName(@JsonProperty("x") var a: String = "", var x: String = "")

/** A property named like the type key. */
final class TypeKeyName(@JsonProperty("@type") var kind: String = "")

/** Two identities. */
final class TwoIds(@JsonId var a: String = "", @JsonId var b: String = "")

/** An identity whose form is neither a string nor a number. */
final class BooleanId(@JsonId var flag: Boolean = false)

/** An identity whose form is an object. */
final class ObjectId(@JsonId var at: Point = Point(0, 0))

/** An alias clash in one hierarchy. */
sealed trait Clash
@JsonTypeName("same") final class ClashA extends Clash
@JsonTypeName("same") final class ClashB extends Clash
final class HoldsClash(var c: Option[Clash] = None)

/** @JsonInline on something that is not a map with string keys. */
final class InlineList(@JsonInline var xs: List[String] = Nil)
final class InlineIntKeys(@JsonInline var m: Map[Int, String] = Map.empty)

/** A polymorphic position without a concrete described class. */
abstract class Lonely
final class HoldsLonely(var l: Option[Lonely] = None)

/** A mapper annotation on a member that is not bound. */
final class LazyNotOptedIn:
  @JsonAlways lazy val cached: String = "c"
final class IgnoredBothWays(@JsonIgnore @JsonAlways var x: String = "")
final class AnnotatedPrivate:
  @JsonId private var hiddenId: String = ""
  def touch(): String = hiddenId

/** Map keys without a string form. */
final class PointKeys(var m: Map[Point, Int] = Map.empty)

/** @JsonWith on a collection holder. */
final class CodecOnList:
  @JsonWith(ShoutCodec) val names = ListProperty[String]()

/** An identity declared below the declared type of a polymorphic position (6.8 rule 6, F-J11). */
abstract class Animal:
  val name = Property("")
final class Dog extends Animal:
  @JsonId val chip = Property("")
final class Cat extends Animal:
  val lives = Property(9)
final class Zoo:
  val animals = ListProperty[Animal]()

/** Two inlined maps that input takes (6.9, J6): their keys cannot be told apart. */
final class TwoInlined(@JsonInline var a: Map[String, String] = Map.empty, @JsonInline var b: Map[String, Int] = Map.empty)
