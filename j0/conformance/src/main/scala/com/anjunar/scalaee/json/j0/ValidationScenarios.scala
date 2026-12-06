package com.anjunar.scalaee.json.j0

import com.anjunar.scalaee.json.j0.model.*
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.{EntityResolver, ReferenceRequest, Resolution}
import com.anjunar.scalaee.validation.{Change, ChangeScope, Violations}
import Log.*

/** 21.1, scope 3 (A-J4): validation per object, without cascading, against one call on the root with a change tree. */
object ValidationScenarios:
  import Setup.{cascading, factory, mapper}

  private def vs(v: Violations): String =
    if v.isEmpty then "no violation" else v.all.map(x => s"${x.path.render} @${x.constraint.name}").mkString("; ")

  private def problems(pc: PreparedChange[?]): String =
    if pc.problems.isEmpty then "no problem" else pc.problems.all.map(p => s"${p.pathText} ${p.code} @${p.violation.fold("-")(_.constraint.name)}").mkString("; ")

  /** Resolves a stored customer whose stored data is invalid, and holds what the target holds. */
  final class Stored(stored: Customer) extends EntityResolver:
    def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] =
      requests.map(r => r.held.map(Resolution.Existing(_)).getOrElse(if r.id == stored.id.get then Resolution.Existing(stored) else Resolution.New))

  def run(): Unit =
    section("validation-no-cascade") {
      Ids.reset()
      val o = Order()
      val l = OrderLine(); l.quantity.set(0)
      o.lines.setAll(Seq(l))
      line(s"cascading factory, validate(order): ${vs(cascading.validator.validate(o))}")
      line(s"factory with traversal(NoCascade), validate(order): ${vs(factory.validator.validate(o))}")
      line(s"factory with traversal(NoCascade), validate(line): ${vs(factory.validator.validate(l))}")
    }

    section("validation-findings") {
      Ids.reset()
      val cust = Customer(); cust.name.set("Ada"); cust.email.set("ada@example.org")
      val stored = Customer(); stored.name.set("Old"); stored.email.set("") // stored data that is invalid
      val o = Order(); o.customer.set(Some(cust))
      val l = OrderLine(); l.quantity.set(1)
      o.lines.setAll(Seq(l))
      val m = mapper.withResolver(Stored(stored))

      line("finding 1: a change below a property without @Valid")
      val tree1 = Map("customer" -> Change.Merge(Map("name" -> Change.Set(""))))
      line(s"  one call on the root with a change tree: ${vs(cascading.validator.validateChanges(o, tree1, ChangeScope.Affected))}")
      val pc1 = m.prepare(j(s"{'customer':{'id':'${cust.id.get}','name':''}}"), o, View.all[Order], MergeOptions.default)
      line(s"  calls per object: ${problems(pc1)}")
      check("finding 1: only the calls per object report it", pc1.problems.nonEmpty)

      line("finding 2: an element merged in place is validated before the write")
      val tree2 = Map("lines" -> Change.Set(Vector(l)))
      line(s"  one call on the root with a change tree: ${vs(cascading.validator.validateChanges(o, tree2, ChangeScope.Affected))}")
      val pc2 = m.prepare(j(s"{'lines':[{'id':'${l.id.get}','quantity':0}]}"), o, View.all[Order], MergeOptions.default)
      line(s"  calls per object: ${problems(pc2)}")
      check("finding 2: only the calls per object report it", pc2.problems.nonEmpty)

      line("finding 2, second half: an existing object newly referenced under @Valid is validated whole")
      val tree2b = Map("buyer" -> Change.Set(Some(stored)))
      line(s"  one call on the root with a change tree: ${vs(cascading.validator.validateChanges(o, tree2b, ChangeScope.Affected))}")
      val pc2b = m.prepare(j(s"{'buyer':{'id':'${stored.id.get}'}}"), o, View.all[Order], MergeOptions.default)
      line(s"  calls per object: ${problems(pc2b)}; plan ${pc2b.changes.mkString(", ")}")
      check("finding 2b: stored data does not block the update", pc2b.problems.isEmpty && pc2b.changes.size == 1)

      line("finding 3: the change tree has no case for an element merged in place; the calls per object report its path")
      val pc3 = m.prepare(j(s"{'lines':[{'id':'${l.id.get}','quantity':0},{'quantity':-1}]}"), o, View.all[Order], MergeOptions.default)
      line(s"  calls per object: ${problems(pc3)}")
      check("finding 3: both elements reported at their document positions", pc3.problems.all.map(_.pathText) == Vector("/lines/0/quantity", "/lines/1/quantity"))

      line("a new root is validated whole; names are JSON names")
      val pc4 = mapper.prepareNew[Person](j("{'e_mail':'x'}"), View.all[Person], MergeOptions.default)
      line(s"  Person (no constraints): ${problems(pc4)}")
      val pc5 = mapper.prepareNew[Customer](j("{'name':''}"), View.all[Customer], MergeOptions.default)
      line(s"  Customer: ${problems(pc5)}")
      line(s"  as JSON: ${pc5.problems.toJson.render}")
    }
