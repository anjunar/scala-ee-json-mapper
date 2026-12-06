package com.anjunar.scalaee.json.mapper.conformance.model.pilot

import com.anjunar.scalaee.property.*

// The domain model of Scala EE Property's JSON pilot (Prop. E-P39, pilots/.../model/Model.scala), copied unchanged
// but for its package: J3 replays the pilot's merge scenarios on the mapper (docs/ARCHITECTURE.md 21.2). The pilot
// matched by a member named `id`; the mapper is told so on the builder (`.identity[Address](_.id)`), so that the model
// carries no annotation.

enum Role:
  case Admin, Editor, Viewer

final class Address:
  val id     = Property(0L)
  val street = Property("")
  val city   = Property("")

final class OrderLine:
  val id       = Property(0L)
  val product  = Property("")
  val quantity = Property(0)
  val cents    = Property(0L)

final class Order:
  val id         = Property(0L)
  val status     = Property("new")
  val lines      = ListProperty[OrderLine]()
  val tags       = SetProperty[String]()
  val attributes = MapProperty[String, String]()
  /** Derived and read-only: the sum of the lines, with tracked reads of the list and of each line (Prop. 5.4). */
  val total: ReadOnlyProperty[Long] = computed { lines().iterator.map(l => l.quantity() * l.cents()).sum }

final class Customer:
  val id        = Property(0L)
  val name      = Property("")
  val email     = Property("")
  val nick      = Property("")
  val age       = Property(0)
  val vip       = Property(false)
  val phone     = Property[Option[String]](None)
  val home      = Property(Address())
  val addresses = ListProperty[Address]()
  val roles     = SetProperty[Role]()
  val tags      = ListProperty[String]()
  val scores    = MapProperty[String, Int]()
  val orders    = ListProperty[Order]()
  /** Derived and read-only: written like any other property, never written by the mapper. */
  val label: ReadOnlyProperty[String] = computed { s"${name()} <${email()}>" }
