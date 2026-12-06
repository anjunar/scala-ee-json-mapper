package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, line, section}
import com.anjunar.scalaee.json.mapper.conformance.model.pilot.*
import com.anjunar.scalaee.property.*

/** J3's property checks on random graphs (docs/ARCHITECTURE.md 21.2): graphs of the pilot's model drawn with
  * `java.util.Random`, whose sequence is the same on every platform, so that the log is too.
  *
  *   - P1: merging what was just written plans nothing, notes nothing and notifies nobody.
  *   - P2: `write(read(write(x))) == write(x)`.
  *   - P3: after merging `write(y)` into `x` (the same root identity), `write(x) == write(y)` up to the order of sets,
  *     whose holders keep the elements they keep in place and append new ones (Prop. 7.5); the objects of `x` whose
  *     identity `y` has at the same position are kept.
  *   - P4: phase 1 notifies nobody; `apply()` notifies every holder at most once.
  *   - P5: a document with a problem changes nothing and notifies nobody.
  */
object RandomGraphs:
  private val graphs = 60
  private def mapper = PilotScenarios.mapper

  private final class Draw(seed: Long):
    private val r                   = new java.util.Random(seed)
    def int(n: Int): Int            = r.nextInt(n)
    def bool(): Boolean             = r.nextBoolean()
    def pick[T](xs: Seq[T]): T      = xs(r.nextInt(xs.size))
    def word(): String              = pick(Seq("Ann", "Bob", "Cy", "Dee", "Eve")) + r.nextInt(3)
    def subset[T](xs: Seq[T]): Seq[T] =
      val a = xs.filter(_ => r.nextBoolean()).toArray[Any]
      var i = a.length - 1
      while i > 0 do
        val k = r.nextInt(i + 1)
        val t = a(i); a(i) = a(k); a(k) = t
        i -= 1
      a.toSeq.asInstanceOf[Seq[T]]

  /** A customer whose home may be one of its addresses: one object per identity, as a document names one (9.4, Q-J16);
    * an order's lines are its own (order 100 has lines 1000 to 1003, order 101 lines 1010 to 1013).
    */
  private def customer(d: Draw): Customer =
    val addresses = scala.collection.mutable.HashMap.empty[Long, Address]
    def address(id: Long): Address =
      addresses.getOrElseUpdate(id, { val a = Address(); a.id.set(id); a.street.set(d.word()); a.city.set(d.word()); a })
    def orderLine(id: Long): OrderLine =
      val l = OrderLine(); l.id.set(id); l.product.set(d.word()); l.quantity.set(d.int(5)); l.cents.set(d.int(1000).toLong); l
    def order(id: Long): Order =
      val o = Order(); o.id.set(id); o.status.set(d.pick(Seq("new", "paid", "sent")))
      o.lines.setAll(d.subset(Seq(0L, 1L, 2L, 3L)).map(k => orderLine(id * 10 + k)))
      o.tags.setAll(d.subset(Seq("gift", "rush", "bulk")))
      o.attributes.setAll(d.subset(Seq("color", "size")).map(k => k -> d.word()))
      o
    val c = Customer()
    c.id.set(1L); c.name.set(d.word()); c.email.set(d.word()); c.nick.set(d.word()); c.age.set(d.int(90)); c.vip.set(d.bool())
    c.phone.set(if d.bool() then Some(d.word()) else None)
    c.home.set(address(d.pick(Seq(10L, 11L, 12L))))
    c.addresses.setAll(d.subset(Seq(11L, 12L, 13L, 14L)).map(address))
    c.roles.setAll(d.subset(Role.values.toSeq))
    c.tags.setAll(Seq.fill(d.int(4))(d.word()))
    c.scores.setAll(d.subset(Seq("math", "art", "music")).map(k => k -> d.int(100)))
    c.orders.setAll(d.subset(Seq(100L, 101L, 102L)).map(order))
    c

  private def observables(c: Customer): Seq[Observable] =
    Seq(c.id, c.name, c.email, c.nick, c.age, c.vip, c.phone, c.home, c.addresses, c.roles, c.tags, c.scores, c.orders, c.label) ++
      (c.home.get +: c.addresses.snapshot).distinct.flatMap(a => Seq(a.id, a.street, a.city)) ++
      c.orders.snapshot.flatMap(o =>
        Seq(o.id, o.status, o.lines, o.tags, o.attributes, o.total) ++ o.lines.snapshot.flatMap(l => Seq(l.id, l.product, l.quantity, l.cents)))

  /** Invalidation counters on every holder of `c`, by holder. */
  private final class Counters(c: Customer):
    private val os     = observables(c).toArray
    private val counts = new Array[Int](os.length)
    private val subs   = Subscriptions()
    for i <- os.indices do subs += os(i).onInvalidate(() => counts(i) += 1)
    def total: Int      = counts.sum
    def max: Int        = if counts.isEmpty then 0 else counts.max
    def close(): Unit   = subs.close()

  /** A customer's JSON with its sets (`roles`, an order's `tags`) sorted. */
  private def normalized(j: Json): Json =
    def sorted(es: Vector[Json]): Json = Json.Arr(es.sortBy(_.render))
    j match
      case o: Json.Obj =>
        new Json.Obj(o.fields.map {
          case ("roles", Json.Arr(es)) => "roles" -> sorted(es)
          case ("orders", Json.Arr(os)) =>
            "orders" -> Json.Arr(os.map {
              case oo: Json.Obj => new Json.Obj(oo.fields.map { case ("tags", Json.Arr(ts)) => "tags" -> sorted(ts); case kv => kv })
              case other        => other
            })
          case kv => kv
        })
      case other => other

  /** The objects of `c` by position and identity, to see which a merge kept. */
  private def objects(c: Customer): Map[String, AnyRef] =
    Map("home " + c.home.get.id.get -> c.home.get) ++
      c.addresses.snapshot.map(a => s"address ${a.id.get}" -> a) ++
      c.orders.snapshot.flatMap(o => (s"order ${o.id.get}" -> o) +: o.lines.snapshot.map(l => s"order ${o.id.get} line ${l.id.get}" -> l))

  def run(): Unit = section("random-graphs") {
    val failures                                     = scala.collection.mutable.LinkedHashMap.empty[String, Vector[Int]]
    def fail(property: String, seed: Int): Unit      = failures(property) = failures.getOrElse(property, Vector.empty) :+ seed
    var changes, created, notes, kept, rounds, calls, setOrder = 0
    for seed <- 0 until graphs do
      // P1
      val x   = customer(Draw(seed * 2L))
      val wx  = mapper.write(x)
      val cx  = Counters(x)
      val own = mapper.prepare(wx, x)
      own.apply()
      if !(own.ok && own.isEmpty && own.notes.isEmpty && cx.total == 0) then fail("P1", seed)
      cx.close()
      // P2
      if mapper.write(mapper.read[Customer](wx)) != wx then fail("P2", seed)
      // P3, P4
      val y      = customer(Draw(seed * 2L + 1))
      val wy     = mapper.write(y)
      val before = objects(x)
      val counts = Counters(x)
      val p      = mapper.prepare(wy, x)
      if !p.ok || counts.total != 0 then fail("P4 (phase 1)", seed)
      if p.ok then
        p.apply()
        changes += p.changes.size; created += p.created.size; notes += p.notes.size; rounds += p.rounds; calls += counts.total
        if counts.max > 1 then fail("P4 (apply)", seed)
        val wx2 = mapper.write(x)
        if normalized(wx2) != normalized(wy) then fail("P3 (state)", seed)
        else if wx2 != wy then setOrder += 1
        val after = objects(x)
        for (k, o) <- before if after.contains(k) do
          if after(k) eq o then kept += 1 else fail("P3 (kept)", seed)
      counts.close()
      // P5
      val bad = wy match
        case o: Json.Obj =>
          new Json.Obj(o.fields.map((k, v) => if k == "orders" || k == "age" then k -> Json.Arr(Vector(Json.Str("bad"))) else k -> v))
        case other => other
      val snapshot = mapper.write(x)
      val c5       = Counters(x)
      val failed   = mapper.prepare(bad, x)
      if failed.ok || c5.total != 0 || mapper.write(x) != snapshot then fail("P5", seed)
      c5.close()
    line(s"$graphs graphs; merging y into x: $changes changes, $created created, $notes notes, $rounds rounds, $calls notifications, $kept objects kept")
    line(s"graphs where a set kept its own order of the elements it kept: $setOrder")
    check("P1: merging what was just written plans nothing, notes nothing, notifies nobody", !failures.contains("P1"))
    check("P2: write(read(write(x))) == write(x)", !failures.contains("P2"))
    check("P3: after the merge write(x) == write(y), up to the order of sets", !failures.contains("P3 (state)"))
    check("P3: objects matched by identity are kept", !failures.contains("P3 (kept)"))
    check("P4: phase 1 notifies nobody", !failures.contains("P4 (phase 1)"))
    check("P4: apply notifies every holder at most once", !failures.contains("P4 (apply)"))
    check("P5: a document with problems changes nothing", !failures.contains("P5"))
    for (k, seeds) <- failures do line(s"FAIL $k: seeds ${seeds.take(10).mkString(", ")}")
  }
