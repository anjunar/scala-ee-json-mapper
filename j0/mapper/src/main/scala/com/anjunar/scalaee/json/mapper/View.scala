package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.TypeToken

/** A selection of canonical paths from one root type (7.1). Immutable; selects, never permits. */
final class View[E] (val root: TypeToken[E], val paths: Vector[PropertyPath[E, ?]], val isAll: Boolean):
  def ++(other: View[E]): View[E] =
    if isAll || other.isAll then View.all[E](using root) else new View(root, (paths ++ other.paths).distinct, false)

  /** The tree the walk follows (7.1): resolved once, checked against the model, keyed by member names. */
  def compile(resolver: PropertyResolver): ViewNode =
    if isAll then ViewNode.All
    else
      paths.foreach(p => resolver.resolve(p)) // a path that does not resolve fails here (R-P14)
      ViewNode.of(paths.map(_.steps))

  override def equals(o: Any): Boolean = o match
    case v: View[?] => v.isAll == isAll && v.paths.toSet == paths.toSet && v.root == root
    case _          => false
  override def hashCode: Int = paths.toSet.hashCode ^ isAll.hashCode
  override def toString: String = if isAll then "View.all" else paths.map(_.render).mkString("View(", ", ", ")")

object View:
  def all[E](using root: TypeToken[E]): View[E]  = new View(root, Vector.empty, true)
  def none[E](using root: TypeToken[E]): View[E] = new View(root, Vector.empty, false)
  inline def apply[E](inline selectors: (E => Any)*)(using root: TypeToken[E]): View[E] =
    new View(root, PropertyPath.all[E](selectors*).toVector, false)
  def of[E](paths: PropertyPath[E, ?]*)(using root: TypeToken[E]): View[E] = new View(root, paths.toVector, false)

/** A node of a compiled view (7.2): `all`, or the selected member names with the node below each. Holders, `Option`
  * and the steps into elements, keys and values are transparent. A lookup allocates nothing.
  */
final class ViewNode private (val all: Boolean, private val children: java.util.HashMap[String, ViewNode]):
  def selects(member: String): Boolean = all || children.containsKey(member)
  def below(member: String): ViewNode =
    if all then this
    else
      val c = children.get(member)
      if c == null then ViewNode.Nothing else c
  override def toString: String =
    if all then "*"
    else
      val keys = new java.util.ArrayList[String](children.keySet)
      java.util.Collections.sort(keys)
      val parts = (0 until keys.size).map(i => s"${keys.get(i)}: ${children.get(keys.get(i))}")
      parts.mkString("{", ", ", "}")

object ViewNode:
  val All: ViewNode     = new ViewNode(true, new java.util.HashMap())
  val Nothing: ViewNode = new ViewNode(false, new java.util.HashMap())

  /** Rule 3 of 7.2: a path that ends at a property selects everything below it; one that continues selects only what
    * the paths select there.
    */
  def of(paths: Seq[Seq[PathStep]]): ViewNode =
    final class Draft:
      var all                                      = false
      val children: scala.collection.mutable.LinkedHashMap[String, Draft] = scala.collection.mutable.LinkedHashMap.empty
      def freeze: ViewNode =
        if all then All
        else
          val m = new java.util.HashMap[String, ViewNode]()
          children.foreach((k, v) => m.put(k, v.freeze))
          new ViewNode(false, m)
    val root = Draft()
    for steps <- paths do
      val members = steps.collect { case PathStep.Member(name) => name }
      var node    = root
      for name <- members do node = node.children.getOrElseUpdate(name, Draft())
      if members.nonEmpty then node.all = true
    root.freeze
