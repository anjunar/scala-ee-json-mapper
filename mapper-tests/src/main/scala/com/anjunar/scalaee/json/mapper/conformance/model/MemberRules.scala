package com.anjunar.scalaee.json.mapper.conformance.model

import com.anjunar.scalaee.json.mapper.annotation.*

// Classes the builder's `bind` configures (1.1, the Anjunar Stack plan's A-J3; docs/ARCHITECTURE.md 6.9), as if they
// came from a library one cannot annotate: names and exclusions per member, inherited by subclasses.

final case class RestLink(rel: String, href: String, internal: String = "")

open class UserLogin(var login: String = "", var secret: String = "", var note: String = ""):
  def display: String = s"@$login"

final class AdminLogin(var level: Int = 1) extends UserLogin()

/** Annotated, and renamed on the builder too: the builder's name wins. */
final class Renamed(@JsonProperty("n") var name: String = "x", var size: Int = 0)
