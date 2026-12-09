package com.anjunar.scalaee.json.mapper.internal

import java.util.concurrent.ConcurrentHashMap

import com.anjunar.scalaee.json.mapper.{Binding, BindingException, BindingMode, BoundProperty, Members}
import com.anjunar.scalaee.json.mapper.annotation.*
import com.anjunar.scalaee.json.mapper.spi.{JsonCodec, NamingStrategy, ReferenceAdapter}
import com.anjunar.scalaee.property.{ReadOnlyListProperty, ReadOnlyMapProperty, ReadOnlySetProperty}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel, PropertyResolver}
import com.anjunar.scalaee.reflection.{AnnotatedElement, ClassDescriptor, ClassKind, EnumDescriptor, Parameter, PropertyKind, Reflection, SymbolId, Type, TypeToken, Visibility}

/** A bound logical property (6.2). `form` is the value's form; for a list or set the element's, for a map the value's
  * (`keyForm` the key's).
  */
private[mapper] final class BoundPropertyImpl(
    val logical: LogicalProperty[Any],
    val name: String,
    val kind: Int,
    val valueForm: Form,
    val keyForm: Form.Leaf | Null,
    val output: Boolean,
    val input: Boolean,
    val writable: Boolean,
    val ctorParam: Option[Parameter],
    val isIdentity: Boolean,
    val always: Boolean,
    val inline: Boolean,
    override val ownerPointer: Boolean = false,
    /** The version of its class (6.8, `Builder.version`): never written from a document, compared on input. */
    val isVersion: Boolean = false
) extends BoundProperty:
  import BoundPropertyImpl.*
  def memberName: String = logical.name

  /** Whether `node` selects this property for output (7.2): the identity and `@JsonAlways` always, an owner pointer only
    * where a path names it (8.5, XR-O6), any other where the node selects it.
    */
  def selectedBy(node: ViewNode): Boolean =
    if ownerPointer then node.names(memberName) else isIdentity || always || node.selects(memberName)

  /** Taken from a document that updates an existing object. */
  def inputOnUpdate: Boolean = input && writable

  /** Taken from a document that creates the object. */
  def inputOnCreate: Boolean = input && (writable || ctorParam.isDefined)

  def form: String = kind match
    case ListK => s"list of $valueForm"
    case SetK  => s"set of $valueForm"
    case MapK  => s"map of ${keyForm.nn} to $valueForm"
    case _     => valueForm.label

  /** The logical value of a scalar or a plain member (a holder's value, never the holder). */
  def read(target: Any): Any = logical match
    case s: LogicalProperty.Scalar[Any] => s.get(target)
    case p: LogicalProperty.Plain[Any]  => p.get(target)
    case _                              => throw IllegalStateException(s"$name is a collection")

  /** The elements of a list or set holder; empty for an absent holder. */
  def elements(target: Any): Iterator[Any] = logical match
    case l: LogicalProperty.ListOf[Any] =>
      val h: ReadOnlyListProperty[Any] | Null = l.instance(target)
      if h == null then Iterator.empty else h.iterator
    case s: LogicalProperty.SetOf[Any] =>
      val h: ReadOnlySetProperty[Any] | Null = s.instance(target)
      if h == null then Iterator.empty else h.iterator
    case _ => Iterator.empty

  /** The entries of a map holder. */
  def entries(target: Any): Iterator[(Any, Any)] = logical match
    case m: LogicalProperty.MapOf[Any] =>
      val h: ReadOnlyMapProperty[Any, Any] | Null = m.instance(target)
      if h == null then Iterator.empty else h.iterator
    case _ => Iterator.empty

  /** What phase 1 compares and records as `before` (9.7): a scalar's or plain member's value, a list's or set's elements
    * as a `Vector` in their order, a map's entries as a `VectorMap`.
    */
  def current(target: Any): Any = kind match
    case ListK | SetK => elements(target).toVector
    case MapK         => scala.collection.immutable.VectorMap.from(entries(target))
    case _            => read(target)

  /** Equal for planning and for the stale check: a set by its elements, a map by its entries, whatever their order. */
  def same(a: Any, b: Any): Boolean =
    if refs then sameWithReferences(a, b)
    else
      kind match
        case SetK =>
          val x = a.asInstanceOf[Vector[Any]]
          val y = b.asInstanceOf[Vector[Any]]
          x.size == y.size && x.toSet == y.toSet
        case _ =>
          (a, b) match
            case (x: Array[Byte], y: Array[Byte]) => x.sameElements(y) // `bytes`: an array compares by reference
            case _                                => a == b

  /** The form holds references, which compare by their target's identity (8.4, XR-O4): the ORM's `Ref` with its target
    * loaded is not equal to one with the same id that is not; or arrays (1.1), which compare by reference otherwise; or
    * `java.math.BigDecimal` (1.1), whose `equals` tells `12.5` from `12.50`, which are one number, as for `BigDecimal`.
    */
  private val refs: Boolean =
    def has(f: Form): Boolean = f match
      case _: Form.Ref  => true
      case o: Form.Opt  => has(o.inner)
      case c: Form.Coll => c.kind == Form.CollKind.Array || has(c.element)
      case Form.JBigD   => true
      case m: Form.MapF => has(m.value)
      case _            => false
    has(valueForm)

  private def sameWithReferences(a: Any, b: Any): Boolean = kind match
    case ListK => sameSeq(valueForm, a.asInstanceOf[Vector[Any]], b.asInstanceOf[Vector[Any]])
    case SetK  => sameSet(valueForm, a.asInstanceOf[Vector[Any]], b.asInstanceOf[Vector[Any]])
    case MapK  => sameMap(valueForm, a.asInstanceOf[scala.collection.Map[Any, Any]], b.asInstanceOf[scala.collection.Map[Any, Any]])
    case _     => BoundPropertyImpl.sameValue(valueForm, a, b)

  /** Writable but bound: refuses writes (Prop. 12.4). Only a scalar holder can be bound. */
  def isBound(target: Any): Boolean = logical match
    case s: LogicalProperty.Scalar[Any] => s.isBound(target)
    case _                              => false

  /** Phase 2's write (9.1): scalar `set`, list, set and map one `setAll`, plain member `set`. */
  def write(target: Any, value: Any): Unit = logical match
    case s: LogicalProperty.Scalar[Any] => s.set(target, value)
    case p: LogicalProperty.Plain[Any]  => p.set(target, value)
    case l: LogicalProperty.ListOf[Any] => holder(l.writable(target)).setAll(value.asInstanceOf[Iterable[Any]])
    case s: LogicalProperty.SetOf[Any]  => holder(s.writable(target)).setAll(value.asInstanceOf[Iterable[Any]])
    case m: LogicalProperty.MapOf[Any]  => holder(m.writable(target)).setAll(value.asInstanceOf[Iterable[(Any, Any)]])

  private def holder[H](h: Option[H]): H = h.getOrElse(throw UnsupportedOperationException(s"$name is read-only"))

  /** A constructor parameter that is a holder receives a new holder with the value (6.6). */
  def argument(value: Any): Any = kind match
    case Plain => value
    case ListK => com.anjunar.scalaee.property.ListProperty[Any](value.asInstanceOf[Iterable[Any]].toSeq*)
    case SetK  => com.anjunar.scalaee.property.SetProperty[Any](value.asInstanceOf[Iterable[Any]].toSeq*)
    case MapK  => com.anjunar.scalaee.property.MapProperty[Any, Any](value.asInstanceOf[Iterable[(Any, Any)]].toSeq*)
    case _     => com.anjunar.scalaee.property.Property[Any](value)

  /** Whether creating can do without a value: an `Option`, a collection or a map is `None` or empty (6.6). */
  def emptyOnCreate: Option[Any] = kind match
    case ListK | SetK => Some(Vector.empty)
    case MapK         => Some(scala.collection.immutable.VectorMap.empty[Any, Any])
    case _ =>
      valueForm match
        case o: Form.Opt  => Some(o.none)
        case c: Form.Coll => Some(c.build(Vector.empty))
        case _: Form.MapF => Some(scala.collection.immutable.VectorMap.empty[Any, Any])
        case _            => None

  /** The property's form holds described objects: on input it is merged, not just decoded (9.2, refinement 1). */
  val holdsObjects: Boolean =
    def objs(f: Form): Boolean = f match
      case _: Form.Obj  => true
      case _: Form.Ref  => true
      case o: Form.Opt  => objs(o.inner)
      case c: Form.Coll => objs(c.element)
      case m: Form.MapF => objs(m.value)
      case _            => false
    objs(valueForm)

  override def toString: String = s"$name: $form" + (if isIdentity then " (identity)" else "")

  /** The described positions inside this property's form: checked (6.10) whenever the property is written, also when
    * it is empty, so that a mistake does not wait for the first element.
    */
  private val positions: Array[Form] =
    def objs(f: Form): Vector[Form] = f match
      case o: Form.Obj  => Vector(o)
      case r: Form.Ref  => Vector(r)
      case o: Form.Opt  => objs(o.inner)
      case c: Form.Coll => objs(c.element)
      case m: Form.MapF => objs(m.value)
      case _            => Vector.empty
    objs(valueForm).toArray

  def checkPositions(): Unit =
    var i = 0
    while i < positions.length do
      positions(i) match
        case o: Form.Obj => o.check()
        case r: Form.Ref => r.check()
        case _           => ()
      i += 1
    if ownerPointer && ownerIdentity == null then
      throw BindingException(s"${logical.name}: an owner pointer is written as its owner's identity, and ${ownerForm.nn.declared.show} has none (8.5, XR-O6)")

  /** An owner pointer's position: the described class it points at (8.5, XR-O6); `null` for any other property. */
  val ownerForm: Form.Obj | Null =
    if !ownerPointer then null
    else
      valueForm match
        case o: Form.Obj => o
        case o: Form.Opt =>
          o.inner match
            case x: Form.Obj => x
            case _           => null
        case _ => null

  /** The identity an owner pointer writes: the declared type's at a polymorphic position (6.8, rule 6). */
  def ownerIdentity: BoundPropertyImpl | Null =
    val o = ownerForm
    if o == null then null else if o.polymorphic then o.identity else o.onlyBinding.identityImpl

