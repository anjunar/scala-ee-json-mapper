package com.anjunar.scalaee.json.mapper

import java.util.concurrent.ConcurrentHashMap

import com.anjunar.scalaee.json.mapper.annotation.{JsonAlways, JsonId, JsonIgnore, JsonProperty, JsonTypeName}
import com.anjunar.scalaee.property.{ReadOnlyListProperty, ReadOnlyMapProperty, ReadOnlyProperty, ReadOnlySetProperty}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel, PropertyResolver}
import com.anjunar.scalaee.reflection.{ClassDescriptor, ClassKind, Constructor, EnumDescriptor, Parameter, PropertyKind, Reflection, Type, TypeToken, Visibility}
import com.anjunar.scalaee.reflection.Property as MemberProperty

/** A bound logical property (6.2): its JSON name and form, and what it takes part in. */
final class BoundProperty private[mapper] (
    val logical: LogicalProperty[Any],
    val name: String,
    val kind: Int,
    val form: Form,
    val keyForm: Form | Null,
    val output: Boolean,
    val input: Boolean,
    val writable: Boolean,
    val ctorParam: Option[Parameter],
    val isIdentity: Boolean,
    val always: Boolean
):
  import BoundProperty.*
  def memberName: String = logical.name
  def isHolder: Boolean  = kind != Plain
  def kindName: String   = logical.kindName

  /** The holder, or the plain member's value, read from the member directly: `null` for an absent holder. */
  private def raw(target: Any): Any = logical.member.asInstanceOf[MemberProperty[Any, Any]].get(target)

  /** The logical value: a scalar's value; a `Vector` of a list's or set's elements; a `VectorMap` of a map's entries;
    * a plain member's value. What Validation's `Change.Set` takes (10.2) and what a plan compares.
    */
  def readValue(target: Any): Any =
    val h = raw(target)
    if h == null then null
    else
      kind match
        case Scalar => h.asInstanceOf[ReadOnlyProperty[Any]].get
        case ListK  => h.asInstanceOf[ReadOnlyListProperty[Any]].snapshot
        case SetK   => h.asInstanceOf[ReadOnlySetProperty[Any]].snapshot
        case MapK   => h.asInstanceOf[ReadOnlyMapProperty[Any, Any]].snapshot
        case _      => h

  /** Elements or entries without a snapshot, for the write walk. */
  def iterator(target: Any): Iterator[Any] =
    val h = raw(target)
    if h == null then Iterator.empty
    else
      kind match
        case ListK => h.asInstanceOf[ReadOnlyListProperty[Any]].iterator
        case SetK  => h.asInstanceOf[ReadOnlySetProperty[Any]].iterator
        case MapK  => h.asInstanceOf[ReadOnlyMapProperty[Any, Any]].iterator
        case _     => Iterator.empty

  def isBound(target: Any): Boolean = logical match
    case s: LogicalProperty.Scalar[Any] => s.isBound(target)
    case _                              => false

  /** Writes the logical value `v`: `set` for a scalar or a plain `var`, one `setAll` for a list, set or map (9.1). */
  def writeValue(target: Any, v: Any): Unit = logical match
    case s: LogicalProperty.Scalar[Any] => s.set(target, v)
    case l: LogicalProperty.ListOf[Any] => l.writable(target).get.setAll(v.asInstanceOf[Iterable[Any]])
    case s: LogicalProperty.SetOf[Any]  => s.writable(target).get.setAll(v.asInstanceOf[Iterable[Any]])
    case m: LogicalProperty.MapOf[Any]  => m.writable(target).get.setAll(v.asInstanceOf[Iterable[(Any, Any)]])
    case p: LogicalProperty.Plain[Any]  => p.set(target, v)

  override def toString: String = s"$name: $kindName $form" + (if isIdentity then " (identity)" else "")

object BoundProperty:
  final val Scalar = 0
  final val ListK  = 1
  final val SetK   = 2
  final val MapK   = 3
  final val Plain  = 4

