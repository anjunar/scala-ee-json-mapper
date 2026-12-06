package com.anjunar.scalaee.json.js

import scala.collection.immutable.VectorBuilder
import scala.scalajs.js

import com.anjunar.scalaee.json.{Json, Limits, Numbers}

/** The seam to JavaScript values (docs/ARCHITECTURE.md 5.4), Scala.js only.
  *
  * `fromJs` takes what `JSON.parse` built, which is quicker than the shared reader, with two losses the seam cannot
  * repair: a number beyond 2^53 has already been rounded, and `JSON.parse` puts integer-like keys first. The first is
  * made visible: an integral number that is not a safe integer gets its lexeme in exponent form (`1.2345e+21`), which a
  * binding refuses for `Long` and `BigInt`. The shared reader, `Json.parse`, keeps both and is the recommendation.
  *
  * `toJs` builds plain JavaScript values for `JSON.stringify`, `postMessage` or a JavaScript library.
  */
object JsJson:
  private val maxSafe = 9007199254740991.0

  /** The tree of a JavaScript value as `JSON.parse` builds them: `null`, booleans, finite numbers, strings, arrays and
    * objects (their own enumerable string-keyed properties). Anything else (`undefined`, `NaN`, an infinity, a function,
    * a symbol, a `bigint`) is an `IllegalArgumentException` that names where it was found, as is nesting deeper than
    * `limits.maxDepth`. Duplicate keys cannot occur; the other limits concern text and do not apply.
    */
  def fromJs(value: js.Any, limits: Limits = Limits.default): Json = convert(value, 0, limits, "$")

  private def convert(value: js.Any, depth: Int, limits: Limits, at: String): Json =
    if value == null then Json.Null
    else
      js.typeOf(value) match
        case "boolean" => if value.asInstanceOf[Boolean] then Json.True else Json.False
        case "string"  => Json.Str(value.asInstanceOf[String])
        case "number" =>
          val d = value.asInstanceOf[Double]
          if d.isNaN || d.isInfinite then throw IllegalArgumentException(s"$at: $d has no JSON form")
          Json.Num(number(d))
        case "object" =>
          if depth + 1 > limits.maxDepth then throw IllegalArgumentException(s"$at: nesting deeper than ${limits.maxDepth}")
          if js.Array.isArray(value) then
            val a = value.asInstanceOf[js.Array[js.Any]]
            val b = new VectorBuilder[Json]
            var i = 0
            while i < a.length do
              b += convert(a(i), depth + 1, limits, s"$at[$i]")
              i += 1
            Json.Arr(b.result())
          else
            val o    = value.asInstanceOf[js.Dictionary[js.Any]]
            val keys = js.Object.keys(value.asInstanceOf[js.Object])
            val b    = new VectorBuilder[(String, Json)]
            var i    = 0
            while i < keys.length do
              val k = keys(i)
              b += k -> convert(o(k), depth + 1, limits, s"$at.$k")
              i += 1
            new Json.Obj(b.result(), true) // the keys of a JavaScript object are distinct
        case other => throw IllegalArgumentException(s"$at: a JavaScript $other has no JSON form")

  /** A JavaScript number's lexeme: a safe integer as digits, an integral number beyond the safe range in exponent form,
    * any other in the shared notation ([[Numbers.formatDouble]]). `-0` becomes `0`, as in `JSON.stringify`.
    */
  private def number(d: Double): String =
    if d == 0.0 then "0"
    else if d == Math.rint(d) then
      if Math.abs(d) <= maxSafe then d.toLong.toString
      else
        val s = Numbers.formatDouble(d)
        if s.contains("e") then s else exponent(s)
    else Numbers.formatDouble(d)

  /** `1234500000000000000000` → `1.2345e+21`: an integer lexeme a binding refuses for `Long`. */
  private def exponent(digits: String): String =
    val negative = digits.startsWith("-")
    val s        = if negative then digits.substring(1) else digits
    var end      = s.length
    while end > 1 && s.charAt(end - 1) == '0' do end -= 1
    val mantissa = if end > 1 then s.substring(0, 1) + "." + s.substring(1, end) else s.substring(0, 1)
    (if negative then "-" else "") + mantissa + "e+" + (s.length - 1)

  /** Plain JavaScript values: `null`, booleans, numbers, strings, arrays and objects. A number becomes the nearest
    * double; one beyond the range of a double is an `IllegalArgumentException`, since an infinity has no JSON form. A
    * field named `__proto__` becomes an own property, as `JSON.parse` makes it, not the object's prototype.
    */
  def toJs(json: Json): js.Any = json match
    case Json.Null    => null
    case Json.Bool(b) => b
    case n: Json.Num =>
      val d = n.toDouble
      if d.isInfinite then throw IllegalArgumentException(s"${n.lexeme} is beyond the range of a JavaScript number")
      d
    case Json.Str(s) => s
    case Json.Arr(es) =>
      val a = new js.Array[js.Any](es.size)
      var i = 0
      while i < es.size do
        a(i) = toJs(es(i))
        i += 1
      a
    case o: Json.Obj =>
      val d = js.Dictionary.empty[js.Any]
      for (k, v) <- o.fields do
        if k == "__proto__" then
          js.Object.defineProperty(
            d.asInstanceOf[js.Object],
            k,
            js.Dynamic.literal(value = toJs(v), writable = true, enumerable = true, configurable = true).asInstanceOf[js.PropertyDescriptor]
          )
        else d(k) = toJs(v)
      d
