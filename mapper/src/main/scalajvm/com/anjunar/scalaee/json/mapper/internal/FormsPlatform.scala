package com.anjunar.scalaee.json.mapper.internal

import java.util.{IllformedLocaleException, Locale}

/** The forms of JDK classes that exist only on this platform (docs/ARCHITECTURE.md 6.4), by class name. On the JVM:
  * `java.util.Locale`, as its BCP 47 language tag (`de-DE`), which Scala.js's library lacks.
  */
private[mapper] object FormsPlatform:
  val leaves: Map[String, Form.Leaf] = Map(
    "java.util.Locale" -> new Form.Text(
      "Locale",
      null,
      "a language tag (BCP 47)",
      "language-tag",
      v => v.asInstanceOf[Locale].toLanguageTag,
      s =>
        try new Locale.Builder().setLanguageTag(s).build()
        catch case _: IllformedLocaleException => null
    )
  )
