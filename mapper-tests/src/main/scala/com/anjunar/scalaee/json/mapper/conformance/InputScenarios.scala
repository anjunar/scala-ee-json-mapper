package com.anjunar.scalaee.json.mapper.conformance

import java.util.UUID

import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, mapper, outcome, section}
import com.anjunar.scalaee.json.mapper.conformance.PilotScenarios.show
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, ObjectAccess, ObjectState, ReferenceRequest, Resolution}
import com.anjunar.scalaee.property.*
import com.anjunar.scalaee.property.path.{each, PropertyPath}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel}

/** A resolver over a fixed set of objects, as a persistence context is (docs/ARCHITECTURE.md 9.4). It logs each round;
  * an identity it does not know is `New` or, with `creates = false`, refused.
  */
final class Store(entries: (Any, AnyRef)*) extends EntityResolver:
  private val byId     = scala.collection.mutable.LinkedHashMap.from(entries)
  val log              = ArrayBuffer.empty[String]
  var creates          = true
  var refuse: Set[Any] = Set.empty

  def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] =
    log += requests.map(r => s"${r.actual.name} ${Store.short(r.id)} at ${r.path.mkString("/", "/", "")}${if r.held.isDefined then " (held)" else ""}")
      .mkString(s"round ${log.size + 1}: ", ", ", "")
    requests.map { r =>
      if refuse(r.id) then Resolution.Refused("not yours")
      else
        byId.get(r.id) match
          case Some(o) => Resolution.Existing(o)
          case None    => if creates then Resolution.New else Resolution.Refused("unknown")
    }

object Store:
  def short(v: Any): String = v match
    case u: UUID => u.toString.takeRight(4)
    case other   => String.valueOf(other)

  def of(entities: Entity*): Store = Store(entities.map(e => (e.id.get: Any) -> (e: AnyRef))*)

/** A sequence that loads its elements on first use and reports it, as the ORM's collections load on access (ORM 4.2;
  * XR-O3, docs/ARCHITECTURE.md 9.3). The mapper takes it from its member without using it, as it takes a holder.
  * Property has no holder in the state "not loaded" yet (Property's XR-O2), so a plain member stands in for one.
  */
final class Loading[A](label: String, report: String => Unit, load: () => Vector[A])
    extends scala.collection.immutable.AbstractSeq[A] with scala.collection.immutable.IndexedSeq[A]:
  private var content: Vector[A] | Null = null
  private def elements: Vector[A] =
    if content == null then
      report(s"load $label")
      content = load()
    content.nn
  def apply(i: Int): A = elements(i)
  def length: Int      = elements.length

/** An access control from two predicates on property names; logs what it is asked if `log` is given. */
final class ByName(read: String => Boolean, write: String => Boolean, log: ArrayBuffer[String] | Null = null) extends AccessControl:
  private def name(v: AnyRef | Null): String = if v == null then "null" else v.getClass.getSimpleName
  private val access: ObjectAccess = new ObjectAccess:
    def mayRead(property: LogicalProperty[?]): Boolean  = read(property.name)
    def mayWrite(property: LogicalProperty[?]): Boolean = write(property.name)
    def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess =
      if log != null then log.nn += s"nested ${property.name}: ${name(value)}, $state"
      this
  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess =
    if log != null then log.nn += s"root: ${name(target)}, $state"
    access

/** J3's scenarios (docs/ARCHITECTURE.md 21.2): `read`, `prepare` and `apply`, the resolver's rounds, collections, the
  * input rules, problems and notes, the stale check, `Patch` and the narrowing of a view below the root.
  */
