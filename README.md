# Scala EE JSON Mapper

A strict JSON layer and a JSON mapper for Scala 3. The mapper binds the classes that Scala EE Reflection describes to
JSON: it writes an object through a view, reads a document into a new object or into an existing one whose state
lives in Scala EE Property's properties, reports every problem of a document at once, and asks an access control
about every property it touches. Both run unchanged on the JVM, in a GraalVM native image and on Scala.js, with the
same text on every platform.

The JSON Mapper is a member of the [Scala EE family](https://docs.anjunar.com/en/start/family), Jakarta EE's concepts
in Scala 3, where it stands in for JSON Binding and Jackson.

**Documentation: [docs.anjunar.com/en/guides/json-mapper](https://docs.anjunar.com/en/guides/json-mapper)**

The family's entry on GitHub, with a link to every library: [anjunar/scala-ee](https://github.com/anjunar/scala-ee)

## Adding it to a build

```scala
// project/plugins.sbt
addSbtPlugin("com.anjunar" % "sbt-scala-ee-reflection" % "1.1.0")

// build.sbt
lazy val app = project
  .enablePlugins(ScalaEeReflectionPlugin) // describes the classes the mapper binds
  .settings(libraryDependencies += "com.anjunar" %% "scala-ee-json-mapper" % "1.1.0")
```

`scala-ee-json-mapper` brings `scala-ee-json`, the tree with its reader and writer, which depends on the Scala
library only and needs no plug-in. It needs sbt 2.1 and Scala 3.9.0 or later; the family is built and checked on
JDK 25.

1.1.0 is the current release, on Maven Central under `com.anjunar`. The branch `master` builds the next version's
snapshot, which is not published: `sbt publishAllLocal` puts it into the local Ivy repository.

## A first example

```scala
import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.*

final class Address:
  val street = Property("")
  val city   = Property("")

final class Customer:
  val name = Property("")
  val home = Property(Address())
  val tags = ListProperty[String]()

val mapper = JsonMapper.builder.access(AccessControl.permitAll).build() // a server names its policy instead

val ada = Customer()
ada.name.set("Ada")
ada.home.get.city.set("London")

mapper.write(ada).render                                           // {"name":"Ada","home":{"street":"","city":"London"},"tags":[]}
mapper.write(ada, View[Customer](_.name, _.home.get.city)).render  // {"name":"Ada","home":{"city":"London"}}

val change = mapper.prepare(Json.parse("""{"name":"Ada L.","tags":["vip"]}"""), ada) // plans, writes nothing
change.changes.map(_.pathText)                                     // Vector("/name", "/tags")
change.apply()                                                     // now ada is changed, each property notified once

mapper.read[Customer](Json.parse("""{"name":"Grace"}"""))          // a new object
```

## Modules

| Artifact | Contents |
|---|---|
| `scala-ee-json` | the JSON tree, a strict reader (RFC 8259, with limits) and the writer; the Scala library only |
| `scala-ee-json-mapper` | the mapper: bindings, views, `write`, `read`, `prepare` and `apply`, problems, JSON Schema |
| `scala-ee-json-mapper-time` | codecs for `java.time` |
| `scala-ee-json-mapper-validation` | Scala EE Validation for every object a document writes into or creates |
| `scala-ee-json-mapper-policy` | the Property Policy as the mapper's access control |
| `scala-ee-json-mapper-cdi` | the mapper as a CDI bean, built from beans |
| `scala-ee-json-mapper-validation-cdi` | the validator from Validation's factory bean, with JSON names |
| `scala-ee-json-mapper-policy-cdi` | since 1.1: the request's policy session as the mapper bean's access control |

All are published for the JVM and Scala.js.

## Documentation

The family's documentation is one site, [docs.anjunar.com](https://docs.anjunar.com/en). It describes the 1.1 line.

* [JSON Mapper guide](https://docs.anjunar.com/en/guides/json-mapper): a mapper, writing with a view, reading,
  problems, validation, what the caller may see, recipes.
* [Quickstart](https://docs.anjunar.com/en/start/quickstart) and [tutorial](https://docs.anjunar.com/en/tutorial): the
  members at work together, from an empty directory to a complete application.
* Reference: [annotations](https://docs.anjunar.com/en/reference/annotations),
  [modules](https://docs.anjunar.com/en/reference/modules).

In this repository:

| Document | For |
|---|---|
| [Guide](docs/guide.md) | how to use the JSON layer and the mapper |
| [Architecture](docs/ARCHITECTURE.md) | the design, its decisions and what other members asked of the mapper |
| [Changelog](CHANGELOG.md), [release](docs/release.md) | what each release changed; the owner's steps to publish |

## Building from source

sbt 2.1, Scala 3.9.0 (3.10.1 with `SCALA_EE_SCALA_VERSION=3.10.1`), JDK 25 (GraalVM with `native-image` for the
native image row), Node.js for Scala.js. The siblings come from Maven Central.

```text
sbt test                    # unit tests, JVM and Node.js
sbt conformanceCheck        # the JSON layer's conformance program on HotSpot, Node.js and as a native image
sbt mapperConformanceCheck  # the mapper's, likewise
sbt cdiConformanceCheck     # the CDI modules' program in CDI's test kit, likewise
sbt policyConformanceCheck  # the policy bridge's program with a real policy, likewise
sbt forbiddenApiCheck       # no forbidden API in the JSON layer, the mapper and its modules
sbt apiCheck                # MiMa and TASTy-MiMa; SCALA_EE_API_BASELINE names the release to compare with
```

## Licence

MIT ([LICENSE](LICENSE)).
