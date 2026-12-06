package com.anjunar.scalaee.json.js

import scala.collection.immutable.VectorBuilder
import scala.scalajs.js

import com.anjunar.scalaee.json.{Json, Limits, Numbers}

/** The seam to JavaScript values (5.4), Scala.js only. `fromJs` takes what `JSON.parse` built: quicker than the shared
  * reader, and a number beyond 2^53 has already been rounded. Such a number is made visible: an integral value that is
  * not a safe integer gets its lexeme in exponent form, which the binding refuses for `Long` and `BigInt`.
  */
object JsJson:
  private val maxSafe = 9007199254740991.0

  def fromJs(value: js.Any, limits: Limits = Limits.default): Json = convert(value, 0, limits)

  private def convert(value: js.Any, depth: Int, limits: Limits): Json =
    if value == null || js.isUndefined(value) then Json.Null
    else
      (value: Any) match
        case b: Boolean => Json.Bool(b)
        case s: String  => Json.Str(s)
        case d: Double  => Json.Num(number(d))
        case _ =>
          if depth + 1 > limits.maxDepth then throw IllegalArgumentException(s"nesting deeper than ${limits.maxDepth}")
          if js.Array.isArray(value) then
            val a = value.asInstanceOf[js.Array[js.Any]]
            val b = new VectorBuilder[Json]
            var i = 0
            while i < a.length do { b += convert(a(i), depth + 1, limits); i += 1 }
            Json.Arr(b.result())
          else
            val o    = value.asInstanceOf[js.Dictionary[js.Any]]
            val keys = js.Object.keys(value.asInstanceOf[js.Object])
            val b    = new VectorBuilder[(String, Json)]
            var i    = 0
            while i < keys.length do
              val k = keys(i)
              b += k -> convert(o(k), depth + 1, limits)
              i += 1
            new Json.Obj(b.result())

  /** A JavaScript number's lexeme: an integral safe integer as digits, an integral unsafe one in exponent form, any
    * other in the shared writer's notation.
    */
  private def number(d: Double): String =
    if d == Math.rint(d) && !d.isInfinite then
      if Math.abs(d) <= maxSafe then
        if d == 0.0 then "0" else d.toLong.toString
      else
        val s = Numbers.formatDouble(d)
        if s.contains("e") then s else exponent(s)
    else Numbers.formatDouble(d)

  /** `1234500000000000000000` → `1.2345e+21`: an integer lexeme the binding refuses for `Long`. */
  private def exponent(digits: String): String =
    val negative = digits.startsWith("-")
    val s        = if negative then digits.substring(1) else digits
    val stripped = s.reverse.dropWhile(_ == '0').reverse
    val e        = s.length - 1
    (if negative then "-" else "") + stripped.charAt(0) + (if stripped.length > 1 then "." + stripped.substring(1) else "") + "e+" + e

  def toJs(json: Json): js.Any = json match
    case Json.Null    => null
    case Json.Bool(b) => b
    case n: Json.Num  => java.lang.Double.parseDouble(n.lexeme)
    case Json.Str(s)  => s
    case Json.Arr(es) => js.Array(es.map(toJs)*)
    case o: Json.Obj =>
      val d = js.Dictionary.empty[js.Any]
      for (k, v) <- o.fields do d(k) = toJs(v)
      d
