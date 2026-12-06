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

**Status.** Phase J1 is done: `scala-ee-json`, the tree, the strict reader (RFC 8259 with limits for depth, number
length and duplicate keys), the writer and, on Scala.js, the seam to JavaScript values. Its conformance program prints
the same log on HotSpot, in a native image and on Node.js (`docs/j1/report.md`). The mapper itself is designed in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and was tried in the proof of concept J0 (`docs/j0/report.md`, `j0/`);
it is built from phase J2 on. Nothing is published yet: the Scala EE family goes to Maven Central together, once every
member is at 1.0.

## Modules

| Artifact | Platforms | Depends on |
|---|---|---|
| `scala-ee-json` | JVM, Scala.js | the Scala library only |
| `scala-ee-json-mapper` and its integration modules | JVM, Scala.js | from J2 on (ARCHITECTURE 4.1) |

## Building

sbt 2.1, Scala 3.9.0 (3.10.1 with `SCALA_EE_SCALA_VERSION=3.10.1`), JDK 25 (GraalVM with `native-image` for the native
image row), Node.js for Scala.js.

```text
sbt test                  # unit tests, JVM and Node.js
sbt forbiddenApiCheck     # class files, sources and dependencies of scala-ee-json
sbt conformanceCheck      # the conformance program on HotSpot, Node.js and as a native image
```

## Licence

MIT, see [LICENSE](LICENSE).
