package com.anjunar.scalaee.json.mapper.internal

import scala.collection.mutable

import com.anjunar.scalaee.json.mapper.Reach
import com.anjunar.scalaee.reflection.Type

/** What a call reaches under a compiled view (docs/ARCHITECTURE.md 11.6, point 3), walked over the forms and bindings
  * the reader and the writer use, so that the two cannot differ: a property is reached where binding and view let the
  * reader or the writer through, the identity and `@JsonAlways` always, these with everything below them. The walk
  * follows the view's tree, which is finite, and stops at `everything`, at a property that holds no objects and at the
  * identity and `@JsonAlways` properties: a recursive model needs no guard.
  */
private[mapper] object Reaches:

  /** From an object of `binding`'s class at a place whose view node is `node`. */
  def of(binding: BindingImpl, node: ViewNode): Reach =
    val out = mutable.LinkedHashSet.empty[Vector[String]]
    val _   = ofBinding(binding, node, Vector.empty, out)
    result(Type.Class(binding.descriptor.id), out)

  /** From the root of a call of the form `form` under `node`. */
  def of(root: Type, form: Form, node: ViewNode): Reach =
    val out = mutable.LinkedHashSet.empty[Vector[String]]
    val _   = walk(form, node, Vector.empty, out)
    result(root, out)

  private def result(root: Type, out: mutable.LinkedHashSet[Vector[String]]): Reach =
    if out.contains(Vector.empty) then new Reach(root, true, Vector.empty) else new Reach(root, false, out.toVector)

  /** Whether anything is reached below `prefix`. */
  private def walk(form: Form, node: ViewNode, prefix: Vector[String], out: mutable.LinkedHashSet[Vector[String]]): Boolean =
    form match
      case o: Form.Obj =>
        var any = false
        o.candidateBindings.foreach(b => if ofBinding(b, node, prefix, out) then any = true)
        any
      // A reference is its identity, and its target where the view continues through it (8.4): the path names the step.
      case r: Form.Ref  => r.expands(node) && walk(r.target, node.below(r.adapter.targetMember), prefix :+ r.adapter.targetMember, out)
      case o: Form.Opt  => walk(o.inner, node, prefix, out)
      case c: Form.Coll => walk(c.element, node, prefix, out)
      case m: Form.MapF => walk(m.value, node, prefix, out)
      case _            => false

  private def ofBinding(b: BindingImpl, node: ViewNode, prefix: Vector[String], out: mutable.LinkedHashSet[Vector[String]]): Boolean =
    val n = node.forClass(b.descriptor)
    if n.all then
      out += prefix
      true
    else
      var any = false
      b.bound.foreach { q =>
        val name = q.memberName
        if q.isIdentity || q.always then
          out += prefix :+ name
          any = true
        else if q.ownerPointer then
          // Written where a path names it, as the owner's identity: the path ends there (8.5, XR-O6).
          if n.names(name) then
            out += prefix :+ name
            any = true
        else if n.selects(name) then
          val below = n.below(name)
          // A property whose subtree reaches nothing is still read or written itself: its path ends there.
          if below.all || !q.holdsObjects || !walk(q.valueForm, below, prefix :+ name, out) then out += prefix :+ name
          any = true
      }
      any
