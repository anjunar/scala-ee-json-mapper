package com.anjunar.scalaee.json.mapper

import java.util.UUID

import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.reflection.{ClassDescriptor, ClassKind, EnumDescriptor, ObjectDescriptor, Reflection, Type, TypeToken}

/** The JSON form of a value (6.4), decided once per logical type. */
sealed trait Form

object Form:
  /** A value with a fixed JSON form: strings, numbers, booleans, UUIDs, `Json`. */
  sealed abstract class Leaf(val label: String) extends Form:
    def encode(v: Any): Json
    /** `Left(code, message)` or the value. */
    def decode(j: Json): Either[(String, String), Any]
    override def toString: String = label

  private def found(j: Json): String = j match
    case Json.Null    => "null"
    case _: Json.Bool => "a boolean"
    case _: Json.Num  => "a number"
    case _: Json.Str  => "a string"
    case _: Json.Arr  => "an array"
    case _: Json.Obj  => "an object"

  private def mismatch(expected: String, j: Json) = Left(("type-mismatch", s"expected $expected, found ${found(j)}"))

  object Str extends Leaf("string"):
    def encode(v: Any): Json = Json.Str(v.asInstanceOf[String])
    def decode(j: Json) = j match
      case Json.Str(s) => Right(s)
      case _           => mismatch("a string", j)

  object Bool extends Leaf("boolean"):
    def encode(v: Any): Json = Json.Bool(v.asInstanceOf[Boolean])
    def decode(j: Json) = j match
      case Json.Bool(b) => Right(b)
      case _            => mismatch("a boolean", j)

  /** Byte, Short, Int, Long: an integer lexeme in range; `Long` also from a string of digits. */
  final class Integral(label: String, min: Long, max: Long, fromString: Boolean, box: Long => Any) extends Leaf(label):
    def encode(v: Any): Json = Json.Num(v.toString)
    def decode(j: Json) = j match
      case n: Json.Num => integer(n.lexeme, j)
      case Json.Str(s) if fromString && s.nonEmpty && s.forall(c => c.isDigit || c == '-') => integer(s, j)
      case _ => mismatch(s"an integer ($label)", j)
    private def integer(lexeme: String, j: Json): Either[(String, String), Any] =
      if !Numbers.isIntegerLexeme(lexeme) then Left(("type-mismatch", s"expected an integer ($label), found $lexeme"))
      else
        try
          val v = java.lang.Long.parseLong(lexeme)
          if v < min || v > max then Left(("type-mismatch", s"$lexeme is out of the range of $label"))
          else Right(box(v))
        catch case _: NumberFormatException => Left(("type-mismatch", s"$lexeme is out of the range of $label"))

  val I8  = new Integral("Byte", Byte.MinValue, Byte.MaxValue, false, _.toByte)
  val I16 = new Integral("Short", Short.MinValue, Short.MaxValue, false, _.toShort)
  val I32 = new Integral("Int", Int.MinValue, Int.MaxValue, false, _.toInt)
  val I64 = new Integral("Long", Long.MinValue, Long.MaxValue, true, identity)

  object F64 extends Leaf("Double"):
    def encode(v: Any): Json = Json.Num(Numbers.formatDouble(v.asInstanceOf[Double]))
    def decode(j: Json) = j match
      case n: Json.Num => Right(java.lang.Double.parseDouble(n.lexeme))
      case _           => mismatch("a number", j)

  object F32 extends Leaf("Float"):
    def encode(v: Any): Json = Json.Num(Numbers.formatFloat(v.asInstanceOf[Float]))
    def decode(j: Json) = j match
      case n: Json.Num => Right(java.lang.Float.parseFloat(n.lexeme))
      case _           => mismatch("a number", j)

  object BigD extends Leaf("BigDecimal"):
    def encode(v: Any): Json = Json.Num(v.asInstanceOf[BigDecimal].bigDecimal.toPlainString)
    def decode(j: Json) = j match
      case n: Json.Num => Right(BigDecimal(n.lexeme))
      case Json.Str(s) => try Right(BigDecimal(s)) catch case _: NumberFormatException => mismatch("a decimal number", j)
      case _           => mismatch("a number", j)

  object BigI extends Leaf("BigInt"):
    def encode(v: Any): Json = Json.Num(v.toString)
    def decode(j: Json) = j match
      case n: Json.Num if Numbers.isIntegerLexeme(n.lexeme) => Right(BigInt(n.lexeme))
      case Json.Str(s) if s.nonEmpty && s.forall(c => c.isDigit || c == '-') => Right(BigInt(s))
      case _ => mismatch("an integer", j)

  object Chr extends Leaf("Char"):
    def encode(v: Any): Json = Json.Str(v.toString)
    def decode(j: Json) = j match
      case Json.Str(s) if s.length == 1 => Right(s.charAt(0))
      case _                            => mismatch("a string of one character", j)

  object Uuid extends Leaf("UUID"):
    def encode(v: Any): Json = Json.Str(v.toString)
    def decode(j: Json) = j match
      case Json.Str(s) if canonical(s) => Right(UUID.fromString(s))
      case _                           => mismatch("a canonical UUID", j)
    private def canonical(s: String): Boolean =
      s.length == 36 && s.indices.forall { i =>
        val c = s.charAt(i)
        if i == 8 || i == 13 || i == 18 || i == 23 then c == '-' else Character.digit(c, 16) >= 0
      }

  object AnyJson extends Leaf("Json"):
    def encode(v: Any): Json = v.asInstanceOf[Json]
    def decode(j: Json) = Right(j)

  /** The singleton cases of an enum, by name. */
  final class Enum(val descriptor: EnumDescriptor[Any]) extends Form:
    private val names: Map[Any, String] = descriptor.cases.iterator.flatMap(c => c.value.map(_ -> c.name)).toMap
    def encode(v: Any): Json            = Json.Str(names(v))
    def decode(j: Json): Either[(String, String), Any] = j match
      case Json.Str(s) => descriptor.valueOf(s).toRight(("type-mismatch", s"$s is not a case of ${descriptor.name}"))
      case _           => Left(("type-mismatch", s"expected a case of ${descriptor.name}"))
    override def toString: String = s"enum ${descriptor.name}"

  final class Opt(val inner: Form) extends Form:
    override def toString: String = s"Option[$inner]"

  enum CollKind:
    case List, Vector, Seq, IndexedSeq, Set
    def build(elements: Vector[Any]): Any = this match
      case List                    => elements.toList
      case Vector | Seq | IndexedSeq => elements
      case Set                     => elements.toSet

  /** A plain collection (`var tags: Seq[String]`). */
  final class Coll(val kind: CollKind, val element: Form) extends Form:
    override def toString: String = s"$kind[$element]"

  /** A plain map with keys that have a string form. */
  final class MapF(val key: Form, val value: Form) extends Form:
    override def toString: String = s"Map[$key, $value]"

  /** A described class, possibly a polymorphic position (6.7). Its bindings are looked up lazily, so that recursive
    * models (a user whose posts have authors) need no cycle handling when forms are built.
    */
  final class Obj(val declared: Type, mapper: Bindings) extends Form:
    val declaredClass: ClassDescriptor[Any] =
      Reflection.registry.bySymbol(declared.classSymbol.get).get.asInstanceOf[ClassDescriptor[Any]]

    /** The concrete described classes this position admits: the declared class if it is concrete, and its subtypes
      * (sealedChildren to the leaves for a sealed hierarchy, registry.subtypesOf for an open one).
      */
    lazy val candidates: Vector[ClassDescriptor[?]] =
      val subtypes =
        if declaredClass.modifiers.isSealed then Bindings.sealedDescendants(declaredClass)
        else Reflection.registry.subtypesOf(using new TypeToken[Any](Type.Class(declaredClass.id))).toVector
      (Vector(declaredClass) ++ subtypes).filter(Bindings.isConcrete).distinctBy(_.id)

    lazy val polymorphic: Boolean = candidates.size > 1

    private lazy val declaredBinding: Binding = mapper.binding(declared)
    private def bindingOfCandidate(d: ClassDescriptor[?]): Binding =
      if d.id == declaredClass.id then declaredBinding else mapper.bindingOf(d)
    private lazy val byName: Map[String, Binding] = candidates.map(bindingOfCandidate).map(b => b.typeName -> b).toMap
    private val byClass = new java.util.concurrent.ConcurrentHashMap[Class[?], Binding]()

    /** The binding for an object at this position: its run-time class decides (8.1). `null` if it is not described. */
    def bindingFor(o: AnyRef): Binding | Null =
      val cls = o.getClass
      if cls eq declaredClass.runtimeClass then declaredBinding
      else
        val cached = byClass.get(cls)
        if cached != null then cached
        else
          Reflection.ofInstance(o) match
            case None => null
            case Some(d) =>
              val b = bindingOfCandidate(d)
              byClass.putIfAbsent(cls, b)
              b

    /** The identity the declared class gives its hierarchy, if any. */
    lazy val identity: BoundProperty | Null =
      try mapper.binding(declared).identity
      catch case _: BindingException => null

    def bindingNamed(typeName: String): Option[Binding] = byName.get(typeName)
    /** The one class of a position that is not polymorphic. */
    def onlyBinding: Binding =
      if candidates.isEmpty then throw BindingException(s"${declared.show}: no concrete described class")
      bindingOfCandidate(candidates.head)
    override def toString: String                         = declared.show

  def objectKind(d: ClassDescriptor[?]): Boolean = d.kind == ClassKind.Object
