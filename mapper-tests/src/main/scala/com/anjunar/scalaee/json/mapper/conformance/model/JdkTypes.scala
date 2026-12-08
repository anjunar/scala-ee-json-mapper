package com.anjunar.scalaee.json.mapper.conformance.model

// The JDK types the Anjunar Stack's models bind (1.1, the plan's A-J2; docs/ARCHITECTURE.md 6.4): java.math's numbers,
// java.net.URI, java.util.Optional, boxed Java values, which may be null, and arrays other than bytes, of primitives,
// strings and a described class. java.util.Locale exists on the JVM only (Scala.js's library has none), so MapperSuite
// tests it there, not this program, whose log is the same on every platform.

final class JdkTypes(
    var decimal: java.math.BigDecimal = new java.math.BigDecimal("12.50"),
    var integer: java.math.BigInteger = new java.math.BigInteger("123456789012345678901234567890"),
    var uri: java.net.URI = new java.net.URI("https://example.org/a?b=c#d"),
    var relative: java.net.URI = new java.net.URI("../x"),
    var optional: java.util.Optional[String] = java.util.Optional.of("x"),
    var absent: java.util.Optional[Point] = java.util.Optional.empty[Point](),
    var count: java.lang.Integer = Integer.valueOf(3),
    var missing: java.lang.Long = null,
    var ratio: java.lang.Double = java.lang.Double.valueOf(0.5),
    var flag: java.lang.Boolean = java.lang.Boolean.TRUE,
    var letter: java.lang.Character = Character.valueOf('x'),
    var ints: Array[Int] = Array(1, 2, 3),
    var longs: Array[Long] = Array(9007199254740993L),
    var names: Array[String] = Array("a", "b"),
    var points: Array[Point] = Array(Point(1, 2), Point(3, 4)),
    var none: Array[Double] = Array.empty[Double]
)

/** An immutable class with the same types as constructor parameters: `read` creates it, a merge cannot (6.6). */
final case class JdkValues(decimal: java.math.BigDecimal, uri: java.net.URI, maybe: java.util.Optional[Int], tags: Array[String])
