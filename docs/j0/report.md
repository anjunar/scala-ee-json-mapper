# Scala EE JSON Mapper — Report on the proof of concept J0

| | |
|---|---|
| Status | Done on 2026-12-06. Every assumption of `docs/ARCHITECTURE.md` 20.2 that names J0 is marked verified, refuted or partly verified below, with its evidence. The architecture is revised to draft 0.2 with these results. Nothing here is decided by the owner. |
| Request | The owner's message of 2026-12-06: *"ich glaube die Architektur steht, wir können loslegen"*. J0 is the first step of the roadmap (ARCHITECTURE.md 21.1). |
| Code | `j0/` beside `docs/`: throwaway code, not published, not committed (the folder has no repository yet). About 3 900 lines of Scala in seven modules; see 2. |
| Evidence | `docs/j0/evidence/` (E-J3): the conformance log and summary, the bundle sizes and their attribution, the browser probe, the JVM bench. Cited below by file name. |
| Machine | Windows 11, JDK 25.0.4.1 (GraalVM 25.3.4.1, its native-image), Node.js 26.4.0, Scala 3.9.0, Scala.js 1.23.0, sbt 2.1.2; Reflection 1.0.0, Property and Validation 1.0.0-SNAPSHOT from the local Ivy repository, json-mapper 1.2.0. Times are medians on one desktop machine: compare them with each other, not with other machines. |

## 1. The result in brief

J0 passed all four exit criteria of 21.1, and none of its kill criteria applies.

| Exit criterion | Result |
|---|---|
| The logs are identical on all targets | **Met.** 18 scenarios, 405 lines, byte for byte the same on HotSpot, in a native image built with `--exact-reachability-metadata` and no metadata file, and on Node.js after `fastLinkJS` and `fullLinkJS` (`conformance-summary.txt`). |
| Per-object validation reports all three cases of 10.3 that a call on the root misses | **Met.** Findings 1, 2 and 3 are reported only by the calls per object; the second half of finding 2 (stored data under a newly referenced `@Valid` object) blocks the call on the root and not the calls per object (`conformance-log.txt`, section `validation-findings`). |
| The SPI carries the pilot's owner rule without the mapper knowing an owner | **Met.** The bridge to the pilot's `Policy` carries the owner from `Member` to its `MemberNote`s; the mapper has no notion of an owner (`access-policy`). |
| `write` within three times the old mapper's time, before any optimisation | **Met.** 47 µs against json-mapper 1.2.0's 79 µs for a page of 50 posts as a string, 0.6 times; the same allocation (`bench.txt`). The first run measured 136 µs, 1.7 times: the number formatter took 60 % of it, which F-J1 fixed. |

| Kill criterion | Result |
|---|---|
| Reflection cannot construct the browser's style of model on Scala.js | Does not apply: constructor `var`s with defaults are created and filled on Node.js, sparse documents included. |
| `subtypesOf` is incomplete in a native image | Does not apply: complete on all targets, `Photo extends Image` included. |
| The engine's indirection costs more than ten times the old mapper | Does not apply: 0.6 times. |
| A browser bundle that cannot drop the validator and exceeds what the owner accepts | **Half applies, and is the owner's call.** The bundle can drop the validator and its engine (+386 kB raw, +55 kB gzip when present), but not the catalogue's validators when the mapper reads annotations and Validation is on the class path (F-J3). Their cost is about 160 kB raw, 20 kB gzip. Remedies exist on the mapper's side and in Reflection or Validation. |

Fourteen findings follow (F-J1 to F-J14). Ten change the architecture: the number formatter per platform (F-J1), the seam's recommendation (F-J2), the validation glue as its own module (F-J3), no change to Validation's engine (F-J5), the access SPI for new objects (F-J6), created objects that nothing places (F-J7), the first refinement for properties that hold objects (F-J8), the tracking difference walking bindings (F-J9), vectors of exact size (F-J10) and identity at polymorphic positions (F-J11). Five lead to requests to the siblings (section 6).

## 2. What was built

