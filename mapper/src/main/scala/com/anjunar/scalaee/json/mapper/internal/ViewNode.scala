package com.anjunar.scalaee.json.mapper.internal

import com.anjunar.scalaee.json.mapper.{BindingException, View}
import com.anjunar.scalaee.property.path.PathStep
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.ClassDescriptor

/** A node of a compiled view (docs/ARCHITECTURE.md 7.1, 7.2): everything, or the selected member names with the node
  * below each. Holders, `Option` and the steps into elements, keys and values are transparent. A lookup allocates
  * nothing. A node carries the narrowings of the view at its position (rule 7: `narrow` at the root, `narrowAt` below it),
  * merged into it for an object of the subtype.
  */
private[mapper] final class ViewNode private (
    val all: Boolean,
    private val children: java.util.HashMap[String, ViewNode],
    private val narrowings: Vector[(ClassDescriptor[?], ViewNode)]
):
  def selects(member: String): Boolean = all || children.containsKey(member)

  /** Whether a path of the view names `member`: everything below a path does not (rule 3 selects, it does not name).
    * What an owner pointer is written by (8.5, XR-O6) and what expands a reference (8.4, XR-O4).
    */
  def names(member: String): Boolean = !all && children.containsKey(member)

  def below(member: String): ViewNode =
    if all then ViewNode.All
    else
      val c = children.get(member)
      if c == null then ViewNode.Nothing else c

  private val perClass = new java.util.concurrent.ConcurrentHashMap[String, ViewNode]()

  /** This node for an object of class `d`: merged with every narrowing to `d` or one of its base classes (rule 7). */
  def forClass(d: ClassDescriptor[?]): ViewNode =
    if narrowings.isEmpty || all then this
    else
      val cached = perClass.get(d.id.toString)
      if cached != null then cached
      else
        val merged = narrowings.foldLeft(new ViewNode(false, children, Vector.empty)) { case (acc, (s, n)) =>
          if d.isSubclassOf(s) then ViewNode.union(acc, n) else acc
        }
        perClass.putIfAbsent(d.id.toString, merged)
        merged

  override def toString: String =
    if all then "*"
    else
      val keys = new java.util.ArrayList[String](children.keySet)
      java.util.Collections.sort(keys)
      val parts = (0 until keys.size).map(i => s"${keys.get(i)}: ${children.get(keys.get(i))}")
      val n     = narrowings.map((d, v) => s"narrow[${d.name}]: $v")
      (parts ++ n).mkString("{", ", ", "}")

private[mapper] object ViewNode:
  val All: ViewNode     = new ViewNode(true, new java.util.HashMap(), Vector.empty)
  val Nothing: ViewNode = new ViewNode(false, new java.util.HashMap(), Vector.empty)

  def union(a: ViewNode, b: ViewNode): ViewNode =
    if a.all || b.all then All
    else
      val m = new java.util.HashMap[String, ViewNode](a.children)
      b.children.forEach((k, v) => m.merge(k, v, (x, y) => union(x, y)))
      new ViewNode(false, m, a.narrowings ++ b.narrowings)

  /** Resolves every path against the model (a path that does not resolve is a `BindingException`, R-P14) and builds the
    * tree by rule 3 of 7.2: a path that ends at a property selects everything below it, one that continues selects only
    * what the paths select there.
    */
  def compile(view: View[?], resolver: PropertyResolver): ViewNode =
    if view.isAll then All
    else
      (view.paths ++ view.bare).foreach { p =>
        try resolver.resolve(p)
        catch
          case e: BindingException => throw e
          case e: RuntimeException => throw BindingException(s"the view path ${p.render} cannot be resolved: ${e.getMessage}", e)
      }
      of(view.paths.map(_.steps), view.bare.map(_.steps), view.narrowings.map(n => (n.at, n.subtype, compile(n.view, resolver))))

  /** The tree of `view` as `compile` builds it, without resolving its paths against a model; `All` for `null`. */
  def shape(view: View[?] | Null): ViewNode =
    if view == null || view.isAll then All
    else of(view.paths.map(_.steps), view.bare.map(_.steps), view.narrowings.map(n => (n.at, n.subtype, shape(n.view))))

  /** Whether `a` selects everything `b` selects (`JsonMapper.covers`): `a` everything, or `b` not everything and each
    * member `b` selects selected by `a` with what is below it, for every object, so also for the subtypes `b` narrows
    * to (rule 7), `a` with its narrowings to them. An object of another class gets the base selections of both, which
    * the first comparison covers; one below several subtypes gets the union of theirs, which their comparisons cover.
    */
  def covers(a: ViewNode, b: ViewNode): Boolean =
    if a.all || (a eq b) then true
    else if b.all then false
    else
      var ok = true
      val it = b.children.entrySet.iterator
      while ok && it.hasNext do
        val e = it.next()
        val c = a.children.get(e.getKey)
        ok = c != null && covers(c, e.getValue)
      ok && b.narrowings.forall((s, _) => covers(a.forClass(s), b.forClass(s)))


  /** The tree of rule 3, with each narrowing at the node its members reach (rule 7). A bare position (a mounted
    * `View.none`, rule 10) is selected with nothing below it. A narrowing at a position the view does not select, or below
    * which it selects everything, changes nothing and is dropped.
    */
  private def of(paths: Seq[Seq[PathStep]], bare: Seq[Seq[PathStep]], narrowings: Seq[(Vector[String], ClassDescriptor[?], ViewNode)]): ViewNode =
    final class Draft:
      var all      = false
      val children = scala.collection.mutable.LinkedHashMap.empty[String, Draft]
      val narrowed = Vector.newBuilder[(ClassDescriptor[?], ViewNode)]
      def freeze: ViewNode =
        if all then All
        else
          val m = new java.util.HashMap[String, ViewNode]()
          children.foreach((k, v) => m.put(k, v.freeze))
          new ViewNode(false, m, narrowed.result())
    val root = Draft()
    for steps <- paths do
      val members = steps.collect { case PathStep.Member(name) => name }
      var node    = root
      for name <- members do node = node.children.getOrElseUpdate(name, Draft())
      if members.nonEmpty then node.all = true
    for steps <- bare do
      var node = root
      for name <- steps.collect { case PathStep.Member(name) => name } do
        if !node.all then node = node.children.getOrElseUpdate(name, Draft())
    for (at, d, n) <- narrowings do
      var node: Draft | Null = root
      for name <- at do
        if node != null then node = if node.nn.all then null else node.nn.children.getOrElse(name, null)
      if node != null && !node.nn.all then node.nn.narrowed += d -> n
    root.freeze
