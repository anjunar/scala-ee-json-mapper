package com.anjunar.scalaee.json.mapper

import java.util.concurrent.ConcurrentHashMap

import scala.concurrent.Future
import scala.util.control.NonFatal

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.internal.{BindingConfig, Bindings, Form, PatchCheck, ReadConfig, Reader, Reaches, SchemaWriter, Show, Tracking, ViewNode, WriteConfig, Writer}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, CallKind, EntityResolver, JsonCodec, NamingStrategy, ObjectState, ObjectValidator, ReferenceAdapter, Unwrapper}
import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection, SymbolId, Type, TypeToken}

/** The mapper (docs/ARCHITECTURE.md 15.1), phases J2 to J4: bindings, views, `write`, schemas, startup checks; `read`,
  * `prepare` and `apply`, the resolver's rounds, the input rules, `Patch`; validation per object through an
  * `ObjectValidator` and constraints in schemas. Immutable and thread-safe: built once and shared. Trees in, trees out;
  * text is the JSON layer's.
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

  // creating the root from a document (6.6, 9.3): `read` is `prepareNew(…).orThrow().apply().target`

  def read[T](json: Json)(using TypeToken[T]): T
  def read[T](json: Json, view: View[T])(using TypeToken[T]): T
  def read[T](json: Json, view: View[T], options: MergeOptions)(using TypeToken[T]): T
  def prepareNew[T](json: Json)(using TypeToken[T]): PreparedChange[T]
  def prepareNew[T](json: Json, view: View[T])(using TypeToken[T]): PreparedChange[T]
  def prepareNew[T](json: Json, view: View[T], options: MergeOptions)(using TypeToken[T]): PreparedChange[T]
  def prepareNew(json: Json, tpe: Type, view: View[?] | Null, options: MergeOptions): PreparedChange[Any]

  // merging into an existing object (9): `merge` is `prepare(…).orThrow().apply()`

  def merge[T](json: Json, target: T)(using TypeToken[T]): Applied[T]
  def merge[T](json: Json, target: T, view: View[T])(using TypeToken[T]): Applied[T]
  def merge[T](json: Json, target: T, view: View[T], options: MergeOptions)(using TypeToken[T]): Applied[T]
  def prepare[T](json: Json, target: T)(using TypeToken[T]): PreparedChange[T]
  def prepare[T](json: Json, target: T, view: View[T])(using TypeToken[T]): PreparedChange[T]
  def prepare[T](json: Json, target: T, view: View[T], options: MergeOptions)(using TypeToken[T]): PreparedChange[T]
  def prepare(json: Json, target: Any, tpe: Type, view: View[?] | Null, options: MergeOptions): PreparedChange[Any]

  // typed partial documents (9.8)

  /** Checks the document against the binding of `T` without a target: a `JsonMappingException` with the problems, or
    * the patch.
    */
  def patch[T](json: Json)(using TypeToken[T]): Patch[T]
  def patch[T](json: Json, view: View[T])(using TypeToken[T]): Patch[T]
  def patch(json: Json, tpe: Type, view: View[?] | Null): Patch[Any]
  def prepare[T](patch: Patch[T], target: T): PreparedChange[T]
  def prepare[T](patch: Patch[T], target: T, options: MergeOptions): PreparedChange[T]

  // change tracking for clients (12)

  /** Tracks `model` against the document it agrees with now: the properties input takes, as `view` selects them; the
    * properties `always` selects go into every difference (12.2). The tracked model names both views (`Tracked.view`,
    * `Tracked.always`, 1.1).
    */
  def track[T](model: T, view: View[T])(using TypeToken[T]): Tracked[T]
  def track[T](model: T, view: View[T], always: View[T])(using TypeToken[T]): Tracked[T]
  def track(model: Any, tpe: Type, view: View[?] | Null, always: View[?] | Null): Tracked[Any]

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

  /** What a call with `view` reaches from its root, from the bindings (11.6, point 3): for the bounds of the Property
    * Policy's `prepare`, which the bridge makes from it.
    */
  def reach[T](view: View[T])(using TypeToken[T]): Reach
  def reach(tpe: Type, view: View[?] | Null): Reach

  /** The classes this mapper has bound so far, sorted by name: after `preload`, every class its roots reach. The Property
    * Policy's bridge compares them with the policy's coverage at startup (11.6, point 4).
    */
  def boundClasses: Seq[ClassDescriptor[?]]

  /** The same mapper, bindings and caches shared, for one caller (11.5). */
  def withAccess(access: AccessControl): JsonMapper

  /** The same mapper with another resolver, for one session and caller (9.4, rule 7). */
  def withResolver(resolver: EntityResolver): JsonMapper

  /** The access control this mapper asks. */
  def access: AccessControl

  /** The resolver this mapper puts identities to. */
  def resolver: EntityResolver

  /** The engine's resolver this mapper resolves models and paths with. */
  def properties: PropertyResolver

  /** The validator phase 1 asks, if any (10). */
  def validator: Option[ObjectValidator]

  /** The JSON names of this mapper's bindings (6.3, 10.4). */
  def memberNames: MemberNames

  // views by name and by default (7.3; since 1.1, the Anjunar Stack plan's A-J4)

  /** The views the builder named (`Builder.view`), by name, in the order given. Since 1.1. */
  def views: Map[String, View[?]] = Map.empty

  /** The view the builder named `name`, as a view of `E`: its root is `E` or a base class of `E`. A
    * `NoSuchElementException` for a name the builder did not give, an `IllegalArgumentException` for a view of another
    * class. Since 1.1.
    */
  def view[E](name: String)(using t: TypeToken[E]): View[E] =
    val v = views.getOrElse(name, throw java.util.NoSuchElementException(s"no view is named $name (7.3)"))
    if v.root.tpe == t.tpe || JsonMapper.isBelow(t, v.root) then v.asInstanceOf[View[E]]
    else throw IllegalArgumentException(s"the view $name is a view of ${v.root.tpe.show}, not of ${t.tpe.show} (7.3)")

  /** The view of a call on `E` that names none (7.3): the builder's default for `E` or for its nearest base class with
    * one (`Builder.defaultView`), else `View.all`. Since 1.1.
    */
  def defaultView[E](using t: TypeToken[E]): View[E] = View.all[E]

  /** The messages of the problems and notes this mapper reports (`Builder.messages`), for problems a glue makes itself,
    * such as `Problems.of` a syntax error: `Problems.of(e).in(mapper.messages)`. Since 1.1.
    */
  def messages: ProblemMessages = ProblemMessages.english

  /** The identity of `value` in the form the mapper writes it in `{"id": …}` (6.8): a `Json.Str` or a `Json.Num` for the
    * usual identity types; `None` for `null`, for a class without an identity and for an empty identity (`None`, `""`).
    * The binding is the run-time class's, as in `write`; through an `Option`, and of a reference type (8.4) its
    * target's identity. Not asked of the access control: the caller holds the object. For a client that sends an object
    * where a path or query parameter names it (Scala EE JAX-RS's A-RS11; the plan's A-J7). Since 1.1.
    */
  def identityJson[T](value: T)(using t: TypeToken[T]): Option[Json] = identityJson(value, t.tpe)
  def identityJson(value: Any, tpe: Type): Option[Json]               = None

  /** What the glue awaits before a call where the access control's loaders answer through a `Future` (Node.js; 11.6,
    * point 9; Property's XR-PP-C2): the access control's `prepareAsync` with the reach the call will have, `root` as the
    * call will be given it (the value to write, the merge's target, `null` for a creation) and the view as the call
    * names it (`null` for the default, 7.3). The call itself then runs the access control's synchronous `prepare`,
    * which finds nothing left to load. Never throws: a view of another class, or what the access control throws, is a
    * failed future, its exception unwrapped. Completed at once for `permitAll` and for an access control with
    * synchronous loaders. Since 1.1.
    */
  def prepareAsync[T](root: T, view: View[T], call: CallKind)(using t: TypeToken[T]): Future[Unit] =
    prepareAsync(root, t.tpe, view, call)
  def prepareAsync(root: Any, tpe: Type, view: View[?] | Null, call: CallKind): Future[Unit] = Future.unit

  /** Whether `prepareAsync` may do anything: the access control's `preparesAsync`, `false` for `permitAll`. With a
    * request-scoped access control behind a client proxy (16.3) it is asked of the request's, so only within a request.
    * Since 1.1.
    */
  def preparesAsync: Boolean = false

  /** Whether `reading` selects everything `writing` selects on `tpe` (7.2, 7.4), as the calls compile the two: every
    * path of `writing`, through nested objects, collections, `Option` and maps, mounts written out, the narrowings per
    * subtype included, is one of `reading`. `null` is the class's default view, as a call takes it (7.3). Only the
    * selections are compared, not what the access control permits: a property written and never read is covered by a
    * view that selects it. A position below which `writing` selects everything is covered only where `reading` does
    * too, not where it names every property there. A view of another class is an `IllegalArgumentException`, as in a
    * call (15.1). For a client that refuses to save an object under a wider view than it read it with (Scala EE
    * JAX-RS's F-ER-1, the owner's decision of 2026-12-08). Since 1.1.
    */
  def covers[T](reading: View[T] | Null, writing: View[T] | Null)(using t: TypeToken[T]): Boolean = covers(t.tpe, reading, writing)
  def covers(tpe: Type, reading: View[?] | Null, writing: View[?] | Null): Boolean =
    ViewNode.covers(ViewNode.shape(reading), ViewNode.shape(writing))


