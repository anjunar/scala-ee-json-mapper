package com.anjunar.scalaee.json.mapper.bench

import java.lang.management.ManagementFactory
import java.util
import java.util.UUID

import com.anjunar.json.mapper.EntityLoader
import com.anjunar.json.mapper.JsonMapper as OldMapper
import com.anjunar.json.mapper.intermediate.JsonParser
import com.anjunar.scala.universe.TypeResolver
import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.bench.Bench.*
import com.anjunar.scalaee.json.mapper.bench.model.*
import com.anjunar.scalaee.json.mapper.bench.old.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.resolution.PropertyResolver
import jakarta.validation.executable.ExecutableValidator
import jakarta.validation.metadata.BeanDescriptor
import jakarta.validation.{ConstraintViolation, Validator}

/** The budget of phase J3 (docs/ARCHITECTURE.md 18.2), B-J2: `prepare` + `apply` no slower than json-mapper 1.2.0's
  * `deserialize`, on the document of B-J1 (a page of 50 posts), from its text, as both are called by a service. Two
  * cases: creating the page from the document, and merging the document into the page it was written from, which asks
  * for nothing. The old mapper needs a `Validator` to read; it gets one that finds nothing, as its tests use. It reads
  * every object with an `id` as a reference through its `EntityLoader`: for creating it gets a loader that answers with
  * a new object with that id, for merging one that answers from a map of the page's objects, cheaper than any loader
  * of a service.
  *
  * Medians of interleaved rounds after a warm-up; allocation from com.sun.management.ThreadMXBean. Numbers for the
  * report (docs/j3/report.md), not golden files.
  */
object ReadBench:
  private val threads   = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]
  private var sink: Any = null

  private val noValidation: Validator = new Validator:
    def validate[T](obj: T, groups: Class[?]*): util.Set[ConstraintViolation[T]]                                   = util.Collections.emptySet()
    def validateProperty[T](obj: T, propertyName: String, groups: Class[?]*): util.Set[ConstraintViolation[T]]       = util.Collections.emptySet()
    def validateValue[T](beanType: Class[T], propertyName: String, value: Any, groups: Class[?]*): util.Set[ConstraintViolation[T]] =
      util.Collections.emptySet()
    def getConstraintsForClass(clazz: Class[?]): BeanDescriptor = null
    def unwrap[T](clazz: Class[T]): T                           = null.asInstanceOf[T]
    def forExecutables(): ExecutableValidator                   = null

  def main(args: Array[String]): Unit =
    val mapper  = JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build()
    val fresh: EntityLoader = (id, c) =>
      if c == classOf[UserDto] then { val u = new UserDto; u.id = id; u }
      else if c == classOf[PostDto] then { val p = new PostDto; p.id = id; p }
      else null
    val old     = new OldMapper(Some(noValidation), fresh)
    val oldType = TypeResolver.resolve(classOf[PageDto])
    val text    = old.serialize(oldPage(), oldType)
    val newText = mapper.write(plainPage()).render
    val heldNow = heldPage()
    val dtoNow  = old.deserialize(JsonParser.parse(text), new PageDto, oldType).asInstanceOf[PageDto]
    val byId    = new util.HashMap[UUID, AnyRef]()
    dtoNow.items.forEach { p => byId.put(p.id, p); byId.put(p.author.id, p.author) }
    val into    = new OldMapper(Some(noValidation), (id, _) => byId.get(id))

    println(s"java ${System.getProperty("java.version")}, ${System.getProperty("java.vm.name")}; page of $posts posts, ${text.length} chars")
    val created = mapper.prepareNew[Page](Json.parse(newText)).apply().target
    println(s"created from the document, written again: the same ${mapper.write(created) == Json.parse(newText)}; " +
      s"holders: the same ${mapper.write(mapper.read[HeldPage](Json.parse(newText))) == Json.parse(newText)}")
    val own = mapper.prepare(Json.parse(newText), heldNow)
    println(s"merging the page's own document: ${own.changes.size} changes, ${own.notes.size} notes; " +
      s"the old mapper read ${dtoNow.items.size} posts back, ${byId.size} objects with an id")

    val tasks = Vector(
      Bench.Task("json-mapper 1.2.0, parse + deserialize into a new page", () => old.deserialize(JsonParser.parse(text), new PageDto, oldType)),
      Bench.Task("new, parse + prepareNew + apply, constructor vars", () => mapper.prepareNew[Page](Json.parse(newText)).apply()),
      Bench.Task("new, parse + prepareNew + apply, holders", () => mapper.prepareNew[HeldPage](Json.parse(newText)).apply()),
      Bench.Task("json-mapper 1.2.0, parse + deserialize into the page", () => into.deserialize(JsonParser.parse(text), dtoNow, oldType)),
      Bench.Task("new, parse + prepare + apply into the page, holders", () => mapper.prepare(Json.parse(newText), heldNow).apply()),
      Bench.Task("new, prepare + apply into the page, tree given", () => mapper.prepare(sink2, heldNow).apply()),
      Bench.Task("parse only, new JSON layer", () => Json.parse(newText)),
      Bench.Task("parse only, json-mapper 1.2.0", () => JsonParser.parse(text))
    )
    sink2 = Json.parse(newText)
    val ops       = 200
    val rounds    = 15
    val warmUntil = System.nanoTime() + 8_000_000_000L
    while System.nanoTime() < warmUntil do tasks.foreach(t => sink = t.body())
    val times = Array.fill(tasks.size)(new Array[Double](rounds))
    for r <- 0 until rounds; (t, k) <- tasks.zipWithIndex do
      val t0 = System.nanoTime()
      var i  = 0
      while i < ops do { sink = t.body(); i += 1 }
      times(k)(r) = (System.nanoTime() - t0) / 1000.0 / ops
    val bytes = tasks.map { t =>
      val a0 = threads.getCurrentThreadAllocatedBytes
      var i  = 0
      while i < ops do { sink = t.body(); i += 1 }
      (threads.getCurrentThreadAllocatedBytes - a0).toDouble / ops
    }
    def median(k: Int) = times(k).sorted.apply(rounds / 2)
    println(f"${"task"}%-58s ${"us/op"}%10s ${"bytes/op"}%12s")
    for (t, k) <- tasks.zipWithIndex do println(f"${t.label}%-58s ${median(k)}%10.1f ${bytes(k)}%12.0f")
    println(f"B-J2: creating ${median(1) / median(0)}%.2f times json-mapper 1.2.0's time (holders ${median(2) / median(0)}%.2f); " +
      f"merging into the page ${median(4) / median(3)}%.2f")
    if sink == null then println("")

  private var sink2: Json = Json.Null
