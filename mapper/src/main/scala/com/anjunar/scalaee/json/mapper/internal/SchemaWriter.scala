package com.anjunar.scalaee.json.mapper.internal

import scala.collection.immutable.VectorBuilder

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.SchemaFor
import com.anjunar.scalaee.json.mapper.spi.{ConstraintFacts, ObjectValidator, SchemaFact}
import com.anjunar.scalaee.reflection.Type

/** JSON Schema, draft 2020-12, for the documents a binding and a view describe (docs/ARCHITECTURE.md 13.1).
  *
  * With a validator, the schemas of input (`Create`, `Update`) carry the constraints of each property, as the
  * validator's [[ConstraintFacts]] state them, turned into keywords by the JSON type of the schema they apply to:
  * `Size` is `minLength`/`maxLength` for a string, `minItems`/`maxItems` for an array, `minProperties`/`maxProperties`
  * for an object. Of an `Option` the value's schema is constrained, not `null`; a keyword the form already has is
  * replaced by the stricter bound. `Create` also requires what the constraints require. `Output` describes what is
  * written, which stored data that violates a constraint can be, and carries none.
  *
  * Every described class below the root is defined under `$defs`, once per selection (its applied type, its view node
  * and its required node), and referenced with `$ref`; a position that meets the root's own selection refers to `#`.
  * Names are the type names, with `_2`, `_3` for further selections of one class. Output is deterministic: properties
  * in the binding's order, candidates of a sealed hierarchy in declaration order and of an open one by type name.
  */
private[mapper] final class SchemaWriter(bindings: Bindings, use: SchemaFor, typeKey: String, typeKeyEverywhere: Boolean, validator: ObjectValidator | Null):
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
      if includes(b, p) && p.selectedBy(node) then
        val below = if p.always then ViewNode.All else node.below(p.memberName)
        val rq    = req.below(p.memberName)
        val s     = propertySchema(p, below, rq)
        if p.inline then extra = s
        else
          val facts = if validator == null || use == SchemaFor.Output then ConstraintFacts.none else validator.constraints(b.descriptor, p.memberName)
          props += p.name -> SchemaWriter.constrained(s, facts, "")
          val isRequired = use match
            case SchemaFor.Output => p.isIdentity || req.selects(p.memberName)
            case SchemaFor.Create => b.requiredOnCreate.contains(p) || req.selects(p.memberName) || facts.required
            case SchemaFor.Update => false
          if isRequired then required += Json.Str(p.name)
    val r = required.result()
    val fields = Vector("type" -> Json.Str("object"), "properties" -> new Json.Obj(props.result())) ++
      (if r.isEmpty then Vector.empty else Vector("required" -> Json.Arr(r))) ++
      (if extra == null then Vector.empty else Vector("additionalProperties" -> extra.nn))
    new Json.Obj(fields)

  private def propertySchema(p: BoundPropertyImpl, node: ViewNode, req: ViewNode): Json =
    if p.ownerPointer then ownerSchema(p)
    else if p.inline then
      p.valueForm match
        case mf: Form.MapF if p.kind != MapK => schemaOf(mf.value, node, req)
        case f                               => schemaOf(f, node, req)
    else
      p.kind match
        case ListK => Json.Obj("type" -> Json.Str("array"), "items" -> schemaOf(p.valueForm, node, req))
        case SetK  => Json.Obj("type" -> Json.Str("array"), "items" -> schemaOf(p.valueForm, node, req), "uniqueItems" -> Json.True)
        case MapK  => mapSchema(p.keyForm.nn, p.valueForm, node, req)
        case _     => schemaOf(p.valueForm, node, req)

  /** An owner pointer as written (8.5, XR-O6): the owner's identity and, at a polymorphic position, its type key; or
    * `null`. Only output writes one.
    */
  private def ownerSchema(p: BoundPropertyImpl): Json =
    p.checkPositions()
    val at    = p.ownerForm.nn
    val id    = p.ownerIdentity.nn
    val props = Vector.newBuilder[(String, Json)]
    val req   = Vector.newBuilder[Json]
    if at.polymorphic then
      val names = (if at.declaredClass.modifiers.isSealed then at.candidateBindings else at.candidateBindings.sortBy(_.typeName)).map(b => Json.Str(b.typeName))
      props += typeKey -> Json.Obj("enum" -> Json.Arr(names))
      req += Json.Str(typeKey)
    props += id.name -> schemaOf(id.valueForm, ViewNode.Nothing, ViewNode.Nothing)
    req += Json.Str(id.name)
    val reference = Json.Obj("type" -> Json.Str("object"), "properties" -> new Json.Obj(props.result()), "required" -> Json.Arr(req.result()))
    Json.Obj("anyOf" -> Json.Arr(Vector(reference, SchemaWriter.NullSchema)))

  /** A reference (8.4, 13.1, XR-O4): `null` or the target's identity, `{"id": …}`; in an output schema at a position
    * where the view continues through the reference, also the target as the view writes it, which a loaded reference
    * gives. Input takes the identity only.
    */
  private def referenceSchema(r: Form.Ref, node: ViewNode, req: ViewNode): Json =
    r.check()
    val id = r.identity
    val identity = Json.Obj(
      "type"       -> Json.Str("object"),
      "properties" -> Json.Obj(id.name -> schemaOf(r.identityLeaf, ViewNode.Nothing, ViewNode.Nothing)),
      "required"   -> Json.Arr(Vector(Json.Str(id.name)))
    )
    val member = r.adapter.targetMember
    val alternatives =
      if use == SchemaFor.Output && r.expands(node) then Vector(schemaOf(r.target, node.below(member), req.below(member)), identity, SchemaWriter.NullSchema)
      else Vector(identity, SchemaWriter.NullSchema)
    Json.Obj("anyOf" -> Json.Arr(alternatives))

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
    case Form.F64 | Form.F32 | Form.BigD | Form.JBigD => leaf("number")
    case Form.BigI | Form.JBigI                       => leaf("integer")
    case t: Form.Text                                 => if t.format == null then leaf("string") else leaf("string", "format" -> Json.Str(t.format.nn))
    case Form.Chr                        => leaf("string", "minLength" -> Json.Num(1), "maxLength" -> Json.Num(1))
    case Form.Uuid                       => leaf("string", "format" -> Json.Str("uuid"))
    case Form.Bytes                      => leaf("string", "contentEncoding" -> Json.Str("base64"))
    case Form.AnyJson                    => Json.Obj.empty
    case c: Form.Codec                   => c.codec.schema
    case e: Form.Enum                    => leaf("string", "enum" -> Json.Arr(e.caseNames.map(Json.Str(_))))
    // A reference admits null itself (the empty reference): an Option of one adds nothing.
    case o: Form.Opt if o.inner.isInstanceOf[Form.Ref] => schemaOf(o.inner, node, req)
    case o: Form.Opt                     => Json.Obj("anyOf" -> Json.Arr(Vector(schemaOf(o.inner, node, req), leaf("null"))))
    case c: Form.Coll =>
      val items = Vector("type" -> Json.Str("array"), "items" -> schemaOf(c.element, node, req))
      new Json.Obj(if c.kind == Form.CollKind.Set then items :+ ("uniqueItems" -> Json.True) else items)
    case r: Form.Ref  => referenceSchema(r, node, req)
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

