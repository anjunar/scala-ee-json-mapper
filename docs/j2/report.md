# Phase J2 — bindings, views, `write`, schemas: report

| | |
|---|---|
| Phase | J2 of docs/ARCHITECTURE.md 21.2: bindings, annotations, codecs, views, `write`, schemas without constraints, `preload` |
| Started | 2026-12-06, at the owner's "Ja mache das mal alles" after J1 and the first commit |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, not pushed |
| Acceptance (21.2) | Conformance programs; every startup error of 6.10 as a negative test; B-J1, B-J3, B-J6: **met**, with one gap in 6.10 that Reflection's scope causes (section 4, F-J2-4) |
| Evidence | `docs/j2/evidence/`, cited as E-J5 |

## 1. The result in brief

* The mapper's first half is built as a product in the module `mapper/` (artifact `scala-ee-json-mapper`, JVM and Scala.js): bindings (6.1 to 6.3, 6.8), the forms of 6.4, codecs per type and per property (6.5), subtypes with the type key (6.7), the seven annotations (6.9), the startup errors (6.10), views with their compiled trees (7), `write` with inclusion modes, references and cycles (8), the access-control SPI (11.1), problems (14) and JSON Schema without constraints (13.1). 1,654 lines of main code; 797 lines of models, conformance program and unit tests.
* **The conformance program prints the same 290 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`**, identical to the 14 golden files in `mapper-tests/golden/`, on Scala 3.9.0; on Scala 3.10.1 on HotSpot and Node.js too.
* **Every startup error of 6.10 has a negative test**: sixteen kinds, each a `BindingException` that names the class, the member and the section (section 3.2). One of them, an annotation on a private member, cannot be seen: Reflection does not describe private members of an ordinary class (F-J2-4).
* **B-J1**: `write` of the page of 50 posts takes 0.52 to 0.64 times the time of `json-mapper` 1.2.0, one post 0.50 to 0.69 times (three runs on one machine); both write the same document but for the old mapper's `@type` on every object.
* **B-J3**: met. The walk allocates less than the same tree built by hand at exact sizes: per object and array it fills a reusable frame and builds a vector of the exact size, as 18.1 asks; J0's `VectorBuilder`s, which the first J2 draft still had, cost 27 to 48 kB per page.
* **B-J6**: `preload` of the bench's seven classes takes 72 ms cold (the first mapper in the JVM, class loading included) and 0.45 to 0.99 ms for every further mapper.
* The scan of the mapper's class files finds only the siblings' public API: no `java.lang.reflect`, no internal package or SPI of Reflection or Property, no Jakarta, no lazy val.

## 2. What was built

| Path | Content |
|---|---|
| `mapper/src/main/scala/…/json/mapper/` | `JsonMapper` and its `Builder` (15.1, 15.2), `Binding` and `BoundProperty` (read-only metadata, 6.1), `View` (7.3), `Options` (`Inclusion`, `BindingMode`, `SchemaFor`, `WriteOptions`), `Problems` (`Problem`, `Problems`, `JsonMappingException`, `BindingException`) |
| `…/mapper/annotation/` | The seven annotations of 6.9, each `@reflect`, so that Reflection gives them as typed instances |
| `…/mapper/spi/` | `AccessControl`, `ObjectAccess`, `ObjectState` (11.1); `JsonCodec`, `NamingStrategy`, `Unwrapper` (15.3) |
| `…/mapper/internal/` | `Bindings` (the bindings and forms of one mapper, the checks of 6.10, `preload`), `Forms` (the forms of 6.4 and the polymorphic positions), `ViewNode` (the compiled view), `Writer` (the walk of 8.1), `SchemaWriter` (13.1) |
| `mapper-tests/` | The models (`model/`, and `model/bad/` for the startup errors), the conformance program `Main`, `golden/`, and `MapperSuite` (24 unit tests, JVM and Node.js) |
| `mapper-bench/` | B-J1, B-J3 and B-J6 against `json-mapper` 1.2.0, ported from J0's bench |
| `build.sbt` | The three projects; the root task `mapperConformanceCheck`; `forbiddenApiCheck` scans the mapper too; the root project is now named `scala-ee-json-mapper-root`, since its old name collided with the mapper's artifact (sbt refused the overlapping output directories) |

## 3. Acceptance

### 3.1 The conformance program

`sbt mapperConformanceCheck` runs `com.anjunar.scalaee.json.mapper.conformance.Main` on HotSpot, after `fastLinkJS` and `fullLinkJS` on Node.js, and as a native image, and compares each scenario's log with its golden file. The scenarios:

| Scenario | What it shows |
|---|---|
| `bindings` | `describe` of 18 classes: JSON names, forms, flags, the constructor plan; A-J7 holds (annotations on constructor parameters are found without `@field`); `@JsonIgnore` in both directions; a `def` and a `lazy val` opted in with `@JsonProperty`, a `def` without it not bound; bindings cached per class and per applied type |
| `subtypes` | The candidates of sealed and open hierarchies and whether a position is polymorphic |
| `forms` | Every form of 6.4 in one object; `Long` beyond 2^53 exact; `NaN` and an infinite `Float` as `not-finite` |
| `shapes` | The shapes of J0 written: holders, constructor vars, case classes, sealed and open hierarchies at polymorphic positions, `Data[Customer]` and `Page[Person]`, an `Option`, a list and `null` at the root, two inlined maps |
| `inclusion` | `All`, `NonNull`, `NonEmpty`; properties required by the options written whatever the mode; the mapper's default and a call that overrides it |
| `views` | `View.all`, views from selectors, `++`, `none`, rule 3 (a path that ends selects everything below), a view that selects only an identity (8.4), `View.of` from names, `at`, `narrow`, equality |
| `access` | An access control that hides two properties, and how often it is asked: `root` once, `nested` per object, `mayRead` per property that binding and view let through (11.2) |
| `cycles` | An identified object met again on its path is a reference; an embedded one is the problem `cycle`; a shared object is written at each path |
| `codecs` | A codec per type and per property; a codec that refuses (`invalid-value`); a codec on the builder for a described class |
| `configuration` | Naming (identity, snake case, `@JsonProperty("$links")`), `BindingMode.Annotated`, `Long` as a string, another type key written everywhere, an identity named on the builder (`.identity[Keyed](_.key)`), an unwrapper |
| `problems` | `not-described` at the root and inside, problems collected from the whole call |
| `schemas` | Output, Create and Update schemas; a view; required paths; recursion; inlined maps; an applied type; a polymorphic root |
| `startup-errors` | Section 3.2 |
| `preload` | `preload(classes*)` and `preload(view, more*)` |

Result (E-J5, `mapper-conformance-summary-3.9.0.txt`): all four targets identical to the golden files, and their raw output identical to the JVM's. On Scala 3.10.1 (`mapper-conformance-summary-3.10.1.txt`): HotSpot and both Node.js links identical.

### 3.2 The startup errors of 6.10

Each a `BindingException`, from `preload` and, the same, at first use:

| 6.10 names | Negative test | Message (abridged) |
|---|---|---|
| a type without a form or codec | `NoForm` (a tuple) | `NoForm.pair: no JSON form for Tuple2[Int, String] …` |
| two properties with one JSON name | `SameName` | `SameName: a and x have the same JSON name "x"` |
| (6.3) a name equal to the type key | `TypeKeyName` | `the JSON name "@type" is the type key` |
| two identities | `TwoIds` | `two identities, a and b` |
| (6.8) an identity that is no string or number | `BooleanId`, `ObjectId` | `an identity's JSON form must be a string or a number, not Boolean` |
| an alias clash | `HoldsClash` | `the type name "same" is used by ClashA and ClashB` |
| `@JsonInline` on something that is not a map | `InlineList`, `InlineIntKeys` | `@JsonInline needs a map with String keys` |
| a polymorphic position without a concrete subtype | `HoldsLonely` | `Lonely: a position of this type has no concrete described class` |
| an annotation on a member that is not bound | `LazyNotOptedIn`, `IgnoredBothWays` | `carries @JsonAlways but is not bound: a lazy val is bound only with @JsonProperty` |
| … on a private member | `AnnotatedPrivate` | **no error**: F-J2-4 |
| (6.4) map keys without a string form | `PointKeys` | `the keys of a map must have a string form` |
| (6.5) `@JsonWith` on a collection holder | `CodecOnList` | `@JsonWith on a list holder; give the element type a codec on the builder` |
| (6.8 rule 6) an identity below the declared type of a polymorphic position | `Zoo` | `Dog declares the identity chip, which Animal does not` |
| (7.3) a view path that does not resolve | `View.of(… "nope")` | `the view path Person.nope cannot be resolved` |
| (6.8) an identity on the builder that is no member | `.identity[Customer](_.home.get.city)` | `IllegalArgumentException: an identity is a member of the class itself` |
| a class Reflection does not describe | `bindingOf[Undescribed]` | `Undescribed is not described by Scala EE Reflection` |