object InputScenarios:

  def run(): Unit =
    read()
    readProblems()
    mergeHolders()
    mergeRules()
    mergeReferences()
    mergeIdentities()
    mergeRounds()
    mergeCollections()
    mergeValues()
    mergeStale()
    mergeAccess()
    patch()
    narrowing()
    regression()

  private def id(e: Entity): String = e.id.get.toString

  /** Every holder of a customer, for counting what a merge notifies. */
  private def holders(c: Customer): Seq[Observable] =
    Seq(c.name, c.email, c.role, c.vip, c.home, c.tags, c.roles, c.scores, c.balance, c.ratio, c.version, c.label,
      c.home.get.street, c.home.get.city, c.home.get.zip)

  private def counting(os: Seq[Observable]): (() => Int, Subscriptions) =
    var n    = 0
    val subs = Subscriptions()
    os.foreach(o => subs += o.onInvalidate(() => n += 1))
    (() => n, subs)

  // -------------------------------------------------------------------------------------------------------------------

  private def read(): Unit = section("read") {
    Ids.reset(3000)
    val written = mapper.write(Main.customer())
    val created = mapper.prepareNew[Customer](written)
    show(created)
    check("Customer: write(read(write(x))) == write(x)", mapper.write(created.apply().target) == written)
    val person = mapper.read[Person](j(
      """{'id': '00000000-0000-0000-0000-000000000001', 'name': 'Grace', 'age': 85, 'e_mail': 'grace@example.org',
        | 'nicknames': ['amazing'], 'location': {'x': 1.5, 'y': -2}, 'big': 9007199254740993, 'takenOnly': 'taken'}""".stripMargin))
    line(s"Person: ${mapper.write(person).render}; takenOnly ${person.takenOnly}")
    check("the document's identity on a created object (6.8, rule 3)", person.id == new UUID(0L, 1L))
    line(s"Shape: ${mapper.write[Shape](mapper.read[Shape](j("{'@type': 'Rect', 'corner': {'x': 1, 'y': 1}, 'width': 2, 'height': 3}"))).render}")
    check("a case object is its instance", mapper.read[Shape](j("{'@type': 'NoShape'}")) eq NoShape)
    val g     = Gallery()
    val img   = Image(); img.title.set("sea"); img.width.set(640)
    val photo = Photo(); photo.title.set("cat"); photo.camera.set("X100")
    val clip  = Video(); clip.title.set("intro"); clip.seconds.set(90L)
    g.items.setAll(Seq(img, photo, clip)); g.cover.set(Some(clip)); g.photos.setAll(Seq(photo))
    g.shapes.setAll(Seq(Circle(Point(0, 0), 1), Rect(Point(1, 1), 2, 3), NoShape))
    val gw = mapper.write(g)
    val gc = mapper.prepareNew[Gallery](gw)
    line(s"Gallery: ${gc.created.size} created, ${gc.rounds} rounds, ${gc.requests} identities")
    check("Gallery: write(read(write(x))) == write(x)", mapper.write(gc.apply().target) == gw)
    line(s"Option at the root: ${mapper.read[Option[Point]](Json.Null)} ${mapper.write(mapper.read[Option[Point]](j("{'x': 1, 'y': 2}"))).render}")
    line(s"List at the root: ${mapper.read[List[Role]](j("['Admin', 'Guest']"))}")
    line(s"Map at the root: ${mapper.read[Map[String, Int]](j("{'a': 1, 'b': 2}"))}")
    val f  = mapper.write(Forms())
    check("Forms, every form of 6.4: write(read(write(x))) == write(x)", mapper.write(mapper.read[Forms](f)) == f)
    val data = mapper.write(Data(Main.customer(), Vector(Link("self", "/c"))))
    check("Data[Customer]: write(read(write(x))) == write(x)", mapper.write(mapper.read[Data[Customer]](data)) == data)
    val page = mapper.write(Page(Vector(Person(name = "Ken")), 1L))
    check("Page[Person]: write(read(write(x))) == write(x)", mapper.write(mapper.read[Page[Person]](page)) == page)
    val node = mapper.read[Node](j("{'name': 'a', 'next': {'name': 'b', 'next': null}}"))
    line(s"Node: ${node.name} -> ${node.next.map(_.name)}")
    line("Labelled: inlined maps are read from phase J6 on; until then their keys are unknown:")
    val l = Labelled("tagged", Map("color" -> "red")); l.more.setAll(Seq("weight" -> 3))
    show(mapper.prepareNew[Labelled](mapper.write(l)))
    line("a view takes only what it selects:")
    show(mapper.prepareNew[Customer](j("{'name': 'N', 'email': 'e@example.org'}"), View[Customer](_.name)))
    val target = Customer()
    val asNew  = mapper.prepare(j("{'id': '00000000-0000-0000-0000-000000000002', 'name': 'N'}"), target, View.all[Customer], MergeOptions.newTarget)
    show(asNew)
    check("a target declared new takes the document's identity (9.3)", { asNew.apply(); target.id.get == new UUID(0L, 2L) })
  }

  private def readProblems(): Unit = section("read-problems") {
    line("all problems of a document at once, nothing created:")
    show(mapper.prepareNew[Person](j(
      "{'name': 5, 'age': 'x', 'nicknames': [1, 'a'], 'location': {'x': '1'}, 'e_mail': false, 'big': 1.5}")))
    line(s"not an object at the root: ${outcome(mapper.read[Customer](j("[1]")))}")
    line(s"null at the root: ${outcome(mapper.read[Customer](Json.Null))}")
    line(s"an unknown subtype: ${outcome(mapper.read[Shape](j("{'@type': 'Hexagon'}")))}")
    line(s"no type key at a polymorphic position: ${outcome(mapper.read[Shape](j("{'radius': 1}")))}")
    line(s"a type key that is no string: ${outcome(mapper.read[Shape](j("{'@type': 5}")))}")
    // XR-UI11: under UnknownType.Declared a concrete declared class reads an unknown or missing type key, noted.
    val declaring = MergeOptions.default.withRules(InputRules.lenient.withUnknownType(UnknownType.Declared))
    def declared(r: PreparedChange[?]): String =
      if !r.ok then r.problems.all.mkString("; ")
      else r.apply().target.getClass.getSimpleName + r.notes.map(n => s"; $n").mkString
    line(s"unknownType = Declared, an unknown subtype of a concrete class: ${declared(mapper.prepareNew[Image](j("{'@type': 'Song', 'width': 3}"), View.all[Image], declaring))}")
    line(s"unknownType = Declared, no type key: ${declared(mapper.prepareNew[Image](j("{'width': 2}"), View.all[Image], declaring))}")
    line(s"unknownType = Declared, a known one: ${declared(mapper.prepareNew[Image](j("{'@type': 'Photo'}"), View.all[Image], declaring))}")
    line(s"unknownType = Declared, an abstract declared class: ${declared(mapper.prepareNew[Shape](j("{'@type': 'Hexagon'}"), View.all[Shape], declaring))}")
    line(s"a constructor parameter without a default: ${outcome(mapper.read[Coupon](j("{'percent': 5}")))}")
    line(s"with it: ${outcome(mapper.write(mapper.read[Coupon](j("{'code': 'X'}"))))}")
    line(s"a constructor that refuses its arguments: ${outcome(mapper.read[Discount](j("{'rate': {'value': 150}}")))}")
    line(s"a holder as a constructor parameter: ${outcome(mapper.write(mapper.read[Held](j("{'title': 'T', 'tags': ['a']}"))))}")
    line(s"and without it: ${outcome(mapper.read[Held](j("{'tags': ['a']}")))}")
    line(s"map keys of the wrong form: ${outcome(mapper.read[Map[Int, String]](j("{'x': 'a', '2': 'b'}")))}")
    line(s"an unknown enum case: ${outcome(mapper.read[Role](j("'Boss'")))}")
    line(s"an Int out of range: ${outcome(mapper.read[Int](j("99999999999")))}")
    line(s"a null target: ${outcome(mapper.prepare[Customer](j("{}"), null.asInstanceOf[Customer]))}")
    line(s"a merge at a root that is no object: ${outcome(mapper.prepare[List[Int]](j("[1]"), List(1)))}")
    line(s"applying a change with problems: ${outcome(mapper.prepareNew[Coupon](j("{}")).apply())}")
  }

  private def mergeHolders(): Unit = section("merge-holders") {
    Ids.reset(3100)
    val c          = Main.customer()
    val home       = c.home.get
    val (n, subs)  = counting(holders(c))
    val prepared = mapper.prepare(j(
      """{'name': 'Ada L', 'vip': false, 'home': {'city': 'London', 'zip': null}, 'tags': ['b', 'c'],
        | 'roles': ['Guest', 'Editor'], 'scores': {'math': 4}, 'balance': {'amount': 13}, 'ratio': 0.5}""".stripMargin), c)
    show(prepared)
    check("phase 1 notified nobody", n() == 0)
    val applied = prepared.apply()
    line(s"applied: ${applied.changes.size} changes; listener calls: ${n()}")
    check("one notification per changed property, and one for the derived label", n() == prepared.changes.size + 1)
    check("home merged in place (9.5)", c.home.get eq home)
    check("a missing key leaves the property: email", c.email.get == "ada@example.org")
    check("null clears an Option: zip", home.zip.get.isEmpty)
    check("a set keeps the document's order", c.roles.snapshot == Vector(Role.Guest, Role.Editor))
    check("an immutable value is rebuilt with what the document omits: currency", c.balance.get == Money(BigDecimal(13), "EUR"))
    line(s"state: ${mapper.write(c).render}")
    subs.close()
    val (n2, subs2) = counting(holders(c))
    val again       = mapper.prepare(mapper.write(c), c)
    show(again)
    again.apply()
    check("merging what was just written plans nothing and notifies nobody", again.isEmpty && n2() == 0)
    subs2.close()
  }

  private def mergeRules(): Unit = section("merge-rules") {
    val view = View[Customer](_.name, _.label, _.tags, _.email)
    for rules <- Seq(InputRules.lenient, InputRules.strict) do
      Ids.reset(3200)
      val c      = Main.customer()
      val source = Property("Bound Name")
      c.name.bind(source)
      line(s"$rules, a document that asks for what the rules refuse:")
      show(mapper.prepare(j("{'shoe': 44, 'label': 'X', 'name': 'Other', 'email': 'e@example.org', 'tags': null, 'version': 8}"), c, view,
        MergeOptions.default.withRules(rules)))
      line(s"$rules, the same properties with their current values (refinement 1):")
      show(mapper.prepare(j(s"{'label': '${c.label.get}', 'name': 'Bound Name', 'version': 7}"), c, view, MergeOptions.default.withRules(rules)))
    Ids.reset(3250)
    val c = Main.customer()
    val noEmail = mapper.withAccess(ByName(_ => true, _ != "email"))
    line("denied, lenient and strict:")
    show(noEmail.prepare(j("{'email': 'x@example.org', 'name': 'N'}"), c))
    show(noEmail.prepare(j("{'email': 'x@example.org', 'name': 'N'}"), c, View.all[Customer], MergeOptions.default.withRules(InputRules.strict)))
    line("refinement 2, a property the caller may neither read nor write does not exist for the caller:")
    show(mapper.withAccess(ByName(_ != "email", _ != "email")).prepare(j("{'email': 'x@example.org'}"), c, View.all[Customer],
      MergeOptions.default.withRules(InputRules.strict)))
    line("one the caller may write and not read is written without a comparison, its value before undisclosed (Q-J18):")
    val writeOnly = mapper.withAccess(ByName(_ != "email", _ => true))
    show(writeOnly.prepare(j("{'email': 'x@example.org'}"), c, View.all[Customer], MergeOptions.default.withRules(InputRules.strict)))
    show(writeOnly.prepare(j(s"{'email': '${c.email.get}'}"), c, View.all[Customer], MergeOptions.default.withRules(InputRules.strict)))
    line(s"another identity at the root: ${outcome(mapper.merge(j("{'id': '00000000-0000-0000-0000-000000000001'}"), c))}")
    line(s"the root's own identity is no change: ${mapper.prepare(j(s"{'id': '${c.id.get}'}"), c)}")
    val (u, _, _) = Main.blog()
    line(s"another class at the root: ${outcome(mapper.merge[Entity](j("{'@type': 'Admin'}"), u))}")
    line(s"an immutable root: ${outcome(mapper.merge(j("{'amount': 1}"), Money(BigDecimal(2))))}")
    val strict = JsonMapper.builder.access(AccessControl.permitAll).inputRules(InputRules.strict).build()
    line(s"strict on the builder: ${outcome(strict.merge(j("{'shoe': 44}"), c))}")
    line(s"lenient for one call: ${strict.prepare(j("{'shoe': 44}"), c, View.all[Customer], MergeOptions.default.withRules(InputRules.lenient)).notes.mkString}")
    line(s"rules as a value: ${InputRules.lenient.copy(unknownProperty = true, bound = true)}")
  }

  private def mergeReferences(): Unit = section("merge-references") {
    def fixture(): (User, User, BlogPost, Tag, Tag, Tag, Store) =
      val (u, p1, _) = Main.blog()
      val bob        = User(); bob.nickName.set("bob")
      val t3         = Tag(); t3.label.set("scala.js")
      val tags       = p1.tags.snapshot
      (u, bob, p1, tags(0), tags(1), t3, Store.of(u, bob, tags(0), tags(1), t3))
    def merge(doc: String, store: Store, p: BlogPost, view: View[BlogPost] = View.all[BlogPost]): PreparedChange[BlogPost] =
      val prepared = mapper.withResolver(store).prepare(j(doc), p, view)
      show(prepared)
      store.log.foreach(l => line(s"  $l"))
      store.log.clear()
      if prepared.ok then prepared.apply()
      prepared

    val (u, bob, p, t1, t2, t3, store) = fixture()
    line("another identity replaces the reference; neither object is written:")
    merge(s"{'author': {'id': '${id(bob)}'}}", store, p)
    check("author is bob, ada and bob unchanged", p.author.get.contains(bob) && u.nickName.get == "ada" && bob.nickName.get == "bob")
    check("inverse relations are not the mapper's (9.6): ada still lists the post", u.posts.snapshot.contains(p))
    line("the held identity goes to the resolver too, and is merged into:")
    merge(s"{'author': {'id': '${id(bob)}', 'nickName': 'bobby'}}", store, p)
    line("a missing key keeps, null clears:")
    merge("{'title': 'Hello again'}", store, p)
    merge("{'author': null}", store, p)
    check("author cleared", p.author.get.isEmpty)
    line("an object without an identity is new (6.8, rule 3):")
    p.author.set(Some(u))
    merge("{'author': {'nickName': 'newbie'}}", store, p)
    check("a new User, ada unchanged", p.author.get.exists(a => !(a eq u) && a.nickName.get == "newbie") && u.nickName.get == "ada")
    line("null and the empty string are no identity yet (6.8, rule 4):")
    merge("{'author': {'id': null, 'nickName': 'n1'}}", store, p)
    merge("{'author': {'id': '', 'nickName': 'n2'}}", store, p)
    line("identities of the wrong form:")
    for bad <- Seq("42", "'not-a-uuid'", "{}") do merge(s"{'author': {'id': $bad}}", store, p)
    line("refused by the resolver:")
    store.creates = false
    merge("{'author': {'id': '00000000-0000-0000-0000-000000000063', 'nickName': 'x'}}", store, p)
    store.refuse = Set(bob.id.get)
    merge(s"{'author': {'id': '${id(bob)}'}}", store, p)
    store.creates = true; store.refuse = Set.empty
    line("collections of references:")
    p.author.set(Some(u))
    merge(s"{'tags': [{'id': '${id(t2)}'}, {'id': '${id(t3)}', 'label': 'scalajs'}]}", store, p)
    check("tags t2, t3; t1 unchanged", p.tags.snapshot == Vector(t2, t3) && t1.label.get == "scala" && t3.label.get == "scalajs")
    merge("{'tags': []}", store, p)
    merge(s"{'tags': [{'id': '${id(t1)}'}, {'id': '${id(t1)}'}]}", store, p)
    line("a value that is no object for a reference:")
    merge("{'author': 'ada'}", store, p)
    line("a view that does not select author: refused before the resolver is asked:")
    merge(s"{'title': 'T', 'author': {'id': '${id(bob)}'}}", store, p, View[BlogPost](_.title))
    line("a class change at a polymorphic position (6.7):")
    val board = Board(); board.members.setAll(Seq(u))
    val bp    = mapper.withResolver(store).prepare(j(s"{'members': [{'@type': 'Admin', 'id': '${id(u)}'}]}"), board)
    show(bp)
    board.members.setAll(Seq.empty)
    show(mapper.withResolver(store).prepare(j(s"{'members': [{'@type': 'Admin', 'id': '${id(u)}'}]}"), board))
    store.log.foreach(l => line(s"  $l"))
    store.log.clear()
    show(mapper.withResolver(store).prepare(j(s"{'members': [{'@type': 'User', 'id': '${id(u)}'}, {'id': '${id(bob)}'}]}"), board))
    store.log.clear()
    line("resolvers that break the contract (9.4, rule 6):")
    def answering(f: Seq[ReferenceRequest] => Seq[Resolution]): JsonMapper = mapper.withResolver(new EntityResolver:
      def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] = f(requests)
    )
    val doc = j(s"{'author': {'id': '${id(bob)}'}}")
    line(s"another class: ${outcome(answering(rs => rs.map(_ => Resolution.Existing(t1))).prepare(doc, p))}")
    line(s"another identity: ${outcome(answering(rs => rs.map(_ => Resolution.Existing(u))).prepare(doc, p))}")
    line(s"too few answers: ${outcome(answering(_ => Seq.empty).prepare(doc, p))}")
    line(s"Existing(null): ${outcome(answering(rs => rs.map(_ => Resolution.Existing(null))).prepare(doc, p))}")
    val failing = answering(_ => throw UnsupportedOperationException("the database is down"))
    line(s"an exception propagates unchanged: ${try { failing.prepare(doc, p); "no exception" } catch case e: UnsupportedOperationException => s"UnsupportedOperationException: ${e.getMessage}"}")
    line(s"the resolver of the mapper: ${mapper.resolver}; withResolver: ${mapper.withResolver(EntityResolver.none).resolver}")
    show(mapper.withResolver(EntityResolver.none).prepare(doc, p))
  }

  /** One object per class and identity in a call (9.4, Q-J16, decided by the owner): the places of an identity agree or
    * the document has the problem `identity-conflict`; a later place gives what an earlier one lacks.
    */
  private def mergeIdentities(): Unit = section("merge-identities") {
    import com.anjunar.scalaee.json.mapper.conformance.model.pilot
    val pm = PilotScenarios.mapper
    def addresses(c: pilot.Customer): String =
      s"home ${c.home.get.id.get} ${c.home.get.street.get} ${c.home.get.city.get}; addresses " +
        c.addresses.snapshot.map(a => s"${a.id.get} ${a.street.get} ${a.city.get}").mkString(", ")
    line("a new identity at two places is one object; the second place names only the identity:")
    val c1 = PilotScenarios.customer()
    val r1 = pm.prepare(j("{'home': {'id': 20, 'street': 'New St 7', 'city': 'Ogdenville'}, 'addresses': [{'id': 11}, {'id': 20}]}"), c1)
    show(r1)
    r1.apply()
    line(addresses(c1))
    check("home and the second address are one new object", c1.home.get eq c1.addresses(1))
    line("the places agree, and the second gives a name the first does not:")
    val c2 = PilotScenarios.customer()
    val r2 = pm.prepare(j("{'home': {'id': 20, 'street': 'New St 7'}, 'addresses': [{'id': 20, 'street': 'New St 7', 'city': 'Ogdenville'}]}"), c2)
    show(r2)
    r2.apply()
    line(addresses(c2))
    check("one object, with the city of the second place", (c2.home.get eq c2.addresses(0)) && c2.home.get.city.get == "Ogdenville")
    line("the places contradict each other: identity-conflict at the later place, naming the earlier one:")
    val c3 = PilotScenarios.customer()
    show(pm.prepare(j("{'home': {'id': 20, 'street': 'New St 7'}, 'addresses': [{'id': 20, 'street': 'Old Rd 9'}]}"), c3))
    show(pm.prepare(j("{'addresses': [{'id': 11, 'street': 'Elm St 2'}], 'home': {'id': 11, 'street': 'Elm Street 2'}}"), c3))
    line("the target holds an identity at one place and not at another: contained answers Existing there and New here; the")
    line("object held is the object of both places:")
    val c4  = PilotScenarios.customer()
    val elm = c4.addresses(0)
    val r4  = pm.prepare(j("{'home': {'id': 11}, 'addresses': [{'id': 11, 'street': 'Elm St 2b'}, {'id': 12}]}"), c4)
    show(r4)
    r4.apply()
    line(addresses(c4))
    check("home is the address 11 the customer held; nothing is created", (c4.home.get eq elm) && elm.street.get == "Elm St 2b" && r4.created.isEmpty)

    val (u, p, p2) = Main.blog()
    val t3         = Tag(); t3.label.set("scala.js")
    p2.tags.setAll(Seq(t3))
    val store = Store.of(u, p2)
    def merge(doc: String): Unit =
      show(mapper.withResolver(store).prepare(j(doc), p))
      store.log.foreach(l => line(s"  $l"))
      store.log.clear()
    line("a place below the root that names the root's identity is the root (the store does not know the post):")
    merge(s"{'title': 'Hello', 'author': {'id': '${id(u)}', 'posts': [{'id': '${id(p)}'}, {'id': '${id(p2)}'}]}}")
    merge(s"{'title': 'Hello', 'author': {'id': '${id(u)}', 'posts': [{'id': '${id(p)}', 'title': 'Hi'}, {'id': '${id(p2)}'}]}}")
    line("contained answers New where the target does not hold an identity and Existing where it does; once a round has")
    line("created the object, a later round's Existing is identity-conflict:")
    show(mapper.prepare(j(s"{'tags': [{'id': '${id(t3)}'}], 'author': {'id': '${id(u)}', 'posts': [{'id': '${id(p2)}', 'tags': [{'id': '${id(t3)}'}]}]}}"), p))

    line("new objects that refer to each other through properties written after construction:")
    val made = mapper.prepareNew[User](j(
      "{'id': '00000000-0000-0000-0000-000000000e01', 'nickName': 'neo', 'posts': [{'id': '00000000-0000-0000-0000-000000000e02', 'title': 'Hi', 'author': {'id': '00000000-0000-0000-0000-000000000e01'}}]}"))
    show(made)
    val neo = made.apply().target
    check("the post's author is the user created", neo.posts(0).author.get.exists(_ eq neo))
    line("new objects that refer to each other through constructor parameters cannot be constructed:")
    show(mapper.prepareNew[Chain](j("{'id': 1, 'label': 'a', 'next': {'id': 2, 'label': 'b', 'next': {'id': 1}}}")))
    line("a later place gives a constructor parameter the first lacks; required waits for every place:")
    val chains = mapper.prepareNew[List[Chain]](j("[{'id': 1}, {'id': 2, 'label': 'b', 'next': {'id': 1, 'label': 'a'}}]"))
    show(chains)
    val cs = chains.apply().target
    check("one Chain 1, labelled a, the next of Chain 2", cs(0).label == "a" && cs(1).next.exists(_ eq cs(0)))
    show(mapper.prepareNew[List[Chain]](j("[{'id': 3, 'next': {'id': 4, 'label': 'd'}}]")))
  }

  private def mergeRounds(): Unit = section("merge-rounds") {
    Ids.reset(3300)
    def article(name: String): Article = { val a = Article(); a.name.set(name); a }
    val pen = article("Pen"); val ink = article("Ink"); val pad = article("Pad")
    def orderLine(q: Int, a: Article): OrderLine = { val l = OrderLine(); l.quantity.set(q); l.article.set(Some(a)); l }
    val l1 = orderLine(2, pen); val l2 = orderLine(1, ink)
    val order = Order(); order.number.set("A-1"); order.lines.setAll(Seq(l1, l2))
    val store = Store(Seq(pen, ink, pad).map(a => (a.id.get: Any) -> (a: AnyRef)) ++ Seq(l1, l2).map(l => (l.id.get: Any) -> (l: AnyRef))*)
    val fresh = new UUID(0L, 3399L)
    val doc = j(
      s"""{'number': 'A-2', 'lines': [
         | {'id': '${l1.id.get}', 'quantity': 3, 'article': {'id': '${pen.id.get}'}},
         | {'id': '${l2.id.get}', 'article': {'id': '${pad.id.get}'}},
         | {'id': '$fresh', 'quantity': 5, 'article': {'id': '${ink.id.get}', 'name': 'Ink (blue)'}}],
         | 'shipTo': {'street': 'Dock 1', 'city': 'Hamburg'}}""".stripMargin)
    val prepared = mapper.withResolver(store).prepare(doc, order)
    show(prepared)
    store.log.foreach(l => line(s"  $l"))
    check("two rounds: the lines, then their articles (9.4)", prepared.rounds == 2 && prepared.requests == 6)
    prepared.apply()
    check("lines kept by identity, one created with the document's identity", (order.lines(0) eq l1) && (order.lines(1) eq l2) && order.lines(2).id.get == fresh)
    check("an article merged into in the second round", ink.name.get == "Ink (blue)")
    line(s"state: ${mapper.write(order).render}")
  }

  private def mergeCollections(): Unit = section("merge-collections") {
    val home    = Address(); home.street.set("Elm 1")
    val email   = Contact("email", "a@example.org")
    val phone   = Contact("phone", "123")
    val profile = Profile("Ann", Vector(email, phone), Map("theme" -> "light"), Point(0, 0), Some(home))
    line("embedded objects in a plain Vector, by position (9.5):")
    val p1 = mapper.prepare(j(
      "{'contacts': [{'value': 'b@example.org'}, {'kind': 'phone', 'value': '123'}, {'kind': 'fax', 'value': '9'}], 'settings': {'theme': 'dark', 'lang': 'de'}}"), profile)
    show(p1)
    p1.apply()
    check("the first two merged in place, the third created", (profile.contacts(0) eq email) && (profile.contacts(1) eq phone) && profile.contacts(2).kind == "fax")
    val p2 = mapper.prepare(j("{'contacts': [{'kind': 'email', 'value': 'b@example.org'}]}"), profile)
    show(p2)
    p2.apply()
    check("a shorter array drops the rest", profile.contacts == Vector(email))
    line("an embedded object in an Option, created and then merged in place:")
    profile.home = None
    show(mapper.prepare(j("{'home': {'street': 'Oak 2'}}"), profile))
    profile.home = Some(home)
    show(mapper.prepare(j("{'home': {'street': 'Oak 2'}}"), profile))
    line("embedded objects in a map's values, by key:")
    Ids.reset(3400)
    val order = Order()
    val gift  = Remark("wrap it")
    order.remarks.setAll(Seq("gift" -> gift, "old" -> Remark("drop me")))
    val p3 = mapper.prepare(j("{'remarks': {'gift': {'pinned': true}, 'call': {'text': 'before noon'}}}"), order)
    show(p3)
    p3.apply()
    check("gift merged in place, old removed, call created", (order.remarks("gift") eq gift) && gift.pinned && order.remarks.size == 2)
    line("sets and maps of values:")
    Ids.reset(3410)
    val c = Main.customer()
    show(mapper.prepare(j("{'roles': ['Guest', 'Admin'], 'scores': {'art': 1, 'math': 3}}"), c))
    show(mapper.prepare(j("{'roles': ['Editor', 'Guest', 'Editor'], 'scores': {}}"), c))
    line("one key twice in another spelling: the first value is created and not placed (9.3):")
    show(mapper.prepare(j("{'slots': {'0': {'text': 'a'}, '-0': {'text': 'b'}}}"), Agenda()))
  }

  private def mergeValues(): Unit = section("merge-values") {
    val profile = Profile(location = Point(1, 2))
    line("an immutable value is rebuilt from the current one and the document (6.6):")
    show(mapper.prepare(j("{'location': {'x': 5}}"), profile))
    line("rebuilt equal, it is the current one: nothing planned")
    show(mapper.prepare(j("{'location': {'x': 1, 'y': 2}}"), profile))
    line("a value whose constructor refuses the document:")
    show(mapper.prepare(j("{'rate': {'value': 101}, 'name': 'x'}"), Discount()))
    show(mapper.prepare(j("{'rate': {'value': 20}, 'coupons': [{'code': 'A'}, {'percent': 3}]}"), Discount()))
    line("a val in the constructor of a mutable class is read-only (6.6):")
    show(mapper.prepare(j("{'kind': 'special', 'count': 3}"), Mixed()))
    show(mapper.prepare(j("{'kind': 'special', 'count': 3}"), Mixed(), View.all[Mixed], MergeOptions.default.withRules(InputRules.strict)))
    line("an Option identity, None until assigned (6.8, rule 4):")
    val nb = Notebook()
    val p1 = mapper.prepare(j("{'current': {'text': 'first'}, 'drafts': [{'text': 'a'}, {'id': null, 'text': 'b'}]}"), nb)
    show(p1)
    p1.apply()
    val d = nb.current.get.get
    show(mapper.prepare(j("{'current': {'text': 'edited'}}"), nb))
    d.id = Some(new UUID(0L, 77L))
    show(mapper.prepare(j("{'current': {'text': 'edited'}}"), nb))
    show(mapper.prepare(j("{'current': {'id': '00000000-0000-0000-0000-00000000004d', 'text': 'edited'}}"), nb))
    line(s"read creates an immutable root: ${mapper.write(mapper.read[Money](j("{'amount': 5}"))).render}")
    val held = Held(Property("t"))
    show(mapper.prepare(j("{'title': 'T2', 'tags': ['x']}"), held))
  }

  private def mergeStale(): Unit = section("merge-stale") {
    Ids.reset(3500)
    val c = Main.customer()
    val p1 = mapper.prepare(j("{'name': 'B', 'vip': false}"), c)
    c.name.set("changed meanwhile")
    line(s"a planned property changed since phase 1: ${outcome(p1.apply())}")
    check("nothing was written: vip unchanged", c.vip.get)
    val p2 = mapper.prepare(j("{'name': 'B'}"), c)
    c.name.bind(Property("source"))
    line(s"a planned property bound since phase 1: ${outcome(p2.apply())}")
    c.name.unbind()
    val p3 = mapper.prepare(j("{'name': 'B'}"), c)
    p3.apply()
    line(s"applied twice: ${outcome(p3.apply())}")
    val p4 = mapper.prepare(j("{'tags': ['a', 'b', 'c']}"), c)
    c.tags.setAll(Seq("a", "b"))
    line(s"the same value written meanwhile is no change: ${outcome(p4.apply())}")
    val p5 = mapper.prepare(j("{'roles': ['Guest', 'Admin']}"), c)
    c.roles.setAll(Seq(Role.Guest, Role.Admin))
    line(s"a set in another order is the same set: ${outcome(p5.apply())}")
  }

  private def mergeAccess(): Unit = section("merge-access") {
    val (u, p, _) = Main.blog()
    val t1        = p.tags(0)
    val log       = ArrayBuffer.empty[String]
    val m         = mapper.withAccess(ByName(_ != "email", _ != "content", log))
    val prepared = m.prepare(j(
      s"{'title': 'T', 'content': 'C', 'author': {'nickName': 'x', 'email': 'x@example.org'}, 'tags': [{'id': '${id(t1)}', 'label': 'S'}, {'label': 'new'}]}"), p)
    show(prepared)
    log.foreach(l => line(s"  $l"))
    log.clear()
    line("created objects are asked with the value null and the state New; the root of read too:")
    show(m.prepareNew[BlogPost](j("{'title': 'T', 'author': {'nickName': 'x'}}")))
    log.foreach(l => line(s"  $l"))
    log.clear()
    line("a target declared new:")
    show(m.prepare(j("{'title': 'T'}"), BlogPost(), View.all[BlogPost], MergeOptions.newTarget))
    log.foreach(l => line(s"  $l"))
  }

  private def patch(): Unit = section("patch") {
    Ids.reset(3600)
    val a = Main.customer(); val b = Main.customer()
    val patch = mapper.patch[Customer](j("{'name': 'Patched', 'tags': ['x'], 'home': {'city': 'Bonn'}}"))
    line(s"patch: $patch; toJson ${patch.toJson.render}")
    show(mapper.prepare(patch, a))
    show(mapper.prepare(patch, b))
    line(s"problems found without a target: ${outcome(mapper.patch[Customer](j("{'name': 5, 'shoe': 1, 'tags': [1], 'roles': null, 'id': null}")))}")
    val strict = JsonMapper.builder.access(AccessControl.permitAll).inputRules(InputRules.strict).build()
    line(s"strict: ${outcome(strict.patch[Customer](j("{'shoe': 1, 'label': 'x', 'roles': null}")))}")
    line(s"a view: ${outcome(strict.patch[BlogPost](j("{'title': 't', 'content': 'c'}"), View[BlogPost](_.title)))}")
    line(s"a polymorphic position without a type key: ${outcome(mapper.patch[Board](j("{'members': [{'nickName': 'n', 'permissions': ['all']}, {'nope': 1}]}")))}")
    line(s"with strict rules: ${outcome(strict.patch[Board](j("{'members': [{'nope': 1}]}")))}")
    line(s"an unknown subtype: ${outcome(mapper.patch[Board](j("{'members': [{'@type': 'Robot'}]}")))}")
    val lenientPatch = mapper.patch[Customer](j("{'label': 'x', 'name': 'N'}"))
    line(s"what the rules decide per object is decided at prepare: ${strict.prepare(lenientPatch, a)}")
  }

  private def narrowing(): Unit = section("narrowing") {
    val (u, _, _) = Main.blog()
    val admin     = Admin(); admin.nickName.set("root"); admin.permissions.setAll(Seq("all"))
    val board     = Board(); board.members.setAll(Seq(u, admin))
    val view = View[Board](_.members.each.version).narrowAt(PropertyPath[Board](_.members.each), View[Admin](_.permissions))
    line(s"view: $view")
    line(s"written: ${mapper.write(board, view).render}")
    val doc = j(s"{'members': [{'@type': 'User', 'id': '${id(u)}', 'nickName': 'z', 'version': 3}, {'@type': 'Admin', 'id': '${id(admin)}', 'permissions': ['read']}]}")
    show(mapper.prepare(doc, board, view))
    line(s"schema: ${mapper.schema[Board](view, SchemaFor.Update).render}")
    check("equal narrowings are equal", view == View[Board](_.members.each.version).narrowAt(PropertyPath[Board](_.members.each), View[Admin](_.permissions)))
  }

  /** The old mapper's input tests (json-mapper 1.2.0, `src/test/scala`) as a regression list (21.2): one line per
    * expectation, named after its suite. Where the successor answers differently by design, the line says so and the
    * J3 report names the decision. TemporalSpec is J4's (`-time`); LegacyApiSpec tests an API the successor does not
    * have.
    */
  private def regression(): Unit = section("regression") {
    def fixture(): (User, User, BlogPost, Store) =
      val (u, p, _) = Main.blog()
      val bob       = User(); bob.nickName.set("bob")
      (u, bob, p, Store.of(u, bob) )
    def problems(r: PreparedChange[?]): String = r.problems.all.map(p => s"${p.pathText} ${p.code}").mkString(", ")

    locally {
      val (_, _, p, store) = fixture()
      val r = mapper.withResolver(store).prepare(j("{'title': 5, 'content': [], 'version': 'x', 'tags': {}, 'author': 3}"), p)
      line(s"InputErrorSpec, every error at once: ${problems(r)}")
      check("InputErrorSpec: nothing is written while one property is invalid", outcome(mapper.merge(j("{'title': 'ok', 'version': 'x'}"), p)).startsWith("JsonMappingException") && p.title.get == "Hello")
      check("InputErrorSpec: a root that is no object", problems(mapper.prepare(j("[]"), p)) == "/ type-mismatch")
      check("InputErrorSpec: the exception is an IllegalArgumentException", (try { mapper.merge(j("{'version': 'x'}"), p); false } catch case _: IllegalArgumentException => true))
    }
    locally {
      val (u, bob, p, store) = fixture()
      val m = mapper.withResolver(store)
      m.merge(j(s"{'author': {'id': '${id(bob)}', 'nickName': 'bobby'}}"), p)
      check("EntityReferenceSpec: another identity replaces the reference; the old object is not modified", p.author.get.contains(bob) && u.nickName.get == "ada")
      check("EntityReferenceSpec: the new reference is merged into", bob.nickName.get == "bobby")
      store.log.clear()
      m.merge(j(s"{'author': {'id': '${id(bob)}'}}"), p)
      check("EntityReferenceSpec: an unchanged identity goes through the resolver", store.log.size == 1 && store.log(0).endsWith("(held)"))
      m.merge(j("{'title': 'x'}"), p)
      check("EntityReferenceSpec: a missing key keeps the reference", p.author.get.contains(bob))
      m.merge(j("{'author': null}"), p)
      check("EntityReferenceSpec: null clears the reference", p.author.get.isEmpty)
      m.merge(j("{'author': {'nickName': 'fresh'}}"), p)
      check("EntityReferenceSpec: a nested object without an identity is new", p.author.get.exists(a => !(a eq u) && !(a eq bob) && a.nickName.get == "fresh"))
      store.creates = false
      check("EntityReferenceSpec: a reference that cannot be found is reference-refused at the object",
        problems(m.prepare(j("{'author': {'id': '00000000-0000-0000-0000-000000000063'}}"), p)) == "/author reference-refused")
      store.creates = true
      for bad <- Seq("42", "'not-a-uuid'", "{}") do
        check(s"EntityReferenceSpec: the identity $bad is type-mismatch at author/id", problems(m.prepare(j(s"{'author': {'id': $bad}}"), p)) == "/author/id type-mismatch")
      check("EntityReferenceSpec (changed, 6.8 rule 4): null and \"\" are no identity yet, the object is new",
        Seq("null", "''").forall(x => m.prepare(j(s"{'author': {'id': $x, 'nickName': 'n'}}"), p).created.size == 1))
      val other = mapper.withResolver(new EntityResolver:
        def resolve(rs: Seq[ReferenceRequest]): Seq[Resolution] = rs.map(_ => Resolution.Existing(Tag()))
      )
      check("EntityReferenceSpec: a resolver answering another class is an IllegalStateException",
        outcome(other.prepare(j(s"{'author': {'id': '${id(bob)}'}}"), p)).startsWith("IllegalStateException"))
      val failing = mapper.withResolver(new EntityResolver:
        def resolve(rs: Seq[ReferenceRequest]): Seq[Resolution] = throw UnsupportedOperationException("down")
      )
      check("EntityReferenceSpec: the resolver's exception propagates",
        (try { failing.prepare(j(s"{'author': {'id': '${id(bob)}'}}"), p); false } catch case _: UnsupportedOperationException => true))
      store.log.clear()
      m.prepare(j(s"{'author': {'id': '${id(u)}'}}"), p, View[BlogPost](_.title))
      check("EntityReferenceSpec: a view that does not select the reference refuses it before the resolver", store.log.isEmpty)
      m.merge(j(s"{'author': {'id': '${id(u)}'}}"), p)
      check("EntityReferenceSpec: inverse relations are the application's (9.6)", !u.posts.snapshot.isEmpty && bob.posts.snapshot.isEmpty)
      val t = Tag(); t.label.set("new")
      val withTag = Store.of(u, bob, t)
      mapper.withResolver(withTag).merge(j(s"{'tags': [{'id': '${id(t)}'}]}"), p)
      check("EntityReferenceSpec: references in a collection are resolved", p.tags.snapshot == Vector(t))
      m.merge(j("{'tags': []}"), p)
      check("EntityReferenceSpec: an empty array clears the collection", p.tags.snapshot.isEmpty)
      check("EntityReferenceSpec: a value that is no object for a reference is type-mismatch", problems(m.prepare(j("{'author': true}"), p)) == "/author type-mismatch")
      val page   = Page(Vector(Person(name = "Ken")), 1L)
      val ken    = page.items(0)
      val pageDoc = j(s"{'items': [{'id': '${ken.id}', 'name': 'Kenneth'}, {'name': 'Barbie'}], 'total': 2}")
      mapper.merge(pageDoc, page)
      check("EntityReferenceSpec: a DTO's elements are matched by identity and merged", (page.items(0) eq ken) && ken.name == "Kenneth" && page.items.size == 2)
    }
    locally {
      val g = Gallery()
      mapper.merge(j("{'items': [{'@type': 'Photo', 'title': 'p', 'camera': 'c'}, {'@type': 'clip', 'seconds': 3}]}"), g)
      check("SubtypeSpec: the type key chooses the subtype, also under its own name", g.items.snapshot.map(_.getClass.getSimpleName) == Vector("Photo", "Video"))
      check("SubtypeSpec: an unknown subtype is unknown-subtype", outcome(mapper.merge(j("{'cover': {'@type': 'Song'}}"), g)).contains("unknown-subtype"))
    }
    locally {
      val m = mapper.read[Money](j("{'amount': 12.345678901234567890123, 'currency': 'EUR'}"))
      check("DecimalSpec: a BigDecimal keeps every digit", m.amount.toString == "12.345678901234567890123")
      check("DecimalSpec: a number beyond 2^53 is exact in a Long", mapper.read[Person](j("{'big': 9007199254740993}")).big == 9007199254740993L)
    }
    locally {
      Ids.reset(3700)
      val c = Main.customer()
      mapper.merge(j("{'tags': ['z', 'a', 'm'], 'roles': ['Guest', 'Editor']}"), c)
      check("OrderingSpec: a list takes the document's order", c.tags.snapshot == Vector("z", "a", "m"))
      check("OrderingSpec (changed, Prop. 7.5): a set keeps the elements it keeps in place and appends new ones in the document's order",
        c.roles.snapshot == Vector(Role.Guest, Role.Editor))
      mapper.merge(j("{'roles': ['Admin', 'Guest']}"), c)
      line(s"OrderingSpec: roles [Guest, Editor] merged with [Admin, Guest]: ${c.roles.snapshot.mkString("[", ", ", "]")}")
    }
  }

  /** XR-O3 (docs/ARCHITECTURE.md 8.1, 9.3, 9.4): what `write` and a merge use of collections that load on first use.
    * `write` uses only what the view selects; phase 1 uses every collection the document names, refused ones too, and
    * no other; phase 2 uses none; a resolver round gives an object whose collections are not loaded, and only what the
    * document names in it loads, after the round. Called last: it draws identities.
    */
  def loading(): Unit = section("merge-loading") {
    Ids.reset(3800)
    val loads = ArrayBuffer.empty[String]
    def shelf(name: String, report: String => Unit = loads += _): Shelf =
      val s = Shelf()
      s.name.set(name)
      s.books = Loading(s"$name.books", report, () => Vector(Book("Dune", 412), Book("Emma", 474)))
      s.labels = Loading(s"$name.labels", report, () => Vector("novel"))
      s
    def loaded(when: String, log: ArrayBuffer[String] = loads): Unit =
      line(s"  $when: ${if log.isEmpty then "nothing loaded" else log.mkString("", ", ", "")}")
      log.clear()

    line("write uses what the view selects, the identity and @JsonAlways (8.1):")
    def written(label: String, view: View[Shelf], options: WriteOptions = WriteOptions()): Unit =
      val s = shelf("w")
      line(s"$label: ${mapper.write(s, view, options).render}")
      loaded("write")
    written("name", View[Shelf](_.name))
    written("name, the access field", View[Shelf](_.name), WriteOptions().withAccess(true))
    written("name and books", View[Shelf](_.name, _.books))
    written("View.all", View.all[Shelf])

    line("phase 1 uses every collection the document names, refused ones too, and no other; phase 2 none (9.3):")
    def merged(label: String, doc: String, view: View[Shelf] = View.all[Shelf]): Unit =
      val s      = shelf("m")
      line(s"$label: $doc")
      val change = mapper.prepare(j(doc), s, view)
      loaded("prepare")
      show(change)
      if change.ok then
        change.apply()
        loaded("apply")
    merged("no collection", "{'name': 'M'}")
    merged("labels, unchanged", "{'labels': ['novel']}")
    merged("labels, changed", "{'name': 'M', 'labels': ['novel', 'signed']}")
    merged("books by position", "{'books': [{'title': 'Dune', 'pages': 896}]}")
    merged("labels, not selected", "{'name': 'M', 'labels': ['poetry']}", View[Shelf](_.name))

    line("a resolver round gives a shelf whose collections are not loaded; what the document names loads after it (9.4):")
    val library            = Library()
    var store: Store | Null = null
    val fLoads             = ArrayBuffer.empty[String]
    val f                  = shelf("f", l => { store.nn.log += l; fLoads += l })
    store = Store(f.id.get -> f)
    def resolved(doc: String): Unit =
      line(doc)
      val change = mapper.withResolver(store.nn).prepare(j(doc), library)
      store.nn.log.foreach(l => line(s"  $l"))
      store.nn.log.clear()
      show(change)
      if change.ok then
        change.apply()
        loaded("apply", store.nn.log)
    resolved(s"{'featured': {'id': '${f.id.get}', 'name': 'F'}}")
    resolved(s"{'featured': {'id': '${f.id.get}', 'labels': ['novel', 'signed']}}")
    check("the resolved shelf's books were never loaded, its labels once", fLoads == ArrayBuffer("load f.labels") && library.featured.get.contains(f))
  }
