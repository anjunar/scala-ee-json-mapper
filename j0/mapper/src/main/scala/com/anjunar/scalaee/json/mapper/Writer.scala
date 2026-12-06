package com.anjunar.scalaee.json.mapper

import scala.collection.immutable.VectorBuilder

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.spi.{ObjectAccess, ObjectState}

/** The walk of 8.1: the object graph beside the binding, the view's node and the access control's answer. One instance
  * per call; problems are collected and thrown together.
  */
private[mapper] final class Writer(typeKey: String, inputOnly: Boolean):
  private val onPath   = new java.util.ArrayList[AnyRef]()
  private val path     = new java.util.ArrayList[Any]()
  private val problems = new VectorBuilder[Problem]
  private var failed   = false

  private def problem(code: String, message: String): Json =
    failed = true
    problems += Problem(Vector.from(path.toArray), code, message)
    Json.Null

  def result(json: Json): Json =
    if failed then throw JsonMappingException(Problems(problems.result()))
    json

  def root(rootValue: Any, form: Form, node: ViewNode, rootAccess: (AnyRef, Binding) => ObjectAccess): Json =
    form match
      case o: Form.Obj =>
        if rootValue == null then Json.Null
        else
          val obj = rootValue.asInstanceOf[AnyRef]
          val b   = o.bindingFor(obj)
          if b == null then problem("not-described", s"${obj.getClass.getName} is not described")
          else writeObject(obj, b, o.polymorphic, node, rootAccess(obj, b))
      case other => value(rootValue, other, node, null, null)

  private def onPathContains(o: AnyRef): Boolean =
    var i = 0
    while i < onPath.size do
      if onPath.get(i) eq o then return true
      i += 1
    false

  private def isOutput(p: BoundProperty): Boolean =
    p.output && (!inputOnly || p.input && (p.writable || p.isIdentity))

  private def writeObject(o: AnyRef, b: Binding, polymorphic: Boolean, node: ViewNode, access: ObjectAccess): Json =
    val id = b.identity
    if onPathContains(o) then
      if id == null then problem("cycle", s"a cycle through ${b.descriptor.name}")
      else
        val f = new VectorBuilder[(String, Json)]
        if polymorphic then f += typeKey -> Json.Str(b.typeName)
        if access.mayRead(id.logical) then f += id.name -> property(o, id, ViewNode.All, access)
        new Json.Obj(f.result())
    else
      onPath.add(o)
      val fields = new VectorBuilder[(String, Json)]
      if polymorphic then fields += typeKey -> Json.Str(b.typeName)
      val props = b.ordered
      var i     = 0
      while i < props.length do
        val p = props(i)
        if isOutput(p) && (p.isIdentity || p.always || node.selects(p.memberName)) && access.mayRead(p.logical) then
          path.add(p.name)
          fields += p.name -> property(o, p, node.below(p.memberName), access)
          path.remove(path.size - 1)
        i += 1
      onPath.remove(onPath.size - 1)
      new Json.Obj(fields.result())

  private def property(o: AnyRef, p: BoundProperty, node: ViewNode, access: ObjectAccess): Json =
    p.kind match
      case BoundProperty.Scalar | BoundProperty.Plain => value(p.logical match
          case s: com.anjunar.scalaee.property.resolution.LogicalProperty.Scalar[Any] => s.get(o)
          case pl: com.anjunar.scalaee.property.resolution.LogicalProperty.Plain[Any] => pl.get(o)
          case _                                                                         => null
        , p.form, node, access, p)
      case BoundProperty.MapK =>
        val f  = new VectorBuilder[(String, Json)]
        val it = p.iterator(o)
        while it.hasNext do
          val (k, v) = it.next().asInstanceOf[(Any, Any)]
          val key    = keyText(k, p.keyForm.nn)
          path.add(key)
          f += key -> value(v, p.form, node, access, p)
          path.remove(path.size - 1)
        new Json.Obj(f.result())
      case _ =>
        val a  = new VectorBuilder[Json]
        val it = p.iterator(o)
        var i  = 0
        while it.hasNext do
          path.add(i)
          a += value(it.next(), p.form, node, access, p)
          path.remove(path.size - 1)
          i += 1
        Json.Arr(a.result())

  def keyText(k: Any, form: Form): String = form match
    case Form.Str            => k.asInstanceOf[String]
    case e: Form.Enum        => e.encode(k).asInstanceOf[Json.Str].value
    case l: Form.Leaf        => l.encode(k) match
        case Json.Str(s) => s
        case n: Json.Num => n.lexeme
        case other       => other.render
    case other => k.toString

  private def value(v: Any, form: Form, node: ViewNode, access: ObjectAccess | Null, p: BoundProperty | Null): Json =
    if v == null then Json.Null
    else
      form match
        case l: Form.Leaf =>
          try l.encode(v)
          catch case e: IllegalArgumentException => problem("not-finite", e.getMessage)
        case e: Form.Enum => e.encode(v)
        case o: Form.Opt =>
          v match
            case None    => Json.Null
            case Some(x) => value(x, o.inner, node, access, p)
            case other   => value(other, o.inner, node, access, p)
        case o: Form.Obj =>
          val obj = v.asInstanceOf[AnyRef]
          val b   = o.bindingFor(obj)
          if b == null then problem("not-described", s"${obj.getClass.getName} is not described")
          else
            val nested = access.nn.nested(p.nn.logical, obj, b.model, ObjectState.Existing)
            writeObject(obj, b, o.polymorphic, node, nested)
        case c: Form.Coll =>
          val a  = new VectorBuilder[Json]
          val it = v.asInstanceOf[Iterable[Any]].iterator
          var i  = 0
          while it.hasNext do
            path.add(i)
            a += value(it.next(), c.element, node, access, p)
            path.remove(path.size - 1)
            i += 1
          Json.Arr(a.result())
        case m: Form.MapF =>
          val f = new VectorBuilder[(String, Json)]
          for (k, x) <- v.asInstanceOf[Iterable[(Any, Any)]] do
            val key = keyText(k, m.key)
            path.add(key)
            f += key -> value(x, m.value, node, access, p)
            path.remove(path.size - 1)
          new Json.Obj(f.result())
