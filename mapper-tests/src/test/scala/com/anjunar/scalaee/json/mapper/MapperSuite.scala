package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.conformance.Store
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.conformance.model.bad.*
import com.anjunar.scalaee.json.mapper.internal.{BindingImpl, Form, ViewNode}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, CallKind, NamingStrategy, ObjectAccess, ObjectState}
import com.anjunar.scalaee.property.path.{each, PathStep, PropertyPath}
import com.anjunar.scalaee.reflection.{Reflection, TypeToken}

/** Unit tests of phase J2 (docs/ARCHITECTURE.md 21.2) beside the conformance program: the pieces one by one. */
class MapperSuite extends munit.FunSuite:

  private val mapper = JsonMapper.builder.access(AccessControl.permitAll).build()

  private def obj(j: Json): Json.Obj = j.asInstanceOf[Json.Obj]
  private def keys(j: Json): Vector[String] = obj(j).fields.map(_._1)

  test("a mapper names its access control") {
    intercept[IllegalStateException](JsonMapper.builder.build())
  }

  test("JsonMapper.permitAll writes") {
    assertEquals(JsonMapper.permitAll.write(Point(1, 2)).render, """{"x":1,"y":2}""")
  }

  test("8.3: the type key first, then the identity, then own members before inherited ones") {
    val p = Photo()
    assertEquals(keys(mapper.write[Media](p)), Vector("@type", "id", "camera", "width", "title"))
  }

  test("6.7: the type key only at polymorphic positions") {
    val g = Gallery(); val p = Photo(); g.photos.setAll(Seq(p)); g.items.setAll(Seq(p))
    val w = obj(mapper.write(g))
    assert(!keys(w("photos").asInstanceOf[Json.Arr].elements.head).contains("@type"))
    assert(keys(w("items").asInstanceOf[Json.Arr].elements.head).contains("@type"))
  }

  test("6.7: a subtype with type parameters of its own is no candidate of a position of its supertype (F-RS7-1)") {
    val d = Dashboard(Seq(Welcome("hi"), Inbox(2)))
    assertEquals(mapper.write(d).render, """{"panels":[{"@type":"Welcome","title":"hi"},{"@type":"Inbox","unread":2}]}""")
    val back = mapper.read[Dashboard](Json.parse("""{"panels":[{"@type":"Inbox","unread":3}]}"""))
    assertEquals(back.panels.map(_.getClass.getSimpleName), Seq("Inbox"))
    val e = intercept[JsonMappingException](mapper.write(Dashboard(Seq(Grid(Vector("a"), 1L)))))
    assert(e.problems.toJson.render.contains("type parameters of its own"), e.problems.toJson.render)
    val r = intercept[JsonMappingException](mapper.read[Dashboard](Json.parse("""{"panels":[{"@type":"Grid","size":1}]}""")))
    assert(r.problems.toJson.render.contains("unknown-subtype"), r.problems.toJson.render)
    assertEquals(mapper.write(Grid(Vector("a", "b"), 2L)).render, """{"rows":["a","b"],"size":2}""")
  }

  test("6.7: @JsonTypeName is the type name") {
    assertEquals(mapper.bindingOf[Video].typeName, "clip")
  }

  test("6.4: forms of the logical types") {
    val b = mapper.bindingOf[Forms].asInstanceOf[BindingImpl]
    assertEquals(b.propertyImpl("i64").nn.valueForm, Form.I64)
    assertEquals(b.propertyImpl("uuid").nn.valueForm, Form.Uuid)
    assert(b.propertyImpl("role").nn.valueForm.isInstanceOf[Form.Enum])
    assert(b.propertyImpl("shout").nn.valueForm.isInstanceOf[Form.Codec])
  }

  test("6.4 (1.1): the JDK types of the Anjunar Stack's models") {
    val b = mapper.bindingOf[JdkTypes].asInstanceOf[BindingImpl]
    assertEquals(b.propertyImpl("decimal").nn.valueForm, Form.JBigD)
    assertEquals(b.propertyImpl("integer").nn.valueForm, Form.JBigI)
    assertEquals(b.propertyImpl("uri").nn.form, "URI")
    assertEquals(b.propertyImpl("optional").nn.form, "Optional[String]")
    assertEquals(b.propertyImpl("count").nn.form, "Int or null")
    assertEquals(b.propertyImpl("points").nn.form, "Array[Point]")
    val t = mapper.read[JdkTypes](Json.parse("""{"count":null,"optional":null,"points":[{"x":5,"y":6}],"decimal":"0.5"}"""))
    assertEquals(t.count, null)
    assert(!t.optional.isPresent)
    assertEquals(t.points.toSeq, Seq(Point(5, 6)))
    assertEquals(t.decimal, new java.math.BigDecimal("0.5"))
    val target = JdkTypes()
    assert(mapper.prepare(Json.parse("""{"decimal":12.500,"ints":[1,2,3]}"""), target).changes.isEmpty, "12.500 is 12.50; equal arrays")
    assertEquals(mapper.prepare(Json.parse("""{"ints":[3]}"""), target).changes.size, 1)
  }

  test("6.9 (1.1): the builder's bind names and excludes members as the annotations do, along the class hierarchy") {
    val m = JsonMapper.builder.access(AccessControl.permitAll)
      .bind[UserLogin](_.name(_.login, "user").ignoreOnOutput(_.secret).ignoreOnInput(_.note).name(_.display, "display"))
      .bind[AdminLogin](_.name(_.login, "admin"))
      .bind[Renamed](_.name(_.name, "label"))
      .build()
    def flags(b: Binding[?]) = b.properties.map(p => (p.memberName, p.name, p.output, p.input)).toSet
    assertEquals(
      flags(m.bindingOf[UserLogin]),
      Set(("login", "user", true, true), ("secret", "secret", false, true), ("note", "note", true, false), ("display", "display", true, false))
    )
    val admin = m.bindingOf[AdminLogin]
    assertEquals(admin.properties.find(_.memberName == "login").map(_.name), Some("admin"), "a subclass's rule wins")
    assertEquals(admin.properties.find(_.memberName == "secret").map(_.output), Some(false), "a base class's rule holds for a subclass")
    assertEquals(m.bindingOf[Renamed].property("label").map(_.memberName), Some("name"), "the builder's name wins over @JsonProperty")
    assertEquals(m.memberNames.name(Reflection.of[AdminLogin], "login"), "admin")
  }

  test("6.9 (1.1): a builder name binds under BindingMode.Annotated; on a member that is not bound it is a startup error") {
    val annotated = JsonMapper.builder.access(AccessControl.permitAll).binding(BindingMode.Annotated)
      .bind[UserLogin](_.name(_.login, "user")).build()
    assertEquals(annotated.bindingOf[UserLogin].properties.map(_.name), Seq("user"))
    val e = intercept[BindingException](
      JsonMapper.builder.access(AccessControl.permitAll).bind[UserLogin](_.name(_.secret, "pw").ignore(_.secret)).build().bindingOf[UserLogin]
    )
    assert(e.getMessage.contains("UserLogin.secret"), e.getMessage)
  }

  test("6.9 (1.1): a rule names a member of the class itself, with a JSON name that is not empty") {
    intercept[IllegalArgumentException](
      JsonMapper.builder.bind[BlogPost](_.nameOf(PropertyPath[BlogPost](_.author.get.get.nickName), "nick"))
    )
    intercept[IllegalArgumentException](JsonMapper.builder.bind[RestLink](_.name(_.rel, "")))
  }

  test("6.4: a UUID is read in its canonical form only, hexadecimal digits of ASCII in either case") {
    val u = java.util.UUID.fromString("123e4567-e89b-12d3-a456-426614174000")
    assertEquals(Form.Uuid.decode(Json.Str("123e4567-e89b-12d3-a456-426614174000")), Right(u))
    assertEquals(Form.Uuid.decode(Json.Str("123E4567-E89B-12D3-A456-426614174000")), Right(u))
    assertEquals(Form.Uuid.decode(Json.Str("ffffffff-ffff-ffff-ffff-ffffffffffff")), Right(new java.util.UUID(-1L, -1L)))
    assertEquals(Form.Uuid.decode(Json.Str("00000000-0000-0000-0000-000000000000")), Right(new java.util.UUID(0L, 0L)))
    for bad <- Seq("123e4567e89b12d3a456426614174000", "123e4567-e89b-12d3-a456-42661417400", "123e4567-e89b-12d3-a456-4266141740١٠",
        "123e4567-e89b-12d3-a456_426614174000", "123e4567-e89b-12d3-a456-42661417400g")
    do assert(Form.Uuid.decode(Json.Str(bad)).isLeft, bad)
  }

  test("6.4: Long as a string on request") {
    val m = JsonMapper.builder.access(AccessControl.permitAll).longAsString(true).build()
    assertEquals(obj(m.write(Person(big = 9007199254740993L)))("big"), Json.Str("9007199254740993"))
  }

  test("6.4: NaN is the problem not-finite, at its path") {
    val e = intercept[JsonMappingException](mapper.write(Point(Double.NaN, 0)))
    assertEquals(e.problems.all.map(p => (p.path, p.code)), Vector((Vector[Any]("x"), "not-finite")))
  }

  test("7.2 rule 3: a path that ends at a property selects everything below it") {
    val n = ViewNode.compile(View[BlogPost](_.author), mapper.properties)
    assert(n.selects("author"))
    assert(n.below("author").all)
    assert(!n.selects("title"))
  }

  test("7.2 rule 10 (1.1): a mounted view is its paths written out below the position") {
    val summary = View[User](_.nickName)
    val v       = View[BlogPost](_.title).mount(_.author, summary)
    assertEquals(v, View[BlogPost](_.title, _.author.get.get.nickName))
    assertEquals(v.at(PropertyPath[BlogPost](_.author.get)).paths.map(_.steps), summary.paths.map(_.steps))
    assertEquals(View.none[BlogPost].mount(_.tags.each, View[Tag](_.label)).at(PropertyPath[BlogPost](_.tags.each)), View[Tag](_.label))
    assertEquals(View[BlogPost](_.title).mount(_.author, View.all[User]), View[BlogPost](_.title, _.author))
    assertEquals(View.all[BlogPost].mount(_.author, summary), View.all[BlogPost])
    assertEquals(View[BlogPost](_.tags.each.label), View.none[BlogPost].mount(_.tags.each, View[Tag](_.label)))
    val bare = ViewNode.compile(View[BlogPost](_.title).mount(_.author, View.none[User]), mapper.properties)
    assert(bare.selects("author"))
    assert(!bare.below("author").all && !bare.below("author").selects("nickName"))
    val wide = ViewNode.compile(View[BlogPost](_.author).mount(_.author, View.none[User]), mapper.properties)
    assert(wide.below("author").all, "a path that ends at the position still selects everything below it")
  }

  test("7.3 (1.1): views by name, typed, and a default per class for calls that name none") {
    val list = View[BlogPost](_.title)
    val m = JsonMapper.builder.access(AccessControl.permitAll).view("BlogPost.list", list).defaultView(View[Entity](_.version)).defaultView(list).build()
    assertEquals(m.views.keySet, Set("BlogPost.list"))
    assertEquals(m.view[BlogPost]("BlogPost.list"), list)
    intercept[NoSuchElementException](m.view[BlogPost]("BlogPost.full"))
    intercept[IllegalArgumentException](m.view[User]("BlogPost.list"))
    intercept[IllegalArgumentException](JsonMapper.builder.view("a", list).view("a", list))
    assertEquals(m.defaultView[BlogPost], list, "the class's own default")
    assertEquals(m.defaultView[User].root.tpe, summon[TypeToken[Entity]].tpe, "the nearest base class's")
    assert(mapper.defaultView[BlogPost].isAll, "none given: View.all")
    val p = BlogPost(); p.title.set("T"); p.content.set("C")
    assertEquals(keys(m.write(p)).toSet, Set("id", "title", "links"))
    assertEquals(keys(m.write(p, View.all[BlogPost])), keys(mapper.write(p)))
    assertEquals(keys(m.write(Option(p))).toSet, Set("id", "title", "links"), "through an Option")
    assert(m.prepare(Json.parse("""{"content":"X"}"""), p).changes.isEmpty, "the default is the input's whitelist")
  }

  test("7.2 rule 4: a path through a collection selects in every element") {
    val n = ViewNode.compile(View[BlogPost](_.tags.each.label), mapper.properties)
    assert(n.below("tags").selects("label"))
    assert(!n.below("tags").selects("version"))
  }

  test("7.2 rule 6: identity and @JsonAlways belong to every object") {
    val p = BlogPost(); p.title.set("t")
    assertEquals(keys(mapper.write(p, View.none[BlogPost])), Vector("id", "links"))
  }

  test("7.2 rule 7: narrow adds a subtype's selections") {
    val a = Admin(); a.permissions.setAll(Seq("x"))
    val v = View[Entity](_.version).narrow[Admin](View[Admin](_.permissions))
    assert(keys(mapper.write[Entity](a, v)).contains("permissions"))
    assert(!keys(mapper.write[Entity](a, View[Entity](_.version))).contains("permissions"))
  }

  test("7.3: views are values") {
    assertEquals(View[BlogPost](_.title) ++ View[BlogPost](_.content), View[BlogPost](_.content, _.title))
    assertNotEquals(View[BlogPost](_.title), View[BlogPost](_.content))
    assertEquals(View.all[BlogPost] ++ View[BlogPost](_.title), View.all[BlogPost])
  }

  test("7.3: View.at gives the selection below a path") {
    val v = View[BlogPost](_.author.get.get.nickName, _.title)
    assertEquals(v.at(PropertyPath[BlogPost](_.author.get)).paths.map(_.steps.collect { case PathStep.Member(n) => n }), Vector(Vector("nickName")))
    assertEquals(View[BlogPost](_.author).at(PropertyPath[BlogPost](_.author.get)).isAll, true)
  }

  test("8.2: inclusion modes") {
    val p = Person()
    assert(keys(mapper.write(p, View.all[Person], WriteOptions.default.withInclusion(Inclusion.All))).contains("e_mail"))
    assert(!keys(mapper.write(p, View.all[Person], WriteOptions.default.withInclusion(Inclusion.NonNull))).contains("e_mail"))
    assert(!keys(mapper.write(p, View.all[Person], WriteOptions.default.withInclusion(Inclusion.NonEmpty))).contains("nicknames"))
    val req = WriteOptions(Some(Inclusion.NonEmpty), View[Person](_.nicknames))
    assert(keys(mapper.write(p, View.all[Person], req)).contains("nicknames"))
  }

  test("8.5: a cycle through identified objects becomes a reference") {
    val u = User(); val p = BlogPost(); p.author.set(Some(u)); u.posts.setAll(Seq(p))
    val w      = obj(mapper.write(u))
    val inner  = obj(obj(w("posts").asInstanceOf[Json.Arr].elements.head)("author"))
    assertEquals(inner.fields.map(_._1), Vector("id"))
  }

  test("8.5: a cycle through embedded objects is the problem cycle") {
    val a = Node("a"); a.next = Some(a)
    val e = intercept[JsonMappingException](mapper.write(a))
    assertEquals(e.problems.all.map(_.code), Vector("cycle"))
  }

  test("11: the access control hides what it does not permit") {
    val hideEmail = new AccessControl:
      def root(target: AnyRef, model: com.anjunar.scalaee.property.resolution.PropertyModel[?], state: spi.ObjectState): spi.ObjectAccess =
        new spi.ObjectAccess:
          def mayRead(p: com.anjunar.scalaee.property.resolution.LogicalProperty[?])  = p.name != "email"
          def mayWrite(p: com.anjunar.scalaee.property.resolution.LogicalProperty[?]) = false
          def nested(p: com.anjunar.scalaee.property.resolution.LogicalProperty[?], v: AnyRef | Null, m: com.anjunar.scalaee.property.resolution.PropertyModel[?], s: spi.ObjectState) = this
    val c = Customer()
    assert(!keys(mapper.withAccess(hideEmail).write(c)).contains("email"))
    assert(keys(mapper.write(c)).contains("email"))
  }

  test("6.3: naming strategies") {
    assertEquals(NamingStrategy.snakeCase.name(Reflection.of[Account], "accountNumber"), "account_number")
    assertEquals(keys(JsonMapper.builder.access(AccessControl.permitAll).naming(NamingStrategy.snakeCase).build().write(Account())),
      Vector("account_number", "created_at", "$links"))
  }

  test("6.10: startup errors are BindingExceptions") {
    def fails[T](using TypeToken[T]) =
      intercept[BindingException](JsonMapper.builder.access(AccessControl.permitAll).build().preload(Reflection.of[T]))
    fails[NoForm]; fails[SameName]; fails[TypeKeyName]; fails[TwoIds]; fails[BooleanId]; fails[ObjectId]; fails[HoldsClash]
    fails[InlineList]; fails[InlineIntKeys]; fails[HoldsLonely]; fails[LazyNotOptedIn]; fails[IgnoredBothWays]; fails[PointKeys]
    fails[CodecOnList]; fails[Zoo]
  }

  test("6.10: preload builds what is reachable") {
    val m = JsonMapper.builder.access(AccessControl.permitAll).build()
    m.preload(Reflection.of[Gallery])
    assertEquals(m.bindingOf[Photo].typeName, "Photo")
  }

  test("13.1: schema required and direction") {
    val out = obj(mapper.schema[Person])
    assertEquals(out("required"), Json.Arr(Vector(Json.Str("id"))))
    assert(!obj(out("properties")).contains("takenOnly"))
    val create = obj(mapper.schema[Person](View.all[Person], SchemaFor.Create))
    assert(obj(create("properties")).contains("takenOnly"))
    assert(!obj(create("properties")).contains("shownOnly"))
  }

  test("13.1: a recursive class refers to the root") {
    assert(mapper.schema[Node].render.contains("\"$ref\":\"#\""))
  }

  test("14.3: the JSON form of problems") {
    val p = new Problem(Vector("lines", 2, "quantity"), "type-mismatch", "expected a number", Map("expected" -> "number"))
    assertEquals(
      p.toJson.render,
      """{"path":["lines",2,"quantity"],"code":"type-mismatch","message":"expected a number","parameters":{"expected":"number"}}"""
    )
  }

  test("14.2 (1.1): type-mismatch, null-not-allowed and required carry the parameters their messages are made of") {
    def params(r: PreparedChange[?]): Map[String, Map[String, Any]] = r.problems.all.map(p => p.pathText -> p.parameters).toMap
    val r = mapper.prepareNew[Person](Json.parse("""{"name": 5, "age": "x"}"""))
    assertEquals(params(r)("/name"), Map[String, Any]("expected" -> "string", "found" -> "number", "value" -> "5"))
    assertEquals(params(r)("/age"), Map[String, Any]("expected" -> "integer", "found" -> "string", "value" -> "x", "type" -> "Int"))
    assertEquals(params(mapper.prepareNew[Person](Json.parse("""{"name": null}""")))("/name"), Map[String, Any]("position" -> "property"))
    assertEquals(params(mapper.prepareNew[Coupon](Json.parse("{}")))("/code"), Map[String, Any]("property" -> "code", "class" -> "Coupon"))
    val range = params(mapper.prepareNew[Int](Json.parse("99999999999")))("/")
    assertEquals((range("min"), range("max"), range("type")), (Int.MinValue, Int.MaxValue, "Int"))
    assertEquals(Form.valueText("x" * 100), "x" * 80 + "...", "a long value is cut")
  }

  test("14.2 (1.1): messages in German by the builder or afterwards; a violation keeps its message; a note's parameters") {
    val german = JsonMapper.builder.access(AccessControl.permitAll).messages(ProblemMessages.german).build()
    val r      = german.prepareNew[Coupon](Json.parse("""{"percent": "x"}"""))
    assertEquals(r.problems.all.map(_.message).toSet, Set("Erwartet: eine ganze Zahl (Int), gefunden: „x“", "Die Pflichtangabe code fehlt"))
    val english = mapper.prepareNew[Coupon](Json.parse("""{"percent": "x"}""")).problems
    assertEquals(english.in(ProblemMessages.german).all.map(_.message), r.problems.all.map(_.message))
    assert(english.in(ProblemMessages.english) eq english)
    val violation = new Problem(Vector("code"), "constraint", "must not be blank", Map.empty, "{t}", "NotBlank")
    assert(violation.in(ProblemMessages.german) eq violation)
    val note = german.prepare(Json.parse("""{"shoe": 1}"""), Customer()).notes.head
    assertEquals((note.code, note.parameters), ("unknown-property", Map[String, Any]("property" -> "shoe", "class" -> "Customer")))
    assertEquals(note.message, "shoe ist keine Eigenschaft von Customer")
    assertEquals(new Note(Vector.empty, "cleared", "null for a collection: cleared").parameters, Map.empty[String, Any], "the 1.0 constructor")
    assert(german.withAccess(AccessControl.permitAll).messages eq ProblemMessages.german)
  }

  test("14.3 (1.1): the JSON form read back, the inverse of toJson") {
    val english = mapper.prepareNew[Coupon](Json.parse("""{"percent": "x"}""")).problems
    val back    = Problems.fromJson(english.toJson)
    assertEquals(back.toJson, english.toJson)
    assertEquals(back.all.map(p => (p.path, p.code, p.parameters)), english.all.map(p => (p.path, p.code, p.parameters)))
    assertEquals(back.in(ProblemMessages.german).toJson, english.in(ProblemMessages.german).toJson)
    val p = Problem.fromJson(Json.parse("""{"path":["lines",2,"quantity"],"message":"m","constraint":"Min","template":"{t}","parameters":{"value":1}}""")).get
    assertEquals((p.path, p.code, p.template, p.constraint, p.parameters), (Vector[Any]("lines", 2, "quantity"), "constraint", "{t}", "Min", Map[String, Any]("value" -> 1)))
    assertEquals(Problem.fromJson(Json.parse("""{"message":"no code"}""")), None)
    assertEquals(Problem.fromJson(Json.parse("""{"code":"required"}""")), None)
    assertEquals(Problems.fromJson(Json.parse("""{"errors":[]}""")).all, Vector.empty)
    val values = Problem.fromJson(Json.parse("""{"code":"c","message":"m","parameters":{"i":7,"l":12345678901,"b":123456789012345678901234567890,"d":1.5,"t":true,"n":null,"a":[1]}}""")).get.parameters
    assertEquals(values - "a", Map[String, Any]("i" -> 7, "l" -> 12345678901L, "b" -> BigInt("123456789012345678901234567890"), "d" -> BigDecimal("1.5"), "t" -> true, "n" -> null))
    assertEquals(values("a"), Json.parse("[1]"))
  }

  test("8.4 (1.1, the ORM's F-W7-1): a bare identity at a reference position reads as an object with that identity") {
    val ada = Member(); val bob = Member()
    val ticket = Ticket(); ticket.assignee.set(Ref.of(ada))
    val refs   = JsonMapper.builder.access(AccessControl.permitAll).reference(RefAdapter).resolver(Store(bob.id.get -> bob)).build()
    val _      = refs.merge(Json.parse(s"""{"assignee":"${bob.id.get}"}"""), ticket)
    assert(ticket.assignee.get.get eq bob)
    assert(refs.prepare(Json.parse(s"""{"assignee":"${bob.id.get}"}"""), ticket).isEmpty, "the one held asks nothing")
    assertEquals(refs.prepare(Json.parse("""{"assignee":5}"""), ticket).problems.all.map(p => p.pathText -> p.code), Vector("/assignee" -> "type-mismatch"))
    assertEquals(refs.prepare(Json.parse("""{"assignee":""}"""), ticket).problems.all.map(_.code), Vector("reference-not-found"))
    assertEquals(refs.prepare(Json.parse("""{"assignee":[1]}"""), ticket).problems.all.head.message, "expected null, an identity or an object with the identity of Member (a reference), found an array")
  }

  test("6.8 (1.1, the ORM's WP21): a version is never written, and a stale one is refused under every rule") {
    val m     = JsonMapper.builder.access(AccessControl.permitAll).version[Entity](_.version).build()
    val p     = BlogPost(); p.version.set(3L)
    val stale = m.prepare(Json.parse("""{"version":2,"title":"T"}"""), p)
    assertEquals(stale.problems.all.map(x => x.pathText -> x.code), Vector("/version" -> "stale"))
    assertEquals(stale.problems.all.head.parameters, Map[String, Any]("property" -> "version", "version" -> 2L, "current" -> 3L))
    assertEquals(stale.problems.in(ProblemMessages.german).all.head.message, "Das Dokument wurde zu Version 2 geschrieben, das Objekt ist bei 3: es wurde inzwischen geändert")
    val same = m.prepare(Json.parse("""{"version":3,"title":"T"}"""), p, View[BlogPost](_.title))
    assert(same.ok && same.notes.isEmpty, same.toString)
    assertEquals(same.changes.map(_.pathText), Vector("/title"))
    assert(m.prepare(Json.parse("""{"title":"T"}"""), p).ok)
    assertEquals(m.read[BlogPost](Json.parse("""{"version":9}""")).version.get, 0L)
    val _ = m.prepare(Json.parse("""{"version":3,"title":"T"}"""), p).orThrow().apply()
    assertEquals((p.title.get, p.version.get), ("T", 3L))
    intercept[BindingException](JsonMapper.builder.access(AccessControl.permitAll).version[Customer](_.vip).build().write(Customer()))
    intercept[IllegalArgumentException](JsonMapper.builder.access(AccessControl.permitAll).version[BlogPost](_.author.get.get.version))
  }

  test("11.6 point 9 (1.1, Property's XR-PP-C2): the access control's turn before each call, with root, reach and kind") {
    def tpe[T](using t: TypeToken[T]) = t.tpe
    val turns = scala.collection.mutable.ArrayBuffer.empty[(Any, Reach, CallKind)]
    val access = new AccessControl:
      def root(target: AnyRef, model: com.anjunar.scalaee.property.resolution.PropertyModel[?], state: ObjectState): ObjectAccess =
        AccessControl.permitAll.root(target, model, state)
      override def prepare(root: Any, reach: Reach, call: CallKind): Unit = turns += ((root, reach, call))
    val m     = mapper.withAccess(access)
    val title = View[BlogPost](_.title)
    val post  = BlogPost(); post.title.set("T")
    val _     = m.write(post, title)
    val _     = m.write(Vector(post), tpe[Vector[BlogPost]], title, WriteOptions.default)
    val _     = m.prepare(Json.parse("""{"title":"U"}"""), post, title)
    val _     = m.read[BlogPost](Json.parse("""{"title":"V"}"""))
    val fresh = BlogPost()
    val _     = m.prepare(Json.parse("""{"title":"W"}"""), fresh, View.all[BlogPost], MergeOptions.newTarget)
    val _     = m.prepare(m.patch[BlogPost](Json.parse("""{"title":"X"}"""), title), post)
    val _     = m.track(post, title).changes
    assertEquals(turns.map(t => (t._1, t._3)).toVector,
      Vector[(Any, CallKind)](post -> CallKind.Write, Vector(post) -> CallKind.Write, post -> CallKind.Merge, (null, CallKind.Create),
        fresh -> CallKind.Create, post -> CallKind.Merge))
    assertEquals(turns.head._2, mapper.reach(title), "the reach of the call's view")
    assert(turns.head._2 eq m.reach(title), "one reach per type and view, kept")
    assertEquals(turns(3)._2, mapper.reach(tpe[BlogPost], null))
    turns.clear()
    intercept[IllegalArgumentException](m.write(post, tpe[BlogPost], View[User](_.nickName), WriteOptions.default))
    intercept[IllegalArgumentException](m.prepare(Json.parse("{}"), null, tpe[BlogPost], null, MergeOptions.default))
    assert(turns.isEmpty, "arguments are checked before the turn")
    val failing = new AccessControl:
      def root(target: AnyRef, model: com.anjunar.scalaee.property.resolution.PropertyModel[?], state: ObjectState): ObjectAccess =
        AccessControl.permitAll.root(target, model, state)
      override def prepare(root: Any, reach: Reach, call: CallKind): Unit = throw IllegalStateException("no facts")
      override def prepareAsync(root: Any, reach: Reach, call: CallKind): scala.concurrent.Future[Unit] = throw IllegalStateException("not now")
      override def preparesAsync: Boolean = true
    assertEquals(intercept[IllegalStateException](mapper.withAccess(failing).write(post)).getMessage, "no facts", "unwrapped")
    assert(!mapper.preparesAsync && !m.preparesAsync && mapper.withAccess(failing).preparesAsync)
    assertEquals(mapper.prepareAsync(post, title, CallKind.Write).value, Some(scala.util.Success(())))
    assertEquals(m.prepareAsync(post, title, CallKind.Write).value, Some(scala.util.Success(())), "the default: completed")
    assertEquals(mapper.withAccess(failing).prepareAsync(post, title, CallKind.Write).value.map(_.failed.get.getMessage), Some("not now"))
    val wrong = m.prepareAsync(post, tpe[BlogPost], View[User](_.nickName), CallKind.Write)
    assert(wrong.value.exists(_.failed.get.isInstanceOf[IllegalArgumentException]), "a failed future, not a throw")
  }

  test("12.2 (1.1, for JAX-RS's A-RS11): a tracked model names its view and its always view") {
    val c       = Customer(); c.name.set("Ada")
    val view    = View[Customer](_.name, _.email)
    val tracked = mapper.track(c, view, View[Customer](_.version))
    assertEquals(tracked.view, view)
    assertEquals(tracked.always, View[Customer](_.version))
    assertEquals(tracked.view ++ tracked.always, View[Customer](_.name, _.email, _.version))
    assertEquals(mapper.track(c, view).always, View.none[Customer])
    assertNotEquals(mapper.track(c, View[Customer](_.name)).view, view)
    val tpe = summon[TypeToken[Customer]].tpe
    assert(mapper.track(c, tpe, null, null).view == View.all[Customer], "no view and no default: View.all")
    assert(mapper.track(c, tpe, null, null).always == View.none[Customer])
    val withDefault = JsonMapper.builder.access(AccessControl.permitAll).defaultView(View[Customer](_.name)).build()
    assert(withDefault.track(c, tpe, null, null).view == View[Customer](_.name), "the default view (7.3)")
    assert(withDefault.track(c, tpe, view, null).view == view)
  }

  test("15.1 (1.1, A-J7): identityJson gives an object's identity as a document writes it") {
    def tpe[T](using t: TypeToken[T]) = t.tpe
    val post = BlogPost()
    assertEquals(mapper.identityJson(post), Some(Json.Str(post.id.get.toString)))
    assertEquals(mapper.identityJson(post, tpe[Entity]), Some(Json.Str(post.id.get.toString)), "the run-time class's binding")
    assertEquals(mapper.identityJson(Chain(7L, "c")), Some(Json.parse("7")))
    assertEquals(mapper.identityJson(Option(post)), Some(Json.Str(post.id.get.toString)))
    assertEquals(mapper.identityJson[BlogPost](null), None)
    assertEquals(mapper.identityJson(Draft()), None, "no identity yet")
    assertEquals(mapper.identityJson(Point(1, 2)), None, "no identity at all")
    intercept[IllegalArgumentException](mapper.identityJson(post, tpe[User]))
    val bob  = Member()
    val refs = JsonMapper.builder.access(AccessControl.permitAll).reference(RefAdapter).build()
    assertEquals(refs.identityJson[Ref[Member]](Ref(bob.id.get)), Some(Json.Str(bob.id.get.toString)))
    assertEquals(refs.identityJson(Ref.empty[Member]), None)
  }

  test("15.1 (1.1): a form that takes a Type refuses a view of another class, through collections and Option") {
    def tpe[T](using t: TypeToken[T]) = t.tpe
    val post = BlogPost(); post.title.set("T")
    val list = View[BlogPost](_.title)
    assertEquals(mapper.write(post, tpe[BlogPost], View[Entity](_.version), WriteOptions.default), mapper.write(post, View[BlogPost](_.version)))
    assertEquals(mapper.write(Vector(post), tpe[Vector[BlogPost]], list, WriteOptions.default).render, s"""[{"id":"${post.id.get}","title":"T","links":[]}]""")
    val refused = intercept[IllegalArgumentException](mapper.write(post, tpe[BlogPost], View[User](_.nickName), WriteOptions.default))
    assert(refused.getMessage.contains("nor a base class of it"), refused.getMessage)
    intercept[IllegalArgumentException](mapper.write(post, tpe[Entity], list, WriteOptions.default))
    intercept[IllegalArgumentException](mapper.write(Some(post), tpe[Option[User]], list, WriteOptions.default))
    intercept[IllegalArgumentException](mapper.prepare(Json.parse("""{"title":"U"}"""), post, tpe[BlogPost], View[User](_.nickName), MergeOptions.default))
    intercept[IllegalArgumentException](mapper.schema(tpe[BlogPost], list, SchemaFor.Output, View[Tag](_.label)))
    intercept[IllegalArgumentException](mapper.track(post, tpe[BlogPost], list, View[Tag](_.label)))
    assertEquals(post.title.get, "T")
    assertEquals(mapper.write(Map("a" -> 1), tpe[Map[String, Int]], View.all[Int], WriteOptions.default).render, """{"a":1}""")
  }

  test("7.3 (1.1, JAX-RS's F-ER-1): covers says whether the reading view selects everything the writing view selects") {
    def tpe[T](using t: TypeToken[T]) = t.tpe
    val title  = View[BlogPost](_.title)
    val author = View[BlogPost](_.title, _.author)
    val nick   = View[BlogPost](_.title, _.author.get.get.nickName)
    assert(mapper.covers(title, title) && mapper.covers(View.all[BlogPost], author), "a view itself, and View.all every view")
    assert(!mapper.covers(author, View.all[BlogPost]), "everything only under everything, not under named members")
    assert(mapper.covers(author, nick) && !mapper.covers(nick, author), "a path that ends at a property covers what is below it (rule 3)")
    assert(!mapper.covers(title, View[BlogPost](_.content)) && !mapper.covers(View[BlogPost](_.content), title))
    assert(mapper.covers(title, View.none[BlogPost]), "the identity and @JsonAlways belong to both (rule 6)")
    assert(mapper.covers(View[BlogPost](_.tags), View[BlogPost](_.tags.each.label)), "through a collection (rule 4)")
    assert(!mapper.covers(View[BlogPost](_.tags.each.label), View[BlogPost](_.tags)))
    assert(mapper.covers(View[BlogPost](_.title).mount(_.author, View[User](_.nickName)), nick), "a mount is its paths written out (rule 10)")
    val bare = View[BlogPost](_.title).mount(_.author, View.none[User])
    assert(mapper.covers(nick, bare) && !mapper.covers(title, bare), "a bare position, covered where the position is selected")
    assert(!mapper.covers(bare, nick))
    val version = View[Entity](_.version)
    val admins  = version.narrow[Admin](View[Admin](_.permissions))
    assert(mapper.covers(admins, version) && !mapper.covers(version, admins), "a subtype's selections (rule 7)")
    assert(mapper.covers(version.narrow[Admin](View.all[Admin]), admins) && !mapper.covers(admins, version.narrow[Admin](View.all[Admin])))
    assert(mapper.covers(View.all[Entity], admins))
    val members = View[Board](_.members.each.version)
    val nested  = members.narrowAt(PropertyPath[Board](_.members.each), View[Admin](_.permissions))
    assert(mapper.covers(View[Board](_.members), nested) && mapper.covers(nested, members) && !mapper.covers(members, nested), "a narrowing below the root")
    val m = JsonMapper.builder.access(AccessControl.permitAll).defaultView(title).build()
    assert(m.covers[BlogPost](null, title) && !m.covers[BlogPost](null, author) && m.covers[BlogPost](author, null), "null is the class's default view (7.3)")
    assert(!mapper.covers[BlogPost](title, null) && mapper.covers[BlogPost](null, author), "without a default: View.all")
    assert(mapper.covers(tpe[Vector[BlogPost]], author, nick), "the Type form, through a collection, as a call takes it")
    assert(mapper.covers(tpe[BlogPost], View.all[Entity], title) && !mapper.covers(tpe[BlogPost], version, title), "a base class's view")
    val refused = intercept[IllegalArgumentException](mapper.covers(tpe[BlogPost], View[User](_.nickName), title))
    assert(refused.getMessage.contains("nor a base class of it"), refused.getMessage)
    intercept[IllegalArgumentException](mapper.covers(tpe[BlogPost], title, View[Tag](_.label)))
  }

  test("10.4 (1.1, the stack move's F-C4-3): the builder's names follow its configuration before build, also if it is never built") {
    val account = Reflection.of[Account]
    val b       = JsonMapper.builder.access(AccessControl.permitAll).naming(NamingStrategy.snakeCase)
    val names   = b.memberNames
    assertEquals(names.name(account, "accountNumber"), "account_number", "before build (1.0: accountNumber)")
    assertEquals(names.name(account, "links"), "$links", "@JsonProperty")
    assertEquals(names.name(account, "nope"), "nope", "what is not bound keeps its name")
    b.bind[Account](_.name(_.createdAt, "since"))
    assertEquals(names.name(account, "createdAt"), "since", "a change of the configuration is heeded")
    b.naming(NamingStrategy.identity)
    assertEquals(names.name(account, "accountNumber"), "accountNumber")
    val m = b.naming(NamingStrategy.snakeCase).build()
    b.naming(NamingStrategy.identity)
    assertEquals(names.name(account, "accountNumber"), "account_number", "once built: the built mapper's, until the next build")
    assertEquals(m.memberNames.name(account, "createdAt"), "since")
    b.build()
    assertEquals(names.name(account, "accountNumber"), "accountNumber", "the next build's")
  }

  test("6.2 (1.1, the stack move's F-C4-5): under BindingMode.Annotated the builder's identity, version and owner pointers bind their members") {
    val m = JsonMapper.builder.access(AccessControl.permitAll).binding(BindingMode.Annotated)
      .identity[Keyed](_.key).version[Entity](_.version).ownerPointer[OwnerMark].build()
    def bound(b: Binding[?]) = b.properties.map(_.memberName).toSet
    assertEquals(bound(m.bindingOf[Document]), Set("key"), "the builder's identity, as @JsonId")
    assert(m.bindingOf[Document].properties.forall(_.isIdentity))
    assertEquals(bound(m.bindingOf[Tag]), Set("id", "version"), "the builder's version, in a subclass")
    assertEquals(bound(m.bindingOf[InvoiceLine]), Set("id", "invoice"), "a member with the owner pointer's annotation")
    assert(m.bindingOf[InvoiceLine].properties.exists(p => p.memberName == "invoice" && p.ownerPointer))
    val tag = Tag(); tag.label.set("x")
    assertEquals(keys(m.write(tag)), Vector("id", "version"))
    val plain = JsonMapper.builder.access(AccessControl.permitAll).binding(BindingMode.Annotated).build()
    assertEquals(bound(plain.bindingOf[Tag]), Set("id"), "1.0's rule without the builder's declarations")
    assertEquals(bound(plain.bindingOf[Document]), Set.empty[String])
  }

  // XR-UI11 of Scala EE UI, decided by the owner on 2026-12-07: a client that reads a projection of a server's hierarchy
  // takes the declared class for a type it does not know. Image is concrete and has a subtype, Photo; Media is abstract.
  private val declaring = MergeOptions.default.withRules(InputRules.lenient.withUnknownType(UnknownType.Declared))
  private def notes(r: PreparedChange[?]): Vector[String]    = r.notes.map(n => s"${n.pathText} ${n.code}")
  private def problemCodes(r: PreparedChange[?]): Vector[String] = r.problems.all.map(p => s"${p.pathText} ${p.code}")

  test("6.7, XR-UI11: an unknown or missing type key is refused by both presets") {
    for rules <- Seq(InputRules.lenient, InputRules.strict) do
      val options = MergeOptions.default.withRules(rules)
      assertEquals(problemCodes(mapper.prepareNew[Image](Json.parse("""{"@type":"Song"}"""), View.all[Image], options)), Vector("/@type unknown-subtype"))
      assertEquals(problemCodes(mapper.prepareNew[Image](Json.parse("""{"width":2}"""), View.all[Image], options)), Vector("/ missing-type"))
  }

  test("6.7, XR-UI11: with unknownType = Declared an unknown type key takes the concrete declared class, noted") {
    val r = mapper.prepareNew[Image](Json.parse("""{"@type":"Song","width":3,"seconds":4}"""), View.all[Image], declaring)
    assertEquals(problemCodes(r), Vector.empty)
    assertEquals(notes(r), Vector("/@type unknown-subtype", "/seconds unknown-property"))
    val image = r.apply().target
    assertEquals(image.getClass, classOf[Image])
    assertEquals(image.width.get, 3)
  }

  test("6.7, XR-UI11: with unknownType = Declared a missing type key takes the concrete declared class, noted") {
    val r = mapper.prepareNew[Image](Json.parse("""{"width":2}"""), View.all[Image], declaring)
    assertEquals(problemCodes(r), Vector.empty)
    assertEquals(notes(r), Vector("/ missing-type"))
    assertEquals(r.apply().target.getClass, classOf[Image])
  }

  test("6.7, XR-UI11: a known type key still chooses its subtype, and an abstract declared class still refuses") {
    assertEquals(mapper.prepareNew[Image](Json.parse("""{"@type":"Photo"}"""), View.all[Image], declaring).apply().target.getClass, classOf[Photo])
    assertEquals(problemCodes(mapper.prepareNew[Media](Json.parse("""{"@type":"Song"}"""), View.all[Media], declaring)), Vector("/@type unknown-subtype"))
    assertEquals(problemCodes(mapper.prepareNew[Media](Json.parse("""{"title":"t"}"""), View.all[Media], declaring)), Vector("/ missing-type"))
  }

  test("6.7, XR-UI11: in a list, each element without a known type is the declared class") {
    val m = JsonMapper.builder.access(AccessControl.permitAll).inputRules(InputRules.lenient.withUnknownType(UnknownType.Declared)).build()
    val images = m.read[Vector[Image]](Json.parse("""[{"@type":"Song","width":1},{"width":2},{"@type":"Photo","width":3}]"""))
    assertEquals(images.map(_.getClass.getSimpleName), Vector("Image", "Image", "Photo"))
    assertEquals(images.map(_.width.get), Vector(1, 2, 3))
    val refused = intercept[JsonMappingException](m.merge(Json.parse("""{"items":[{"@type":"Song","title":"s"}]}"""), Gallery()))
    assert(refused.getMessage.contains("unknown-subtype"), refused.getMessage)
  }

  test("9.8, XR-UI11: a patch's unknown type key is checked by the mapper's rules") {
    val refusing  = intercept[JsonMappingException](mapper.patch[Image](Json.parse("""{"@type":"Song"}""")))
    assert(refusing.getMessage.contains("unknown-subtype"), refusing.getMessage)
    val m = JsonMapper.builder.access(AccessControl.permitAll).inputRules(InputRules.lenient.withUnknownType(UnknownType.Declared)).build()
    val _ = m.patch[Image](Json.parse("""{"@type":"Song","width":1}"""))
  }

  test("9.2, XR-UI11: the rules name the fallback") {
    assertEquals(InputRules.lenient.toString, "lenient")
    assertEquals(InputRules.lenient.withUnknownType(UnknownType.Declared).toString, "lenient, unknown types as declared")
  }

  // 1.1: references (8.4, XR-O4) and owner pointers (8.5, XR-O6)

  private val refs = JsonMapper.builder.access(AccessControl.permitAll).reference(RefAdapter).build()

  private def ticket(): (Ticket, Member) =
    val ada = Member(); ada.name.set("Ada")
    val t   = Ticket(); t.assignee.set(Ref.of(ada)); t.reviewer.set(Some(Ref(ada.id.get)))
    (t, ada)

  test("8.4: a reference is its identity; a loaded one expands only where the view continues through its target") {
    val (t, ada) = ticket()
    val all      = obj(refs.write(t))
    assertEquals(all("assignee"), Json.Obj("id" -> Json.Str(ada.id.get.toString)))
    assertEquals(all("labels"), Json.Arr(Vector.empty))
    assertEquals(all("party"), Json.Null)
    val expanded = obj(refs.write(t, View[Ticket](_.assignee.get.get.name, _.reviewer.get.get.get.name)))
    assertEquals(expanded("assignee"), Json.Obj("id" -> Json.Str(ada.id.get.toString), "name" -> Json.Str("Ada")))
    assertEquals(expanded("reviewer"), Json.Obj("id" -> Json.Str(ada.id.get.toString)))
  }

  test("8.4: an unchanged reference asks the resolver nothing; another is answered as a reference to the target") {
    val (t, ada) = ticket()
    val bob      = Member()
    val unchanged = refs.prepare(refs.write(t), t)
    assertEquals((unchanged.rounds, unchanged.changes.size), (0, 0))
    val store = Store(bob.id.get -> bob)
    val other = refs.withResolver(store).merge(Json.parse(s"""{"assignee":{"id":"${bob.id.get}"}}"""), t)
    assertEquals(other.changes.size, 1)
    assert(t.assignee.get.isLoaded && (t.assignee.get.get eq bob))
    assert(ada.name.get == "Ada")
  }

  test("8.4: a document never creates the target of a reference nor writes into it") {
    val (t, _) = ticket()
    val created = refs.prepare(Json.parse("""{"assignee":{"name":"Eve"}}"""), t)
    assertEquals(problemCodes(created), Vector("/assignee reference-not-found"))
    assertEquals(notes(created), Vector("/assignee/name not-accepted"))
    val unknown = refs.prepare(Json.parse("""{"assignee":{"id":"00000000-0000-0000-0000-000000000009"}}"""), t)
    assertEquals(problemCodes(unknown), Vector("/assignee reference-not-found"))
  }

  test("8.4: a reference class whose adapter names no target is a startup error") {
    object MoneyAdapter extends spi.ReferenceAdapter[Money]:
      val referenceClass                              = Reflection.of[Money]
      def id(reference: Money): Option[Any]           = None
      def loaded(reference: Money): Option[AnyRef]    = None
      def empty: Money                                = Money(BigDecimal(0))
      def of(target: AnyRef): Money                   = empty
    val m = JsonMapper.builder.access(AccessControl.permitAll).reference(MoneyAdapter).build()
    val e = intercept[BindingException](m.bindingOf[Customer])
    assert(e.getMessage.contains("names no target"), e.getMessage)
  }

  test("8.5: an owner pointer is never read, and written only as its owner's identity where a view names it") {
    val owners = JsonMapper.builder.access(AccessControl.permitAll).ownerPointer[OwnerMark].build()
    val inv    = Invoice(); val line = InvoiceLine(); inv.lines.setAll(Seq(line)); line.invoice.set(Some(inv))
    assert(owners.bindingOf[InvoiceLine].property("invoice").exists(p => p.ownerPointer && !p.input))
    assert(!keys(obj(owners.write(inv))("lines").asInstanceOf[Json.Arr].elements.head).contains("invoice"))
    val named = obj(owners.write(inv, View[Invoice](_.lines.each.invoice.get.get.number)))("lines").asInstanceOf[Json.Arr].elements.head
    assertEquals(obj(named)("invoice"), Json.Obj("id" -> Json.Str(inv.id.get.toString)))
    val read = owners.prepareNew[InvoiceLine](Json.parse(s"""{"text":"t","invoice":{"id":"${inv.id.get}"}}"""))
    assertEquals(notes(read), Vector("/invoice read-only"))
    assertEquals(read.apply().target.invoice.get, None)
  }