private[mapper] object BoundPropertyImpl:
  final val Scalar = 0
  final val ListK  = 1
  final val SetK   = 2
  final val MapK   = 3
  final val Plain  = 4

  /** Equality of two values of `form` where references compare by identity (8.4, XR-O4), everything else as `same`. */
  def sameValue(form: Form, a: Any, b: Any): Boolean = form match
    case r: Form.Ref => r.idOf(a) == r.idOf(b)
    case o: Form.Opt =>
      (o.toOption(a), o.toOption(b)) match
        case (Some(x), Some(y)) => sameValue(o.inner, x, y)
        case (x, y)             => x.isEmpty && y.isEmpty
    case c: Form.Coll =>
      val x = c.iterable(a)
      val y = c.iterable(b)
      if x == null || y == null then a == b
      else if c.kind == Form.CollKind.Set then sameSet(c.element, x.toVector, y.toVector)
      else sameSeq(c.element, x.toVector, y.toVector)
    case m: Form.MapF =>
      (a, b) match
        case (x: scala.collection.Map[?, ?], y: scala.collection.Map[?, ?]) =>
          sameMap(m.value, x.asInstanceOf[scala.collection.Map[Any, Any]], y.asInstanceOf[scala.collection.Map[Any, Any]])
        case _ => a == b
    case Form.JBigD =>
      (a, b) match
        case (x: java.math.BigDecimal, y: java.math.BigDecimal) => x.compareTo(y) == 0
        case _                                                  => a == b
    case _ =>
      (a, b) match
        case (x: Array[Byte], y: Array[Byte]) => x.sameElements(y)
        case _                                => a == b

  def sameSeq(element: Form, a: Vector[Any], b: Vector[Any]): Boolean =
    a.size == b.size && a.indices.forall(i => sameValue(element, a(i), b(i)))

  /** Sets by their elements, whatever their order; references by identity. */
  def sameSet(element: Form, a: Vector[Any], b: Vector[Any]): Boolean =
    def key(x: Any): Any = element match
      case r: Form.Ref => ("reference", r.idOf(x))
      case Form.JBigD  => x match
          case d: java.math.BigDecimal => d.stripTrailingZeros
          case _                       => x
      case _           => x
    a.size == b.size && a.map(key).toSet == b.map(key).toSet

  def sameMap(value: Form, a: scala.collection.Map[Any, Any], b: scala.collection.Map[Any, Any]): Boolean =
    a.size == b.size && a.forall((k, x) => b.get(k).exists(y => sameValue(value, x, y)))