| Module | Lines | What it is |
|---|---|---|
| `json` (JVM, Scala.js) | 517 | The JSON layer of 5: the tree with numbers kept as lexemes, a strict RFC 8259 reader (duplicate keys, depth, number length, lone surrogates and control characters refused, errors with line and column), the compact and indented writer, the number text of 17, and on Scala.js the seam `JsJson.fromJs` / `toJs`. |
| `mapper` (JVM, Scala.js) | 1 522 | Bindings over Property's resolver and Reflection (6), forms per type (6.4), views compiled to trees (7), the walk of 8.1 with cycles and type keys, the two-phase merge of 9 with resolution rounds, identity matching, the plan, its stale check and the asynchronous sketch, validation per object (10), the SPIs `AccessControl` and `EntityResolver` (11, 9.4), problems and notes (14), and `Tracked` (12). |
| `conformance` (JVM, Scala.js, native image) | 953 | The six shapes of model and 18 scenarios, one log per scenario; the pilot's `Policy`, copied, and its bridge `PolicyAccess`. |
| `probe` (Scala.js) | 123 | Seam, number text, tracking cost and key order, run with node on the `fullLinkJS` output. |
| `size/*` (Scala.js) | 284 | Ten models in two copies (with and without constraint annotations) and five programs for the bundle sizes. |
| `bench` (JVM) | 252 | The reference page for both mappers, timing and allocation. |
| `project/` | 205 | `Conformance.scala` (Property's runner, copied) and `Sizes.scala`. |

Commands, in `j0/`: `sbt conformanceCheck` (all four targets; `SCALA_EE_SKIP_NATIVE_IMAGE=1` skips the image), `sbt sizeReport`, `node target/out/sjs1/scala-3.9.0/j0-probe/j0-probe-opt/main.js` after `sizeReport`, `sbt bench/run`. The sbt server needs `-Xmx4g` (`j0/.jvmopts`): with the default heap it ran out of memory after several links and a native image.

What J0 left out, on purpose: schema export (13), the CDI module, the ORM resolver, the real Property Policy (which exists only as the pilot), Scala Native, a browser other than Node.js, and `read` and merge timings (J3).

## 3. Results by scope item

### 3.1 Binding and creation of six shapes (A-J2, A-J3, A-J7)

All six shapes are written, read back and written again with identical text on all four targets: a class of holders (`Customer`), constructor `var`s with defaults (`Person`, `Profile`), immutable case classes (`Money`, `Point`, `Circle`), a sealed hierarchy with a case object (`Shape`, `Payment`) and an open one three levels deep (`Media`, `Image`, `Photo extends Image`, `Video` named `clip`), generic `Data[Customer]` and `Page[Person]`, and an enum (`Role`). A `Long` beyond 2^53 stays exact on Node.js. A sparse document fills the rest from the constructor's defaults; an ignored member keeps its default. Thirteen creation errors give the expected codes and paths (`shapes-write-read`).

* **A-J7 verified.** `@JsonProperty("e_mail")`, `@JsonId` and `@JsonIgnore` on constructor `var`s are found on the logical property without `@field` (`bindings`).
* **A-J2 verified.** `subtypesOf` gives `Image, Photo, Video` for `Media` and `Member, MemberNote` for the abstract `Entity` on every target, the native image included, without a metadata file (`subtypes`).
* **A-J3 verified**, with F-J1: numbers included, the text is the same everywhere.

### 3.2 The merge (A-J10)

Holders, constructor `var`s and immutable values merge in place or are rebuilt; one notification per changed property and none for equal values; the same document a second time plans nothing; a prepared change applies once (`merge-holders`). Both presets of 9.2 give the table's results (`merge-rules`). Matching by identity uses two resolution rounds for a document that references a product through a new order line, holds an existing line, and creates two; a refused reference, a duplicate identity and a type key on an identified element are problems (`merge-identity-rounds`). An identified element named as another class is a `type-change` (`merge-collections`). The stale check refuses a change whose property changed or became bound since phase 1, and writes nothing (`merge-stale`).

* **A-J10 verified, as a sketch.** `prepareAsync` drives the same rounds through a callback; after two turns of a loop it gives the same plan as the synchronous call (`merge-async`). The synchronous API and phase 2 did not change for it.

### 3.3 Validation per object (A-J4)

The three findings of 10.3 hold on Validation's real engine (`validation-findings`):

1. A change below a property without `@Valid`: the root call sees nothing; the call per object reports `/customer/name`.
2. An element merged in place under `@Valid`: the root call sees nothing before the write; the call per object reports `/lines/0/quantity`. Second half: an existing object newly referenced under `@Valid` is validated whole by the root call, so stored data (`buyer.email` blank) blocks an update that did not touch it; the calls per object do not block.
3. Two elements merged in place: the calls per object report both at their document positions.

* **A-J4 verified, better than assumed.** Switching cascading off needs no change to Validation's engine and no private copy of it: Validation's public factory builder already takes a `TraversalPolicy`, and one whose `isCascadable` answers `false` (`NoCascade`, eight lines) does it (`validation-no-cascade`). See F-J5.

### 3.4 Views and the access walk (A-J11, B-J3)

Views compile to trees from canonical paths, unknown paths fail at compile time, and a view works as an input whitelist (`views`). The pilot's `Policy`, copied unchanged but for one accessor, sits behind `AccessControl` through a forty-line bridge: its inherited rule (the members of `Entity`, declared once) and its owner rule (`ownedBy(m.userId)`, passed down to the notes) give the expected reads for the owner, another user and an administrator; the merge notes what the other user may not write, and in the strict preset what that caller may not read does not exist for the caller (refinement 2) (`access-policy`).

* **A-J11 partly verified.** The SPI carries the owner passed down and rules that read data. "Only while new" is carried as `ObjectState` but the pilot has no rule that uses it, so it is untested. See F-J6 on new objects.
* **B-J3 verified** for binding lookup, view step and `permitAll`; see F-J10.

### 3.5 The browser (A-J6, B-J4, B-J5)

Bundle sizes, `fullLinkJS`, bytes (`size.txt`):

| Program | Raw | Gzip | Raw vs models | Gzip vs models |
|---|---|---|---|---|
| `size-models`: ten models and Reflection's metadata, no mapper | 1 340 905 | 198 694 | — | — |
| `size-models-annotated`: the same with constraint annotations, Validation on the class path | 1 463 915 | 208 577 | +123 010 | +9 883 |
| `size-mapper`: the mapper, `permitAll`, no validator | 2 502 426 | 344 178 | +1 161 521 | +145 484 |
| `size-annotated`: as `size-mapper`, on the annotated models | 2 517 748 | 345 076 | +1 176 843 | +146 382 |
| `size-validated`: with a validator (`traversal(NoCascade)`) | 2 889 287 | 399 497 | +1 548 382 | +200 803 |

* **B-J4, information.** The mapper adds 1.16 MB raw and 145 kB gzip to a program of ten models; a validator adds 386 kB raw and 55 kB gzip more. Constraint annotations on the models add 15 kB raw with the mapper. The comparison with `scalajs-ui-json` waits for J6: no build of it is available outside its repository.
* **A-J6 refuted.** See F-J3.
* **B-J5, information, decides the seam's recommendation.** See F-J2.

### 3.6 The baseline difference (A-J5)

On Node.js, `fullLinkJS` (`probe.txt`): a `Profile` with 100 contacts answers `isChanged` in 0.05 ms and `changes` in 0.045 ms; with 1 000 contacts in 0.32 ms and 0.28 ms; a class of holders in 0.02 ms.

* **A-J5 verified.** Asking on every keystroke costs well under a millisecond for a form's model. The difference must walk the bindings, though (F-J9).

### 3.7 Write against json-mapper 1.2.0 (A-J1)

A page of 50 posts, each with an author, three tags and two links; 852 properties; 23 kB of JSON. HotSpot, medians of 15 interleaved rounds of 200 operations after an 8-second warm-up (`bench.txt`):

| Task | µs per page | Bytes per page |
|---|---|---|
| json-mapper 1.2.0, `serialize` to a string | 78.8 | 258 312 |
| new mapper, constructor `var`s, the tree | 22.9 | 173 376 |
| new mapper, constructor `var`s, a string | 47.2 | 269 632 |
| new mapper, holders, a string | 49.7 | 272 048 |
| the same tree built by hand | 11.4 | 118 577 |
| the same tree by hand with a `VectorBuilder` per object and array | 14.9 | 172 904 |

Both mappers write the same document but for the old one's `@type` keys; holders and constructor `var`s write the same.

* **A-J1 verified for write**, as first numbers: the engine's logical properties and Reflection's dispatchers cost about 8 µs per page over a tree built by hand with the same builders. Read and merge are measured in J3.

## 4. The assumptions

| Id | Result | Evidence |
|---|---|---|
| A-J1 | Verified for `write` (0.6 times the old mapper); read and merge are J3's | `bench.txt` |
| A-J2 | Verified on HotSpot, native image and Node.js | `conformance-log.txt`, `subtypes` |
| A-J3 | Verified, numbers included, with the formatters of F-J1 | `conformance-summary.txt`, `probe.txt`, `bench.txt` |
| A-J4 | Verified; no engine change is needed (F-J5) | `validation-no-cascade`, `validation-findings` |
| A-J5 | Verified on Node.js | `probe.txt` |
| A-J6 | **Refuted** (F-J3) | `size.txt`, `size-attribution.txt` |
| A-J7 | Verified | `bindings` |
| A-J10 | Verified as a sketch | `merge-async` |
| A-J11 | Partly verified: owner and data rules yes, "only while new" untested | `access-policy` |
| B-J3 | Verified for lookup, view step and `permitAll`; the tree's builders allocate (F-J10) | `bench.txt` |
| B-J4 | Measured (information) | `size.txt` |
| B-J5 | Measured; decides for the shared reader (F-J2) | `probe.txt` |

## 5. Findings

Each finding names the sections of ARCHITECTURE.md that draft 0.2 changed for it.

**F-J1 — Each platform formats numbers itself (17, 5.3).** J0's shared algorithm (round the exact decimal to 1, 2, … digits, read each back) is correct but slow: 1.6 µs and 8 kB per double on HotSpot, 80 to 1 700 times slower than JavaScript's own text on Node.js. Its share was 60 % of `write`'s time on the reference page and made the seam eight times slower than the reader. Each platform has a correct and fast formatter with the same text:

* HotSpot and native image: the JDK's shortest digits (`Double.toString`, Schubfach since JDK 19) written in ECMAScript's notation. Same text as the shared algorithm on 1 000 000 random doubles; 18 times faster, a tenth of the allocation. One rule differs by specification: where one digit suffices, `Double.toString` may give two when a two-digit decimal is closer (`4.9E-324`); ECMAScript takes the shortest (`5e-324`), so a two-digit result is checked against one digit.
* Scala.js: `String(d)`, which *is* ECMAScript's Number::toString. Same text as the shared algorithm on 120 000 doubles of six kinds. `String(-0)` is `"0"`, so negative zero is kept apart (`-0`).

The shared algorithm stays as the reference both are tested against. The conformance logs stayed identical on all four targets after the switch.

**F-J2 — The seam: the shared reader by default (5.4, B-J5).** After F-J1, `JSON.parse` followed by `JsJson.fromJs` reads 91 kB in 0.32 ms against the reader's 0.49 ms, and 926 kB in 4.5 ms against 5.9 ms; `JSON.parse` alone takes 0.16 ms and 1.6 ms. Writing, `render` and `JSON.stringify` after `toJs` are equal up to 100 kB; at 1 MB `render` takes twice as long. But `JSON.parse` puts integer-like keys first (`{"b":1,"2":2,"a":3,"1":4}` becomes `{"1":4,"2":2,"b":1,"a":3}`, as ECMAScript's property order prescribes), so a `Map[String, …]` read through the seam has another order than on the JVM, and writing it back gives another text. The recommendation is therefore the shared reader, which keeps document order everywhere; the seam saves 0.2 ms per 100 kB and stays an option for documents without such maps.

