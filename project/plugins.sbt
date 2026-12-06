// Scala EE JSON Mapper (docs/ARCHITECTURE.md 4.4): projectMatrix rows for the JVM and Scala.js, the Scala.js version
// the siblings build with on sbt 2.1. Scala EE Reflection's plugin joins in J2, with the mapper.
addSbtPlugin("org.scala-js" % "sbt-scalajs" % "1.23.0")
// Signing for Maven Central, as in the siblings. The keys stay with the owner; nothing in this build signs or publishes
// on its own.
addSbtPlugin("com.github.sbt" % "sbt-pgp" % "2.4.0")
