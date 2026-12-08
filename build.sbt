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

// J6 (21): the published modules' JVM rows are compared with the release SCALA_EE_API_BASELINE names (MiMa's plug-in
// resolves it; `apiCheck` runs MiMa and TASTy-MiMa on it), as in Scala EE Property. No release exists before 1.0. Only
// on the Scala version releases are built with: another compiler writes other generic signatures.
ThisBuild / mimaFailOnNoPrevious := false
lazy val apiBaselineSettings = Seq(
  mimaPreviousArtifacts := ApiCheck.releaseFor(scalaVersion.value).map(v => organization.value %% moduleName.value % v).toSet
)

lazy val munitV = "1.2.0"

lazy val testSettings = Seq(
  libraryDependencies += "org.scalameta" %% "munit" % munitV % Test
)

lazy val json = projectMatrix
  .in(file("json"))
  .withId("scalaEeJson")
  .settings(name := "scala-ee-json")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = testSettings ++ Seq(Test / fork := true) ++ apiBaselineSettings)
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

// The mapper (phase J2 on): Scala EE Reflection 1.0.1 and Property 1.0.0-SNAPSHOT from the local Ivy repository until
// the family is on Maven Central (4.4). Reflection's plugin describes only the classes that carry @reflect here: the
// mapper's annotation classes (6.9), so that a member's annotation is read as a typed instance. Reflection: since
// 2026-12-08 the family's 1.0.1 (the owner's decision, docs/release.md section 3), its snapshot until Reflection's
// release commit, which drops "-SNAPSHOT" here and in project/plugins.sbt.
lazy val reflectionV = "1.0.1"
lazy val propertyV   = "1.0.0"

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
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = testSettings ++ apiBaselineSettings)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = testSettings)

// Validation per object on Scala EE Validation (phase J4; 4.1, 10, 13.1): the non-cascading policy, JSON names for
// violation paths, violations as problems, constraints in schemas. Validation 1.0.0-SNAPSHOT, core and -property, from
// the local Ivy repository until the family is on Maven Central (published there with the owner's OK, 2026-12-06).
lazy val validationV = "1.0.0"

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
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = apiBaselineSettings)
  .jsPlatform(scalaVersions = Seq(scalaV))

// Codecs for java.time (phase J4; 4.1, 6.4): ISO 8601 strings, as Validation's -time holds the temporal constraints. On
// Scala.js through scala-java-time, without the time-zone database, which an application adds when it needs zones.
lazy val scalaJavaTime = "io.github.cquiroz" %% "scala-java-time" % "2.6.0"

lazy val mapperTime = projectMatrix
  .in(file("mapper-time"))
  .withId("scalaEeJsonMapperTime")
  .dependsOn(mapper)
  .settings(name := "scala-ee-json-mapper-time")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = apiBaselineSettings)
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
    Compile / mainClass := Some("com.anjunar.scalaee.json.mapper.conformance.Main"),
    // The models draw their identities from one counter (`Ids`), and `GuideSuite` states the ids it expects; suites
    // that ran beside each other in one JVM took ids from each other (F-J7-7).
    Test / parallelExecution := false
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
lazy val cdiV = "1.0.0"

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
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = apiBaselineSettings)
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
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = apiBaselineSettings)
  .jsPlatform(scalaVersions = Seq(scalaV))

