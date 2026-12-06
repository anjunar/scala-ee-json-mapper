package com.anjunar.scalaee.json

/** The JSON tree of docs/ARCHITECTURE.md 5.1 (J0): immutable, six cases. A number is its lexeme; an object keeps the
  * order of its fields and compares without it.
  */
sealed trait Json

object Json:
  case object Null extends Json

  final case class Bool(value: Boolean) extends Json

  /** A number as written, in RFC 8259's grammar. Two numbers are equal when their lexemes denote the same decimal number. */
  final class Num(val lexeme: String) extends Json:
    private lazy val decimal: java.math.BigDecimal = new java.math.BigDecimal(lexeme)
    override def equals(other: Any): Boolean = other match
      case n: Num => (n.lexeme == lexeme) || n.decimal.compareTo(decimal) == 0
      case _      => false
    override def hashCode: Int =
      val d = decimal
      if d.signum == 0 then 0 else d.stripTrailingZeros.hashCode
    override def toString: String = s"Num($lexeme)"

  object Num:
    def apply(lexeme: String): Num   = new Num(lexeme)
    def apply(value: Int): Num       = new Num(value.toString)
    def apply(value: Long): Num      = new Num(value.toString)
    def unapply(n: Num): Some[String] = Some(n.lexeme)

  final case class Str(value: String) extends Json

  final case class Arr(elements: Vector[Json]) extends Json

  /** An object: its fields in document order. Equal to another object with the same fields and equal values, whatever
    * the order; lookups by name use an index built on first use.
    */
  final class Obj(val fields: Vector[(String, Json)]) extends Json:
    private lazy val index: Map[String, Json] = fields.toMap
    def get(name: String): Option[Json]   = if fields.size <= 8 then linear(name) else index.get(name)
    private def linear(name: String): Option[Json] =
      var i = 0
      while i < fields.size do
        val f = fields(i)
        if f._1 == name then return Some(f._2)
        i += 1
      None
    def keys: Iterator[String]            = fields.iterator.map(_._1)
    def contains(name: String): Boolean   = get(name).isDefined
    def isEmpty: Boolean                  = fields.isEmpty
    override def equals(other: Any): Boolean = other match
      case o: Obj => o.fields.size == fields.size && fields.forall((k, v) => o.get(k).contains(v))
      case _      => false
    override def hashCode: Int  = fields.iterator.map((k, v) => k.hashCode ^ v.hashCode).sum
    override def toString: String = fields.map((k, v) => s"$k -> $v").mkString("Obj(", ", ", ")")

  object Obj:
    val empty: Obj                                = new Obj(Vector.empty)
    def apply(fields: (String, Json)*): Obj       = new Obj(fields.toVector)
    def unapply(o: Obj): Some[Vector[(String, Json)]] = Some(o.fields)

  /** RFC 8259, strictly, with the limits of 5.2; a [[JsonSyntaxException]] with line and column. */
  def parse(text: String, limits: Limits = Limits.default): Json = JsonReader.parse(text, limits)

  extension (json: Json)
    def render: String              = JsonWriter.render(json, indent = 0)
    def render(indent: Int): String = JsonWriter.render(json, indent)

/** The reader's limits (5.2). */
final case class Limits(maxDepth: Int = 256, maxNumberLength: Int = 512, rejectDuplicateKeys: Boolean = true)
object Limits:
  val default: Limits = Limits()

/** A syntax error or an exceeded limit, with its position (1-based). */
final class JsonSyntaxException(val reason: String, val line: Int, val column: Int)
    extends RuntimeException(s"$reason at line $line, column $column")
