package com.anjunar.scalaee.json.mapper

import java.util.concurrent.ConcurrentHashMap

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.internal.{BindingConfig, Bindings, Form, SchemaWriter, ViewNode, WriteConfig, Writer}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, JsonCodec, NamingStrategy, Unwrapper}
import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection, Type, TypeToken}

/** The mapper (docs/ARCHITECTURE.md 15.1), phase J2: bindings, views, `write`, schemas without constraints and startup
  * checks. Immutable and thread-safe: built once and shared. Trees in, trees out; text is the JSON layer's.
  *
  * Every call has a second form that takes Reflection's `Type` in place of the `TypeToken`, for glue that learns its
  * types at run time.
  */
trait JsonMapper:
  // writing (8)
  def write[T](value: T)(using TypeToken[T]): Json
  def write[T](value: T, view: View[T])(using TypeToken[T]): Json
  def write[T](value: T, view: View[T], options: WriteOptions)(using TypeToken[T]): Json
  def write(value: Any, tpe: Type, view: View[?] | Null, options: WriteOptions): Json

  // schema (13.1)
  def schema[T](using TypeToken[T]): Json
  def schema[T](view: View[T], use: SchemaFor)(using TypeToken[T]): Json
  def schema[T](view: View[T], use: SchemaFor, required: View[T])(using TypeToken[T]): Json
  def schema(tpe: Type, view: View[?] | Null, use: SchemaFor, required: View[?] | Null): Json

  // metadata and startup (6.1, 6.10, 7.3)
  def bindingOf[T](using TypeToken[T]): Binding[T]
  def bindingOf(tpe: Type): Binding[?]

  /** Builds the bindings of these classes and of everything reachable from them, every polymorphic position checked:
    * a mistake fails the start, not the first request (6.10).
    */
  def preload(classes: ClassDescriptor[?]*): Unit

  /** Resolves these views and preloads their root types (7.3). */
  def preload(view: View[?], more: View[?]*): Unit

  /** The same mapper, bindings and caches shared, for one caller (11.5). */
  def withAccess(access: AccessControl): JsonMapper

  /** The access control this mapper asks. */
  def access: AccessControl

  /** The engine's resolver this mapper resolves models and paths with. */
  def properties: PropertyResolver