### 3.3 Budgets

From `docs/j2/evidence/bench.txt` (HotSpot 25, the J0 reference page: 50 posts with an author, three tags and two links each; medians of 15 rounds of 200 after 8 s of warm-up):

| | json-mapper 1.2.0 | new mapper | ratio |
|---|---|---|---|
| page, text | 81.8 µs, 258 kB | 52.0 µs, 204 kB | 0.64 |
| page, holders, text | | 55.0 µs, 206 kB | 0.67 |
| page, a list view, text | | 21.0 µs, 74 kB | |
| one post, text | 1.8 µs, 5.7 kB | 1.2 µs, 4.4 kB | 0.69 |

The machine was not idle: two earlier runs gave 0.52 and 0.56 for the page and 0.50 and 0.54 for one post. Every run is well inside B-J1's direction ("no slower"). J0 measured 0.6.

B-J3: the walk allocates 114,944 bytes per page, the tree built by hand at exact sizes 117,768. Binding lookup, view step and `permitAll` allocate nothing per property; the walk's iterators and the per-call writer are below the noise of the tree.

B-J6: there is no list of the application's mapped classes yet; the bench preloads its own seven (`Page`, `Post`, `User`, `Link`, `HeldPage`, `HeldPost`, `HeldUser`): 72 ms for the first mapper in a JVM, which pays for class loading and Reflection's registry, and under 1 ms for each further one. A measurement over the application's classes belongs to J7's pilot.