**F-J3 — A browser keeps Validation's validators when the mapper reads annotations (A-J6 refuted; 4.1, 16.2, 20.4).** Without a validator, `size-mapper` still contains 183 of Validation's 270 classes, 39 of its 58 validators among them (`size-attribution.txt`). The cause is not the validator but annotation reading:

* The mapper depends on `scala-ee-validation`, so Reflection's module list registers Validation's module, which describes Validation's annotation classes.
* Reading any annotation through Reflection keeps, for every described class, the method that constructs its annotations (`annotationInstance`, one virtual method per descriptor).
* Each constraint class carries `@Constraint(validatedBy = Array(MinValidator, …))`; constructing that meta-annotation references the validator objects, so the linker keeps them, and with them `java.util.regex` (Pattern, Email) and the decimal validators.

An experiment shows it without the mapper: the annotated models alone keep 49 Validation classes and no validator; one added `annotation[Size]` read raises that to 108 classes and 39 validators, and the bundle by 163 kB raw. The cost in the mapper's bundle is of the same order: about 14 % of its unoptimised growth, some 160 kB raw and 20 kB gzip. It is the owner's call whether that matters (the kill criterion "exceeds what the owner accepts"). Remedies, in the order of their reach:

1. **The mapper's side [P]:** the glue to Validation (the validator option, `PropertyValues`, `JsonNames`, `NoCascade`) goes into its own module, `scala-ee-json-mapper-validation`. A browser whose models carry no constraints then has no Validation on its class path. Draft 0.2 proposes this.
2. **Reflection (RR-J2), for browsers whose models do carry constraints:** keep the construction of an annotation reachable per annotation class that the program asks for, so that `annotation[JsonProperty]` does not keep `@Constraint`'s construction.
3. **Or Validation (XR-J6):** `@Constraint` names its validators in a way that does not reference their objects from the annotation's arguments.

