package com.anjunar.scalaee.json.mapper.internal

import java.util.UUID

import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.json.mapper.BindingException
import com.anjunar.scalaee.json.mapper.annotation.JsonTypeName
import com.anjunar.scalaee.json.mapper.spi.{JsonCodec, ReferenceAdapter}
import com.anjunar.scalaee.reflection.{ClassDescriptor, EnumDescriptor, Reflection, Type, TypeToken}

/** The JSON form of a value (docs/ARCHITECTURE.md 6.4), decided once per logical type and cached by the mapper's
  * bindings.
  */
private[mapper] sealed trait Form:
  /** What `Binding.describe` and the schema say of it. */
  def label: String
  override def toString: String = label

private[mapper] object Form:

  /** A value with a fixed JSON form; `encode` may throw `IllegalArgumentException` (`NaN`). */
  sealed abstract class Leaf(val label: String) extends Form:
    def encode(v: Any): Json

    /** The value, or why it is refused (14.2). */
    def decode(j: Json): Either[Refusal, Any]

  def found(j: Json): String = j match
    case Json.Null    => "null"
    case _: Json.Bool => "a boolean"
    case _: Json.Num  => "a number"
    case _: Json.Str  => "a string"
    case _: Json.Arr  => "an array"
    case _: Json.Obj  => "an object"

  /** Why a value is refused (14.2): its code, the mapper's English message and, since 1.1, the parameters the message is
    * made of, from which another language builds its own (`ProblemMessages`).
    */
  final class Refusal(val code: String, val message: String, val parameters: Map[String, Any]):
    override def toString: String = s"$code: $message"

  /** The parameter `found` (14.2): the JSON type of `j` as a token. */
  def foundToken(j: Json): String = j match
    case Json.Null    => "null"
    case _: Json.Bool => "boolean"
    case _: Json.Num  => "number"
    case _: Json.Str  => "string"
    case _: Json.Arr  => "array"
    case _: Json.Obj  => "object"

  /** The parameter `value` (14.2): a string's content or a number's lexeme, at most 80 characters, so that a problem
    * does not repeat a long document back.
    */
  def valueText(s: String): String =
    if s.length <= 80 then s
    else
      val n = if Character.isHighSurrogate(s.charAt(79)) then 79 else 80
      s.substring(0, n) + "..."

  /** The parameters of a `type-mismatch` (14.2): `expected` as a token (`string`, `integer`, `object`, …), `found`,
    * and `value` for a string or a number.
    */
  def mismatchParameters(expected: String, j: Json): Map[String, Any] =
    val base = Map[String, Any]("expected" -> expected, "found" -> foundToken(j))
    j match
      case Json.Str(s) => base.updated("value", valueText(s))
      case n: Json.Num => base.updated("value", valueText(n.lexeme))
      case _           => base

  /** A value of the wrong JSON type: `expected` in words for the message, `token` for the parameter. */
  def refusal(expected: String, token: String, j: Json, more: (String, Any)*): Refusal =
    new Refusal("type-mismatch", s"expected $expected, found ${found(j)}", mismatchParameters(token, j) ++ more)

  def mismatch(expected: String, token: String, j: Json, more: (String, Any)*): Left[Refusal, Nothing] =
    Left(refusal(expected, token, j, more*))

  /** A map's key that is no key of the form `form` (6.4). */
  def keyRefusal(k: String, form: Leaf): Refusal =
    new Refusal("type-mismatch", s"$k is not a key of the form ${form.label}", mismatchParameters("key", Json.Str(k)).updated("type", form.label))

  object Str extends Leaf("String"):
    def encode(v: Any): Json = Json.Str(v.asInstanceOf[String])
    def decode(j: Json) = j match
      case Json.Str(s) => Right(s)
      case _           => mismatch("a string", "string", j)

  object Bool extends Leaf("Boolean"):
    def encode(v: Any): Json = if v.asInstanceOf[Boolean] then Json.True else Json.False
    def decode(j: Json) = j match
      case Json.Bool(b) => Right(b)
      case _            => mismatch("a boolean", "boolean", j)

  /** Byte, Short, Int, Long: an integer lexeme in range; `Long` also from a string of digits, and as a string when the
    * mapper writes `Long` so (6.4).
    */
  final class Integral(label: String, val min: Long, val max: Long, fromString: Boolean, val asString: Boolean, box: Long => Any)
      extends Leaf(label):
    def encode(v: Any): Json =
      val s = v.toString
      if asString then Json.Str(s) else Json.Num(s)
    def decode(j: Json) = j match
      case n: Json.Num                    => integer(n.lexeme, j)
      case Json.Str(s) if fromString      => if Numbers.isValidLexeme(s) then integer(s, j) else mismatch(s"an integer ($label)", "integer", j, "type" -> label)
      case _                              => mismatch(s"an integer ($label)", "integer", j, "type" -> label)
    private def integer(lexeme: String, j: Json): Either[Refusal, Any] =
      if !Numbers.isIntegerLexeme(lexeme) then
        Left(new Refusal("type-mismatch", s"expected an integer ($label), found $lexeme", mismatchParameters("integer", j).updated("type", label)))
      else
        try
          val v = java.lang.Long.parseLong(lexeme)
          if v < min || v > max then outOfRange(lexeme, j) else Right(box(v))
        catch case _: NumberFormatException => outOfRange(lexeme, j)
    private def outOfRange(lexeme: String, j: Json): Either[Refusal, Any] =
      Left(new Refusal("type-mismatch", s"$lexeme is out of the range of $label",
        mismatchParameters("integer", j) ++ Map("type" -> label, "min" -> min, "max" -> max)))

  val I8  = new Integral("Byte", Byte.MinValue, Byte.MaxValue, false, false, _.toByte)
  val I16 = new Integral("Short", Short.MinValue, Short.MaxValue, false, false, _.toShort)
  val I32 = new Integral("Int", Int.MinValue, Int.MaxValue, false, false, _.toInt)
  val I64 = new Integral("Long", Long.MinValue, Long.MaxValue, true, false, identity)
  val I64AsString = new Integral("Long", Long.MinValue, Long.MaxValue, true, true, identity)

  object F64 extends Leaf("Double"):
    def encode(v: Any): Json = Json.Num(v.asInstanceOf[Double])
    def decode(j: Json) = j match
      case n: Json.Num => Right(n.toDouble)
      case _           => mismatch("a number", "number", j)

  object F32 extends Leaf("Float"):
    def encode(v: Any): Json = Json.Num(v.asInstanceOf[Float])
    def decode(j: Json) = j match
      case n: Json.Num => Right(java.lang.Float.parseFloat(n.lexeme))
      case _           => mismatch("a number", "number", j)

  /** The longest number read from a string, in characters. A number's own lexeme is bounded by the reader
    * (`Limits.maxNumberLength`), a string's content is not, and converting n digits costs n² steps.
    */
  final val MaxDigits = 4096

  /** The most zeros that a decimal's exponent may stand for when it is read (6.4): `1e1000` has that many. The ten
    * characters `1e99999999` are a number like any other until something writes it out, rounds it or adds to it.
    */
  final val MaxZerosRead = 1000

  /** The most such zeros that are written out; beyond, the number is written with its exponent (6.4). */
  final val MaxZerosWritten = 100

  /** The zeros plain notation puts before or after the digits of `d`. */
  private def zeros(d: java.math.BigDecimal): Long =
    val scale = d.scale.toLong
    if scale < 0 then -scale else math.max(0L, scale - d.precision)

  /** A decimal in plain notation, as the old mapper writes it, unless its exponent is large. */
  def decimalText(d: java.math.BigDecimal): String = if zeros(d) > MaxZerosWritten then d.toString else d.toPlainString

  private def decimal(j: Json, tpe: String): Either[Refusal, java.math.BigDecimal] =
    def read(lexeme: String): Either[Refusal, java.math.BigDecimal] =
      val d =
        try new java.math.BigDecimal(lexeme)
        catch case _: NumberFormatException => null // an exponent beyond Int
      if d == null || zeros(d) > MaxZerosRead then
        Left(new Refusal("type-mismatch", s"the exponent of ${valueText(lexeme)} is too large: a $tpe is read with at most $MaxZerosRead zeros before or after its digits (6.4)",
          mismatchParameters("decimal", j).updated("type", tpe)))
      else Right(d)
    j match
      case n: Json.Num                                 => read(n.lexeme)
      case Json.Str(s) if s.length > MaxDigits         => tooLong(s, "decimal", j, tpe)
      case Json.Str(s) if Numbers.isValidLexeme(s)     => read(s)
      case _                                           => mismatch("a decimal number", "decimal", j)

  private def tooLong(s: String, token: String, j: Json, tpe: String): Left[Refusal, Nothing] =
    Left(new Refusal("type-mismatch", s"a $tpe is read from a string of at most $MaxDigits characters, not ${s.length} (6.4)",
      mismatchParameters(token, j).updated("type", tpe)))

  object BigD extends Leaf("BigDecimal"):
    def encode(v: Any): Json = Json.Num(decimalText(v.asInstanceOf[BigDecimal].bigDecimal))
    def decode(j: Json)      = decimal(j, "BigDecimal").map(d => BigDecimal(d))

  object BigI extends Leaf("BigInt"):
    def encode(v: Any): Json = Json.Num(v.toString)
    def decode(j: Json) = j match
      case n: Json.Num if n.isIntegerLexeme => Right(BigInt(n.lexeme))
      case Json.Str(s) if s.length > MaxDigits => tooLong(s, "integer", j, "BigInt")
      case Json.Str(s) if Numbers.isValidLexeme(s) && Numbers.isIntegerLexeme(s) => Right(BigInt(s))
      case _ => mismatch("an integer", "integer", j, "type" -> "BigInt")

  /** `java.math.BigDecimal` (1.1): as `BigDecimal`. */
  object JBigD extends Leaf("java.math.BigDecimal"):
    def encode(v: Any): Json = Json.Num(decimalText(v.asInstanceOf[java.math.BigDecimal]))
    def decode(j: Json)      = decimal(j, "BigDecimal")

  /** `java.math.BigInteger` (1.1): as `BigInt`. */
  object JBigI extends Leaf("java.math.BigInteger"):
    def encode(v: Any): Json = Json.Num(v.toString)
    def decode(j: Json) = j match
      case n: Json.Num if n.isIntegerLexeme => Right(new java.math.BigInteger(n.lexeme))
      case Json.Str(s) if s.length > MaxDigits => tooLong(s, "integer", j, "BigInteger")
      case Json.Str(s) if Numbers.isValidLexeme(s) && Numbers.isIntegerLexeme(s) => Right(new java.math.BigInteger(s))
      case _ => mismatch("an integer", "integer", j, "type" -> "BigInteger")

  /** A value written as a string of its own syntax (1.1): `java.net.URI`, `java.util.Locale` (on the JVM). `parse` gives
    * the value or `null` for a string that is not one; `format` is the schema's, if JSON Schema has one.
    */
  final class Text(label: String, val format: String | Null, expected: String, token: String, show: Any => String, parse: String => Any | Null)
      extends Leaf(label):
    def encode(v: Any): Json = Json.Str(show(v))
    def decode(j: Json) = j match
      case Json.Str(s) =>
        val v = parse(s)
        if v == null then Left(new Refusal("type-mismatch", s"expected $expected, found \"$s\"", mismatchParameters(token, j))) else Right(v)
      case _ => mismatch(expected, token, j)

  val Uri = new Text("URI", "uri-reference", "a URI", "uri", _.toString, s =>
    try new java.net.URI(s)
    catch case _: java.net.URISyntaxException => null)

  object Chr extends Leaf("Char"):
    def encode(v: Any): Json = Json.Str(v.toString)
    def decode(j: Json) = j match
      case Json.Str(s) if s.length == 1 => Right(s.charAt(0))
      case _                            => mismatch("a string of one character", "character", j)

  object Uuid extends Leaf("UUID"):
    def encode(v: Any): Json = Json.Str(v.toString)
    def decode(j: Json) = j match
      case Json.Str(s) =>
        val u = parse(s)
        if u == null then mismatch("a canonical UUID", "uuid", j) else Right(u)
      case _ => mismatch("a canonical UUID", "uuid", j)

    /** The canonical form, 8-4-4-4-12 hexadecimal digits of ASCII in either case, or `null`. */
    private def parse(s: String): UUID | Null =
      if s.length != 36 then return null
      var msb = 0L
      var lsb = 0L
      var i   = 0
      while i < 36 do
        val c = s.charAt(i)
        if i == 8 || i == 13 || i == 18 || i == 23 then
          if c != '-' then return null
        else
          val h =
            if c >= '0' && c <= '9' then c - '0'
            else if c >= 'a' && c <= 'f' then c - 'a' + 10
            else if c >= 'A' && c <= 'F' then c - 'A' + 10
            else return null
          if i < 18 then msb = (msb << 4) | h else lsb = (lsb << 4) | h
        i += 1
      new UUID(msb, lsb)

  object Bytes extends Leaf("Array[Byte]"):
    def encode(v: Any): Json = Json.Str(java.util.Base64.getEncoder.encodeToString(v.asInstanceOf[Array[Byte]]))
    def decode(j: Json) = j match
      case Json.Str(s) =>
        try Right(java.util.Base64.getDecoder.decode(s))
        catch case _: IllegalArgumentException => Left(new Refusal("type-mismatch", "expected a base64 string", mismatchParameters("base64", j)))
      case _ => mismatch("a base64 string", "base64", j)

  object AnyJson extends Leaf("Json"):
    def encode(v: Any): Json = v.asInstanceOf[Json]
    def decode(j: Json)      = Right(j)

  /** A codec's value: a leaf (6.5). */
  final class Codec(val codec: JsonCodec[Any], val of: String) extends Leaf(s"codec ${codec.getClass.getSimpleName.stripSuffix("$")} for $of"):
    def encode(v: Any): Json = codec.encode(v)
    def decode(j: Json)      = codec.decode(j).left.map(reason => new Refusal("invalid-value", reason, Map("reason" -> reason)))

  /** The singleton cases of an enum, by name. */
  final class Enum(val descriptor: EnumDescriptor[Any]) extends Leaf(s"enum ${descriptor.name}"):
    private val names: Map[Any, String] = descriptor.cases.iterator.flatMap(c => c.value.map(_ -> c.name)).toMap
    val caseNames: Vector[String]       = descriptor.cases.map(_.name).toVector
    def encode(v: Any): Json            = Json.Str(names(v))
    def decode(j: Json) = j match
      case Json.Str(s) => descriptor.valueOf(s).toRight(
          new Refusal("type-mismatch", s"$s is not a case of ${descriptor.name}", mismatchParameters("case", j).updated("type", descriptor.name)))
      case _ => mismatch(s"a case of ${descriptor.name}", "case", j, "type" -> descriptor.name)

  /** What an optional value is in the model (1.1 adds the second and third). */
  enum OptKind:
    /** `Option[T]`. */
    case Scala

    /** `java.util.Optional[T]`. */
    case Java

    /** A boxed Java value (`java.lang.Integer`), `null` for none. */
    case Boxed

  /** An optional value: `null` in JSON for none. */
  final class Opt(val inner: Form, val kind: OptKind = OptKind.Scala) extends Form:
    def label: String = kind match
      case OptKind.Scala => s"Option[$inner]"
      case OptKind.Java  => s"Optional[$inner]"
      case OptKind.Boxed => s"$inner or null"

    /** The model's value for none. */
    def none: Any = kind match
      case OptKind.Scala => None
      case OptKind.Java  => java.util.Optional.empty[Any]()
      case OptKind.Boxed => null

    /** The model's value for `x`. */
    def some(x: Any): Any = kind match
      case OptKind.Scala => Some(x)
      case OptKind.Java  => java.util.Optional.of[Any](x)
      case OptKind.Boxed => x

    /** A model's value as an `Option`, whatever its kind; `null` is none. */
    def toOption(v: Any): Option[Any] = Opt.toOption(v)

  object Opt:
    def toOption(v: Any): Option[Any] = v match
      case null                     => None
      case o: Option[?]             => o
      case o: java.util.Optional[?] => if o.isPresent then Some(o.get) else None
      case x                        => Some(x)

  enum CollKind:
    case List, Vector, Seq, IndexedSeq, Iterable, Set, Array

  /** A plain collection of this kind from decoded elements, in the document's order (9.5). A set's are distinct
    * ([[ValueIndex.repeated]]); `values` says whether they are values rather than objects.
    */
  def build(kind: CollKind, elements: Vector[Any], values: Boolean): Any = kind match
    case CollKind.List => elements.toList
    case CollKind.Set  => OrderedSet.of(elements, values)
    case _             => elements

  /** A plain collection (`var tags: Seq[String]`); since 1.1 also an array other than bytes, which `newArray` creates
    * without `java.lang.reflect` (Reflection's `ClassDescriptor.newArray` for a described element class).
    */
  final class Coll(val kind: CollKind, val element: Form, newArray: (Int => Array[?]) | Null = null) extends Form:
    def label: String = s"$kind[$element]"

    /** A value of this collection from decoded elements, in the document's order (9.5). */
    def build(elements: Vector[Any]): Any =
      if kind != CollKind.Array then Form.build(kind, elements, element.isInstanceOf[Leaf])
      else
        val a = newArray.nn(elements.size)
        var i = 0
        while i < elements.size do
          scala.runtime.ScalaRunTime.array_update(a, i, elements(i))
          i += 1
        a

    /** The elements of a model's value, an array included; `null` for a value that is neither. */
    def iterable(v: Any): Iterable[Any] | Null = v match
      case it: Iterable[?] => it.asInstanceOf[Iterable[Any]]
      case a: Array[?]     => scala.collection.mutable.ArraySeq.make(a).asInstanceOf[Iterable[Any]]
      case _               => null

  /** A plain map whose keys have a string form. */
  final class MapF(val key: Leaf, val value: Form) extends Form:
    def label: String = s"Map[$key, $value]"

  /** A reference of an integration (8.4, XR-O4): `declared` is the reference type (`Ref[Customer]`), `target` the
    * position of what it points at. Written as `null`, `{"id": …}` or the loaded target; read through the resolver.
    */
  final class Ref(val adapter: ReferenceAdapter[Any], val declared: Type, val target: Obj) extends Form:
    def label: String = declared.show

    /** The identity a reference is written and read with: the target's, the declared type's at a polymorphic position
      * (6.8, rule 6). A `BindingException` for a target without one, at first use (6.10).
      */
    def identity: BoundPropertyImpl =
      val id = if target.polymorphic then target.identity else target.onlyBinding.identityImpl
      if id == null then throw BindingException(s"${declared.show}: a reference is written and read as its target's identity, and ${target.declared.show} has none (8.4, 6.8)")
      id

    /** The identity's own form, without an `Option` around it. */
    def identityLeaf: Leaf = identity.valueForm match
      case o: Opt =>
        o.inner match
          case l: Leaf => l
          case other   => throw BindingException(s"${declared.show}: the target's identity has the form ${other.label} (6.8)")
      case l: Leaf => l
      case other   => throw BindingException(s"${declared.show}: the target's identity has the form ${other.label} (6.8)")

    def check(): Unit =
      target.check()
      val _ = identityLeaf

    /** The identity of `reference`, `null` for an empty one or `null` itself. */
    def idOf(reference: Any): Any =
      if reference == null then null
      else
        adapter.id(reference) match
          case Some(x) => Bindings.identityValue(x)
          case None    => null

    /** Whether a view node below the reference continues through it to the target (8.4). */
    def expands(node: ViewNode): Boolean = node.names(adapter.targetMember)

  /** The string form of a map's key (6.4): strings, enums, UUIDs, integers. */
  def keyText(k: Any, form: Leaf): String = form.encode(k) match
    case Json.Str(s) => s
    case n: Json.Num => n.lexeme
    case other       => other.render

  def isKeyForm(f: Form): Boolean = f match
    case Str | Uuid | I8 | I16 | I32 | I64 | I64AsString | BigI | Chr => true
    case _: Enum | _: Text                                              => true
    case _                                                              => false

  /** A described class, possibly a polymorphic position (6.7). The candidates and their bindings are found on first
    * use, so that recursive models need no cycle handling while forms are built; `check()` finds the startup errors of
    * such a position (6.10) and is what `preload` calls.
    */
  final class Obj(val declared: Type, bindings: Bindings) extends Form:
    val declaredClass: ClassDescriptor[Any] =
      Reflection.registry.bySymbol(declared.classSymbol.get).get.asInstanceOf[ClassDescriptor[Any]]
    def label: String = declared.show

    /** The concrete described classes this position admits: the declared class if it is concrete, and its subtypes
      * (sealedChildren to the leaves for a sealed hierarchy, registry.subtypesOf for an open one), without a subtype
      * that has type parameters of its own: the declared type does not fix them, so it has no form here (6.7, F-RS7-1).
      */
    def candidates: Vector[ClassDescriptor[?]] = once(0)(computeCandidates)

    // No lazy val in the library (the scan forbids LazyVals, CLAUDE.md): what is found on first use is kept in a
    // ConcurrentHashMap. Two threads may compute a value twice; both results are equal, and one is kept.
    private val memo = new java.util.concurrent.ConcurrentHashMap[Integer, AnyRef]()
    private def once[T <: AnyRef](k: Int)(compute: => T): T =
      val c = memo.get(k)
      if c != null then c.asInstanceOf[T]
      else
        val v     = compute
        val prior = memo.putIfAbsent(k, v)
        if prior != null then prior.asInstanceOf[T] else v

    /** The concrete described classes of the hierarchy, the generic subtypes of 6.7 included. */
    private def concrete: Vector[ClassDescriptor[?]] = once(4)(computeConcrete)

    private def computeConcrete: Vector[ClassDescriptor[?]] =
      val subtypes =
        if declaredClass.modifiers.isSealed then Bindings.sealedDescendants(declaredClass)
        else Reflection.registry.subtypesOf(using new TypeToken[Any](Type.Class(declaredClass.id))).toVector
      (Vector(declaredClass) ++ subtypes).filter(Bindings.isConcrete).distinctBy(_.id)

    private def computeCandidates: Vector[ClassDescriptor[?]] = concrete.filterNot(generic)

    /** A subtype with type parameters of its own, which a position of the declared type does not fix (6.7): no
      * candidate. The declared class itself is one where it is generic, since the declared type gives its arguments.
      */
    private def generic(d: ClassDescriptor[?]): Boolean = d.id != declaredClass.id && d.typeParameters.nonEmpty

    /** The generic subtypes left out, by their type names: only to say why a document's type key names none. */
    private def genericByName: Map[String, ClassDescriptor[?]] =
      once(5)(concrete.filter(generic).map(d => d.annotation[JsonTypeName].map(_.name).getOrElse(d.name) -> d).toMap)

    private def genericReason(d: ClassDescriptor[?]): String =
      s"${d.name} has type parameters of its own, which a position of ${declared.show} does not fix; it is no candidate there"

    /** Why an object is not admitted here, where a rule of 6.7 says why: its class is a subtype with type parameters
      * of its own. `null` otherwise, and for an object of a candidate.
      */
    def notAdmitted(o: AnyRef): String | Null =
      Reflection.ofInstance(o) match
        case Some(d) if generic(d) && declaredClass.isInstance(o) => genericReason(d) + " (6.7)"
        case _                                                    => null

    /** Why a type key names no candidate, without the section: a generic subtype's reason, else "no subtype". */
    def unknownSubtype(name: String): String =
      genericByName.get(name) match
        case Some(d) => genericReason(d)
        case None    => s"$name is no subtype of ${declaredClass.name}"

    def polymorphic: Boolean = candidates.size > 1

    private def declaredBinding: BindingImpl = once(1)(bindings.binding(declared))

    /** The declared class's binding where the declared class is concrete, otherwise `null`: what an unknown or missing
      * type key is read as under `UnknownType.Declared` (6.7).
      */
    def concreteDeclaredBinding: BindingImpl | Null =
      if Bindings.isConcrete(declaredClass) then declaredBinding else null

    private def bindingOfCandidate(d: ClassDescriptor[?]): BindingImpl =
      if d.id == declaredClass.id then declaredBinding else bindings.bindingOf(d)

    /** The checks of 6.10 for this position; the candidates' bindings by their type names. */
    private def byName: Map[String, BindingImpl] = once(2)(computeByName)

    private def computeByName: Map[String, BindingImpl] =
      if candidates.isEmpty then throw BindingException(s"${declared.show}: a position of this type has no concrete described class (6.7)")
      val bs = candidates.map(bindingOfCandidate)
      bs.groupBy(_.typeName).foreach { (n, same) =>
        if same.size > 1 then
          throw BindingException(s"${declared.show}: the type name \"$n\" is used by ${same.map(_.descriptor.name).sorted.mkString(" and ")} (6.7)")
      }
      if polymorphic then
        // 6.8, rule 6: an identity declared below the declared type cannot match an element before its class is known.
        val declaredId = identity
        bs.foreach { b =>
          b.identityImpl match
            case p: BoundPropertyImpl if declaredId == null || declaredId.memberName != p.memberName =>
              throw BindingException(
                s"${declared.show}: ${b.descriptor.name} declares the identity ${p.memberName}, which ${declared.show} does not; at a polymorphic position the identity must be the declared type's (6.8, rule 6)"
              )
            case _ => ()
        }
      bs.map(b => b.typeName -> b).toMap

    def check(): Unit =
      val _ = byName

    private val byClass = new java.util.concurrent.ConcurrentHashMap[Class[?], BindingImpl]()

    /** The binding for an object at this position: its run-time class decides (8.1); `null` if it is not described or
      * not a candidate.
      */
    def bindingFor(o: AnyRef): BindingImpl | Null =
      val cls = o.getClass
      if (cls eq declaredClass.runtimeClass) && Bindings.isConcrete(declaredClass) then declaredBinding
      else
        val cached = byClass.get(cls)
        if cached != null then cached
        else
          check()
          Reflection.ofInstance(o) match
            case Some(d) if candidates.exists(_.id == d.id) =>
              val b = bindingOfCandidate(d)
              byClass.putIfAbsent(cls, b)
              b
            case _ => null

    /** The identity the declared class gives its hierarchy, if any. */
    def identity: BoundPropertyImpl | Null = declaredBinding.identityImpl

    def bindingNamed(typeName: String): Option[BindingImpl] = byName.get(typeName)

    /** The one class a position that is not polymorphic admits. */
    def onlyBinding: BindingImpl = once(3)(candidateBindings.head)
    def candidateBindings: Vector[BindingImpl] =
      check()
      candidates.map(bindingOfCandidate)
