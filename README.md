# Scala EE JSON Mapper

A strict JSON layer and, from phase J2 on, a JSON mapper for Scala 3, built on Scala EE Reflection and Scala EE
Property. Both run unchanged on the JVM, in a GraalVM native image and on Scala.js.

```scala
import com.anjunar.scalaee.json.*

val doc = Json.parse("""{"id":9007199254740993,"name":"Ada","tags":["x"]}""")
doc.render                    // the same text, on every platform
doc.render(2)                 // indented
doc match
  case o: Json.Obj => o.get("id")   // Some(Num(9007199254740993)): a number is its lexeme
  case _           => None
```

**Status.** Phases J1 to J3 are done. J1: `scala-ee-json`, the tree, the strict reader (RFC 8259 with limits for
depth, number length and duplicate keys), the writer and, on Scala.js, the seam to JavaScript values
(`docs/j1/report.md`). J2: the mapper's bindings, annotations, codecs, views, `write` and JSON Schema without
constraints (`docs/j2/report.md`). J3: reading documents into new and existing objects in two phases, `prepare` and
`apply`, with the resolver's rounds, the input rules, problems and `Patch`, and one object per class and identity in a
call (`docs/j3/report.md`). Both conformance
programs print the same log on HotSpot, in a native image and on Node.js. Validation per object follows in J4; the
design is [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md),
tried first in the proof of concept J0 (`docs/j0/report.md`, `j0/`). Nothing is published yet: the Scala EE family goes to Maven Central together, once every
member is at 1.0.

## Modules

| Artifact | Platforms | Depends on |
|---|---|---|
| `scala-ee-json` | JVM, Scala.js | the Scala library only |
| `scala-ee-json-mapper` | JVM, Scala.js | `scala-ee-json`, Scala EE Reflection, Scala EE Property |
| its integration modules | JVM, Scala.js | from J4 on (ARCHITECTURE 4.1) |

## Building

sbt 2.1, Scala 3.9.0 (3.10.1 with `SCALA_EE_SCALA_VERSION=3.10.1`), JDK 25 (GraalVM with `native-image` for the native
image row), Node.js for Scala.js.

```text
sbt test                  # unit tests, JVM and Node.js
sbt forbiddenApiCheck     # class files, sources and dependencies of scala-ee-json; the mapper's class files
sbt conformanceCheck      # the JSON layer's conformance program on HotSpot, Node.js and as a native image
sbt mapperConformanceCheck  # the mapper's conformance program, likewise
sbt mapperBench/run       # B-J1, B-J3, B-J6 against json-mapper 1.2.0
sbt "mapperBench/runMain com.anjunar.scalaee.json.mapper.bench.ReadBench"   # B-J2
```

## Licence

MIT, see [LICENSE](LICENSE).
