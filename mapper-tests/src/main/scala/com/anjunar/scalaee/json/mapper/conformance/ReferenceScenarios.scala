package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, outcome, resolver, section}
import com.anjunar.scalaee.json.mapper.conformance.PilotScenarios.show
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, ReferenceRequest, Resolution}
import com.anjunar.scalaee.property.path.each
import com.anjunar.scalaee.reflection.{Reflection, TypeToken}

/** 1.1's scenarios (docs/ARCHITECTURE.md 8.4, 8.5; the ORM's XR-O4 and XR-O6): owner pointers, which the mapper never
  * reads and writes only where a view names them, as the owner's identity; and references, written as `null`, the
  * target's identity or, loaded and expanded by the view, the target, read through the resolver's rounds and never
  * merged into. The model's `Ref` and `OwnerMark` stand in for the ORM's `Ref` and `@Owner`; the ORM can run the same
  * documents against its own types. Called after the scenarios of 1.0: it draws identities.
  */
object ReferenceScenarios:

  def run(): Unit =
    ownerPointers()
    references()
    identities()

  // -------------------------------------------------------------------------------------------------------------------
  // Owner pointers (8.5, XR-O6)

  private val owners: JsonMapper =
    JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).ownerPointer[OwnerMark].build()

  /** An invoice with two lines; the owner is set by hand where Property 1.1's hook (the ORM's XR-O5) would set it. */
  private def invoice(): (Invoice, InvoiceLine, InvoiceLine) =
    Ids.reset(5000)
    val inv = Invoice()
    inv.number.set("I-1")
    val a = InvoiceLine()
    a.text.set("tea"); a.quantity.set(2)
    val b = InvoiceLine()
    b.text.set("cake")
    inv.lines.setAll(Seq(a, b))
    Seq(a, b).foreach(_.invoice.set(Some(inv)))
    (inv, a, b)

  private def ownerPointers(): Unit = section("owner-pointers") {
    line("marked with builder.ownerPointer[OwnerMark]:")
    line(owners.bindingOf[InvoiceLine].describe)
    line("not marked, an ordinary property:")
    line(Main.mapper.bindingOf[InvoiceLine].describe)
    check("BoundProperty.ownerPointer", owners.bindingOf[InvoiceLine].property("invoice").exists(_.ownerPointer) &&
      !Main.mapper.bindingOf[InvoiceLine].property("invoice").exists(_.ownerPointer))

    val (inv, a, _) = invoice()
    val named       = View[Invoice](_.number, _.lines.each.text, _.lines.each.invoice)
    line("write, View.all: no owner pointer, no cycle")
    line(s"  ${outcome(owners.write(inv))}")
    line("write, not marked: the owner met again on its path is a reference (8.5)")
    line(s"  ${outcome(Main.mapper.write(inv))}")
    line("write, a view that names the owner pointer: its identity")
    line(s"  ${outcome(owners.write(inv, named))}")
    line("write, a view that continues through it: still only its identity, never nested")
    line(s"  ${outcome(owners.write(inv, View[Invoice](_.lines.each.invoice.get.get.number)))}")
    line("write a line at the root, the owner named; then a line without owner")
    line(s"  ${outcome(owners.write(a, View[InvoiceLine](_.text, _.invoice)))}")
    line(s"  ${outcome(owners.write(InvoiceLine(), View[InvoiceLine](_.text, _.invoice)))}")

    line("merge: the document the view wrote, sent back, asks for nothing (9.2, refinement 1)")
    val written = owners.write(inv, named)
    show(owners.prepare(written, inv, named))
    val other = s"'${java.util.UUID(0L, 1L)}'"
    def merged(label: String, doc: String, view: View[Invoice] = named, strict: Boolean = false): Unit =
      val (target, _, _) = invoice()
      line(s"merge, $label${if strict then ", strict" else ""}: $doc")
      val options = if strict then MergeOptions().withRules(InputRules.strict) else MergeOptions()
      val change  = owners.prepare(j(doc), target, view, options)
      show(change)
      if change.ok then
        change.apply()
        line(s"  after: ${outcome(owners.write(target, named))}")
    val l1 = "'00000000-0000-0000-0000-00000000138a'"
    val l2 = "'00000000-0000-0000-0000-00000000138b'"
    val i1 = "'00000000-0000-0000-0000-000000001389'"
    merged("another owner", s"{'lines': [{'id': $l1, 'invoice': {'id': $other}}, {'id': $l2}]}")
    merged("another owner", s"{'lines': [{'id': $l1, 'invoice': {'id': $other}}, {'id': $l2}]}", strict = true)
    merged("null for the owner", s"{'lines': [{'id': $l1, 'invoice': null}, {'id': $l2}]}")
    merged("the owner, a view that does not name it", s"{'lines': [{'id': $l1, 'invoice': {'id': $i1}}, {'id': $l2}]}", View[Invoice](_.lines.each.text), strict = true)
    merged("the owner, another, View.all", s"{'lines': [{'id': $l1, 'invoice': {'id': $other}}, {'id': $l2}]}", View.all[Invoice])
    merged("a new line that names its owner", s"{'lines': [{'id': $l1}, {'id': $l2}, {'text': 'jam', 'invoice': {'id': $i1}}]}")
    line("  the new line's owner is the hook's to set, not the mapper's (9.6): Property 1.1 sets it when the line is added")

    line("schemas: output with the view that names it, output with View.all, create")
    line(s"  ${outcome(owners.schema[Invoice](named, SchemaFor.Output))}")
    line(s"  ${outcome(owners.schema[InvoiceLine](View.all[InvoiceLine], SchemaFor.Output))}")
    line(s"  ${outcome(owners.schema[InvoiceLine](View.all[InvoiceLine], SchemaFor.Create))}")
    line(s"reach of the view: ${outcome(owners.reach(named))}")
    line(s"reach of a view through it: ${outcome(owners.reach(View[Invoice](_.lines.each.invoice.get.get.number)))}")
    line(s"patch with the owner: ${outcome(owners.patch[Invoice](j(s"{'lines': [{'id': $l1, 'invoice': {'id': $other}}]}"), named))}")
    val tracked = owners.track(inv, named)
    line(s"tracking's baseline holds no owner pointer: ${tracked.baseline.render}")
    line("startup errors:")
    def fails[T](label: String)(using t: TypeToken[T]): Unit =
      val fresh = JsonMapper.builder.access(AccessControl.permitAll).ownerPointer[OwnerMark].build()
      line(s"  $label: ${outcome { fresh.preload(Reflection.of[T]); "no error" }}")
    fails[OwnerOfMany]("an owner pointer on a list")
    fails[OwnerAsIdentity]("an owner pointer that is the identity")
    fails[OwnerWithoutIdentity]("an owner pointer to a class without an identity")
  }

  // -------------------------------------------------------------------------------------------------------------------
  // References (8.4, XR-O4)

  private final case class World(ada: Member, bob: Member, eve: Member, tea: Label, jam: Label, ink: Label, crew: Crew, solo: Solo, ticket: Ticket):
    val store: Store = Store(Seq[Root](ada, bob, eve, tea, jam, ink, crew, solo).map(r => (r.id.get: Any) -> (r: AnyRef))*)

  /** A ticket whose references are of every case: not loaded, loaded, empty, in a list, a set, an `Option`. */
  private def world(): World =
    Ids.reset(6000)
    val ada = Member(); ada.name.set("Ada"); ada.email.set("ada@example.org")
    val bob = Member(); bob.name.set("Bob"); bob.manager.set(Ref.of(ada))
    val eve = Member(); eve.name.set("Eve")
    val tea = Label(); tea.text.set("tea")
    val jam = Label(); jam.text.set("jam")
    val ink = Label(); ink.text.set("ink")
    val crew = Crew(); crew.title.set("Night shift"); crew.size.set(4)
    val solo = Solo(); solo.title.set("On call"); solo.handle.set("oc")
    val t    = Ticket(creator = Ref.of(ada))
    t.title.set("Leaking roof")
    t.assignee.set(Ref(ada.id.get))
    t.labels.setAll(Seq(Ref.of(tea), Ref(jam.id.get)))
    t.watchers.setAll(Seq(Ref(bob.id.get)))
    t.reviewer.set(Some(Ref.of(bob)))
    t.party.set(Ref.of(crew))
    t.deputies.put("night", Ref(eve.id.get))
    World(ada, bob, eve, tea, jam, ink, crew, solo, t)

  private def refs(r: EntityResolver, rules: InputRules = InputRules.lenient): JsonMapper =
    JsonMapper.builder.properties(resolver).access(AccessControl.permitAll).reference(RefAdapter).resolver(r).inputRules(rules).build()

  private def id(r: Root): String = s"'${r.id.get}'"

  private def references(): Unit = section("references") {
    val w = world()
    val m = refs(w.store)
    line(m.bindingOf[Ticket].describe)
    line(m.bindingOf[Member].describe)

    line("write, View.all: every reference as its identity or null, loaded or not, never its target (8.4)")
    line(s"  ${outcome(m.write(w.ticket))}")
    val expanding = View[Ticket](_.title, _.assignee.get.get.name, _.reviewer.get.get.get.name, _.party.get.get.title, _.labels.each.get.text)
    line("write, a view that continues through the references: the loaded ones expand, the others stay identities")
    line(s"  ${outcome(m.write(w.ticket, expanding))}")
    line("write, a path that ends at a reference: its identity (everything below it is another aggregate)")
    line(s"  ${outcome(m.write(w.ticket, View[Ticket](_.title, _.reviewer)))}")
    line("write, a loaded reviewer through the view, its own reference to its manager below: an identity")
    line(s"  ${outcome(m.write(w.ticket, View[Ticket](_.reviewer.get.get.get.name, _.reviewer.get.get.get.manager)))}")
    line("write, the reference's own id: the identity")
    line(s"  ${outcome(m.write(w.ticket, View[Ticket](_.assignee.get.id)))}")
    check("writing loaded nothing", !w.ticket.assignee.get.isLoaded)

    line("merge: the document View.all wrote, sent back, asks the resolver nothing and plans nothing")
    show(m.prepare(m.write(w.ticket), w.ticket))
    w.store.log.foreach(l => line(s"  $l"))
    w.store.log.clear()

    def merged(label: String, doc: String, rules: InputRules = InputRules.lenient, make: World => EntityResolver = _.store, view: View[Ticket] = View.all[Ticket]): Unit =
      val v = world()
      val r = make(v)
      line(s"merge, $label: $doc")
      val docText = doc.replace("ADA", id(v.ada)).replace("BOB", id(v.bob)).replace("EVE", id(v.eve)).replace("TEA", id(v.tea))
        .replace("JAM", id(v.jam)).replace("INK", id(v.ink)).replace("CREW", id(v.crew)).replace("SOLO", id(v.solo))
      val change =
        try refs(r, rules).prepare(j(docText), v.ticket, view)
        catch
          case e: IllegalStateException =>
            line(s"  IllegalStateException: ${e.getMessage}")
            null
      if change != null then
        r match { case s: Store => s.log.foreach(l => line(s"  $l")); case _ => () }
        show(change)
        if change.ok then
          change.apply()
          line(s"  after: ${outcome(refs(r).write(v.ticket))}")
    merged("another assignee", "{'assignee': {'id': BOB}}")
    merged("no assignee", "{'assignee': null}")
    merged("an assignee the resolver does not know", "{'assignee': {'id': '00000000-0000-0000-0000-000000000001'}}")
    merged("an assignee the resolver refuses", "{'assignee': {'id': EVE}}", make = v => { v.store.refuse = Set(v.eve.id.get); v.store })
    merged("fields beside the identity", "{'assignee': {'id': BOB, 'name': 'Robert'}}")
    merged("fields beside the identity", "{'assignee': {'id': BOB, 'name': 'Robert'}}", InputRules.strict)
    merged("a reference without an identity", "{'assignee': {'name': 'Robert'}}")
    merged("not an object", "{'assignee': 42}")
    merged("the labels reordered, nothing asked", "{'labels': [{'id': JAM}, {'id': TEA}]}")
    merged("bare identities, as the ORM's 1.0 codec wrote them (1.1, F-W7-1)", "{'assignee': BOB, 'labels': [JAM, TEA, INK], 'reviewer': EVE, 'party': SOLO, 'deputies': {'night': ADA}}")
    merged("bare identities, the ones held: nothing asked", "{'assignee': ADA, 'labels': [TEA, JAM]}")
    merged("a bare empty string, a bare number, a bare true", "{'assignee': '', 'reviewer': 7, 'party': true}")
    merged("a label added, one asked", "{'labels': [{'id': TEA}, {'id': JAM}, {'id': INK}]}")
    merged("the watchers, the same set", "{'watchers': [{'id': BOB}]}")
    merged("the watchers, one more", "{'watchers': [{'id': ADA}, {'id': BOB}]}")
    merged("the deputies, the same", "{'deputies': {'night': {'id': EVE}}}")
    merged("the deputies, another one by night, one by day", "{'deputies': {'night': {'id': BOB}, 'day': {'id': ADA}}}")
    merged("no reviewer", "{'reviewer': null}")
    merged("another reviewer", "{'reviewer': {'id': EVE}}")
    merged("a party with its type key", "{'party': {'@type': 'Solo', 'id': SOLO}}")
    merged("a party with the wrong type key, the loaded target's identity", "{'party': {'@type': 'Solo', 'id': CREW}}")
    merged("a party with the wrong type key, another identity", "{'party': {'@type': 'Crew', 'id': SOLO}}")
    merged("a party with an unknown type key", "{'party': {'@type': 'Mob', 'id': CREW}}")
    merged("the read-only creator, unchanged", "{'creator': {'id': ADA}}")
    merged("the read-only creator, another", "{'creator': {'id': BOB}}")
    merged("the expanded document sent back", "{'title': 'Leaking roof', 'reviewer': {'id': BOB, 'name': 'Bob'}}", view = View[Ticket](_.title, _.reviewer.get.get.get.name))
    merged("the default resolver, EntityResolver.contained", "{'assignee': {'id': BOB}}", make = _ => EntityResolver.contained)
    merged("a resolver that accepts the identity without loading the target", "{'assignee': {'id': BOB}}", make = _ => Accepting)
    merged("a resolver that answers another object", "{'assignee': {'id': BOB}}", make = v => Store(v.bob.id.get -> v.eve))

    line("read: a new ticket, its references in one round, the constructor's creator among them")
    val v = world()
    val created = refs(v.store).prepareNew(j(s"{'title': 'New', 'creator': {'id': ${id(v.bob)}}, 'assignee': {'id': ${id(v.ada)}}, 'labels': [{'id': ${id(v.tea)}}]}"), View.all[Ticket], MergeOptions())
    v.store.log.foreach(l => line(s"  $l"))
    show(created)
    line(s"  created: ${outcome(refs(v.store).write(created.apply().target, View[Ticket](_.title, _.creator.get.name, _.assignee.get.get.name, _.labels.each.get.text)))}")

    line("the stale check compares references by identity (9.7)")
    val s = world()
    val sm = refs(s.store)
    val c1 = sm.prepare(j(s"{'title': 'Dry roof', 'assignee': {'id': ${id(s.ada)}}}"), s.ticket)
    s.ticket.assignee.set(Ref.of(s.ada)) // the same target, now loaded: another value, the same identity
    line(s"  the assignee loaded since phase 1: ${outcome { c1.apply(); "applied" }}")
    val c2 = sm.prepare(j(s"{'title': 'Wet roof'}"), s.ticket)
    s.ticket.assignee.set(Ref(s.bob.id.get))
    line(s"  another assignee since phase 1, the title planned: ${outcome { c2.apply(); "applied" }}")
    val c3 = sm.prepare(j(s"{'assignee': {'id': ${id(s.eve)}}}"), s.ticket)
    s.ticket.assignee.set(Ref.of(s.bob))
    line(s"  the assignee planned, loaded since phase 1: ${outcome { c3.apply(); "applied" }}")
    line(s"  after: ${outcome(sm.write(s.ticket, View[Ticket](_.title, _.assignee)))}")
    val c4 = sm.prepare(j(s"{'assignee': {'id': ${id(s.ada)}}}"), s.ticket)
    s.ticket.assignee.set(Ref(s.bob.id.get))
    line(s"  the assignee planned, another since phase 1: ${outcome { c4.apply(); "applied" }}")

    line("schemas (13.1): output with View.all, output with the expanding view, update")
    line(s"  ${outcome(m.schema[Ticket](View.all[Ticket], SchemaFor.Output))}")
    line(s"  ${outcome(m.schema[Ticket](expanding, SchemaFor.Output))}")
    line(s"  ${outcome(m.schema[Ticket](View.all[Ticket], SchemaFor.Update))}")
    line(s"reach of the expanding view: ${outcome(m.reach(expanding))}")
    line(s"reach of View.all: ${outcome(m.reach(View.all[Ticket]))}")
    line(s"patch: ${outcome(m.patch[Ticket](j(s"{'assignee': {'id': ${id(w.bob)}}, 'labels': [{'id': ${id(w.tea)}}]}")))}")
    line(s"patch, strict, a field beside the identity, a reference without one: ${outcome(refs(w.store, InputRules.strict).patch[Ticket](j(s"{'assignee': {'id': ${id(w.bob)}, 'name': 'x'}, 'reviewer': {}}")))}")
    line(s"patch, bare identities (1.1, F-W7-1): ${outcome(m.patch[Ticket](j(s"{'assignee': ${id(w.bob)}, 'labels': [${id(w.tea)}]}")))}")
    line(s"patch, a bare empty string and a bare number: ${outcome(m.patch[Ticket](j("{'assignee': '', 'reviewer': 5}")))}")
    val t        = world()
    val tracking = refs(t.store).track(t.ticket, View.all[Ticket])
    line(s"tracking's baseline: ${tracking.baseline.render}")
    t.ticket.assignee.set(Ref.of(t.ada))
    line(s"  the assignee loaded, the same identity: changed ${tracking.isChanged}")
    t.ticket.assignee.set(Ref.of(t.bob))
    t.ticket.labels.setAll(Seq(Ref(t.tea.id.get)))
    line(s"  another assignee, a label less: ${tracking.changes.render}")
    line(s"a codec for the applied type wins (6.5): ${outcome(JsonMapper.builder.access(AccessControl.permitAll).reference(RefAdapter).codec[Ref[Member]](RefAsText).build().write(t.ticket, View[Ticket](_.assignee, _.creator)))}")
  }

  // -------------------------------------------------------------------------------------------------------------------
  // An object's identity as JSON (15.1; the plan's A-J7, for Scala EE JAX-RS's A-RS11)

  private def identities(): Unit = section("identity-json") {
    val w = world()
    val m = refs(w.store)
    def ident(o: => Option[Json]): String = outcome(o.fold("None")(_.render))
    def tpe[T](using t: TypeToken[T]) = t.tpe
    line("the identity as a document writes it, for a path or query parameter:")
    line(s"  a UUID: ${ident(m.identityJson(w.ada))}")
    line(s"  a Long: ${ident(m.identityJson(Chain(42L, "a")))}")
    line(s"  through the builder's identity: ${ident(JsonMapper.builder.access(AccessControl.permitAll).identity[Keyed](_.key).build().identityJson[Keyed]({ val d = Document(); d.key.set("k-1"); d }))}")
    line(s"  a subclass at its base class: ${ident(m.identityJson[Party](w.crew))}")
    line(s"  through an Option: ${ident(m.identityJson(Option(w.bob)))}")
    line(s"  of a reference, loaded or not: ${ident(m.identityJson(w.ticket.party.get))}, ${ident(m.identityJson(w.ticket.assignee.get))}")
    line(s"  the Type form: ${ident(m.identityJson(w.ada, tpe[Member]))}")
    check("the same as the identity written in {\"id\": ...}",
      m.identityJson(w.ada).contains(m.write(w.ada, View[Member](_.id)).asInstanceOf[Json.Obj]("id")))
    line("none:")
    line(s"  null: ${ident(m.identityJson[Member](null))}")
    line(s"  no identity yet: ${ident(m.identityJson(Draft()))}")
    line(s"  an empty reference: ${ident(m.identityJson[Ref[Member]](Ref.empty[Member]))}")
    line(s"  None: ${ident(m.identityJson[Option[Member]](None))}")
    line(s"  a class without an identity: ${ident(m.identityJson(Point(1, 2)))}")
    line(s"  a value: ${ident(m.identityJson("x"))}")
    line(s"  an object of another class: ${ident(m.identityJson(w.ada, tpe[Label]))}")
  }

/** A resolver that accepts every identity without loading its target: it answers with a reference to it (8.4). */
object Accepting extends EntityResolver:
  def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] =
    requests.map(r => Resolution.Existing(Ref[Root](r.id.asInstanceOf[java.util.UUID])))
  override def toString: String = "Accepting"

/** A codec for `Ref[Member]`, as the ORM's 1.0 writes references: the id as text. */
object RefAsText extends com.anjunar.scalaee.json.mapper.spi.JsonCodec[Ref[Member]]:
  def encode(r: Ref[Member]): Json = r.id.fold(Json.Null)(u => Json.Str(u.toString))
  def decode(j: Json): Either[String, Ref[Member]] = Left("read-only")
