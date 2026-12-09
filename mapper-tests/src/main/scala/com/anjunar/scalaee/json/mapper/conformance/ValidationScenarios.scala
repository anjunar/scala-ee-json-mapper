package com.anjunar.scalaee.json.mapper.conformance

import scala.collection.mutable.ArrayBuffer

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, outcome, resolver, section}
import com.anjunar.scalaee.json.mapper.conformance.model.validated.*
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, NamingStrategy}
import com.anjunar.scalaee.json.mapper.time.*
import com.anjunar.scalaee.json.mapper.validation.*
import com.anjunar.scalaee.validation.{Change, ChangeScope, ValidatorFactory, Violations}

/** J4's scenarios (docs/ARCHITECTURE.md 21.2): validation per object (10), the findings of 10.3 as tests, violations
  * with document paths and JSON names (10.4), constraints in schemas (13.1) and the codecs of `-time` (6.4).
  */
object ValidationScenarios:
  // The factory is built first: its names answer from the builder once the mapper is built (15.2).
  private val builder = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll)
  // A factory that serves the mapper alone, without cascades (10.3).
  private val factory = ValidatorFactory.builder.forMapper(builder).traversal(NoCascade).build()
  private val mapper  = builder.validation(factory).build()

  /** `forMapper` as it is since 1.1 (F-C4-7): it cascades along `@Valid`, so that it serves other uses too. */
  private val cascading = ValidatorFactory.builder.forMapper(builder).build()
  private val cascadingMapper = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).validation(cascading).build()

  private def vs(v: Violations): String =
    if v.isEmpty then "no violation" else v.all.map(x => s"${x.path.render} @${x.constraint.name}").mkString("; ")

  private def problems(pc: PreparedChange[?]): String =
    if pc.problems.isEmpty then "no problem"
    else pc.problems.all.map(p => s"${p.pathText} ${p.code}${p.violation.fold("")(v => " @" + v.constraint.name)}").mkString("; ")

  private def notes(pc: PreparedChange[?]): String =
    if pc.notes.isEmpty then "no note" else pc.notes.map(n => s"${n.pathText} ${n.code}").mkString("; ")

  /** An order with a valid customer and one line, and a stored customer whose data is invalid. */
  private final class Shop:
    val customer = Customer()
    customer.id.set(1L); customer.name.set("Ada"); customer.email.set("ada@example.org")
    val stored = Customer()
    stored.id.set(2L); stored.name.set("Old"); stored.email.set("")
    val line = OrderLine()
    line.id.set(100L)
    val order = Order()
    order.id.set(10L); order.number.set("A-1"); order.customer.set(Some(customer)); order.lines.setAll(Seq(line))
    def store: Store = Store(1L -> customer, 2L -> stored, 100L -> line)

  def run(): Unit =
    findings()
    objects()
    withProblems()
    names()
    schemas()
    time()

  private def findings(): Unit = section("validation-findings") {
    line("finding 1: a change below a property without @Valid")
    var s = Shop()
    val tree1 = Map("customer" -> Change.Merge(Map("name" -> Change.Set(""))))
    line(s"  one call on the root with a change tree: ${vs(cascading.validator.validateChanges(s.order, tree1, ChangeScope.Affected))}")
    val pc1 = mapper.withResolver(s.store).prepare(j("{'customer':{'id':1,'name':''}}"), s.order)
    line(s"  calls per object: ${problems(pc1)}")
    check("finding 1: the calls per object report it", problems(pc1) == "/customer/name constraint @NotBlank")

    line("finding 2: an element merged in place is validated before the write")
    s = Shop()
    val tree2 = Map("lines" -> Change.Set(Vector(s.line)))
    line(s"  one call on the root with a change tree: ${vs(cascading.validator.validateChanges(s.order, tree2, ChangeScope.Affected))}")
    val pc2 = mapper.withResolver(s.store).prepare(j("{'lines':[{'id':100,'quantity':0}]}"), s.order)
    line(s"  calls per object: ${problems(pc2)}")
    check("finding 2: the calls per object see the value the document writes", problems(pc2) == "/lines/0/quantity constraint @Min")

    line("finding 2, second half: an existing object newly referenced under @Valid is validated whole")
    s = Shop()
    val tree2b = Map("buyer" -> Change.Set(Some(s.stored)))
    line(s"  one call on the root with a change tree: ${vs(cascading.validator.validateChanges(s.order, tree2b, ChangeScope.Affected))}")
    val pc2b = mapper.withResolver(s.store).prepare(j("{'buyer':{'id':2}}"), s.order)
    line(s"  calls per object: ${problems(pc2b)}; plan ${pc2b.changes.mkString(", ")}")
    check("finding 2b: stored data does not block the update", pc2b.problems.isEmpty && pc2b.changes.size == 1)

    line("finding 3: the change tree has no case for an element merged in place; the calls per object give each its position")
    s = Shop()
    val pc3 = mapper.withResolver(s.store).prepare(j("{'lines':[{'id':100,'quantity':0},{'id':101,'quantity':-1}]}"), s.order)
    line(s"  calls per object: ${problems(pc3)}")
    check("finding 3: both elements at their document positions", pc3.problems.all.map(_.pathText) == Vector("/lines/0/quantity", "/lines/1/quantity"))

    line("the same documents with a cascading factory (10.3): a violation the cascade finds in another object is dropped")
    val docs = Vector(
      "{'customer':{'id':1,'name':''}}",
      "{'lines':[{'id':100,'quantity':0}]}",
      "{'buyer':{'id':2}}",
      "{'lines':[{'id':100,'quantity':0},{'id':101,'quantity':-1}]}"
    )
    for d <- docs do
      val a = Shop()
      val b = Shop()
      val exact = problems(mapper.withResolver(a.store).prepare(j(d), a.order))
      val fallback = problems(cascadingMapper.withResolver(b.store).prepare(j(d), b.order))
      line(s"  $d: $fallback")
      check("  the same problems as with NoCascade", exact == fallback)

    // F-C4-7: forMapper's validator outside the mapper, on an order whose line is invalid; until 1.1 it did not cascade.
    val s7 = Shop(); s7.line.quantity.set(0)
    line(s"forMapper's validator outside the mapper (F-C4-7): ${vs(cascading.validator.validate(s7.order))}")
    line(s"a factory with NoCascade, for the mapper alone: ${vs(factory.validator.validate(s7.order))}")
  }

  private def objects(): Unit = section("validation-objects") {
    line("a new root is validated whole (10.1)")
    val pc1 = mapper.prepareNew[Customer](j("{'name':''}"))
    line(s"  Customer: ${problems(pc1)}")

    line("a root the caller declared new: all its constraints, with the changes pending")
    val pc2 = mapper.prepare(j("{'name':'Bo'}"), Customer(), View.all[Customer], MergeOptions.newTarget)
    line(s"  {'name':'Bo'}: ${problems(pc2)}")
    val pc3 = mapper.prepare(j("{}"), Customer(), View.all[Customer], MergeOptions.newTarget)
    line(s"  {}: ${problems(pc3)}")

    line("an existing object: the changed properties' constraints (Affected), or all (10.5)")
    var s   = Shop()
    val pc4 = mapper.prepare(j("{'name':'Olga'}"), s.stored)
    line(s"  stored data invalid, name changed: ${problems(pc4)}; plan ${pc4.changes.mkString(", ")}")
    s = Shop()
    val pc5 = mapper.prepare(j("{'name':'Olga'}"), s.stored, View.all[Customer], MergeOptions.default.withScope(ValidationScope.All))
    line(s"  the same with ValidationScope.All: ${problems(pc5)}")
    val pc5b = mapper.prepare(j("{'name':'Old'}"), Shop().stored, View.all[Customer], MergeOptions.default.withScope(ValidationScope.All))
    line(s"  a document that changes nothing is no write and no call: ${problems(pc5b)}")

    line("groups (10.5): note's @Size is in the group Strict")
    val pc6 = mapper.prepare(j("{'note':'a note of more than ten characters'}"), Shop().customer)
    line(s"  Default: ${problems(pc6)}")
    val pc7 = mapper.prepare(j("{'note':'a note of more than ten characters'}"), Shop().customer, View.all[Customer], MergeOptions.default.withGroups(classOf[Strict]))
    line(s"  Strict: ${problems(pc7)}")

    line("a cross-property constraint that depends on a changed property (Val. 5.9)")
    val b = Booking(); b.id.set(5L); b.from.set(0); b.to.set(3)
    val pc8 = mapper.prepare(j("{'from':5}"), b)
    line(s"  to > from, from changed to 5: ${problems(pc8)}")

    line("a rebuilt value is validated with what the document gives it; elements of a holder at their positions")
    val pc9 = mapper.withResolver(Shop().store).prepare(j("{'total':{'amount':-1,'currency':'EURO'},'tags':['ok','','far-too-long']}"), Shop().order)
    line(s"  ${problems(pc9)}")

    line("the size of a list holder, with new elements")
    s = Shop()
    val pc10 = mapper.withResolver(s.store).prepare(j("{'lines':[{'id':100},{'id':201},{'id':202},{'id':203}]}"), s.order)
    line(s"  four lines: ${problems(pc10)}")

    line("an object created and not placed is not validated (9.3)")
    s = Shop()
    val noLines = ByName(_ => true, _ != "lines")
    val pc11 = mapper.withAccess(noLines).withResolver(s.store).prepare(j("{'lines':[{'id':300,'quantity':0}]}"), s.order)
    line(s"  lines may not be written: ${problems(pc11)}; notes: ${notes(pc11)}")

    line("an object the document does not touch is not validated, whatever refers to it")
    s = Shop()
    s.line.quantity.set(0)
    val pc12 = mapper.withResolver(s.store).prepare(j("{'number':'A-2'}"), s.order)
    line(s"  a stored line with quantity 0, the number changed: ${problems(pc12)}; plan ${pc12.changes.mkString(", ")}")
    check("the change applies", pc12.ok && pc12.apply().target.number.get == "A-2")
  }

  private def withProblems(): Unit = section("validation-with-problems") {
    line("violations are reported with the other problems: every object whose own keys decoded is validated")
    var s   = Shop()
    val pc1 = mapper.withResolver(s.store).prepare(j("{'number':'','lines':[{'id':100,'quantity':'x'}]}"), s.order)
    line(s"  a type mismatch in a line, an empty number: ${problems(pc1)}")

    line("an object with a problem at one of its own keys is not validated: its constraints would judge a state the document does not describe")
    s = Shop()
    val pc2 = mapper.withResolver(s.store).prepare(j("{'number':'','note':5}"), s.order)
    line(s"  an empty number, a number for note: ${problems(pc2)}")
    s = Shop()
    val pc3 = mapper.withResolver(s.store).prepare(j("{'number':'','bogus':1}"), s.order, View.all[Order], MergeOptions.default.withRules(InputRules.strict))
    line(s"  strict, an unknown key: ${problems(pc3)}")
    s = Shop()
    val pc4 = mapper.withResolver(s.store).prepare(j("{'number':'','bogus':1}"), s.order)
    line(s"  lenient, the same: ${problems(pc4)}; notes: ${notes(pc4)}")

    line("a new object that cannot be built is not validated, and nothing that holds it")
    s = Shop()
    val pc5 = mapper.withResolver(s.store).prepare(j("{'number':'','lines':[{'id':400,'quantity':'x'}]}"), s.order)
    line(s"  a new line with a type mismatch: ${problems(pc5)}")
    val pc6 = mapper.prepareNew[Money](j("{'amount':-1}"))
    line(s"  a value without a required property: ${problems(pc6)}")
    check("nothing is returned of a call with problems", pc1.target == null && pc1.changes.isEmpty && pc6.target == null)
  }

  private def names(): Unit = section("validation-names") {
    val c = Customer(); c.name.set("Ada")
    line(s"the factory's own calls name what the client sends (10.4): ${vs(factory.validator.validate(c))}")
    val snake        = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).naming(NamingStrategy.snakeCase)
    val snakeFactory = ValidatorFactory.builder.forMapper(snake).build()
    val snakeMapper  = snake.validation(snakeFactory).build()
    val pc = snakeMapper.prepareNew[Catalogued](j("{'strict_only':0,'code':'x'}"), View.all[Catalogued], MergeOptions.default.withGroups(classOf[Strict]))
    line(s"snake case, group Strict: ${problems(pc)}")
    // F-C4-3: a builder that is never built names what its configuration names, not the members.
    val never = ValidatorFactory.builder
      .forMapper(JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).naming(NamingStrategy.snakeCase))
      .build()
    line(s"a factory of a builder never built, snake case, group Strict (F-C4-3): ${vs(never.validator.validate(Catalogued(), classOf[Strict]))}")
    val pc2 = mapper.prepareNew[Catalogued](j("{'title':'T','code':'x','accepted':true,'codes':['abcd'],'scores':{'Ab':-1},'cap':0}"))
    line(s"the default group: ${problems(pc2)}")
    line("as JSON (14.3):")
    pc2.problems.all.foreach(p => line(s"  ${p.toJson.render}"))
    check("the violation is held typed", pc2.problems.all.forall(p => p.violation.exists(_.message == p.message)))
  }

  private def schemas(): Unit = section("validation-schemas") {
    line(s"Catalogued, Create: ${mapper.schema[Catalogued](View.all[Catalogued], SchemaFor.Create).render}")
    line(s"Catalogued, Update: ${mapper.schema[Catalogued](View.all[Catalogued], SchemaFor.Update).render}")
    line(s"Catalogued, Output: ${mapper.schema[Catalogued](View.all[Catalogued], SchemaFor.Output).render}")
    line(s"Order, Create: ${mapper.schema[Order](View.all[Order], SchemaFor.Create).render}")
    val plain = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).build()
    check("without a validator Create carries no constraints, as Output",
      plain.schema[Catalogued](View.all[Catalogued], SchemaFor.Create).render.indexOf("minLength") < 0)
  }

  private def time(): Unit = section("time-codecs") {
    val m = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).javaTime().build()
    val e = Event(
      at = java.time.Instant.parse("2026-12-06T10:15:30.120Z"),
      offset = java.time.OffsetDateTime.parse("2026-12-06T11:15+01:00"),
      zoned = java.time.ZonedDateTime.parse("2026-12-06T11:15:30+01:00[Europe/Berlin]"),
      local = java.time.LocalDateTime.parse("2026-12-06T11:15:30.000000001"),
      day = java.time.LocalDate.parse("2026-12-06"),
      time = java.time.LocalTime.parse("11:15"),
      offsetTime = java.time.OffsetTime.parse("11:15:30-05:00"),
      length = java.time.Duration.parse("PT1H30M0.5S"),
      span = java.time.Period.parse("P1Y2M3D"),
      month = java.time.YearMonth.parse("2026-12"),
      year = java.time.Year.of(-44),
      birthday = java.time.MonthDay.parse("--02-29"),
      until = Some(java.time.LocalDate.parse("2027-01-06")),
      holidays = List(java.time.LocalDate.parse("2026-12-25"), java.time.LocalDate.parse("2026-12-26"))
    )
    val w = m.write(e)
    line(s"write: ${w.render}")
    val back = m.read[Event](w)
    check("read gives the same values", m.write(back) == w && back.zoned == e.zoned && back.local == e.local)
    line(s"a local date-time without seconds stays without: ${m.write(Event(local = java.time.LocalDateTime.parse("2026-12-06T11:05"))).asInstanceOf[Json.Obj].get("local").map(_.render)}")
    val pc = m.prepareNew[Event](j("{'day':'2026-13-01','at':5,'length':'1h','zoned':'2026-12-06T11:15:30+01:00[Nowhere/City]','year':'+2026'}"))
    line("text that does not parse:")
    pc.problems.all.foreach(p => line(s"  ${p.toJson.render}"))
    line(s"schema: ${m.schema[Event](View.all[Event], SchemaFor.Create).render}")
    line(s"without the codecs: ${outcome(Main.mapper.write(Event()))}")
  }
