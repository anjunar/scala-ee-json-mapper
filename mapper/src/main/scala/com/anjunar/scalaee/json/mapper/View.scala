package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection, TypeToken}

/** A selection of canonical paths from one root type (docs/ARCHITECTURE.md 7.1, ADR-J06). Immutable; equal views are
  * equal. A view selects: it never permits, which is the access control's, and never fetches.
  *
  * Semantics (7.2): `View.all` selects everything; a path selects the properties it goes through; below a property where
  * a path ends everything is selected, below one where paths continue only what they select; collections, maps,
  * `Option` and holders are transparent; the identity, the type key and `@JsonAlways` properties belong to every object
  * written. Selections for a subtype's own properties are added with `narrow`.
  */
final class View[E] @scala.annotation.publicInBinary private (
    val root: TypeToken[E],
    val paths: Vector[PropertyPath[E, ?]],
    val isAll: Boolean,
    val narrowings: Vector[View.Narrowing]
):
  /** Both selections. */
  def ++(other: View[E]): View[E] =
    if isAll || other.isAll then View.all[E](using root)
    else new View(root, (paths ++ other.paths).distinct, false, (narrowings ++ other.narrowings).distinct)

  /** The selection below `path`, as a view of what it reaches: every path that continues below `path`, shortened; all of
    * it if a path ends at `path` (7.2, rule 3). Narrowings stay with the root.
    */
  def at[V](path: PropertyPath[E, V])(using reached: TypeToken[V]): View[V] =
    val prefix = members(path.steps)
    if isAll || paths.exists(p => members(p.steps) == prefix) then View.all[V]
    else
      val below = paths.flatMap { p =>
        val ms = members(p.steps)
        if ms.length > prefix.length && ms.take(prefix.length) == prefix then
          // The steps after the prefix's last member step, elements and keys included.
          val steps = p.steps
          var seen  = 0
          var i     = 0
          while seen < prefix.length do
            if steps(i).isInstanceOf[PathStep.Member] then seen += 1
            i += 1
          Some(PropertyPath.fromSteps[V](reached, steps.drop(i)*))
        else None
      }
      new View[V](reached, below.distinct, false, Vector.empty)

  /** Selections for the subtype `S`'s own properties (7.2, rule 7), applied to every object of class `S` or below it at
    * the view's root.
    */
  def narrow[S <: E](sub: View[S])(using s: TypeToken[S]): View[E] =
    new View(root, paths, isAll, (narrowings :+ View.Narrowing(Vector.empty, Reflection.of[S], sub)).distinct)

  /** Selections for the subtype `S`'s own properties at the position `at` reaches (7.2, rule 7): a property whose type
    * is polymorphic, the elements of a collection of such a type, the values of a map. `at` is a path of this view,
    * `_.cover.get.get` or `_.items.each`; only its member steps count. The narrowing applies to every object of class `S`
    * or below it there, wherever the view selects that position and continues below it; where the view selects
    * everything below the position, the subtype's properties are selected anyway (rule 3).
    */
  def narrowAt[S](at: PropertyPath[E, ?], sub: View[S])(using s: TypeToken[S]): View[E] =
    new View(root, paths, isAll, (narrowings :+ View.Narrowing(members(at.steps), Reflection.of[S], sub)).distinct)

  private def members(steps: IndexedSeq[PathStep]): Vector[String] = steps.iterator.collect { case PathStep.Member(n) => n }.toVector

  override def equals(o: Any): Boolean = o match
    case v: View[?] =>
      v.isAll == isAll && v.root.tpe == root.tpe && v.paths.map(_.steps).toSet == paths.map(_.steps).toSet &&
      v.narrowings.map(_.key).toSet == narrowings.map(_.key).toSet
    case _ => false
  override def hashCode: Int = (paths.map(_.steps).toSet, isAll, root.tpe).hashCode
  override def toString: String =
    if isAll then "View.all"
    else
      val n = narrowings.map(n => s"narrow[${n.subtype.name}${if n.at.isEmpty then "" else n.at.mkString(" at ", ".", "")}]${n.view}")
      (paths.map(_.render) ++ n).mkString("View(", ", ", ")")

object View:
  /** The selections `view` for objects of class `subtype` or below it at the position the members `at` reach (7.2,
    * rule 7); at the root when `at` is empty.
    */
  final class Narrowing(val at: Vector[String], val subtype: ClassDescriptor[?], val view: View[?]):
    private[mapper] def key: (Vector[String], Any, View[?]) = (at, subtype.id, view)
    override def equals(o: Any): Boolean = o match
      case n: Narrowing => n.key == key
      case _            => false
    override def hashCode: Int = key.hashCode

  /** Everything; the binding and the access control decide alone. */
  def all[E](using root: TypeToken[E]): View[E] = new View(root, Vector.empty, true, Vector.empty)

  /** Nothing but what every object carries: its identity, its type key, its `@JsonAlways` properties. */
  def none[E](using root: TypeToken[E]): View[E] = new View(root, Vector.empty, false, Vector.empty)

  /** From selectors (Prop. 23.3): `View[BlogPost](_.title, _.author.get.get.nickName, _.tags.each.label)`. A selector is
    * never run.
    */
  inline def apply[E](inline selectors: (E => Any)*)(using root: TypeToken[E]): View[E] =
    new View(root, PropertyPath.all[E](selectors*).toVector, false, Vector.empty)

  /** From paths built elsewhere, also from names at run time (`PropertyPath.fromSteps`). */
  def of[E](paths: PropertyPath[E, ?]*)(using root: TypeToken[E]): View[E] = new View(root, paths.toVector, false, Vector.empty)
