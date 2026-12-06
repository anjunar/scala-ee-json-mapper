package com.anjunar.scalaee.json

import scala.scalajs.js

/** JavaScript's number text: String(d) is ECMAScript's Number::toString, the notation the shared algorithm imitates.
  * Called for finite doubles other than zero only (String(-0) is "0"; Numbers keeps "-0").
  */
private[json] object NumbersPlatform:
  def shortest(d: Double): String = js.Dynamic.global.String(d).asInstanceOf[String]
