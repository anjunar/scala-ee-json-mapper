package com.anjunar.scalaee.json.mapper.internal

import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{InputRules, Problem, UnknownType}

/** The check of a typed partial document (docs/ARCHITECTURE.md 9.8): what can be known without a target and without
  * the resolver. Names, forms, type keys and the view; whether a property is bound for input. Whether a value may be
  * written to an object, and whether it equals the current one, needs the object: `prepare(patch, target)` decides it.
  * The rules decide as they do in phase 1, except that what a lenient rule ignores is noted only there.
  */
private[mapper] final class PatchCheck(typeKey: String, rules: InputRules, accessKey: String = "$access"):
  import BoundPropertyImpl.*

  val problems     = ArrayBuffer.empty[Problem]
  private val path = new java.util.ArrayList[Any]()

  private def problem(code: String, message: String): Unit =
    problems += new Problem(Vector.from(scala.collection.immutable.ArraySeq.unsafeWrapArray(path.toArray)), code, message)

  private def at(k: Any)(body: => Unit): Unit =
    path.add(k)
    body
    val _ = path.remove(path.size - 1)

  def root(json: Json, form: Form, node: ViewNode): Unit = form match
    case o: Form.Obj =>
      json match
        case jo: Json.Obj => obj(jo, o, node)
        case other        => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")
    case other => value(json, other, node)

  private def obj(o: Json.Obj, form: Form.Obj, node: ViewNode): Unit =
    val named: BindingImpl | Null = o.get(typeKey) match
      case Some(Json.Str(n)) =>
        form.bindingNamed(n).orNull match
          case null =>
            // Under UnknownType.Declared a concrete declared class reads it (6.7); prepare notes it.
            val declared = if rules.unknownType == UnknownType.Declared then form.concreteDeclaredBinding else null
            if declared == null then at(typeKey)(problem("unknown-subtype", s"${form.unknownSubtype(n)} (6.7)"))
            declared
          case b => b
      case Some(other) =>
        at(typeKey)(problem("type-mismatch", s"expected a string, found ${Form.found(other)}"))
        null
      case None => if form.polymorphic then null else form.onlyBinding
    if named != null || !o.contains(typeKey) then
      // Without a type key at a polymorphic position the class is the target's: a key is known if a candidate knows it.
      val candidates = if named != null then Vector(named.nn) else form.candidateBindings
      val nodeC      = if named != null then node.forClass(named.nn.descriptor) else node
      for (k, v) <- o.fields if k != typeKey && k != accessKey do
        at(k) {
          candidates.iterator.map(_.propertyImpl(k)).find(_ != null) match
            case None => if rules.unknownProperty && !candidates.exists(_.inlineInput != null) then problem("unknown-property", s"$k is not a property of ${form.declaredClass.name}")
            case Some(p) =>
              val bp = p.nn
              // An owner pointer is never read (XR-O6); whether the document only repeats it needs the target: prepare decides.
              if bp.ownerPointer then ()
              else if !(bp.isIdentity || bp.always || nodeC.selects(bp.memberName)) then
                if rules.notAccepted then problem("not-accepted", s"${bp.name} is not selected by the view")
              else if !bp.input then
                if rules.notAccepted then problem("not-accepted", s"${bp.name} is not bound for input")
              else if bp.isIdentity && (v == Json.Null || v == Json.Str("")) then ()
              else property(v, bp, if bp.isIdentity then ViewNode.All else nodeC.below(bp.memberName))
        }

  private def property(j: Json, p: BoundPropertyImpl, node: ViewNode): Unit = p.kind match
    case ListK | SetK =>
      j match
        case Json.Arr(es) => es.indices.foreach(i => at(i)(value(es(i), p.valueForm, node)))
        case Json.Null    => if rules.nullCollection then problem("null-not-allowed", "null for a collection")
        case other        => problem("type-mismatch", s"expected an array, found ${Form.found(other)}")
    case MapK =>
      j match
        case o: Json.Obj => entries(o, p.keyForm.nn, p.valueForm, node)
        case Json.Null   => if rules.nullCollection then problem("null-not-allowed", "null for a collection")
        case other       => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")
    case _ => value(j, p.valueForm, node)

  private def entries(o: Json.Obj, key: Form.Leaf, v: Form, node: ViewNode): Unit =
    for (k, x) <- o.fields do
      at(k) {
        Reader.decodeKey(k, key) match
          case Left((code, cause)) => problem(code, cause)
          case Right(_)            => value(x, v, node)
      }

  private def value(j: Json, form: Form, node: ViewNode): Unit = form match
    case o: Form.Opt => if j != Json.Null then value(j, o.inner, node)
    case r: Form.Ref => reference(j, r)
    case _ if j == Json.Null && (form ne Form.AnyJson) => problem("null-not-allowed", "null for a property that is not optional")
    case l: Form.Leaf =>
      l.decode(j) match
        case Left((code, cause)) => problem(code, cause)
        case Right(_)            => ()
    case o: Form.Obj =>
      j match
        case jo: Json.Obj => obj(jo, o, node)
        case other        => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")
    case c: Form.Coll =>
      j match
        case Json.Arr(es) => es.indices.foreach(i => at(i)(value(es(i), c.element, node)))
        case other        => problem("type-mismatch", s"expected an array, found ${Form.found(other)}")
    case m: Form.MapF =>
      j match
        case o: Json.Obj => entries(o, m.key, m.value, node)
        case other       => problem("type-mismatch", s"expected an object, found ${Form.found(other)}")

  /** A reference (8.4, XR-O4): `null`, or an object with the target's identity, a known type key and no other key. */
  private def reference(j: Json, r: Form.Ref): Unit = j match
    case Json.Null => ()
    case o: Json.Obj =>
      r.check()
      val id = r.identity
      o.get(typeKey) match
        case Some(Json.Str(n)) =>
          if r.target.bindingNamed(n).isEmpty && rules.unknownType != UnknownType.Declared then
            at(typeKey)(problem("unknown-subtype", s"${r.target.unknownSubtype(n)} (6.7)"))
        case Some(other) => at(typeKey)(problem("type-mismatch", s"expected a string, found ${Form.found(other)}"))
        case None        => ()
      for (k, _) <- o.fields if k != typeKey && k != accessKey && k != id.name do
        if rules.notAccepted then at(k)(problem("not-accepted", s"$k belongs to the target, which a document does not change through a reference (8.4)"))
      o.get(id.name) match
        case None | Some(Json.Null) | Some(Json.Str("")) =>
          problem("reference-not-found", s"a reference names an existing ${r.target.declaredClass.name} by its identity; without one it would be new (8.4)")
        case Some(v) =>
          at(id.name) {
            r.identityLeaf.decode(v) match
              case Left((code, cause)) => problem(code, cause)
              case Right(_)            => ()
          }
    case other => problem("type-mismatch", s"expected null or an object with the identity of ${r.target.declaredClass.name} (a reference), found ${Form.found(other)}")
