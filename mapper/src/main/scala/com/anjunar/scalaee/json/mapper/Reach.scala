package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.reflection.Type

/** What a call reaches from an object of `root` under a view (docs/ARCHITECTURE.md 11.6, point 3): paths of member
  * names from `root`, in the model's names, not the JSON names. A path selects every property on its way and
  * everything below its end; collections, maps and `Option` are transparent, as in a view (7.2).
  *
  * It holds the view's paths and its narrowings, for every class a position allows, and at every class reached its
  * identity and its `@JsonAlways` properties, these with everything below them (6.9). It is never less than what a call
  * with the view reads or writes, and may be more: a narrowing applies at its position whatever the object's class.
  * `everything` for a view that selects everything at the root; `paths` is then empty.
  *
  * The Property Policy's bridge turns it into the bounds of `prepare` (PP 7.2).
  */
final class Reach private[mapper] (val root: Type, val everything: Boolean, val paths: Vector[Vector[String]]):
  override def equals(o: Any): Boolean = o match
    case r: Reach => r.root == root && r.everything == everything && r.paths == paths
    case _        => false
  override def hashCode: Int = (root, everything, paths).hashCode

  override def toString: String =
    if everything then s"Reach(${root.show}: everything)"
    else paths.map(_.mkString(".")).mkString(s"Reach(${root.show}: ", ", ", ")")
