package com.anjunar.scalaee.json

/** Compact by default, indented on request (5.3). Escapes what RFC 8259 requires and writes everything else as it is;
  * fields in the tree's order. The same tree gives the same text on every platform.
  */
private[json] object JsonWriter:
  def render(json: Json, indent: Int): String =
    val b = new java.lang.StringBuilder(256)
    write(b, json, indent, 0)
    b.toString

  private def newline(b: java.lang.StringBuilder, indent: Int, level: Int): Unit =
    if indent > 0 then
      b.append('\n')
      var i = 0
      while i < indent * level do { b.append(' '); i += 1 }

  private def write(b: java.lang.StringBuilder, json: Json, indent: Int, level: Int): Unit = json match
    case Json.Null        => b.append("null")
    case Json.Bool(v)     => b.append(if v then "true" else "false")
    case n: Json.Num      => b.append(n.lexeme)
    case Json.Str(s)      => string(b, s)
    case Json.Arr(es)     =>
      if es.isEmpty then b.append("[]")
      else
        b.append('[')
        var first = true
        for e <- es do
          if !first then b.append(',')
          first = false
          newline(b, indent, level + 1)
          write(b, e, indent, level + 1)
        newline(b, indent, level)
        b.append(']')
    case o: Json.Obj =>
      if o.fields.isEmpty then b.append("{}")
      else
        b.append('{')
        var first = true
        for (k, v) <- o.fields do
          if !first then b.append(',')
          first = false
          newline(b, indent, level + 1)
          string(b, k)
          b.append(if indent > 0 then ": " else ":")
          write(b, v, indent, level + 1)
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
      i += 1
    b.append(s, start, s.length)
    b.append('"')