object JsonMapper:
  def builder: Builder = new Builder

  /** `AccessControl.permitAll`, default configuration: for the browser, tests and tools. Its name says what it does. */
  val permitAll: JsonMapper = builder.access(AccessControl.permitAll).build()

  /** A mapper's configuration (15.2). Not thread-safe; `build` copies what it has. */
  final class Builder private[JsonMapper] ():
    private var accessControl: AccessControl | Null = null
    private var engine: PropertyResolver | Null     = null
    private var mode                                = BindingMode.All
    private var naming                              = NamingStrategy.identity
    private var codecs                              = Map.empty[Type, JsonCodec[Any]]
    private var identities                          = Vector.empty[(ClassDescriptor[?], String)]
    private var key                                 = "@type"
    private var keyEverywhere                       = false
    private var longString                          = false
    private var unwrap: Unwrapper | Null            = null
    private var include                             = Inclusion.All

    /** Required: `AccessControl.permitAll` has to be written out (6.2, R-J6). */
    def access(a: AccessControl): Builder = { accessControl = a; this }

    /** The engine's resolver, shared with the application and its policy (Prop. 23.8); default: one of the mapper's own. */
    def properties(r: PropertyResolver): Builder = { engine = r; this }

    /** Which members are bound (6.2, Q-J14). */
    def binding(m: BindingMode): Builder = { mode = m; this }

    /** The JSON names of members without `@JsonProperty` (6.3). */
    def naming(n: NamingStrategy): Builder = { naming = n; this }

    /** A form for every value of the type `T` (6.5). */
    def codec[T](c: JsonCodec[T])(using t: TypeToken[T]): Builder =
      codecs = codecs.updated(t.tpe, c.asInstanceOf[JsonCodec[Any]]); this

    /** `.identity[Entity](_.id)`: `id` is the identity of `E` and of every subclass, without an annotation (6.8). */
    inline def identity[E](inline selector: E => Any)(using t: TypeToken[E]): Builder =
      identityOf(t, PropertyPath.all[E](selector).head)

    def identityOf[E](t: TypeToken[E], path: PropertyPath[E, ?]): Builder =
      path.steps.toList match
        case List(PathStep.Member(name)) =>
          identities = identities :+ (Reflection.of[E](using t) -> name); this
        case _ => throw IllegalArgumentException(s"an identity is a member of the class itself, not ${path.render} (6.8)")

    /** The type key (6.7), `@type` by default. */
    def typeKey(k: String): Builder = { key = k; this }

    /** Writes the type key for every object of a class that belongs to a hierarchy, not only at polymorphic positions. */
    def typeKeyEverywhere(on: Boolean): Builder = { keyEverywhere = on; this }

    /** Writes `Long` as a string, for JavaScript clients that do not use the mapper (6.4, R-J5). */
    def longAsString(on: Boolean): Builder = { longString = on; this }

    /** The instance behind a proxy (8.1, 15.3). */
    def unwrapper(u: Unwrapper): Builder = { unwrap = u; this }

    /** What output leaves out unless a call says otherwise (8.2, Q-J7). */
    def inclusion(i: Inclusion): Builder = { include = i; this }

    def build(): JsonMapper =
      if accessControl == null then
        throw IllegalStateException("a mapper names its access control; AccessControl.permitAll has to be written out (6.2)")
      val config = new BindingConfig(
        if engine == null then new PropertyResolver else engine.nn,
        mode,
        naming,
        codecs,
        identities,
        key,
        longString
      )
      new Impl(new Shared(new Bindings(config), key, keyEverywhere, unwrap, include), accessControl.nn)

  /** What the mappers of one builder share, whatever their access control: bindings and compiled views. */
  private final class Shared(
      val bindings: Bindings,
      val typeKey: String,
      val typeKeyEverywhere: Boolean,
      val unwrapper: Unwrapper | Null,
      val inclusion: Inclusion
  ):
    private val views = new ConcurrentHashMap[View[?], ViewNode]()

    def compiled(view: View[?]): ViewNode =
      if view.isAll then ViewNode.All
      else
        val cached = views.get(view)
        if cached != null then cached
        else
          val node  = ViewNode.compile(view, bindings.resolver)
          val prior = views.putIfAbsent(view, node)
          if prior != null then prior else node

    def rootForm(tpe: Type): Form = bindings.form(tpe, s"the root ${tpe.show}")

  private final class Impl(shared: Shared, val access: AccessControl) extends JsonMapper:
    import shared.*

    def properties: PropertyResolver = bindings.resolver

    def write[T](value: T)(using t: TypeToken[T]): Json                    = write(value, t.tpe, null, WriteOptions.default)
    def write[T](value: T, view: View[T])(using t: TypeToken[T]): Json     = write(value, t.tpe, view, WriteOptions.default)
    def write[T](value: T, view: View[T], options: WriteOptions)(using t: TypeToken[T]): Json = write(value, t.tpe, view, options)

    def write(value: Any, tpe: Type, view: View[?] | Null, options: WriteOptions): Json =
      val form     = rootForm(tpe)
      val node     = if view == null then ViewNode.All else compiled(view)
      val required = if options.required == null then ViewNode.Nothing else compiled(options.required.nn)
      val w = new Writer(new WriteConfig(typeKey, typeKeyEverywhere, options.inclusion.getOrElse(inclusion), unwrapper, access), required)
      w.result(w.root(value, form, node))

    def schema[T](using t: TypeToken[T]): Json = schema(t.tpe, null, SchemaFor.Output, null)
    def schema[T](view: View[T], use: SchemaFor)(using t: TypeToken[T]): Json = schema(t.tpe, view, use, null)
    def schema[T](view: View[T], use: SchemaFor, required: View[T])(using t: TypeToken[T]): Json = schema(t.tpe, view, use, required)

    def schema(tpe: Type, view: View[?] | Null, use: SchemaFor, required: View[?] | Null): Json =
      val form = rootForm(tpe)
      val node = if view == null then ViewNode.All else compiled(view)
      val req  = if required == null then ViewNode.Nothing else compiled(required)
      new SchemaWriter(bindings, use, typeKey, typeKeyEverywhere).root(form, node, req)

    def bindingOf[T](using t: TypeToken[T]): Binding[T] = bindings.binding(t.tpe).asInstanceOf[Binding[T]]
    def bindingOf(tpe: Type): Binding[?]                = bindings.binding(tpe)

    def preload(classes: ClassDescriptor[?]*): Unit =
      classes.foreach(d => bindings.preload(Type.Class(d.id)))

    def preload(view: View[?], more: View[?]*): Unit =
      (view +: more).foreach { v =>
        val _ = compiled(v)
        rootForm(v.root.tpe) match
          case o: Form.Obj => o.candidateBindings.foreach(b => bindings.preload(Type.Class(b.descriptor.id)))
          case _           => ()
      }

    def withAccess(a: AccessControl): JsonMapper = new Impl(shared, a)

    override def toString: String = s"JsonMapper($access)"
