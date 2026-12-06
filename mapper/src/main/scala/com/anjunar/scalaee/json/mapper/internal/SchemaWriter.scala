package com.anjunar.scalaee.json.mapper.internal

import scala.collection.immutable.VectorBuilder

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.SchemaFor
import com.anjunar.scalaee.reflection.Type

/** JSON Schema, draft 2020-12, for the documents a binding and a view describe (docs/ARCHITECTURE.md 13.1). Without
  * constraints: those come with Validation in J4.
  *
  * Every described class below the root is defined under `$defs`, once per selection (its applied type, its view node
  * and its required node), and referenced with `$ref`; a position that meets the root's own selection refers to `#`.
  * Names are the type names, with `_2`, `_3` for further selections of one class. Output is deterministic: properties
  * in the binding's order, candidates of a sealed hierarchy in declaration order and of an open one by type name.
  */
private[mapper] final class SchemaWriter(bindings: Bindings, use: SchemaFor, typeKey: String, typeKeyEverywhere: Boolean):
  import BoundPropertyImpl.*

  private final case class Key(tpe: Type, node: ViewNode, req: ViewNode)

  private val names    = new java.util.HashMap[Key, String]()
  private val used     = new java.util.HashMap[String, Integer]()
  private val defs     = new VectorBuilder[(String, Json)]
  private var rootKey: Key | Null = null

  def root(form: Form, node: ViewNode, req: ViewNode): Json =
    val body = form match
      case o: Form.Obj if !o.polymorphic =>
        val b = bindings.binding(o.declared)
        rootKey = Key(o.declared, node.forClass(b.descriptor), req)
        objectSchema(b, o, node, req) match
          case j: Json.Obj => j.fields
          case _           => Vector.empty
      case other =>
        schemaOf(other, node, req) match
          case j: Json.Obj => j.fields
          case _           => Vector.empty
    val d = defs.result()
    new Json.Obj(
      (("$schema" -> Json.Str("https://json-schema.org/draft/2020-12/schema")) +: body) ++
        (if d.isEmpty then Vector.empty else Vector("$defs" -> new Json.Obj(d)))
    )

  private def includes(p: BoundPropertyImpl): Boolean = use match
    case SchemaFor.Output => p.output
    case SchemaFor.Create => p.inputOnCreate
    case SchemaFor.Update => p.inputOnUpdate

  /** 6.6: an immutable value is rebuilt from an update, so its constructor properties are taken. */
  private def includes(b: BindingImpl, p: BoundPropertyImpl): Boolean =
    includes(p) || use == SchemaFor.Update && b.immutableValue && p.input && p.ctorParam.isDefined

  private def objectSchema(b: BindingImpl, at: Form.Obj, viewNode: ViewNode, req: ViewNode): Json =
    val node     = viewNode.forClass(b.descriptor)
    val props    = new VectorBuilder[(String, Json)]
    val required = new VectorBuilder[Json]
    var extra: Json | Null = null
    if typeKeyEverywhere && b.inHierarchy && !at.polymorphic && use == SchemaFor.Output then
      props += typeKey -> Json.Obj("const" -> Json.Str(b.typeName))
      required += Json.Str(typeKey)
    for p <- b.ordered do
      if includes(b, p) && (p.isIdentity || p.always || node.selects(p.memberName)) then
        val below = if p.always then ViewNode.All else node.below(p.memberName)
        val rq    = req.below(p.memberName)
        val s     = propertySchema(p, below, rq)
        if p.inline then extra = s
        else
          props += p.name -> s
          val isRequired = use match
            case SchemaFor.Output => p.isIdentity || req.selects(p.memberName)
            case SchemaFor.Create => b.requiredOnCreate.contains(p) || req.selects(p.memberName)
            case SchemaFor.Update => false
          if isRequired then required += Json.Str(p.name)
    val r = required.result()
    val fields = Vector("type" -> Json.Str("object"), "properties" -> new Json.Obj(props.result())) ++
      (if r.isEmpty then Vector.empty else Vector("required" -> Json.Arr(r))) ++
      (if extra == null then Vector.empty else Vector("additionalProperties" -> extra.nn))
    new Json.Obj(fields)

  private def propertySchema(p: BoundPropertyImpl, node: ViewNode, req: ViewNode): Json =
    if p.inline then
      p.valueForm match
        case mf: Form.MapF if p.kind != MapK => schemaOf(mf.value, node, req)
        case f                               => schemaOf(f, node, req)
    else
      p.kind match
        case ListK => Json.Obj("type" -> Json.Str("array"), "items" -> schemaOf(p.valueForm, node, req))
        case SetK  => Json.Obj("type" -> Json.Str("array"), "items" -> schemaOf(p.valueForm, node, req), "uniqueItems" -> Json.True)
        case MapK  => mapSchema(p.keyForm.nn, p.valueForm, node, req)
        case _     => schemaOf(p.valueForm, node, req)

  private def mapSchema(key: Form.Leaf, value: Form, node: ViewNode, req: ViewNode): Json =
    val names = key match
      case e: Form.Enum => Vector("propertyNames" -> Json.Obj("enum" -> Json.Arr(e.caseNames.map(Json.Str(_)))))
      case Form.Uuid    => Vector("propertyNames" -> Json.Obj("format" -> Json.Str("uuid")))
      case _: Form.Integral | Form.BigI => Vector("propertyNames" -> Json.Obj("pattern" -> Json.Str("^-?(0|[1-9][0-9]*)$")))
      case _            => Vector.empty
    new Json.Obj(Vector("type" -> Json.Str("object"), "additionalProperties" -> schemaOf(value, node, req)) ++ names)

  private def leaf(t: String, more: (String, Json)*): Json = new Json.Obj(("type" -> Json.Str(t)) +: more.toVector)

  private def schemaOf(form: Form, node: ViewNode, req: ViewNode): Json = form match
    case Form.Str  => leaf("string")
    case Form.Bool => leaf("boolean")
    case i: Form.Integral =>
      if i.asString then leaf("string", "pattern" -> Json.Str("^-?(0|[1-9][0-9]*)$"))
      else if i.min == Long.MinValue then leaf("integer")
      else leaf("integer", "minimum" -> Json.Num(i.min), "maximum" -> Json.Num(i.max))
    case Form.F64 | Form.F32 | Form.BigD => leaf("number")
    case Form.BigI                       => leaf("integer")
    case Form.Chr                        => leaf("string", "minLength" -> Json.Num(1), "maxLength" -> Json.Num(1))
    case Form.Uuid                       => leaf("string", "format" -> Json.Str("uuid"))
    case Form.Bytes                      => leaf("string", "contentEncoding" -> Json.Str("base64"))
    case Form.AnyJson                    => Json.Obj.empty
    case c: Form.Codec                   => c.codec.schema
    case e: Form.Enum                    => leaf("string", "enum" -> Json.Arr(e.caseNames.map(Json.Str(_))))
    case o: Form.Opt                     => Json.Obj("anyOf" -> Json.Arr(Vector(schemaOf(o.inner, node, req), leaf("null"))))
    case c: Form.Coll =>
      val items = Vector("type" -> Json.Str("array"), "items" -> schemaOf(c.element, node, req))
      new Json.Obj(if c.kind == Form.CollKind.Set then items :+ ("uniqueItems" -> Json.True) else items)
    case m: Form.MapF => mapSchema(m.key, m.value, node, req)
    case o: Form.Obj =>
      if !o.polymorphic then
        val b = o.candidateBindings.head
        reference(o.declared, b, o, node, req)
      else
        val bs = o.candidateBindings
        val ordered = if o.declaredClass.modifiers.isSealed then bs else bs.sortBy(_.typeName)
        val alternatives = ordered.map { b =>
          val tpe = if b.descriptor.id == o.declaredClass.id then o.declared else Type.Class(b.descriptor.id)
          val tag = Json.Obj(
            "properties" -> Json.Obj(typeKey -> Json.Obj("const" -> Json.Str(b.typeName))),
            "required"   -> Json.Arr(Vector(Json.Str(typeKey)))
          )
          Json.Obj("allOf" -> Json.Arr(Vector(reference(tpe, b, o, node, req), tag)))
        }
        Json.Obj("anyOf" -> Json.Arr(alternatives))

  private def reference(tpe: Type, b: BindingImpl, at: Form.Obj, viewNode: ViewNode, req: ViewNode): Json =
    val key = Key(tpe, viewNode.forClass(b.descriptor), req)
    if rootKey != null && key == rootKey.nn then Json.Obj("$ref" -> Json.Str("#"))
    else
      var name = names.get(key)
      if name == null then
        val base = tpe match
          case Type.Applied(_, _) => tpe.show.replaceAll("[^A-Za-z0-9_]+", "_").replaceAll("_+$", "")
          case _                  => b.typeName
        val n = used.merge(base, 1, (a, c) => a + c)
        name = if n == 1 then base else s"${base}_$n"
        names.put(key, name)
        // Registered before the body is built, so that a recursive position refers to it.
        val body = objectSchema(b, at, viewNode, req)
        defs += name -> body
      Json.Obj("$ref" -> Json.Str("#/$defs/" + name))
