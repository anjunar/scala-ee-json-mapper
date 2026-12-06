package com.anjunar.scalaee.json

import java.math.{BigDecimal as JBigDecimal, MathContext, RoundingMode}

/** The JVM's number text: the JDK's shortest digits (Double.toString, Schubfach since JDK 19) in ECMAScript's notation.
  * The J0 bench found it 18 times faster than the shared algorithm (Numbers.exactDouble), with the same text on a
  * million doubles. One rule differs: where one digit is enough, Double.toString may still give two when a two-digit
  * decimal is closer (4.9E-324); ECMAScript takes the shortest, so a two-digit result is checked against one digit.
  */
private[json] object NumbersPlatform:
  def shortest(d: Double): String =
    val jdk = new JBigDecimal(java.lang.Double.toString(d)).stripTrailingZeros
    val v =
      if jdk.precision == 2 then
        val one = new JBigDecimal(d).round(new MathContext(1, RoundingMode.HALF_EVEN))
        if java.lang.Double.parseDouble(one.toString) == d then one else jdk
      else jdk
    Numbers.notation(v)