private[mapper] object SchemaWriter:
  val NullSchema: Json = Json.Obj("type" -> Json.Str("null"))

  /** `schema` with the keywords of `facts` (13.1); `forced` is the JSON type to assume when not empty (a map's keys). */
  def constrained(schema: Json, facts: ConstraintFacts | Null, forced: String): Json =
    if facts == null || facts.value.isEmpty && facts.elements == null && facts.keys == null && facts.values == null then schema
    else
      schema match
        case o: Json.Obj =>
          o.get("anyOf") match
            case Some(Json.Arr(alternatives)) if alternatives.size == 2 && alternatives(1) == NullSchema && o.fields.size == 1 =>
              Json.Obj("anyOf" -> Json.Arr(Vector(constrained(alternatives(0), facts, forced), NullSchema)))
            case _ =>
              val tpe = if forced.nonEmpty then forced else o.get("type") match
                case Some(Json.Str(t)) => t
                case _                 => ""
              var fields = o.fields
              val it     = facts.value.iterator
              while it.hasNext do fields = fact(fields, tpe, it.next())
              if facts.elements != null then fields = nested(fields, "items", facts.elements.nn, "")
              if facts.values != null then fields = nested(fields, "additionalProperties", facts.values.nn, "")
              if facts.keys != null then
                val current = fields.collectFirst { case ("propertyNames", s) => s }.getOrElse(Json.Obj.empty)
                fields = put(fields, "propertyNames", constrained(current, facts.keys, "string"))
              new Json.Obj(fields)
        case other => other

  private def nested(fields: Vector[(String, Json)], key: String, facts: ConstraintFacts, forced: String): Vector[(String, Json)] =
    fields.map((k, v) => if k == key then k -> constrained(v, facts, forced) else k -> v)

  private def fact(fields: Vector[(String, Json)], tpe: String, f: SchemaFact): Vector[(String, Json)] = f match
    case SchemaFact.Size(min, max) =>
      val (lo, hi) = tpe match
        case "string" => ("minLength", "maxLength")
        case "array"  => ("minItems", "maxItems")
        case "object" => ("minProperties", "maxProperties")
        case _        => ("", "")
      var out = fields
      if lo.nonEmpty && min > 0 then out = bound(out, lo, BigDecimal(min), lower = true)
      if hi.nonEmpty && max != Int.MaxValue then out = bound(out, hi, BigDecimal(max), lower = false)
      out
    case SchemaFact.Minimum(v, exclusive) =>
      if tpe == "integer" || tpe == "number" then bound(fields, if exclusive then "exclusiveMinimum" else "minimum", v, lower = true)
      else fields
    case SchemaFact.Maximum(v, exclusive) =>
      if tpe == "integer" || tpe == "number" then bound(fields, if exclusive then "exclusiveMaximum" else "maximum", v, lower = false)
      else fields
    case SchemaFact.Pattern(regex) => if tpe == "string" then put(fields, "pattern", Json.Str(s"^(?:$regex)$$")) else fields
    case SchemaFact.Format(name)   => if tpe == "string" then put(fields, "format", Json.Str(name)) else fields
    case SchemaFact.Const(value)   => put(fields, "const", value)

  /** The keyword `key` with the stricter of its current value and `v`: the larger for a lower bound. */
  private def bound(fields: Vector[(String, Json)], key: String, v: BigDecimal, lower: Boolean): Vector[(String, Json)] =
    val current = fields.collectFirst { case (`key`, n: Json.Num) => n.toBigDecimal }
    val keep    = current.exists(c => if lower then c >= v else c <= v)
    if keep then fields else put(fields, key, Json.Num(v))

  private def put(fields: Vector[(String, Json)], key: String, value: Json): Vector[(String, Json)] =
    val i = fields.indexWhere(_._1 == key)
    if i < 0 then fields :+ (key -> value) else fields.updated(i, key -> value)