object JsonMapper:
  def builder: Builder = new Builder

  /** `AccessControl.permitAll`, `EntityResolver.contained`, default configuration: for the browser, tests and tools. Its
    * name says what it does.
    */
  val permitAll: JsonMapper = builder.access(AccessControl.permitAll).build()

  /** Whether the class of `sub` is the class of `base` or below it. */
  /** An identity's own form, without an `Option` around it (6.8). */
  private def leafOf(f: Form): Form.Leaf = f match
    case o: Form.Opt  => leafOf(o.inner)
    case l: Form.Leaf => l
    case other        => throw BindingException(s"an identity has the form ${other.label} (6.8)")

  private def isBelow(sub: TypeToken[?], base: TypeToken[?]): Boolean =
    (sub.tpe.classSymbol, base.tpe.classSymbol) match
      case (Some(s), Some(b)) =>
        (Reflection.registry.bySymbol(s), Reflection.registry.bySymbol(b)) match
          case (Some(sd), Some(bd)) => sd.id == bd.id || sd.isSubclassOf(bd)
          case _                    => false
      case _ => false

  /** The cache's mark for a type without a default view. */
  private val noDefault: AnyRef = new Object

  /** A mapper's configuration (15.2). Not thread-safe; `build` copies what it has. */
  final class Builder private[JsonMapper] ():
    private var accessControl: AccessControl | Null = null
    private var references: EntityResolver          = EntityResolver.contained
    private var rules: InputRules                   = InputRules.lenient
    private var engine: PropertyResolver | Null     = null
    private var mode                                = BindingMode.All
    private var naming                              = NamingStrategy.identity
    private var codecs                              = Map.empty[Type, JsonCodec[Any]]
    private var identities                          = Vector.empty[(ClassDescriptor[?], String)]
    private var versions                            = Vector.empty[(ClassDescriptor[?], String)]
    private var key                                 = "@type"
    private var keyEverywhere                       = false
    private var longString                          = false
    private var unwrap: Unwrapper | Null            = null
    private var include                             = Inclusion.All
    private var validation: ObjectValidator | Null  = null
    private var accessName                          = "$access"
    private var owners                              = Vector.empty[TypeToken[Any]]
    private var adapters                            = Map.empty[SymbolId, ReferenceAdapter[Any]]
    private var memberRules                         = Vector.empty[(ClassDescriptor[?], Members.Rule)]
    private var named                               = scala.collection.immutable.VectorMap.empty[String, View[?]]
    private var defaults                            = Vector.empty[(ClassDescriptor[?], View[?])]
    private var problemMessages: ProblemMessages     = ProblemMessages.english
    // The bindings `memberNames` answers from, which other threads read: under 0 those of the mapper built last, under 1,
    // until a mapper is built, a preview of the configuration as it is now (F-C4-3). A map, since the mapper has no
    // volatile fields (forbiddenApiCheck).
    private val built = new ConcurrentHashMap[Integer, Bindings](2, 1f, 1)

    /** Required: `AccessControl.permitAll` has to be written out (6.2, R-J6). */
    def access(a: AccessControl): Builder = { accessControl = a; this }

    /** What identities in documents refer to (9.4); default: `EntityResolver.contained`. */
    def resolver(r: EntityResolver): Builder = { references = r; this }

    /** The input rules a call uses unless its `MergeOptions` name others (9.2); default: `InputRules.lenient`. */
    def inputRules(r: InputRules): Builder = { rules = r; this }

    /** The engine's resolver, shared with the application and its policy (Prop. 23.8); default: one of the mapper's own. */
    def properties(r: PropertyResolver): Builder = { engine = r; this }

    /** Which members are bound (6.2, Q-J14). */
    def binding(m: BindingMode): Builder = { mode = m; this }

    /** The JSON names of members without `@JsonProperty` (6.3). */
    def naming(n: NamingStrategy): Builder = { naming = n; this }

    /** A form for every value of the type `T` (6.5). */
    def codec[T](c: JsonCodec[T])(using t: TypeToken[T]): Builder =
      codecs = codecs.updated(t.tpe, c.asInstanceOf[JsonCodec[Any]]); this

    /** `.identity[Entity](_.id)`: `id` is the identity of `E` and of every subclass, without an annotation (6.8). Like
      * `@JsonId`, it binds the member also under `BindingMode.Annotated` (since 1.1).
      */
    inline def identity[E](inline selector: E => Any)(using t: TypeToken[E]): Builder =
      identityOf(t, PropertyPath.all[E](selector).head)

    def identityOf[E](t: TypeToken[E], path: PropertyPath[E, ?]): Builder =
      path.steps.toList match
        case List(PathStep.Member(name)) =>
          identities = identities :+ (Reflection.of[E](using t) -> name); this
        case _ => throw IllegalArgumentException(s"an identity is a member of the class itself, not ${path.render} (6.8)")

    /** `.version[Root](_.version)`: `version` is the version of `E` and of every subclass (6.8, the ORM's request of
      * 2026-12-08). A document never writes a version; one that carries a version other than the current one of an
      * existing object it writes into was written against an older state, and is `stale` under every input rule, so that
      * a server's `prepare` refuses it before anything is planned. A missing version or `null` asks nothing; a new object
      * keeps its own. Its JSON form is a string or a number; output is unchanged, a view selects it as any property. It
      * binds the member also under `BindingMode.Annotated`. Since 1.1.
      */
    inline def version[E](inline selector: E => Any)(using t: TypeToken[E]): Builder =
      versionOf(t, PropertyPath.all[E](selector).head)

    def versionOf[E](t: TypeToken[E], path: PropertyPath[E, ?]): Builder =
      path.steps.toList match
        case List(PathStep.Member(name)) =>
          versions = versions :+ (Reflection.of[E](using t) -> name); this
        case _ => throw IllegalArgumentException(s"a version is a member of the class itself, not ${path.render} (6.8)")

    /** A reference type (8.4, 16.4; the ORM's XR-O4): every position whose type is the adapter's reference class applied
      * to a target, `Ref[Customer]`, is written as `null`, the target's identity or, where it is loaded and a view
      * continues through it, the target; a document's reference is put to the resolver in its rounds and never merged
      * into. A codec for the applied type still wins (6.5). Since 1.1.
      */
    def reference[R](adapter: ReferenceAdapter[R]): Builder =
      adapters = adapters.updated(adapter.referenceClass.id, adapter.asInstanceOf[ReferenceAdapter[Any]]); this

    /** Members annotated with `A` are owner pointers (8.5, Q-J1 (a′), XR-O6): an owned object's way back to its owner,
      * which the owner's side keeps (the ORM's `@Owner`, set through a hook of Scala EE Property 1.1). The mapper never
      * reads one from a document, which is 9.2's read-only case, and writes one only where a view names it, as the
      * owner's identity, never as a nested object, so that an owner and its children make no cycle. Its value is a
      * described object with an identity or an `Option` of one. A marked member is bound also under
      * `BindingMode.Annotated`. Since 1.1.
      */
    def ownerPointer[A](using t: TypeToken[A]): Builder =
      owners = owners :+ t.asInstanceOf[TypeToken[Any]]; this

    /** What `@JsonProperty` and `@JsonIgnore` say of members of `E`, said here for a class one cannot or does not want to
      * annotate (6.9): `.bind[RestLink](_.name(_.href, "url").ignore(_.internal))`. The rules hold for `E` and every
      * subclass. The builder's name wins over `@JsonProperty`, a subclass's rule over its base class's, and of two for
      * one class the later; exclusions add to the annotation's. A name opts a `lazy val` or a `def` in and binds the
      * member under `BindingMode.Annotated`; on a member that is not bound it is a `BindingException` (6.10). Since 1.1.
      */
    def bind[E](rules: Members[E] => Members[E])(using t: TypeToken[E]): Builder =
      val d = Reflection.of[E](using t)
      memberRules = memberRules ++ rules(new Members(t, Vector.empty)).rules.map(r => d -> r); this

    /** A view by name (7.3), for what names views at run time: a glue's configuration, an annotation's string, the old
      * entity graphs' names (`"BlogPost.full"`). `mapper.view[BlogPost]("BlogPost.full")` gives it back, and `preload`
      * resolves it. A name is given once. Since 1.1.
      */
    def view[E](name: String, v: View[E]): Builder =
      if named.contains(name) then throw IllegalArgumentException(s"the view name $name is given twice (7.3)")
      named = named.updated(name, v); this

    /** The view of every call on `E` or a subclass that names none (7.3): `write(value)`, `read`, `prepare`, `patch`,
      * `track`, `schema`, `reach`, also where the root is an `Option`, a collection or a map of `E`. The nearest base
      * class's default holds for a class without one; a default applies at a call's root only. A call that wants
      * everything names `View.all`. Since 1.1.
      */
    def defaultView[E](v: View[E]): Builder =
      defaults = defaults :+ (Reflection.of[E](using v.root) -> v); this

    /** The language of the problems and notes this builder's mappers report (14.2): `ProblemMessages.english` by default,
      * `ProblemMessages.german`, or an application's own. A violation keeps Validation's message. Since 1.1.
      */
    def messages(m: ProblemMessages): Builder = { problemMessages = m; this }

    /** The type key (6.7), `@type` by default. */
    def typeKey(k: String): Builder = { key = k; this }

    /** The name of the access field (13.3), `$access` by default: written where `WriteOptions.access` asks for it, ignored on
      * input.
      */
    def accessField(name: String): Builder = { accessName = name; this }

    /** Writes the type key for every object of a class that belongs to a hierarchy, not only at polymorphic positions. */
    def typeKeyEverywhere(on: Boolean): Builder = { keyEverywhere = on; this }

    /** Writes `Long` as a string, for JavaScript clients that do not use the mapper (6.4, R-J5). */
    def longAsString(on: Boolean): Builder = { longString = on; this }

    /** The instance behind a proxy (8.1, 15.3). */
    def unwrapper(u: Unwrapper): Builder = { unwrap = u; this }

    /** What output leaves out unless a call says otherwise (8.2, Q-J7). */
    def inclusion(i: Inclusion): Builder = { include = i; this }

    /** Validates every object a document writes into or creates, and gives schemas their constraints (10, 13.1).
      * `scala-ee-json-mapper-validation` plugs Scala EE Validation in through it (`validation(factory)`).
      */
    def validator(v: ObjectValidator): Builder = { validation = v; this }

    /** The JSON names of the mapper this builder builds (10.4), so that a validator factory that uses them can be built
      * first. Once a mapper is built they are that mapper's, of the configuration the builder had then, until the builder
      * builds the next. Before that they follow the configuration as it is at the call: `naming`, `bind`, `binding` and
      * the rest are heeded, also by a builder that is never built (F-C4-3; until 1.1 a member's name was its own there).
      * A member that is not bound keeps its own name. Like the builder, the names before `build` are for the thread that
      * configures it; the built mapper's are for every thread.
      */
    val memberNames: MemberNames = new MemberNames:
      def name(owner: ClassDescriptor[?], member: String): String = Shared.jsonName(namesFrom(), owner, member)
      override def toString: String = "MemberNames(builder)"

    /** The bindings the names answer from: the built mapper's, else a preview of the configuration as it is, made anew
      * once the configuration has changed. Bindings are lazy, so a preview costs what the names it is asked for cost.
      */
    private def namesFrom(): Bindings =
      val b = built.get(0)
      if b != null then b
      else
        val p = built.get(1)
        if p != null && current(p.config) then p
        else
          val fresh = new Bindings(bindingConfig())
          built.put(1, fresh)
          fresh

    /** What the bindings of a mapper built now are made of. */
    private def bindingConfig(): BindingConfig =
      new BindingConfig(
        if engine == null then new PropertyResolver else engine.nn,
        mode,
        naming,
        codecs,
        identities,
        key,
        longString,
        owners,
        adapters,
        memberRules,
        versions
      )

    /** Whether `c` is of the configuration as it is: every setter replaces what it changes, so sameness suffices. */
    private def current(c: BindingConfig): Boolean =
      (engine == null || (c.resolver eq engine)) && c.mode == mode && (c.naming eq naming) && (c.codecs eq codecs) &&
        (c.identities eq identities) && c.typeKey == key && c.longAsString == longString && (c.ownerMarks eq owners) &&
        (c.references eq adapters) && (c.memberRules eq memberRules) && (c.versions eq versions)

    def build(): JsonMapper =
      if accessControl == null then
        throw IllegalStateException("a mapper names its access control; AccessControl.permitAll has to be written out (6.2)")
      val bindings = new Bindings(bindingConfig())
      built.put(0, bindings)
      built.remove(1)
      new Impl(new Shared(bindings, key, keyEverywhere, unwrap, include, rules, validation, accessName, named, defaults, problemMessages), accessControl.nn, references)

  /** What the mappers of one builder share, whatever their access control: bindings and compiled views. */
  private final class Shared(
      val bindings: Bindings,
      val typeKey: String,
      val typeKeyEverywhere: Boolean,
      val unwrapper: Unwrapper | Null,
      val inclusion: Inclusion,
      val rules: InputRules,
      val validator: ObjectValidator | Null,
      val accessField: String,
      val named: Map[String, View[?]] = Map.empty,
      val defaults: Vector[(ClassDescriptor[?], View[?])] = Vector.empty,
      val messages: ProblemMessages = ProblemMessages.english
  ):
    private val views = new ConcurrentHashMap[View[?], ViewNode]()
    // The default view per root type (7.3), or `noDefault`: found on first use.
    private val defaultsByType = new ConcurrentHashMap[Type, AnyRef]()
    // Whether a view's root fits a call's root type (15.1): by the pair of the two types, found on first use.
    private val fitting = new ConcurrentHashMap[(Type, Type), java.lang.Boolean]()
    // What a call reaches (11.6, point 3), by its root type and compiled view, found on first use: every call whose
    // access control is not `permitAll` hands it to `AccessControl.prepare` (point 9).
    private val reaches = new ConcurrentHashMap[(Type, ViewNode), Reach]()
    // Whether one compiled view covers another (`covers`), by the two nodes, which `compiled` keeps per view: a client
    // asks it at every save (JAX-RS's F-ER-1).
    private val coverings = new ConcurrentHashMap[(ViewNode, ViewNode), java.lang.Boolean]()
    val show          = new Show(bindings)

    def reachOf(tpe: Type, node: ViewNode): Reach =
      val key    = (tpe, node)
      val cached = reaches.get(key)
      if cached != null then cached
      else
        val r     = Reaches.of(tpe, rootForm(tpe), node)
        val prior = reaches.putIfAbsent(key, r)
        if prior != null then prior else r

    def coverOf(reading: ViewNode, writing: ViewNode): Boolean =
      val key   = (reading, writing)
      val known = coverings.get(key)
      if known != null then known.booleanValue
      else
        val c = ViewNode.covers(reading, writing)
        val _ = coverings.putIfAbsent(key, java.lang.Boolean.valueOf(c))
        c
    val names: MemberNames = new MemberNames:
      def name(owner: ClassDescriptor[?], member: String): String = Shared.jsonName(bindings, owner, member)
      override def toString: String                               = "MemberNames"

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

    /** The default view of a call's root type (7.3): of the class its root form holds, through an `Option`, a
      * collection or a map; the most specific of the defaults for it and its base classes, the later of two for one
      * class; `null` for none.
      */
    def defaultOf(tpe: Type): View[?] | Null =
      if defaults.isEmpty then null
      else
        val cached = defaultsByType.get(tpe)
        if cached != null then (if cached eq noDefault then null else cached.asInstanceOf[View[?]])
        else
          val c = heldClass(tpe)
          val found: View[?] | Null =
            if c == null then null
            else
              val matching = defaults.filter((d, _) => c.id == d.id || c.isSubclassOf(d))
              val nearest  = matching.filter((d, _) => !matching.exists((o, _) => o.id != d.id && o.isSubclassOf(d)))
              if nearest.isEmpty then null else nearest.last._2
          val _ = defaultsByType.putIfAbsent(tpe, if found == null then noDefault else found)
          found

    /** The described class a call's root holds: its own, or through an `Option`, a collection or a map's values; `null`
      * for none.
      */
    def heldClass(tpe: Type): ClassDescriptor[?] | Null =
      def cls(f: Form): ClassDescriptor[?] | Null = f match
        case o: Form.Obj  => o.declaredClass
        case o: Form.Opt  => cls(o.inner)
        case c: Form.Coll => cls(c.element)
        case m: Form.MapF => cls(m.value)
        case _            => null
      cls(rootForm(tpe))

    /** Refuses a view of a call on `tpe` whose root is neither the class the root holds (`heldClass`) nor a base class
      * of it (15.1; JAX-RS's XR-RS3, its C45): an `IllegalArgumentException` before the call reads or writes anything.
      * Where the root or the view's root is no described class, nothing is compared. Since 1.1.
      */
    def fits(view: View[?], tpe: Type): Unit =
      val root = view.root.tpe
      if root != tpe then
        val key   = (root, tpe)
        val known = fitting.get(key)
        val ok =
          if known != null then known.booleanValue
          else
            val c = heldClass(tpe)
            val r = root.classSymbol.flatMap(Reflection.registry.bySymbol).orNull
            val f = c == null || r == null || c.id == r.id || c.isSubclassOf(r)
            val _ = fitting.putIfAbsent(key, java.lang.Boolean.valueOf(f))
            f
        if !ok then
          throw IllegalArgumentException(
            s"a view of ${root.show} does not apply to ${tpe.show}: its root is neither ${heldClass(tpe).nn.name} nor a base class of it (15.1)"
          )

    /** A view the call names beside its main one (`always`, `required`): `none` for `null`, else as `nodeOf`. */
    def nodeOrElse(view: View[?] | Null, tpe: Type, none: ViewNode): ViewNode =
      if view == null then none else { fits(view, tpe); compiled(view) }

    /** The compiled view of a call on `tpe`: `view`, or the default for `tpe` where the call names none (7.3). A view of
      * another class is refused (`fits`).
      */
    def nodeOf(view: View[?] | Null, tpe: Type): ViewNode =
      if view != null then { fits(view, tpe); compiled(view) }
      else
        val d = defaultOf(tpe)
        if d == null then ViewNode.All else compiled(d)

    /** Resolves every named view and every default (7.3). */
    def compileNamed(): Unit =
      named.valuesIterator.foreach(v => compiled(v))
      defaults.foreach((_, v) => compiled(v))

  private object Shared:
    /** The JSON name of `owner`'s member in `bindings`, or the member's own name (10.4). */
    def jsonName(bindings: Bindings, owner: ClassDescriptor[?], member: String): String =
      try
        val p = bindings.binding(Type.Class(owner.id)).ofMember(member)
        if p == null then member else p.name
      catch case _: BindingException => member

  private final class Impl(shared: Shared, val access: AccessControl, val resolver: EntityResolver) extends JsonMapper:
    import shared.*

    def properties: PropertyResolver           = bindings.resolver
    def validator: Option[ObjectValidator]     = Option(shared.validator)
    def memberNames: MemberNames               = names

    private def reader(options: MergeOptions): Reader =
      new Reader(
        new ReadConfig(typeKey, typeKeyEverywhere, unwrapper, access, resolver, options.rules.getOrElse(rules), show,
          shared.validator, options.groups, options.scope, accessField, shared.messages)
      )

    override def messages: ProblemMessages = shared.messages

    override def identityJson(value: Any, tpe: Type): Option[Json] =
      def of(v: Any, form: Form): Option[Json] =
        if v == null then None
        else
          form match
            case o: Form.Obj =>
              val u = if unwrapper == null then v.asInstanceOf[AnyRef] else unwrapper.nn.unwrap(v.asInstanceOf[AnyRef])
              val b = o.bindingFor(u)
              if b == null then throw IllegalArgumentException(s"${u.getClass.getName} is no ${o.declaredClass.name} (6.8)")
              val id = b.identityImpl
              if id == null then None
              else
                val raw = b.identityOf(u)
                if raw == null then None else Some(JsonMapper.leafOf(id.valueForm).encode(raw)).filter(j => j != Json.Null && j != Json.Str(""))
            case r: Form.Ref =>
              r.check()
              val raw = r.idOf(v)
              if raw == null then None else Some(r.identityLeaf.encode(raw))
            case o: Form.Opt =>
              v match
                case None    => None
                case Some(x) => of(x, o.inner)
                case other   => of(other, o.inner)
            case _ => None
      of(value, rootForm(tpe))
    override def views: Map[String, View[?]] = shared.named
    override def defaultView[E](using t: TypeToken[E]): View[E] =
      val v = defaultOf(t.tpe)
      if v == null then View.all[E] else v.asInstanceOf[View[E]]

    // creating (6.6, 9.3)

    def read[T](json: Json)(using t: TypeToken[T]): T                   = prepareNew(json).orThrow().apply().target
    def read[T](json: Json, view: View[T])(using t: TypeToken[T]): T    = prepareNew(json, view).orThrow().apply().target
    def read[T](json: Json, view: View[T], options: MergeOptions)(using t: TypeToken[T]): T =
      prepareNew(json, view, options).orThrow().apply().target

    def prepareNew[T](json: Json)(using t: TypeToken[T]): PreparedChange[T] =
      prepareNew(json, t.tpe, null, MergeOptions.default).asInstanceOf[PreparedChange[T]]
    def prepareNew[T](json: Json, view: View[T])(using t: TypeToken[T]): PreparedChange[T] =
      prepareNew(json, t.tpe, view, MergeOptions.default).asInstanceOf[PreparedChange[T]]
    def prepareNew[T](json: Json, view: View[T], options: MergeOptions)(using t: TypeToken[T]): PreparedChange[T] =
      prepareNew(json, t.tpe, view, options).asInstanceOf[PreparedChange[T]]

    def prepareNew(json: Json, tpe: Type, view: View[?] | Null, options: MergeOptions): PreparedChange[Any] =
      val form = rootForm(tpe)
      val node = nodeOf(view, tpe)
      prepareCall(null, tpe, node, CallKind.Create)
      val r    = reader(options)
      r.guarded {
        val d = r.createRoot(json, form, node)
        r.resolveRounds()
        r.finish(() => r.realizeRoot(d))
      }

    // merging (9)

    def merge[T](json: Json, target: T)(using t: TypeToken[T]): Applied[T]                = prepare(json, target).orThrow().apply()
    def merge[T](json: Json, target: T, view: View[T])(using t: TypeToken[T]): Applied[T] = prepare(json, target, view).orThrow().apply()
    def merge[T](json: Json, target: T, view: View[T], options: MergeOptions)(using t: TypeToken[T]): Applied[T] =
      prepare(json, target, view, options).orThrow().apply()

    def prepare[T](json: Json, target: T)(using t: TypeToken[T]): PreparedChange[T] =
      prepare(json, target, t.tpe, null, MergeOptions.default).asInstanceOf[PreparedChange[T]]
    def prepare[T](json: Json, target: T, view: View[T])(using t: TypeToken[T]): PreparedChange[T] =
      prepare(json, target, t.tpe, view, MergeOptions.default).asInstanceOf[PreparedChange[T]]
    def prepare[T](json: Json, target: T, view: View[T], options: MergeOptions)(using t: TypeToken[T]): PreparedChange[T] =
      prepare(json, target, t.tpe, view, options).asInstanceOf[PreparedChange[T]]

    def prepare(json: Json, target: Any, tpe: Type, view: View[?] | Null, options: MergeOptions): PreparedChange[Any] =
      if target == null then throw IllegalArgumentException("a merge needs a target; prepareNew creates one (9.1)")
      val form = rootForm(tpe) match
        case o: Form.Obj => o
        case other       => throw IllegalArgumentException(s"${tpe.show}: a merge needs a described class at the root, not ${other.label} (9.1)")
      val node = nodeOf(view, tpe)
      prepareCall(target, tpe, node, if options.target == ObjectState.New then CallKind.Create else CallKind.Merge)
      val r = reader(options)
      r.guarded {
        r.mergeRoot(json, target.asInstanceOf[AnyRef], form, node, options.target)
        r.resolveRounds()
        r.finish(() => target)
      }

    // patches (9.8)

    def patch[T](json: Json)(using t: TypeToken[T]): Patch[T]                = patch(json, defaultView[T])
    def patch[T](json: Json, view: View[T])(using t: TypeToken[T]): Patch[T] =
      check(json, t.tpe, view)
      new Patch[T](json, view, t.tpe)

    def patch(json: Json, tpe: Type, view: View[?] | Null): Patch[Any] =
      check(json, tpe, view)
      val v = if view != null then view.asInstanceOf[View[Any]] else
        val d = defaultOf(tpe)
        if d == null then View.all[Any](using new TypeToken[Any](tpe)) else d.asInstanceOf[View[Any]]
      new Patch[Any](json, v, tpe)

    private def check(json: Json, tpe: Type, view: View[?] | Null): Unit =
      val c = new PatchCheck(typeKey, rules, accessField)
      c.root(json, rootForm(tpe), nodeOf(view, tpe))
      if c.problems.nonEmpty then throw JsonMappingException(new Problems(c.problems.toVector).in(shared.messages))

    def prepare[T](patch: Patch[T], target: T): PreparedChange[T] = prepare(patch, target, MergeOptions.default)
    def prepare[T](patch: Patch[T], target: T, options: MergeOptions): PreparedChange[T] =
      prepare(patch.json, target, patch.tpe, patch.view, options).asInstanceOf[PreparedChange[T]]

    def write[T](value: T)(using t: TypeToken[T]): Json                    = write(value, t.tpe, null, WriteOptions.default)
    def write[T](value: T, view: View[T])(using t: TypeToken[T]): Json     = write(value, t.tpe, view, WriteOptions.default)
    def write[T](value: T, view: View[T], options: WriteOptions)(using t: TypeToken[T]): Json = write(value, t.tpe, view, options)

    def write(value: Any, tpe: Type, view: View[?] | Null, options: WriteOptions): Json =
      val form     = rootForm(tpe)
      val node     = nodeOf(view, tpe)
      val required = nodeOrElse(options.required, tpe, ViewNode.Nothing)
      prepareCall(value, tpe, node, CallKind.Write)
      val w = new Writer(
        new WriteConfig(typeKey, typeKeyEverywhere, options.inclusion.getOrElse(inclusion), unwrapper, access, accessField = if options.access then accessField else null, messages = shared.messages),
        required
      )
      w.result(w.root(value, form, node))

    def track[T](model: T, view: View[T])(using t: TypeToken[T]): Tracked[T] =
      track(model, t.tpe, view, null).asInstanceOf[Tracked[T]]
    def track[T](model: T, view: View[T], always: View[T])(using t: TypeToken[T]): Tracked[T] =
      track(model, t.tpe, view, always).asInstanceOf[Tracked[T]]

    def track(model: Any, tpe: Type, view: View[?] | Null, always: View[?] | Null): Tracked[Any] =
      if model == null then throw IllegalArgumentException("tracking needs a model (12.2)")
      val form       = rootForm(tpe)
      val alwaysNode = nodeOrElse(always, tpe, ViewNode.Nothing)
      val viewNode   = ViewNode.union(nodeOf(view, tpe), alwaysNode)
      val tracking   = new Tracking(typeKey)
      def snapshot(): Json =
        val w = new Writer(new WriteConfig(typeKey, typeKeyEverywhere, Inclusion.All, unwrapper, access, inputOnly = true, messages = shared.messages), ViewNode.Nothing)
        w.result(w.root(model, form, viewNode))
      val token      = new TypeToken[Any](tpe)
      val named: View[Any] =
        if view != null then view.asInstanceOf[View[Any]]
        else
          val d = defaultOf(tpe)
          if d == null then View.all[Any](using token) else d.asInstanceOf[View[Any]]
      val extra: View[Any] = if always != null then always.asInstanceOf[View[Any]] else View.none[Any](using token)
      new Tracked[Any](model, named, extra, () => snapshot(), (b, n) => tracking.root(b, n, form, alwaysNode))

    def schema[T](using t: TypeToken[T]): Json = schema(t.tpe, null, SchemaFor.Output, null)
    def schema[T](view: View[T], use: SchemaFor)(using t: TypeToken[T]): Json = schema(t.tpe, view, use, null)
    def schema[T](view: View[T], use: SchemaFor, required: View[T])(using t: TypeToken[T]): Json = schema(t.tpe, view, use, required)

    def schema(tpe: Type, view: View[?] | Null, use: SchemaFor, required: View[?] | Null): Json =
      val form = rootForm(tpe)
      val node = nodeOf(view, tpe)
      val req  = nodeOrElse(required, tpe, ViewNode.Nothing)
      new SchemaWriter(bindings, use, typeKey, typeKeyEverywhere, shared.validator).root(form, node, req)

    def bindingOf[T](using t: TypeToken[T]): Binding[T] = bindings.binding(t.tpe).asInstanceOf[Binding[T]]
    def bindingOf(tpe: Type): Binding[?]                = bindings.binding(tpe)

    def preload(classes: ClassDescriptor[?]*): Unit =
      classes.foreach(d => bindings.preload(Type.Class(d.id)))
      compileNamed()

    def preload(view: View[?], more: View[?]*): Unit =
      compileNamed()
      (view +: more).foreach { v =>
        val _ = compiled(v)
        rootForm(v.root.tpe) match
          case o: Form.Obj => o.candidateBindings.foreach(b => bindings.preload(Type.Class(b.descriptor.id)))
          case _           => ()
      }

    def reach[T](view: View[T])(using t: TypeToken[T]): Reach = reach(t.tpe, view)
    def reach(tpe: Type, view: View[?] | Null): Reach         = reachOf(tpe, nodeOf(view, tpe))
    def boundClasses: Seq[ClassDescriptor[?]]                 = bindings.boundClasses

    // the access control's turn before a call (11.6, point 9; Property's XR-PP-C2)

    /** Before the call's first decision, after its arguments are checked; nothing for `permitAll`. */
    private def prepareCall(root: Any, tpe: Type, node: ViewNode, call: CallKind): Unit =
      if !(access eq AccessControl.permitAll) then access.prepare(root, reachOf(tpe, node), call)

    override def prepareAsync(root: Any, tpe: Type, view: View[?] | Null, call: CallKind): Future[Unit] =
      if access eq AccessControl.permitAll then Future.unit
      else
        try access.prepareAsync(root, reachOf(tpe, nodeOf(view, tpe)), call)
        catch case NonFatal(e) => Future.failed(e)

    override def preparesAsync: Boolean = !(access eq AccessControl.permitAll) && access.preparesAsync

    override def covers(tpe: Type, reading: View[?] | Null, writing: View[?] | Null): Boolean =
      coverOf(nodeOf(reading, tpe), nodeOf(writing, tpe))

    def withAccess(a: AccessControl): JsonMapper    = new Impl(shared, a, resolver)
    def withResolver(r: EntityResolver): JsonMapper = new Impl(shared, access, r)

    override def toString: String = s"JsonMapper($access, $resolver)"
