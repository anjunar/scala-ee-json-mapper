package com.anjunar.scalaee.json.j0.size

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.j0.size.model.*
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.resolution.PropertyResolver

/** Two size programs (docs/ARCHITECTURE.md 21.1, B-J4, A-J6): the mapper with permitAll and no validator, as
  * the browser configures it. size-mapper links it with size/models-plain, size-annotated with size/models-annotated;
  * the same source in both (keep them in step), so that the difference is the constraint annotations alone.
  */
object Main:
  def main(args: Array[String]): Unit =
    run(JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build())

  /** What a browser page does: write a post, read it back, merge a change into a group, read settings. */
  def run(mapper: JsonMapper): Unit =
    val json = mapper.write(Models.post())
    println(json.render)
    println(mapper.write(mapper.read[Post](json)).render)
    val group  = Models.group()
    val change = mapper.prepare(Json.parse("""{"name":"writers","description":"x"}"""), group)
    change.orThrow().apply()
    println(mapper.write(group).render)
    val settings = mapper.prepareNew[Settings](Json.parse("""{"pageSize":200}"""))
    println(settings.problems.all.mkString("problems: ", "; ", ""))