/** What the mapper derived for one class and applied type (6.1). Immutable; holds no application object. */
final class Binding private[mapper] (
    val descriptor: ClassDescriptor[Any],
    val model: PropertyModel[Any],
    val properties: Vector[BoundProperty],
    val typeName: String
):
  val identity: BoundProperty | Null = properties.find(_.isIdentity).orNull
  /** Output order (8.3): the identity, then the rest in Reflection's order. */
  val ordered: Array[BoundProperty] = (properties.filter(_.isIdentity) ++ properties.filterNot(_.isIdentity)).toArray
  private val byName   = new java.util.HashMap[String, BoundProperty]()
  private val byMember = new java.util.HashMap[String, BoundProperty]()
  properties.foreach { p => byName.put(p.name, p); byMember.put(p.memberName, p) }

  def property(jsonName: String): BoundProperty | Null   = byName.get(jsonName)
  def byMemberName(member: String): BoundProperty | Null = byMember.get(member)
  def isObject: Boolean                                   = descriptor.kind == ClassKind.Object
  val constructor: Option[Constructor[Any]]               = if isObject then None else descriptor.primaryConstructor
  /** A case class of values: every bound property a constructor `val` (6.6, immutable values). */
  val immutable: Boolean = properties.nonEmpty && properties.forall(p => p.kind == BoundProperty.Plain && !p.writable && p.ctorParam.isDefined)

  def describe: String =
    val header = s"${descriptor.name} as \"$typeName\"${if immutable then ", immutable" else ""}${constructor.fold(", no constructor")(c => s", constructor(${c.parameters.map(p => p.name + (if p.hasDefault then "?" else "")).mkString(", ")})")}"
    (header +: ordered.toVector.map { p =>
      val flags = Seq(
        if p.output then "out" else "",
        if p.input && (p.writable || p.ctorParam.isDefined) then (if p.writable then "in" else "in-on-create") else "",
        if p.ctorParam.isDefined then "ctor" else "",
        if p.always then "always" else ""
      ).filter(_.nonEmpty).mkString(",")
      s"  $p [$flags]"
    }).mkString("\n")

  override def toString: String = s"Binding(${descriptor.name})"

