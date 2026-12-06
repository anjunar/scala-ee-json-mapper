# Phase J4 — validation per object, JSON names, constraints in schemas, `-time`: report

| | |
|---|---|
| Phase | J4 of docs/ARCHITECTURE.md 21.2: validation, JSON names in paths, constraints in schemas, `-time` |
| Started | 2026-12-06, at the owner's "Ja bitte starte die Validierung" after J3 |
| Owner's decisions | Q-J11 on 2026-12-06, "@Valid brauchen wir ja nicht, weil der Mapper ja eh den kompletten baum durchgeht": every object a document writes into or creates is validated by a call of its own, without cascading. The same message approved publishing Validation's master (core and `-property`, JVM and Scala.js) to `~/.ivy2/local` for this phase |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, not pushed |
| Acceptance (21.2) | The findings of 10.3 as tests; violations with document paths; schemas as golden files: **met** (section 3) |
| Evidence | `docs/j4/evidence/`, cited as E-J7 |

## 1. The result in brief

* **Every object a document writes into or creates is validated, each by a call of its own, without cascading** (10.1, ADR-J08, accepted by the owner as Q-J11). An existing object with planned writes gets `validateChanges` with the planned values; a created object that the plan places gets `validate`; a rebuilt immutable value gets `validateChanges` with what the document gives it; a root the caller declared new gets all its constraints. The problems come at document positions, with JSON names.
* **The findings of 10.3 are tests.** Each of the three cases that one call on the root with a change tree misses is shown side by side with that call on Validation's published engine, and the calls per object report it (section 3.1). With a cascading factory the module gives the same problems, because it keeps only a call's own violations (F-J4-2); draft 0.6 expected half of finding 2 to stay inexact.
* **Violations come with the other problems of a document**, so a client learns everything at once; an object with a problem at one of its own keys, and a new object that cannot be built, are not validated (F-J4-1).
* **Schemas carry the constraints** for `Create` and `Update`: lengths, sizes, bounds, anchored patterns, formats, `const` and `required`, mapped by the JSON form a property has (13.1).
* **Two modules are new.** `scala-ee-json-mapper-validation` (161 lines) plugs Scala EE Validation in through the core's SPI. `scala-ee-json-mapper-time` (92 lines) has the codecs of twelve `java.time` types. The core never names a type of Validation (4.1, F-J4-4). The mapper's main code grows from 3,314 to 3,671 lines. The scenarios and models add 334 lines.
* **The conformance program prints the same 877 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`**, identical to 42 golden files, six of them new; on Scala 3.10.1 on HotSpot and Node.js too. The JSON layer's program and every golden file of J1 to J3 are unchanged.
* **The first run on Node.js failed on one line**: `Year.parse` reads differently on the JDK and in `scala-java-time`, so the codec reads a year itself (F-J4-5).
* **B-J2 holds on average**: 0.86 for creating, 0.96 with holders and 0.80 for merging over five runs; holders reached 1.02 in two of them, close to the line as in J3 (section 3.5).

## 2. What was built

| Path | Content |
|---|---|
| `mapper/…/json/mapper/spi/Spis.scala` | The SPI `ObjectValidator` (`validateChanges`, `validate`, `constraints`), `SchemaFact` and `ConstraintFacts` (15.3) |
| `…/mapper/Options.scala` | `ValidationScope` (`Affected`, `All`); `MergeOptions.groups` and `scope` with `withGroups`, `withScope` (10.5) |
| `…/mapper/Problems.scala` | `Problem.template`, `constraint`, `source`, `under(prefix)`; the JSON form with `template` and `constraint`; parameters that are no JSON scalar as text that is the same on every platform (14.1, 14.3) |
| `…/mapper/Binding.scala` | `MemberNames`, a member's JSON name in the mapper's bindings (10.4) |
| `…/mapper/JsonMapper.scala` | `validator` and `memberNames` on the mapper; `validator(v)` and `memberNames` on the builder, which answers from the bindings once the mapper is built (15.1, 15.2) |
| `…/mapper/internal/Reader.scala` | The calls of 10.1: the objects written into (`Subject`) or created, in the order phase 1 meets them; with a validator the plan is made also when phase 1 found problems, from what can be realized; the rules of F-J4-1 |
| `…/mapper/internal/SchemaWriter.scala` | Constraint facts per property for `Create` and `Update`, turned into keywords by the JSON form; the stricter bound wins; an `Option`'s branch that is not `null` (13.1) |
| `mapper-validation/…/validation/MapperValidation.scala` | `NoCascade`; `validation(factory)` and `propertyNames` on the mapper's builder; `forMapper(builder)` on Validation's builder; `problem.violation`; `unwrapperFor`; the factory as `ObjectValidator`, which keeps a call's own violations by their `leaf`, makes each violation a problem and maps constraints to facts |
| `mapper-time/…/time/JavaTime.scala` | `javaTime()` on the builder; the codecs of `Instant`, `OffsetDateTime`, `ZonedDateTime`, `LocalDateTime`, `LocalDate`, `LocalTime`, `OffsetTime`, `Duration`, `Period`, `YearMonth`, `Year`, `MonthDay` with schema formats and patterns (6.4) |
| `mapper-tests/…/conformance/ValidationScenarios.scala` | The scenarios `validation-findings`, `validation-objects`, `validation-with-problems`, `validation-names`, `validation-schemas`, `time-codecs` |
| `mapper-tests/…/conformance/model/validated/Validated.scala` | The models: `Order`, `OrderLine`, `Customer`, `Money`, `Booking` (a cross-property constraint), `Catalogued` (every mapped constraint), `Event` (every `java.time` type), the group `Strict` |
| `build.sbt` | The modules `scalaEeJsonMapperValidation` and `scalaEeJsonMapperTime` (JVM and Scala.js), Validation 1.0.0-SNAPSHOT, `scala-java-time` 2.6.0 on Scala.js and its time-zone database for the tests; the scans of both modules |

## 3. Acceptance

### 3.1 The findings of 10.3 as tests

`validation-findings` builds Validation's own validator for one call on the root with a change tree, as Val. 9.5 words it, next to the mapper's calls per object, on the same objects and documents:

| Case | One call on the root | Calls per object |
|---|---|---|
| Finding 1: a change below a property without `@Valid` (`{'customer':{'id':1,'name':''}}`) | no violation | `/customer/name` `@NotBlank` |
| Finding 2: an element merged in place (`{'lines':[{'id':100,'quantity':0}]}`) | no violation: the element is validated in its old state | `/lines/0/quantity` `@Min` |
| Finding 2, second half: an existing object with invalid stored data newly referenced under `@Valid` (`{'buyer':{'id':2}}`) | `buyer.e_mail` `@NotBlank`: stored data blocks the update | no problem; the reference is planned |
| Finding 3: two elements merged in place | no form for it | both, each at its document position |

The same four documents with a factory that cascades give the same problems as with `NoCascade` (F-J4-2).

### 3.2 Violations with document paths

`validation-objects` covers the rows of 10.1 and their limits: a new root validated whole; a root declared new with its changes pending, also when they change nothing; an existing object by its changed properties (`Affected`), and whole with `ValidationScope.All`; a document that changes nothing makes no call; groups (`@Size` in `Strict` counts only with it); a cross-property constraint that depends on a changed property (`/to` `@GreaterThan`); a rebuilt value with what the document gives it, and elements of a holder at their positions (`/tags/1`, `/total/amount`); the size of a list holder with new elements; an object created and not placed is not validated; an object the document does not touch is not validated, whatever refers to it.

`validation-with-problems` covers F-J4-1. `validation-names` shows `@JsonProperty("e_mail")` in a path, also for a call on the factory that does not go through the mapper; a snake-case naming strategy (`/strict_only`); paths into a list and a map (`/codes/0`, `/scores/Ab`); and the JSON form of 14.3 with `template`, `constraint` and parameters, among them arrays and an enum as text. The violation is held typed (`problem.violation`).

### 3.3 Schemas as golden files

`validation-schemas` prints the schemas of `Catalogued`, which carries every constraint the table of 13.1 maps, for `Create`, `Update` and `Output`, and of `Order` with its `$defs`, and checks that a mapper without a validator gives `Create` without constraints. Among the details: `small` (`@Min(-5)` on an `Int`) keeps the type's `maximum`; `price` has `exclusiveMinimum` from `@DecimalMin(inclusive = false)`; `sku` has the pattern anchored as `^(?:[A-Z]{2}[0-9]+)$`; `word`, whose pattern has a flag, has none; `codes` has `minItems` and its items `maxLength`; `scores` has `maxProperties`, `propertyNames` with the keys' pattern and `additionalProperties` with the values' minimum; `accepted` has `const: true`; `contact` constrains the branch of its `Option` that is not `null`; `Output` carries no constraint; `required` of `Create` includes the properties `@NotNull`, `@NotBlank` and `@NotEmpty` require.

### 3.4 `-time`

`time-codecs` writes an object with every `java.time` type, reads it back and compares, shows that a local date-time without seconds stays without, reads text that does not parse as `invalid-value` at its path with what was expected, prints the schema, and shows that a mapper without the codecs refuses the class with a `BindingException` (6.10).

### 3.5 B-J2

`ReadBench` as in J3, without a validator on either side, since the old mapper's side validates with a `Validator` that finds nothing (`read-bench.txt`). Three runs of the J4 tree on an idle machine:

| Run | Creating, constructor vars | Creating, holders | Merging into the page |
|---|---:|---:|---:|
| 1 | 0.89 (83.7 µs against 94.2) | 1.02 (96.1) | 0.82 (86.4 against 106.0) |
| 2 | 0.89 (85.9 against 96.2) | 1.02 (98.4) | 0.77 (83.8 against 108.3) |
| 3 | 0.84 (82.0 against 97.4) | 0.95 (92.9) | 0.80 (86.1 against 107.5) |

J3 measured 0.86 to 0.90, 0.98 and 0.78 to 0.79. To tell a cost of J4 from the spread of runs, the J3 commit, exported with `git archive`, and the J4 tree ran one after the other, twice each, on a machine that was loaded at the time, so that both sides took about twice as long. The J3 commit gave 0.78 and 0.81, holders 0.90 and 0.94, merging 0.78 and 0.79; the J4 tree 0.86 and 0.80, holders 0.94 and 0.88, merging 0.82 and 0.78. The new mapper's rows took 1 to 7 % more under J4, while the old mapper's rows of the same runs differed by up to 9 %.

**B-J2 holds on average** (creating 0.86, holders 0.96, merging 0.80 over the five runs of J4), and holders stay at the line, where J3 left them: two of the five runs gave 1.02. What J4 adds without a validator is a test per realized value for a part that cannot be built and a few tests of a flag; nothing more is allocated (the bytes per operation are within the spread of the J3 commit's runs, for creating a little fewer) and nothing is hashed.

### 3.6 Platforms, tests and scans

* **The conformance program**: 42 scenarios, 877 lines, identical on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS` on 3.9.0 (`mapper-conformance-summary-3.9.0.txt`), and on HotSpot and Node.js on 3.10.1 (`mapper-conformance-summary-3.10.1.txt`). The annotation class names in the problems' JSON form (`Class.getName`) are the same under `fullLinkJS`; the time zones of `ZonedDateTime` come from `scala-java-time-tzdb` on Node.js.
* **The JSON layer's program** (J1): 11 scenarios, 339 lines, unchanged on every target (`json-conformance-summary-3.9.0.txt`).
* **`MapperSuite`**, its 25 tests, is green on HotSpot and Node.js, on 3.9.0 and 3.10.1 (`mapper-tests-3.9.0.txt`, `mapper-tests-3.10.1.txt`); the JSON layer's suites, whose code J4 does not change, passed too. J4's cases are in the conformance program, which runs on every target.
* **`forbiddenApiCheck`**: the mapper's 161 class files, 6,653 references, 0 violations, whose only references into Property's `internal` are still `Context`'s batch entry points (`forbidden-api-scan-mapper.txt`); the validation module's 8 class files, 412 references, 0 violations, which may reference Validation's and Property's public API but no package `internal` of a sibling or of the mapper (`forbidden-api-scan-validation.txt`); the time module's 5 class files, 245 references, 0 violations (`forbidden-api-scan-time.txt`). No volatile field, monitor or atomic in either.