// The CDI modules' conformance program (21.3, A-J9): deployments in CDI's test kit, with scala-ee-validation-cdi (published
// to ~/.ivy2/local from Validation's master with the owner's OK, 2026-12-06); golden logs in mapper-cdi-tests/golden/.
// Every class is described (CDI 4.8: test suites run under ReflectionScope.All). Not published.
lazy val mapperCdiTests = projectMatrix
  .in(file("mapper-cdi-tests"))
  .withId("scalaEeJsonMapperCdiTests")
  .dependsOn(mapperCdi, mapperValidationCdi, mapperPolicyCdi)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name           := "scala-ee-json-mapper-cdi-tests",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-cdi-runtime"    % cdiV,
      "com.anjunar" %% "scala-ee-cdi-testkit"    % cdiV,
      "com.anjunar" %% "scala-ee-validation-cdi" % validationV
    ),
    // The client proxy of a request-scoped PolicySession, which an application's producer or Scala EE Property's
    // scala-ee-property-policy-cdi registers (cdi-policy, 16.3).
    reflectionProxyShapes += Seq("com.anjunar.scalaee.property.policy.PolicySession"),
    // The policy's vocabulary, rules and loader are no beans: undescribed, without the DSL's inline members.
    reflectionExclude := Seq(
      "com.anjunar.scalaee.json.mapper.cdi.tests.MemberAccess",
      "com.anjunar.scalaee.json.mapper.cdi.tests.MemberRules",
      "com.anjunar.scalaee.json.mapper.cdi.tests.Sharings"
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
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = apiBaselineSettings)
  .jsPlatform(scalaVersions = Seq(scalaV))

// The Property Policy as the mapper bean's access control (since 1.1; 11.6 point 10, 16.3; Scala EE Property's
// XR-PP-C1): a request-scoped AccessControl bean on the application's PolicySession bean and PolicyAccess.check when the
// deployment is validated. A separate artifact, so that a library bean never collides with an application's own access
// control. New in 1.1: no release to compare with yet, so no apiBaselineSettings.
lazy val mapperPolicyCdi = projectMatrix
  .in(file("mapper-policy-cdi"))
  .withId("scalaEeJsonMapperPolicyCdi")
  .dependsOn(mapperPolicy, mapperCdi)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name            := "scala-ee-json-mapper-policy-cdi",
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies += "com.anjunar" %% "scala-ee-cdi-api" % cdiV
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

// J7's pilot (21.2, docs/j7/report.md): the application's feature "requests" on Scala EE Property with the mapper, its
// policy, validation and java.time, its documents compared with those json-mapper 1.2.0 gives on the application's own
// classes (pilot/golden/old/, written by pilot/old/J7OldDocuments.scala in a clone of the application, pilot/README.md).
// The old documents are compiled into the program, so that HotSpot and Node.js compare the same. Not aggregated, not
// published; `pilotCheck` runs it.
lazy val migrationPilot = projectMatrix
  .in(file("pilot/program"))
  .withId("scalaEeJsonMapperPilot")
  .dependsOn(mapperPolicy, mapperValidation, mapperTime)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name                := "scala-ee-json-mapper-pilot",
    publish / skip      := true,
    reflectionInclude   := Seq("com.anjunar.scalaee.json.mapper.pilot.model.**"),
    Compile / mainClass := Some("com.anjunar.scalaee.json.mapper.pilot.Main"),
    Compile / sourceGenerators += Def.task {
      val dir  = (ThisBuild / baseDirectory).value / "pilot" / "golden" / "old"
      val file = (Compile / sourceManaged).value / "OldDocuments.scala"
      def lit(s: String): String =
        s.flatMap {
          case '"'  => "\\\""
          case '\\' => "\\\\"
          case c if c < ' ' || c > '~' => "\\u%04x".format(c.toInt)
          case c    => c.toString
        }.mkString("\"", "", "\"")
      val entries = IO.listFiles(dir).filter(_.getName.endsWith(".json")).sortBy(_.getName).map { f =>
        s"    ${lit(f.getName.stripSuffix(".json"))} -> ${lit(IO.read(f, java.nio.charset.StandardCharsets.UTF_8).trim)}"
      }
      IO.write(
        file,
        s"""package com.anjunar.scalaee.json.mapper.pilot
           |
           |/** Generated by the build from pilot/golden/old/: the documents of json-mapper 1.2.0, by scenario. */
           |object OldDocuments:
           |  val byName: Map[String, String] = Map(
           |${entries.mkString(",\n")}
           |  )
           |""".stripMargin
      )
      Seq(file)
    }.taskValue
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(run / fork := true))
  // The application's entities take a random UUID when they are made (AbstractGlobalEntity); on Scala.js that needs
  // SecureRandom, from Scala.js's own library.
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = Seq(
      scalaJSUseMainModuleInitializer := true,
      libraryDependencies += ("org.scala-js" %% "scalajs-java-securerandom" % "1.0.0").cross(CrossVersion.for3Use2_13)
    )
  )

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