### 3.4 Tests and scans

* `MapperSuite`: 24 tests, green on HotSpot and Node.js, on 3.9.0 and 3.10.1 (`mapper-tests-3.9.0.txt`).
* `forbiddenApiCheck`: the JSON layer as in J1, and now the mapper's 90 class files: 3,702 references, no violation (`forbidden-api-scan-mapper.txt`). The scan allows `com.anjunar.scalaee.reflection` and `com.anjunar.scalaee.property` and forbids their `internal` packages and Reflection's SPI.
* The JSON layer's own tests and `conformanceCheck` still pass.

## 4. Findings

| Id | Finding | Consequence |
|---|---|---|
| F-J2-1 | `@JsonAlways` exempted the property from the view, but the view still filtered below it: the `links` of a post came out as `[{}]` in every narrow view. | Fixed: below an `@JsonAlways` property everything is selected. 6.9 now says so. |
| F-J2-2 | A polymorphic position whose collection was empty escaped 6.10 at first use: `write(Zoo())` with no animals gave `{"animals":[]}`, and the error came with the first `Dog`. | Fixed: a property's positions are checked whenever it is written, empty or not. `preload` found it already. |
| F-J2-3 | A `def` or `lazy val` opted in with `@JsonProperty` was marked as bound for input. | Fixed: code is output only (6.2's table). |
| F-J2-4 | An annotation on a private member is not seen: Reflection does not describe private members of an ordinary class (they are described only for classes that derive `PrivateAccess`, Refl. ADR-027), and a logical property is public by definition (Prop. 13.4). 6.10's "an annotation on a member that is not bound" therefore holds for public members that are not bound, not for private ones. | Open. The test stays as a documented limit. Either 6.10 is narrowed, as draft 0.4 does, or Reflection is asked to report annotated private members (a candidate for an RR to Reflection; the owner's call). |
| F-J2-5 | The conformance program's own codec wrote a `Double` with `toString` and printed `1.0` on HotSpot and `1` on Node.js. | The rule of 5.3 holds for codecs too: a codec writes numbers through `Json.Num`. Fixed in the test; a sentence for the guide (J6). |
| F-J2-6 | Under sbt 2 the root project and the mapper had the same name and therefore the same output directory. | The root is now `scala-ee-json-mapper-root`; it is not published. |

