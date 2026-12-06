# Phase J3 — `read`, `prepare`, `apply`: report

| | |
|---|---|
| Phase | J3 of docs/ARCHITECTURE.md 21.2: `read`, `prepare` and `apply`, the resolver's rounds, collections, input rules, problems, `Patch` |
| Started | 2026-12-06, at the owner's "dann mal weiter" after J2 |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, not pushed. Afterwards the owner decided Q-J15 and Q-J16; the answer to Q-J16 is implemented and verified the same way (section 9) |
| Acceptance (21.2) | The pilot's scenarios (E-P39); the old mapper's tests as a regression list; on random graphs, merging what was just written changes nothing and notifies nobody; B-J2: **met** (section 3.5) |
| Evidence | `docs/j3/evidence/`, cited as E-J6 |

## 1. The result in brief

* The mapper's second half is built in the module `mapper/`: phase 1 (decode beside the target, the input rules of 9.2 with refinements 1 and 2, the resolver's rounds of 9.4, creation of 6.6 and 9.3, the plan of 9.5 and 9.7), phase 2 (`apply()` with its stale check inside one `Property.batch`), `read`, `prepareNew`, `merge`, `prepare`, `Patch` (9.8), the resolver SPI with `EntityResolver.contained` and `.none`, and the narrowing of a view below the root (`narrowAt`, 7.2 rule 7). The mapper's main code grows from 1,654 to 3,092 lines, 3,314 with the answer to Q-J16; the J3 scenarios, models and the copy of the pilot's model add 1,070 lines of tests, and 81 more for Q-J16. The JSON layer gains one method (decision 12).
* **The conformance program prints the same 785 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`**, identical to 36 golden files, 22 of them new; on Scala 3.10.1 on HotSpot and Node.js too. At the J3 commit it was 737 lines in 35 files; section 9 adds the rest.
* **The pilot's scenarios** (Prop. E-P39) run on the mapper with the pilot's own model, documents and listeners: the graph merge delivers the same 15 listener calls once, after the whole graph is written; merging an object's own document plans nothing and notifies nobody; the errors, the policies, the nested merge and the listeners come out as the pilot's but for the differences of section 3.2.
* **The old mapper's input tests** are a regression list of 29 lines named after their suites (section 3.3), two of them marked as changed by design.
* **Random graphs**: on 60 pairs of graphs of the pilot's model, merging what was just written plans nothing, notes nothing and notifies nobody; `write(read(write(x))) == write(x)`; merging `write(y)` into `x` gives `write(y)` up to the order of sets (F-J3-1), keeps every object matched by identity and notifies each holder at most once; a document with a problem changes nothing.
* **B-J2 is met**: creating the page of 50 posts from its text takes 0.86 times `json-mapper` 1.2.0's time (0.98 with holders), merging the document into the page it was written from 0.78 (0.90, 0.98 and 0.79 after section 9). The first measurement was 1.43 for creating; the profile showed objects hashed by identity and constructor arguments passed by name (F-J3-9).
* Ten findings (section 4), two of them for the owner, who decided both: a set has no order, so a set holder keeps its order (F-J3-1, Q-J15), and one call has one object per class and identity, whose places agree or are the problem `identity-conflict` (F-J3-3, Q-J16, section 9).

## 2. What was built

| Path | Content |
|---|---|
| `mapper/…/json/mapper/JsonMapper.scala` | `read`, `prepareNew`, `merge`, `prepare` (each with view and options, and a form that takes Reflection's `Type`), `patch`, `prepare(patch, target)`, `withResolver`, `resolver`; the builder's `resolver` and `inputRules` (15.1, 15.2) |
| `…/mapper/Changes.scala` | `PlannedChange`, `Applied`, `PreparedChange` with `apply()` and its stale check, `Patch` (9.7, 9.8) |
| `…/mapper/Options.scala` | `InputRules` with `lenient` and `strict`, `MergeOptions` with `withRules`, `withTarget`, `newTarget` (9.2, 9.3) |
| `…/mapper/Problems.scala` | `Note`, `StaleChangeException`; `JsonMappingException` is now an `IllegalArgumentException` (14.4) |
| `…/mapper/View.scala` | `narrowAt(path, view)`, `View.Narrowing` (7.2 rule 7) |
| `…/mapper/spi/Resolver.scala` | `EntityResolver`, `ReferenceRequest`, `Resolution`, `EntityResolver.contained` and `.none` (9.4) |
| `…/mapper/internal/Reader.scala` | Phase 1: the decoded document as a tree of pending values, the rules, identity and matching, the rounds, construction, the plan, the note `not-placed`; one object per class and identity (section 9) |
| `…/mapper/internal/PatchCheck.scala` | What `patch` checks without a target (9.8) |
| `…/mapper/internal/Show.scala` | Values as one line for planned changes and notes, the same on every platform |
| `…/mapper/internal/Bindings.scala`, `Forms.scala`, `Writer.scala`, `ViewNode.scala` | What a property needs for input (current value, equality, `isBound`, the write, constructor arguments, the empty value of a new object), one property written for refinement 1, narrowings below the root |
| `mapper-tests/…/conformance/` | `InputScenarios` (14 scenarios), `PilotScenarios` (7), `RandomGraphs` (1); models in `model/Input.scala`, the pilot's model copied to `model/pilot/` |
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
| `merge-identities` | Section 9: a new identity at two places, the second naming only the identity; places that agree, the second adding a name; places that contradict each other (`identity-conflict`); an identity held at one place and not at another; the root's identity below the root, agreeing and contradicting; `contained`'s `Existing` in a later round than its `New`; new objects that refer to each other through holders, and through constructor parameters (`cycle`); a constructor parameter that a later place gives, and `required` after the rounds |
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

`RandomGraphs` draws 60 pairs of customers of the pilot's model with `java.util.Random`, whose sequence is the same on every platform: names, an optional phone, a home address, up to four addresses, roles, tags, scores, up to three orders with up to four lines each, identities from small pools so that two graphs share some. A customer's home may be one of its addresses; since section 9 a graph holds one object per identity, as a document names one, and an order's lines are its own (order 100 has lines 1000 to 1003, order 101 lines 1010 to 1013). Before, two different addresses could carry one identity, which a document cannot express. Over all pairs: 1,116 planned changes, 242 created objects, 144 notes (the computed `total` and `label` differ in the other graph's document), 113 rounds, 1,222 notifications, 185 objects kept by identity (at the J3 commit, with the old graphs: 1,101, 264, 144, 112, 1,204 and 180). All five properties hold (P1 to P5 of the scenario's documentation). In 20 pairs a set kept its own order of the elements it kept (F-J3-1).

### 3.5 B-J2

`ReadBench` reads the document of B-J1, a page of 50 posts with an author, three tags and two links each, from its text, as a service is called: parse and `deserialize` against parse, `prepareNew` or `prepare`, and `apply`. Medians of 15 interleaved rounds of 200 operations after 8 s of warm-up on HotSpot 25 (`read-bench.txt`):

| Task | µs | bytes |
|---|---:|---:|
| `json-mapper` 1.2.0, parse and `deserialize` into a new page | 96.5 | 488,945 |
| new, parse, `prepareNew` and `apply`, constructor vars | 86.7 | 453,608 |
| new, the same, holders | 94.7 | 610,616 |
| `json-mapper` 1.2.0, parse and `deserialize` into the page | 108.4 | 477,481 |
| new, parse, `prepare` and `apply` into the page, holders | 85.9 | 435,136 |
| new, `prepare` and `apply` into the page, the tree given | 47.9 | 170,880 |
| parse only, the new JSON layer | 33.8 | 264,256 |
| parse only, `json-mapper` 1.2.0 | 31.6 | 266,488 |

Creating takes 0.90 times the old mapper's time (0.98 with holders, whose `set` checks each value and whose lists are built empty first), merging 0.79. These are the numbers after section 9; at the J3 commit they were 0.86, 0.98 and 0.78. The page's posts carry no `@JsonId`, so section 9's registry is not on its path; the difference is within the spread of runs (a run on the loaded machine just before gave 0.77, 0.91 and 0.83 at twice the times on both sides). Both sides do the same work as far as they can: the old mapper reads every object with an `id` as a reference through its `EntityLoader`, so for creating it gets a loader that answers with a new object of that id, and for merging one that answers from a map of the page's objects, which is cheaper than any loader of a service; it validates with a `Validator` that finds nothing. The new mapper creates the posts, which have no `@JsonId`, and merges into them by position. Validation is J4's. Merging the page's own document plans no change on the new side and writes nothing; the old mapper records and runs a write for every value.

The first measurement gave 1.43 for creating, 1.44 with holders, and 0.91 for merging (F-J3-9).

### 3.6 Tests and scans

* `MapperSuite`: the 24 tests of J2 and one of J3 (canonical UUIDs, F-J3-10), green on HotSpot and Node.js, on 3.9.0 and 3.10.1 (`mapper-tests-3.9.0.txt`, `mapper-tests-3.10.1.txt`). J3's other cases are in the conformance program, which runs on every target.
* The JSON layer's conformance program (J1) prints one more line, `distinctNames` for parsed, lenient, large and built objects; its four targets are identical to the golden files again (`json-conformance-summary-3.9.0.txt`), HotSpot and Node.js on 3.10.1 too (`json-conformance-summary-3.10.1.txt`).
* `forbiddenApiCheck`: the mapper's 132 class files, 5,641 references, 0 violations (`forbidden-api-scan-mapper.txt`, after section 9). The only references into `com/anjunar/scalaee/property/internal/` are `Context`'s batch entry points, which the inlined `Property.batch` expands to; they are allowed by name, as in Property's own build. The JSON layer's 26 class files and its sources and dependencies: 0 violations.
* The JSON layer's unit tests (`JsonSuite`, `JsJsonSuite`) are green on HotSpot and Node.js (`json-tests-3.9.0.txt`).

## 4. Findings

| Id | Finding | Consequence |
|---|---|---|
| F-J3-1 | **A set holder cannot be reordered.** `SetProperty.setAll` keeps the elements it keeps in place and appends new ones (Prop. 7.5). A document that lists a set's elements in another order therefore changes nothing, and the old mapper's `OrderingSpec` ("a set keeps the document's order") no longer holds for elements that stay. | The plan says what the holder will hold (kept elements in place, new ones in the document's order), so `PlannedChange.after` and the result agree; equality of sets ignores order. 9.5 says so. Reordering would need `clear()` and `setAll`, two steps with their events. **Decided by the owner** (Q-J15): a set has no order; the holder's order stays |
| F-J3-2 | **Problems come in the order phase 1 finds them**: in document order within a round, and below an identity in its round, after the problems of the levels above. 14.1 promised document order. | 14.1 now says so. Clients find problems by path; sorting by document position would need a position per problem, which is cheap to add if a client needs it |
| F-J3-3 | **The same new identity at two places of one document creates two objects.** The resolver is asked once per place; when it answers `New` twice (`contained` does for an identity the target does not hold), each place gets its own object with that identity. | **Decided by the owner** (Q-J16) and implemented: one object per class and identity in a call; places that contradict each other are `identity-conflict` and nothing is written (section 9, decision 13) |
| F-J3-4 | **The resolver's contract was too strict for `type-change`.** A loaded object of another class than the document names broke the contract (an `IllegalStateException`) instead of being the problem `type-change` of 6.7. | The contract is the declared class of the position and the identity; another class than the type key names is `type-change`. 9.4 rule 6 says so |
| F-J3-5 | **`null` or `""` for the identity of a new object** was decoded as a value, so `"id": null` on a new object was `null-not-allowed`. | Rule 4 of 6.8 applies at every place: the class's own value stays |
| F-J3-6 | **`bytes` compared by reference**: an `Array[Byte]` property planned a change on every merge. | Arrays compare by content |
| F-J3-7 | **Two spellings of one map key** (`"0"` and `"-0"` for an `Int` key): the first value is created and dropped by the second. | Shown with the note `not-placed` (9.3); not a problem of the document |
| F-J3-8 | **Nested options collapse** (6.4): `Some(None)` is written as `null` and read as `None`. | As in J2, documented; a round trip of `Forms` holds because both write `null` |
| F-J3-9 | **B-J2 first missed for creating: 1.43 times the old mapper's time.** A stack sampler showed where: finding the created objects that nothing places walked every value of the result and hashed each by identity, strings included, after building every collection a second time; each constructor call passed its arguments by name, collected through a map per object; each new object searched its fields for a later one of the same name; a `UUID` was checked and then parsed again. | Placing walks the decoded document instead of the objects; the constructor's parameters and their properties are computed once per binding and arguments passed by position; `Json.Obj.distinctNames` (decision 12) spares the search; a `UUID` is parsed in one pass. Creating went to 0.86, holders 0.98, merging from 0.91 to 0.78, with the same output on every target |
| F-J3-10 | **A `UUID` with digits outside ASCII was accepted**: the check used `Character.digit`, which takes, say, Arabic-Indic digits, and `UUID.fromString` parsed them. | The canonical form is ASCII hexadecimal in either case (6.4); a unit test covers the boundaries |

## 5. Decisions taken in J3

Recorded in drafts 0.5 and 0.6 of the architecture, which cite this report:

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
13. **One object per class and identity in a call** (9.4 rule 9), the owner's answer to Q-J16. Every place still goes to the resolver; an object an answer names as existing is the object of every place of its identity, also of one answered `New` in the same round; otherwise the first `New` creates it. A later place decodes only the names no earlier place gave, so nothing is planned twice; places that disagree are `identity-conflict`. An identity created in one round and answered `Existing` in a later one is `identity-conflict` too: the created object cannot be withdrawn. A resolver that answers two different objects for one identity gets both.
14. **A new object is constructed before its other properties are realized**: its constructor arguments first, then the object, then the properties written after construction. A cycle among new objects through such properties closes on the object; one through constructor parameters is the problem `cycle`. A new object with an identity has its `required` checked after the rounds, once every place has given what it gives.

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

J4: validation per object (10), JSON names in Validation's paths, constraints in schemas and `-time`, on the plan built here. For the owner: Q-J1 to Q-J3 and Q-J14, which stay as they were; Q-J15 and Q-J16 are decided (section 9).

## 9. The owner's decisions on Q-J15 and Q-J16

Asked after the J3 commit, the owner answered on 2026-12-06.

**Q-J15**, "Hmm??? Ein Set hat doch keine Reihenfolge?": a set has no order. A document that only reorders a set holder changes nothing, which is what J3 built (F-J3-1). Nothing changes in the code.

**Q-J16**, "Ja, hört sich sehr gut an, genauso bauen", to the recommendation: one object per class and identity; places that contradict each other are a problem in the document with both paths, and nothing is written; places that agree, or a second place that names only the identity, are fine. Built as 9.4 rule 9 (decisions 13 and 14):

* `Reader` keeps the places of each class and identity of a call, the root's included. A place is compared with the earlier ones when it is decoded: objects on the names both give, arrays element by element and of the same length, values by equality. A place that disagrees is `identity-conflict` at its path, at the first value that differs; the message and the parameter `first` name the earlier path.
* The resolver is still asked at every place (rule 1). Before the answers of a round are applied, an object that one of them names as existing becomes the object of its identity, so that a place the resolver answered `New` in the same round takes it: with `contained`, a home address that the customer holds among its addresses but not as its home is that address, not a new one.
* A later place decodes only the names that no earlier place decoded into the object gave: it adds what they lack and plans nothing twice.
* An identity that one round created and a later round answers `Existing` is `identity-conflict`; with `contained` that happens where the target holds the identity only below another identity. A resolver that answers two different objects for one identity gets both, each merged into on its own: the mapper does not decide which of two held objects is the right one.
* New objects may now refer to each other, which they could not while every place was its own object. A new object is constructed with its constructor arguments, then its other properties are realized and written, so a cycle through properties written after construction closes on the object; a cycle through constructor parameters cannot be constructed and is the problem `cycle`. `required` of a new object with an identity is checked after the rounds.
* `duplicate-identity` within one array stays.

The scenario `merge-identities` shows each case (section 3.1). Reading a written gallery creates one object per identity, 4 instead of 6, because its cover and its photos are also among its items (`read`). `RandomGraphs` now draws graphs with one object per identity (section 3.4); its five properties hold, and a customer's home and its addresses share objects in the merges. The pilot's scenarios, the regression list and the unit tests are unchanged. B-J2 still holds (section 3.5).
