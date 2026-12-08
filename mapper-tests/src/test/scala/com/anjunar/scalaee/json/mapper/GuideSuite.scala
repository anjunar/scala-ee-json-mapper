package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.path.each

/** The examples of docs/guide.md, section by section, run on the JVM and on Node.js. Keep both in step. */
class GuideSuite extends munit.FunSuite:

  // 1. A mapper
  private val mapper = JsonMapper.builder.access(AccessControl.permitAll).build()

  private def obj(j: Json): Json.Obj = j.asInstanceOf[Json.Obj]

  test("1. a mapper: names and exclusions on the builder (1.1)") {
    val m = JsonMapper.builder.access(AccessControl.permitAll).bind[RestLink](_.name(_.href, "url").ignore(_.internal)).build()
    assertEquals(m.write(RestLink("self", "/a", "x")).render, """{"rel":"self","url":"/a"}""")
  }

  test("2. writing, with a view") {
    Ids.reset(5000)
    val c = Customer()
    c.name.set("Ada"); c.email.set("ada@example.org"); c.home.get.city.set("Berlin")
    val all = mapper.write(c)
    assert(obj(all).contains("label"))                       // a computed holder is written
    val narrow = mapper.write(c, View[Customer](_.name, _.home.get.city))
    assertEquals(narrow.render, """{"id":"00000000-0000-0000-0000-000000001389","name":"Ada","home":{"city":"Berlin"}}""")
    val g = Gallery(); val i = Image(); i.title.set("one"); g.items.setAll(Seq(i))
    assertEquals(obj(mapper.write(g, View[Gallery](_.items.each.title)))("items").render, """[{"@type":"Image","id":"00000000-0000-0000-0000-00000000138b","title":"one"}]""")
  }

  test("2. writing, with a view: mounting, names and defaults (1.1)") {
    val summary = View[User](_.nickName)
    val list    = View[BlogPost](_.title).mount(_.author, summary).mount(_.tags.each, View[Tag](_.label))
    assertEquals(list, View[BlogPost](_.title, _.author.get.get.nickName, _.tags.each.label))
    val full = list ++ View[BlogPost](_.content)
    val m    = JsonMapper.builder.access(AccessControl.permitAll).view("BlogPost.full", full).defaultView(list).build()
    assertEquals(m.view[BlogPost]("BlogPost.full"), full)
    intercept[java.util.NoSuchElementException](m.view[BlogPost]("BlogPost.graph"))
    val p = BlogPost(); p.title.set("T"); p.content.set("C")
    assertEquals(m.write(p).render, mapper.write(p, list).render)
    assertEquals(m.write(p, View.all[BlogPost]).render, mapper.write(p).render)
  }

  test("3. reading a new object") {
    val p = mapper.read[Person](Json.parse("""{"name":"Grace","age":85,"e_mail":"grace@example.org"}"""))
    assertEquals((p.name, p.age, p.email), ("Grace", 85, Some("grace@example.org")))
  }

  test("4. merging into an existing object, and the prepared change") {
    val c = Customer(); c.name.set("Ada")
    val change = mapper.prepare(Json.parse("""{"name":"Ada L.","vip":true}"""), c)
    assert(change.ok)
    assertEquals(change.changes.map(_.pathText), Vector("/name", "/vip"))
    assertEquals(c.name.get, "Ada")                         // nothing is written before apply
    change.apply()
    assertEquals((c.name.get, c.vip.get), ("Ada L.", true))
    assert(mapper.prepare(mapper.write(c), c).isEmpty)       // what was just written asks for nothing
  }

  test("5. problems and input rules") {
    val c      = Customer()
    val wrong  = mapper.prepare(Json.parse("""{"name":7,"nope":1}"""), c)
    assertEquals(wrong.problems.all.map(p => p.pathText -> p.code), Vector("/name" -> "type-mismatch"))
    assertEquals(wrong.notes.map(n => n.pathText -> n.code), Vector("/nope" -> "unknown-property"))
    val strict = mapper.prepare(Json.parse("""{"nope":1}"""), c, View.all[Customer], MergeOptions().withRules(InputRules.strict))
    assertEquals(strict.problems.all.map(_.code), Vector("unknown-property"))
    intercept[JsonMappingException](wrong.orThrow())
  }

  test("5. problems: parameters and messages in German (1.1)") {
    val c     = Customer()
    val wrong = mapper.prepare(Json.parse("""{"name":7,"nope":1}"""), c)
    assertEquals(wrong.problems.all.head.parameters, Map[String, Any]("expected" -> "string", "found" -> "number", "value" -> "7"))
    val de = JsonMapper.builder.access(AccessControl.permitAll).messages(ProblemMessages.german).build()
    assertEquals(de.prepare(Json.parse("""{"name":7}"""), c).problems.all.head.message, "Erwartet: eine Zeichenkette, gefunden: 7")
    assertEquals(wrong.problems.in(ProblemMessages.german).all.head.message, "Erwartet: eine Zeichenkette, gefunden: 7")
  }

  test("6. a patch") {
    val patch = mapper.patch[Customer](Json.parse("""{"email":"ada@example.com"}"""))
    val c     = Customer()
    mapper.prepare(patch, c).orThrow().apply()
    assertEquals(c.email.get, "ada@example.com")
  }

  test("8. change tracking") {
    val c = Customer(); c.name.set("Ada")
    val view    = View.all[Customer]
    val tracked = mapper.track(c, view, always = View[Customer](_.version))
    assert(!tracked.isChanged)
    c.name.set("Ada L.")
    assertEquals(obj(tracked.changes).fields.map(_._1), Vector("id", "name", "version"))
    c.name.set("Ada")
    assert(!tracked.isChanged)                               // written back: no change
    c.tags.add("x")
    assertEquals(obj(tracked.changes)("tags").render, """["x"]""")
    val server = mapper.read[Customer](tracked.baseline, view)   // the server's copy, as it was
    mapper.merge(tracked.changes, server, view)
    assertEquals(server.tags.snapshot, Seq("x"))
    tracked.reset()
    assert(!tracked.isChanged)
    assertEquals(tracked.view ++ tracked.always, View.all[Customer])   // what the server's view must select (1.1)
  }

  test("9. the access field") {
    val c = Customer(); c.name.set("Ada")
    val doc = mapper.write(c, View[Customer](_.name, _.label), WriteOptions().withAccess(true))
    assertEquals(obj(doc)("$access").render, """["name"]""")   // label is computed: no document writes it
    assert(mapper.prepare(doc, c, View.all[Customer], MergeOptions().withRules(InputRules.strict)).ok)
  }

  test("10. schemas") {
    val s = obj(mapper.schema[Person](View.all[Person], SchemaFor.Create))
    assertEquals(s("type").render, "\"object\"")
    assert(obj(s("properties")).contains("e_mail"))
  }

  test("12. references and owner pointers (1.1)") {
    val ada    = Member(); ada.name.set("Ada")
    val bob    = Member()
    val ticket = Ticket(); ticket.assignee.set(Ref.of(ada))
    val store  = conformance.Store(bob.id.get -> bob)
    val refs   = JsonMapper.builder.access(AccessControl.permitAll).reference(RefAdapter).resolver(store).build()
    assertEquals(obj(refs.write(ticket))("assignee").render, s"""{"id":"${ada.id.get}"}""")
    assertEquals(obj(refs.write(ticket, View[Ticket](_.assignee.get.get.name)))("assignee").render, s"""{"id":"${ada.id.get}","name":"Ada"}""")
    val _ = refs.merge(Json.parse(s"""{"assignee":{"id":"${bob.id.get}"}}"""), ticket)
    assert(ticket.assignee.get.get eq bob)
    ticket.assignee.set(Ref.of(ada))
    val _ = refs.merge(Json.parse(s"""{"assignee":"${bob.id.get}"}"""), ticket)   // a bare identity (1.1)
    assert(ticket.assignee.get.get eq bob)
    assertEquals(refs.identityJson(ticket.assignee.get), Some(Json.Str(bob.id.get.toString)))
    assertEquals(refs.identityJson(ada), Some(Json.Str(ada.id.get.toString)))

    val owners  = JsonMapper.builder.access(AccessControl.permitAll).ownerPointer[OwnerMark].build()
    val invoice = Invoice(); val line = InvoiceLine(); invoice.lines.setAll(Seq(line)); line.invoice.set(Some(invoice))
    def first(j: Json) = obj(obj(j)("lines").asInstanceOf[Json.Arr].elements.head)
    assert(!first(owners.write(invoice)).contains("invoice"))
    assertEquals(first(owners.write(invoice, View[Invoice](_.lines.each.invoice)))("invoice").render, s"""{"id":"${invoice.id.get}"}""")
  }