// J6 (21): the program that runs MiMa and TASTy-MiMa for `apiCheck` (project/ApiCheck.scala), in its own JVM, copied
// from Scala EE Property's phase 5. TASTy-MiMa reads the TASTy of Scala 3.9 and 3.10 only with tasty-query 1.10.0, whose
// own TASTy needs Scala 3.10 to compile against, so the tool is built with 3.10.1. Not aggregated.
lazy val apiCheckTool = project
  .in(file("api-check/tool"))
  .settings(
    name           := "scala-ee-json-mapper-api-check",
    scalaVersion   := "3.10.1",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "com.typesafe"  %% "mima-core"   % "1.2.1",
      "ch.epfl.scala" %% "tasty-mima"  % "1.4.1",
      "ch.epfl.scala" %% "tasty-query" % "1.10.0"
    )
  )

// The API check's self-test: two versions of one fixture, incompatible in both the class files and the TASTy.
lazy val apiFixtureV1 = project.in(file("api-check/fixtures/v1")).settings(name := "api-fixture-v1", publish / skip := true)
lazy val apiFixtureV2 = project.in(file("api-check/fixtures/v2")).settings(name := "api-fixture-v2", publish / skip := true)

// J6 (B-J4): four Scala.js programs for the bundle sizes, the mapper's against scalajs-ui-json 1.1.7's (sizeReport).
// ee-models and ee-mapper are J0's size-models and size-mapper on the mapper as built; ui-models and ui-json the same ten
// models on scalajs-ui's Property, without and with scalajs-ui-json. Not aggregated, not published.
def sizeProgram(id: String, models: String, deps: Seq[ClasspathDep[ProjectReference]], libs: Seq[ModuleID], reflect: Boolean): Project = {
  val p = Project(s"size-$id", file(s"size/$id"))
    .dependsOn(deps*)
    .enablePlugins(ScalaJSPlugin)
    .settings(
      name                            := s"scala-ee-json-mapper-size-$id",
      publish / skip                  := true,
      libraryDependencies ++= libs,
      Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "size" / models,
      scalaJSUseMainModuleInitializer := true
    )
  if (reflect) p.enablePlugins(ScalaEeReflectionPlugin).settings(reflectionInclude := Seq("com.anjunar.scalaee.json.size.model.**"))
  else p
}
lazy val uiJsonV     = "1.1.7"
lazy val sizeEeModels = sizeProgram("ee-models", "models-ee", Nil, Seq("com.anjunar" %% "scala-ee-property" % propertyV), reflect = true)
lazy val sizeEeMapper = sizeProgram("ee-mapper", "models-ee", Seq(mapper.js(scalaV)), Nil, reflect = true)
lazy val sizeUiModels = sizeProgram("ui-models", "models-ui", Nil, Seq("com.anjunar" %% "scalajs-ui-core" % uiJsonV), reflect = false)
lazy val sizeUiJson   = sizeProgram("ui-json", "models-ui", Nil, Seq("com.anjunar" %% "scalajs-ui-json" % uiJsonV), reflect = false)

// J6 (B-J7): `tracked.changes` on a form model, one source (size/track) on the JVM (`trackJvm/run`) and on Node.js
// (`trackJs/fullLinkJS`, then node). Not aggregated, not published.
def trackProgram(id: String): Project =
  Project(id, file(s"size/$id"))
    .enablePlugins(ScalaEeReflectionPlugin)
    .settings(
      name              := s"scala-ee-json-mapper-$id",
      publish / skip    := true,
      Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "size" / "track",
      reflectionInclude := Seq("com.anjunar.scalaee.json.size.track.model.**")
    )
