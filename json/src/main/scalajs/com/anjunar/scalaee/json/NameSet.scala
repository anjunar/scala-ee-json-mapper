package com.anjunar.scalaee.json

import scala.scalajs.js

/** The names of one object while it is read, in a JavaScript `Map`: engines seed the hash of a string per process, so a
  * sender cannot choose names that fall together. Scala.js's `java.util.HashSet` takes `String.hashCode` and keeps
  * names of one hash code in a list.
  */
private[json] final class NameSet:
  private val names = js.Map.empty[String, Boolean]

  /** Whether `name` is new. */
  def add(name: String): Boolean =
    if names.contains(name) then false
    else
      names(name) = true
      true
