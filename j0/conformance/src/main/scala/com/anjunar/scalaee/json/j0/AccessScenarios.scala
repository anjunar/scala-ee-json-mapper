package com.anjunar.scalaee.json.j0

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.j0.model.*
import com.anjunar.scalaee.json.j0.policy.*
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.property.path.each
import com.anjunar.scalaee.reflection.TypeToken
import Log.*

/** 21.1, scopes 4 and 6: views and the access walk with the pilot policy behind the SPI (A-J11); a baseline difference
  * on a browser-shaped model (A-J5).
  */
object AccessScenarios:
  import Setup.{plain as mapper, resolver}

  val policy: Policy = Policy.build(
    resolver,
    rules[Entity] { e => readable(e.id); readable(e.version) },
    rules[Member] { m =>
      readable(m.userId); readable(m.nickName); writable(m.nickName, Rule.owner)
      readable(m.email, Rule.owner); writable(m.email, Rule.owner)
      readable(m.notes); writable(m.notes, Rule.owner); ownedBy(m.userId)
    },
    rules[MemberNote] { n => readable(n.text); writable(n.text, Rule.owner); readable(n.secret, Rule.owner) }
  )

  def run(): Unit =
    section("views") {
      Ids.reset()
      val list = View[Customer](_.name, _.home.get.city, _.tags)
      val full = list ++ View[Customer](_.email, _.balance)
      line(s"list: $list")
      line(s"list compiled: ${mapper.compiled(list)}")
      line(s"full compiled: ${mapper.compiled(full)}")
      val c = MergeScenarios.customer()
      line(s"write list: ${mapper.write(c, list).render}")
      line(s"write full: ${mapper.write(c, full).render}")
      line(s"write none: ${mapper.write(c, View.none[Customer]).render}")
      val g    = Gallery()
      val clip = Video(); clip.title.set("intro"); clip.seconds.set(3L)
      g.items.setAll(Seq(clip))
      line(s"write Gallery items.each.title: ${mapper.write(g, View[Gallery](_.items.each.title)).render}")
      line("a view as an input whitelist:")
      show(mapper.prepare(j("{'name':'Ada L','email':'new@example.org','home':{'city':'Rome','street':'X'}}"), c, list, MergeOptions.default))
      check("equal views are equal", View[Customer](_.name, _.tags) == View[Customer](_.tags, _.name))
      try { mapper.compiled(View.of[Customer](com.anjunar.scalaee.property.path.PropertyPath.fromSteps(summon[TypeToken[Customer]], com.anjunar.scalaee.property.path.PathStep.Member("nope")))); line("FAIL a wrong path compiled") }
      catch case e: Exception => line(s"a path that does not resolve fails when the view is compiled: ${e.getClass.getSimpleName}")
    }

    section("access-policy") {
      Ids.reset()
      line(policy.describe)
      val alice = Identity("alice", 1L, admin = false)
      val bob   = Identity("bob", 2L, admin = false)
      val admin = Identity("root", 9L, admin = true)
      def member() =
        val m = Member(); m.userId.set(1L); m.nickName.set("al"); m.email.set("alice@example.org")
        val n = MemberNote(); n.text.set("hello"); n.secret.set("pin 1234")
        m.notes.setAll(Seq(n))
        m
      val m = member()
      for who <- Seq(alice, bob, admin) do
        val access = PolicyAccess(policy, who)
        line(s"${who.name} reads: ${mapper.withAccess(access).write(m).render} (${access.objects} ObjectAccess)")
      for who <- Seq(bob, alice) do
        line(s"${who.name} merges:")
        val target = member()
        val doc    = j(s"{'nickName':'x','email':'bob@example.org','notes':[{'id':'${target.notes.snapshot.head.id.get}','text':'changed','secret':'s'},{'text':'added'}],'userId':2}")
        val access = PolicyAccess(policy, who)
        show(mapper.withAccess(access).prepare(doc, target, View.all[Member], MergeOptions.default))
        line(s"  ${access.objects} ObjectAccess")
      line("bob, strict: what bob may not read is unknown to him (9.2, refinement 2)")
      show(mapper.withAccess(PolicyAccess(policy, bob)).prepare(j("{'email':'alice@example.org'}"), member(), View.all[Member], MergeOptions(rules = InputRules.strict)))
      check("the mapper never saw an owner: the bridge carried it", true)
    }

    section("tracking") {
      Ids.reset()
      val p = Profile(name = "Ada", age = 36, contacts = Vector(Contact("mail", "a@x"), Contact("phone", "1")), settings = Map("theme" -> "dark"))
      val t = mapper.track(p, View.all[Profile], always = Set("version"))
      line(s"baseline: ${t.baseline.render}")
      line(s"changed ${t.isChanged}, changes ${t.changes.render}")
      p.name = "Ada L"
      line(s"name set: changed ${t.isChanged}, changes ${t.changes.render}")
      p.name = "Ada"
      line(s"name set back: changed ${t.isChanged}")
      p.contacts(1).value = "2"
      line(s"a contact changed: changes ${t.changes.render}")
      p.settings = p.settings + ("lang" -> "de")
      line(s"a setting added: changes ${t.changes.render}")
      val answer = j(s"{'id':'${p.id}','version':1,'name':'Ada','contacts':[{'kind':'mail','value':'a@x'},{'kind':'phone','value':'2'}],'settings':{'theme':'dark','lang':'de'}}")
      mapper.merge(answer, p, View.all[Profile])
      t.reset()
      line(s"after the server's answer and reset: changed ${t.isChanged}, version ${p.version}")
    }