lazy val trackJvm = trackProgram("track-jvm").dependsOn(mapper.jvm(scalaV)).settings(run / fork := true)
lazy val trackJs  = trackProgram("track-js").dependsOn(mapper.js(scalaV)).enablePlugins(ScalaJSPlugin).settings(scalaJSUseMainModuleInitializer := true)

// ---------------------------------------------------------------------------------------------------------------------
// Checks

lazy val conformanceCheck  = taskKey[Unit]("21.3: the JSON layer's conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with json-tests/golden/.")
lazy val mapperConformanceCheck = taskKey[Unit]("21.2, 21.3: the mapper's conformance program (J2 on) on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with mapper-tests/golden/.")
lazy val cdiConformanceCheck = taskKey[Unit]("16.3, 21.3, A-J9: the CDI modules' conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with mapper-cdi-tests/golden/.")
lazy val policyConformanceCheck = taskKey[Unit]("11.6, 21.3, A-J11: the policy bridge's conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with mapper-policy-tests/golden/.")
lazy val pilotCheck = taskKey[Unit]("21.2, J7: the pilot on the application's feature \"requests\" on the JVM and on Node.js (fastLinkJS), compared with pilot/golden/new/; every difference from json-mapper 1.2.0 explained or FAIL.")
lazy val sizeReport = taskKey[Unit]("B-J4: fullLinkJS of the size programs; sizes and gzip sizes to target/j6/size-*.txt.")
lazy val forbiddenApiCheck = taskKey[Unit]("21.3, 4.1, 4.2: the JSON layer's class files, sources and dependencies.")

// The published artifacts (docs/release.md): the JSON layer, the mapper and its six modules, for the JVM and Scala.js.
lazy val publishedProjects = Seq(
  "scalaEeJson", "scalaEeJsonJS", "scalaEeJsonMapper", "scalaEeJsonMapperJS",
  "scalaEeJsonMapperValidation", "scalaEeJsonMapperValidationJS", "scalaEeJsonMapperTime", "scalaEeJsonMapperTimeJS",
  "scalaEeJsonMapperCdi", "scalaEeJsonMapperCdiJS", "scalaEeJsonMapperValidationCdi", "scalaEeJsonMapperValidationCdiJS",
  "scalaEeJsonMapperPolicy", "scalaEeJsonMapperPolicyJS", "scalaEeJsonMapperPolicyCdi", "scalaEeJsonMapperPolicyCdiJS"
)

