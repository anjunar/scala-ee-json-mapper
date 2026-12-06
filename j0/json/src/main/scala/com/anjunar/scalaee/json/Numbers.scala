package com.anjunar.scalaee.json

import java.math.{BigDecimal as JBigDecimal, MathContext, RoundingMode}

/** Number text that is the same on every platform (17; A-J3). `Double.toString` gives `1.0` on the JVM and `1` in
  * JavaScript, so floating-point numbers are formatted here: the shortest decimal that reads back to the same value,
  * written in ECMAScript's Number::toString notation, which is also what `JSON.stringify` writes. Each platform finds
  * the digits with its own fast formatter (NumbersPlatform); exactDouble is the slow, shared reference they are checked
  * against.
  */
object Numbers:
  /** `NaN` and the infinities have no JSON form: an `IllegalArgumentException`. Each platform formats
    * (NumbersPlatform): the JDK's shortest digits on the JVM, String(d) on Scala.js; both checked against exactDouble by
    * the J0 bench and probe.
    */
  def formatDouble(d: Double): String =
    if d.isNaN || d.isInfinite then throw IllegalArgumentException(s"$d has no JSON form")
    if d == 0.0 then return if 1.0 / d < 0 then "-0" else "0"
    NumbersPlatform.shortest(d)

  /** The shared algorithm for a finite double other than zero: the reference the J0 bench and probe compare the
    * platforms' own formatters with (NumbersPlatform). Slow: BigDecimal rounding to 1, 2, … digits.
    */
  def exactDouble(d: Double): String =
    val exact = new JBigDecimal(d)
    var p     = 1
    while p <= 17 do
      val candidate = exact.round(new MathContext(p, RoundingMode.HALF_EVEN))
      if java.lang.Double.parseDouble(candidate.toString) == d then return ecma(candidate)
      p += 1
    ecma(exact.round(new MathContext(17, RoundingMode.HALF_EVEN)))

  def formatFloat(f: Float): String =
    if f.isNaN || f.isInfinite then throw IllegalArgumentException(s"$f has no JSON form")
    if f == 0.0f then return if 1.0f / f < 0 then "-0" else "0"
    val exact = new JBigDecimal(f.toDouble)
    var p     = 1
    while p <= 9 do
      val candidate = exact.round(new MathContext(p, RoundingMode.HALF_EVEN))
      if java.lang.Float.parseFloat(candidate.toString) == f then return ecma(candidate)
      p += 1
    ecma(exact.round(new MathContext(9, RoundingMode.HALF_EVEN)))

  /** ECMAScript's notation for a decimal, for NumbersPlatform. */
  private[json] def notation(v: JBigDecimal): String = ecma(v)

  /** ECMAScript Number::toString for a decimal `v` (ECMA-262, 6.1.6.1.20): digits `s` (k of them), exponent `n` with
    * `v = s × 10^(n−k)`.
    */
  private def ecma(v: JBigDecimal): String =
    val stripped = v.stripTrailingZeros
    val negative = stripped.signum < 0
    val s        = stripped.unscaledValue.abs.toString
    val k        = s.length
    val n        = k - stripped.scale
    val b        = new java.lang.StringBuilder(32)
    if negative then b.append('-')
    if k <= n && n <= 21 then
      b.append(s)
      var i = 0
      while i < n - k do { b.append('0'); i += 1 }
    else if 0 < n && n <= 21 then b.append(s, 0, n).append('.').append(s, n, k)
    else if -6 < n && n <= 0 then
      b.append("0.")
      var i = 0
      while i < -n do { b.append('0'); i += 1 }
      b.append(s)
    else
      val e = n - 1
      b.append(s.charAt(0))
      if k > 1 then b.append('.').append(s, 1, k)
      b.append('e').append(if e >= 0 then '+' else '-').append(math.abs(e))
    b.toString

  /** Whether `lexeme` is an integer in RFC 8259's grammar: no fraction, no exponent. */
  def isIntegerLexeme(lexeme: String): Boolean =
    var i = 0
    while i < lexeme.length do
      val c = lexeme.charAt(i)
      if c == '.' || c == 'e' || c == 'E' then return false
      i += 1
    true
