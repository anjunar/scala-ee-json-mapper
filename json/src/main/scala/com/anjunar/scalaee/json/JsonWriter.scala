package com.anjunar.scalaee.json

/** Compact by default, indented on request (docs/ARCHITECTURE.md 5.3). Escapes what RFC 8259 requires (the quote, the
  * backslash, the control characters) and writes everything else as it is; fields in the tree's order; numbers as their
  * lexemes. The same tree gives the same text on every platform. A string with a lone surrogate has no JSON form: an
  * `IllegalArgumentException`.
  */
private[json] object JsonWriter:
  def render(json: Json, indent: Int): String =
    val b = new java.lang.StringBuilder(256)
    write(b, json, indent)
    b.toString

  def write(b: java.lang.StringBuilder, json: Json, indent: Int): Unit =
    if indent < 0 then throw IllegalArgumentException(s"indent must not be negative, not $indent")
    value(b, json, indent, 0)

  private def newline(b: java.lang.StringBuilder, indent: Int, level: Int): Unit =
    if indent > 0 then
      b.append('\n')
      var i = 0
      while i < indent * level do
        b.append(' ')
        i += 1

  private def value(b: java.lang.StringBuilder, json: Json, indent: Int, level: Int): Unit = json match
    case Json.Null    => b.append("null")
    case Json.Bool(v) => b.append(if v then "true" else "false")
    case n: Json.Num  => b.append(n.lexeme)
    case Json.Str(s)  => string(b, s)
    case Json.Arr(es) =>
      if es.isEmpty then b.append("[]")
      else
        b.append('[')
        var i = 0
        while i < es.size do
          if i > 0 then b.append(',')
          newline(b, indent, level + 1)
          value(b, es(i), indent, level + 1)
          i += 1
        newline(b, indent, level)
        b.append(']')
    case o: Json.Obj =>
      val fs = o.fields
      if fs.isEmpty then b.append("{}")
      else
        b.append('{')
        var i = 0
        while i < fs.size do
          if i > 0 then b.append(',')
          newline(b, indent, level + 1)
          val f = fs(i)
          string(b, f._1)
          b.append(if indent > 0 then ": " else ":")
          value(b, f._2, indent, level + 1)
          i += 1
        newline(b, indent, level)
        b.append('}')

  private val hex = "0123456789abcdef"

  def string(b: java.lang.StringBuilder, s: String): Unit =
    b.append('"')
    var i     = 0
    var start = 0
    while i < s.length do
      val c = s.charAt(i)
      if c == '"' || c == '\\' || c < ' ' then
        b.append(s, start, i)
        c match
          case '"'  => b.append("\\\"")
          case '\\' => b.append("\\\\")
          case '\n' => b.append("\\n")
          case '\r' => b.append("\\r")
          case '\t' => b.append("\\t")
          case '\b' => b.append("\\b")
          case '\f' => b.append("\\f")
          case _    => b.append("\\u00").append(hex.charAt(c >> 4)).append(hex.charAt(c & 0xf))
        start = i + 1
      else if Character.isSurrogate(c) then
        if Character.isHighSurrogate(c) && i + 1 < s.length && Character.isLowSurrogate(s.charAt(i + 1)) then i += 1
        else throw IllegalArgumentException(s"a string with a lone surrogate at index $i has no JSON form")
      i += 1
    b.append(s, start, s.length)
    b.append('"')
