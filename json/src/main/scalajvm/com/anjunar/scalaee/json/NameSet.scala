package com.anjunar.scalaee.json

/** The names of one object while it is read. The JDK keeps names of one hash code in a tree, so a sender who chooses
  * such names gains nothing.
  */
private[json] final class NameSet:
  private val names = new java.util.HashSet[String]()

  /** Whether `name` is new. */
  def add(name: String): Boolean = names.add(name)
