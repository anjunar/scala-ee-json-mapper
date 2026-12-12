package com.anjunar.scalaee.json

/** A JSON value (docs/ARCHITECTURE.md 5.1): an immutable tree of six cases.
  *
  *   - A number is its lexeme ([[Json.Num]]). The tree does not decide whether `10` is an `Int` or a `BigDecimal`; the
  *     reader of the tree does. Two numbers are equal when they denote the same decimal number.
  *   - An object keeps its fields in document order ([[Json.Obj]]) and is equal to an object with the same fields in
  *     another order.
  *   - Every value is immutable and can be shared between threads and kept, for example as a baseline.
  *
  * `Json.parse` reads RFC 8259 text strictly, with the limits of [[Limits]]; `render` writes it, compact or indented.
  */
sealed trait Json

object Json:

  /** `null`. */
  case object Null extends Json

  /** `true` or `false`; [[Json.True]] and [[Json.False]] are the shared instances. */
  final case class Bool(value: Boolean) extends Json

  /** A string. Its value is any `String` without a lone surrogate: the writer refuses a lone surrogate, since it has no
    * form in UTF-8 and the reader would refuse it.
    */
  final case class Str(value: String) extends Json

  /** An array. */
  final case class Arr(elements: Vector[Json]) extends Json

  object Arr:
    val empty: Arr                 = Arr(Vector.empty)
    def of(elements: Json*): Arr   = Arr(elements.toVector)

  /** A number as written, in RFC 8259's grammar (`-?(0|[1-9][0-9]*)(\.[0-9]+)?([eE][+-]?[0-9]+)?`).
    *
    * Equality is by decimal value: `1`, `1.0`, `1.00` and `10e-1` are equal, `-0` equals `0`; `hashCode` agrees. The
    * lexeme is kept as written, so `9007199254740993` and `0.10` survive a round trip unchanged on every platform.
    */
  final class Num private (val lexeme: String) extends Json:
    override def equals(other: Any): Boolean = other match
      case n: Num => (n.lexeme == lexeme) || Numbers.sameDecimal(lexeme, n.lexeme)
      case _      => false
    override def hashCode: Int    = Numbers.decimalHash(lexeme)
    override def toString: String = s"Num($lexeme)"

    /** Whether the lexeme has neither a fraction nor an exponent (`10`, not `10.0` or `1e1`). */
    def isIntegerLexeme: Boolean = Numbers.isIntegerLexeme(lexeme)

    /** The nearest `Double`; beyond its range, an infinity. */
    def toDouble: Double = java.lang.Double.parseDouble(lexeme)

    /** The exact decimal value. A `NumberFormatException` for an exponent beyond the range of `Int`, which
      * `java.math.BigDecimal` cannot represent.
      */
    def toBigDecimal: BigDecimal = new BigDecimal(new java.math.BigDecimal(lexeme), java.math.MathContext.UNLIMITED)

  object Num:
    /** The number written as `lexeme`; an `IllegalArgumentException` if it is not in RFC 8259's grammar. */
    def apply(lexeme: String): Num =
      if !Numbers.isValidLexeme(lexeme) then throw IllegalArgumentException(s"not a JSON number: \"$lexeme\"")
      new Num(lexeme)
    def apply(value: Int): Num  = new Num(value.toString)
    def apply(value: Long): Num = new Num(value.toString)

    /** The shortest decimal that reads back as `value`, the same text on every platform ([[Numbers.formatDouble]]);
      * an `IllegalArgumentException` for `NaN` and the infinities.
      */
    def apply(value: Double): Num = new Num(Numbers.formatDouble(value))

    /** As for `Double`, with the shortest decimal that reads back as the `Float` ([[Numbers.formatFloat]]). */
    def apply(value: Float): Num        = new Num(Numbers.formatFloat(value))
    def apply(value: BigInt): Num       = new Num(value.toString)
    def apply(value: BigDecimal): Num   = new Num(value.bigDecimal.toString)
    def unapply(n: Num): Some[String]   = Some(n.lexeme)

    /** For the reader and the seam, which produce valid lexemes only. */
    private[json] def unchecked(lexeme: String): Num = new Num(lexeme)

  /** An object: its fields in document order.
    *
    * `get` answers in constant time: an object of more than eight fields builds an index when it is created (small
    * objects are searched); names that a sender chose so that their hash codes fall together are found in logarithmic
    * time. Where a name occurs more than once (only if the reader was told to accept duplicate keys,
    * [[Limits.rejectDuplicateKeys]], or the object was built so), `get` answers the last occurrence, as JavaScript's
    * `JSON.parse` does.
    *
    * Two objects are equal when their fields are the same pairs of name and value, whatever their order.
    */
  final class Obj private[json] (val fields: Vector[(String, Json)], namesChecked: Boolean) extends Json:
    // An open-addressing table of field positions plus one (0 is empty), built eagerly so that the object stays
    // immutable and safely shared without a lazy val or a lock; null for small objects. Where the names' hash codes
    // fall together, which a sender can arrange, the positions in the order of the names instead (`Obj.sorted`).
    private val table: Array[Int] = if fields.size > Obj.linearLimit then Obj.index(fields) else null

    /** An object of these fields, in this order. */
    def this(fields: Vector[(String, Json)]) = this(fields, false)

    /** Whether every name occurs once. Known without a search for an object the reader built while it rejected
      * duplicate keys ([[Limits.rejectDuplicateKeys]], the default) or that `JsJson.fromJs` built; searched otherwise.
      */
    def distinctNames: Boolean =
      if namesChecked || fields.size < 2 then true
      else if table != null then (if Obj.isSorted(table) then table.length - 1 else table.count(_ != 0)) == fields.size
      else
        var i = 1
        while i < fields.size do
          val name = fields(i)._1
          var j    = 0
          while j < i do
            if fields(j)._1 == name then return false
            j += 1
          i += 1
        true

    /** The value of the field `name`, its last occurrence if there are several. */
    def get(name: String): Option[Json] =
      val i = indexOf(name)
      if i < 0 then None else Some(fields(i)._2)

    /** The value of the field `name`; a `NoSuchElementException` if there is none. */
    def apply(name: String): Json =
      val i = indexOf(name)
      if i < 0 then throw java.util.NoSuchElementException(s"no field \"$name\"") else fields(i)._2

    def contains(name: String): Boolean = indexOf(name) >= 0
    def keys: Iterator[String]          = fields.iterator.map(_._1)
    def size: Int                       = fields.size
    def isEmpty: Boolean                = fields.isEmpty

    /** Whether the field at `i` is the last one of its name, which `get` answers. */
    private[json] def isLast(i: Int): Boolean = namesChecked || indexOf(fields(i)._1) == i

    private def indexOf(name: String): Int =
      if table == null then
        var i = fields.size - 1
        while i >= 0 do
          if fields(i)._1 == name then return i
          i -= 1
        -1
      else if Obj.isSorted(table) then
        var low  = 1
        var high = table.length - 1
        while low <= high do
          val mid = (low + high) >>> 1
          val c   = fields(table(mid))._1.compareTo(name)
          if c == 0 then return table(mid)
          if c < 0 then low = mid + 1 else high = mid - 1
        -1
      else
        val mask = table.length - 1
        var slot = Obj.spread(name.hashCode) & mask
        while true do
          val entry = table(slot)
          if entry == 0 then return -1
          if fields(entry - 1)._1 == name then return entry - 1
          slot = (slot + 1) & mask
        -1

    override def equals(other: Any): Boolean = other match
      case o: Obj => (o eq this) || (o.fields.size == fields.size && sameFields(o))
      case _      => false

    private def sameFields(o: Obj): Boolean =
      if distinctNames && o.distinctNames then fields.forall((k, v) => o.get(k).contains(v))
      else
        // Duplicate names: the same pairs, counted (rare; quadratic).
        fields.forall { f =>
          fields.count(g => g._1 == f._1 && g._2 == f._2) == o.fields.count(g => g._1 == f._1 && g._2 == f._2)
        }


    override def hashCode: Int =
      var h = 0
      for (k, v) <- fields do h += k.hashCode * 31 + v.hashCode
      h

    override def toString: String = fields.map((k, v) => s"$k -> $v").mkString("Obj(", ", ", ")")

  object Obj:
    val empty: Obj                                    = new Obj(Vector.empty)
    def apply(fields: (String, Json)*): Obj           = new Obj(fields.toVector)
    def unapply(o: Obj): Some[Vector[(String, Json)]] = Some(o.fields)

    private[json] val linearLimit = 8

    private[json] def spread(h: Int): Int = h ^ (h >>> 16)

    /** The probes a name may take on average before the table is given up. Names not made for it take about a half,
      * since the table is at most half full.
      */
    private val probesPerName = 8

    private def index(fields: Vector[(String, Json)]): Array[Int] =
      var capacity = 16
      while capacity < fields.size * 2 do capacity *= 2
      val table  = new Array[Int](capacity)
      val mask   = capacity - 1
      val budget = fields.size.toLong * probesPerName
      var probes = 0L
      var i      = 0
      while i < fields.size do
        val name = fields(i)._1
        var slot = spread(name.hashCode) & mask
        // A later occurrence of a name replaces the earlier one: the last wins.
        while table(slot) != 0 && fields(table(slot) - 1)._1 != name do
          slot = (slot + 1) & mask
          probes += 1
        if probes > budget then return sorted(fields)
        table(slot) = i + 1
        i += 1
      table

    /** The index for names whose hash codes fall together: -1, which no table holds, then the last position of each
      * name, in the order of the names. It costs n log n comparisons whatever the names are. The table costs n²/2 for
      * names of one hash code, and a sender can write as many of those as it likes (docs/ARCHITECTURE.md 5.1).
      */
    private def sorted(fields: Vector[(String, Json)]): Array[Int] =
      val order = new Array[Integer](fields.size)
      var i     = 0
      while i < order.length do
        order(i) = i
        i += 1
      java.util.Arrays.sort[Integer](order, (a: Integer, b: Integer) => fields(a)._1.compareTo(fields(b)._1))
      // The sort is stable: the occurrences of one name stand in document order, and the last is kept.
      val out = new Array[Int](order.length + 1)
      out(0) = -1
      var n = 0
      i = 0
      while i < order.length do
        if i + 1 == order.length || fields(order(i))._1 != fields(order(i + 1))._1 then
          n += 1
          out(n) = order(i)
        i += 1
      if n + 1 == out.length then out else java.util.Arrays.copyOf(out, n + 1)

    private def isSorted(table: Array[Int]): Boolean = table(0) == -1

  /** The shared `true`. */
  val True: Bool = Bool(true)

  /** The shared `false`. */
  val False: Bool = Bool(false)

  /** Reads `text` as one JSON value: RFC 8259, strictly, with `limits` (5.2). A [[JsonSyntaxException]] with line and
    * column for the first error; the reader does not recover.
    */
  def parse(text: String, limits: Limits = Limits.default): Json = JsonReader.parse(text, limits)

  extension (json: Json)
    /** The compact text: no white space. The same tree gives the same text on every platform. */
    def render: String = JsonWriter.render(json, 0)

    /** The text indented by `indent` spaces per level (`0` is compact). */
    def render(indent: Int): String = JsonWriter.render(json, indent)

    /** Appends the text to `out`, indented by `indent` spaces per level (`0` is compact). */
    def renderTo(out: java.lang.StringBuilder, indent: Int = 0): Unit = JsonWriter.write(out, json, indent)