## 4. Findings

| Id | Finding | Consequence |
|---|---|---|
| F-J4-1 | **Validation beside other problems.** 10.1 did not say what happens when a document has a type mismatch in one place and a violation in another. Stopping at the decode problems hides the violations until the client fixes the first ones, and the old mapper reported both. But a constraint must not judge an object whose state the document does not describe. | With a validator the plan is made also when phase 1 found problems, from what can be realized. An object with a problem at one of its own keys is not validated; neither is a new object that cannot be built, nor anything that holds it. The violations follow phase 1's problems; nothing is written, as before (10.1). Without a validator a call with problems ends before the plan, as in J3 |
| F-J4-2 | **A cascading factory can be exact.** Validation's engine names as `leaf` the object a constraint was evaluated on. Keeping only the violations whose `leaf` is the validated object drops what the cascade found elsewhere: if the document touches that object, its own call reports it; if not, it is not validated. | The fallback of 10.3 is exact, the second half of finding 2 included; the scenarios show the same problems with both factories. R-J3 is narrowed to the condition of F-J4-3 |
| F-J4-3 | **The factory's unwrapper and the mapper's must agree.** The engine unwraps the object it is given and names the unwrapped object as `leaf`. A factory that unwraps what the mapper left wrapped would have every violation dropped by the filter of F-J4-2. | Documented in 10.3, 16.2 and R-J3; `unwrapperFor(u)` gives the mapper Validation's unwrapper. The CDI module (J5) is to wire one bean into both. Not tested: no model of J4 is a proxy |
| F-J4-4 | **The core cannot name Validation's types**, yet 10.5, 14.1 and 15.1 did: `ChangeScope`, `Option[Violation]`, `PropertyNameProvider`. | The core has its own `ValidationScope`, a problem's `source` with `template` and `constraint`, and `MemberNames`; the validation module maps the scope, offers `problem.violation` and adapts the names as `propertyNames` (4.1, 15.1) |
| F-J4-5 | **`Year.parse` reads differently on the JDK and in `scala-java-time`.** The JDK reads one digit and more and a `+`; `scala-java-time` 2.6.0 wants four digits, so `-44`, which `Year.toString` writes, did not read back on Node.js. The JVM and the native image passed. | The codec reads a year as up to nine digits with an optional minus sign, as many as a `Year` has, and writes `toString`; `+2026` is `invalid-value` everywhere. The scenario tests it (6.4, 17) |
| F-J4-6 | **The old mapper cut local times to the minute.** It wrote `LocalDateTime` and `LocalTime` with a formatter without seconds, so a round trip lost seconds and fractions. | The codecs write `toString`, which keeps them; a value without seconds stays without. A deviation from the old mapper, for Q-J7's list. The types with an offset write their seconds always, so that their text is an RFC 3339 date-time (6.4) |
| F-J4-7 | **The builder's names need the mapper's bindings**, which exist only after `build()`, while the factory that uses them is built first (10.4). A `@volatile` field to hand them over is forbidden by the scan. | The builder keeps the built bindings in a `ConcurrentHashMap` of one entry and answers from it, or with the member's own name before the build |
| F-J4-8 | **What a constraint says depends on the JSON form.** `@Size` is `minLength` on a string, `minItems` on an array and `minProperties` on an object; `@Min` on an `Int` meets the type's own `minimum`. | The module gives facts in the mapper's terms (`SchemaFact`), and the core chooses the keywords by the schema's type; of two bounds the stricter wins (13.1) |
| F-J4-9 | **Some constraints have no faithful schema.** A `@Pattern` with flags has no portable form; `@NotBlank` is stricter than `minLength: 1`, which accepts white space; a cross-property constraint has none. | The pattern with flags gives nothing; `@NotBlank` gives `minLength: 1` and `required`, the closest a schema says; cross-property constraints give nothing (13.1, 13.2) |
| F-J4-10 | **A violation's parameters are not all JSON scalars**: `@Pattern`'s flags are an array, `@UUID`'s letter case an enum. `String.valueOf` of an array differs between platforms. | Arrays and sequences are written as `"[a, b]"`, enums by name, classes by name, the same on every target (14.3) |

