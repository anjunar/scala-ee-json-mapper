package com.anjunar.scalaee.json.mapper

import java.util.UUID

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl

/** What a document may cost (docs/ARCHITECTURE.md 9.5; the security review of 2026-12-12, JS-2 and JS-3): no
  * document of a megabyte keeps the mapper busy for seconds, whatever its values are. The bounds are far above what the
  * calls take (some 100 ms) and far below what they took when each cost the square of the document's length.
  */
class CostSuite extends munit.FunSuite:
  private val mapper = JsonMapper.permitAll

  private def within[T](seconds: Int, what: String)(body: => T): T =
    val start  = System.nanoTime()
    val result = body
    val took   = (System.nanoTime() - start) / 1000000L
    assert(took < seconds * 1000L, s"$what took $took ms")
    result

  private def quoted(s: String): String = "\"" + s + "\""

  /** `n` strings of one `String.hashCode`: the words over the blocks `Aa` and `BB`, which hash alike. */
  private def colliding(n: Int): Vector[String] =
    val k = 32 - Integer.numberOfLeadingZeros(n - 1)
    Vector.tabulate(n)(i => (0 until k).map(b => if ((i >> b) & 1) == 0 then "Aa" else "BB").mkString)

  /** `n` strings of many hash codes that share one slot of a hash table of Scala's or Java's with up to 2^bits slots:
    * such a table takes the low bits of `h ^ (h >>> 16)`. Each is the five digits to the base 31 of its hash code.
    */
  private def crowded(n: Int, bits: Int): Vector[String] =
    val least  = 0x100L * (923521 + 29791 + 961 + 31 + 1)
    val high   = 1 << (32 - bits) // the upper halves whose low bits, which the slot takes too, are zero
    Vector.tabulate(n) { i =>
      val upper = (i % high) << (bits - 16)
      val hash  = ((upper << 16) | upper) & 0xffffffffL
      var rest  = ((hash - least) & 0xffffffffL) + ((i / high).toLong << 32)
      val text  = Vector(923521, 29791, 961, 31, 1).map { p =>
        val digit = rest / p
        rest %= p
        (0x100 + digit).toChar
      }.mkString
      assertEquals(text.hashCode, hash.toInt)
      text
    }

  test("a set and a map of many ordinary values") {
    val texts = Vector.tabulate(100000)(i => s"t$i")
    val set   = within(5, "a set")(mapper.read[Collected](Json.parse(s"""{"tags":[${texts.map(quoted).mkString(",")}]}"""))).tags
    assertEquals(set.size, texts.size)
    assertEquals(set.iterator.take(3).toVector, Vector("t0", "t1", "t2"))
    assert(set.contains("t99999") && !set.contains("t100000"))
    val map = within(5, "a map")(mapper.read[Collected](Json.parse(texts.map(t => s"""${quoted(t)}:"v"""").mkString("""{"labels":{""", ",", "}}")))).labels
    assertEquals(map.keysIterator.take(3).toVector, Vector("t0", "t1", "t2"))
    assertEquals(map.size, texts.size)
    val holder = within(5, "a set holder")(mapper.read[Collected](Json.parse(s"""{"names":[${texts.map(quoted).mkString(",")}]}"""))).names
    assertEquals(holder.size, texts.size)
    val words = within(5, "a set of objects")(mapper.read[Collected](Json.parse(texts.map(t => s"""{"text":${quoted(t)}}""").mkString("""{"words":[""", ",", "]}")))).words
    assertEquals(words.size, texts.size)
  }

  test("a set keeps the first of equal elements, a map the last value of a key, small and large") {
    for n <- Seq(3, 50) do
      val filler = Vector.tabulate(n)(i => s"x$i")
      val tags   = mapper.read[Collected](Json.parse((Vector("b", "a", "b") ++ filler ++ Vector("a", "c")).map(quoted).mkString("""{"tags":[""", ",", "]}"))).tags
      assertEquals(tags.toVector, Vector("b", "a") ++ filler ++ Vector("c"))
      assertEquals(tags, tags.toVector.toSet)
      assertEquals(tags.hashCode, tags.toVector.toSet.hashCode)
      // "1" and "01" are no two keys of a map by Int: "01" is refused; "0" and "-0" are one key.
      val numbers = (Vector(""""0":"first"""") ++ Vector.tabulate(n)(i => s""""${i + 1}":"v"""") ++ Vector(""""-0":"last"""")).mkString("""{"byNumber":{""", ",", "}}")
      val byNumber = mapper.read[Collected](Json.parse(numbers)).byNumber
      assertEquals(byNumber(0), "last")
      assertEquals(byNumber.size, n + 1)
  }

  test("the set a document makes is a set like any other") {
    val s: Set[String] = mapper.read[Collected](Json.parse("""{"tags":["b","a","c"]}""")).tags
    assertEquals((s + "d").toVector, Vector("b", "a", "c", "d"))
    assertEquals((s + "a").toVector, Vector("b", "a", "c"))
    assertEquals((s - "a").toVector, Vector("b", "c"))
    assertEquals(s.map(_ + "!").toVector, Vector("b!", "a!", "c!"))
    assertEquals(s.filter(_ != "b").toVector, Vector("a", "c"))
    assertEquals(s.map(_ => 1), Set(1))
    assertEquals(s.toString, "Set(b, a, c)")
    assertEquals((s ++ Vector("c", "e")).toVector, Vector("b", "a", "c", "e"))
    assert(s.empty.isEmpty)
    // An object is found also after it changed, as in the ListSet of 1.0: the plan may write into an element.
    val stickers = mapper.read[Collected](Json.parse(Vector.tabulate(20)(i => s"""{"text":"$i"}""").mkString("""{"stickers":[""", ",", "]}"))).stickers
    val one      = stickers.head
    one.text = "changed"
    assert(stickers.contains(one))
  }

  test("values of one hash code: some are read, thousands end the call with a problem") {
    val few = colliding(2000)
    val ok  = mapper.read[Collected](Json.parse(few.map(quoted).mkString("""{"tags":[""", ",", "]}"))).tags
    assertEquals(ok.toVector, few)
    // A class whose instances share one hash code stays usable.
    assertEquals(mapper.read[Collected](Json.parse(few.map(t => s"""{"text":${quoted(t)}}""").mkString("""{"stickers":[""", ",", "]}"))).stickers.size, 2000)

    val many = colliding(65536)
    for (what, text) <- Seq(
        "a set"         -> many.map(quoted).mkString("""{"tags":[""", ",", "]}"),
        "a set holder"  -> many.map(quoted).mkString("""{"names":[""", ",", "]}"),
        "a map"         -> many.map(t => s"""${quoted(t)}:"v"""").mkString("""{"labels":{""", ",", "}}"),
        "a set of case classes" -> many.map(t => s"""{"text":${quoted(t)}}""").mkString("""{"words":[""", ",", "]}")
      )
    do
      val json   = within(5, s"parsing $what")(Json.parse(text))
      val change = within(5, what)(mapper.prepareNew[Collected](json))
      assertEquals(change.problems.all.map(_.code), Vector("hash-collisions"), what)
      assertEquals(change.problems.in(ProblemMessages.german).all.head.message, "Das Dokument enthält zu viele verschiedene Werte mit demselben Hashcode")
  }

  test("values of many hash codes that share a slot of a hash table end the call with the same problem") {
    val few = crowded(2000, 17)
    assertEquals(mapper.read[Collected](Json.parse(few.map(quoted).mkString("""{"names":[""", ",", "]}"))).names.size, 2000)
    val many = crowded(65536, 17)
    assertEquals(many.toSet.size, many.size)
    for (what, text) <- Seq(
        "a set holder" -> many.map(quoted).mkString("""{"names":[""", ",", "]}"),
        "a map"        -> many.map(t => s"""${quoted(t)}:"v"""").mkString("""{"labels":{""", ",", "}}")
      )
    do
      val json   = within(5, s"parsing $what")(Json.parse(text))
      val change = within(5, what)(mapper.prepareNew[Collected](json))
      assertEquals(change.problems.all.map(_.code), Vector("hash-collisions"), what)
  }

  test("one object named at many places") {
    val id    = new UUID(1L, 1L)
    val n     = 40000
    val lines = Vector.tabulate(n)(i => s"""{"id":"${new UUID(2L, i.toLong)}","article":{"id":"$id","key$i":1}}""")
    val json  = Json.parse(lines.mkString("""{"lines":[""", ",", "]}"))
    val order = within(5, "40,000 places")(mapper.read[Order](json))
    assertEquals(order.lines.size, n)
    assert(order.lines.iterator.forall(_.article.get.get eq order.lines(0).article.get.get))
  }

  test("places of one identity disagree as before: the first that gives another value is named") {
    val id = new UUID(1L, 1L)
    def line(i: Int, article: String) = s"""{"id":"${new UUID(2L, i.toLong)}","article":{"id":"$id"$article}}"""
    def problems(articles: String*): Vector[(String, Any)] =
      val json = Json.parse(articles.zipWithIndex.map((a, i) => line(i, a)).mkString("""{"lines":[""", ",", "]}"))
      mapper.prepareNew[Order](json).problems.all.filter(_.code == "identity-conflict").map(p => p.pathText -> p.parameters("first"))
    assertEquals(problems(""","name":"a"""", "", ""","name":"a","price":{"amount":1}"""), Vector.empty)
    assertEquals(problems(""","name":"a"""", "", ""","name":"b""""), Vector("/lines/2/article/name" -> "/lines/0/article/name"))
    // The second place gives the amount, the first only the currency: the third disagrees with the second.
    assertEquals(
      problems(""","price":{"currency":"EUR"}""", ""","price":{"amount":1}""", ""","price":{"currency":"EUR","amount":2}"""),
      Vector("/lines/2/article/price/amount" -> "/lines/1/article/price/amount")
    )
    // A place that disagrees adds nothing: the fourth agrees with what the first gave.
    assertEquals(
      problems(""","name":"a"""", ""","name":"b","price":{"amount":1}""", "", ""","price":{"amount":2}"""),
      Vector("/lines/1/article/name" -> "/lines/0/article/name")
    )
  }

  test("a reference with many keys beside its identity") {
    val m    = JsonMapper.builder.access(AccessControl.permitAll).reference(RefAdapter).build()
    val keys = Vector.tabulate(100000)(i => s"\"k$i\":0").mkString(",")
    val json = Json.parse(s"""{"assignee":{"id":null,$keys}}""")
    val _    = within(5, "100,000 keys")(m.prepareNew[Ticket](json))
  }

  test("a decimal's exponent: read up to 1,000 zeros, written out up to 100") {
    def amount(text: String): Either[String, BigDecimal] =
      val c = mapper.prepareNew[Collected](Json.parse(s"""{"amount":$text}"""))
      if c.ok then Right(c.apply().target.amount) else Left(c.problems.all.map(p => p.code + " " + p.message).mkString)
    assertEquals(amount("1e1000"), Right(BigDecimal("1e1000")))
    assertEquals(amount("-1.5e-1000").map(_.bigDecimal.scale), Right(1001))
    for text <- Seq("1e1002", "1e300000000", "1e-300000000", "0e-300000000", "1e99999999999", "\"1e300000000\"") do
      val lexeme = text.replace("\"", "")
      assertEquals(amount(text), Left(s"type-mismatch the exponent of $lexeme is too large: a BigDecimal is read with at most 1000 zeros before or after its digits (6.4)"))
    def written(d: BigDecimal): String = mapper.write(Collected(amount = d)).asInstanceOf[Json.Obj]("amount").render
    assertEquals(written(BigDecimal("1E+3")), "1000")
    assertEquals(written(BigDecimal("12.50")), "12.50")
    assertEquals(written(BigDecimal("1E+100")), "1" + "0" * 100)
    assertEquals(written(BigDecimal("1E+101")), "1E+101")
    assertEquals(written(BigDecimal("1E-300000000")), "1E-300000000")
    assertEquals(written(BigDecimal("0E-300000000")), "0E-300000000")
    assertEquals(written(BigDecimal("1" * 300)), "1" * 300)
  }

  test("a number in a string is at most 4,096 characters long") {
    val ok = "9" * 4096
    assertEquals(mapper.read[Collected](Json.parse(s"""{"count":"$ok"}""")).count, BigInt(ok))
    val long = "9" * 1000000
    for member <- Seq("count", "amount") do
      val c = within(2, member)(mapper.prepareNew[Collected](Json.parse(s"""{"$member":"$long"}""")))
      assertEquals(c.problems.all.map(_.code), Vector("type-mismatch"))
  }