/** The binding of one class and applied type (6.1). */
private[mapper] final class BindingImpl(
    val descriptor: ClassDescriptor[Any],
    val model: PropertyModel[Any],
    val bound: Vector[BoundPropertyImpl],
    val typeName: String
) extends Binding[Any]:
  val identityImpl: BoundPropertyImpl | Null = bound.find(_.isIdentity).orNull

  /** The bound property each constructor parameter fills, by the parameter's name (6.6). */
  private val byParam: Map[String, BoundPropertyImpl] = bound.iterator.flatMap(p => p.ctorParam.map(_.name -> p)).toMap
  def forParameter(name: String): BoundPropertyImpl | Null = byParam.getOrElse(name, null)

  /** The primary constructor's parameters in order (6.6), each with the bound property it fills or `null`, and what an
    * omitted one without a default receives (`None` or empty, else nothing): creating fills them by position. Empty for
    * an object or a class without a primary constructor.
    */
  val ctorParams: Array[Parameter] =
    if descriptor.kind == ClassKind.Object then Array.empty
    else descriptor.primaryConstructor.fold(Array.empty[Parameter])(_.parameters.toArray)
  val ctorBound: Array[BoundPropertyImpl] = ctorParams.map(p => forParameter(p.name).asInstanceOf[BoundPropertyImpl])
  val ctorEmpty: Array[Option[Any]]       = ctorBound.map(bp => if bp == null then None else bp.emptyOnCreate)

  /** The positions of the parameters creating cannot do without (6.6): no default, and no bound property or one that
    * has no empty value.
    */
  val ctorRequired: Array[Int] = ctorParams.indices.filter(i => !ctorParams(i).hasDefault && ctorEmpty(i).isEmpty).toArray

  /** The object's identity as a value (6.8): `null` for an absent one, `None`, `""` or an unidentified class, the
    * content of `Some` otherwise.
    */
  def identityOf(o: AnyRef): Any =
    if identityImpl == null then null
    else Bindings.identityValue(identityImpl.read(o))

  /** Output order (8.3): the identity, then the rest in Reflection's order. */
  val ordered: Array[BoundPropertyImpl] = (bound.filter(_.isIdentity) ++ bound.filterNot(_.isIdentity)).toArray
  private val byName                    = bound.iterator.map(p => p.name -> p).toMap
  private val byMember                  = bound.iterator.map(p => p.memberName -> p).toMap

  def identity: Option[BoundProperty]                 = Option(identityImpl)
  def properties: Seq[BoundProperty]                  = bound
  def property(name: String): Option[BoundProperty]   = byName.get(name)
  def propertyImpl(name: String): BoundPropertyImpl | Null = byName.getOrElse(name, null)

  /** The inlined map that takes a document's unknown keys on input (6.9): the first one bound for input. A second inlined
    * map of the class is written and not read.
    */
  val inlineInput: BoundPropertyImpl | Null = bound.find(p => p.inline && p.input).orNull

  /** Whether input takes `p`: bound for input, and not an inlined map other than [[inlineInput]]. */
  def takesInput(p: BoundPropertyImpl): Boolean = p.input && (!p.inline || (p eq inlineInput))

  /** The document with the keys no property names gathered under the inlined map's own name (6.9), so that input
    * treats them as that map's whole content; the document itself where the class inlines none or it has no such key.
    */
  def gatherInline(json: com.anjunar.scalaee.json.Json.Obj, typeKey: String, accessKey: String): com.anjunar.scalaee.json.Json.Obj =
    val p = inlineInput
    if p == null then json
    else
      val (entries, rest) = json.fields.partition((k, _) => k != typeKey && k != accessKey && !byName.contains(k))
      if entries.isEmpty then json
      else com.anjunar.scalaee.json.Json.Obj((rest :+ (p.name -> com.anjunar.scalaee.json.Json.Obj(entries*)))*)

  /** The bound property of the member `member`, or `null`. */
  def ofMember(member: String): BoundPropertyImpl | Null = byMember.getOrElse(member, null)

  /** Whether the class belongs to a hierarchy of described classes: it has a described base class or described subtypes
    * (6.7, the option that writes the type key everywhere).
    */
  val inHierarchy: Boolean =
    descriptor.baseTypes.iterator.drop(1).exists(t => t.classSymbol.flatMap(Reflection.registry.bySymbol).exists(d => d.kind != ClassKind.Object && d.fullName != "java.lang.Object" && d.fullName != "scala.Any" && d.fullName != "scala.AnyRef" && d.fullName != "scala.Product" && d.fullName != "java.io.Serializable" && d.fullName != "scala.Equals")) ||
      descriptor.sealedChildren.nonEmpty

  /** A value of this class cannot be merged into, only rebuilt (6.6): every property bound for input is a constructor
    * parameter, and none is writable.
    */
  val immutableValue: Boolean =
    descriptor.kind != ClassKind.Object && bound.exists(_.input) && bound.forall(p => !p.input || p.ctorParam.isDefined && !p.writable)

  /** Can a document create an object of this class (6.6)? */
  val creatable: Boolean = Bindings.isConcrete(descriptor) && (descriptor.kind == ClassKind.Object || descriptor.primaryConstructor.isDefined)

  /** The properties creating needs (13.1): constructor parameters without a default that are not optional. */
  val requiredOnCreate: Vector[BoundPropertyImpl] =
    if descriptor.kind == ClassKind.Object then Vector.empty
    else
      bound.filter { p =>
        p.ctorParam.exists(c => !c.hasDefault) && (p.kind == BoundPropertyImpl.Scalar || p.kind == BoundPropertyImpl.Plain) &&
        !p.valueForm.isInstanceOf[Form.Opt] && !p.valueForm.isInstanceOf[Form.Coll] && !p.valueForm.isInstanceOf[Form.MapF]
      }

  def describe: String =
    val ctor = descriptor.primaryConstructor match
      case Some(c) if descriptor.kind != ClassKind.Object => s"constructor(${c.parameters.map(p => p.name + (if p.hasDefault then "?" else "")).mkString(", ")})"
      case _ if descriptor.kind == ClassKind.Object       => "object"
      case _                                              => "no constructor"
    val header = s"${descriptor.name} as \"$typeName\", ${if creatable then ctor else "not creatable"}"
    (header +: ordered.toVector.map { p =>
      val flags = Seq(
        if p.output then "out" else "",
        if p.inputOnUpdate then "in" else if p.inputOnCreate then "in-on-create" else "",
        if p.ctorParam.isDefined then "ctor" else "",
        if p.always then "always" else "",
        if p.inline then "inline" else "",
        if p.ownerPointer then "owner" else ""
      ).filter(_.nonEmpty).mkString(",")
      s"  $p [$flags]"
    }).mkString("\n")

  override def toString: String = s"Binding(${descriptor.name})"