## 5. Decisions taken in J4

Recorded in draft 0.7 of the architecture, which cites this report:

1. **Validation per written object, without cascading** (10.1): the owner's answer to Q-J11. ADR-J08 is accepted.
2. **The SPI passes values, not Validation's types**: `validateChanges(obj, changes: Map[String, Any], scope, groups)` with the planned logical values in the plan's order; the module makes each a `Change.Set` (10.2, 15.3).
3. **A rebuilt value is validated with what the document gives it** (`validateChanges` with the given properties and the call's scope), not whole: the rest of it is the existing value's, which the document did not touch.
4. **The rules of F-J4-1** for violations beside other problems.
5. **The module keeps a call's own violations by their `leaf`** (F-J4-2); `NoCascade` stays what `forMapper` installs, since it saves the cascade's work.
6. **`forMapper(builder)`** sets the three settings of the mapper's factory: names, holders as logical values, no cascades. It is an extension of Validation's builder in the mapper's module, so Validation needs no change; XR-J1's optional convenience stays optional.
7. **Constraint facts are a core SPI** (`SchemaFact`, `ConstraintFacts`), turned into keywords by the JSON form (F-J4-8). Only the group `Default` counts; a composed constraint gives what its parts give, read from its attributes so that an override such as `@Range` gives its own bounds.
8. **Facts apply to `Create` and `Update`**, not to `Output`, which describes what the mapper writes.
9. **The `java.time` forms** of 6.4, with the deviation of F-J4-6 and the year of F-J4-5. `scala-java-time` 2.6.0 on Scala.js; its time-zone database is the application's choice and only the tests depend on it.
10. **`Problem` holds the violation as `source`**, with `template` and `constraint` as strings, so that the core renders the JSON form without Validation (F-J4-4).

## 6. Reproducing

```
sbt "test; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck"
sbt "mapperBench/runMain com.anjunar.scalaee.json.mapper.bench.ReadBench"
SCALA_EE_SCALA_VERSION=3.10.1 SCALA_EE_SKIP_NATIVE_IMAGE=1 sbt "test; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck"
```

The sbt server reads environment variables when it starts: `sbt shutdown` first. Validation 1.0.0-SNAPSHOT (core and `-property`, JVM and Scala.js) must be in `~/.ivy2/local`.

## 7. Evidence (E-J7)

| File | Content |
|---|---|
| `mapper-conformance-summary-3.9.0.txt` | The four targets on 3.9.0, with the tool versions |
| `mapper-conformance-summary-3.10.1.txt` | HotSpot and Node.js on 3.10.1 |
| `mapper-tests-3.9.0.txt`, `mapper-tests-3.10.1.txt` | The unit tests on HotSpot and Node.js |
| `json-conformance-summary-3.9.0.txt` | The JSON layer's conformance program, unchanged |
| `forbidden-api-scan-mapper.txt`, `forbidden-api-scan-validation.txt`, `forbidden-api-scan-time.txt` | The scans of the class files |
| `read-bench.txt` | B-J2 after J4 |
| `node-year-failure.txt` | The first run's difference on Node.js (F-J4-5) |

## 8. Next

J5: the CDI module and the policy's bridge (21.2). It needs CDI 1.0 and the Property Policy, which exists only as a pilot (Q-J3). The browser can use the mapper now, with what J6 adds for it. For the owner: Q-J1 to Q-J3 and Q-J14 stay as they were; Q-J11 is decided. F-J4-6 is one more deviation from the old mapper for Q-J7.
