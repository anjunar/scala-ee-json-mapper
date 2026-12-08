package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, outcome, resolver, section}
import com.anjunar.scalaee.json.mapper.conformance.PilotScenarios.show
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.reflection.Reflection

/** 1.1's names and exclusions per member on the builder (docs/ARCHITECTURE.md 6.9, 15.2; the Anjunar Stack plan's
  * A-J3): what `@JsonProperty` and `@JsonIgnore` say, said for classes one cannot annotate.
  */
object MemberRuleScenarios:

  private def builder =
    JsonMapper.builder.properties(resolver).access(AccessControl.permitAll)

  def run(): Unit = section("member-rules") {
    val m = builder
      .bind[RestLink](_.name(_.href, "url").ignore(_.internal))
      .bind[UserLogin](_.name(_.login, "user").ignoreOnOutput(_.secret).ignoreOnInput(_.note).name(_.display, "display"))
      .bind[AdminLogin](_.name(_.login, "admin"))
      .bind[Renamed](_.name(_.name, "label"))
      .build()
    for b <- Seq(m.bindingOf[RestLink], m.bindingOf[UserLogin], m.bindingOf[AdminLogin], m.bindingOf[Renamed]) do line(b.describe)

    line("write:")
    line(s"  ${m.write(RestLink("self", "/posts/1", "cache-key")).render}")
    val ann = UserLogin("ann", "s3cret", "new")
    line(s"  ${m.write(ann).render}")
    val root = AdminLogin(2); root.login = "root"
    line(s"  ${m.write(root).render}")
    line(s"  ${m.write[UserLogin](root).render}")
    line(s"  ${m.write(Renamed("x", 2)).render}")

    line("read:")
    line(s"  ${m.write(m.read[RestLink](j("{'rel': 'next', 'url': '/posts/2'}"))).render}")
    show(m.prepareNew[RestLink](j("{'rel': 'next', 'url': '/posts/2', 'internal': 'x', 'href': '/old'}")))
    show(m.prepare(j("{'user': 'bob', 'secret': 'pw', 'note': 'n', 'display': '@bob'}"), ann))
    show(m.prepare(j("{'admin': 'boss', 'user': 'u', 'level': 3}"), root))
    line(s"  strict: ${outcome(m.prepare(j("{'note': 'n'}"), ann, View.all[UserLogin], MergeOptions.default.withRules(InputRules.strict)).orThrow())}")

    line("names for validation and schemas:")
    line(s"  memberNames: ${m.memberNames.name(Reflection.of[RestLink], "href")}, ${m.memberNames.name(Reflection.of[AdminLogin], "login")}")
    line(s"  ${m.schema[UserLogin].render}")

    line("the same classes without rules:")
    line(s"  ${Main.mapper.write(RestLink("self", "/posts/1", "cache-key")).render}")

    line("mistakes:")
    line(s"  a name for a member that is not bound: ${outcome(builder.bind[UserLogin](_.name(_.secret, "pw").ignore(_.secret)).build().bindingOf[UserLogin])}")
    line(s"  two members, one name: ${outcome(builder.bind[RestLink](_.name(_.href, "rel")).build().bindingOf[RestLink])}")
    line(s"  the type key as a name: ${outcome(builder.bind[RestLink](_.name(_.rel, "@type")).build().bindingOf[RestLink])}")
    line(s"  an empty name: ${outcome(builder.bind[RestLink](_.name(_.rel, "")))}")
    check("a lazy val or def is opted in by a name", m.bindingOf[UserLogin].property("display").exists(p => !p.input))
  }
