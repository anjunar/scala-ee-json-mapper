package com.anjunar.scalaee.json

class JsonSuite extends munit.FunSuite:

  test("parse and render a document") {
    val text = """{"a":1,"b":[true,false,null],"c":{"d":"e"},"n":-1.5e-3}"""
    assertEquals(Json.parse(text).render, text)
  }

  test("white space is dropped, document order is kept") {
    assertEquals(Json.parse(" { \"z\" : 1 ,\n\"a\":[ ] } ").render, """{"z":1,"a":[]}""")
  }

  test("a syntax error carries line, column and offset") {
    val e = intercept[JsonSyntaxException](Json.parse("[\n  1,\n  x]"))
    assertEquals((e.reason, e.line, e.column, e.offset), ("unexpected character 'x'", 3, 3, 9))
    assertEquals(e.getMessage, "unexpected character 'x' at line 3, column 3")
  }

  test("small and large objects answer get with the last occurrence") {
    val lenient = Limits(rejectDuplicateKeys = false)
    for n <- Seq(3, 8, 9, 40) do
      val fields = (0 until n).map(i => s"\"k$i\":$i") :+ "\"k1\":-1"
      val o      = Json.parse(fields.mkString("{", ",", "}"), lenient).asInstanceOf[Json.Obj]
      assertEquals(o.get("k1"), Some(Json.Num(-1)), s"n = $n")
      assertEquals(o.get(s"k${n - 1}"), Some(Json.Num(n - 1)), s"n = $n")
      assertEquals(o.get("missing"), None)
      assertEquals(o.size, n + 1)
  }

  test("large objects find every field, whatever the hashes") {
    val names = (0 until 500).map(i => if i % 2 == 0 then s"k$i" else "\u0000" * (i % 7) + s"$i")
    val o     = Json.Obj(names.zipWithIndex.map((n, i) => n -> Json.Num(i))*)
    for (n, i) <- names.zipWithIndex do assertEquals(o(n), Json.Num(i))
    // Strings with equal hash codes ("Aa" and "BB").
    val c = Json.Obj((0 until 10).map(i => (if i % 2 == 0 then "Aa" else "BB") + i / 2 -> Json.Num(i))*)
    for i <- 0 until 10 do assertEquals(c((if i % 2 == 0 then "Aa" else "BB") + i / 2), Json.Num(i))
  }

  /** `n` strings of one `String.hashCode`: the words over the blocks `Aa` and `BB`, which hash alike. */
  private def colliding(n: Int): Vector[String] =
    val k = 32 - Integer.numberOfLeadingZeros(n - 1)
    Vector.tabulate(n)(i => (0 until k).map(b => if ((i >> b) & 1) == 0 then "Aa" else "BB").mkString)

  test("names of one hash code cost no more than others (the security review of 2026-12-12, JS-1)") {
    val names = colliding(65536)
    assertEquals(names.map(_.hashCode).distinct.size, 1)
    val text  = names.zipWithIndex.map((n, i) => s"\"$n\":$i").mkString("{", ",", "}")
    val start = System.nanoTime()
    val o     = Json.parse(text).asInstanceOf[Json.Obj]
    val took  = (System.nanoTime() - start) / 1000000L
    assert(took < 5000, s"$took ms, where 10,000 to 18,000 were usual and other names take 10")
    for i <- Seq(0, 1, 4711, 65535) do assertEquals(o.get(names(i)), Some(Json.Num(i)))
    assertEquals(o.get("missing"), None)
    assert(!o.contains(names(0) + "Aa"))
    assert(o.distinctNames)
    assertEquals(o.fields.map(_._1), names)
    // Equal to the same fields in another order, and unequal where the last one differs, without a comparison of all pairs.
    assertEquals(Json.Obj(o.fields.reverse*), o)
    assertNotEquals(Json.Obj((o.fields.init :+ (names.last -> Json.Null))*), o)
  }

  test("names of one hash code, some of them twice: the last occurrence counts") {
    val names  = colliding(1024)
    val fields = (names ++ names.take(300)).zipWithIndex.map((n, i) => s"\"$n\":$i")
    val o      = Json.parse(fields.mkString("{", ",", "}"), Limits(rejectDuplicateKeys = false)).asInstanceOf[Json.Obj]
    assert(!o.distinctNames)
    for (n, i) <- names.zipWithIndex do assertEquals(o(n), Json.Num(if i < 300 then 1024 + i else i))
    val e = intercept[JsonSyntaxException](Json.parse(fields.mkString("{", ",", "}")))
    assertEquals(e.reason, "duplicate key")
  }

  test("objects are equal whatever the order of their fields, with agreeing hashes") {
    val a = Json.parse("""{"a":1,"b":{"x":[1,2],"y":null},"c":"s"}""")
    val b = Json.parse("""{"c":"s","b":{"y":null,"x":[1.0,2e0]},"a":10e-1}""")
    assertEquals(a, b)
    assertEquals(a.hashCode, b.hashCode)
    assertNotEquals(a, Json.parse("""{"a":1,"b":{"x":[2,1],"y":null},"c":"s"}"""))
  }

  test("numbers are equal by decimal value") {
    assertEquals(Json.Num("1"), Json.Num("1.000"))
    assertEquals(Json.Num("-0"), Json.Num("0e10"))
    assertEquals(Json.Num("12.5e-1"), Json.Num("1.25"))
    assertNotEquals(Json.Num("1"), Json.Num("1.0000000000000000000001"))
    assertEquals(Json.Num("1e99999999999").hashCode, Json.Num("10e99999999998").hashCode)
  }

  test("Num refuses what is not a number in RFC 8259's grammar") {
    for bad <- Seq("", "-", "01", "1.", ".1", "+1", "1e", "1e+", "NaN", "Infinity", " 1", "1 ", "0x1", "1_0") do
      intercept[IllegalArgumentException](Json.Num(bad))
    intercept[IllegalArgumentException](Json.Num(Double.NaN))
    intercept[IllegalArgumentException](Json.Num(Float.PositiveInfinity))
  }

  test("isValidLexeme agrees with the reader on random strings") {
    val random   = new scala.util.Random(7)
    val alphabet = "0123456789-+.eE"
    for _ <- 0 until 20000 do
      val s       = (0 until 1 + random.nextInt(6)).map(_ => alphabet.charAt(random.nextInt(alphabet.length))).mkString
      val byReader =
        try Json.parse(s).isInstanceOf[Json.Num]
        catch case _: JsonSyntaxException => false
      assertEquals(Numbers.isValidLexeme(s), byReader, s)
  }

  test("the writer refuses lone surrogates and negative indents") {
    intercept[IllegalArgumentException](Json.Str("\uD800").render)
    intercept[IllegalArgumentException](Json.Obj("\uDFFF" -> Json.Null).render)
    intercept[IllegalArgumentException](Json.Null.render(-2))
    assertEquals(Json.Str("𝄞").render, "\"𝄞\"")
  }

  test("renderTo appends") {
    val b = new java.lang.StringBuilder(">")
    Json.Arr.of(Json.Num(1), Json.Str("a")).renderTo(b, 1)
    assertEquals(b.toString, ">[\n 1,\n \"a\"\n]")
  }

  test("limits are checked when they are built") {
    intercept[IllegalArgumentException](Limits(maxDepth = 0))
    intercept[IllegalArgumentException](Limits(maxNumberLength = -1))
  }

  test("the reader throws nothing but JsonSyntaxException on mutated documents") {
    val seeds = Seq(
      """{"a":[1,2.5e-3,-0,true,false,null],"b":{"c":"é\"\\\/\b\f\n\r\t𝄞"},"d":""}""",
      """[[[],{}],{"x":{"y":[1e400,0.1]}}]"""
    )
    val random    = new scala.util.Random(11)
    val noise     = "{}[],:\"\\ue0-.1aZ \n\t\u0000𐀀"
    var accepted  = 0
    for _ <- 0 until 20000 do
      val b = new StringBuilder(seeds(random.nextInt(seeds.size)))
      for _ <- 0 until 1 + random.nextInt(3) do
        val at = random.nextInt(b.length + 1)
        random.nextInt(3) match
          case 0 if b.nonEmpty && at < b.length => b.deleteCharAt(at)
          case 1 if at < b.length => b.setCharAt(at, noise.charAt(random.nextInt(noise.length)))
          case _ => b.insert(at, noise.charAt(random.nextInt(noise.length)))
      try
        val j = Json.parse(b.toString)
        accepted += 1
        assertEquals(Json.parse(j.render), j)
      catch case _: JsonSyntaxException => ()
    assert(accepted > 100, s"only $accepted mutations accepted")
  }
