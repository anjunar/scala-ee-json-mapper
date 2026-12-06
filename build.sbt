// Scala EE JSON Mapper: root build (docs/ARCHITECTURE.md 4; phase J1 of 21.2, docs/j1/report.md).
//
// Layout
//   json/         scala-ee-json: the JSON layer (5): the tree, the reader, the writer, the reader's limits; on Scala.js the
//                 seam to JavaScript values. Depends on the Scala library only (4.1). Unit tests in json/src/test (JVM and
//                 Node.js).
//   json-tests/   the JSON layer's conformance program (main sources, so that the same program is linked and run on
//                 every target, 21.3): accepted and rejected texts, limits, numbers, round trips; its golden logs in
//                 json-tests/golden/. Not published.
//   j0/           the proof of concept J0 (21.1), a build of its own; throwaway, not part of this build.
//
// Checks (root project; docs/j1/report.md has the commands and their evidence files)
//   conformanceCheck    21.3: the conformance program on the JVM, on Node.js (fastLinkJS and fullLinkJS) and as a native
//                       image (--exact-reachability-metadata, no metadata file), every log compared with its golden file.
//                       SCALA_EE_SKIP_NATIVE_IMAGE=1 leaves the native image out; SCALA_EE_UPDATE_GOLDEN=1 writes missing
//                       golden files (both read by the sbt server when it starts).
//   forbiddenApiCheck   21.3, 4.1, 4.2: the JSON layer's class files against the forbidden APIs (after a self-test of the
//                       scanner), its sources against java.lang.reflect, jakarta. and javax., and its resolved
//                       dependencies against anything but the Scala library.
//
// The Scala Next axis (4.4): SCALA_EE_SCALA_VERSION, read when the build is loaded, sets the Scala version of the whole
// build, as in the siblings. Default: 3.9.0 (LTS).

import com.jsuereth.sbtpgp.PgpKeys.gpgCommand

lazy val releaseScalaVersion = "3.9.0"

lazy val scalaV: String =
  sys.env.get("SCALA_EE_SCALA_VERSION").map(_.trim).filter(_.nonEmpty).getOrElse(releaseScalaVersion)

ThisBuild / organization         := "com.anjunar"
ThisBuild / organizationName     := "Anjunar"
ThisBuild / organizationHomepage := Some(uri("https://github.com/anjunar"))
// The metadata of the published POMs, as in the siblings: the repository's address on GitHub, its author, and the
// licence of the file LICENSE, MIT, the owner's choice for every member of the family (2026-12-05). No e-mail address is
// published.
ThisBuild / description   := "Scala EE JSON Mapper: a strict JSON layer and a JSON mapper for Scala 3 on Scala EE Reflection and Property."
ThisBuild / homepage      := Some(uri("https://github.com/anjunar/scala-ee-json-mapper"))
ThisBuild / scmInfo       := Some(ScmInfo(uri("https://github.com/anjunar/scala-ee-json-mapper"), "scm:git:https://github.com/anjunar/scala-ee-json-mapper.git"))
ThisBuild / developers    := List(Developer("anjunar", "Patrick Bittner", "", uri("https://github.com/anjunar")))
ThisBuild / licenses      := List(License.MIT)
// Maven Central as in the siblings: a release's `publishSigned` stages into target/sona-staging; the owner uploads the
// bundle. Nothing here runs without the owner.
ThisBuild / pomIncludeRepository := { _ => false }
ThisBuild / publishMavenStyle    := true
ThisBuild / publishTo := {
  if (isSnapshot.value) Some("central-snapshots" at "https://central.sonatype.com/repository/maven-snapshots/")
  else localStaging.value
}
// Signing with the owner's GnuPG: GPG_COMMAND, else the Windows default installation, else gpg on the PATH.
Global / gpgCommand := {
  val windowsDefault = file("C:/Program Files/GnuPG/bin/gpg.exe")
  sys.env.get("GPG_COMMAND")
    .orElse(if (windowsDefault.exists()) Some(windowsDefault.getAbsolutePath) else None)
    .getOrElse("gpg")
}
ThisBuild / versionScheme := Some("early-semver")
ThisBuild / scalaVersion  := scalaV
ThisBuild / scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked")

lazy val munitV = "1.2.0"

lazy val testSettings = Seq(
  libraryDependencies += "org.scalameta" %% "munit" % munitV % Test
)

lazy val json = projectMatrix
  .in(file("json"))
  .withId("scalaEeJson")
  .settings(name := "scala-ee-json")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = testSettings ++ Seq(Test / fork := true))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = testSettings)

lazy val jsonTests = projectMatrix
  .in(file("json-tests"))
  .withId("scalaEeJsonTests")
  .dependsOn(json)
  .settings(
    name                := "scala-ee-json-tests",
    publish / skip      := true,
    Compile / mainClass := Some("com.anjunar.scalaee.json.conformance.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(run / fork := true))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(scalaJSUseMainModuleInitializer := true))

// ---------------------------------------------------------------------------------------------------------------------
// Checks

lazy val conformanceCheck  = taskKey[Unit]("21.3: the JSON layer's conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with json-tests/golden/.")
lazy val forbiddenApiCheck = taskKey[Unit]("21.3, 4.1, 4.2: the JSON layer's class files, sources and dependencies.")

lazy val root = project
  .in(file("."))
  .aggregate((json.projectRefs ++ jsonTests.projectRefs)*)
  .settings(
    name           := "scala-ee-json-mapper",
    publish / skip := true,
    conformanceCheck := Def.uncached {
      val conv    = fileConverter.value
      val jvmCp   = (jsonTests.jvm(scalaV) / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _       = (jsonTests.js(scalaV) / Compile / fastLinkJS).value
      val fastDir = (jsonTests.js(scalaV) / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val _       = (jsonTests.js(scalaV) / Compile / fullLinkJS).value
      val fullDir = (jsonTests.js(scalaV) / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      Conformance.run(
        jvmCp,
        "com.anjunar.scalaee.json.conformance.Main",
        Seq("js-fastLinkJS" -> fastDir / "main.js", "js-fullLinkJS" -> fullDir / "main.js"),
        sys.env.get("SCALA_EE_SKIP_NATIVE_IMAGE").isEmpty,
        (ThisBuild / baseDirectory).value / "json-tests" / "golden",
        (ThisBuild / baseDirectory).value / "target" / "j1" / "conformance",
        streams.value.log
      )
    },
    forbiddenApiCheck := Def.uncached {
      val _    = (json.jvm(scalaV) / Compile / compile).value
      val __   = (jsonTests.jvm(scalaV) / Compile / compile).value
      val out  = (ThisBuild / baseDirectory).value / "target" / "j1"
      val log  = streams.value.log
      val fc   = fileConverter.value
      // The scanner's self-test: the conformance program prints, which the rules forbid.
      ForbiddenApiScan.run((jsonTests.jvm(scalaV) / Compile / classDirectory).value, out / "forbidden-api-scan-selftest.txt", log,
        selfTest = true, subject = "the conformance program's class files", own = "com/anjunar/scalaee/json/")
      ForbiddenApiScan.run((json.jvm(scalaV) / Compile / classDirectory).value, out / "forbidden-api-scan.txt", log)
      SourceScan.run(
        Seq((ThisBuild / baseDirectory).value / "json" / "src" / "main"),
        (json.jvm(scalaV) / Compile / dependencyClasspath).value.map(e => fc.toPath(e.data).toFile),
        (json.js(scalaV) / Compile / dependencyClasspath).value.map(e => fc.toPath(e.data).toFile),
        out / "source-and-dependency-scan.txt",
        log
      )
    }
  )
