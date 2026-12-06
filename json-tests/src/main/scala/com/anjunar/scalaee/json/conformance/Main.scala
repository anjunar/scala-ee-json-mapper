package com.anjunar.scalaee.json.conformance

import com.anjunar.scalaee.json.{Json, JsonSyntaxException, Limits, Numbers}

/** The JSON layer's conformance program (docs/ARCHITECTURE.md 21.2, J1; 21.3). One section per scenario, `=== <name>`
  * and its log; `conformanceCheck` compares each section with `json-tests/golden/<name>.log` on HotSpot, in a native image
  * and on Node.js after `fastLinkJS` and `fullLinkJS`. The log is ASCII (everything else as `\uXXXX`), so that no
  * platform's console encoding enters it. A line with `FAIL` is an expectation that was not met.
  */
object Main:

  def main(args: Array[String]): Unit =
    accepted()
    rejected()
    errorPositions()
    indented()
    writer()
    limits()
    numbers()
    equality()
    doubles()
    floats()
    roundTrips()

  // -------------------------------------------------------------------------------------------------------------------
  // Helpers

  private def section(name: String): Unit = println(s"=== $name")

  /** The log's form of a string: printable ASCII as it is, everything else as `\uXXXX`. */
  private def ascii(s: String): String =
    val b = new java.lang.StringBuilder
    var i = 0
    while i < s.length do
      val c = s.charAt(i)
      if c >= ' ' && c < 0x7f then b.append(c)
      else b.append("\\u").append(hex4(c))
      i += 1
    b.toString

  private def hex4(c: Char): String = Integer.toHexString(c | 0x10000).substring(1)

  private def error(e: JsonSyntaxException): String = s"${e.reason} at ${e.line}:${e.column}"

  private def attempt(body: => String): String =
    try body
    catch
      case e: JsonSyntaxException      => s"JsonSyntaxException: ${error(e)}"
      case _: NumberFormatException    => "NumberFormatException"
      case e: IllegalArgumentException => s"IllegalArgumentException: ${ascii(e.getMessage)}"

  /** FNV-1a over the UTF-16 code units of every string given: one number that changes when any text changes. */
  private final class Checksum:
    private var h = 0x811c9dc5
    def add(s: String): Unit =
      var i = 0
      while i < s.length do
        h = (h ^ s.charAt(i)) * 0x01000193
        i += 1
      h = (h ^ 0x0a) * 0x01000193
    def value: String = Integer.toHexString(h)

  /** SplitMix64: the same sequence on every platform. */
  private final class Random(seed: Long):
    private var state = seed
    def nextLong(): Long =
      state += 0x9e3779b97f4a7c15L
      var z = state
      z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L
      z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL
      z ^ (z >>> 31)
    def nextInt(bound: Int): Int = java.lang.Long.remainderUnsigned(nextLong(), bound.toLong).toInt

  // -------------------------------------------------------------------------------------------------------------------
  // Scenarios

  private def accepted(): Unit =
    section("accepted")
    for (name, text) <- Corpus.accepted do
      try
        val json = Json.parse(text)
        val out  = json.render
        val again = Json.parse(out)
        val stable = if again == json && again.render == out then "" else "  FAIL: not stable"
        println(s"$name: ${ascii(out)}$stable")
      catch case e: JsonSyntaxException => println(s"$name: FAIL ${error(e)}")

  private def rejected(): Unit =
    section("rejected")
    for (name, text) <- Corpus.rejected do
      try
        val json = Json.parse(text)
        println(s"$name: FAIL accepted as ${ascii(json.render)}")
      catch case e: JsonSyntaxException => println(s"$name: ${error(e)} (offset ${e.offset})")

  private def errorPositions(): Unit =
    section("error-positions")
    val texts = Seq(
      "lines"         -> "[\n  1,\n  2,\n  x\n]",
      "crlf"          -> "[\r\n  1,\r\n  ?\r\n]",
      "after-pair"    -> "\"𝄞\" x",
      "in-escape"     -> "[\"abc\\q\"]",
      "deep-in-key"   -> "{\"a\":{\"b\\u00zz\":1}}",
      "number-start"  -> "[1, 2, 0123]",
      "end-of-input"  -> "{\"a\":[1,2,{\"b\":"
    )
    for (name, text) <- texts do
      try
        Json.parse(text)
        println(s"$name: FAIL accepted")
      catch case e: JsonSyntaxException => println(s"$name: ${error(e)} (offset ${e.offset}); message: ${ascii(e.getMessage)}")

  private def indented(): Unit =
    section("indented")
    val doc = Json.parse("{\"a\":1,\"b\":[true,{\"c\":null,\"d\":[]},\"x\"],\"e\":{},\"f\":[[1,2],[]]}")
    for indent <- Seq(0, 2, 4) do
      println(s"indent $indent:")
      doc.render(indent).linesIterator.foreach(l => println("|" + l))
    println(s"scalar indented: ${Json.Num(1).render(2)}")
    println(s"negative indent: ${attempt(doc.render(-1))}")
    val sb = new java.lang.StringBuilder("prefix ")
    doc.renderTo(sb)
    println(s"renderTo appends: ${sb.toString}")

  private def writer(): Unit =
    section("writer")
    val controls = (0 until 0x20).map(_.toChar).mkString
    println(s"controls: ${Json.Str(controls).render}")
    println(s"quote, backslash, slash: ${Json.Str("\"\\/").render}")
    println(s"delete and beyond: ${ascii(Json.Str("\u007f\u0080é ￿").render)}")
    println(s"pair: ${ascii(Json.Str("a𝄞b").render)}")
    println(s"lone high: ${attempt(Json.Str("a\uD800b").render)}")
    println(s"lone low: ${attempt(Json.Str("\uDC00").render)}")
    println(s"high at end: ${attempt(Json.Str("ab\uD800").render)}")
    println(s"lone surrogate in a key: ${attempt(Json.Obj("\uD800" -> Json.Null).render)}")
    println(s"key escapes: ${Json.Obj("a\"b\n" -> Json.True).render}")
    println(s"built tree: ${Json.Obj("n" -> Json.Num(1.5), "s" -> Json.Str("x"), "a" -> Json.Arr.of(Json.Null, Json.False)).render}")
    println(s"empty containers: ${Json.Arr.empty.render} ${Json.Obj.empty.render} ${Json.Arr(Vector.empty).render}")

  private def limits(): Unit =
    section("limits")
    def nestArrays(n: Int): String  = "[" * n + "]" * n
    def nestObjects(n: Int): String = "{\"a\":" * (n - 1) + "{}" + "}" * (n - 1)
    def outcome(text: String, limits: Limits = Limits.default): String =
      try
        val j = Json.parse(text, limits)
        s"accepted (${j.render.length} characters)"
      catch case e: JsonSyntaxException => s"refused: ${error(e)}"
    println(s"default: ${Limits.default}")
    println(s"arrays at depth 256: ${outcome(nestArrays(256))}")
    println(s"arrays at depth 257: ${outcome(nestArrays(257))}")
    println(s"objects at depth 256: ${outcome(nestObjects(256))}")
    println(s"objects at depth 257: ${outcome(nestObjects(257))}")
    println(s"scalar at depth 0 with maxDepth 1: ${outcome("1", Limits(maxDepth = 1))}")
    println(s"[1] with maxDepth 1: ${outcome("[1]", Limits(maxDepth = 1))}")
    println(s"[[1]] with maxDepth 1: ${outcome("[[1]]", Limits(maxDepth = 1))}")
    println(s"arrays at depth 1000 with maxDepth 1000: ${outcome(nestArrays(1000), Limits(maxDepth = 1000))}")
    println(s"512 digits: ${outcome("1" * 512)}")
    println(s"513 digits: ${outcome("1" * 513)}")
    println(s"minus and 511 digits: ${outcome("-" + "1" * 511)}")
    println(s"513 characters in an array: ${outcome("[0." + "1" * 511 + "]")}")
    println(s"123 with maxNumberLength 3: ${outcome("123", Limits(maxNumberLength = 3))}")
    println(s"1.23 with maxNumberLength 3: ${outcome("1.23", Limits(maxNumberLength = 3))}")
    println(s"1e9 with maxNumberLength 3: ${outcome("1e9", Limits(maxNumberLength = 3))}")
    val lenient = Limits(rejectDuplicateKeys = false)
    val dup     = Json.parse("{\"a\":1,\"b\":2,\"a\":3}", lenient).asInstanceOf[Json.Obj]
    println(s"duplicates accepted: ${dup.render}; get(a) = ${dup.get("a").map(_.render)}; size ${dup.size}")
    val bigText = ((0 until 12).map(i => s"\"k$i\":$i") :+ "\"k5\":99").mkString("{", ",", "}")
    val big     = Json.parse(bigText, lenient).asInstanceOf[Json.Obj]
    println(s"duplicates in a large object: get(k5) = ${big.get("k5").map(_.render)}; get(k11) = ${big.get("k11").map(_.render)}; get(k12) = ${big.get("k12")}")
    val built = Json.Obj((0 until 12).map(i => s"k$i" -> Json.Num(i))*)
    println(s"distinct names: parsed ${Json.parse("{\"a\":1,\"b\":2}").asInstanceOf[Json.Obj].distinctNames}, parsed leniently with a duplicate ${dup.distinctNames}, " +
      s"large with a duplicate ${big.distinctNames}, built ${Json.Obj("a" -> Json.Num(1), "b" -> Json.Num(2)).distinctNames}, " +
      s"built with a duplicate ${Json.Obj("a" -> Json.Num(1), "a" -> Json.Num(2)).distinctNames}, built large ${built.distinctNames}")
    println(s"maxDepth 0: ${attempt(Limits(maxDepth = 0).toString)}")
    println(s"maxNumberLength 0: ${attempt(Limits(maxNumberLength = 0).toString)}")

  private def numbers(): Unit =
    section("numbers")
    val lexemes = Seq("0", "-0", "1", "10", "1.5", "1e5", "1E+5", "1e-5", "-0.0e-0", "01", "1.", ".1", "+1", "1e", "", "-",
      "1 ", " 1", "Infinity", "NaN", "0x1", "١")
    for l <- lexemes do println(s"Num(\"${ascii(l)}\"): ${attempt(Json.Num(l).render)}")
    println(s"Num(Int.MinValue): ${Json.Num(Int.MinValue).render}")
    println(s"Num(Long.MinValue): ${Json.Num(Long.MinValue).render}")
    println(s"Num(Long.MaxValue): ${Json.Num(Long.MaxValue).render}")
    println(s"Num(0.1): ${Json.Num(0.1).render}")
    println(s"Num(-0.0): ${Json.Num(-0.0).render}")
    println(s"Num(1.0): ${Json.Num(1.0).render}")
    println(s"Num(1e21): ${Json.Num(1e21).render}")
    println(s"Num(1e-7): ${Json.Num(1e-7).render}")
    println(s"Num(0.1f): ${Json.Num(0.1f).render}")
    println(s"Num(16777217f): ${Json.Num(16777217f).render}")
    println(s"Num(BigInt): ${Json.Num(BigInt("123456789012345678901234567890")).render}")
    println(s"Num(BigDecimal 1.50): ${Json.Num(BigDecimal("1.50")).render}")
    println(s"Num(BigDecimal 1E+3): ${Json.Num(BigDecimal("1E+3")).render}")
    println(s"Num(NaN): ${attempt(Json.Num(Double.NaN).render)}")
    println(s"Num(Infinity): ${attempt(Json.Num(Double.PositiveInfinity).render)}")
    println(s"Num(-Infinity f): ${attempt(Json.Num(Float.NegativeInfinity).render)}")
    for l <- Seq("9007199254740993", "1e400", "-1e400", "1e-400", "0.1", "123456789012345678901234567890") do
      val n = Json.Num(l)
      println(s"$l: toDouble ${val d = n.toDouble; if d.isInfinite then d.toString else Numbers.formatDouble(d)}, toBigDecimal ${attempt(n.toBigDecimal.bigDecimal.toString)}, integer lexeme ${n.isIntegerLexeme}")
    println(s"toDouble of 1e400: ${Json.Num("1e400").toDouble.isInfinite}")
    println(s"toBigDecimal of 1e9999999999: ${attempt(Json.Num("1e9999999999").toBigDecimal.toString)}")

  private def equality(): Unit =
    section("equality")
    val pairs = Seq(
      "1" -> "1.0", "1" -> "1.00e0", "100" -> "1e2", "0" -> "-0", "0" -> "0.0e5", "-0.0" -> "0e-7", "0.1" -> "1e-1",
      "1" -> "2", "1" -> "-1", "1e400" -> "10e399", "1e400" -> "1e401", "0.00012" -> "1.2e-4", "120" -> "1.2E2",
      "123456789012345678901234567890" -> "1.2345678901234567890123456789e29",
      "9007199254740993" -> "9007199254740992", "1e9999999999" -> "10e9999999998", "1e9999999999" -> "1e9999999998",
      "0.1" -> "0.10000000000000001"
    )
    for (a, b) <- pairs do
      val (x, y) = (Json.Num(a), Json.Num(b))
      val hash   = if x == y then (if x.hashCode == y.hashCode then "hashes agree" else "FAIL hashes differ") else ""
      println(s"$a == $b: ${x == y} $hash".trim)
    val o1 = Json.parse("{\"a\":1,\"b\":[1,2],\"c\":{\"x\":null,\"y\":1.0}}")
    val o2 = Json.parse("{\"c\":{\"y\":1,\"x\":null},\"b\":[1,2.0],\"a\":1e0}")
    val o3 = Json.parse("{\"a\":1,\"b\":[2,1],\"c\":{\"x\":null,\"y\":1}}")
    println(s"objects in another order: ${o1 == o2}; hashes agree: ${o1.hashCode == o2.hashCode}; renders differ: ${o1.render != o2.render}")
    println(s"arrays in another order: ${o1 == o3}")
    val big1 = Json.Obj((0 until 30).map(i => s"k$i" -> Json.Num(i))*)
    val big2 = Json.Obj((0 until 30).reverse.map(i => s"k$i" -> Json.Num(i))*)
    println(s"large objects in another order: ${big1 == big2}; hashes agree: ${big1.hashCode == big2.hashCode}")
    val lenient = Limits(rejectDuplicateKeys = false)
    def dup(t: String) = Json.parse(t, lenient)
    println(s"duplicates, same pairs reordered: ${dup("{\"a\":1,\"a\":2}") == dup("{\"a\":2,\"a\":1}")}")
    println(s"duplicates against last-wins object: ${dup("{\"a\":1,\"a\":2}") == dup("{\"a\":2,\"a\":2}")}")
    println(s"duplicate against distinct of the same size: ${dup("{\"a\":1,\"a\":1}") == dup("{\"a\":1,\"b\":1}")}")
    println(s"null and empty: ${Json.Null == Json.Obj.empty}, ${Json.Arr.empty == Json.Obj.empty}")
    println(s"strings: ${Json.Str("a") == Json.Str("a")}, ${Json.Str("1") == Json.Num(1)}")
    println(s"booleans: ${Json.Bool(true) == Json.True}, ${(Json.Bool(false): Json) == Json.False}")
    val obj = Json.parse("{\"a\":1,\"b\":2}").asInstanceOf[Json.Obj]
    println(s"lookup: get(a) ${obj.get("a")}, get(z) ${obj.get("z")}, contains(b) ${obj.contains("b")}, keys ${obj.keys.mkString(",")}, apply(z) ${try obj("z").render catch case e: NoSuchElementException => e.getMessage}")

  private def doubles(): Unit =
    section("doubles")
    val specials = Seq(
      0.0, -0.0, 1.0, -1.0, 0.1, 0.2, 0.1 + 0.2, 1.0 / 3, 2.0 / 3, 100.0, 1e20, 1e21, 123456789012345680000.0, 1e-6, 1e-7,
      1.5e-7, 5e-324, Double.MinPositiveValue, 2.2250738585072014e-308, Double.MaxValue, Double.MinValue, 9007199254740992.0,
      9007199254740994.0, 4.35, 0.3, 2.5e-5, 1.7976931348623157e308, 1e23, 8.41e21, 5e-7, 123e-20, 1e-300 * 1e-10
    )
    for d <- specials do
      val f = Numbers.formatDouble(d)
      val r = Numbers.exactDouble(d)
      println(s"${java.lang.Long.toHexString(java.lang.Double.doubleToLongBits(d))}: $f${if f != r then s" FAIL reference $r" else ""}")
    println(s"NaN: ${attempt(Numbers.formatDouble(Double.NaN))}")
    println(s"Infinity: ${attempt(Numbers.formatDouble(Double.PositiveInfinity))}")
    println(s"reference of NaN: ${attempt(Numbers.exactDouble(Double.NaN))}")
    val random = new Random(0x4a31L)
    for (label, count, next) <- Seq[(String, Int, () => Double)](
        ("random bits", 10000, () => java.lang.Double.longBitsToDouble(random.nextLong())),
        ("random decimals", 10000, () => {
          val digits   = 1 + random.nextInt(17)
          val mantissa = java.lang.Long.remainderUnsigned(random.nextLong(), math.pow(10, digits).toLong)
          java.lang.Double.parseDouble(s"${mantissa}e${random.nextInt(61) - 30}")
        })
      )
    do
      val sum        = new Checksum
      var checked    = 0
      var mismatches = 0
      var unreadable = 0
      while checked < count do
        val d = next()
        if !d.isNaN && !d.isInfinite then
          val f = Numbers.formatDouble(d)
          sum.add(f)
          if f != Numbers.exactDouble(d) then
            mismatches += 1
            if mismatches <= 5 then println(s"FAIL $label: ${java.lang.Long.toHexString(java.lang.Double.doubleToLongBits(d))}: $f, reference ${Numbers.exactDouble(d)}")
          if java.lang.Double.parseDouble(f) != d || !Numbers.isValidLexeme(f) then unreadable += 1
          checked += 1
      println(s"$label: $checked checked, $mismatches differ from the reference, $unreadable do not read back; checksum ${sum.value}${if mismatches + unreadable > 0 then " FAIL" else ""}")

  private def floats(): Unit =
    section("floats")
    for f <- Seq(0.0f, -0.0f, 1.0f, 0.1f, 1.0f / 3, 16777216f, 16777217f, 3.4028235e38f, 1.4e-45f, 1.17549435e-38f, 1e10f, 1e21f, 1e22f) do
      println(s"${Integer.toHexString(java.lang.Float.floatToIntBits(f))}: ${Numbers.formatFloat(f)}")
    println(s"NaN: ${attempt(Numbers.formatFloat(Float.NaN))}")
    val random     = new Random(0x7f1L)
    val sum        = new Checksum
    var checked    = 0
    var unreadable = 0
    while checked < 10000 do
      val f = java.lang.Float.intBitsToFloat(random.nextLong().toInt)
      if !f.isNaN && !f.isInfinite then
        val s = Numbers.formatFloat(f)
        sum.add(s)
        if java.lang.Float.parseFloat(s) != f || !Numbers.isValidLexeme(s) then unreadable += 1
        checked += 1
    println(s"random bits: $checked checked, $unreadable do not read back; checksum ${sum.value}${if unreadable > 0 then " FAIL" else ""}")

  private def roundTrips(): Unit =
    section("round-trips")
    val random = new Random(0x51a7eL)
    val chars  = "ab\"\\/\n\t\u0000\u001f\u007fé ￿".toVector :+ "𝄞"
    def str(): String =
      val n = random.nextInt(6)
      (0 until n).map { _ =>
        val k = random.nextInt(chars.size + 2)
        if k < chars.size - 1 then chars(k).toString else if k == chars.size - 1 then "𝄞" else "k"
      }.mkString
    def num(): Json.Num = random.nextInt(4) match
      case 0 => Json.Num(random.nextLong())
      case 1 => Json.Num(java.lang.Double.longBitsToDouble(random.nextLong() & 0x7fefffffffffffffL))
      case 2 => Json.Num(s"${random.nextInt(1000)}.${random.nextInt(1000)}e${random.nextInt(800) - 400}")
      case _ => Json.Num(BigInt(random.nextLong()) * BigInt(random.nextLong()))
    def tree(depth: Int): Json =
      val k = if depth >= 5 then random.nextInt(5) else random.nextInt(7)
      k match
        case 0 => Json.Null
        case 1 => if random.nextInt(2) == 0 then Json.True else Json.False
        case 2 | 3 => num()
        case 4 => Json.Str(str())
        case 5 => Json.Arr((0 until random.nextInt(5)).map(_ => tree(depth + 1)).toVector)
        case _ =>
          val n = random.nextInt(12)
          Json.Obj((0 until n).map(i => (str() + i) -> tree(depth + 1))*)
    val compact  = new Checksum
    val indented = new Checksum
    var failures = 0
    val count    = 2000
    for i <- 0 until count do
      val t   = tree(0)
      val c   = t.render
      val ind = t.render(2)
      compact.add(c)
      indented.add(ind)
      val back  = Json.parse(c)
      val back2 = Json.parse(ind)
      if back != t || back2 != t || back.render != c || back2.render != c || back.hashCode != t.hashCode then
        failures += 1
        if failures <= 3 then println(s"FAIL tree $i: ${ascii(c)}")
    println(s"$count random trees: render, parse, equal, render again; $failures failures; checksums compact ${compact.value}, indented ${indented.value}")
