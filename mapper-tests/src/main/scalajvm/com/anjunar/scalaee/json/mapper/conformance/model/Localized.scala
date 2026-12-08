package com.anjunar.scalaee.json.mapper.conformance.model

import java.util.Locale

// A model with java.util.Locale (1.1, the plan's A-J2; docs/ARCHITECTURE.md 6.4), on the JVM only: Scala.js's library
// has no Locale, so the conformance program, whose log is the same on every platform, does not use it. LocaleSuite does.
final class Localized(
    var locale: Locale = Locale.GERMANY,
    var fallback: Option[Locale] = None,
    var spoken: Seq[Locale] = Seq(Locale.ENGLISH, Locale.forLanguageTag("sr-Latn-RS"))
)