/** The configuration bindings are built with (15.2): what the builder says about classes and types. */
private[mapper] final class BindingConfig(
    val resolver: PropertyResolver,
    val mode: BindingMode,
    val naming: NamingStrategy,
    val codecs: Map[Type, JsonCodec[Any]],
    val identities: Vector[(ClassDescriptor[?], String)],
    val typeKey: String,
    val longAsString: Boolean,
    /** The annotations that mark an owner pointer (8.5, XR-O6). */
    val ownerMarks: Vector[TypeToken[Any]] = Vector.empty,
    /** The reference adapters by their reference class (8.4, XR-O4). */
    val references: Map[SymbolId, ReferenceAdapter[Any]] = Map.empty,
    /** The builder's names and exclusions per member, by the class they were given for (6.9, `bind`), in the order given. */
    val memberRules: Vector[(ClassDescriptor[?], Members.Rule)] = Vector.empty,
    /** The builder's versions, by the class they were given for (6.8, `Builder.version`). */
    val versions: Vector[(ClassDescriptor[?], String)] = Vector.empty
)

/** The bindings and forms of one mapper, built on first use and cached per type (6.10, 18.1). */
private[mapper] final class Bindings(val config: BindingConfig):
  private val byType = new ConcurrentHashMap[Type, BindingImpl]()
  private val forms  = new ConcurrentHashMap[Type, Form]()

  def resolver: PropertyResolver = config.resolver

  def binding(tpe: Type): BindingImpl =
    val cached = byType.get(tpe)
    if cached != null then cached
    else
      val b     = build(tpe)
      val prior = byType.putIfAbsent(tpe, b)
      if prior != null then prior else b

  def bindingOf(d: ClassDescriptor[?]): BindingImpl = binding(Type.Class(d.id))

  /** The classes whose bindings exist so far, each once, sorted by name (11.6, point 4). */
  def boundClasses: Vector[ClassDescriptor[?]] =
    val out = Vector.newBuilder[ClassDescriptor[?]]
    byType.values.forEach(b => out += b.descriptor)
    out.result().distinctBy(_.id).sortBy(_.name)

  /** Builds the binding of `tpe` and everything reachable from it, every polymorphic position checked (6.10). */
  def preload(tpe: Type): Int =
    val seen  = scala.collection.mutable.HashSet.empty[Type]
    val stack = scala.collection.mutable.Stack.empty[Type]
    def visit(f: Form): Unit = f match
      case r: Form.Ref  => visit(r.target)
      case o: Form.Obj =>
        for c <- o.candidateBindings do
          val ct = if c.descriptor.id == o.declaredClass.id then o.declared else Type.Class(c.descriptor.id)
          if !seen.contains(ct) then stack.push(ct)
      case o: Form.Opt  => visit(o.inner)
      case c: Form.Coll => visit(c.element)
      case m: Form.MapF => visit(m.value)
      case _            => ()
    visit(form(tpe, s"the root ${tpe.show}"))
    while stack.nonEmpty do
      val t = stack.pop()
      if seen.add(t) then
        binding(t).bound.foreach { p =>
          visit(p.valueForm)
          p.checkPositions()
        }
    seen.size

  private def build(tpe: Type): BindingImpl =
    val sym = tpe.classSymbol.getOrElse(throw BindingException(s"${tpe.show} names no class"))
    val d = Reflection.registry
      .bySymbol(sym)
      .getOrElse(throw BindingException(s"${tpe.show} is not described by Scala EE Reflection"))
      .asInstanceOf[ClassDescriptor[Any]]
    val model =
      try
        tpe match
          case Type.Applied(_, _) => config.resolver.resolve(using new TypeToken[Any](tpe))
          case _                  => config.resolver.resolve(d)
      catch case e: RuntimeException => throw BindingException(s"${tpe.show}: its properties cannot be resolved: ${e.getMessage}", e)
    val rules = rulesOf(d)
    val props = model.properties.flatMap(p => bind(d, p.asInstanceOf[LogicalProperty[Any]], rules)).toVector
    // 6.10: a member that is no logical property at all (not public, say) but carries a mapper annotation.
    val logical = model.properties.iterator.map(_.name).toSet
    (d.properties.iterator.map(m => m.name -> (m: AnnotatedElement)) ++ d.fields.iterator.map(f => f.name -> (f: AnnotatedElement)))
      .filter((n, _) => !logical.contains(n))
      .foreach { (n, m) =>
        markerOf(m).foreach(a => throw BindingException(s"${d.name}.$n carries $a but is not bound: it is no public logical property (6.2, 6.10)"))
      }
    // 6.9, 6.10 (1.1): so does a name on the builder.
    rules.foreach { r =>
      if r.name != null && !logical.contains(r.member) then
        throw BindingException(s"${d.name}.${r.member} carries a name on the builder (bind) but is not bound: it is no public logical property (6.2, 6.10)")
    }
    props.groupBy(_.name).foreach { (n, ps) =>
      if ps.size > 1 then throw BindingException(s"${d.name}: ${ps.map(_.memberName).mkString(" and ")} have the same JSON name \"$n\" (6.3)")
    }
    props.find(_.name == config.typeKey).foreach { p =>
      throw BindingException(s"${d.name}.${p.memberName}: the JSON name \"${p.name}\" is the type key (6.3)")
    }
    val ids = props.filter(_.isIdentity)
    if ids.size > 1 then throw BindingException(s"${d.name}: two identities, ${ids.map(_.memberName).mkString(" and ")} (6.8)")
    val versions = props.filter(_.isVersion)
    if versions.size > 1 then throw BindingException(s"${d.name}: two versions, ${versions.map(_.memberName).mkString(" and ")} (6.8)")
    val typeName = d.annotation[JsonTypeName].map(_.name).getOrElse(d.name)
    val inlined = props.filter(_.inline)
    if inlined.size > 1 && inlined.exists(_.input) then
      throw BindingException(
        s"${d.name}: ${inlined.map(_.memberName).mkString(" and ")} are inlined and input takes ${inlined.filter(_.input).map(_.memberName).mkString(" and ")}; a class inlines one map that input takes and no other, since their keys cannot be told apart (6.9)"
      )
    new BindingImpl(d, model.asInstanceOf[PropertyModel[Any]], props, typeName)

  private def hasMapperAnnotation(p: LogicalProperty[Any]): Option[String] = markerOf(p.member)

  /** The builder's rules that hold for `owner` (6.9, 1.1): those given for it or for a base class, a base class's before
    * a subclass's, each class's in the order given, so that the last name for a member is the one that holds.
    */
  private def rulesOf(owner: ClassDescriptor[?]): Vector[Members.Rule] =
    if config.memberRules.isEmpty then Vector.empty
    else
      val matching = config.memberRules.filter((c, _) => owner.id == c.id || owner.isSubclassOf(c))
      val classes  = matching.map(_._1).distinctBy(_.id)
      def depth(c: ClassDescriptor[?]): Int = classes.count(o => o.id != c.id && c.isSubclassOf(o))
      matching.sortBy((c, _) => depth(c)).map(_._2)

  private def markerOf(m: AnnotatedElement): Option[String] =
    if m.isAnnotated[JsonId] then Some("@JsonId")
    else if m.isAnnotated[JsonProperty] then Some("@JsonProperty")
    else if m.isAnnotated[JsonAlways] then Some("@JsonAlways")
    else if m.isAnnotated[JsonWith] then Some("@JsonWith")
    else if m.isAnnotated[JsonInline] then Some("@JsonInline")
    else None

  private def bind(owner: ClassDescriptor[?], p: LogicalProperty[Any], rules: Vector[Members.Rule]): Option[BoundPropertyImpl] =
    val m       = p.member
    def where   = s"${owner.name}.${p.name}"
    val named   = m.annotation[JsonProperty]
    val ignore  = m.annotation[JsonIgnore]
    // 1.1 (6.9): the builder's rules for this member. Its name wins over @JsonProperty and counts as a marker as the
    // annotation does; its exclusions add to @JsonIgnore's.
    val own     = rules.filter(_.member == p.name)
    val renamed = own.reverseIterator.collectFirst { case r if r.name != null => r.name.nn }
    val noOut   = ignore.exists(_.output) || own.exists(_.ignoreOutput)
    val noIn    = ignore.exists(_.input) || own.exists(_.ignoreInput)
    val marker  = hasMapperAnnotation(p).orElse(renamed.map(_ => "a name on the builder (bind)"))
    // 1.1 (6.2, the stack move's F-C4-5): what the builder declares of a member, an identity, a version or an owner
    // pointer's annotation, opts it in under BindingMode.Annotated as @JsonId does.
    def ofBuilder(declared: Vector[(ClassDescriptor[?], String)]) =
      declared.exists((d, member) => member == p.name && (owner.id == d.id || owner.isSubclassOf(d)))
    val builderIdentity = ofBuilder(config.identities)
    val isVersion       = ofBuilder(config.versions)
    val ownerPointer    = config.ownerMarks.exists(t => m.isAnnotated[Any](using t))
    val declared        = builderIdentity || isVersion || ownerPointer
    val code    = m.kind == PropertyKind.LazyVal || m.kind == PropertyKind.Def
    val exclusion: Option[String] =
      if p.visibility != Visibility.Public then Some("it is not public")
      else if !p.isReadable then Some("Reflection cannot read it")
      else if code && named.isEmpty && renamed.isEmpty then Some(s"a ${if m.kind == PropertyKind.Def then "def" else "lazy val"} is bound only with @JsonProperty")
      else if config.mode == BindingMode.Annotated && marker.isEmpty && !declared then Some("the mapper binds annotated members only")
      else if ignore.exists(i => i.output && i.input) then Some("@JsonIgnore excludes it from output and input")
      else if noOut && noIn then
        Some(if own.exists(r => r.ignoreOutput && r.ignoreInput) then "the builder's bind excludes it from output and input"
          else "@JsonIgnore and the builder's bind exclude it from output and input")
      else None
    exclusion match
      case Some(reason) =>
        // 6.10: an annotation on a member that is not bound is a mistake, not a silent no-op.
        marker.filter(_ => !(config.mode == BindingMode.Annotated && reason.startsWith("the mapper"))).foreach { a =>
          throw BindingException(s"$where carries $a but is not bound: $reason (6.10)")
        }
        None
      case None =>
        val codec = m.annotation[JsonWith].map(w => new Form.Codec(w.codec.asInstanceOf[JsonCodec[Any]], where))
        def formOf(t: Type): Form = codec.getOrElse(form(t, where))
        val shape: (Int, Form, Form.Leaf | Null) = p match
          case s: LogicalProperty.Scalar[Any] => (BoundPropertyImpl.Scalar, formOf(s.valueType), null)
          case l: LogicalProperty.ListOf[Any] => (BoundPropertyImpl.ListK, if codec.isDefined then throw BindingException(s"$where: @JsonWith on a list holder; give the element type a codec on the builder") else form(l.elementType, where), null)
          case s: LogicalProperty.SetOf[Any]  => (BoundPropertyImpl.SetK, if codec.isDefined then throw BindingException(s"$where: @JsonWith on a set holder; give the element type a codec on the builder") else form(s.elementType, where), null)
          case mp: LogicalProperty.MapOf[Any] =>
            if codec.isDefined then throw BindingException(s"$where: @JsonWith on a map holder; give the value type a codec on the builder")
            (BoundPropertyImpl.MapK, form(mp.valueType, where), keyLeaf(form(mp.keyType, where), mp.keyType, where))
          case pl: LogicalProperty.Plain[Any] => (BoundPropertyImpl.Plain, formOf(pl.valueType), null)
        val (kind, valueForm, keyForm) = shape
        val inline = m.isAnnotated[JsonInline]
        if inline then
          val stringKeys = kind match
            case BoundPropertyImpl.MapK => keyForm == Form.Str
            case _ =>
              valueForm match
                case mf: Form.MapF => mf.key == Form.Str
                case _             => false
          if !stringKeys then throw BindingException(s"$where: @JsonInline needs a map with String keys, not ${valueForm.label} (6.9)")
        val isIdentity = m.isAnnotated[JsonId] || builderIdentity
        if ownerPointer then
          def notOwner(why: String) = throw BindingException(s"$where: an owner pointer $why (8.5, XR-O6)")
          if isIdentity then notOwner("is no identity")
          if isVersion then notOwner("is no version")
          if m.isAnnotated[JsonAlways] then notOwner("is written only where a view names it, not with @JsonAlways")
          if inline then notOwner("holds one object, it is no inlined map")
          val holdsOne = (kind == BoundPropertyImpl.Scalar || kind == BoundPropertyImpl.Plain) && (valueForm match
            case _: Form.Obj => true
            case o: Form.Opt => o.inner.isInstanceOf[Form.Obj]
            case _           => false
          )
          if !holdsOne then notOwner(s"holds one described object or an Option of one, not ${valueForm.label}")
        if isIdentity && !identityForm(kind, valueForm) then
          throw BindingException(s"$where: an identity's JSON form must be a string or a number, not ${valueForm.label} (6.8)")
        if isVersion && isIdentity then throw BindingException(s"$where: a version is not the identity (6.8)")
        if isVersion && !identityForm(kind, valueForm) then
          throw BindingException(s"$where: a version's JSON form must be a string or a number, not ${valueForm.label} (6.8)")
        Some(
          new BoundPropertyImpl(
            p,
            renamed.orElse(named.map(_.name).filter(_.nonEmpty)).getOrElse(config.naming.name(owner, p.name)),
            kind,
            valueForm,
            keyForm,
            output = !noOut,
            input = !noIn && !code && !ownerPointer,
            writable = p.isWritable,
            ctorParam = m.constructorParameter,
            isIdentity = isIdentity,
            always = m.isAnnotated[JsonAlways],
            inline = inline,
            ownerPointer = ownerPointer,
            isVersion = isVersion
          )
        )

  private def identityForm(kind: Int, f: Form): Boolean =
    (kind == BoundPropertyImpl.Scalar || kind == BoundPropertyImpl.Plain) && (f match
      case Form.Bool | Form.AnyJson | Form.Bytes => false
      case _: Form.Leaf                          => true
      case o: Form.Opt                           => identityForm(kind, o.inner)
      case _                                     => false
    )

  /** How to create an array of `element` (1.1) without `java.lang.reflect`: the primitives, strings and the JSON layer's
    * value types directly, a described class through Reflection's `newArray`, which its module generates for a class
    * that is an array element in a described signature of its own (or carries `@arrays`).
    */
  private def arrayOf(element: Type, where: String): Int => Array[?] =
    val name = element.classSymbol.map(_.fullName).getOrElse("")
    name match
      case "scala.Int"                                => n => new Array[Int](n)
      case "scala.Long"                               => n => new Array[Long](n)
      case "scala.Short"                              => n => new Array[Short](n)
      case "scala.Double"                             => n => new Array[Double](n)
      case "scala.Float"                              => n => new Array[Float](n)
      case "scala.Boolean"                            => n => new Array[Boolean](n)
      case "scala.Char"                               => n => new Array[Char](n)
      case "java.lang.String" | "scala.Predef.String" => n => new Array[String](n)
      case "java.util.UUID"                           => n => new Array[java.util.UUID](n)
      case "scala.math.BigDecimal"                    => n => new Array[BigDecimal](n)
      case "scala.math.BigInt"                        => n => new Array[BigInt](n)
      case "com.anjunar.scalaee.json.Json"            => n => new Array[com.anjunar.scalaee.json.Json](n)
      case _ =>
        val described = element match
          case Type.Class(sym)                 => Reflection.registry.bySymbol(sym)
          case Type.Applied(Type.Class(sym), _) => Reflection.registry.bySymbol(sym)
          case _                               => None
        described match
          case Some(c: ClassDescriptor[?]) =>
            try
              val _ = c.newArray(0)
              n => c.newArray(n)
            catch
              case e: com.anjunar.scalaee.reflection.NotInvocableException =>
                throw BindingException(s"$where: Reflection creates no Array[${element.show}]: ${e.getMessage}; annotate the class with @arrays (6.4)", e)
          case _ =>
            throw BindingException(s"$where: no array of ${element.show}: an array holds primitives, strings, UUID, BigDecimal, BigInt, Json or described classes; use a Seq (6.4)")

  private def keyLeaf(f: Form, t: Type, where: String): Form.Leaf =
    if Form.isKeyForm(f) then f.asInstanceOf[Form.Leaf]
    else throw BindingException(s"$where: the keys of a map must have a string form (String, an enum, UUID, an integer), not ${t.show} (6.4)")

  /** The JSON form of a logical type (6.4); a `BindingException` for a type without one (6.10). */
  def form(tpe: Type, where: String): Form =
    val cached = forms.get(tpe)
    if cached != null then cached
    else
      val f     = makeForm(tpe, where)
      val prior = forms.putIfAbsent(tpe, f)
      if prior != null then prior else f

  /** The form of a reference type (8.4): its adapter's target, which must be a described class. */
  private def referenceForm(sym: SymbolId, tpe: Type, where: String): Form =
    val adapter = config.references(sym)
    val target =
      try adapter.target(tpe)
      catch case e: IllegalArgumentException => throw BindingException(s"$where: ${e.getMessage}", e)
    form(target, where) match
      case o: Form.Obj => new Form.Ref(adapter, tpe, o)
      case other       => throw BindingException(s"$where: a reference points at a described class, not ${other.label} (8.4)")

  private def makeForm(tpe: Type, where: String): Form =
    config.codecs.get(tpe) match
      case Some(c) => new Form.Codec(c, tpe.show)
      case None =>
        tpe match
          case Type.Annotated(u, _) => form(u, where)
          // A reference class (8.4): generic as the ORM's Ref[T], or a class of its own whose adapter names the target.
          case Type.Class(sym) if config.references.contains(sym)             => referenceForm(sym, tpe, where)
          case Type.Applied(Type.Class(sym), _) if config.references.contains(sym) => referenceForm(sym, tpe, where)
          case Type.Class(sym) =>
            sym.fullName match
              case "java.lang.String" | "scala.Predef.String" => Form.Str
              case "scala.Boolean"                             => Form.Bool
              case "scala.Byte"                                => Form.I8
              case "scala.Short"                               => Form.I16
              case "scala.Int"                                 => Form.I32
              case "scala.Long"                                => if config.longAsString then Form.I64AsString else Form.I64
              case "scala.Float"                               => Form.F32
              case "scala.Double"                              => Form.F64
              case "scala.Char"                                => Form.Chr
              case "scala.math.BigDecimal"                     => Form.BigD
              case "scala.math.BigInt"                         => Form.BigI
              case "java.util.UUID"                            => Form.Uuid
              // 1.1 (the Anjunar Stack plan's A-J2): JDK types its models bind
              case "java.math.BigDecimal"                      => Form.JBigD
              case "java.math.BigInteger"                      => Form.JBigI
              case "java.net.URI"                              => Form.Uri
              case "java.lang.Integer"                         => new Form.Opt(Form.I32, Form.OptKind.Boxed)
              case "java.lang.Long"                            => new Form.Opt(if config.longAsString then Form.I64AsString else Form.I64, Form.OptKind.Boxed)
              case "java.lang.Short"                           => new Form.Opt(Form.I16, Form.OptKind.Boxed)
              case "java.lang.Byte"                            => new Form.Opt(Form.I8, Form.OptKind.Boxed)
              case "java.lang.Double"                          => new Form.Opt(Form.F64, Form.OptKind.Boxed)
              case "java.lang.Float"                           => new Form.Opt(Form.F32, Form.OptKind.Boxed)
              case "java.lang.Boolean"                         => new Form.Opt(Form.Bool, Form.OptKind.Boxed)
              case "java.lang.Character"                       => new Form.Opt(Form.Chr, Form.OptKind.Boxed)
              case name if FormsPlatform.leaves.contains(name) => FormsPlatform.leaves(name)
              case "com.anjunar.scalaee.json.Json"             => Form.AnyJson
              case _ =>
                Reflection.registry.bySymbol(sym) match
                  case Some(e: EnumDescriptor[?]) if e.cases.forall(_.value.isDefined) => new Form.Enum(e.asInstanceOf[EnumDescriptor[Any]])
                  case Some(_)                                                        => new Form.Obj(tpe, this)
                  case None => throw BindingException(s"$where: no JSON form for ${tpe.show}: not described by Reflection and no codec (6.4, 6.10)")
          case Type.Applied(Type.Class(sym), args) =>
            def arg(i: Int) = form(args(i), where)
            sym.fullName match
              case "scala.Option"                                                      => new Form.Opt(arg(0))
              case "scala.Array" if args.headOption.flatMap(_.classSymbol).exists(_.fullName == "scala.Byte") => Form.Bytes
              case "scala.Array"                                                       => new Form.Coll(Form.CollKind.Array, arg(0), arrayOf(args(0), where))
              case "java.util.Optional"                                                => new Form.Opt(arg(0), Form.OptKind.Java)
              case "scala.collection.immutable.List"                                   => new Form.Coll(Form.CollKind.List, arg(0))
              case "scala.collection.immutable.Vector"                                 => new Form.Coll(Form.CollKind.Vector, arg(0))
              case "scala.collection.immutable.Seq" | "scala.collection.Seq"           => new Form.Coll(Form.CollKind.Seq, arg(0))
              case "scala.collection.immutable.IndexedSeq" | "scala.collection.IndexedSeq" => new Form.Coll(Form.CollKind.IndexedSeq, arg(0))
              case "scala.collection.immutable.Iterable" | "scala.collection.Iterable" => new Form.Coll(Form.CollKind.Iterable, arg(0))
              case "scala.collection.immutable.Set" | "scala.collection.Set"           => new Form.Coll(Form.CollKind.Set, arg(0))
              case "scala.collection.immutable.Map" | "scala.collection.Map" =>
                new Form.MapF(keyLeaf(arg(0), args(0), where), arg(1))
              case _ =>
                Reflection.registry.bySymbol(sym) match
                  case Some(_) => new Form.Obj(tpe, this)
                  case None    => throw BindingException(s"$where: no JSON form for ${tpe.show}: not described by Reflection and no codec (6.4, 6.10)")
          case other => throw BindingException(s"$where: no JSON form for ${other.show}; a tuple, union, intersection or opaque type needs a codec (6.4, 6.10)")

private[mapper] object Bindings:
  /** `null` and `""` mean "no identity yet" (6.8, rule 4); an optional identity is its content. */
  def identityValue(v: Any): Any = v match
    case null    => null
    case None    => null
    case Some(x) => identityValue(x)
    case ""      => null
    case other   => other

  def isConcrete(d: ClassDescriptor[?]): Boolean =
    (d.kind == ClassKind.Class || d.kind == ClassKind.JavaClass || d.kind == ClassKind.Object || d.kind == ClassKind.EnumCase) &&
      !d.modifiers.isAbstract

  def sealedDescendants(d: ClassDescriptor[?]): Vector[ClassDescriptor[?]] =
    d.sealedChildren.toVector.flatMap(c => c +: (if c.modifiers.isSealed then sealedDescendants(c) else Vector.empty))
