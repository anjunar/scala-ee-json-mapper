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

// The mapper (phase J2 on): Scala EE Reflection 1.0.0 and Property 1.0.0-SNAPSHOT from the local Ivy repository until
// the family is on Maven Central (4.4). Reflection's plugin describes only the classes that carry @reflect here: the
// mapper's annotation classes (6.9), so that a member's annotation is read as a typed instance.
lazy val reflectionV = "1.0.0"
lazy val propertyV   = "1.0.0-SNAPSHOT"

lazy val mapper = projectMatrix
  .in(file("mapper"))
  .withId("scalaEeJsonMapper")
  .dependsOn(json)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name            := "scala-ee-json-mapper",
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-reflection-api"      % reflectionV,
      "com.anjunar" %% "scala-ee-property"            % propertyV,
      "com.anjunar" %% "scala-ee-property-path"       % propertyV,
      "com.anjunar" %% "scala-ee-property-resolution" % propertyV
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = testSettings)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = testSettings)

// Validation per object on Scala EE Validation (phase J4; 4.1, 10, 13.1): the non-cascading policy, JSON names for
// violation paths, violations as problems, constraints in schemas. Validation 1.0.0-SNAPSHOT, core and -property, from
// the local Ivy repository until the family is on Maven Central (published there with the owner's OK, 2026-12-06).
lazy val validationV = "1.0.0-SNAPSHOT"

lazy val mapperValidation = projectMatrix
  .in(file("mapper-validation"))
  .withId("scalaEeJsonMapperValidation")
  .dependsOn(mapper)
  .settings(
    name := "scala-ee-json-mapper-validation",
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-validation"          % validationV,
      "com.anjunar" %% "scala-ee-validation-property" % validationV
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

// Codecs for java.time (phase J4; 4.1, 6.4): ISO 8601 strings, as Validation's -time holds the temporal constraints. On
// Scala.js through scala-java-time, without the time-zone database, which an application adds when it needs zones.
lazy val scalaJavaTime = "io.github.cquiroz" %% "scala-java-time" % "2.6.0"

lazy val mapperTime = projectMatrix
  .in(file("mapper-time"))
  .withId("scalaEeJsonMapperTime")
  .dependsOn(mapper)
  .settings(name := "scala-ee-json-mapper-time")
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(libraryDependencies += scalaJavaTime))

// The mapper's conformance program (21.3): models described by Reflection's plugin, as an application's are; scenarios
// for bindings, forms, views, write, access, schemas and every startup error of 6.10; golden logs in
// mapper-tests/golden/. Not published.
lazy val mapperTests = projectMatrix
  .in(file("mapper-tests"))
  .withId("scalaEeJsonMapperTests")
  .dependsOn(mapper, mapperValidation, mapperTime)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name                := "scala-ee-json-mapper-tests",
    publish / skip      := true,
    reflectionInclude   := Seq("com.anjunar.scalaee.json.mapper.conformance.model.**"),
    Compile / mainClass := Some("com.anjunar.scalaee.json.mapper.conformance.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = testSettings ++ Seq(run / fork := true))
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = testSettings ++ Seq(
      scalaJSUseMainModuleInitializer := true,
      // The zones of the time scenarios (Europe/Berlin), which scala-java-time leaves to the application.
      libraryDependencies += "io.github.cquiroz" %% "scala-java-time-tzdb" % "2.6.0"
    )
  )

// The CDI modules (phase J5; 4.1, 16.3): Scala EE CDI 1.0.0-SNAPSHOT from the local Ivy repository until the family is
// published together (4.4). -cdi makes the mapper a bean built from beans; -validation-cdi adds the validator from
// Validation's factory and the JSON names for it, without depending on scala-ee-validation-cdi.
lazy val cdiV = "1.0.0-SNAPSHOT"