/** The bindings and forms of one mapper, built on first use and cached per type (18.1). */
final class Bindings(val resolver: PropertyResolver):
  private val byType = new ConcurrentHashMap[Type, Binding]()
  private val forms  = new ConcurrentHashMap[Type, Form]()

  def binding(tpe: Type): Binding =
    val cached = byType.get(tpe)
    if cached != null then cached
    else
      val b     = build(tpe)
      val prior = byType.putIfAbsent(tpe, b)
      if prior != null then prior else b

  def bindingOf(d: ClassDescriptor[?]): Binding = binding(Type.Class(d.id))

  private def build(tpe: Type): Binding =
    val sym = tpe.classSymbol.getOrElse(throw BindingException(s"${tpe.show} names no class"))
    val d = Reflection.registry.bySymbol(sym).getOrElse(throw BindingException(s"${tpe.show} is not described")).asInstanceOf[ClassDescriptor[Any]]
    val model = tpe match
      case Type.Applied(_, _) => resolver.resolve(using new TypeToken[Any](tpe))
      case _                  => resolver.resolve(d)
    val props = model.properties.flatMap(p => bind(d, p.asInstanceOf[LogicalProperty[Any]])).toVector
    val dup   = props.groupBy(_.name).collect { case (n, ps) if ps.size > 1 => n }
    if dup.nonEmpty then throw BindingException(s"${d.name}: two properties with the JSON name ${dup.mkString(", ")}")
    if props.count(_.isIdentity) > 1 then throw BindingException(s"${d.name}: two identities")
    val typeName = d.annotation[JsonTypeName].map(_.name).getOrElse(d.name)
    new Binding(d, model.asInstanceOf[PropertyModel[Any]], props, typeName)

  private def bind(owner: ClassDescriptor[?], p: LogicalProperty[Any]): Option[BoundProperty] =
    val m        = p.member
    val named    = m.annotation[JsonProperty]
    val ignore   = m.annotation[JsonIgnore]
    val included = m.kind match
      case PropertyKind.LazyVal | PropertyKind.Def => named.isDefined
      case _                                       => true
    if p.visibility != Visibility.Public || !p.isReadable || !included then None
    else if ignore.exists(i => i.output && i.input) then None
    else
      def where = s"${owner.name}.${p.name}"
      val (kind, form, keyForm) = p match
        case s: LogicalProperty.Scalar[Any] => (BoundProperty.Scalar, this.form(s.valueType, where), null)
        case l: LogicalProperty.ListOf[Any] => (BoundProperty.ListK, this.form(l.elementType, where), null)
        case s: LogicalProperty.SetOf[Any]  => (BoundProperty.SetK, this.form(s.elementType, where), null)
        case mp: LogicalProperty.MapOf[Any] => (BoundProperty.MapK, this.form(mp.valueType, where), this.form(mp.keyType, where))
        case pl: LogicalProperty.Plain[Any] => (BoundProperty.Plain, this.form(pl.valueType, where), null)
      Some(
        new BoundProperty(
          p,
          named.map(_.name).filter(_.nonEmpty).getOrElse(p.name),
          kind,
          form,
          keyForm,
          output = !ignore.exists(_.output),
          input = !ignore.exists(_.input),
          writable = p.isWritable,
          ctorParam = m.constructorParameter,
          isIdentity = m.isAnnotated[JsonId],
          always = m.isAnnotated[JsonAlways]
        )
      )

  /** The JSON form of a logical type (6.4); a `BindingException` for a type without one (6.10). */
  def form(tpe: Type, where: String): Form =
    val cached = forms.get(tpe)
    if cached != null then cached
    else
      val f     = makeForm(tpe, where)
      val prior = forms.putIfAbsent(tpe, f)
      if prior != null then prior else f

  private def makeForm(tpe: Type, where: String): Form = tpe match
    case Type.Annotated(u, _) => form(u, where)
    case Type.Class(sym) =>
      sym.fullName match
        case "java.lang.String" | "scala.Predef.String" => Form.Str
        case "scala.Boolean"                             => Form.Bool
        case "scala.Byte"                                => Form.I8
        case "scala.Short"                               => Form.I16
        case "scala.Int"                                 => Form.I32
        case "scala.Long"                                => Form.I64
        case "scala.Float"                               => Form.F32
        case "scala.Double"                              => Form.F64
        case "scala.Char"                                => Form.Chr
        case "scala.math.BigDecimal"                     => Form.BigD
        case "scala.math.BigInt"                         => Form.BigI
        case "java.util.UUID"                            => Form.Uuid
        case "com.anjunar.scalaee.json.Json"             => Form.AnyJson
        case _ =>
          Reflection.registry.bySymbol(sym) match
            case Some(e: EnumDescriptor[?]) if e.cases.forall(_.value.isDefined) => Form.Enum(e.asInstanceOf[EnumDescriptor[Any]])
            case Some(_)                                                        => Form.Obj(tpe, this)
            case None => throw BindingException(s"$where: no JSON form for ${tpe.show} (not described, no codec)")
    case Type.Applied(Type.Class(sym), args) =>
      def arg(i: Int) = form(args(i), where)
      sym.fullName match
        case "scala.Option"                                                  => Form.Opt(arg(0))
        case "scala.collection.immutable.List"                               => Form.Coll(Form.CollKind.List, arg(0))
        case "scala.collection.immutable.Vector"                             => Form.Coll(Form.CollKind.Vector, arg(0))
        case "scala.collection.immutable.Seq" | "scala.collection.Seq"       => Form.Coll(Form.CollKind.Seq, arg(0))
        case "scala.collection.immutable.IndexedSeq"                         => Form.Coll(Form.CollKind.IndexedSeq, arg(0))
        case "scala.collection.immutable.Set" | "scala.collection.Set"       => Form.Coll(Form.CollKind.Set, arg(0))
        case "scala.collection.immutable.Map" | "scala.collection.Map"       => Form.MapF(arg(0), arg(1))
        case _ =>
          Reflection.registry.bySymbol(sym) match
            case Some(_) => Form.Obj(tpe, this)
            case None    => throw BindingException(s"$where: no JSON form for ${tpe.show}")
    case other => throw BindingException(s"$where: no JSON form for ${other.show}")

object Bindings:
  def isConcrete(d: ClassDescriptor[?]): Boolean =
    (d.kind == ClassKind.Class || d.kind == ClassKind.JavaClass || d.kind == ClassKind.Object) && !d.modifiers.isAbstract

  def sealedDescendants(d: ClassDescriptor[?]): Vector[ClassDescriptor[?]] =
    d.sealedChildren.toVector.flatMap(c => c +: (if c.modifiers.isSealed then sealedDescendants(c) else Vector.empty))
