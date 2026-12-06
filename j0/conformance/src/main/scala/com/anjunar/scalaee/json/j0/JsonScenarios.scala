package com.anjunar.scalaee.json.j0

import com.anjunar.scalaee.json.{Json, JsonSyntaxException, Limits, Numbers}
import Log.*

/** 21.1, scope 1 and A-J3 for the JSON layer: the reader's strictness and limits, the writer, numbers. */
object JsonScenarios:
  def run(): Unit =
    section("json-round-trip") {
      val texts = Seq(
        """{"a":1,"b":[true,false,null],"c":{"d":"e\nf\u0001"},"n":9007199254740993,"x":0.10,"y":-0,"z":1E400}""",
        """["\u00e9\ud83d\ude00","tab\tquote\"back\\slash\/"]""",
        "  [ ]  ",
        "{}",
        """ "plain" """,
        """{"deep":{"er":{"est":[[[1]]]}}}"""
      )
      for t <- texts do
        val parsed = Json.parse(t)
        val text   = parsed.render
        line(s"${t.trim} -> $text")
        check("render parses back to an equal tree", Json.parse(text) == parsed)
      line(Json.parse("""{"a":[1,{"b":null}],"c":"d"}""").render(2))
    }

    section("json-errors") {
      val bad = Seq(
        """{"a":1,"a":2}""",
        "[1,2,]",
        "[01]",
        "{'a':1}",
        "\"\ud800\"",
        "[" * 257 + "]" * 257,
        "1" * 600,
        "[1] x",
        "\"a\u0001b\"",
        "NaN",
        "[1,\n 2,\n x]",
        ""
      )
      for t <- bad do
        val shown = if t.length > 40 then t.take(20) + "..." + t.length + " chars" else t
        try
          Json.parse(t)
          line(s"FAIL accepted: $shown")
        catch case e: JsonSyntaxException => line(s"${shown.replace("\n", "|")} -> ${e.reason} at ${e.line}:${e.column}")
      check("depth 256 is accepted", Json.parse("[" * 256 + "]" * 256).isInstanceOf[Json.Arr])
      check("duplicate keys can be allowed", Json.parse("""{"a":1,"a":2}""", Limits(rejectDuplicateKeys = false)).isInstanceOf[Json.Obj])
    }

    section("json-numbers") {
      val doubles = Seq(0.1, 1.0 / 3, 2.0 / 3, 1e21, 1e20, 1e-7, 1e-6, 123456789012345680000.0, 5e-324, Double.MaxValue, Double.MinPositiveValue,
        -0.0, 0.0, 100.0, 0.000001, 1.5e-6, 2.5, -1.25e-10, 9007199254740993.0, 4.35, 0.3, 1e23, 1.7e308)
      for d <- doubles do line(s"double ${java.lang.Double.doubleToRawLongBits(d).toHexString} -> ${Numbers.formatDouble(d)}")
      val floats = Seq(0.1f, 1.0f / 3, 16777217f, 1e-10f, 3.4028235e38f, 1.17549435e-38f, 100f, 0.5f)
      for f <- floats do line(s"float ${java.lang.Float.floatToRawIntBits(f).toHexString} -> ${Numbers.formatFloat(f)}")
      check("every double reads back", doubles.forall(d => java.lang.Double.parseDouble(Numbers.formatDouble(d)) == d || d.isNaN))
      check("1.0 == 1.00", Json.Num("1.0") == Json.Num("1.00"))
      check("1 == 1.0", Json.Num("1") == Json.Num("1.0"))
      check("1e2 == 100", Json.Num("1e2") == Json.Num("100"))
      check("0.1 != 0.10000000000000001", Json.Num("0.1") != Json.Num("0.10000000000000001"))
      check("objects compare without order", Json.parse("""{"a":1,"b":2}""") == Json.parse("""{"b":2,"a":1}"""))
      check("arrays compare with order", Json.parse("[1,2]") != Json.parse("[2,1]"))
      try { Numbers.formatDouble(Double.NaN); line("FAIL NaN formatted") }
      catch case e: IllegalArgumentException => line("NaN -> no JSON form")
    }
