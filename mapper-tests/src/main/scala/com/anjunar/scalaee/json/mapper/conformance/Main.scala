package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.conformance.model.bad.*
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, JsonCodec, NamingStrategy, ObjectAccess, ObjectState, Unwrapper}
import com.anjunar.scalaee.property.path.{each, PathStep, PropertyPath}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel, PropertyResolver}
import com.anjunar.scalaee.reflection.{Reflection, TypeToken}

/** Not described by Reflection: the program's only class outside `model`. */
final class Undescribed(val x: Int)

/** A proxy in the sense of 8.1: the unwrapper gives the instance behind it. */
final class Proxy(val target: AnyRef)

/** The mapper's conformance program (docs/ARCHITECTURE.md 21.2, J2; 21.3). One section per scenario, `=== <name>` and
  * its log; `conformanceCheck` compares each section with `mapper-tests/golden/<name>.log` on HotSpot, in a native image
  * and on Node.js after `fastLinkJS` and `fullLinkJS`. The log is ASCII and built from the program's own data, so that
  * every platform prints the same bytes. A line with `FAIL` is an expectation that was not met.
  */
object Main:

  def main(args: Array[String]): Unit =
    bindings()
    subtypes()
    genericSubtypes()
    forms()
    shapes()
    inclusion()
    views()
    access()
    cycles()
    codecs()
    configuration()
    problems()
    schemas()
    startupErrors()
    preload()
    InputScenarios.run()
    PilotScenarios.run()
    RandomGraphs.run()
    ValidationScenarios.run()
    ClientScenarios.run()
    InputScenarios.loading()
    ReferenceScenarios.run()
    JdkTypeScenarios.run()
    MemberRuleScenarios.run()
    NamedViewScenarios.run()
    NamedViewScenarios.roots()
    MessageScenarios.run()
    MessageScenarios.readBack()
    ClientScenarios.views()
    VersionScenarios.run()

  // -------------------------------------------------------------------------------------------------------------------
  // Helpers

  private[conformance] def ascii(s: String): String =
    val b = new java.lang.StringBuilder
    var i = 0
    while i < s.length do
      val c = s.charAt(i)
      if c >= ' ' && c < 0x7f then b.append(c)
      else b.append("\\u").append(Integer.toHexString(c | 0x10000).substring(1))
      i += 1
    b.toString

  private[conformance] def line(s: String): Unit                   = s.split("\n", -1).foreach(l => println(ascii(l)))
  private[conformance] def check(label: String, ok: Boolean): Unit = line((if ok then "ok   " else "FAIL ") + label)
  private[conformance] def section(name: String)(body: => Unit): Unit =
    println(s"=== $name")
    try body
    catch case e: Throwable => line(s"FAIL exception ${e.getClass.getName}: ${e.getMessage}")

  private[conformance] def outcome(body: => Any): String =
    try
      body match
        case j: Json => j.render
        case other   => String.valueOf(other)
    catch
      case e: BindingException     => s"BindingException: ${e.getMessage}"
      case e: StaleChangeException => s"StaleChangeException: ${e.getMessage}"
      case e: JsonMappingException => s"JsonMappingException: ${e.problems.toJson.render}"
      case e: IllegalStateException => s"IllegalStateException: ${e.getMessage}"
      case e: IllegalArgumentException => s"IllegalArgumentException: ${e.getMessage}"
      case e: NoSuchElementException   => s"NoSuchElementException: ${e.getMessage}"

  private[conformance] def j(s: String): Json = Json.parse(s.replace('\'', '"'))

  private[conformance] val resolver           = new PropertyResolver
  private[conformance] val mapper: JsonMapper = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).build()

  private def describe[T](using t: TypeToken[T]): Unit = line(mapper.bindingOf[T].describe)

  // -------------------------------------------------------------------------------------------------------------------
  // Fixtures

  private[conformance] def customer(): Customer =
    val c = Customer()
    c.name.set("Ada"); c.email.set("ada@example.org"); c.role.set(Role.Editor); c.vip.set(true)
    c.home.get.street.set("Main St 1"); c.home.get.city.set("Berlin"); c.home.get.zip.set(Some("10115"))
    c.tags.setAll(Seq("a", "b")); c.roles.setAll(Seq(Role.Admin, Role.Guest)); c.scores.setAll(Seq("math" -> 3, "art" -> 1))
    c.balance.set(Money(BigDecimal("12.50"))); c.ratio.set(2.0 / 3); c.version.set(7L)
    c

  private[conformance] def blog(): (User, BlogPost, BlogPost) =
    Ids.reset(2000)
    val u = User(); u.nickName.set("ada"); u.email.set("ada@example.org")
    val t1 = Tag(); t1.label.set("scala")
    val t2 = Tag(); t2.label.set("json")
    val p1 = BlogPost(); p1.title.set("Hello"); p1.content.set("first post here"); p1.author.set(Some(u)); p1.tags.setAll(Seq(t1, t2))
    p1.links.set(Vector(Link("self", "/posts/1")))
    val p2 = BlogPost(); p2.title.set("Again"); p2.content.set("second"); p2.author.set(Some(u))
    u.posts.setAll(Seq(p1, p2))
    (u, p1, p2)

  // -------------------------------------------------------------------------------------------------------------------
  // Scenarios

  private def bindings(): Unit = section("bindings") {
    describe[Customer]; describe[Address]; describe[Person]; describe[Money]; describe[Point]; describe[Forms]
    describe[Circle]; describe[Card]; describe[Image]; describe[Photo]; describe[Video]; describe[Gallery]
    describe[Data[Customer]]; describe[Page[Person]]; describe[User]; describe[BlogPost]; describe[Labelled]; describe[Node]
    val person = mapper.bindingOf[Person]
    check("A-J7: @JsonProperty on a constructor var gives the JSON name e_mail", person.property("e_mail").isDefined)
    check("A-J7: @JsonId on a constructor var marks the identity", person.identity.map(_.memberName).contains("id"))
    check("A-J7: @JsonIgnore on a constructor var excludes the member", !person.properties.exists(_.memberName == "secret"))
    check("@JsonIgnore(output = false): bound for output only", person.property("shownOnly").exists(p => p.output && !p.input))
    check("@JsonIgnore(input = false): bound for input only", person.property("takenOnly").exists(p => !p.output && p.input))
    check("Data[Customer].data has the form of Customer", mapper.bindingOf[Data[Customer]].property("data").exists(_.form.endsWith("Customer")))
    check("Page[Person].items is a Vector of Person", mapper.bindingOf[Page[Person]].property("items").exists(_.form == "Vector[Person]"))
    val post = mapper.bindingOf[BlogPost]
    check("a def with @JsonProperty is bound under its name", post.property("words").exists(p => p.output && !p.input))
    check("a lazy val with @JsonProperty is bound", post.property("slug").isDefined)
    check("a def without @JsonProperty is not bound", post.property("summary").isEmpty)
    check("the inherited identity of Entity is BlogPost's", post.identity.map(_.memberName).contains("id"))
    check("a computed holder is read-only", mapper.bindingOf[Customer].property("label").exists(p => p.output && !p.writable))
    check("bindings are cached: one object per type", mapper.bindingOf[Customer] eq mapper.bindingOf[Customer])
    check("the applied types have bindings of their own", !(mapper.bindingOf[Data[Customer]] eq mapper.bindingOf[Data[Person]]))
  }

  private def subtypes(): Unit = section("subtypes") {
    val gallery = mapper.bindingOf[Gallery]
    for p <- Seq("items", "cover", "shapes", "payments", "photos") do
      val b = mapper.bindingOf[Gallery].asInstanceOf[internal.BindingImpl].propertyImpl(p).nn
      def obj(f: internal.Form): internal.Form.Obj = f match
        case o: internal.Form.Obj => o
        case o: internal.Form.Opt => obj(o.inner)
        case other                => throw IllegalStateException(other.label)
      val o = obj(b.valueForm)
      line(s"Gallery.$p: ${b.form}; candidates (sorted) ${o.candidates.map(_.name).sorted.mkString(", ")}; polymorphic ${o.polymorphic}")
  }

  /** F-RS7-1 (6.7): a subtype with type parameters of its own is no candidate of a position of its supertype, so the
    * others are written and read there; where its own type is declared, its parameters are fixed and it is written.
    */
  private def genericSubtypes(): Unit = section("generic-subtypes") {
    val b = mapper.bindingOf[Dashboard].asInstanceOf[internal.BindingImpl].propertyImpl("panels").nn
    val o = b.valueForm.asInstanceOf[internal.Form.Coll].element.asInstanceOf[internal.Form.Obj]
    line(s"Dashboard.panels: ${b.form}; candidates (sorted) ${o.candidates.map(_.name).sorted.mkString(", ")}; polymorphic ${o.polymorphic}")
    line(s"the panels: ${outcome(mapper.write(Dashboard(Seq(Welcome("hello"), Inbox(3)))))}")
    line(s"Seq[Panel] at the root: ${outcome(mapper.write[Seq[Panel]](Seq(Inbox(1), Welcome("again"))))}")
    line(s"a Grid among them: ${outcome(mapper.write(Dashboard(Seq(Welcome("hello"), Grid(Vector("a"), 1L)))))}")
    line(s"Grid[String] at the root: ${outcome(mapper.write(Grid(Vector("a", "b"), 2L)))}")
    line(s"Data[Grid[Int]]: ${outcome(mapper.write(Data(Grid(Vector(1, 2), 2L))))}")
    val read = mapper.read[Dashboard](j("{'panels': [{'@type': 'Inbox', 'unread': 4}, {'@type': 'Welcome', 'title': 'back'}]}"))
    line(s"read: ${outcome(mapper.write(read))}")
    line(s"read, a Grid: ${outcome(mapper.read[Dashboard](j("{'panels': [{'@type': 'Grid', 'size': 1}]}")))}")
    line(s"schema: ${outcome(mapper.schema[Dashboard])}")
  }

  private def forms(): Unit = section("forms") {
    val f = Forms()
    line(mapper.write(f).render)
    val b = mapper.bindingOf[Forms]
    b.properties.foreach(p => line(s"  ${p.name}: ${p.form}"))
    check("Long beyond 2^53 is exact", mapper.write(f).asInstanceOf[Json.Obj].get("i64").contains(Json.Num("9007199254740993")))
    f.f64 = Double.NaN
    line(s"NaN: ${outcome(mapper.write(f))}")
    f.f64 = 1.0; f.f32 = Float.PositiveInfinity
    line(s"Float infinity: ${outcome(mapper.write(f))}")
  }

  private def shapes(): Unit = section("shapes") {
    Ids.reset()
    line(s"Customer: ${mapper.write(customer()).render}")
    line(s"Person: ${mapper.write(Person(name = "Grace", age = 85, email = Some("grace@example.org"), nicknames = List("amazing"), location = Point(1.5, -2), big = 9007199254740993L)).render}")
    line(s"Money: ${mapper.write(Money(BigDecimal("1E+3"), "USD")).render}")
    line(s"Shape at the root: ${mapper.write[Shape](Circle(Point(0, 0), 1)).render}")
    line(s"Circle at the root: ${mapper.write(Circle(Point(0, 0), 1)).render}")
    val g     = Gallery()
    val img   = Image(); img.title.set("sea"); img.width.set(640)
    val photo = Photo(); photo.title.set("cat"); photo.camera.set("X100")
    val clip  = Video(); clip.title.set("intro"); clip.seconds.set(90L)
    g.items.setAll(Seq(img, photo, clip)); g.cover.set(Some(clip)); g.photos.setAll(Seq(photo))
    g.shapes.setAll(Seq(Circle(Point(0, 0), 1), Rect(Point(1, 1), 2, 3), NoShape))
    val card = Card(); card.number.set("4111"); card.amount.set(Money(BigDecimal("9.99")))
    val transfer = Transfer(); transfer.iban.set("DE00")
    g.payments.setAll(Seq(card, transfer))
    line(s"Gallery: ${mapper.write(g).render}")
    line(s"Data[Customer]: ${mapper.write(Data(customer(), Vector(Link("self", "/customers/1")))).render}")
    line(s"Page[Person]: ${mapper.write(Page(Vector(Person(name = "Ken")), 1L)).render}")
    line(s"Option at the root: ${mapper.write[Option[Point]](Some(Point(1, 2))).render} ${mapper.write[Option[Point]](None).render}")
    line(s"List at the root: ${mapper.write(List(Role.Admin, Role.Guest)).render}")
    line(s"null at the root: ${mapper.write[Customer](null.asInstanceOf[Customer]).render}")
    val l = Labelled("tagged", Map("color" -> "red", "size" -> "L")); l.more.setAll(Seq("weight" -> 3))
    line(s"Labelled, two maps inlined: ${mapper.write(l).render}")
  }

  private def inclusion(): Unit = section("inclusion") {
    val p = Person(name = "", age = 0, email = None, nicknames = Nil)
    for i <- Inclusion.values do line(s"$i: ${mapper.write(p, View.all[Person], WriteOptions.default.withInclusion(i)).render}")
    val req = WriteOptions(Some(Inclusion.NonEmpty), View[Person](_.email, _.nicknames))
    line(s"NonEmpty, email and nicknames required: ${mapper.write(p, View.all[Person], req).render}")
    val m = JsonMapper.builder.access(AccessControl.permitAll).inclusion(Inclusion.NonNull).build()
    line(s"a mapper with NonNull: ${m.write(p).render}")
    line(s"the call overrides it: ${m.write(p, View.all[Person], WriteOptions.default.withInclusion(Inclusion.All)).render}")
  }

  private def views(): Unit = section("views") {
    val (u, p1, _) = blog()
    val list = View[BlogPost](_.title, _.author.get.get.nickName, _.tags.each.label)
    val full = list ++ View[BlogPost](_.content, _.version)
    line(s"list: $list")
    line(s"full: $full")
    line(s"View.all: ${mapper.write(p1, View.all[BlogPost]).render}")
    line(s"list: ${mapper.write(p1, list).render}")
    line(s"full: ${mapper.write(p1, full).render}")
    line(s"none: ${mapper.write(p1, View.none[BlogPost]).render}")
    line(s"rule 3, a path that ends at author: ${mapper.write(p1, View[BlogPost](_.author)).render}")
    line(s"rule 8.4, only the author's identity: ${mapper.write(p1, View[BlogPost](_.author.get.get.id)).render}")
    val runtime = PropertyPath.fromSteps[BlogPost](summon[TypeToken[BlogPost]], PathStep.Member("title"))
    line(s"View.of from names: ${mapper.write(p1, View.of[BlogPost](runtime)).render}")
    val at = full.at(PropertyPath[BlogPost](_.author.get))
    line(s"full.at(author): $at")
    check("equal views are equal", View[BlogPost](_.title, _.content) == View[BlogPost](_.content, _.title))
    check("++ with View.all is View.all", (list ++ View.all[BlogPost]) == View.all[BlogPost])
    val board = Board()
    val admin = Admin(); admin.nickName.set("root"); admin.permissions.setAll(Seq("all"))
    board.members.setAll(Seq(u, admin))
    val names = View[Board](_.members.each.version)
    line(s"Board, a path through the declared type only: ${mapper.write(board, names).render}")
    val narrowed = View[Board](_.members).narrow[Board](View[Board](_.members))
    line(s"narrow to the same type: ${narrowed}")
    val adminView = View[Entity](_.version).narrow[Admin](View[Admin](_.permissions))
    line(s"Entity view narrowed to Admin, an Admin: ${mapper.write[Entity](admin, adminView).render}")
    line(s"the same view, a User: ${mapper.write[Entity](u, adminView).render}")
  }

  /** An access control that records what it is asked and hides `email` and `content`. */
  private final class Recording extends AccessControl:
    var roots, nesteds, reads = 0
    private val access: ObjectAccess = new ObjectAccess:
      def mayRead(property: LogicalProperty[?]): Boolean =
        reads += 1
        property.name != "email" && property.name != "content"
      def mayWrite(property: LogicalProperty[?]): Boolean = false
      def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess =
        nesteds += 1
        this
    def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess =
      roots += 1
      access

  private def access(): Unit = section("access") {
    val (_, p1, _) = blog()
    val rec = Recording()
    val m   = mapper.withAccess(rec)
    line(s"hidden email and content: ${m.write(p1, View[BlogPost](_.title, _.content, _.author.get.get.email, _.author.get.get.nickName)).render}")
    line(s"asked: root ${rec.roots}, nested ${rec.nesteds}, mayRead ${rec.reads}")
    check("withAccess shares the bindings", m.bindingOf[BlogPost] eq mapper.bindingOf[BlogPost])
    line(s"a builder without access: ${outcome(JsonMapper.builder.build())}")
  }

  private def cycles(): Unit = section("cycles") {
    val (u, p1, _) = blog()
    line(s"post -> author -> posts -> post: ${mapper.write(p1, View[BlogPost](_.title, _.author.get.get.posts.each.title)).render}")
    line(s"user, all: ${mapper.write(u).render}")
    val a = Node("a"); val b = Node("b", Some(a)); a.next = Some(b)
    line(s"an embedded cycle: ${outcome(mapper.write(a))}")
    val shared = Point(1, 1)
    line(s"a shared object is written at each path: ${mapper.write(Rect(shared, 1, 1) :: Rect(shared, 2, 2) :: Nil).render}")
  }

  private def codecs(): Unit = section("codecs") {
    val f = Forms()
    val w = mapper.write(f).asInstanceOf[Json.Obj]
    line(s"per type: ${w.get("temperature").map(_.render)}; per property: ${w.get("shout").map(_.render)}")
    f.shout = "r2d2"
    line(s"a codec that refuses: ${outcome(mapper.write(f))}")
    val m = JsonMapper.builder.access(AccessControl.permitAll).codec[Point](new JsonCodec[Point]:
      def encode(p: Point): Json = Json.Str(s"${Json.Num(p.x).lexeme},${Json.Num(p.y).lexeme}")
      def decode(j: Json): Either[String, Point] = Left("unused")
    ).build()
    line(s"a codec on the builder replaces a class's form: ${m.write(Circle(Point(1, 2), 3)).render}")
    line(s"and its schema: ${m.schema[Circle].render}")
  }

  private def configuration(): Unit = section("configuration") {
    val acct = Account(links = Vector(Link("self", "/a")))
    line(s"identity names: ${mapper.write(acct).render}")
    line(s"snake case: ${JsonMapper.builder.access(AccessControl.permitAll).naming(NamingStrategy.snakeCase).build().write(acct).render}")
    val legacy = JsonMapper.builder.access(AccessControl.permitAll).binding(BindingMode.Annotated).build()
    line(s"annotated only: ${legacy.write(Legacy()).render}")
    line(legacy.bindingOf[Legacy].describe)
    val longs = JsonMapper.builder.access(AccessControl.permitAll).longAsString(true).build()
    line(s"Long as a string: ${longs.write(Person(big = 9007199254740993L)).render}")
    val keyed = JsonMapper.builder.access(AccessControl.permitAll).typeKey("kind").typeKeyEverywhere(true).build()
    val g     = Gallery(); val photo = Photo(); photo.title.set("p"); g.photos.setAll(Seq(photo)); g.items.setAll(Seq(photo))
    line(s"type key kind, everywhere: ${keyed.write(g, View[Gallery](_.photos, _.items)).render}")
    line(s"and for a class outside a hierarchy: ${keyed.write(Point(1, 2)).render}")
    val ids = JsonMapper.builder.access(AccessControl.permitAll).identity[Keyed](_.key).build()
    val d   = Document(); d.key.set("k1"); d.body.set("text")
    val d2  = Document(); d2.key.set("k2"); d2.parent.set(Some(d)); d.parent.set(Some(d2))
    line(s"identity on the builder: ${ids.write(d).render}")
    line(ids.bindingOf[Document].describe)
    line(s"without it the cycle cannot be written: ${outcome(mapper.write(d))}")
    val unwrapping = JsonMapper.builder.access(AccessControl.permitAll).unwrapper(new Unwrapper:
      def unwrap(value: AnyRef): AnyRef = value match
        case p: Proxy => p.target
        case other    => other
    ).build()
    line(s"an unwrapper: ${unwrapping.write[Option[Point]](Some(Proxy(Point(3, 4))).asInstanceOf[Option[Point]]).render}")
  }

  private def problems(): Unit = section("problems") {
    line(s"not described at the root: ${outcome(mapper.write(Undescribed(1)))}")
    line(s"a proxy without an unwrapper: ${outcome(mapper.write[Option[Point]](Some(Proxy(Point(3, 4))).asInstanceOf[Option[Point]]))}")
    line(s"all problems of a call, collected: ${outcome(mapper.write(Page[Point](Vector(Point(Double.NaN, 1), Point(1, Double.PositiveInfinity)))))}")
  }

  private def schemas(): Unit = section("schemas") {
    line(s"Person, Output: ${mapper.schema[Person].render}")
    line(s"Person, Create: ${mapper.schema[Person](View.all[Person], SchemaFor.Create).render}")
    line(s"Person, Update: ${mapper.schema[Person](View.all[Person], SchemaFor.Update).render}")
    line(s"Forms, Output: ${mapper.schema[Forms].render}")
    line(s"Customer, Create: ${mapper.schema[Customer](View.all[Customer], SchemaFor.Create).render}")
    line(s"Gallery, Output: ${mapper.schema[Gallery].render}")
    line(s"BlogPost, list view: ${mapper.schema[BlogPost](View[BlogPost](_.title, _.author.get.get.nickName, _.tags.each.label), SchemaFor.Output).render}")
    line(s"BlogPost, title required: ${mapper.schema[BlogPost](View[BlogPost](_.title), SchemaFor.Output, View[BlogPost](_.title)).render}")
    line(s"User, recursive: ${mapper.schema[User].render}")
    line(s"Node, recursive and embedded: ${mapper.schema[Node].render}")
    line(s"Labelled, inlined maps: ${mapper.schema[Labelled].render}")
    line(s"Data[Customer]: ${mapper.schema[Data[Customer]](View[Data[Customer]](_.data.name), SchemaFor.Output).render}")
    line(s"Shape at the root: ${mapper.schema[Shape].render}")
    check("deterministic", mapper.schema[Gallery].render == mapper.schema[Gallery].render)
  }

  private def startupErrors(): Unit = section("startup-errors") {
    def fails[T](label: String)(using t: TypeToken[T]): Unit =
      val fresh = JsonMapper.builder.access(AccessControl.permitAll).build()
      line(s"$label: ${outcome { fresh.preload(Reflection.of[T]); "no error" }}")
    fails[NoForm]("a type without a form")
    fails[SameName]("two properties with one JSON name")
    fails[TypeKeyName]("a property named like the type key")
    fails[TwoIds]("two identities")
    fails[BooleanId]("a boolean identity")
    fails[ObjectId]("an object identity")
    fails[HoldsClash]("an alias clash")
    fails[InlineList]("@JsonInline on a list")
    fails[InlineIntKeys]("@JsonInline on a map with Int keys")
    fails[TwoInlined]("two inlined maps that input takes")
    fails[HoldsLonely]("a polymorphic position without a concrete class")
    fails[LazyNotOptedIn]("@JsonAlways on a lazy val that is not opted in")
    fails[IgnoredBothWays]("@JsonAlways on a member ignored both ways")
    fails[AnnotatedPrivate]("@JsonId on a private member, which Reflection does not describe (a limit, docs/j2/report.md)")
    fails[PointKeys]("map keys without a string form")
    fails[CodecOnList]("@JsonWith on a list holder")
    fails[Zoo]("an identity below the declared type of a polymorphic position")
    line(s"a view with a path that does not resolve: ${outcome {
        mapper.preload(View.of[Person](PropertyPath.fromSteps[Person](summon[TypeToken[Person]], PathStep.Member("nope")))); "no error"
      }}")
    line(s"an identity on the builder that is no member: ${outcome(JsonMapper.builder.identity[Customer](_.home.get.city))}")
    line(s"a class Reflection does not describe: ${outcome(mapper.bindingOf[Undescribed])}")
    line(s"the error is the same at first use: ${outcome(JsonMapper.builder.access(AccessControl.permitAll).build().write(Zoo()))}")
  }

  private def preload(): Unit = section("preload") {
    val fresh = JsonMapper.builder.access(AccessControl.permitAll).build()
    fresh.preload(Reflection.of[Gallery], Reflection.of[Customer], Reflection.of[BlogPost])
    line("preloaded Gallery, Customer, BlogPost")
    fresh.preload(View[BlogPost](_.title, _.author.get.get.nickName), View.all[Board])
    line("preloaded two views")
    check("the bindings exist afterwards", fresh.bindingOf[Photo].typeName == "Photo")
  }
