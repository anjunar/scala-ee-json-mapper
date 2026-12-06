package com.anjunar.scalaee.json.mapper

import java.util.concurrent.ConcurrentHashMap

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, ObjectAccess, ObjectState, ReferenceRequest, Resolution}
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.validation.Validator
import com.anjunar.scalaee.validation.spi.PropertyNameProvider

/** The mapper of 15.1, J0's subset: immutable, built once, shared. Trees in, trees out. */
final class JsonMapper private (
    val bindings: Bindings,
    val access: AccessControl,
    val resolver: EntityResolver,
    val validator: Option[Validator],
    val typeKey: String
):
  private val views = new ConcurrentHashMap[View[?], ViewNode]()

  def properties: PropertyResolver = bindings.resolver

  def compiled(view: View[?]): ViewNode =
    val cached = views.get(view)
    if cached != null then cached
    else
      val node  = view.compile(bindings.resolver)
      val prior = views.putIfAbsent(view, node)
      if prior != null then prior else node

  private def rootForm[T](t: TypeToken[T]): Form = bindings.form(t.tpe, "the root")

  private def rootObj[T](t: TypeToken[T]): Form.Obj = rootForm(t) match
    case o: Form.Obj => o
    case other       => throw BindingException(s"${t.tpe.show}: a merge needs a described class at the root")

  // writing (8)

  def write[T](value: T, view: View[T])(using t: TypeToken[T]): Json =
    val w = Writer(typeKey, inputOnly = false)
    w.result(w.root(value, rootForm(t), compiled(view), (o, b) => access.root(o, b.model, ObjectState.Existing)))

  def write[T](value: T)(using t: TypeToken[T]): Json = write(value, View.all[T])

  /** The properties bound for input only: what change tracking compares (12.2). */
  private[mapper] def writeInput[T](value: T, view: View[T])(using t: TypeToken[T]): Json =
    val w = Writer(typeKey, inputOnly = true)
    w.result(w.root(value, rootForm(t), compiled(view), (o, b) => access.root(o, b.model, ObjectState.Existing)))

  // creating (6.6, 9.3)

  def prepareNew[T](json: Json, view: View[T], options: MergeOptions)(using t: TypeToken[T]): PreparedChange[T] =
    val p1 = Phase1(this, options)
    val d  = p1.created(json, rootForm(t), compiled(view))
    var result: PreparedChange[T] = null
    p1.rounds((requests, answer) => answer(resolver.resolve(requests)))(() =>
      result = p1.finish(() => p1.realizeRoot(d).asInstanceOf[T], validator, rootNew = false)
    )
    result

  def prepareNew[T](json: Json)(using t: TypeToken[T]): PreparedChange[T] = prepareNew(json, View.all[T], MergeOptions.default)

  def read[T](json: Json, view: View[T])(using t: TypeToken[T]): T = prepareNew(json, view, MergeOptions.default).orThrow().apply().target
  def read[T](json: Json)(using t: TypeToken[T]): T                = read(json, View.all[T])

  // merging (9)

  def prepare[T](json: Json, target: T, view: View[T], options: MergeOptions)(using t: TypeToken[T]): PreparedChange[T] =
    var result: PreparedChange[T] = null
    prepareAsync(json, target, view, options, (requests, answer) => answer(resolver.resolve(requests)))(r => result = r)
    result

  def prepare[T](json: Json, target: T)(using t: TypeToken[T]): PreparedChange[T] = prepare(json, target, View.all[T], MergeOptions.default)

  /** A-J10, the sketch: phase 1 with a resolver that answers later. The rounds take a callback; phase 2 is unchanged. */
  def prepareAsync[T](json: Json, target: T, view: View[T], options: MergeOptions, resolveRound: (Seq[ReferenceRequest], Seq[Resolution] => Unit) => Unit)(done: PreparedChange[T] => Unit)(using t: TypeToken[T]): Unit =
    val p1 = Phase1(this, options)
    p1.existing(json, target.asInstanceOf[AnyRef], rootObj(t), compiled(view))
    p1.rounds(resolveRound)(() => done(p1.finish(() => target, validator, rootNew = options.target == ObjectState.New)))

  def merge[T](json: Json, target: T, view: View[T])(using t: TypeToken[T]): Applied[T] =
    prepare(json, target, view, MergeOptions.default).orThrow().apply()

  // change tracking (12)

  def track[T](model: T, view: View[T], always: Set[String] = Set.empty)(using t: TypeToken[T]): Tracked[T] =
    new Tracked[T](model, () => writeInput(model, view), bindings.form(t.tpe, "the root"), typeKey, always)

  // metadata

  def bindingOf[T](using t: TypeToken[T]): Binding = bindings.binding(t.tpe)
  def propertyNames: PropertyNameProvider        = JsonNames(bindings)

  def withAccess(a: AccessControl): JsonMapper     = new JsonMapper(bindings, a, resolver, validator, typeKey)
  def withResolver(r: EntityResolver): JsonMapper  = new JsonMapper(bindings, access, r, validator, typeKey)

object JsonMapper:
  final class Builder private[JsonMapper] ():
    private var accessControl: AccessControl | Null = null
    private var entityResolver: EntityResolver      = EntityResolver.contained
    private var validatorOpt: Option[Validator]     = None
    private var key                                 = "@type"
    private var engine: PropertyResolver | Null     = null
    private lazy val bindings                       = Bindings(if engine == null then new PropertyResolver else engine.nn)

    def access(a: AccessControl): Builder         = { accessControl = a; this }
    def resolver(r: EntityResolver): Builder      = { entityResolver = r; this }
    def properties(r: PropertyResolver): Builder  = { engine = r; this }
    /** J0: a validator, built by the application with `traversal(NoCascade)` (10.3; see the J0 report on XR-J1). */
    def validation(v: Validator): Builder         = { validatorOpt = Some(v); this }
    def typeKey(k: String): Builder               = { key = k; this }
    def propertyNames: PropertyNameProvider       = JsonNames(bindings)
    def build(): JsonMapper =
      if accessControl == null then throw IllegalStateException("a mapper names its access control; AccessControl.permitAll has to be written out (6.2)")
      new JsonMapper(bindings, accessControl.nn, entityResolver, validatorOpt, key)

  def builder: Builder = new Builder

  /** For the browser, tests and tools. */
  lazy val permitAll: JsonMapper = builder.access(AccessControl.permitAll).build()
