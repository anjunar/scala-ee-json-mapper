package com.anjunar.scalaee.json.size.track.model

import java.util.UUID

import com.anjunar.scalaee.json.mapper.annotation.JsonId
import com.anjunar.scalaee.property.*

// B-J7's form model (docs/ARCHITECTURE.md 12, 18.2): an order form as a page of scalajs-ui edits it, holders throughout:
// twelve values, an embedded address, and twenty identified order lines of five values each.

final class Address:
  val street = Property("")
  val city   = Property("")
  val zip    = Property("")

final class Line:
  @JsonId val id = Property(new UUID(0L, 0L))
  val product    = Property("")
  val quantity   = Property(1)
  val price      = Property(BigDecimal("0.00"))
  val note       = Property("")

final class Order:
  @JsonId val id   = Property(new UUID(0L, 1L))
  val number       = Property("")
  val customer     = Property("")
  val email        = Property("")
  val phone        = Property("")
  val status       = Property("open")
  val express      = Property(false)
  val discount     = Property(0.0)
  val comment      = Property("")
  val created      = Property(0L)
  val version      = Property(0L)
  val currency     = Property("EUR")
  val shipping     = Property(Address())
  val lines        = ListProperty[Line]()

object Form:
  def order(): Order =
    val o = Order()
    o.number.set("A-1001"); o.customer.set("Ada Lovelace"); o.email.set("ada@example.org"); o.created.set(1700000000000L)
    o.shipping.get.street.set("Main St 1"); o.shipping.get.city.set("Berlin"); o.shipping.get.zip.set("10115")
    o.lines.setAll((1 to 20).map { i =>
      val l = Line(); l.id.set(new UUID(1L, i.toLong)); l.product.set(s"product $i"); l.quantity.set(i); l.price.set(BigDecimal(i) / 4)
      l
    })
    o
