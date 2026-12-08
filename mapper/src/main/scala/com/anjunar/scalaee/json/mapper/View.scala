package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection, TypeToken}

/** A selection of canonical paths from one root type (docs/ARCHITECTURE.md 7.1, ADR-J06). Immutable; equal views are
  * equal. A view selects: it never permits, which is the access control's, and never fetches.
  *
  * Semantics (7.2): `View.all` selects everything; a path selects the properties it goes through; below a property where
  * a path ends everything is selected, below one where paths continue only what they select; collections, maps,
  * `Option` and holders are transparent; the identity, the type key and `@JsonAlways` properties belong to every object
  * written. Selections for a subtype's own properties are added with `narrow`; another view is mounted below a position
  * with `mount` (1.1).
  */
final class View[E] private (
    val root: TypeToken[E],
    val paths: Vector[PropertyPath[E, ?]],
    val isAll: Boolean,
    val narrowings: Vector[View.Narrowing],
    // Positions selected with nothing below them but what every object carries (7.2, rule 6): where `View.none` is
    // mounted (1.1). A path ending there selects everything below it, which is why they are kept apart.
    private[mapper] val bare: Vector[PropertyPath[E, ?]]
):
  // The constructor of 1.0, which every inlined `View.apply` calls.
  @scala.annotation.publicInBinary private def this(
      root: TypeToken[E],
      paths: Vector[PropertyPath[E, ?]],
      isAll: Boolean,
      narrowings: Vector[View.Narrowing]
  ) = this(root, paths, isAll, narrowings, Vector.empty)

  /** Both selections. */
  def ++(other: View[E]): View[E] =
    if isAll || other.isAll then View.all[E](using root)
    else new View(root, (paths ++ other.paths).distinct, false, (narrowings ++ other.narrowings).distinct, (bare ++ other.bare).distinct)

  /** The selection below `path`, as a view of what it reaches: every path that continues below `path`, shortened; all of
    * it if a path ends at `path` (7.2, rule 3). Narrowings stay with the root.
    */
  def at[V](path: PropertyPath[E, V])(using reached: TypeToken[V]): View[V] =
    val prefix = members(path.steps)
    // The steps `path` takes after its last member, `_.tags.each`'s element step: the view of what they reach starts
    // after them (1.1; 1.0 kept them, which gave `View(Tag[*].label)` for `at(_.tags.each)`).
    val into = path.steps.drop(path.steps.lastIndexWhere(_.isInstanceOf[PathStep.Member]) + 1).toVector
    if isAll || paths.exists(p => members(p.steps) == prefix) then View.all[V]
    else new View[V](reached, below(paths, prefix, into, reached), false, Vector.empty, below(bare, prefix, into, reached))

  /** The paths of `ps` that continue below the members `prefix`, from where `prefix` and then `into` end. */
  private def below[V](
      ps: Vector[PropertyPath[E, ?]],
      prefix: Vector[String],
      into: Vector[PathStep],
      reached: TypeToken[V]
  ): Vector[PropertyPath[V, ?]] =
    ps.flatMap { p =>
      val ms = members(p.steps)
      if ms.length > prefix.length && ms.take(prefix.length) == prefix then
        // The steps after the prefix's last member step, elements and keys included unless `path` took them.
        val steps = p.steps
        var seen  = 0
        var i     = 0
        while seen < prefix.length do
          if steps(i).isInstanceOf[PathStep.Member] then seen += 1
          i += 1
        if into.nonEmpty && steps.slice(i, i + into.length) == into then i += into.length
        Some(PropertyPath.fromSteps[V](reached, steps.drop(i)*))
      else None
    }.distinct

  /** Selections for the subtype `S`'s own properties (7.2, rule 7), applied to every object of class `S` or below it at
    * the view's root.
    */
  def narrow[S <: E](sub: View[S])(using s: TypeToken[S]): View[E] =
    new View(root, paths, isAll, (narrowings :+ View.Narrowing(Vector.empty, Reflection.of[S], sub)).distinct, bare)

  /** Selections for the subtype `S`'s own properties at the position `at` reaches (7.2, rule 7): a property whose type
    * is polymorphic, the elements of a collection of such a type, the values of a map. `at` is a path of this view,
    * `_.cover.get.get` or `_.items.each`; only its member steps count. The narrowing applies to every object of class `S`
    * or below it there, wherever the view selects that position and continues below it; where the view selects
    * everything below the position, the subtype's properties are selected anyway (rule 3).
    */
  def narrowAt[S](at: PropertyPath[E, ?], sub: View[S])(using s: TypeToken[S]): View[E] =
    new View(root, paths, isAll, (narrowings :+ View.Narrowing(members(at.steps), Reflection.of[S], sub)).distinct, bare)

  /** `sub` below the position the selector reaches (7.2, rule 10): `View[BlogPost](_.title).mount(_.author, User.summary)`
    * writes the author as `User.summary` selects. The selector ends where a path may end: at an `Option` (`_.author`, not
    * `_.author.get.get`), at a collection's elements (`_.tags.each`), at a map's values (`_.byName.eachValue`). The
    * entity graph's subgraph, by value. Since 1.1.
    */
  inline def mount[V](inline at: E => Any, sub: View[V]): View[E] =
    mountAt(PropertyPath.all[E](at)(using root).head, sub)

  /** `sub` below the position `at` reaches (7.2, rule 10): an object, the elements of a collection (`_.tags.each`) or the
    * values of a map. The position is selected, and below it what `sub` selects: everything for `View.all`, as a path
    * that ends there; for `View.none` only what every object carries (rule 6); `sub`'s narrowings move with it. A view
    * that already selects everything below `at` stays as it is. `sub` is a view of the class found at `at`; its paths
    * are resolved there when the view is compiled, as every path is (7.4). Since 1.1.
    */
  def mountAt[V](at: PropertyPath[E, ?], sub: View[V]): View[E] =
    if isAll then this
    else if sub.isAll then new View(root, (paths :+ at).distinct, false, narrowings, bare)
    else
      val base   = at.asInstanceOf[PropertyPath[E, V]]
      val prefix = members(at.steps)
      // A sub-view without paths selects the position itself and nothing below it but what every object carries.
      val here   = if sub.paths.isEmpty then Vector(at) else Vector.empty
      new View(
        root,
        (paths ++ sub.paths.map(p => base / p)).distinct,
        false,
        (narrowings ++ sub.narrowings.map(n => View.Narrowing(prefix ++ n.at, n.subtype, n.view))).distinct,
        (bare ++ here ++ sub.bare.map(p => base / p)).distinct
      )

  private def members(steps: IndexedSeq[PathStep]): Vector[String] = steps.iterator.collect { case PathStep.Member(n) => n }.toVector

  override def equals(o: Any): Boolean = o match
    case v: View[?] =>
      v.isAll == isAll && v.root.tpe == root.tpe && v.paths.map(_.steps).toSet == paths.map(_.steps).toSet &&
      v.narrowings.map(_.key).toSet == narrowings.map(_.key).toSet && v.bare.map(_.steps).toSet == bare.map(_.steps).toSet
    case _ => false
  override def hashCode: Int = (paths.map(_.steps).toSet, isAll, root.tpe, bare.map(_.steps).toSet).hashCode
  override def toString: String =
    if isAll then "View.all"
    else
      val n = narrowings.map(n => s"narrow[${n.subtype.name}${if n.at.isEmpty then "" else n.at.mkString(" at ", ".", "")}]${n.view}")
      (paths.map(_.render) ++ bare.map(b => s"${b.render} alone") ++ n).mkString("View(", ", ", ")")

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