lazy val root = project
  .in(file("."))
  .aggregate((json.projectRefs ++ jsonTests.projectRefs ++ mapper.projectRefs ++ mapperValidation.projectRefs ++ mapperTime.projectRefs ++ mapperTests.projectRefs ++ mapperCdi.projectRefs ++ mapperValidationCdi.projectRefs ++ mapperCdiTests.projectRefs ++ mapperPolicy.projectRefs ++ mapperPolicyCdi.projectRefs ++ mapperPolicyTests.projectRefs :+ (mapperBench: ProjectReference))*)
  .settings(
    name           := "scala-ee-json-mapper-root",
    publish / skip := true,
    addCommandAlias("publishAllLocal", publishedProjects.map(_ + "/publishLocal").mkString(";", ";", "")),
    addCommandAlias("publishAllSigned", publishedProjects.map(_ + "/publishSigned").mkString(";", ";", "")),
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
    pilotCheck := Def.uncached {
      val conv    = fileConverter.value
      val jvmCp   = (migrationPilot.jvm(scalaV) / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _       = (migrationPilot.js(scalaV) / Compile / fastLinkJS).value
      val fastDir = (migrationPilot.js(scalaV) / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      Conformance.run(
        jvmCp,
        "com.anjunar.scalaee.json.mapper.pilot.Main",
        Seq("js-fastLinkJS" -> fastDir / "main.js"),
        false,
        (ThisBuild / baseDirectory).value / "pilot" / "golden" / "new",
        (ThisBuild / baseDirectory).value / "target" / "j7" / "pilot",
        streams.value.log,
        "J7 pilot check (docs/ARCHITECTURE.md 21.2, docs/j7/report.md): the feature \"requests\" on the new mapper, its log per scenario compared with the golden files"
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
      // 1.1 (A-J2, 6.4): `java.net.URI` is a value, parsed and printed; the mapper calls nothing of it that resolves or
      // opens (`toURL`), so exactly its constructor and its exception are allowed from `java.net`.
      val uriApi = Set("java/net/URI", "java/net/URI.<init>", "java/net/URISyntaxException")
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
        allowed = batchApi ++ uriApi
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
      // The CDI modules (J5; 4.1, 4.2, 16.3; the policy's since 1.1): CDI's API besides the mapper's and its siblings';
      // none of them may reach CDI's runtime, the core's internals or Validation's CDI module.
      val ______  = (mapperCdi.jvm(scalaV) / Compile / compile).value
      val _______ = (mapperValidationCdi.jvm(scalaV) / Compile / compile).value
      val _________ = (mapperPolicyCdi.jvm(scalaV) / Compile / compile).value
      val cdiClasses           = (mapperCdi.jvm(scalaV) / Compile / classDirectory).value
      val validationCdiClasses = (mapperValidationCdi.jvm(scalaV) / Compile / classDirectory).value
      val policyCdiClasses     = (mapperPolicyCdi.jvm(scalaV) / Compile / classDirectory).value
      for ((classes, own, report, apis) <- Seq(
             (cdiClasses, "com/anjunar/scalaee/json/mapper/cdi/", "forbidden-api-scan-cdi.txt",
               Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/", "com/anjunar/scalaee/cdi/", "com/anjunar/scalaee/json/")),
             (validationCdiClasses, "com/anjunar/scalaee/json/mapper/validation/cdi/", "forbidden-api-scan-validation-cdi.txt",
               Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/", "com/anjunar/scalaee/cdi/", "com/anjunar/scalaee/validation/", "com/anjunar/scalaee/json/")),
             (policyCdiClasses, "com/anjunar/scalaee/json/mapper/policy/cdi/", "forbidden-api-scan-policy-cdi.txt",
               Seq("com/anjunar/scalaee/reflection/", "com/anjunar/scalaee/property/", "com/anjunar/scalaee/cdi/", "com/anjunar/scalaee/json/"))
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
            "com/anjunar/scalaee/property/policy/internal/" -> "the policy's internals",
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
    },
    // J6 (21): MiMa and TASTy-MiMa: the self-test, each published module against itself, against SCALA_EE_API_BASELINE.
    ApiCheck.apiCheck := Def.uncached {
      val conv = fileConverter.value
      val log  = streams.value.log
      def files(cp: Classpath): Seq[File] = cp.map(e => conv.toPath(e.data).toFile)
      val tool = files((apiCheckTool / Runtime / fullClasspath).value)
      val _    = (apiFixtureV1 / Compile / compile).value
      val __   = (apiFixtureV2 / Compile / compile).value
      val out  = (ThisBuild / baseDirectory).value / "target" / "j6" / "api"
      // What is not API (the internal packages, private[json] and private[mapper] members): api-check/exclusions.txt.
      // The fixture is compared without it, so that the self-test sees every difference.
      val notApi   = ApiCheck.exclusions((ThisBuild / baseDirectory).value / "api-check" / "exclusions.txt")
      val selfTest = ApiCheck.compare(tool, "fixture", (apiFixtureV1 / Compile / classDirectory).value,
        (apiFixtureV2 / Compile / classDirectory).value, files((apiFixtureV1 / Compile / dependencyClasspath).value), Nil, out, log)
      val modules = Seq(
        ("json", (json.jvm(scalaV) / Compile / compile).value, (json.jvm(scalaV) / Compile / classDirectory).value,
          files((json.jvm(scalaV) / Compile / dependencyClasspath).value), (json.jvm(scalaV) / mimaPreviousClassfiles).value.values.toSeq),
        ("mapper", (mapper.jvm(scalaV) / Compile / compile).value, (mapper.jvm(scalaV) / Compile / classDirectory).value,
          files((mapper.jvm(scalaV) / Compile / dependencyClasspath).value), (mapper.jvm(scalaV) / mimaPreviousClassfiles).value.values.toSeq),
        ("validation", (mapperValidation.jvm(scalaV) / Compile / compile).value, (mapperValidation.jvm(scalaV) / Compile / classDirectory).value,
          files((mapperValidation.jvm(scalaV) / Compile / dependencyClasspath).value), (mapperValidation.jvm(scalaV) / mimaPreviousClassfiles).value.values.toSeq),
        ("time", (mapperTime.jvm(scalaV) / Compile / compile).value, (mapperTime.jvm(scalaV) / Compile / classDirectory).value,
          files((mapperTime.jvm(scalaV) / Compile / dependencyClasspath).value), (mapperTime.jvm(scalaV) / mimaPreviousClassfiles).value.values.toSeq),
        ("cdi", (mapperCdi.jvm(scalaV) / Compile / compile).value, (mapperCdi.jvm(scalaV) / Compile / classDirectory).value,
          files((mapperCdi.jvm(scalaV) / Compile / dependencyClasspath).value), (mapperCdi.jvm(scalaV) / mimaPreviousClassfiles).value.values.toSeq),
        ("validation-cdi", (mapperValidationCdi.jvm(scalaV) / Compile / compile).value, (mapperValidationCdi.jvm(scalaV) / Compile / classDirectory).value,
          files((mapperValidationCdi.jvm(scalaV) / Compile / dependencyClasspath).value), (mapperValidationCdi.jvm(scalaV) / mimaPreviousClassfiles).value.values.toSeq),
        ("policy", (mapperPolicy.jvm(scalaV) / Compile / compile).value, (mapperPolicy.jvm(scalaV) / Compile / classDirectory).value,
          files((mapperPolicy.jvm(scalaV) / Compile / dependencyClasspath).value), (mapperPolicy.jvm(scalaV) / mimaPreviousClassfiles).value.values.toSeq),
        // New in 1.1: compared with itself only, until a release exists.
        ("policy-cdi", (mapperPolicyCdi.jvm(scalaV) / Compile / compile).value, (mapperPolicyCdi.jvm(scalaV) / Compile / classDirectory).value,
          files((mapperPolicyCdi.jvm(scalaV) / Compile / dependencyClasspath).value), Nil)
      )
      val same     = modules.map { case (n, _, dir, cp, _) => ApiCheck.compare(tool, s"$n-itself", dir, dir, cp, notApi, out, log) }
      // A released JAR without what Reflection's plug-in generates (ApiCheck.withoutGenerated).
      val released = modules.flatMap { case (n, _, dir, cp, prev) =>
        prev.map(f => ApiCheck.compare(tool, s"$n-release", ApiCheck.withoutGenerated(f, out / "baseline" / n), dir, cp, notApi, out, log))
      }
      ApiCheck.report(selfTest, same, released, notApi, scalaVersion.value, out, log)
    },
    sizeReport := Def.uncached {
      val _  = (sizeEeModels / Compile / fullLinkJS).value
      val __ = (sizeEeMapper / Compile / fullLinkJS).value
      val a  = (sizeUiModels / Compile / fullLinkJS).value
      val b  = (sizeUiJson / Compile / fullLinkJS).value
      val out = (ThisBuild / baseDirectory).value / "target" / "j6"
      val log = streams.value.log
      Sizes.report(Seq(
        "ee-models" -> (sizeEeModels / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value,
        "ee-mapper" -> (sizeEeMapper / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value), out / "size-ee.txt", log)
      Sizes.report(Seq(
        "ui-models" -> (sizeUiModels / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value,
        "ui-json"   -> (sizeUiJson / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value), out / "size-ui.txt", log)
    }
  )
