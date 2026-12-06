// Scala EE JSON Mapper, J0: the proof of concept of docs/ARCHITECTURE.md 21.1. Throwaway code: its results revise the
// architecture document; nothing here is published or kept as product code.
//
// Layout
//   json          the JSON layer (5): tree, reader, writer; on Scala.js the seam to JavaScript values. JVM and Scala.js.
//   mapper        bindings, views, write, the two-phase merge, validation per object, the SPIs, change tracking (6 to 12).
//                 JVM and Scala.js; Reflection's plugin describes the mapper's annotation classes only.
//   conformance   the conformance program: the scenarios of 21.1, one log per scenario, compared with conformance/golden/
//                 on HotSpot, in a native image and on Node.js after fastLinkJS and fullLinkJS (conformanceCheck).
//   probe         Scala.js only: the seam against the shared reader (B-J5), the number writer against JavaScript's own
//                 (A-J3), the cost of a baseline difference on Node.js (A-J5). Run with node; numbers, not golden files.
//   size-*        Scala.js only: five programs for the bundle sizes of B-J4 and A-J6 (sizeReport).
//   bench         JVM only: write against json-mapper 1.2.0 (A-J1), and the allocation per property (B-J3).
//
// Consumes Scala EE Reflection 1.0.0, Property 1.0.0-SNAPSHOT and Validation 1.0.0-SNAPSHOT from the local Ivy
// repository; json-mapper 1.2.0 for the benchmark from Maven Central.

lazy val scalaV      = "3.9.0"
lazy val propertyV   = "1.0.0-SNAPSHOT"
lazy val validationV = "1.0.0-SNAPSHOT"

ThisBuild / organization := "com.anjunar"
ThisBuild / version      := "0.0.0-J0"
ThisBuild / scalaVersion := scalaV
ThisBuild / scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked")

lazy val notPublished = Seq(publish / skip := true)

lazy val json = projectMatrix
  .in(file("json"))
  .withId("json")
  .settings(name := "j0-json", notPublished)
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

lazy val mapper = projectMatrix
  .in(file("mapper"))
  .withId("mapper")
  .dependsOn(json)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name := "j0-mapper",
    notPublished,
    // Only the classes that carry @reflect: the mapper's annotation classes (6.9), as in Validation's core.
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-property"            % propertyV,
      "com.anjunar" %% "scala-ee-property-path"       % propertyV,
      "com.anjunar" %% "scala-ee-property-resolution" % propertyV,
      "com.anjunar" %% "scala-ee-validation"          % validationV
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

lazy val conformance = projectMatrix
  .in(file("conformance"))
  .withId("conformance")
  .dependsOn(mapper)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name := "j0-conformance",
    notPublished,
    reflectionInclude   := Seq("com.anjunar.scalaee.json.j0.model.**"),
    Compile / mainClass := Some("com.anjunar.scalaee.json.j0.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(run / fork := true, run / javaOptions += "-Dstdout.encoding=UTF-8"))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(scalaJSUseMainModuleInitializer := true))

lazy val probe = project
  .in(file("probe"))
  .dependsOn(conformance.js(scalaV))
  .enablePlugins(ScalaJSPlugin, ScalaEeReflectionPlugin)
  .settings(
    name := "j0-probe",
    notPublished,
    reflectionInclude               := Seq("com.anjunar.scalaee.json.j0.probe.model.**"),
    Compile / mainClass             := Some("com.anjunar.scalaee.json.j0.probe.Probe"),
    scalaJSUseMainModuleInitializer := true
  )

/** A size program (B-J4): the ten model classes of `models` (size/models-plain or size/models-annotated), its own main. */
def sizeProgram(id: String, models: String, withMapper: Boolean): Project =
  Project(id, file(s"size/$id"))
    .dependsOn((if (withMapper) Seq[ClasspathDep[ProjectReference]](mapper.js(scalaV)) else Nil)*)
    .enablePlugins(ScalaJSPlugin, ScalaEeReflectionPlugin)
    .settings(
      name := s"j0-$id",
      notPublished,
      Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "size" / models,
      reflectionInclude               := Seq("com.anjunar.scalaee.json.j0.size.model.**"),
      Compile / mainClass             := Some("com.anjunar.scalaee.json.j0.size.Main"),
      scalaJSUseMainModuleInitializer := true
    )

// The models alone, with Reflection's metadata: what an application has before the mapper.
lazy val sizeModels = sizeProgram("size-models", "models-plain", withMapper = false)
  .settings(libraryDependencies += "com.anjunar" %% "scala-ee-property" % propertyV)
// The annotated models alone, with Validation on the class path for their constraints but no mapper and no validator:
// what constraint annotations cost a browser by themselves (A-J6, found in J0).
lazy val sizeModelsAnnotated = sizeProgram("size-models-annotated", "models-annotated", withMapper = false)
  .settings(libraryDependencies ++= Seq("com.anjunar" %% "scala-ee-property" % propertyV, "com.anjunar" %% "scala-ee-validation" % validationV))
// The mapper with permitAll and no validator, on models without constraints.
lazy val sizeMapper = sizeProgram("size-mapper", "models-plain", withMapper = true)
// The mapper with no validator, on models that carry constraint annotations (A-J6: does the engine come along?).
lazy val sizeAnnotated = sizeProgram("size-annotated", "models-annotated", withMapper = true)
// The mapper with a validator on the same models.
lazy val sizeValidated = sizeProgram("size-validated", "models-annotated", withMapper = true)

lazy val oldMapperV = "1.2.0"

lazy val bench = project
  .in(file("bench"))
  .dependsOn(mapper.jvm(scalaV))
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name := "j0-bench",
    notPublished,
    reflectionInclude   := Seq("com.anjunar.scalaee.json.j0.bench.model.**"),
    libraryDependencies += "com.anjunar" %% "json-mapper-core" % oldMapperV,
    Compile / mainClass := Some("com.anjunar.scalaee.json.j0.bench.Bench"),
    run / fork          := true,
    run / javaOptions ++= Seq("-Xmx2g", "-Dstdout.encoding=UTF-8")
  )

