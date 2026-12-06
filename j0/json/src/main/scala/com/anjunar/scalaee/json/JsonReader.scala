package com.anjunar.scalaee.json

import scala.collection.immutable.VectorBuilder

/** RFC 8259, strictly (5.2): no comments, no trailing commas, no single quotes, no NaN; duplicate keys, nesting depth,
  * the length of a number's lexeme and lone surrogates are checked. Recursive descent over the string; the same code on
  * every platform.
  */
private[json] final class JsonReader private (text: String, limits: Limits):
  private var pos = 0

  private def fail(reason: String, at: Int = pos): Nothing =
    var line = 1
    var col  = 1
    var i    = 0
    while i < at && i < text.length do
      if text.charAt(i) == '\n' then { line += 1; col = 1 }
      else col += 1
      i += 1
    throw new JsonSyntaxException(reason, line, col)

  private def skipWs(): Unit =
    while pos < text.length && { val c = text.charAt(pos); c == ' ' || c == '\t' || c == '\n' || c == '\r' } do pos += 1

  def document(): Json =
    skipWs()
    val v = value(0)
    skipWs()
    if pos != text.length then fail("unexpected text after the value")
    v

  private def value(depth: Int): Json =
    if pos >= text.length then fail("unexpected end of input")
    text.charAt(pos) match
      case '{' => obj(depth + 1)
      case '[' => arr(depth + 1)
      case '"' => Json.Str(string())
      case 't' => literal("true", Json.Bool(true))
      case 'f' => literal("false", Json.Bool(false))
      case 'n' => literal("null", Json.Null)
      case c if c == '-' || (c >= '0' && c <= '9') => number()
      case c => fail(s"unexpected character '${printable(c)}'")

  private def printable(c: Char): String = if c < ' ' then f"\\u${c.toInt}%04x" else c.toString

  private def literal(word: String, result: Json): Json =
    if text.startsWith(word, pos) then { pos += word.length; result }
    else fail("invalid literal")

  private def checkDepth(depth: Int): Unit =
    if depth > limits.maxDepth then fail(s"nesting deeper than ${limits.maxDepth}")

  private def obj(depth: Int): Json =
    checkDepth(depth)
    pos += 1
    val fields = new VectorBuilder[(String, Json)]
    var seen: java.util.HashSet[String] = null
    skipWs()
    if pos < text.length && text.charAt(pos) == '}' then { pos += 1; return Json.Obj.empty }
    var more = true
    while more do
      skipWs()
      if pos >= text.length || text.charAt(pos) != '"' then fail("expected a string as the key")
      val keyAt = pos
      val key   = string()
      if limits.rejectDuplicateKeys then
        if seen == null then seen = new java.util.HashSet[String]()
        if !seen.add(key) then fail(s"duplicate key \"$key\"", keyAt)
      skipWs()
      if pos >= text.length || text.charAt(pos) != ':' then fail("expected ':'")
      pos += 1
      skipWs()
      fields += key -> value(depth)
      skipWs()
      if pos >= text.length then fail("unexpected end of input in an object")
      text.charAt(pos) match
        case ',' => pos += 1
        case '}' => pos += 1; more = false
        case _   => fail("expected ',' or '}'")
    new Json.Obj(fields.result())

  private def arr(depth: Int): Json =
    checkDepth(depth)
    pos += 1
    val elements = new VectorBuilder[Json]
    skipWs()
    if pos < text.length && text.charAt(pos) == ']' then { pos += 1; return Json.Arr(Vector.empty) }
    var more = true
    while more do
      skipWs()
      elements += value(depth)
      skipWs()
      if pos >= text.length then fail("unexpected end of input in an array")
      text.charAt(pos) match
        case ',' => pos += 1
        case ']' => pos += 1; more = false
        case _   => fail("expected ',' or ']'")
    Json.Arr(elements.result())

  private def string(): String =
    pos += 1
    val start = pos
    // Fast path: no escape before the closing quote.
    while pos < text.length && { val c = text.charAt(pos); c != '"' && c != '\\' && c >= ' ' && !Character.isSurrogate(c) } do pos += 1
    if pos < text.length && text.charAt(pos) == '"' then
      val s = text.substring(start, pos)
      pos += 1
      return s
    val b = new java.lang.StringBuilder(pos - start + 16)
    b.append(text, start, pos)
    while true do
      if pos >= text.length then fail("unterminated string")
      val c = text.charAt(pos)
      if c == '"' then
        pos += 1
        return b.toString
      else if c == '\\' then
        pos += 1
        if pos >= text.length then fail("unterminated escape")
        text.charAt(pos) match
          case '"'  => b.append('"')
          case '\\' => b.append('\\')
          case '/'  => b.append('/')
          case 'b'  => b.append('\b')
          case 'f'  => b.append('\f')
          case 'n'  => b.append('\n')
          case 'r'  => b.append('\r')
          case 't'  => b.append('\t')
          case 'u'  =>
            val u = hex4(pos + 1)
            pos += 4
            if Character.isHighSurrogate(u) then
              if pos + 6 < text.length && text.charAt(pos + 1) == '\\' && text.charAt(pos + 2) == 'u' then
                val low = hex4(pos + 3)
                if !Character.isLowSurrogate(low) then fail("a high surrogate without a low one")
                b.append(u).append(low)
                pos += 6
              else fail("a high surrogate without a low one")
            else if Character.isLowSurrogate(u) then fail("a low surrogate without a high one")
            else b.append(u)
          case _ => fail("invalid escape")
        pos += 1
      else if c < ' ' then fail("a control character in a string")
      else if Character.isHighSurrogate(c) then
        if pos + 1 < text.length && Character.isLowSurrogate(text.charAt(pos + 1)) then
          b.append(c).append(text.charAt(pos + 1))
          pos += 2
        else fail("a lone surrogate")
      else if Character.isLowSurrogate(c) then fail("a lone surrogate")
      else
        b.append(c)
        pos += 1
    throw new IllegalStateException

  private def hex4(at: Int): Char =
    if at + 4 > text.length then fail("truncated \\u escape", at)
    var v = 0
    var i = at
    while i < at + 4 do
      val d = Character.digit(text.charAt(i), 16)
      if d < 0 then fail("invalid \\u escape", i)
      v = v * 16 + d
      i += 1
    v.toChar

  private def number(): Json =
    val start = pos
    if text.charAt(pos) == '-' then pos += 1
    if pos >= text.length then fail("a number without digits")
    if text.charAt(pos) == '0' then pos += 1
    else if text.charAt(pos) >= '1' && text.charAt(pos) <= '9' then digits()
    else fail("a number without digits")
    if pos < text.length && text.charAt(pos) == '.' then
      pos += 1
      if !(pos < text.length && isDigit(text.charAt(pos))) then fail("a fraction without digits")
      digits()
    if pos < text.length && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E') then
      pos += 1
      if pos < text.length && (text.charAt(pos) == '+' || text.charAt(pos) == '-') then pos += 1
      if !(pos < text.length && isDigit(text.charAt(pos))) then fail("an exponent without digits")
      digits()
    if pos - start > limits.maxNumberLength then fail(s"a number longer than ${limits.maxNumberLength} characters", start)
    Json.Num(text.substring(start, pos))

  private def isDigit(c: Char): Boolean = c >= '0' && c <= '9'
  private def digits(): Unit = while pos < text.length && isDigit(text.charAt(pos)) do pos += 1

private[json] object JsonReader:
  def parse(text: String, limits: Limits): Json = new JsonReader(text, limits).document()
