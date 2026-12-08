package com.anjunar.scalaee.json.mapper.internal

/** The forms of JDK classes that exist only on some platforms (docs/ARCHITECTURE.md 6.4), by class name. Scala.js's
  * library has no `java.util.Locale`; a program that brings one registers a codec for it.
  */
private[mapper] object FormsPlatform:
  val leaves: Map[String, Form.Leaf] = Map.empty
