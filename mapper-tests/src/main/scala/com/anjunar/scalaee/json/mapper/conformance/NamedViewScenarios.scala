package com.anjunar.scalaee.json.mapper.conformance

import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.conformance.Main.{blog, check, j, line, mapper, outcome, resolver, section}
import com.anjunar.scalaee.json.mapper.conformance.PilotScenarios.show
import com.anjunar.scalaee.json.mapper.conformance.model.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.path.{each, PathStep, PropertyPath}
import com.anjunar.scalaee.reflection.{Reflection, TypeToken}

/** 1.1's views by name, by default and mounted (docs/ARCHITECTURE.md 7.2 rule 10, 7.3; the Anjunar Stack plan's A-J4):
  * what the application's named entity graphs and their `@EntityGraph("name")` uses become.
  */
object NamedViewScenarios:
  private val userSummary = View[User](_.nickName)
  private val tagLabel    = View[Tag](_.label)
  private val postList    = View[BlogPost](_.title).mount(_.author, userSummary).mount(_.tags.each, tagLabel)
  private val postFull    = postList ++ View[BlogPost](_.content)

  def run(): Unit = section("named-views") {
    val (u, p1, _) = blog()

    line("mount: a view below a position, as an entity graph's subgraph:")
    line(s"  $postList")
    line(s"  ${mapper.write(p1, postList).render}")
    check(
      "the same as the paths written out",
      mapper.write(p1, postList) == mapper.write(p1, View[BlogPost](_.title, _.author.get.get.nickName, _.tags.each.label))
    )
    check("at gives the mounted view back", postList.at(PropertyPath[BlogPost](_.tags.each)) == tagLabel)
    val bare = View[BlogPost](_.title).mount(_.author, View.none[User])
    line(s"  View.none mounted: $bare")
    line(s"    ${mapper.write(p1, bare).render}")
    line(s"  View.all mounted: ${mapper.write(p1, View[BlogPost](_.title).mount(_.author, View.all[User])).render}")
    line(s"  mounted twice: ${View[User](_.nickName).mount(_.posts.each, View[BlogPost](_.title).mount(_.tags.each, tagLabel))}")
    line(s"    ${mapper.write(u, View[User](_.nickName).mount(_.posts.each, View[BlogPost](_.title).mount(_.tags.each, tagLabel))).render}")
    line("  on input, the same whitelist:")
    show(mapper.prepare(j(s"{'title': 'T', 'content': 'C', 'author': {'id': '${u.id.get}', 'nickName': 'ann', 'email': 'x'}}"), p1, postList))

    line("names:")
    val m = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll)
      .view("BlogPost.list", postList)
      .view("BlogPost.full", postFull)
      .defaultView(postList)
      .defaultView(userSummary)
      .build()
    line(s"  ${m.views.keys.mkString(", ")}")
    line(s"  ${m.write(p1, m.view[BlogPost]("BlogPost.full")).render}")
    line(s"  a name the builder did not give: ${outcome(m.view[BlogPost]("BlogPost.graph"))}")
    line(s"  a view of another class: ${outcome(m.view[User]("BlogPost.full"))}")
    line(s"  a name given twice: ${outcome(JsonMapper.builder.view("a", postList).view("a", postFull))}")

    line("defaults, for calls that name no view:")
    line(s"  ${m.write(p1).render}")
    line(s"  ${m.write(u).render}")
    line(s"  through a collection: ${m.write(Seq(p1)).render}")
    line(s"  a class without one: ${m.write(p1.tags(0)).render}")
    line(s"  View.all named: ${m.write(p1, View.all[BlogPost]).render}")
    check("defaultView answers", m.defaultView[BlogPost] == postList && m.defaultView[Tag].isAll)
    line("  on input:")
    show(m.prepare(j("{'title': 'T', 'content': 'C'}"), p1))
    line(s"  schema: ${m.schema[User].render}")
    line(s"  preload: ${outcome { m.preload(Reflection.of[BlogPost]); "no error" }}")
    val broken = outcome {
      JsonMapper.builder.properties(resolver).access(AccessControl.permitAll)
        .view("broken", View.of[BlogPost](PropertyPath.fromSteps[BlogPost](summon[TypeToken[BlogPost]], PathStep.Member("nope"))))
        .build().preload(Reflection.of[BlogPost]); "no error"
    }
    line(s"  preload with a named view that does not resolve: $broken")
  }

  /** 1.1: the forms that take a `Type` refuse a view of another class (15.1; Scala EE JAX-RS's XR-RS3, its C45). */
  def roots(): Unit = section("view-roots") {
    val (u, p1, _) = blog()
    def tpe[T](using t: TypeToken[T]) = t.tpe
    val title = p1.title.get

    line("the class written, a base class of it, through a collection, an Option or a map:")
    line(s"  ${outcome(mapper.write(p1, tpe[BlogPost], postList, WriteOptions.default))}")
    line(s"  ${outcome(mapper.write(p1, tpe[BlogPost], View[Entity](_.id), WriteOptions.default))}")
    line(s"  ${outcome(mapper.write(Seq(p1), tpe[Seq[BlogPost]], View[BlogPost](_.title), WriteOptions.default))}")
    line(s"  ${outcome(mapper.write(Some(p1), tpe[Option[BlogPost]], View[BlogPost](_.title), WriteOptions.default))}")
    line(s"  ${outcome(mapper.write(Map("a" -> u), tpe[Map[String, User]], userSummary, WriteOptions.default))}")
    line(s"  a root that holds no described class is not compared: ${outcome(mapper.write(Map("a" -> 1), tpe[Map[String, Int]], View.all[Int], WriteOptions.default))}")

    line("a view of another class, refused before anything is read or written:")
    line(s"  write: ${outcome(mapper.write(p1, tpe[BlogPost], userSummary, WriteOptions.default))}")
    line(s"  a subclass's view at its base: ${outcome(mapper.write(p1, tpe[Entity], postList, WriteOptions.default))}")
    line(s"  through a collection: ${outcome(mapper.write(Seq(u), tpe[Seq[User]], postList, WriteOptions.default))}")
    line(s"  required: ${outcome(mapper.write(p1, tpe[BlogPost], postList, WriteOptions.default.withRequired(userSummary)))}")
    line(s"  prepareNew: ${outcome(mapper.prepareNew(j("{'title': 'T'}"), tpe[BlogPost], userSummary, MergeOptions.default))}")
    line(s"  prepare: ${outcome(mapper.prepare(j("{'title': 'T'}"), p1, tpe[BlogPost], userSummary, MergeOptions.default))}")
    line(s"  patch: ${outcome(mapper.patch(j("{'title': 'T'}"), tpe[BlogPost], userSummary))}")
    line(s"  track, always: ${outcome(mapper.track(p1, tpe[BlogPost], postList, userSummary))}")
    line(s"  schema, required: ${outcome(mapper.schema(tpe[BlogPost], postList, SchemaFor.Output, userSummary))}")
    line(s"  reach: ${outcome(mapper.reach(tpe[BlogPost], userSummary))}")
    check("nothing was written", p1.title.get == title)
    check("the typed forms, whose view is of their class, are not affected", mapper.write(p1, postList) == mapper.write(p1, tpe[BlogPost], postList, WriteOptions.default))
  }