// ---------------------------------------------------------------------------------------------------------------------
// Checks

lazy val conformanceCheck = taskKey[Unit]("The conformance program on the JVM, on Node.js (fastLinkJS, fullLinkJS) and as a native image, compared with conformance/golden/.")
lazy val sizeReport       = taskKey[Unit]("fullLinkJS of the size programs and of the probe; sizes and gzip sizes to target/j0/size.txt.")
lazy val writeClasspath   = taskKey[Unit]("Writes the bench's run-time class path to target/bench-cp.txt.")

lazy val root = project
  .in(file("."))
  .aggregate((json.projectRefs ++ mapper.projectRefs ++ conformance.projectRefs ++ Seq[ProjectReference](probe, sizeModels, sizeModelsAnnotated, sizeMapper, sizeAnnotated, sizeValidated, bench))*)
  .settings(
    name := "j0",
    notPublished,
    conformanceCheck := Def.uncached {
      val conv    = fileConverter.value
      val jvmCp   = (conformance.jvm(scalaV) / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _       = (conformance.js(scalaV) / Compile / fastLinkJS).value
      val fastDir = (conformance.js(scalaV) / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val _       = (conformance.js(scalaV) / Compile / fullLinkJS).value
      val fullDir = (conformance.js(scalaV) / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      Conformance.run(
        jvmCp,
        "com.anjunar.scalaee.json.j0.Main",
        Seq("js-fastLinkJS" -> fastDir / "main.js", "js-fullLinkJS" -> fullDir / "main.js"),
        sys.env.get("SCALA_EE_SKIP_NATIVE_IMAGE").isEmpty,
        (ThisBuild / baseDirectory).value / "conformance" / "golden",
        (ThisBuild / baseDirectory).value / "target" / "j0" / "conformance",
        streams.value.log
      )
    },
    sizeReport := Def.uncached {
      val _ = (sizeModels / Compile / fullLinkJS).value
      val _ = (sizeModelsAnnotated / Compile / fullLinkJS).value
      val _ = (sizeMapper / Compile / fullLinkJS).value
      val _ = (sizeAnnotated / Compile / fullLinkJS).value
      val _ = (sizeValidated / Compile / fullLinkJS).value
      val _ = (probe / Compile / fullLinkJS).value
      val dirs = Seq(
        "size-models"    -> (sizeModels / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value,
        "size-models-annotated" -> (sizeModelsAnnotated / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value,
        "size-mapper"    -> (sizeMapper / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value,
        "size-annotated" -> (sizeAnnotated / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value,
        "size-validated" -> (sizeValidated / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      )
      Sizes.report(dirs, (ThisBuild / baseDirectory).value / "target" / "j0" / "size.txt", streams.value.log)
    },
    writeClasspath := Def.uncached {
      val conv = fileConverter.value
      IO.write(
        (ThisBuild / baseDirectory).value / "target" / "bench-cp.txt",
        (bench / Runtime / fullClasspath).value.map(a => conv.toPath(a.data).toAbsolutePath.toString).mkString(java.io.File.pathSeparator)
      )
    }
  )
