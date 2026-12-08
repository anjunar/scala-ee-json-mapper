// Scala EE JSON Mapper (docs/ARCHITECTURE.md 4.4): projectMatrix rows for the JVM and Scala.js, the Scala.js version
// the siblings build with on sbt 2.1. Scala EE Reflection's plugin, the family's 1.0.1 (its snapshot until Reflection's
// release commit; the same version as reflectionV) from the local Ivy repository until the family is on Maven Central,
// describes the mapper's annotation classes and the test models (J2).
addSbtPlugin("org.scala-js" % "sbt-scalajs" % "1.23.0")
// Signing for Maven Central, as in the siblings. The keys stay with the owner; nothing in this build signs or publishes
// on its own.
addSbtPlugin("com.github.sbt" % "sbt-pgp" % "2.4.0")
addSbtPlugin("com.anjunar" % "sbt-scala-ee-reflection" % "1.0.1-SNAPSHOT")
// J6 (21): MiMa's plug-in resolves the published release the API is compared with (project/ApiCheck.scala).
addSbtPlugin("com.typesafe" % "sbt-mima-plugin" % "1.2.1")
