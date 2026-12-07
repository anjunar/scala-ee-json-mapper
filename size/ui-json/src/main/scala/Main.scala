package com.anjunar.scalaee.json.size.ui

import scala.scalajs.js

import com.anjunar.scalaee.json.size.ui.model.*
import ui.json.JsonMapper

/** A size program of J6 (B-J4): scalajs-ui-json 1.1.7 doing what ee-mapper does, as far as it can: write a post, read it
  * back, read a group and settings, write a change (its serializer leaves unchanged holders out). It has no merge into
  * an existing object and no problems, so the comparison favours it. One method per call: its derivation expands at
  * each call, and all in one method exceeds the JVM's method size.
  */
object Main:
  def main(args: Array[String]): Unit =
    val json = writePost(Models.post())
    println(js.JSON.stringify(json))
    println(js.JSON.stringify(writePost(readPost(json))))
    val group = readGroup(js.JSON.parse("""{"name":"writers","description":"x","members":[]}"""))
    println(js.JSON.stringify(writeGroup(group)))
    println(readSettings(js.JSON.parse("""{"pageSize":200}""")).pageSize.get)
    group.description.set("y")
    println(js.JSON.stringify(writeGroup(group)))

  private def writePost(p: Post): js.Dynamic             = JsonMapper.serialize(p)
  private def readPost(j: js.Dynamic): Post              = JsonMapper.deserialize[Post](j)
  private def writeGroup(g: Group): js.Dynamic           = JsonMapper.serialize(g)
  private def readGroup(j: js.Dynamic): Group            = JsonMapper.deserialize[Group](j)
  private def readSettings(j: js.Dynamic): Settings      = JsonMapper.deserialize[Settings](j)
