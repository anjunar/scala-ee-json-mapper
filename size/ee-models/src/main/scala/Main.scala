package com.anjunar.scalaee.json.size

import com.anjunar.scalaee.json.size.model.*
import com.anjunar.scalaee.reflection.Reflection

/** A size program of J6 (B-J4), J0's size-models: the ten models and Reflection's metadata for them, no mapper. What an
  * application has before the mapper; ee-mapper is measured against it.
  */
object Main:
  def main(args: Array[String]): Unit =
    Models.all().foreach { o =>
      println(Reflection.ofInstance(o).fold(s"${o.getClass.getName}: not described")(d => s"${d.name}: ${d.properties.size} properties"))
    }
