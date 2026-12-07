package com.anjunar.scalaee.json.size.ui

import com.anjunar.scalaee.json.size.ui.model.*

/** A size program of J6 (B-J4): the ten models on scalajs-ui's Property, no mapper; ui-json is measured against it. */
object Main:
  def main(args: Array[String]): Unit =
    Models.all().foreach(o => println(o.getClass.getName))
