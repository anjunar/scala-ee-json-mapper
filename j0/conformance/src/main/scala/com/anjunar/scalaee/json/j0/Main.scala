package com.anjunar.scalaee.json.j0

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.validation.ValidatorFactory

/** The conformance program of J0 (docs/ARCHITECTURE.md 21.1): one section per scenario, `=== <name>` and its log,
  * compared with conformance/golden/ on HotSpot, in a native image and on Node.js. The log is ASCII and built from the
  * program's own data only, so that every platform prints the same bytes.
  */
object Log:
  def ascii(s: String): String =
    if s.forall(c => c >= ' ' && c < 127) then s
    else
      val b = new StringBuilder
      s.foreach { c =>
        if c >= ' ' && c < 127 then b += c
        else b ++= "\\u" ++= Integer.toHexString(c.toInt).reverse.padTo(4, '0').reverse
      }
      b.toString
  def line(s: String): Unit                 = s.split("\n", -1).foreach(l => println(ascii(l)))
  def check(label: String, ok: Boolean): Unit = line((if ok then "ok   " else "FAIL ") + label)
  def section(name: String)(body: => Unit): Unit =
    println(s"=== $name")
    try body
    catch case e: Throwable => line(s"FAIL exception ${e.getClass.getName}: ${e.getMessage}")

  def show(pc: PreparedChange[?]): Unit =
    pc.problems.all.foreach(p => line(s"  problem $p"))
    pc.notes.foreach(n => line(s"  note $n"))
    pc.changes.foreach(c => line(s"  plan $c"))
    pc.created.foreach(o => line(s"  created ${PlannedChange.show(o)}"))
    line(s"  rounds ${pc.rounds}, requests ${pc.requests}, empty ${pc.isEmpty}")

/** JSON written with single quotes, for readable scenarios. */
def j(s: String): Json = Json.parse(s.replace('\'', '"'))

/** The mappers the scenarios share: one resolver, one non-cascading factory for the mapper (XR-J1 with public API),
  * one cascading factory for the comparisons of 10.3.
  */
object Setup:
  val resolver = new PropertyResolver
  private val builder = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll)
  val factory = ValidatorFactory.builder.valueAccess(PropertyValues(resolver)).traversal(NoCascade).names(builder.propertyNames).build()
  val cascading = ValidatorFactory.builder.valueAccess(PropertyValues(resolver)).names(builder.propertyNames).build()
  val mapper: JsonMapper = builder.validation(factory.validator).build()
  /** Without validation, as the browser's. */
  val plain: JsonMapper = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).build()

object Main:
  def main(args: Array[String]): Unit =
    JsonScenarios.run()
    BindingScenarios.run()
    MergeScenarios.run()
    ValidationScenarios.run()
    AccessScenarios.run()
