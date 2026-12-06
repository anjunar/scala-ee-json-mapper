package com.anjunar.scalaee.json

import scala.collection.immutable.VectorBuilder

/** RFC 8259, strictly (docs/ARCHITECTURE.md 5.2): no comments, no trailing commas, no single quotes, no `NaN`, no byte
  * order mark, only space, tab, line feed and carriage return as white space. Duplicate keys, the nesting depth, the
  * length of a number's lexeme and lone surrogates are checked. Recursive descent over the string, one instance per
  * call; the same code on every platform.
  */
private[json] final class JsonReader private (text: String, limits: Limits):
  private var pos = 0

  private def fail(reason: String, at: Int = pos): Nothing =
    var line = 1
    var col  = 1
    var i    = 0
    while i < at && i < text.length do
      if text.charAt(i) == '\n' then
        line += 1
        col = 1
      else col += 1
      i += 1
    throw new JsonSyntaxException(reason, line, col, at)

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
      case '{'                                     => obj(depth + 1)
      case '['                                     => arr(depth + 1)
      case '"'                                     => Json.Str(string())
      case 't'                                     => literal("true", Json.True)
      case 'f'                                     => literal("false", Json.False)
      case 'n'                                     => literal("null", Json.Null)
      case c if c == '-' || (c >= '0' && c <= '9') => number()
      case c                                       => fail(s"unexpected character ${printable(c)}")

  private def printable(c: Char): String =
    if c >= ' ' && c < 0x7f then s"'$c'"
    else "U+" + Integer.toHexString(c).toUpperCase.reverse.padTo(4, '0').reverse

  private def literal(word: String, result: Json): Json =
    if text.startsWith(word, pos) then
      pos += word.length
      result
    else fail("invalid literal")

  private def checkDepth(depth: Int): Unit =
    if depth > limits.maxDepth then fail(s"nesting deeper than ${limits.maxDepth}")

  private def obj(depth: Int): Json =
    checkDepth(depth)
    pos += 1
    skipWs()
    if pos < text.length && text.charAt(pos) == '}' then
      pos += 1
      return Json.Obj.empty
    val fields                          = new VectorBuilder[(String, Json)]
    var seen: java.util.HashSet[String] = null
    var more                            = true
    while more do
      skipWs()
      if pos >= text.length then fail("unexpected end of input in an object")
      if text.charAt(pos) != '"' then fail("expected a string as the key")
      val keyAt = pos
      val key   = string()
      if limits.rejectDuplicateKeys then
        if seen == null then seen = new java.util.HashSet[String]()
        if !seen.add(key) then fail("duplicate key", keyAt)
      skipWs()
      if pos >= text.length || text.charAt(pos) != ':' then fail("expected ':'")
      pos += 1
      skipWs()
      fields += key -> value(depth)
      skipWs()
      if pos >= text.length then fail("unexpected end of input in an object")
      text.charAt(pos) match
        case ',' => pos += 1
        case '}' =>
          pos += 1
          more = false
        case _ => fail("expected ',' or '}'")
    new Json.Obj(fields.result(), limits.rejectDuplicateKeys)

  private def arr(depth: Int): Json =
    checkDepth(depth)
    pos += 1
    skipWs()
    if pos < text.length && text.charAt(pos) == ']' then
      pos += 1
      return Json.Arr.empty
    val elements = new VectorBuilder[Json]
    var more     = true
    while more do
      skipWs()
      elements += value(depth)
      skipWs()
      if pos >= text.length then fail("unexpected end of input in an array")
      text.charAt(pos) match
        case ',' => pos += 1
        case ']' =>
          pos += 1
          more = false
        case _ => fail("expected ',' or ']'")
    Json.Arr(elements.result())

  private def string(): String =
    pos += 1
    val start = pos
    // Fast path: no escape, control character or surrogate before the closing quote.
    while pos < text.length && {
        val c = text.charAt(pos); c != '"' && c != '\\' && c >= ' ' && !Character.isSurrogate(c)
      }
    do pos += 1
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
        val escapeAt = pos
        pos += 1
        if pos >= text.length then fail("unterminated string")
        text.charAt(pos) match
          case '"'  => b.append('"')
          case '\\' => b.append('\\')
          case '/'  => b.append('/')
          case 'b'  => b.append('\b')
          case 'f'  => b.append('\f')
          case 'n'  => b.append('\n')
          case 'r'  => b.append('\r')
          case 't'  => b.append('\t')
          case 'u' =>
            val u = hex4(pos + 1)
            pos += 4
            if Character.isHighSurrogate(u) then
              if pos + 6 < text.length && text.charAt(pos + 1) == '\\' && text.charAt(pos + 2) == 'u' then
                val low = hex4(pos + 3)
                if !Character.isLowSurrogate(low) then fail("a lone surrogate", escapeAt)
                b.append(u).append(low)
                pos += 6
              else fail("a lone surrogate", escapeAt)
            else if Character.isLowSurrogate(u) then fail("a lone surrogate", escapeAt)
            else b.append(u)
          case _ => fail("invalid escape", escapeAt)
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
    var v = 0
    var i = at
    while i < at + 4 do
      if i >= text.length then fail("unterminated string", i)
      val c = text.charAt(i)
      val d =
        if c >= '0' && c <= '9' then c - '0'
        else if c >= 'a' && c <= 'f' then c - 'a' + 10
        else if c >= 'A' && c <= 'F' then c - 'A' + 10
        else fail("invalid \\u escape", i)
      v = v * 16 + d
      i += 1
    v.toChar

  private def number(): Json =
    val start = pos
    if text.charAt(pos) == '-' then pos += 1
    if pos >= text.length || !isDigit(text.charAt(pos)) then fail("a number without digits")
    if text.charAt(pos) == '0' then
      pos += 1
      if pos < text.length && isDigit(text.charAt(pos)) then fail("a leading zero", start)
    else digits()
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
    Json.Num.unchecked(text.substring(start, pos))

  private def isDigit(c: Char): Boolean = c >= '0' && c <= '9'

  private def digits(): Unit = while pos < text.length && isDigit(text.charAt(pos)) do pos += 1

private[json] object JsonReader:
  def parse(text: String, limits: Limits): Json = new JsonReader(text, limits).document()
