package com.anjunar.scalaee.json.mapper

import java.util.Locale

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.conformance.model.Localized

/** `java.util.Locale` on the JVM (1.1, the Anjunar Stack plan's A-J2; docs/ARCHITECTURE.md 6.4): its BCP 47 language
  * tag. Scala.js's library has no `Locale`; a program there that brings one registers a codec.
  */
class LocaleSuite extends munit.FunSuite:

  private val mapper = JsonMapper.permitAll

  test("6.4 (1.1): a Locale is written as its language tag") {
    assertEquals(mapper.write(Localized()).render, """{"locale":"de-DE","fallback":null,"spoken":["en","sr-Latn-RS"]}""")
    assertEquals(mapper.bindingOf[Localized].property("locale").map(_.form), Some("Locale"))
  }

  test("6.4 (1.1): a Locale is read from a well-formed language tag only") {
    val l = mapper.read[Localized](Json.parse("""{"locale":"fr-CA","fallback":"und","spoken":["de-CH-1996"]}"""))
    assertEquals(l.locale, Locale.CANADA_FRENCH)
    assertEquals(l.fallback, Some(Locale.ROOT))
    assertEquals(l.spoken.map(_.toLanguageTag), Seq("de-CH-1996"))
    val e = intercept[JsonMappingException](mapper.read[Localized](Json.parse("""{"locale":"de_DE","spoken":[42]}""")))
    assertEquals(e.problems.all.map(p => (p.pathText, p.code)), Vector(("/locale", "type-mismatch"), ("/spoken/0", "type-mismatch")))
    assert(e.problems.all.head.message.contains("language tag"), e.problems.all.head.message)
  }

  test("6.4 (1.1): a Locale's schema is a string") {
    val s = mapper.schema[Localized].render
    assert(s.contains(""""locale":{"type":"string"}"""), s)
  }
