# Phase J3 — `read`, `prepare`, `apply`: report

| | |
|---|---|
| Phase | J3 of docs/ARCHITECTURE.md 21.2: `read`, `prepare` and `apply`, the resolver's rounds, collections, input rules, problems, `Patch` |
| Started | 2026-12-06, at the owner's "dann mal weiter" after J2 |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, not pushed |
| Acceptance (21.2) | The pilot's scenarios (E-P39); the old mapper's tests as a regression list; on random graphs, merging what was just written changes nothing and notifies nobody; B-J2: **met** (section 3.5) |
| Evidence | `docs/j3/evidence/`, cited as E-J6 |

## 1. The result in brief

* The mapper's second half is built in the module `mapper/`: phase 1 (decode beside the target, the input rules of 9.2 with refinements 1 and 2, the resolver's rounds of 9.4, creation of 6.6 and 9.3, the plan of 9.5 and 9.7), phase 2 (`apply()` with its stale check inside one `Property.batch`), `read`, `prepareNew`, `merge`, `prepare`, `Patch` (9.8), the resolver SPI with `EntityResolver.contained` and `.none`, and the narrowing of a view below the root (`narrowAt`, 7.2 rule 7). The mapper's main code grows from 1,654 to 3,092 lines; the J3 scenarios, models and the copy of the pilot's model add 1,070 lines of tests. The JSON layer gains one method (decision 12).
* **The conformance program prints the same 737 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`**, identical to 35 golden files, 21 of them new; on Scala 3.10.1 on HotSpot and Node.js too.
* **The pilot's scenarios** (Prop. E-P39) run on the mapper with the pilot's own model, documents and listeners: the graph merge delivers the same 15 listener calls once, after the whole graph is written; merging an object's own document plans nothing and notifies nobody; the errors, the policies, the nested merge and the listeners come out as the pilot's but for the differences of section 3.2.
* **The old mapper's input tests** are a regression list of 29 lines named after their suites (section 3.3), two of them marked as changed by design.
* **Random graphs**: on 60 pairs of graphs of the pilot's model, merging what was just written plans nothing, notes nothing and notifies nobody; `write(read(write(x))) == write(x)`; merging `write(y)` into `x` gives `write(y)` up to the order of sets (F-J3-1), keeps every object matched by identity and notifies each holder at most once; a document with a problem changes nothing.
* **B-J2 is met**: creating the page of 50 posts from its text takes 0.86 times `json-mapper` 1.2.0's time (0.98 with holders), merging the document into the page it was written from 0.78. The first measurement was 1.43 for creating; the profile showed objects hashed by identity and constructor arguments passed by name (F-J3-9).
* Ten findings (section 4), two of them for the owner: the order of a set holder (F-J3-1) and the same new identity at two places of a document (F-J3-3).

## 2. What was built

| Path | Content |
|---|---|
| `mapper/…/json/mapper/JsonMapper.scala` | `read`, `prepareNew`, `merge`, `prepare` (each with view and options, and a form that takes Reflection's `Type`), `patch`, `prepare(patch, target)`, `withResolver`, `resolver`; the builder's `resolver` and `inputRules` (15.1, 15.2) |
| `…/mapper/Changes.scala` | `PlannedChange`, `Applied`, `PreparedChange` with `apply()` and its stale check, `Patch` (9.7, 9.8) |
| `…/mapper/Options.scala` | `InputRules` with `lenient` and `strict`, `MergeOptions` with `withRules`, `withTarget`, `newTarget` (9.2, 9.3) |
| `…/mapper/Problems.scala` | `Note`, `StaleChangeException`; `JsonMappingException` is now an `IllegalArgumentException` (14.4) |
| `…/mapper/View.scala` | `narrowAt(path, view)`, `View.Narrowing` (7.2 rule 7) |
| `…/mapper/spi/Resolver.scala` | `EntityResolver`, `ReferenceRequest`, `Resolution`, `EntityResolver.contained` and `.none` (9.4) |
| `…/mapper/internal/Reader.scala` | Phase 1: the decoded document as a tree of pending values, the rules, identity and matching, the rounds, construction, the plan, the note `not-placed` |
| `…/mapper/internal/PatchCheck.scala` | What `patch` checks without a target (9.8) |
| `…/mapper/internal/Show.scala` | Values as one line for planned changes and notes, the same on every platform |
| `…/mapper/internal/Bindings.scala`, `Forms.scala`, `Writer.scala`, `ViewNode.scala` | What a property needs for input (current value, equality, `isBound`, the write, constructor arguments, the empty value of a new object), one property written for refinement 1, narrowings below the root |
| `mapper-tests/…/conformance/` | `InputScenarios` (13 scenarios), `PilotScenarios` (7), `RandomGraphs` (1); models in `model/Input.scala`, the pilot's model copied to `model/pilot/` |
| `mapper-bench/…/ReadBench.scala` | B-J2 against `json-mapper` 1.2.0 |
| `json/…/Json.scala`, `JsonReader.scala`, `js/JsJson.scala` | `Json.Obj.distinctNames`, known for what the reader built while it rejected duplicates and for `fromJs` (decision 12); the J1 conformance program prints it |

## 3. Acceptance

### 3.1 The conformance program

The 14 scenarios of J2 are unchanged. The new ones:

| Scenario | What it shows |
|---|---|
| `read` | Every shape of J2 read back: `write(read(write(x))) == write(x)` for holders, constructor vars, every form of 6.4, sealed and open hierarchies, `Data[Customer]`, `Page[Person]`; an `Option`, a list and a map at the root; a case object; a view on input; a target declared new takes the document's identity; inlined maps are not read yet (decision 9) |
| `read-problems` | All problems of a document at once; the root's form; the type key's three problems; `required` and `construction-failed` (6.6); a holder as a constructor parameter; map keys, enums, ranges; the two `IllegalArgumentException`s of a call that cannot start |
| `merge-holders` | Scalars, an embedded holder merged in place, lists, sets, maps, an immutable value rebuilt with what the document omits; phase 1 notifies nobody; one notification per changed property; merging what was just written plans nothing |
| `merge-rules` | Every case of 9.2 under `lenient` and `strict`; refinement 1 (equal values of refused properties ask for nothing, in both presets); refinement 2 (a property the caller may not read is unknown); `identity-mismatch`, `type-change` and `read-only` at the root; rules on the builder and per call |
| `merge-references` | A `Store` resolver: another identity replaces a reference and writes neither object; a held identity is asked too and merged into; a missing key keeps, `null` clears; an object without an identity is new (rule 3); `null` and `""` are no identity yet (rule 4); identities of the wrong form; `reference-refused`; references in a list; `duplicate-identity`; a view that refuses a reference before the resolver is asked; `type-change` at a polymorphic position, held and loaded; resolvers that break the contract; an exception that propagates |
| `merge-rounds` | An order whose lines and their articles are resolved in two rounds of one call each; a line created with the document's identity; an article merged into in the second round |
| `merge-collections` | Embedded objects in a plain `Vector` by position, in an `Option`, in a map's values by key; sets and maps of values; two spellings of one `Int` key and the note `not-placed` (9.3) |
| `merge-values` | Immutable values rebuilt; rebuilt equal is the current one; a constructor that refuses; a `val` in the constructor of a mutable class; an `Option` identity that is `None` until assigned; holders as constructor parameters |
| `merge-stale` | A planned property changed or bound since phase 1 (`StaleChangeException`, nothing written); a second `apply()`; the same value written meanwhile; a set in another order |
| `merge-access` | What the access control is asked on input: `root` with the state, `nested` with the held object or `null` and `New` for a created one (11.1); `denied`; the root of `prepareNew` and a target declared new |
| `patch` | A patch applied to two targets; its problems found without a target; strict rules; a view; a polymorphic position without a type key; what is decided only at `prepare` |
| `narrowing` | `narrowAt` below the root: written, merged, its schema |
| `regression` | Section 3.3 |
| `pilot-*` (7) | Section 3.2 |
| `random-graphs` | Section 3.4 |

Result (E-J6, `mapper-conformance-summary-3.9.0.txt`): all four targets identical to the golden files, and their raw output identical to the JVM's. On Scala 3.10.1 (`mapper-conformance-summary-3.10.1.txt`): HotSpot and both Node.js links identical.

### 3.2 The pilot's scenarios (E-P39)

`PilotScenarios` runs the pilot's merge scenarios with the pilot's model, copied unchanged but for its package; the mapper learns that `id` is the identity on the builder (`.identity[Address](_.id)` and so on). The resolver is the default, `EntityResolver.contained`, which answers what the pilot's merge did: a held identity is the held object, another one is new.

| Pilot scenario | On the mapper | Difference |
|---|---|---|
| `json-merge-graph` | 12 planned changes, 2 created objects, 2 rounds of 7 identities; the same 15 listener calls, all after the whole graph was written; home, address 12, order 100 and lines 1000 and 1001 kept; address 11 left unwritten; the bidirectional binding intact | The calls come in the plan's order: the root's properties first, then what each round merged into (`home.street` after `scores`). The pilot counted 30 "write actions" including unchanged values; the plan lists only changes |
| `json-merge-unchanged` | No change, no note, no listener call | The pilot noted `total` and `label` as ignored read-only values; refinement 1 (9.2) asks for nothing when a value equals the current one |
| `json-merge-errors` | The same nine problems, with codes; nothing written, nobody notified | Paths are JSON pointers (`/addresses/0/street`), not `$.addresses[0].street`; problems below an identity come in its round, after the root's (F-J3-2) |
| `json-merge-policies` | `lenient`: the same three writes and four notes; `strict`: the same four problems | Codes instead of the pilot's texts |
| `json-merge-nested` | The same identity merged in place, another one replaces it and leaves the old object untouched | — |
| `json-merge-listeners` | A listener's correction is delivered in the same drain; a failing listener surfaces after every write and every other listener | — |

`pilot-write` adds what the pilot had as `json-serialise`, and `read(write(x))`.

### 3.3 The regression list

The old mapper's input tests (`json-mapper` 1.2.0, `core/src/test/scala`) as lines of the scenario `regression`:

| Suite | Lines | Notes |
|---|---|---|
| `InputErrorSpec` | 4 | All errors at once; nothing written while one value is invalid; the root's form; the exception is an `IllegalArgumentException`, as `ErrorRequestException` is, so that handlers keep catching it (decision 1) |
| `EntityReferenceSpec` | 21 | Every case of the suite that is the mapper's; **changed**: `null` and `""` as an identity mean "no identity yet" and the object is new (rule 4 of 6.8), where the old mapper refused them. The cases that validate are J4's |
| `SubtypeSpec` | 2 | The type key under the class's own name and an alias |
| `DecimalSpec` | 2 | `BigDecimal` with every digit; a `Long` beyond 2^53 |
| `OrderingSpec` | 2 | **Changed** for sets (F-J3-1) |
| `TemporalSpec` | — | J4 (`-time`) |
| `LegacyApiSpec` | — | The old API; the successor has no such layer |

`merge-references` shows the same cases with their problems and the resolver's rounds.

### 3.4 Random graphs

`RandomGraphs` draws 60 pairs of customers of the pilot's model with `java.util.Random`, whose sequence is the same on every platform: names, an optional phone, a home address, up to four addresses, roles, tags, scores, up to three orders with up to four lines each, identities from small pools so that two graphs share some. Over all pairs: 1,101 planned changes, 264 created objects, 144 notes (the computed `total` and `label` differ in the other graph's document), 112 rounds, 1,204 notifications, 180 objects kept by identity. All five properties hold (P1 to P5 of the scenario's documentation). In 22 pairs a set kept its own order of the elements it kept (F-J3-1).

### 3.5 B-J2

`ReadBench` reads the document of B-J1, a page of 50 posts with an author, three tags and two links each, from its text, as a service is called: parse and `deserialize` against parse, `prepareNew` or `prepare`, and `apply`. Medians of 15 interleaved rounds of 200 operations after 8 s of warm-up on HotSpot 25 (`read-bench.txt`):

| Task | µs | bytes |
|---|---:|---:|
| `json-mapper` 1.2.0, parse and `deserialize` into a new page | 94.0 | 452,849 |
| new, parse, `prepareNew` and `apply`, constructor vars | 81.2 | 459,088 |
| new, the same, holders | 92.4 | 616,096 |
| `json-mapper` 1.2.0, parse and `deserialize` into the page | 106.2 | 441,385 |
| new, parse, `prepare` and `apply` into the page, holders | 82.9 | 441,416 |
| new, `prepare` and `apply` into the page, the tree given | 48.0 | 177,160 |
| parse only, the new JSON layer | 33.9 | 264,256 |
| parse only, `json-mapper` 1.2.0 | 32.6 | 266,488 |

Creating takes 0.86 times the old mapper's time (0.98 with holders, whose `set` checks each value and whose lists are built empty first), merging 0.78. Both sides do the same work as far as they can: the old mapper reads every object with an `id` as a reference through its `EntityLoader`, so for creating it gets a loader that answers with a new object of that id, and for merging one that answers from a map of the page's objects, which is cheaper than any loader of a service; it validates with a `Validator` that finds nothing. The new mapper creates the posts, which have no `@JsonId`, and merges into them by position. Validation is J4's. Merging the page's own document plans no change on the new side and writes nothing; the old mapper records and runs a write for every value.

The first measurement gave 1.43 for creating, 1.44 with holders, and 0.91 for merging (F-J3-9).

### 3.6 Tests and scans

* `MapperSuite`: the 24 tests of J2 and one of J3 (canonical UUIDs, F-J3-10), green on HotSpot and Node.js, on 3.9.0 and 3.10.1 (`mapper-tests-3.9.0.txt`, `mapper-tests-3.10.1.txt`). J3's other cases are in the conformance program, which runs on every target.
* The JSON layer's conformance program (J1) prints one more line, `distinctNames` for parsed, lenient, large and built objects; its four targets are identical to the golden files again (`json-conformance-summary-3.9.0.txt`), HotSpot and Node.js on 3.10.1 too (`json-conformance-summary-3.10.1.txt`).
* `forbiddenApiCheck`: the mapper's 131 class files, 5,548 references, 0 violations (`forbidden-api-scan-mapper.txt`). The only references into `com/anjunar/scalaee/property/internal/` are `Context`'s batch entry points, which the inlined `Property.batch` expands to; they are allowed by name, as in Property's own build. The JSON layer's 26 class files and its sources and dependencies: 0 violations.
* The JSON layer's unit tests (`JsonSuite`, `JsJsonSuite`) are green on HotSpot and Node.js (`json-tests-3.9.0.txt`).

## 4. Findings

| Id | Finding | Consequence |
|---|---|---|
| F-J3-1 | **A set holder cannot be reordered.** `SetProperty.setAll` keeps the elements it keeps in place and appends new ones (Prop. 7.5). A document that lists a set's elements in another order therefore changes nothing, and the old mapper's `OrderingSpec` ("a set keeps the document's order") no longer holds for elements that stay. | The plan says what the holder will hold (kept elements in place, new ones in the document's order), so `PlannedChange.after` and the result agree; equality of sets ignores order. 9.5 says so. Reordering would need `clear()` and `setAll`, two steps with their events; for the owner whether that is wanted (Q-J15) |
| F-J3-2 | **Problems come in the order phase 1 finds them**: in document order within a round, and below an identity in its round, after the problems of the levels above. 14.1 promised document order. | 14.1 now says so. Clients find problems by path; sorting by document position would need a position per problem, which is cheap to add if a client needs it |
| F-J3-3 | **The same new identity at two places of one document creates two objects.** The resolver is asked once per place; when it answers `New` twice (`contained` does for an identity the target does not hold), each place gets its own object with that identity. | Open, Q-J16. The identity is unique only within an array (`duplicate-identity`). The mapper could create one object per class and identity in a call and merge the second place into it; that needs a rule for two places that disagree |
| F-J3-4 | **The resolver's contract was too strict for `type-change`.** A loaded object of another class than the document names broke the contract (an `IllegalStateException`) instead of being the problem `type-change` of 6.7. | The contract is the declared class of the position and the identity; another class than the type key names is `type-change`. 9.4 rule 6 says so |
| F-J3-5 | **`null` or `""` for the identity of a new object** was decoded as a value, so `"id": null` on a new object was `null-not-allowed`. | Rule 4 of 6.8 applies at every place: the class's own value stays |
| F-J3-6 | **`bytes` compared by reference**: an `Array[Byte]` property planned a change on every merge. | Arrays compare by content |
| F-J3-7 | **Two spellings of one map key** (`"0"` and `"-0"` for an `Int` key): the first value is created and dropped by the second. | Shown with the note `not-placed` (9.3); not a problem of the document |
| F-J3-8 | **Nested options collapse** (6.4): `Some(None)` is written as `null` and read as `None`. | As in J2, documented; a round trip of `Forms` holds because both write `null` |
| F-J3-9 | **B-J2 first missed for creating: 1.43 times the old mapper's time.** A stack sampler showed where: finding the created objects that nothing places walked every value of the result and hashed each by identity, strings included, after building every collection a second time; each constructor call passed its arguments by name, collected through a map per object; each new object searched its fields for a later one of the same name; a `UUID` was checked and then parsed again. | Placing walks the decoded document instead of the objects; the constructor's parameters and their properties are computed once per binding and arguments passed by position; `Json.Obj.distinctNames` (decision 12) spares the search; a `UUID` is parsed in one pass. Creating went to 0.86, holders 0.98, merging from 0.91 to 0.78, with the same output on every target |
| F-J3-10 | **A `UUID` with digits outside ASCII was accepted**: the check used `Character.digit`, which takes, say, Arabic-Indic digits, and `UUID.fromString` parsed them. | The canonical form is ASCII hexadecimal in either case (6.4); a unit test covers the boundaries |

## 5. Decisions taken in J3

Recorded in draft 0.5 of the architecture, which cites this report:

1. **`JsonMappingException` is an `IllegalArgumentException`**, as the old `ErrorRequestException` is, so that an application's handlers keep catching it (14.4).
2. **Phase 1 resolves references**, in rounds, before anything is written. The old mapper loaded them while it wrote. A refused reference therefore stops the whole document, with every other problem of it.
3. **`ReferenceRequest.property` is an `Option`**: an element of a collection at the root of a call has no property.
4. **An identified position with an object without an identity** creates a new object (rule 3), except when the current object has no identity either: then it is merged into, so that an `Option` identity that is `None` until a save assigns it (rule 4) keeps working in a form.
5. **New objects are not compared**: refinement 1 applies to existing objects. A created object takes what the rules accept; a value for a read-only property of a new object is noted.
6. **Notes carry codes**: the strict problem's code, `cleared` for `null` given for a collection, `not-placed`. `PreparedChange.notes` is a `Vector[Note]`.
7. **`Applied.changes` are the planned changes**, now made: `before` the old value, `after` the new one. There is no `AppliedChange` type.
8. **`narrowAt(path, view)`** narrows a polymorphic position below the root (7.2 rule 7); `narrow` is `narrowAt` at the root. Draft 0.4 left this open.
9. **Inlined maps (`@JsonInline`) are written, not yet read.** Their keys are unknown properties on input until J6, which needs them for the client.
10. **Validation is J4's**, as planned: phase 1 has the place for it (between the plan and the result), and `MergeOptions` will carry groups and scope then.
11. **No asynchronous entry point.** The rounds allow `prepareAsync` later (9.4 rule 8); nothing in J3 needs it.
12. **The JSON layer says whether an object's names are distinct** (`Json.Obj.distinctNames`, 5.1). The reader knows it when it rejects duplicate keys, which is its default, and `fromJs` always; for other objects it is searched. It is the one change to `scala-ee-json` in J3, additive, for F-J3-9.

## 6. Reproducing

```
sbt "test; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck"
sbt "mapperBench/runMain com.anjunar.scalaee.json.mapper.bench.ReadBench"
SCALA_EE_SCALA_VERSION=3.10.1 SCALA_EE_SKIP_NATIVE_IMAGE=1 sbt "test; conformanceCheck; mapperConformanceCheck"
```

The sbt server reads environment variables when it starts: `sbt shutdown` first.

## 7. Evidence (E-J6)

| File | Content |
|---|---|
| `mapper-conformance-summary-3.9.0.txt` | The four targets on 3.9.0, with the tool versions |
| `mapper-conformance-summary-3.10.1.txt` | HotSpot and Node.js on 3.10.1 |
| `mapper-tests-3.9.0.txt`, `mapper-tests-3.10.1.txt` | The unit tests on HotSpot and Node.js |
| `json-conformance-summary-3.9.0.txt`, `json-conformance-summary-3.10.1.txt` | The JSON layer's conformance program after decision 12 |
| `json-tests-3.9.0.txt` | The JSON layer's unit tests on HotSpot and Node.js |
| `forbidden-api-scan-mapper.txt` | The scan of the mapper's class files |
| `read-bench.txt` | B-J2 |

## 8. Next

J4: validation per object (10), JSON names in Validation's paths, constraints in schemas and `-time`, on the plan built here. For the owner: Q-J15 (reordering sets) and Q-J16 (one new identity at two places), besides Q-J1 to Q-J3 and Q-J14, which stay as they were.
