package com.anjunar.scalaee.json.j0

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.j0.model.*
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.reflection.{Reflection, TypeToken}
import Log.*

/** 21.1, scope 1: bindings and creation for the six shapes, written and read back (A-J2, A-J3, A-J7). */
object BindingScenarios:
  import Setup.plain as mapper

  def roundTrip[T](label: String, value: T)(using t: TypeToken[T]): T =
    val first = mapper.write(value)
    line(s"$label: ${first.render}")
    val back   = mapper.read[T](first)
    val second = mapper.write(back)
    check(s"$label: written, read back and written again: identical", second == first && second.render == first.render)
    back

  def run(): Unit =
    section("bindings") {
      def describe[T](using t: TypeToken[T]): Unit = line(mapper.bindingOf[T].describe)
      describe[Customer]; describe[Address]; describe[Person]; describe[Money]; describe[Point]
      describe[Circle]; describe[Card]; describe[Image]; describe[Photo]; describe[Video]; describe[Gallery]
      describe[Data[Customer]]; describe[Page[Person]]; describe[Order]; describe[OrderLine]; describe[Member]; describe[Profile]
      // A-J7: a mapper annotation on a constructor parameter, found on the logical property without @field
      val person = mapper.bindingOf[Person]
      check("A-J7: @JsonProperty on a constructor var gives the JSON name e_mail", person.property("e_mail") != null)
      check("A-J7: @JsonId on a constructor var marks the identity", person.identity != null && person.identity.nn.memberName == "id")
      check("A-J7: @JsonIgnore on a constructor var excludes the member", person.byMemberName("secret") == null)
      check("Data[Customer].data has the form of Customer", mapper.bindingOf[Data[Customer]].property("data").nn.form.toString.endsWith("Customer"))
    }

    section("subtypes") {
      // A-J2: sealed hierarchies through sealedChildren, open ones through registry.subtypesOf
      def names(ds: Seq[com.anjunar.scalaee.reflection.ClassDescriptor[?]]) = ds.map(_.name).sorted.mkString(", ")
      line(s"Shape sealed descendants: ${names(Bindings.sealedDescendants(Reflection.of[Shape]))}")
      line(s"Shape subtypesOf: ${names(Reflection.registry.subtypesOf[Shape])}")
      line(s"Payment sealed descendants: ${names(Bindings.sealedDescendants(Reflection.of[Payment]))}")
      line(s"Payment subtypesOf: ${names(Reflection.registry.subtypesOf[Payment])}")
      line(s"Media subtypesOf: ${names(Reflection.registry.subtypesOf[Media])}")
      line(s"Entity subtypesOf: ${names(Reflection.registry.subtypesOf[Entity])}")
      val gallery = mapper.bindingOf[Gallery]
      for p <- Seq("items", "shapes", "payments") do
        gallery.property(p).nn.form match
          case o: Form.Obj => line(s"Gallery.$p: candidates ${names(o.candidates)}; polymorphic ${o.polymorphic}")
          case other       => line(s"FAIL Gallery.$p has the form $other")
    }

    section("shapes-write-read") {
      Ids.reset()
      // 1: holders
      val c = Customer()
      c.name.set("Ada"); c.email.set("ada@example.org"); c.role.set(Role.Editor); c.vip.set(true)
      c.home.get.street.set("Main St 1"); c.home.get.city.set("Berlin"); c.home.get.zip.set(Some("10115"))
      c.tags.setAll(Seq("a", "b")); c.roles.setAll(Seq(Role.Admin, Role.Guest)); c.scores.setAll(Seq("math" -> 3, "art" -> 1))
      c.balance.set(Money(BigDecimal("12.50"))); c.ratio.set(2.0 / 3); c.version.set(7L)
      val c2 = roundTrip("Customer", c)
      check("Customer: the label is computed again", c2.label.get == "Ada <ada@example.org>")
      // 2: constructor vars with defaults
      val p = Person(name = "Grace", age = 85, email = Some("grace@example.org"), nicknames = List("amazing"), location = Point(1.5, -2), big = 9007199254740993L)
      val p2 = roundTrip("Person", p)
      check("Person: the Long beyond 2^53 is exact", p2.big == 9007199254740993L)
      check("Person: the ignored member keeps its default", p2.secret == "hidden")
      val sparse = mapper.read[Person](j("{'name':'Lin'}"))
      check("Person from a sparse document: defaults fill the rest", sparse.age == 0 && sparse.email.isEmpty && sparse.location == Point(0, 0))
      // 3: immutable values
      roundTrip("Money", Money(BigDecimal("1E+3"), "USD"))
      roundTrip("Point", Point(0.1, 1e21))
      check("Money with a missing key takes the default", mapper.read[Money](j("{'amount':5}")) == Money(BigDecimal(5)))
      // 4: sealed and open hierarchies, at polymorphic positions
      val g = Gallery()
      val img = Image(); img.title.set("sea"); img.width.set(640)
      val photo = Photo(); photo.title.set("cat"); photo.camera.set("X100")
      val clip = Video(); clip.title.set("intro"); clip.seconds.set(90L)
      g.items.setAll(Seq(img, photo, clip)); g.cover.set(Some(clip))
      g.shapes.setAll(Seq(Circle(Point(0, 0), 1), Rect(Point(1, 1), 2, 3), NoShape))
      val card = Card(); card.number.set("4111"); card.amount.set(Money(BigDecimal("9.99")))
      val transfer = Transfer(); transfer.iban.set("DE00")
      g.payments.setAll(Seq(card, transfer))
      val g2 = roundTrip("Gallery", g)
      check("Gallery: the classes are kept", g2.items.snapshot.map(x => Reflection.ofInstance(x).get.name) == Vector("Image", "Photo", "Video"))
      check("Gallery: the case object is the object", g2.shapes.snapshot(2) eq NoShape)
      // 5: generic containers
      val data = Data(c, Vector(Link("self", "/customers/1")))
      roundTrip("Data[Customer]", data)
      val page = Page(Vector(p, Person(name = "Ken")), 2)
      roundTrip("Page[Person]", page)
      // 6: the enum, standing alone at a position
      check("Role is a string", mapper.write(c).asInstanceOf[Json.Obj].get("role").contains(Json.Str("Editor")))
      // errors of creation
      for doc <- Seq("{'role':'Boss'}", "{'vip':'yes'}", "{'name':null}", "{'tags':[1]}", "{'version':1.5}", "{'version':'12'}", "{'balance':{'currency':'EUR'}}") do
        val pc = mapper.prepareNew[Customer](j(doc), View.all[Customer], MergeOptions.default)
        line(s"Customer $doc -> ${if pc.problems.isEmpty then "no problem" else pc.problems.all.mkString("; ")}")
      for doc <- Seq("{'items':[{'title':'x'}]}", "{'items':[{'@type':'Sound'}]}", "{'items':[{'@type':'clip','seconds':3}]}", "{'shapes':[{'@type':'NoShape'}]}") do
        val pc = mapper.prepareNew[Gallery](j(doc), View.all[Gallery], MergeOptions.default)
        line(s"Gallery $doc -> ${if pc.problems.isEmpty then "created " + pc.created.map(PlannedChange.show).mkString(", ") else pc.problems.all.mkString("; ")}")
      val big = mapper.prepareNew[Person](j("{'big':'9007199254740993','age':2147483648}"), View.all[Person], MergeOptions.default)
      line(s"Person with a Long as a string and an Int out of range -> ${big.problems.all.mkString("; ")}")
    }
