package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, mapper, outcome, section}
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, ObjectAccess, ObjectState}
import com.anjunar.scalaee.property.path.each
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel}
import com.anjunar.scalaee.reflection.TypeToken

/** J6, the client (docs/ARCHITECTURE.md 12, 13.3): change tracking by a baseline document, and the access field. Each
  * difference is checked against what it stands for: merged into a copy of the baseline it gives the state the whole
  * document gives (12.3).
  */
object ClientScenarios:

  def run(): Unit =
    tracking()
    trackingCollections()
    trackingHierarchies()
    trackingRandom()
    accessField()

  /** Two copies of the baseline, one given the difference and one the whole document; both must equal the model in what
    * input takes.
    */
  private def equivalent[T](model: T, tracked: Tracked[T], view: View[T], whole: Boolean = true)(using t: TypeToken[T]): Boolean =
    val a = mapper.read[T](tracked.baseline, view)
    val b = mapper.read[T](tracked.baseline, view)
    mapper.merge(tracked.changes, a, view)
    mapper.merge(mapper.write(model, view), b, view)
    // What input takes, compared: the baseline a new tracking of each would have.
    val want = mapper.track(model, view).baseline
    mapper.track(a, view).baseline == want && (!whole || mapper.track(b, view).baseline == want)

  private def show[T](label: String, model: T, tracked: Tracked[T], view: View[T])(using TypeToken[T]): Unit =
    line(s"$label: changed ${tracked.isChanged}, ${tracked.changes.render}")
    check(s"$label: the difference merges as the whole document", equivalent(model, tracked, view))

  private def tracking(): Unit = section("tracking") {
    Ids.reset(3000)
    val c = Customer()
    c.name.set("Ada"); c.email.set("ada@example.org"); c.home.get.city.set("Berlin")
    val view    = View.all[Customer]
    val tracked = mapper.track(c, view)
    line(s"baseline: ${tracked.baseline.render}")
    check("the computed label is not tracked: input does not take it", !tracked.baseline.asInstanceOf[Json.Obj].contains("label"))
    show("nothing changed", c, tracked, view)
    c.name.set("Ada L.")
    show("a value", c, tracked, view)
    c.name.set("Ada")
    show("written back", c, tracked, view)
    c.home.get.city.set("London")
    show("an embedded object without identity, sent whole", c, tracked, view)
    tracked.reset()
    show("after reset", c, tracked, view)
    c.vip.set(true); c.version.set(4L)
    show("two values", c, tracked, view)
    tracked.reset()

    val withVersion = mapper.track(c, view, View[Customer](_.version))
    show("always the version", c, withVersion, view)
    c.email.set("ada@example.com")
    show("always the version, and a value", c, withVersion, view)

    val p = Person(name = "Grace", age = 85)
    val pt = mapper.track(p, View.all[Person])
    p.age = 86
    p.nicknames = List("amazing")
    show("plain members are tracked like holders", p, pt, View.all[Person])

    val narrow = mapper.track(c, View[Customer](_.name))
    c.email.set("x@example.org")
    line(s"a property the view does not select is not tracked: changed ${narrow.isChanged}, ${narrow.changes.render}")
    line(s"no model: ${outcome(mapper.track[Customer](null.asInstanceOf[Customer], view))}")
  }

  private def trackingCollections(): Unit = section("tracking-collections") {
    Ids.reset(3100)
    val c = Customer()
    c.tags.setAll(Seq("a", "b")); c.roles.setAll(Seq(Role.Admin)); c.scores.putAll(Map("x" -> 1, "y" -> 2))
    val view    = View.all[Customer]
    val tracked = mapper.track(c, view)
    c.tags.add("c")
    show("a list element added: the list whole", c, tracked, view)
    tracked.reset()
    c.tags.setAll(Seq("b", "a", "c"))
    show("a list reordered", c, tracked, view)
    tracked.reset()
    c.roles.add(Role.Editor)
    show("a set element added", c, tracked, view)
    tracked.reset()
    c.scores.put("y", 3)
    show("a map entry changed: every entry", c, tracked, view)
    tracked.reset()
    c.scores.remove("x")
    show("a map entry removed", c, tracked, view)
    tracked.reset()

    val l  = Tagged("one", Map("colour" -> "red"))
    val lv = View.all[Tagged]
    val lt = mapper.track(l, lv)
    l.extra = Map("colour" -> "blue")
    show("an inlined map's entry: every inlined entry", l, lt, lv)
    lt.reset()
    l.extra = Map("colour" -> "blue", "size" -> "L")
    lt.reset()
    l.extra = Map("size" -> "L")
    show("an inlined entry removed", l, lt, lv)
    lt.reset()
    l.name = "two"
    show("a value beside inlined maps", l, lt, lv)
    lt.reset()
    l.extra = Map.empty
    line(s"the last inlined entry removed: ${lt.changes.render}")
    check("the map by its name empties it, which no whole document can (a missing key leaves a property)", equivalent(l, lt, lv, whole = false))
    line(s"input reads the unknown keys as the inlined map: ${mapper.write(mapper.read[Tagged](j("{'name':'n','a':'x','b':'y'}"))).render}")
    val lab = Labelled("l", Map("a" -> "x")); lab.more.put("n", 1)
    line(s"two inlined maps are written and not read, so not tracked: ${mapper.track(lab, View.all[Labelled]).baseline.render}")
  }

  private def trackingHierarchies(): Unit = section("tracking-identities") {
    Ids.reset(3200)
    val g = Gallery()
    val i1 = Image(); i1.title.set("one"); i1.width.set(10)
    val v1 = Video(); v1.title.set("two"); v1.seconds.set(5L)
    val ph = Photo(); ph.title.set("three"); ph.camera.set("x")
    g.items.setAll(Seq(i1, v1, ph))
    g.cover.set(Some(v1))
    val card = Card(); card.number.set("4111")
    g.payments.setAll(Seq(card))
    val view    = View.all[Gallery]
    val tracked = mapper.track(g, view)
    v1.seconds.set(6L)
    show("an element's value: the list, the others by identity", g, tracked, view)
    tracked.reset()
    val i2 = Image(); i2.title.set("four")
    g.items.add(i2)
    show("an element added: the new one whole", g, tracked, view)
    tracked.reset()
    g.items.remove(i1)
    show("an element removed", g, tracked, view)
    tracked.reset()
    g.cover.set(Some(ph))
    show("a reference replaced: the new object whole", g, tracked, view)
    tracked.reset()
    ph.camera.set("y")
    show("a value below the reference", g, tracked, view)
    tracked.reset()
    card.amount.set(Money(BigDecimal("9.50")))
    show("a sealed hierarchy's element", g, tracked, view)
  }

  /** Random edits of a customer: every difference merges as the whole document, and nothing is sent for no change. */
  private def trackingRandom(): Unit = section("tracking-random") {
    Ids.reset(3300)
    val rnd  = new scala.util.Random(42)
    val view = View.all[Customer]
    var ok   = 0
    var empty = 0
    for round <- 1 to 40 do
      val c = Customer()
      c.name.set(s"c$round"); c.tags.setAll(Seq("a", "b")); c.scores.putAll(Map("k" -> 1))
      val tracked = mapper.track(c, view)
      for _ <- 0 until rnd.nextInt(4) do
        rnd.nextInt(8) match
          case 0 => c.name.set(s"n${rnd.nextInt(3)}")
          case 1 => c.home.get.city.set(s"city${rnd.nextInt(2)}")
          case 2 => c.tags.add(s"t${rnd.nextInt(3)}")
          case 3 => if c.tags.snapshot.nonEmpty then c.tags.remove(c.tags.snapshot.head)
          case 4 => c.scores.put(s"k${rnd.nextInt(2)}", rnd.nextInt(3))
          case 5 => c.roles.add(Role.fromOrdinal(rnd.nextInt(3)))
          case 6 => c.vip.set(!c.vip.get)
          case _ => c.home.get.zip.set(if rnd.nextBoolean() then Some("10115") else None)
      if !tracked.isChanged then
        empty += 1
        if tracked.changes == Json.Obj("id" -> tracked.baseline.asInstanceOf[Json.Obj]("id")) then ok += 1
      else if equivalent(c, tracked, view) then ok += 1
    line(s"40 customers edited at random, $empty unchanged: $ok as expected")
    check("every random difference", ok == 40)
  }

  /** Writes nothing but names: may write `name` and `email`, may read everything. */
  private object Editor extends AccessControl:
    private val access: ObjectAccess = new ObjectAccess:
      def mayRead(property: LogicalProperty[?]): Boolean  = true
      def mayWrite(property: LogicalProperty[?]): Boolean = property.name == "name" || property.name == "title"
      def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess = this
    def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = access

  /** 1.1, for Scala EE JAX-RS's A-RS11: the views a tracked model names, which a client compares with the view a server
    * prepares its changes under (12.2). Called after every other scenario: it draws identities.
    */
  def views(): Unit = section("tracking-views") {
    val c    = Customer(); c.name.set("Ada")
    val view = View[Customer](_.name, _.email)
    val both = mapper.track(c, view, View[Customer](_.version))
    line(s"a view and always: ${both.view}, ${both.always}")
    check("the view given", both.view == view)
    check("view ++ always: what a server selects to take every difference", (both.view ++ both.always) == View[Customer](_.name, _.email, _.version))
    val one = mapper.track(c, view)
    line(s"no always: ${one.always}")
    check("always is View.none", one.always == View.none[Customer])
    line(s"another view is another view: ${one.view == View[Customer](_.name)}")
    val tpe = summon[TypeToken[Customer]].tpe
    line(s"the Type form, no view: ${mapper.track(c, tpe, null, null).view}")
    val withDefault = JsonMapper.builder.access(AccessControl.permitAll).defaultView(View[Customer](_.name)).build()
    line(s"the Type form, no view, a mapper with a default view (7.3): ${withDefault.track(c, tpe, null, null).view}")
    line(s"the typed form names a view always: ${withDefault.track(c, view).view}")
  }

  private def accessField(): Unit = section("access-field") {
    Ids.reset(3400)
    val c = Customer(); c.name.set("Ada")
    val view = View[Customer](_.name, _.email, _.label, _.home.get.city)
    line(s"off by default: ${mapper.write(c, view).render}")
    line(s"permitAll: ${mapper.write(c, view, WriteOptions().withAccess(true)).render}")
    val editor = mapper.withAccess(Editor)
    val doc    = editor.write(c, view, WriteOptions().withAccess(true))
    line(s"an editor: ${doc.render}")
    val g = Gallery(); val i = Image(); i.title.set("one"); g.items.setAll(Seq(i))
    line(s"at every object: ${editor.write(g, View[Gallery](_.items.each.title), WriteOptions().withAccess(true)).render}")
    val named = JsonMapper.builder.access(AccessControl.permitAll).accessField("_may").build()
    line(s"another name: ${named.write(c, View[Customer](_.name), WriteOptions().withAccess(true)).render}")
    val strict = MergeOptions().withRules(InputRules.strict)
    val back   = mapper.prepare(mapper.write(c, view, WriteOptions().withAccess(true)), c, View.all[Customer], strict)
    line(s"read back strictly: problems ${back.problems.all.size}, notes ${back.notes.size}")
    line(s"the patch ignores it: ${outcome(mapper.patch[Customer](j("{'name':'B','$access':['name']}")).json.render)}")
    line(s"another name is not ignored by this mapper: ${outcome(mapper.prepare(j("{'_may':[]}"), c, View.all[Customer], strict).orThrow())}")
  }