## 5. Decisions taken in J2

Recorded in draft 0.4 of the architecture, which cites this report:

1. **`BindingMode`** is the name of the option of 6.2 (`BindingMode.All`, `BindingMode.Annotated`): `Binding` is the name of the metadata trait (6.1). Q-J14 is unchanged; the default is `All`.
2. **Overloads, not default arguments.** `write(value)`, `write(value, view)`, `write(value, view, options)`, `schema`, likewise: a default `View.all[T]` would need the `TypeToken` of a later parameter list. The forms that take Reflection's `Type` take a view that may be `null`, meaning all.
3. **`JsonMapper` is a plain trait in J2.** Being a described trait (15.1) matters only for CDI's client proxy; it is decided in J5 with the CDI module.
4. **Schemas** (13.1): the root is written inline and every described class below it under `$defs`, once per selection (applied type, view node, required node), named by its type name with `_2`, `_3` for further selections; a position that meets the root's own selection refers to `#`. A polymorphic position is `anyOf` of `allOf[$ref, {type key: const}]`, sealed candidates in declaration order, open ones by type name. `Long` written as a string is `"type": "string"` with a pattern. For `Update`, the constructor properties of an immutable value are accepted, since such a value is rebuilt (6.6).
5. **Narrowings apply at the view's root** (7.2 rule 7): `View[Entity](…).narrow[Admin](…)` selects in an `Admin` at the root. A narrowing at a nested polymorphic position needs a path to say where; that is left for J3, when input needs the same.
6. **Inclusion** omits nothing of an object's identity, and applies to the entries of an inlined map as to properties.
7. **A codec that throws `IllegalArgumentException`** on output gives the problem `invalid-value`; any other exception propagates (14.4).
8. **The type key everywhere** (the option of 6.7) is written for a class that has a described base class or sealed children.
9. **No lazy val in the mapper either.** What a polymorphic position finds on first use is kept in a `ConcurrentHashMap`; the scan now checks the mapper's class files.
10. **Exact sizes** (18.1): the writer fills one reusable frame per depth of the walk and builds each vector at its exact size (B-J3).

## 6. Reproducing

```
sbt "scalaEeJsonMapperTests/test; scalaEeJsonMapperTestsJS/test"
sbt mapperConformanceCheck            # SCALA_EE_SKIP_NATIVE_IMAGE=1 skips the native image
sbt forbiddenApiCheck
sbt mapperBench/run
SCALA_EE_SCALA_VERSION=3.10.1 sbt "scalaEeJsonMapperTests/test; scalaEeJsonMapperTestsJS/test; mapperConformanceCheck"
```

The sbt server reads environment variables when it starts: `sbt shutdown` first.

## 7. Evidence (E-J5)

| File | Content |
|---|---|
| `mapper-conformance-summary-3.9.0.txt` | The four targets on 3.9.0, with the tool versions |
| `mapper-conformance-summary-3.10.1.txt` | HotSpot and Node.js on 3.10.1 |
| `mapper-tests-3.9.0.txt` | The 24 unit tests on HotSpot and Node.js |
| `forbidden-api-scan-mapper.txt` | The scan of the mapper's class files |
| `bench.txt` | B-J1, B-J3, B-J6 |

## 8. Next

J3: `read`, `prepare` and `apply`, the resolver's rounds, collections, input rules and `Patch` (21.2), on the bindings and views built here. The open owner questions stay as they were: Q-J1 to Q-J3, and Q-J14 for the default binding mode; F-J2-4 adds a small one.
