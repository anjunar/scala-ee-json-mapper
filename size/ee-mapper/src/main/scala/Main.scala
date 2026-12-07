package com.anjunar.scalaee.json.size

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.json.size.model.*
import com.anjunar.scalaee.property.resolution.PropertyResolver

/** A size program of J6 (B-J4): the mapper with permitAll and no validator, as the browser configures it (11.4), doing
  * what a page does: write a post, read it back, merge a change into a group, read settings, track a change. The same
  * steps as ui-json, on scalajs-ui-json.
  */
object Main:
  def main(args: Array[String]): Unit =
    val mapper = JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build()
    val json   = mapper.write(Models.post())
    println(json.render)
    println(mapper.write(mapper.read[Post](json)).render)
    val group  = Models.group()
    val change = mapper.prepare(Json.parse("""{"name":"writers","description":"x"}"""), group)
    change.orThrow().apply()
    println(mapper.write(group).render)
    val settings = mapper.prepareNew[Settings](Json.parse("""{"pageSize":200}"""))
    println(settings.problems.all.mkString("problems: ", "; ", ""))
    val tracked = mapper.track(group, View.all[Group])
    group.description.set("y")
    println(tracked.changes.render)
