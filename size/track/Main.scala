package com.anjunar.scalaee.json.size.track

import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.json.size.track.model.*
import com.anjunar.scalaee.property.resolution.PropertyResolver

/** B-J7 (docs/ARCHITECTURE.md 18.2): `tracked.changes` and `isChanged` on a form model, as a page asks them after an
  * edit: nothing changed, one value, one value in one of twenty lines, a line added. The same source on the JVM
  * (track-jvm, `run`) and on Node.js (track-js, fullLinkJS). Medians of rounds after a warm-up, microseconds per call;
  * numbers for the report (docs/j6/report.md), not golden files.
  */
object Main:
  private var sink: Any = null

  def main(args: Array[String]): Unit =
    val mapper = JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build()
    val view   = View.all[Order]
    val o      = Form.order()
    val t      = mapper.track(o, view)
    println(s"baseline: ${t.baseline.render.length} characters")
    measure("isChanged, nothing changed")(t.isChanged)
    measure("changes, nothing changed")(t.changes)
    o.comment.set("call first")
    println(s"one value: ${t.changes.render}")
    measure("isChanged, one value")(t.isChanged)
    measure("changes, one value")(t.changes)
    t.reset()
    o.lines.snapshot(7).quantity.set(99)
    println(s"one value in a line: ${t.changes.render.length} characters")
    measure("changes, one value in one of 20 lines")(t.changes)
    t.reset()
    val l = Line(); l.id.set(new java.util.UUID(2L, 1L)); l.product.set("new")
    o.lines.add(l)
    measure("changes, a line added")(t.changes)
    measure("reset")(t.reset())

  private def measure(label: String)(body: => Any): Unit =
    val rounds = 30
    val calls  = 200
    val times  = new Array[Double](rounds)
    var w = 0
    while w < 2000 do { sink = body; w += 1 }
    var r = 0
    while r < rounds do
      val start = System.nanoTime()
      var i = 0
      while i < calls do { sink = body; i += 1 }
      times(r) = (System.nanoTime() - start).toDouble / calls / 1000.0
      r += 1
    val sorted = times.sorted
    println(f"$label%-40s median ${sorted(rounds / 2)}%8.2f us, min ${sorted(0)}%8.2f us")
