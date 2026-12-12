package com.anjunar.scalaee.json.mapper.conformance.model

import com.anjunar.scalaee.property.SetProperty

// The models of `CostSuite` (docs/ARCHITECTURE.md 9.5): members whose reading once cost the square of what a
// document gives them.

/** A value in a set, with a hash code the sender of its text chooses. */
final case class Word(text: String = "")

/** An object in a set: every instance has one hash code, as entities of some applications do. */
final class Sticker(var text: String = ""):
  override def equals(other: Any): Boolean = other match
    case s: Sticker => s.text == text
    case _          => false
  override def hashCode: Int = 17

final class Collected(
    var tags: Set[String] = Set.empty,
    var words: Set[Word] = Set.empty,
    var stickers: Set[Sticker] = Set.empty,
    var labels: Map[String, String] = Map.empty,
    var byNumber: Map[Int, String] = Map.empty,
    var amount: BigDecimal = BigDecimal(0),
    var count: BigInt = BigInt(0)
):
  val names = SetProperty[String]()
