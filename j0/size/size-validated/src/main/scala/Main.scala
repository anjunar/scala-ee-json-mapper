package com.anjunar.scalaee.json.j0.size

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.j0.size.model.*
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.validation.ValidatorFactory

/** A size program (docs/ARCHITECTURE.md 21.1, B-J4): the mapper with a validator on size/models-annotated, the
  * factory built with traversal(NoCascade) as 10.3 asks. `run` is size-mapper's, copied: keep them in step.
  */
object Main:
  def main(args: Array[String]): Unit =
    val resolver = new PropertyResolver
    val builder  = JsonMapper.builder.properties(resolver).access(AccessControl.permitAll)
    val factory  = ValidatorFactory.builder.valueAccess(PropertyValues(resolver)).traversal(NoCascade).names(builder.propertyNames).build()
    run(builder.validation(factory.validator).build())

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
