package com.anjunar.scalaee.json.mapper.conformance

import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, outcome, section}
import com.anjunar.scalaee.json.mapper.conformance.model.pilot.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.*

/** The merge scenarios of Scala EE Property's JSON pilot (Prop. E-P39, `pilots/golden/json-merge-*.log`) replayed on
  * the mapper (docs/ARCHITECTURE.md 21.2, J3): the same model, the same documents, the same listeners. Where the
  * mapper's answer differs from the pilot's, the difference is the architecture's and the J3 report names it.
  */
object PilotScenarios:

  def run(): Unit =
    write()
    mergeGraph()
    mergeUnchanged()
    mergeErrors()
    mergePolicies()
    mergeNested()
    mergeListeners()

  /** The pilot matched by a member named `id`; the mapper is told on the builder (6.8). */
  private[conformance] val mapper: JsonMapper =
    JsonMapper.builder.properties(Main.resolver).access(AccessControl.permitAll)
      .identity[Customer](_.id).identity[Address](_.id).identity[Order](_.id).identity[OrderLine](_.id)
      .build()

  private[conformance] def show(r: PreparedChange[?]): Unit =
    line(s"prepared: ${if r.ok then "ok" else "rejected"}, ${r.changes.size} changes, ${r.notes.size} notes, " +
      s"${r.created.size} created, ${r.rounds} rounds, ${r.requests} identities")
    r.problems.all.foreach(p => line(s"  problem $p"))
    r.notes.foreach(n => line(s"  note    $n"))
    r.changes.foreach(c => line(s"  change  $c"))

  private def thrown(t: Throwable): String = t match
    case _: BoundPropertyException   => s"BoundPropertyException: ${t.getMessage}"
    case _: IllegalStateException    => s"IllegalStateException: ${t.getMessage}"
    case _: IllegalArgumentException => s"IllegalArgumentException: ${t.getMessage}"
    case _                           => s"${t.getClass.getSimpleName}: ${t.getMessage}"

  private def address(id: Long, street: String, city: String): Address =
    val a = Address()
    a.id.set(id); a.street.set(street); a.city.set(city)
    a

  private def orderLine(id: Long, product: String, quantity: Int, cents: Long): OrderLine =
    val l = OrderLine()
    l.id.set(id); l.product.set(product); l.quantity.set(quantity); l.cents.set(cents)
    l

  private[conformance] def customer(): Customer =
    val c = Customer()
    c.id.set(1L); c.name.set("Ann"); c.email.set("ann@example.org"); c.nick.set("ann"); c.age.set(41)
    c.home.set(address(10L, "Main St 1", "Springfield"))
    c.addresses.setAll(Seq(address(11L, "Elm St 2", "Shelbyville"), address(12L, "Oak St 3", "Capital City")))
    c.roles.add(Role.Editor)
    c.tags.setAll(Seq("a", "b"))
    c.scores.setAll(Seq("math" -> 90, "art" -> 75))
    val o = Order()
    o.id.set(100L)
    o.lines.setAll(Seq(orderLine(1000L, "Pen", 2, 150L), orderLine(1001L, "Ink", 1, 300L)))
    o.tags.add("gift")
    o.attributes("color") = "blue"
    c.orders.add(o)
    c

  private def stepText(s: ListStep[Any]): String = s match
    case ListStep.Inserted(i, es)     => s"inserted at $i ${es.map(element).mkString("[", ", ", "]")}"
    case ListStep.Removed(i, es)      => s"removed at $i ${es.map(element).mkString("[", ", ", "]")}"
    case ListStep.Replaced(i, os, ns) => s"replaced at $i ${os.map(element).mkString("[", ", ", "]")} by ${ns.map(element).mkString("[", ", ", "]")}"
    case ListStep.Moved(f, t)         => s"moved $f to $t"
    case ListStep.Permuted(f, p)      => s"permuted at $f ${p.mkString("[", ", ", "]")}"

  private def element(e: Any): String = e match
    case a: Address   => s"Address#${a.id.get}"
    case l: OrderLine => s"OrderLine#${l.id.get}"
    case o: Order     => s"Order#${o.id.get}"
    case other        => String.valueOf(other)

  private def write(): Unit = section("pilot-write") {
    val c       = customer()
    val written = mapper.write(c)
    line(written.render)
    check("parse(render(x)) == x", Json.parse(written.render) == written)
    check("read(write(x)) writes the same", mapper.write(mapper.read[Customer](written)) == written)
  }

  private def mergeGraph(): Unit = section("pilot-merge-graph") {
    val c      = customer()
    val home   = c.home.get
    val a11    = c.addresses(0)
    val a12    = c.addresses(1)
    val order  = c.orders(0)
    val l1000  = order.lines(0)
    val l1001  = order.lines(1)
    val form   = Property("")
    val events = ArrayBuffer.empty[String]
    var firstSawWholeGraph: Option[Boolean] = None
    def log(s: String): Unit =
      if firstSawWholeGraph.isEmpty then
        firstSawWholeGraph = Some(c.vip.get && c.addresses.size == 2 && order.lines.size == 3 && c.scores.size == 3)
      events += s
    val subs = Subscriptions()
    subs += form.bindBidirectional(c.nick)
    subs += c.name.onChange((a, b) => log(s"name $a -> $b"))
    subs += c.email.onChange((a, b) => log(s"email $a -> $b"))
    subs += c.nick.onChange((a, b) => log(s"nick $a -> $b"))
    subs += form.onChange((a, b) => log(s"form field $a -> $b"))
    subs += c.age.onChange((a, b) => log(s"age $a -> $b"))
    subs += c.vip.onChange((a, b) => log(s"vip $a -> $b"))
    subs += c.label.onChange((a, b) => log(s"label $a -> $b"))
    subs += c.home.onChange((_, _) => log("home replaced"))
    subs += home.street.onChange((a, b) => log(s"home.street $a -> $b"))
    subs += c.addresses.onChange(ch => log(s"addresses ${ch.steps.map(stepText).mkString(", ")}"))
    subs += a11.street.onChange((a, b) => log(s"address 11 street $a -> $b"))
    subs += a12.city.onChange((a, b) => log(s"address 12 city $a -> $b"))
    subs += c.roles.onChange(ch => log(s"roles +${ch.added.mkString(",")} -${ch.removed.mkString(",")}"))
    subs += c.tags.onChange(ch => log(s"tags ${ch.steps.size} steps"))
    subs += c.scores.onChange(ch => log(s"scores ${ch.steps.mkString(", ")}"))
    subs += c.orders.onChange(ch => log(s"orders ${ch.steps.size} steps"))
    subs += order.status.onChange((a, b) => log(s"order status $a -> $b"))
    subs += order.lines.onChange(ch => log(s"order lines ${ch.steps.map(stepText).mkString(", ")}"))
    subs += order.total.onChange((a, b) => log(s"order total $a -> $b"))
    subs += l1000.quantity.onChange((a, b) => log(s"line 1000 quantity $a -> $b"))
    subs += l1001.product.onChange((a, b) => log(s"line 1001 product $a -> $b"))
    subs += order.tags.onChange(ch => log(s"order tags +${ch.added.mkString(",")} -${ch.removed.mkString(",")}"))
    subs += order.attributes.onChange(ch => log(s"order attributes ${ch.steps.mkString(", ")}"))

    val input = j(
      """{'id': 1, 'name': 'Ann Smith', 'email': 'ann@example.org', 'nick': 'annie', 'age': 41, 'vip': true,
        | 'home': {'id': 10, 'street': 'Main St 9'},
        | 'addresses': [{'id': 12, 'city': 'Capital'}, {'id': 13, 'street': 'New St 4', 'city': 'Ogdenville'}],
        | 'roles': ['Editor', 'Admin'], 'tags': ['a', 'b'], 'scores': {'math': 95, 'art': 75, 'music': 60},
        | 'orders': [{'id': 100, 'status': 'paid',
        |   'lines': [{'id': 1000, 'quantity': 3}, {'id': 1001}, {'id': 1002, 'product': 'Pad', 'quantity': 1, 'cents': 500}],
        |   'tags': ['gift'], 'attributes': {'color': 'red'}}]}""".stripMargin)
    val prepared = mapper.prepare(input, c)
    show(prepared)
    check("phase 1 wrote nothing: no listener ran", events.isEmpty && c.name.get == "Ann")
    prepared.apply()
    line(s"${events.size} listener calls, after the whole graph was written:")
    for e <- events do line(s"  $e")
    check("the first listener saw the whole graph (one batch, 9.7)", firstSawWholeGraph.contains(true))
    check("home merged in place: the same Address (9.5)", c.home.get eq home)
    check("address 12 matched by identity and kept (9.5)", c.addresses(0) eq a12)
    check("order 100 and lines 1000, 1001 kept", (c.orders(0) eq order) && (order.lines(0) eq l1000) && (order.lines(1) eq l1001))
    check("address 11 left the list and was not written", a11.street.get == "Elm St 2")
    check("address 13 was created with the document's identity", c.addresses(1).id.get == 13L)
    line(s"state: ${mapper.write(c).render}")
    c.nick.set("an")
    form.set("A.")
    check("the bidirectional binding still works both ways", c.nick.get == "A." && form.get == "A.")
    subs.close()
  }

  private def mergeUnchanged(): Unit = section("pilot-merge-unchanged") {
    val c      = customer()
    val input  = mapper.write(c)
    var events = 0
    val subs   = Subscriptions()
    for p <- Seq(c.name, c.email, c.nick, c.age, c.vip, c.phone, c.home, c.label) do subs += p.onInvalidate(() => events += 1)
    for p <- Seq(c.addresses, c.tags, c.orders) do subs += p.onInvalidate(() => events += 1)
    subs += c.roles.onInvalidate(() => events += 1)
    subs += c.scores.onInvalidate(() => events += 1)
    subs += c.orders(0).lines.onInvalidate(() => events += 1)
    subs += c.orders(0).total.onInvalidate(() => events += 1)
    val prepared = mapper.prepare(input, c)
    show(prepared)
    check("the plan is empty", prepared.isEmpty)
    prepared.apply()
    line(s"listener calls: $events")
    check("merging an object's own JSON changes nothing and notifies nobody (9.2)", events == 0)
    subs.close()
  }

  private def mergeErrors(): Unit = section("pilot-merge-errors") {
    val c      = customer()
    var events = 0
    val s1     = c.name.onInvalidate(() => events += 1)
    val input = j(
      """{'name': 'Bob', 'age': 'forty', 'phone': 5, 'email': null,
        | 'addresses': [{'id': 11, 'street': 7}, 3], 'roles': ['Admin', 'Boss'],
        | 'orders': [{'id': 100, 'lines': [{'id': 1000, 'quantity': 99999999999}]}],
        | 'scores': {'math': 'high'}, 'tags': {'a': 1}}""".stripMargin)
    show(mapper.prepare(input, c))
    line(s"merge: ${outcome(mapper.merge(input, c))}")
    check("nothing was written: name is still Ann and nobody was notified (9.1, phase 1)", c.name.get == "Ann" && events == 0)
    s1.close()
  }

  private def mergePolicies(): Unit = section("pilot-merge-policies") {
    def setUp(): (Customer, Property[String], Subscription) =
      val c = customer()
      c.phone.set(Some("555"))
      val source = Property("From the directory")
      val form   = Property("")
      c.name.bind(source)
      val b = form.bindBidirectional(c.nick)
      (c, form, b)
    val input = j("""{'label': 'X', 'name': 'Bob', 'nick': 'bobby', 'phone': null, 'tags': null, 'shoeSize': 44}""")
    for rules <- Seq(InputRules.lenient, InputRules.strict) do
      line(s"$rules:")
      val (c, form, b) = setUp()
      val prepared     = mapper.prepare(input, c, View.all[Customer], MergeOptions.default.withRules(rules))
      show(prepared)
      if prepared.ok then prepared.apply()
      line(s"  name ${c.name.get} (bound ${c.name.isBound}), nick ${c.nick.get}, form ${form.get}, phone ${c.phone.get}, " +
        s"tags ${c.tags.snapshot.mkString("[", ", ", "]")}, email ${c.email.get} (missing key)")
      b.close()
  }

  private def mergeNested(): Unit = section("pilot-merge-nested") {
    val c      = customer()
    val home   = c.home.get
    val events = ArrayBuffer.empty[String]
    val s1     = c.home.onChange((a, b) => events += s"home ${a.id.get} -> ${b.id.get}")
    val s2     = home.city.onChange((a, b) => events += s"home.city $a -> $b")
    val first  = mapper.prepare(j("""{'home': {'id': 10, 'city': 'Springfield West'}}"""), c)
    show(first)
    first.apply()
    line(s"same identity, merged: ${events.mkString("; ")}; same Address ${c.home.get eq home}")
    events.clear()
    val second = mapper.prepare(j("""{'home': {'id': 99, 'street': 'Far Rd 1', 'city': 'Ogdenville'}}"""), c)
    show(second)
    second.apply()
    line(s"other identity, replaced: ${events.mkString("; ")}; same Address ${c.home.get eq home}; " +
      s"new home ${c.home.get.street.get}, ${c.home.get.city.get}; old home untouched ${home.street.get}, ${home.city.get}")
    s1.close(); s2.close()
  }

  private def mergeListeners(): Unit = section("pilot-merge-listeners") {
    val c      = customer()
    val events = ArrayBuffer.empty[String]
    // A listener that normalises what the mapper wrote: its write is queued and delivered in the same drain (Prop. 8.5).
    val s1 = c.email.onChange { (a, b) =>
      events += s"email $a -> $b"
      if b != b.toLowerCase then c.email.set(b.toLowerCase)
    }
    val applied = mapper.merge(j("""{'email': 'ANN@EXAMPLE.ORG'}"""), c)
    line(s"applied: ${applied.changes.mkString("; ")}")
    line(s"${events.mkString("; ")}; email now ${c.email.get}")
    s1.close()
    // A failing listener: every write is made and every other listener runs; the failure surfaces at the end (Prop. 11.5).
    events.clear()
    val s2 = c.name.onChange((_, _) => throw new IllegalStateException("a listener failed"))
    val s3 = c.age.onChange((a, b) => events += s"age $a -> $b")
    try
      mapper.merge(j("""{'name': 'Bob', 'age': 50}"""), c)
      line("FAIL the listener's failure did not surface")
    catch case t: Throwable => line(s"merge threw ${thrown(t)}")
    line(s"name ${c.name.get}, age ${c.age.get}, other listener: ${events.mkString("; ")}")
    s2.close(); s3.close()
  }
