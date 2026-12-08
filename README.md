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

**Status.** Phases J1 to J7 are done: 1.0 is prepared and waits for the family's joint release
([docs/release.md](docs/release.md)). J1: `scala-ee-json`, the tree, the strict reader (RFC 8259 with limits for
depth, number length and duplicate keys), the writer and, on Scala.js, the seam to JavaScript values
(`docs/j1/report.md`). J2: the mapper's bindings, annotations, codecs, views, `write` and JSON Schema without
constraints (`docs/j2/report.md`). J3: reading documents into new and existing objects in two phases, `prepare` and
`apply`, with the resolver's rounds, the input rules, problems and `Patch`, and one object per class and identity in a
call (`docs/j3/report.md`). J4: validation of every object a document writes into or creates, without cascading, with
JSON names in violation paths and constraints in schemas (`scala-ee-json-mapper-validation`), and the codecs of
`java.time` (`scala-ee-json-mapper-time`) (`docs/j4/report.md`). J5a: the mapper as a CDI bean built from beans, with
request-scoped access control and resolver, and Validation under CDI with JSON names (`scala-ee-json-mapper-cdi`,
`scala-ee-json-mapper-validation-cdi`, `docs/j5/report.md`). J5b: the bridge to Scala EE Property's policy
(`scala-ee-json-mapper-policy`), and in the core properties that may be written and not read, a turn for the access
control after each round of the resolver, and the reach of a view (`docs/j5b/report.md`). J6: change tracking for
clients (`track`), the access field as an opt-in, input through an inlined map, and the API frozen with `apiCheck`
(`docs/j6/report.md`). J7: a pilot on one feature of the application, whose documents equal `json-mapper` 1.2.0's but
for five listed deviations (`pilot/`, `docs/j7/report.md`). How to use it: [docs/guide.md](docs/guide.md). The four
conformance programs print the same log on HotSpot, in a native image and on Node.js. The design is
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md),
tried first in the proof of concept J0 (`docs/j0/report.md`, `j0/`). Nothing is published yet: the Scala EE family goes to Maven Central together, once every
member is at 1.0.

## Modules

| Artifact | Platforms | Depends on |
|---|---|---|
| `scala-ee-json` | JVM, Scala.js | the Scala library only |
| `scala-ee-json-mapper` | JVM, Scala.js | `scala-ee-json`, Scala EE Reflection, Scala EE Property |
| `scala-ee-json-mapper-validation` | JVM, Scala.js | the mapper, Scala EE Validation and `scala-ee-validation-property` |
| `scala-ee-json-mapper-time` | JVM, Scala.js (with `scala-java-time`) | the mapper |
| `scala-ee-json-mapper-cdi` | JVM, Scala.js | the mapper, Scala EE CDI's API |
| `scala-ee-json-mapper-validation-cdi` | JVM, Scala.js | `-cdi`, `-validation`, Scala EE CDI's API |
| `scala-ee-json-mapper-policy` | JVM, Scala.js | the mapper, `scala-ee-property-policy` |
| `scala-ee-json-mapper-policy-cdi` (1.1) | JVM, Scala.js | `-policy`, `-cdi`, Scala EE CDI's API |

```scala
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.json.mapper.validation.*   // validation(factory), forMapper, propertyNames
import com.anjunar.scalaee.json.mapper.time.*         // javaTime()
import com.anjunar.scalaee.validation.ValidatorFactory

val builder = JsonMapper.builder.access(access)
val factory = ValidatorFactory.builder.forMapper(builder).build()   // JSON names, holders as values, no cascades
val mapper  = builder.validation(factory).javaTime().build()
```

Under Scala EE CDI the extensions do the same from beans: an `AccessControl` bean is required, the other SPIs and
`JsonMapperCustomizer` beans are picked up, and with `-validation-cdi` the `ValidatorFactory` bean validates and gets
the JSON names. Its factory has to read Property's holders as values:

```scala
@Singleton object Access:
  @Produces @RequestScoped def access(user: CurrentUser): AccessControl = policyFor(user)

@Singleton object HoldersAsValues extends ValidatorFactoryCustomizer:
  def customize(b: ValidatorFactory.Builder): Unit = { val _ = b.valueAccess(PropertyValueAccess.default) }

@ApplicationScoped class Members(mapper: JsonMapper)   // one @Singleton mapper per container
```

With the Property Policy, one property resolver serves mapper and policy; the access control of a request is the
policy's session for its caller, and the facts a call needs are loaded before it, by the mapper itself since 1.1:

```scala
import com.anjunar.scalaee.json.mapper.policy.PolicyAccess

val properties = new PropertyResolver
val policy     = Policy.build(properties, Access)(users, posts)
val mapper     = JsonMapper.builder.access(AccessControl.permitAll).properties(properties).build()
mapper.preload(Reflection.of[User], Reflection.of[Post])
PolicyAccess.check(policy, mapper)          // at startup: the same resolver, every bound class covered

val access = PolicyAccess(policy.session(caller).using(Access.sharing, store), mapper)
mapper.withAccess(access).write(user, view)   // prepares Mode.Read first; a merge Mode.Input
// with loaders that answer through a Future (Node.js), the glue awaits this first:
// mapper.withAccess(access).prepareAsync(user, view, CallKind.Write)
```

Under Scala EE CDI, `scala-ee-json-mapper-policy-cdi` (since 1.1) makes the policy the mapper bean's access control:
its extension adds a request-scoped `AccessControl` bean over the request's `PolicySession` bean, which Scala EE
Property's `scala-ee-property-policy-cdi` produces, and runs `PolicyAccess.check` with the application's one `Policy`
bean when the deployment is validated, after Scala EE JAX-RS has preloaded its views:

```scala
@Singleton object Policies:
  @Produces @Singleton def policy(properties: PropertyResolver): Policy[Caller, String] = Policy.build(properties, Access)(users, posts)

@ApplicationScoped class Members(mapper: JsonMapper):   // in a request: the caller's policy, its facts loaded per call
  def show(user: User): Json = mapper.write(user)
```

## Building

sbt 2.1, Scala 3.9.0 (3.10.1 with `SCALA_EE_SCALA_VERSION=3.10.1`), JDK 25 (GraalVM with `native-image` for the native
image row), Node.js for Scala.js.

```text
sbt test                  # unit tests, JVM and Node.js
sbt forbiddenApiCheck     # class files, sources and dependencies of scala-ee-json; the class files of the mapper and its modules
sbt conformanceCheck      # the JSON layer's conformance program on HotSpot, Node.js and as a native image
sbt mapperConformanceCheck  # the mapper's conformance program, likewise
sbt cdiConformanceCheck   # the CDI modules' program in CDI's test kit, likewise
sbt policyConformanceCheck  # the policy bridge's program with a real policy, likewise
sbt pilotCheck            # J7: the pilot's documents against json-mapper 1.2.0's, on HotSpot and Node.js
sbt publishAllLocal       # the fourteen published artifacts into the local Ivy repository (docs/release.md)
sbt mapperBench/run       # B-J1, B-J3, B-J6 against json-mapper 1.2.0
sbt "mapperBench/runMain com.anjunar.scalaee.json.mapper.bench.ReadBench"   # B-J2
sbt apiCheck              # MiMa and TASTy-MiMa: the published modules against themselves, and SCALA_EE_API_BASELINE
sbt sizeReport            # B-J4: the bundles of the mapper and of scalajs-ui-json 1.1.7 on ten models
sbt track-js/fullLinkJS   # B-J7 on Node.js (then node on its main.js); sbt track-jvm/run on HotSpot
```

## Licence

MIT, see [LICENSE](LICENSE).
