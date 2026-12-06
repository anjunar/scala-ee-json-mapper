package com.anjunar.scalaee.json.js

import scala.scalajs.js
import scala.scalajs.js.JSON

import com.anjunar.scalaee.json.{Json, Limits}

class JsJsonSuite extends munit.FunSuite:

  private def viaJs(text: String): Json = JsJson.fromJs(JSON.parse(text))

  test("fromJs after JSON.parse equals the shared reader for documents without integer-like keys") {
    for text <- Seq(
        """{"a":1,"b":[true,false,null,"s"],"c":{"d":-2.5e-3,"e":{}},"f":[]}""",
        "\"\\u00e9\\ud834\\udd1e\"",
        "[0.1,1e21,1e-7,123456789,-0.0,5e-324]",
        "null"
      )
    do assertEquals(viaJs(text), Json.parse(text), text)
  }

  test("an integer beyond 2^53 arrives in exponent form, a safe one as digits") {
    assertEquals(viaJs("9007199254740991"), Json.Num("9007199254740991"))
    assertEquals(viaJs("9007199254740993").asInstanceOf[Json.Num].lexeme, "9.007199254740992e+15")
    assertEquals(viaJs("1234500000000000000000").asInstanceOf[Json.Num].lexeme, "1.2345e+21")
    assertEquals(viaJs("-18014398509481984").asInstanceOf[Json.Num].lexeme, "-1.8014398509481984e+16")
    assertEquals(viaJs("-0").asInstanceOf[Json.Num].lexeme, "0")
  }

  test("JSON.parse puts integer-like keys first; the shared reader keeps the document's order") {
    val text = """{"b":1,"2":2,"a":3,"1":4}"""
    assertEquals(viaJs(text).render, """{"1":4,"2":2,"b":1,"a":3}""")
    assertEquals(Json.parse(text).render, text)
    assertEquals(viaJs(text), Json.parse(text))
  }

  test("values with no JSON form are refused with their place") {
    val bad = Seq[(js.Any, String)](
      js.undefined.asInstanceOf[js.Any]                    -> "$: a JavaScript undefined has no JSON form",
      (Double.NaN: js.Any)                               -> "$: NaN has no JSON form",
      js.Array[js.Any](1, Double.PositiveInfinity)       -> "$[1]: Infinity has no JSON form",
      js.Dynamic.literal(a = js.Dynamic.literal(f = (() => 1): js.Function0[Int])) -> "$.a.f: a JavaScript function has no JSON form"
    )
    for (value, message) <- bad do
      val e = intercept[IllegalArgumentException](JsJson.fromJs(value))
      assertEquals(e.getMessage, message)
  }

  test("fromJs applies the depth limit") {
    val deep = JSON.parse("[" * 5 + "]" * 5)
    assertEquals(JsJson.fromJs(deep, Limits(maxDepth = 5)).render, "[[[[[]]]]]")
    intercept[IllegalArgumentException](JsJson.fromJs(deep, Limits(maxDepth = 4)))
  }

  test("toJs gives what JSON.stringify writes as the shared writer does") {
    for text <- Seq(
        """{"a":1,"b":[true,false,null,"s"],"c":{"d":-0.0025,"e":{}},"f":[]}""",
        "[0.1,1e+21,1e-7,123456789,5e-324]",
        "\"\\u0000\\\"\\\\\""
      )
    do
      val tree = Json.parse(text)
      assertEquals(JSON.stringify(JsJson.toJs(tree)), tree.render, text)
  }

  test("toJs makes __proto__ an own property, as JSON.parse does") {
    val o = JsJson.toJs(Json.parse("""{"__proto__":{"polluted":1},"x":2}""")).asInstanceOf[js.Dynamic]
    assert(o.asInstanceOf[js.Object].hasOwnProperty("__proto__"))
    assert(js.isUndefined(o.polluted))
    assertEquals(js.Object.keys(o.asInstanceOf[js.Object]).toSeq, Seq("__proto__", "x"))
    assertEquals(JsJson.fromJs(o), Json.parse("""{"__proto__":{"polluted":1},"x":2}"""))
  }

  test("toJs refuses a number beyond the range of a JavaScript number") {
    intercept[IllegalArgumentException](JsJson.toJs(Json.Num("1e400")))
    assertEquals(JsJson.toJs(Json.Num("1e-400")).asInstanceOf[Double], 0.0)
  }
