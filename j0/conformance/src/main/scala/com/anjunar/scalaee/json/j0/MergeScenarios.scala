package com.anjunar.scalaee.json.j0

import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.j0.model.*
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.{EntityResolver, ReferenceRequest, Resolution}
import com.anjunar.scalaee.property.Property
import Log.*

/** 21.1, scope 2: the merge in two phases, with rounds, identity matching, a plan and its stale check (A-J10). */
object MergeScenarios:
  import Setup.plain as mapper

  /** An application's resolver: lines are owned (held, or new); products are loaded from a store, or refused. */
  final class Store extends EntityResolver:
    val products = scala.collection.mutable.LinkedHashMap.empty[Any, AnyRef]
    val log      = ArrayBuffer.empty[String]
    def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] =
      log += requests.map(r => s"${r.actual.name} ..${r.id.toString.takeRight(4)}${if r.held.isDefined then " held" else ""}${if r.owner.isEmpty then " (owner new)" else ""}").mkString("round: ", ", ", "")
      requests.map { r =>
        r.held match
          case Some(h) => Resolution.Existing(h)
          case None =>
            r.actual.name match
              case "Product" => products.get(r.id).fold(Resolution.Refused("no such product"))(Resolution.Existing(_))
              case _         => Resolution.New
      }

  def customer(): Customer =
    val c = Customer()
    c.name.set("Ada"); c.email.set("ada@example.org"); c.tags.setAll(Seq("a", "b")); c.scores.setAll(Seq("x" -> 1))
    c.home.get.street.set("Main St 1"); c.home.get.city.set("Berlin")
    c

  def run(): Unit =
    section("merge-holders") {
      Ids.reset()
      val c      = customer()
      val events = scala.collection.mutable.LinkedHashMap.empty[String, Int]
      def count(name: String, p: com.anjunar.scalaee.property.Observable): Unit =
        p.onInvalidate(() => events(name) = events.getOrElse(name, 0) + 1)
      count("name", c.name); count("tags", c.tags); count("scores", c.scores); count("city", c.home.get.city); count("balance", c.balance); count("role", c.role)
      val doc = j(s"{'id':'${c.id.get}','name':'Ada L','email':'ada@example.org','tags':['a','c'],'scores':{'x':1,'y':2},'home':{'city':'Paris'},'label':'Ada <ada@example.org>','role':'Editor','balance':{'amount':10},'nope':1}")
      val pc  = mapper.prepare(doc, c, View.all[Customer], MergeOptions.default)
      show(pc)
      check("phase 1 wrote nothing", c.name.get == "Ada" && c.home.get.city.get == "Berlin")
      pc.apply()
      line(s"after apply: ${mapper.write(c).render}")
      line(s"notifications: ${events.map((k, v) => s"$k=$v").mkString(", ")}")
      check("one notification per changed property, none for equal values", events.values.forall(_ == 1) && !events.contains("email"))
      val again = mapper.prepare(doc, c, View.all[Customer], MergeOptions.default)
      check("the same document again asks for nothing", again.isEmpty && again.problems.isEmpty)
      try { pc.apply(); line("FAIL applied twice") }
      catch case e: IllegalStateException => line(s"second apply: ${e.getMessage}")
    }

    section("merge-rules") {
      Ids.reset()
      val c     = customer()
      val other = Property("bound@example.org")
      c.email.bind(other)
      val doc = j(s"{'name':null,'vip':'yes','email':'new@example.org','label':'X','tags':null,'unknown':1,'version':1.5}")
      for rules <- Seq(InputRules.lenient, InputRules.strict) do
        line(s"$rules:")
        show(mapper.prepare(doc, c, View.all[Customer], MergeOptions(rules = rules)))
      line("lenient, without the type errors:")
      val pc = mapper.prepare(j("{'email':'new@example.org','label':'X','tags':null,'unknown':1}"), c, View.all[Customer], MergeOptions.default)
      show(pc)
      line("strict, a read-only value equal to the current one:")
      show(mapper.prepare(j("{'label':'Ada <bound@example.org>'}"), c, View.all[Customer], MergeOptions(rules = InputRules.strict)))
      val wrong = j("{'id':'00000000-0000-0000-0000-000000000001','name':'Eve'}")
      line("another id at the root:")
      show(mapper.prepare(wrong, c, View.all[Customer], MergeOptions.default))
      line("an immutable root:")
      show(mapper.prepare(j("{'amount':1}"), Money(BigDecimal(2)), View.all[Money], MergeOptions.default))
    }

    section("merge-identity-rounds") {
      Ids.reset()
      val store = Store()
      val p1 = Product(); p1.name.set("pen")
      val p2 = Product(); p2.name.set("ink")
      store.products ++= Seq(p1.id.get -> p1, p2.id.get -> p2)
      val order = Order(); order.number.set("A-1")
      val l1 = OrderLine(); l1.quantity.set(2); l1.product.set(Some(p1))
      val l2 = OrderLine(); l2.quantity.set(1)
      order.lines.setAll(Seq(l1, l2))
      val l3id = Ids.of(3003)
      val doc = j(s"{'lines':[{'id':'${l2.id.get}','quantity':5},{'id':'$l3id','quantity':1,'product':{'id':'${p2.id.get}'}},{'quantity':3,'product':{'id':'${p1.id.get}','name':'pen'}}]}")
      val m  = mapper.withResolver(store)
      val pc = m.prepare(doc, order, View.all[Order], MergeOptions.default)
      store.log.foreach(l => line(s"  $l"))
      show(pc)
      pc.apply()
      line(s"after apply: ${m.write(order).render}")
      check("l2 was merged in place", order.lines.snapshot.head eq l2)
      check("l1 left the list", !order.lines.snapshot.exists(_ eq l1))
      store.log.clear()
      line("a refused reference, a duplicate identity, a type key on an identified element:")
      val bad = j(s"{'lines':[{'id':'${l2.id.get}','product':{'id':'${Ids.of(9999)}'}},{'id':'${l2.id.get}'}]}")
      show(m.prepare(bad, order, View.all[Order], MergeOptions.default))
      store.log.foreach(l => line(s"  $l"))
    }

    section("merge-collections") {
      Ids.reset()
      val g    = Gallery()
      val card = Card(); card.number.set("4111")
      g.payments.setAll(Seq(card))
      g.shapes.setAll(Seq(Circle(Point(0, 0), 1)))
      val doc = j(s"{'payments':[{'id':'${card.id.get}','number':'4222'},{'@type':'Transfer','iban':'DE01'}],'shapes':[{'@type':'Circle','center':{'x':0,'y':0},'radius':1},{'@type':'NoShape'}]}")
      val pc  = mapper.prepare(doc, g, View.all[Gallery], MergeOptions.default)
      show(pc)
      pc.apply()
      line(s"after apply: ${mapper.write(g).render}")
      line("the identified card named as a Transfer:")
      show(mapper.prepare(j(s"{'payments':[{'@type':'Transfer','id':'${card.id.get}'}]}"), g, View.all[Gallery], MergeOptions.default))
      line("embedded objects by position in a plain Vector of a browser model:")
      val p = Profile(name = "Ada", contacts = Vector(Contact("mail", "a@x"), Contact("phone", "1")))
      val first = p.contacts.head
      val pc2 = mapper.prepare(j("{'contacts':[{'value':'b@x'},{'kind':'phone','value':'1'},{'kind':'fax','value':'2'}],'settings':{'theme':'dark'}}"), p, View.all[Profile], MergeOptions.default)
      show(pc2)
      pc2.apply()
      check("the first contact was merged in place", p.contacts.head eq first)
      line(s"after apply: ${mapper.write(p).render}")
    }

    section("merge-immutable") {
      Ids.reset()
      val c = customer()
      c.balance.set(Money(BigDecimal("3.00"), "USD"))
      val pc = mapper.prepare(j("{'balance':{'amount':5}}"), c, View.all[Customer], MergeOptions.default)
      show(pc)
      val p   = Person(name = "Ada", location = Point(1, 2))
      val pc2 = mapper.prepare(j("{'location':{'x':3}}"), p, View.all[Person], MergeOptions.default)
      show(pc2)
      pc2.apply()
      check("a missing key keeps the immutable value's part", p.location == Point(3, 2))
      val pc3 = mapper.prepare(j("{'location':{'x':3,'y':2}}"), p, View.all[Person], MergeOptions.default)
      check("an equal rebuilt value plans nothing", pc3.isEmpty)
    }

    section("merge-stale") {
      Ids.reset()
      val c  = customer()
      val pc = mapper.prepare(j("{'name':'Ada L'}"), c, View.all[Customer], MergeOptions.default)
      c.name.set("Ada K")
      try { pc.apply(); line("FAIL applied a stale plan") }
      catch case e: StaleChangeException => line(s"stale: ${e.getMessage}")
      check("nothing was written", c.name.get == "Ada K")
      val pc2 = mapper.prepare(j("{'email':'x@example.org'}"), c, View.all[Customer], MergeOptions.default)
      c.email.bind(Property("y@example.org"))
      try { pc2.apply(); line("FAIL applied to a bound property") }
      catch case e: StaleChangeException => line(s"stale: ${e.getMessage}")
    }

    section("merge-async") {
      // A-J10: the same phase 1 with a resolver that answers later; phase 2 unchanged.
      Ids.reset()
      val store = Store()
      val p1    = Product(); p1.name.set("pen")
      store.products += p1.id.get -> p1
      def order() =
        Ids.reset(2000)
        val o = Order(); val l = OrderLine(); o.lines.setAll(Seq(l)); o
      val doc = (o: Order) => j(s"{'lines':[{'id':'${o.lines.snapshot.head.id.get}','product':{'id':'${p1.id.get}'}},{'quantity':2}]}")
      val sync = order()
      val pcSync = mapper.withResolver(store).prepare(doc(sync), sync, View.all[Order], MergeOptions.default)
      val async  = order()
      val loop   = scala.collection.mutable.Queue.empty[() => Unit]
      var result: PreparedChange[Order] = null
      mapper.prepareAsync(doc(async), async, View.all[Order], MergeOptions.default,
        (requests, answer) => loop.enqueue(() => answer(store.resolve(requests))))(r => result = r)
      line(s"after the call: done ${result != null}, ${loop.size} round waiting")
      var turns = 0
      while loop.nonEmpty do { loop.dequeue()(); turns += 1 }
      line(s"after $turns turns of the loop: done ${result != null}")
      show(result)
      check("the plans are the same", result.changes.map(_.toString) == pcSync.changes.map(_.toString))
      result.apply()
      check("applied", async.lines.snapshot.size == 2)
    }
