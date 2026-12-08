package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.{Json, JsonSyntaxException}
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, mapper, outcome, resolver, section}
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl

/** 1.1's messages (docs/ARCHITECTURE.md 14.2; the Anjunar Stack plan's A-J5): every problem and note has the parameters
  * its message is made of, and a builder's `ProblemMessages` gives the messages in another language, German here. The
  * log is ASCII: what is not is written as `\\uXXXX`.
  */
object MessageScenarios:
  private val document = "{'name': 5, 'age': 'x', 'nicknames': [1, 'a'], 'location': {'x': '1'}, 'e_mail': false, 'big': 1.5}"

  def run(): Unit = section("messages") {
    val german = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).messages(ProblemMessages.german).build()
    val strict = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).messages(ProblemMessages.german)
      .inputRules(InputRules.strict).build()
    def each(r: PreparedChange[?]): Unit =
      r.problems.all.foreach(p => line(s"  ${p.pathText} ${p.code}: ${p.message}"))
      r.notes.foreach(n => line(s"  note ${n.pathText} ${n.code}: ${n.message} ${parameters(n.parameters)}"))

    line("the parameters of each problem, from which a client builds its own text:")
    val english = mapper.prepareNew[Person](j(document))
    english.problems.all.foreach(p => line(s"  ${p.toJson.render}"))

    line("the same document, German by the builder:")
    val inGerman = german.prepareNew[Person](j(document))
    each(inGerman)
    check("the same codes and parameters in either language",
      inGerman.problems.all.map(p => (p.path, p.code, p.parameters)) == english.problems.all.map(p => (p.path, p.code, p.parameters)))

    line("more problems, German:")
    line(s"  ${outcome(german.read[Customer](j("[1]")))}")
    line(s"  ${outcome(german.read[Customer](Json.Null))}")
    line(s"  ${outcome(german.read[Shape](j("{'@type': 'Hexagon'}")))}")
    line(s"  ${outcome(german.read[Shape](j("{'radius': 1}")))}")
    line(s"  ${outcome(german.read[Coupon](j("{'percent': 5}")))}")
    line(s"  ${outcome(german.read[Discount](j("{'rate': {'value': 150}}")))}")
    line(s"  ${outcome(german.read[Map[Int, String]](j("{'x': 'a'}")))}")
    line(s"  ${outcome(german.read[Role](j("'Boss'")))}")
    line(s"  ${outcome(german.read[Int](j("99999999999")))}")
    line(s"  ${outcome(german.read[List[Int]](j("{'a': 1}")))}")

    line("strict rules, German:")
    line(s"  ${outcome(strict.merge(j("{'shoe': 42}"), Main.customer()))}")
    line(s"  ${outcome(strict.merge(j("{'name': 'N', 'email': 'e'}"), Main.customer(), View[Customer](_.name)))}")
    line(s"  ${outcome(strict.merge(j("{'tags': null}"), Main.customer()))}")

    line("notes, German:")
    each(german.prepare(j("{'shoe': 42, 'email': 'e', 'tags': null}"), Main.customer(), View[Customer](_.name, _.tags)))

    line("write and patch, German:")
    line(s"  ${outcome(german.write(Point(Double.NaN, 1)))}")
    line(s"  ${outcome(german.patch[Customer](j("{'name': 5, 'shoe': 1}")))}")

    line("afterwards, as a glue does per request:")
    val problems = mapper.prepareNew[Coupon](j("{}")).problems
    line(s"  ${problems.in(ProblemMessages.german).toJson.render}")
    val syntax =
      try { Json.parse("{\"a\": }"); Problems.none }
      catch case e: JsonSyntaxException => Problems.of(e).in(german.messages)
    line(s"  ${syntax.toJson.render}")
    val violation = new Problem(Vector("title"), "constraint", "must not be blank", Map.empty, "{NotBlank.message}", "NotBlank")
    check("a violation keeps Validation's message", violation.in(ProblemMessages.german).message == "must not be blank")
    check("English is the default, and the mapper says which it uses",
      (mapper.messages eq ProblemMessages.english) && (german.messages eq ProblemMessages.german))

    line("an application's own, over the German:")
    val own = new ProblemMessages:
      def message(code: String, parameters: Map[String, Any], english: String): String =
        if code == "required" then s"Bitte ${parameters.getOrElse("property", "alles")} angeben"
        else ProblemMessages.german.message(code, parameters, english)
    line(s"  ${problems.in(own).toJson.render}")
    line(s"  ${mapper.prepareNew[Coupon](j("{'code': 5}")).problems.in(own).toJson.render}")
  }

  private def parameters(ps: Map[String, Any]): String =
    ps.toVector.sortBy(_._1).map((k, v) => s"$k=$v").mkString("{", ", ", "}")
