package com.anjunar.scalaee.json

import java.math.{BigDecimal as JBigDecimal, MathContext, RoundingMode}

/** Number text that is the same on every platform (docs/ARCHITECTURE.md 5.3, 17).
  *
  * `Double.toString` gives `1.0` on the JVM and `1` in JavaScript, so floating-point numbers are formatted here: the
  * shortest decimal that reads back to the same value, in ECMAScript's `Number::toString` notation, which is also what
  * `JSON.stringify` writes. Each platform finds the digits with its own fast formatter: the JDK's shortest digits on the
  * JVM, `String(d)` on Scala.js. [[exactDouble]] is the slow, shared reference both are tested against.
  */
object Numbers:

  /** The shortest decimal that reads back as `d`, in ECMAScript's notation: `1`, `0.1`, `1e+21`, `5e-324`, `-0`. An
    * `IllegalArgumentException` for `NaN` and the infinities, which have no JSON form.
    */
  def formatDouble(d: Double): String =
    if d.isNaN || d.isInfinite then throw IllegalArgumentException(s"$d has no JSON form")
    if d == 0.0 then return if 1.0 / d < 0 then "-0" else "0"
    NumbersPlatform.shortest(d)

  /** As [[formatDouble]], for the shortest decimal that reads back as the `Float` `f` (`0.1f` is `0.1`). */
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

  /** The reference algorithm for [[formatDouble]], shared by every platform and slow: the exact value of `d` rounded to
    * 1, 2, … 17 significant digits until it reads back as `d`. The tests compare each platform's formatter with it.
    */
  def exactDouble(d: Double): String =
    if d.isNaN || d.isInfinite then throw IllegalArgumentException(s"$d has no JSON form")
    if d == 0.0 then return if 1.0 / d < 0 then "-0" else "0"
    val exact = new JBigDecimal(d)
    var p     = 1
    while p <= 17 do
      val candidate = exact.round(new MathContext(p, RoundingMode.HALF_EVEN))
      if java.lang.Double.parseDouble(candidate.toString) == d then return ecma(candidate)
      p += 1
    ecma(exact.round(new MathContext(17, RoundingMode.HALF_EVEN)))

  /** Whether `lexeme` has neither a fraction nor an exponent. Meaningful for valid lexemes only. */
  def isIntegerLexeme(lexeme: String): Boolean =
    var i = 0
    while i < lexeme.length do
      val c = lexeme.charAt(i)
      if c == '.' || c == 'e' || c == 'E' then return false
      i += 1
    true

  /** Whether `s` is a number in RFC 8259's grammar: `-?(0|[1-9][0-9]*)(\.[0-9]+)?([eE][+-]?[0-9]+)?`. */
  def isValidLexeme(s: String): Boolean =
    val n = s.length
    var i = 0
    def digit(at: Int): Boolean = at < n && s.charAt(at) >= '0' && s.charAt(at) <= '9'
    def digits(): Boolean =
      if !digit(i) then false
      else
        while digit(i) do i += 1
        true
    if i < n && s.charAt(i) == '-' then i += 1
    if !digit(i) then return false
    if s.charAt(i) == '0' then i += 1 else digits()
    if i < n && s.charAt(i) == '.' then
      i += 1
      if !digits() then return false
    if i < n && (s.charAt(i) == 'e' || s.charAt(i) == 'E') then
      i += 1
      if i < n && (s.charAt(i) == '+' || s.charAt(i) == '-') then i += 1
      if !digits() then return false
    i == n

  /** A valid lexeme as `0.digits × 10^exponent` with no leading or trailing zero in `digits`; zero (of either sign) as
    * signum 0. Exact for any lexeme, whatever the size of its exponent.
    */
  private final case class Decimal(signum: Int, digits: String, exponent: BigInt)

  private val zero = Decimal(0, "", BigInt(0))

  private def decimal(lexeme: String): Decimal =
    val negative = lexeme.startsWith("-")
    var i        = if negative then 1 else 0
    val intStart = i
    while i < lexeme.length && lexeme.charAt(i) >= '0' && lexeme.charAt(i) <= '9' do i += 1
    val intDigits = lexeme.substring(intStart, i)
    var fracDigits = ""
    if i < lexeme.length && lexeme.charAt(i) == '.' then
      val fracStart = i + 1
      i = fracStart
      while i < lexeme.length && lexeme.charAt(i) >= '0' && lexeme.charAt(i) <= '9' do i += 1
      fracDigits = lexeme.substring(fracStart, i)
    val exp10 =
      if i < lexeme.length then
        val e = lexeme.substring(i + 1)
        BigInt(if e.startsWith("+") then e.substring(1) else e)
      else BigInt(0)
    val all     = intDigits + fracDigits
    var leading = 0
    while leading < all.length && all.charAt(leading) == '0' do leading += 1
    if leading == all.length then zero
    else
      var end = all.length
      while all.charAt(end - 1) == '0' do end -= 1
      Decimal(if negative then -1 else 1, all.substring(leading, end), exp10 + (intDigits.length - leading))

  /** Whether two valid lexemes denote the same decimal number. */
  private[json] def sameDecimal(a: String, b: String): Boolean = decimal(a) == decimal(b)

  /** A hash that agrees with [[sameDecimal]]. */
  private[json] def decimalHash(lexeme: String): Int =
    val d = decimal(lexeme)
    if d.signum == 0 then 0 else (d.signum * 31 + d.digits.hashCode) * 31 + d.exponent.hashCode

  /** ECMAScript's notation for a decimal, for NumbersPlatform. */
  private[json] def notation(v: JBigDecimal): String = ecma(v)

  /** ECMAScript `Number::toString` for a decimal `v` (ECMA-262, 6.1.6.1.20): digits `s` (k of them), exponent `n` with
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
      while i < n - k do
        b.append('0')
        i += 1
    else if 0 < n && n <= 21 then b.append(s, 0, n).append('.').append(s, n, k)
    else if -6 < n && n <= 0 then
      b.append("0.")
      var i = 0
      while i < -n do
        b.append('0')
        i += 1
      b.append(s)
    else
      val e = n - 1
      b.append(s.charAt(0))
      if k > 1 then b.append('.').append(s, 1, k)
      b.append('e').append(if e >= 0 then '+' else '-').append(math.abs(e))
    b.toString
