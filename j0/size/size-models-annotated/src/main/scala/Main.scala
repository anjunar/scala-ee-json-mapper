package com.anjunar.scalaee.json.j0.size

import com.anjunar.scalaee.json.j0.size.model.*
import com.anjunar.scalaee.reflection.Reflection

/** A size program (docs/ARCHITECTURE.md 21.1, B-J4): the ten models and Reflection's metadata for them, no
  * mapper. What an application has before the mapper; the other programs are measured against it. size-models and
  * size-models-annotated share this source (keep them in step): the second links the annotated models.
  */
object Main:
  def main(args: Array[String]): Unit =
    Models.all().foreach { o =>
      println(Reflection.ofInstance(o).fold(s"${o.getClass.getName}: not described")(d => s"${d.name}: ${d.properties.size} properties"))
    }
