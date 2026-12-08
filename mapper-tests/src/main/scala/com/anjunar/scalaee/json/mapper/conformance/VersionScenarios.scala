package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{check, j, line, outcome, section}
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl

/** 1.1 (docs/ARCHITECTURE.md 6.8; the ORM's request of 2026-12-08, its WP21): a version, declared on the builder like an
  * identity. A document never writes it; one whose version is not the current one of an existing object it writes into
  * is `stale` under every rule, so that any `prepare` refuses a client's stale document before anything is planned.
  * Called after every other scenario: it draws identities.
  */
object VersionScenarios:

  private val versioned = JsonMapper.builder.access(AccessControl.permitAll).version[Entity](_.version).build()

  private def result(c: => PreparedChange[?]): String =
    outcome {
      val change = c
      val problems = change.problems.all.map(p => s"${p.pathText} ${p.code} ${p.parameters.toSeq.sortBy(_._1).map((k, v) => s"$k=$v").mkString(",")}: ${p.message}")
      val planned  = change.changes.map(_.pathText)
      s"problems ${problems.mkString("[", "; ", "]")}, notes ${change.notes.map(_.code).mkString("[", ",", "]")}, planned ${planned.mkString("[", ",", "]")}"
    }

  private def post(version: Long): BlogPost =
    val p = BlogPost(); p.title.set("Old"); p.version.set(version); p

  def run(): Unit = section("versions") {
    line("an existing object at version 3:")
    line(s"  the same version: ${result(versioned.prepare(j("{'version': 3, 'title': 'New'}"), post(3)))}")
    line(s"  an older version: ${result(versioned.prepare(j("{'version': 2, 'title': 'New'}"), post(3)))}")
    line(s"  an older version, strict: ${result(versioned.prepare(j("{'version': 2, 'title': 'New'}"), post(3), View.all[BlogPost], MergeOptions().withRules(InputRules.strict)))}")
    line(s"  a newer version: ${result(versioned.prepare(j("{'version': 4}"), post(3)))}")
    line(s"  no version: ${result(versioned.prepare(j("{'title': 'New'}"), post(3)))}")
    line(s"  null: ${result(versioned.prepare(j("{'version': null, 'title': 'New'}"), post(3)))}")
    line(s"  a view without it, the same: ${result(versioned.prepare(j("{'version': 3, 'title': 'New'}"), post(3), View[BlogPost](_.title)))}")
    line(s"  a view without it, older: ${result(versioned.prepare(j("{'version': 2, 'title': 'New'}"), post(3), View[BlogPost](_.title)))}")
    line(s"  not a version: ${result(versioned.prepare(j("{'version': 'x'}"), post(3)))}")
    val applied = post(3)
    val _ = versioned.prepare(j("{'version': 3, 'title': 'New'}"), applied).orThrow().apply()
    line(s"  applied: title ${applied.title.get}, version ${applied.version.get}")
    check("a stale document changes nothing", { val p = post(3); val _ = versioned.prepare(j("{'version': 2, 'title': 'New'}"), p); p.title.get == "Old" })

    line("a nested object with an identity:")
    val author = User(); author.version.set(5L)
    val p      = post(3); p.author.set(Some(author))
    line(s"  its older version: ${result(versioned.prepare(j(s"{'author': {'id': '${author.id.get}', 'version': 4, 'nickName': 'x'}}"), p))}")
    line(s"  its version: ${result(versioned.prepare(j(s"{'author': {'id': '${author.id.get}', 'version': 5, 'nickName': 'x'}}"), p))}")

    line("a new object keeps its own:")
    line(s"  read: version ${outcome(versioned.read[BlogPost](j("{'version': 9, 'title': 'T'}")).version.get)}")
    val target = post(0)
    line(s"  a target declared new: ${result(versioned.prepare(j("{'version': 9, 'title': 'T'}"), target, View.all[BlogPost], MergeOptions.newTarget))}")

    line("a patch:")
    val strict = JsonMapper.builder.access(AccessControl.permitAll).version[Entity](_.version).inputRules(InputRules.strict).build()
    val patch  = strict.patch[BlogPost](j("{'version': 2, 'title': 'New'}"), View[BlogPost](_.title))
    line(s"  checked strictly without a target, the version outside the view: ${outcome(patch.json)}")
    line(s"  prepared on version 3: ${result(strict.prepare(patch, post(3)))}")
    line(s"  prepared on version 2: ${result(strict.prepare(patch, post(2)))}")

    line("without a version on the builder (1.0):")
    val plain = post(3)
    line(s"  an older version: ${result(Main.mapper.prepare(j("{'version': 2, 'title': 'New'}"), plain))}")

    line("refused at startup:")
    line(s"  a boolean: ${outcome(JsonMapper.builder.access(AccessControl.permitAll).version[Customer](_.vip).build().write(Customer()))}")
    line(s"  the identity: ${outcome(JsonMapper.builder.access(AccessControl.permitAll).version[Entity](_.id).build().write(Tag()))}")
    line(s"  a path: ${outcome(JsonMapper.builder.access(AccessControl.permitAll).version[BlogPost](_.author.get.get.version))}")
  }