**F-J4 — Where the mapper's bundle goes (B-J4).** Of the unoptimised growth from `size-models` to `size-mapper` (1.95 MB in `fastLinkJS`; approximate attribution): Reflection's API surface that the mapper reaches 28 % (type tokens, subtype lookup, constructors, annotations), the mapper and JSON layer 22 %, Scala's collections and runtime 17 %, Validation 14 % (F-J3), Property's resolver 6 %, `java.math` 6 % (the `BigDecimal` and `BigInt` forms), `java.util` 5 %. Levers for J6: Validation's share (F-J3); forms that are linked only when a model uses them (`BigDecimal`, `BigInt`); and, with Reflection, which of its surface a mapper needs.

**F-J5 — Validation needs no engine change (10.3, 16.2, XR-J1).** `ValidatorFactory.builder.traversal(policy)` is public, and a `TraversalPolicy` whose `isCascadable` answers `false` stops every `@Valid` cascade. J0 validated per object with it on Validation's published engine. XR-J1 shrinks to an optional convenience (a non-cascading validator derived from an application's existing factory, so it shares the factory's catalogue and settings) and the wording of Val. 9.5. The application builds the mapper's validator with `traversal(NoCascade)`.

**F-J6 — The access SPI for a new object (11.1).** Phase 1 asks the access control about a new object before its constructor has run, because the answer decides which fields of the document it may set, constructor arguments included. So `nested(property, value, model, ObjectState.New)` receives `null` as the value. A policy that derives the owner from the object (the pilot's owner rule) must then take it from the object that holds it; the bridge does so in one line. Draft 0.2 states the contract: for `ObjectState.New` the value is `null` and the parent's answer is the context.

**F-J7 — A created object that nothing places (9.3).** Phase 1 creates a new object before phase 2's plan decides whether the write that places it is allowed. When that write is refused (the caller may not write `notes`), the object is not part of the change: it is not validated, it is noted (`created and not placed`), and it is dropped. Without the rule J0 reported constraint violations of objects that would never have been written.

**F-J8 — The first refinement for properties that hold objects (9.2).** Refinement 1 (an equal value asks for nothing, whatever the reason a write would be refused) is cheap for values without objects: J0 decodes them and compares. For a property that holds objects and is not selected by the view or not bound for input, J0 does not decode the subtree, because decoding merges and creates objects and may ask the resolver, and so it notes the key, or refuses it strictly, even when the client sent the value back unchanged. The product compares the incoming subtree with the current value written under the same view, which is the comparison of 12.2 and costs one `write`.

**F-J9 — The tracking difference walks the bindings (12.3).** A difference of two JSON trees alone is wrong for the merge: a changed map entry sent alone reads as "the other entries are gone", and an element sent without its identity is new. J0's `Tracked.diff` walks the form beside both trees: objects send their changed properties with identity and type key; lists, sets and maps are sent whole, identified elements reduced to their changes; `always` keys at the root. Its cost is in 3.6.

**F-J10 — The allocation is the tree's, not the walk's (8.1, B-J3).** The walk allocates 54.8 kB per page more than a tree built by hand; a hand-built tree with a `VectorBuilder` per object and array, as J0's writer has, accounts for 54.3 kB of it. What is left, 0.6 bytes per property, is measurement noise: binding lookup, view step and `permitAll` allocate nothing per property. The product builds vectors of exact size (the number of selected properties is known per binding and view). The pilot's policy allocates one `ObjectAccess` per object (2 or 3 in the scenario), not per property.

**F-J11 — Identity at a polymorphic position (6.7, 6.8).** An element at a polymorphic position is matched by identity before its class is known: a client sends back `{"id": …, "number": "4222"}` without `@type` for a card it holds. The mapper therefore reads the identity through the declared type's binding, and only a new element needs the type key. A hierarchy whose identity is declared below its root cannot work that way; draft 0.2 makes it a startup error at a polymorphic position.

**F-J12 — Holders as logical values for Validation (16.2).** The mapper needs Validation to read holders as their values. That logic lives in Validation's `scala-ee-validation-property`, which is not published yet; J0 carries a copy of its 30 lines. The product depends on that module.

**F-J13 — Reflection's TASTy inspector and a Scala.js facade (RR-J3).** In the probe, a file that calls `js.JSON.stringify` stopped Reflection's generator with *"undefined: scala.scalajs.js.JSON.stringify"* and error R111, whose text suggests a stale incremental build; the file had just been compiled for the first time, so staleness is unlikely, but J0 did not try a clean build. `js.JSON.parse` and `js.Dynamic` in the same file were fine. J0 calls it through `js.Dynamic`. A minimal reproduction is still to be made, by Reflection's session.

**F-J14 — A deprecated flag in the conformance runner.** native-image 25 warns that `--no-fallback` is deprecated and has no effect. J0's runner is Property's, copied; Property's has the same flag. Harmless; worth removing there when Property's runner is next touched.

## 6. Requests to the sibling projects

| Id | To | What | From |
|---|---|---|---|
| XR-J1 (narrowed) | Validation | Optional: a non-cascading validator derived from an existing factory; the wording of Val. 9.5. No engine change. | F-J5 |
| XR-J6 (new, alternative to RR-J2) | Validation | `@Constraint` names its validators without referencing their objects from the annotation's arguments, so that reading annotations does not keep the catalogue in a browser. | F-J3 |
| XR-J7 (new) | Validation | Publish `scala-ee-validation-property` with Validation 1.0; already planned. | F-J12 |
| RR-J2 (new) | Reflection | The construction of annotations reachable per annotation class the program asks for. | F-J3 |
| RR-J3 (new) | Reflection | A reproduction of the inspector failure on `js.JSON.stringify` and a fix or a documented limit. | F-J13 |
| — | Property | Drop `--no-fallback` from the conformance runner. | F-J14 |

None of them blocks J1. RR-J2 or XR-J6 matters only if browsers carry constrained models and the owner finds 20 kB gzip too much.

## 7. Next

* **Owner's decisions still open** from draft 0.1: Q-J1 (bidirectional relations), Q-J2 (the entity graph's successor), Q-J3 (the order of the mapper and the Property Policy). J0 ran before the policy architecture on paper, against the recommendation in Q-J3; it used the pilot, and A-J11 is verified only as far as the pilot reaches.
* **New for the owner:** whether 20 kB gzip of validators in a browser that reads annotations is acceptable (F-J3), and with that whether RR-J2 or XR-J6 is asked.
* **J1**, the JSON layer as a product, starts from `json/`: the formatters of F-J1 with their reference test, the reader as the browser's default (F-J2).
