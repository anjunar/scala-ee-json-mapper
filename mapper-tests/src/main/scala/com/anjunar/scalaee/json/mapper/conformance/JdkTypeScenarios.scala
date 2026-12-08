package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, mapper, outcome, section}
import com.anjunar.scalaee.json.mapper.conformance.PilotScenarios.show
import com.anjunar.scalaee.json.mapper.conformance.model.*

/** 1.1's JDK types (docs/ARCHITECTURE.md 6.4; the Anjunar Stack plan's A-J2): `java.math.BigDecimal` and `BigInteger`,
  * `java.net.URI`, `java.util.Optional`, boxed Java values and arrays other than bytes, written, read, merged and
  * described in schemas. `java.util.Locale` is the JVM's only, so `MapperSuite` tests it.
  */
object JdkTypeScenarios:

  def run(): Unit = section("jdk-types") {
    val t = JdkTypes()
    val written = mapper.write(t)
    line(written.render)
    mapper.bindingOf[JdkTypes].properties.foreach(p => line(s"  ${p.name}: ${p.form}"))

    line("read back what was written:")
    val back = mapper.read[JdkTypes](written)
    line(s"  ${mapper.write(back).render}")
    check("the same document", mapper.write(back) == written)
    check("the arrays are arrays of their element type",
      back.ints.getClass == classOf[Array[Int]] && back.names.getClass == classOf[Array[String]] &&
        back.points.getClass == classOf[Array[Point]])

    line("null for the boxed values and the optionals, [] for the arrays:")
    val cleared = mapper.read[JdkTypes](
      j("{'count': null, 'ratio': null, 'flag': null, 'letter': null, 'optional': null, 'absent': null, 'ints': [], 'points': []}"))
    line(s"  ${mapper.write(cleared).render}")
    check("null is a null box and an empty Optional",
      cleared.count == null && cleared.flag == null && !cleared.optional.isPresent && cleared.ints.isEmpty)

    line("merge: an array changes only where its elements do (9.5)")
    val target = JdkTypes()
    show(mapper.prepare(j("{'ints': [1, 2, 3], 'names': ['a', 'b', 'c'], 'points': [{'x': 1, 'y': 2}, {'x': 3, 'y': 4}]}"), target))
    line("  12.5 is the same number as 12.50: no change, as for BigDecimal")
    show(mapper.prepare(j("{'decimal': 12.5, 'uri': 'https://example.org/a?b=c#d', 'missing': 7, 'optional': 'y'}"), target))

    line("refused values:")
    val refused = Seq(
      "{'uri': 'http://exa mple.org'}",
      "{'uri': 42}",
      "{'decimal': 'twelve'}",
      "{'integer': 1.5}",
      "{'count': 3000000000}",
      "{'letter': 'xy'}",
      "{'ints': [1, 'two']}",
      "{'points': [{'x': 1}]}",
      "{'ints': null}"
    )
    refused.foreach(d => line(s"  $d: ${outcome(mapper.read[JdkTypes](j(d)))}"))

    line("strings for java.math's numbers, as for BigDecimal and BigInt:")
    val fromStrings = mapper.write(mapper.read[JdkTypes](j("{'decimal': '1E+3', 'integer': '-5'}"))).asInstanceOf[Json.Obj]
    line(s"  ${new Json.Obj(fromStrings.fields.take(2)).render}")

    line("an immutable class:")
    val v = mapper.read[JdkValues](j("{'decimal': 0.10, 'uri': 'urn:isbn:0451450523', 'maybe': 4, 'tags': ['x']}"))
    line(s"  ${mapper.write(v).render}")
    line(s"  maybe null: ${mapper.write(mapper.read[JdkValues](j("{'decimal': 1, 'uri': 'a', 'maybe': null, 'tags': []}"))).render}")
    line(s"  maybe left out: ${outcome(mapper.write(mapper.read[JdkValues](j("{'decimal': 1, 'uri': 'a', 'tags': []}"))))}")

    line("schema:")
    line(s"  ${mapper.schema[JdkTypes].render}")
  }