lazy val mapperCdi = projectMatrix
  .in(file("mapper-cdi"))
  .withId("scalaEeJsonMapperCdi")
  .dependsOn(mapper)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name            := "scala-ee-json-mapper-cdi",
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies += "com.anjunar" %% "scala-ee-cdi-api" % cdiV,
    // Client proxies for traits are generated at build time only, and for a registered shape of a described trait (CDI
    // 7.2, Refl. 11.4): an access control or resolver that a producer makes request-scoped (A-J9). The mapper bean is
    // @Singleton and needs none (16.3).
    reflectionProxyShapes ++= Seq(
      Seq("com.anjunar.scalaee.json.mapper.spi.AccessControl"),
      Seq("com.anjunar.scalaee.json.mapper.spi.EntityResolver")
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

lazy val mapperValidationCdi = projectMatrix
  .in(file("mapper-validation-cdi"))
  .withId("scalaEeJsonMapperValidationCdi")
  .dependsOn(mapperCdi, mapperValidation)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name            := "scala-ee-json-mapper-validation-cdi",
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies += "com.anjunar" %% "scala-ee-cdi-api" % cdiV
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

// The CDI modules' conformance program (21.3, A-J9): deployments in CDI's test kit, with scala-ee-validation-cdi (published
// to ~/.ivy2/local from Validation's master with the owner's OK, 2026-12-06); golden logs in mapper-cdi-tests/golden/.
// Every class is described (CDI 4.8: test suites run under ReflectionScope.All). Not published.
lazy val mapperCdiTests = projectMatrix
  .in(file("mapper-cdi-tests"))
  .withId("scalaEeJsonMapperCdiTests")
  .dependsOn(mapperCdi, mapperValidationCdi)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name           := "scala-ee-json-mapper-cdi-tests",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-cdi-runtime"    % cdiV,
      "com.anjunar" %% "scala-ee-cdi-testkit"    % cdiV,
      "com.anjunar" %% "scala-ee-validation-cdi" % validationV
    ),
    Compile / mainClass := Some("com.anjunar.scalaee.json.mapper.cdi.tests.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(run / fork := true))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(scalaJSUseMainModuleInitializer := true))

// The Property Policy's bridge (phase J5b; 11.6, PP 11.2): AccessControl on a policy session. The policy
// (scala-ee-property-policy 1.0.0-SNAPSHOT, a module of scala-ee-property) from the local Ivy repository, published from
// Property's 6307966 with the owner's OK (2026-12-06).
lazy val mapperPolicy = projectMatrix
  .in(file("mapper-policy"))
  .withId("scalaEeJsonMapperPolicy")
  .dependsOn(mapper)
  .settings(
    name                := "scala-ee-json-mapper-policy",
    libraryDependencies += "com.anjunar" %% "scala-ee-property-policy" % propertyV
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

// The bridge's conformance program (21.3, 11.6, A-J11): a model with the application's kinds of rules, a policy, callers;
// golden logs in mapper-policy-tests/golden/. Not published.
lazy val mapperPolicyTests = projectMatrix
  .in(file("mapper-policy-tests"))
  .withId("scalaEeJsonMapperPolicyTests")
  .dependsOn(mapperPolicy)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name                := "scala-ee-json-mapper-policy-tests",
    publish / skip      := true,
    reflectionInclude   := Seq("com.anjunar.scalaee.json.mapper.policy.tests.model.**"),
    Compile / mainClass := Some("com.anjunar.scalaee.json.mapper.policy.tests.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(run / fork := true))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(scalaJSUseMainModuleInitializer := true))

// The budgets of 18.2 on HotSpot (B-J1, B-J3, B-J6): write against json-mapper 1.2.0, allocation per property, preload.
// JVM only, not published.
lazy val mapperBench = project
  .in(file("mapper-bench"))
  .dependsOn(mapper.jvm(scalaV))
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name                := "scala-ee-json-mapper-bench",
    publish / skip      := true,
    reflectionInclude   := Seq("com.anjunar.scalaee.json.mapper.bench.model.**"),
    libraryDependencies += "com.anjunar" %% "json-mapper-core" % "1.2.0",
    Compile / mainClass := Some("com.anjunar.scalaee.json.mapper.bench.Bench"),
    run / fork          := true,
    run / javaOptions ++= Seq("-Xmx2g", "-Dstdout.encoding=UTF-8")
  )

// ---------------------------------------------------------------------------------------------------------------------
// Checks

lazy val conformanceCheck  = taskKey[Unit]("21.3: the JSON layer's conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with json-tests/golden/.")
lazy val mapperConformanceCheck = taskKey[Unit]("21.2, 21.3: the mapper's conformance program (J2 on) on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with mapper-tests/golden/.")
lazy val cdiConformanceCheck = taskKey[Unit]("16.3, 21.3, A-J9: the CDI modules' conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with mapper-cdi-tests/golden/.")
lazy val policyConformanceCheck = taskKey[Unit]("11.6, 21.3, A-J11: the policy bridge's conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with mapper-policy-tests/golden/.")
lazy val forbiddenApiCheck = taskKey[Unit]("21.3, 4.1, 4.2: the JSON layer's class files, sources and dependencies.")

lazy val root = project
  .in(file("."))
  .aggregate((json.projectRefs ++ jsonTests.projectRefs ++ mapper.projectRefs ++ mapperValidation.projectRefs ++ mapperTime.projectRefs ++ mapperTests.projectRefs ++ mapperCdi.projectRefs ++ mapperValidationCdi.projectRefs ++ mapperCdiTests.projectRefs ++ mapperPolicy.projectRefs ++ mapperPolicyTests.projectRefs :+ (mapperBench: ProjectReference))*)
  .settings(
    name           := "scala-ee-json-mapper-root",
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
    mapperConformanceCheck := Def.uncached {
      val conv    = fileConverter.value
      val jvmCp   = (mapperTests.jvm(scalaV) / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _       = (mapperTests.js(scalaV) / Compile / fastLinkJS).value
      val fastDir = (mapperTests.js(scalaV) / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val _       = (mapperTests.js(scalaV) / Compile / fullLinkJS).value
      val fullDir = (mapperTests.js(scalaV) / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      Conformance.run(
        jvmCp,
        "com.anjunar.scalaee.json.mapper.conformance.Main",
        Seq("js-fastLinkJS" -> fastDir / "main.js", "js-fullLinkJS" -> fullDir / "main.js"),
        sys.env.get("SCALA_EE_SKIP_NATIVE_IMAGE").isEmpty,
        (ThisBuild / baseDirectory).value / "mapper-tests" / "golden",
        (ThisBuild / baseDirectory).value / "target" / "j2" / "conformance",
        streams.value.log,
        "Mapper conformance check (docs/ARCHITECTURE.md 21.2, 21.3): one program, its log per scenario compared with the golden files"
      )
    },
    cdiConformanceCheck := Def.uncached {
      val conv    = fileConverter.value
      val jvmCp   = (mapperCdiTests.jvm(scalaV) / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _       = (mapperCdiTests.js(scalaV) / Compile / fastLinkJS).value
      val fastDir = (mapperCdiTests.js(scalaV) / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val _       = (mapperCdiTests.js(scalaV) / Compile / fullLinkJS).value
      val fullDir = (mapperCdiTests.js(scalaV) / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      Conformance.run(
        jvmCp,
        "com.anjunar.scalaee.json.mapper.cdi.tests.Main",
        Seq("js-fastLinkJS" -> fastDir / "main.js", "js-fullLinkJS" -> fullDir / "main.js"),
        sys.env.get("SCALA_EE_SKIP_NATIVE_IMAGE").isEmpty,
        (ThisBuild / baseDirectory).value / "mapper-cdi-tests" / "golden",
        (ThisBuild / baseDirectory).value / "target" / "j5" / "conformance",
        streams.value.log,
        "CDI conformance check (docs/ARCHITECTURE.md 16.3, 21.3, A-J9): one program, its log per scenario compared with the golden files"
      )
    },
    policyConformanceCheck := Def.uncached {
      val conv    = fileConverter.value
      val jvmCp   = (mapperPolicyTests.jvm(scalaV) / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _       = (mapperPolicyTests.js(scalaV) / Compile / fastLinkJS).value
      val fastDir = (mapperPolicyTests.js(scalaV) / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val _       = (mapperPolicyTests.js(scalaV) / Compile / fullLinkJS).value
      val fullDir = (mapperPolicyTests.js(scalaV) / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      Conformance.run(
        jvmCp,
        "com.anjunar.scalaee.json.mapper.policy.tests.Main",
        Seq("js-fastLinkJS" -> fastDir / "main.js", "js-fullLinkJS" -> fullDir / "main.js"),
        sys.env.get("SCALA_EE_SKIP_NATIVE_IMAGE").isEmpty,
        (ThisBuild / baseDirectory).value / "mapper-policy-tests" / "golden",
        (ThisBuild / baseDirectory).value / "target" / "j5b" / "conformance",
        streams.value.log,
        "Policy bridge conformance check (docs/ARCHITECTURE.md 11.6, 21.3, A-J11): one program, its log per scenario compared with the golden files"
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
      // The mapper (J2 on, 4.2): the siblings' public API only; no lazy val, no java.lang.reflect, no Jakarta.
      // Property.batch is public and inline (Prop. 11): it compiles the members of Property's internal Context into its
      // callers, `apply()` among them (J3), so exactly those references are allowed, as Property's own build does for
      // its JavaFX bridge.
      val ___ = (mapper.jvm(scalaV) / Compile / compile).value
      val ctx = "com/anjunar/scalaee/property/internal/Context"
      val batchApi = Set(ctx, ctx + "$") ++
        (for (c <- Seq(ctx, ctx + "$"); m <- Seq("current", "enterBatch", "exitBatch", "failedInBatch", "MODULE$")) yield s"$c.$m")
      ForbiddenApiScan.run(
        (mapper.jvm(scalaV) / Compile / classDirectory).value,
        (ThisBuild / baseDirectory).value / "target" / "j2" / "forbidden-api-scan-mapper.txt",
        log,
        subject = "the mapper's class files (JVM row)",
        exempt = Set("com/anjunar/"),
        extra = Seq(
          "com/anjunar/scalaee/reflection/internal/" -> "Reflection's internals",
          "com/anjunar/scalaee/reflection/spi/"      -> "Reflection's SPI",
          "com/anjunar/scalaee/property/internal/"   -> "Property's internals"
        ),
        restricted = Seq(("com/anjunar/", Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/"), "only the siblings' public API (4.2)")),
        allowed = batchApi
      )
      // The modules of J4 (4.1, 4.2): Validation's public API besides the mapper's and its siblings'; nothing else.
      val ____ = (mapperValidation.jvm(scalaV) / Compile / compile).value
      ForbiddenApiScan.run(
        (mapperValidation.jvm(scalaV) / Compile / classDirectory).value,
        (ThisBuild / baseDirectory).value / "target" / "j4" / "forbidden-api-scan-validation.txt",
        log,
        subject = "the validation module's class files (JVM row)",
        own = "com/anjunar/scalaee/json/mapper/validation/",
        exempt = Set("com/anjunar/"),
        extra = Seq(
          "com/anjunar/scalaee/reflection/internal/" -> "Reflection's internals",
          "com/anjunar/scalaee/property/internal/"   -> "Property's internals",
          "com/anjunar/scalaee/validation/internal/" -> "Validation's internals",
          "com/anjunar/scalaee/json/mapper/internal/" -> "the mapper's internals"
        ),
        restricted = Seq(("com/anjunar/", Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/", "com/anjunar/scalaee/validation/", "com/anjunar/scalaee/json/"), "only the siblings' public API (4.2)"))
      )
      val _____ = (mapperTime.jvm(scalaV) / Compile / compile).value
      ForbiddenApiScan.run(
        (mapperTime.jvm(scalaV) / Compile / classDirectory).value,
        (ThisBuild / baseDirectory).value / "target" / "j4" / "forbidden-api-scan-time.txt",
        log,
        subject = "the time module's class files (JVM row)",
        own = "com/anjunar/scalaee/json/mapper/time/",
        exempt = Set("com/anjunar/"),
        extra = Seq("com/anjunar/scalaee/json/mapper/internal/" -> "the mapper's internals"),
        restricted = Seq(("com/anjunar/", Seq("com/anjunar/scalaee/json/", "com/anjunar/scalaee/reflection/"), "only the mapper's public API (4.2)"))
      )
      // The CDI modules (J5; 4.1, 4.2, 16.3): CDI's API besides the mapper's and its siblings'; neither of them may
      // reach CDI's runtime, the core's internals or Validation's CDI module.
      val ______  = (mapperCdi.jvm(scalaV) / Compile / compile).value
      val _______ = (mapperValidationCdi.jvm(scalaV) / Compile / compile).value
      val cdiClasses           = (mapperCdi.jvm(scalaV) / Compile / classDirectory).value
      val validationCdiClasses = (mapperValidationCdi.jvm(scalaV) / Compile / classDirectory).value
      for ((classes, own, report, apis) <- Seq(
             (cdiClasses, "com/anjunar/scalaee/json/mapper/cdi/", "forbidden-api-scan-cdi.txt",
               Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/", "com/anjunar/scalaee/cdi/", "com/anjunar/scalaee/json/")),
             (validationCdiClasses, "com/anjunar/scalaee/json/mapper/validation/cdi/", "forbidden-api-scan-validation-cdi.txt",
               Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/", "com/anjunar/scalaee/cdi/", "com/anjunar/scalaee/validation/", "com/anjunar/scalaee/json/"))
           )) {
        ForbiddenApiScan.run(
          classes,
          (ThisBuild / baseDirectory).value / "target" / "j5" / report,
          log,
          subject = s"the ${own.stripPrefix("com/anjunar/scalaee/json/mapper/").stripSuffix("/").replace('/', '-')} module's class files (JVM row)",
          own = own,
          exempt = Set("com/anjunar/"),
          extra = Seq(
            "com/anjunar/scalaee/reflection/internal/"     -> "Reflection's internals",
            "com/anjunar/scalaee/property/internal/"       -> "Property's internals",
            "com/anjunar/scalaee/validation/internal/"     -> "Validation's internals",
            "com/anjunar/scalaee/cdi/runtime/"             -> "CDI's runtime",
            "com/anjunar/scalaee/validation/cdi/"          -> "Validation's CDI module",
            "com/anjunar/scalaee/json/mapper/internal/"    -> "the mapper's internals"
          ),
          restricted = Seq(("com/anjunar/", apis, "only the siblings' public API (4.2)"))
        )
      }
      // The bridge (J5b; 4.2, 11.6): the policy's and the mapper's public API only.
      val ________ = (mapperPolicy.jvm(scalaV) / Compile / compile).value
      ForbiddenApiScan.run(
        (mapperPolicy.jvm(scalaV) / Compile / classDirectory).value,
        (ThisBuild / baseDirectory).value / "target" / "j5b" / "forbidden-api-scan-policy.txt",
        log,
        subject = "the policy bridge's class files (JVM row)",
        own = "com/anjunar/scalaee/json/mapper/policy/",
        exempt = Set("com/anjunar/"),
        extra = Seq(
          "com/anjunar/scalaee/reflection/internal/"      -> "Reflection's internals",
          "com/anjunar/scalaee/property/internal/"        -> "Property's internals",
          "com/anjunar/scalaee/property/policy/internal/" -> "the policy's internals",
          "com/anjunar/scalaee/json/mapper/internal/"     -> "the mapper's internals"
        ),
        restricted = Seq(("com/anjunar/", Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/", "com/anjunar/scalaee/json/"), "only the siblings' public API (4.2)"))
      )
      SourceScan.run(
        Seq((ThisBuild / baseDirectory).value / "json" / "src" / "main"),
        (json.jvm(scalaV) / Compile / dependencyClasspath).value.map(e => fc.toPath(e.data).toFile),
        (json.js(scalaV) / Compile / dependencyClasspath).value.map(e => fc.toPath(e.data).toFile),
        out / "source-and-dependency-scan.txt",
        log
      )
    }
  )
