# Phase J6 — the client: report

| | |
|---|---|
| Phase | J6 of docs/ARCHITECTURE.md 21.2: `track`, `@JsonInline`, the access field; the API freeze, `apiCheck`, the guide |
| Started | 2026-12-07, after the owner's answer to the questions of the J5b round |
| Owner's decisions | "alle mit ja beantwortet" (2026-12-07), to every question of that round: change tracking, the prepared change, `Patch` and schema export are in 1.0 (Q-J8); the access field ships as an opt-in; the API is frozen and guarded by `apiCheck`. Q-J13 and Q-J14 were open questions with a recommendation and were not asked one by one: they are read as decided by that blanket yes, as recommended (section 4), and the owner may object |
| State | Implemented and verified on Windows, Scala 3.9.0; committed locally on `master`, not pushed |
| Acceptance (21.2) | B-J4, B-J7; every **[E]** decided: **met** (section 3) |
| Evidence | `docs/j6/evidence/`, cited as E-J10 |

## 1. The result in brief

* **A client sends what changed.** `mapper.track(model, view, always)` takes the model's document as a baseline;
  `changes` is a document that `merge` reads as it would the whole one, `isChanged` a question, `reset` a new baseline.
  Nothing is registered, so plain `var`s are tracked like holders, and a value written back is no change (12).
* **Each difference is checked against what it stands for.** The conformance program merges the difference into a
  copy read from the baseline and the whole document into another, and compares both with the model, in five
  scenarios, 40 random edits of a customer among them (`tracking` to `tracking-random`).
* **The access field is an opt-in.** `WriteOptions.withAccess(true)` adds `$access` (or the builder's
  `accessField` name) to every object, listing what the caller may write; input ignores it, `InputRules.strict` and
  `patch` included (13.3, scenario `access-field`).
* **An inlined map takes input**, which 6.9 promised and nothing built before (F-J6-1); a class inlines at most one
  such map (F-J6-2).
* **The API is frozen.** `apiCheck`, Scala EE Property's mechanism copied (MiMa and TASTy-MiMa in their own JVM),
  passes its self-test and finds no problem in the seven published modules against themselves; it compares against a
  release once `SCALA_EE_API_BASELINE` names one.
* **The guide** is `docs/guide.md`; its examples are `GuideSuite`, green on the JVM and on Node.js.
* **The mapper's conformance program prints the same 955 lines in 47 scenarios** on HotSpot, in a native image and
  on Node.js after `fastLinkJS` and `fullLinkJS`; the JSON layer's, the CDI and the policy programs are unchanged.
* **B-J4**: the mapper adds 171 kB gzip to ten models, `scalajs-ui-json` 1.1.7 156 kB to the same models on its own
  Property, while doing less. **B-J7**: on an order form of twenty lines, `changes` takes 33 to 74 µs on Node.js and
  6 to 16 µs on HotSpot.

## 2. What was built

| Path | Content |
|---|---|
| `mapper/…/Tracked.scala` | `Tracked[T]`: `model`, `baseline`, `changes`, `isChanged`, `reset` |
| `mapper/…/internal/Tracking.scala` | The difference of 12.3, walking the bindings beside the two trees |
| `mapper/…/JsonMapper.scala` | `track` (three forms); `Builder.accessField` |
| `mapper/…/Options.scala` | `WriteOptions.access`, `withAccess` |
| `mapper/…/internal/Writer.scala` | `inputOnly` (the baseline's properties), the access field |
| `mapper/…/internal/Reader.scala`, `…/PatchCheck.scala` | The access field skipped; inlined input gathered before a merge or a creation |
| `mapper/…/internal/Bindings.scala` | `inlineInput`, `takesInput`, `gatherInline`; the startup error for two inlined maps that input takes |
| `mapper-tests/…/ClientScenarios.scala`, golden files | Five scenarios; `bindings.log` and `startup-errors.log` with the new rule |
| `mapper-tests/…/GuideSuite.scala`, `docs/guide.md` | The guide and its examples |
| `api-check/`, `project/ApiCheck.scala`, `build.sbt`, `project/plugins.sbt` | `apiCheck`: the tool, the fixtures, the exclusions, `sbt-mima-plugin` 1.2.1, the baseline settings on the published JVM rows |
| `size/`, `project/Sizes.scala` | B-J4's four programs (`sizeReport`) and B-J7's program on the JVM and Node.js (`track-jvm`, `track-js`); not aggregated, not published |

## 3. Verification

| What | Result |
|---|---|
| `mapperConformanceCheck` | 47 scenarios, 955 lines, identical on HotSpot, native image, `fastLinkJS`, `fullLinkJS` (`evidence/mapper-conformance-summary.txt`) |
| `policyConformanceCheck`, `cdiConformanceCheck`, `conformanceCheck` | unchanged, PASS |
| Unit tests (`MapperSuite`, `GuideSuite`, `JsonSuite`) | green on the JVM and Node.js |
| `forbiddenApiCheck` | PASS for the JSON layer and every module |
| `apiCheck` | PASS: self-test 3 and 3 problems found, seven modules 0 against themselves (`evidence/api-check-summary.txt`) |
| B-J4 | `evidence/size-ee.txt`, `evidence/size-ui.txt` (section 5) |
| B-J7 | `evidence/b-j7.txt` (section 6) |

## 4. The owner's answers as applied

| Question | Applied |
|---|---|
| Q-J8: what belongs to 1.0 | All four: the prepared change, schema export, `Patch` and change tracking. ADR-J10 accepted |
| The access field (13.3, the last **[E]**) | Ships as an opt-in, off by default, in the frozen API |
| The API freeze | From J6 on; `apiCheck` guards it (15, 21.3) |
| Q-J13: the names | **Read as accepted, as recommended**: project `scala-ee-json-mapper`, packages `com.anjunar.scalaee.json` and `…json.mapper`, artifacts `scala-ee-json` and `scala-ee-json-mapper-*`. Nothing changes; the build already uses them |
| Q-J14: the binding mode | **Read as decided, as recommended**: `BindingMode.All` by default, `BindingMode.Annotated` available. ADR-J03 accepted. Nothing changes in the code |

The two readings rest on the blanket "alle mit ja beantwortet"; if either was not meant, it is one line in the
architecture and, for Q-J14, the builder's default.

## 5. B-J4: the browser bundle against `scalajs-ui-json`

Four programs, `fullLinkJS`, gzip at level 9; the same ten models, the same steps (write a post, read it back, merge
into a group, read settings, a change):

| Program | Raw | Gzip | Added by the mapper |
|---|---|---|---|
| `ee-models`: the models on Scala EE Property with Reflection's metadata | 1 340 375 | 198 704 | |
| `ee-mapper`: and the mapper | 2 523 755 | 369 553 | 1 183 380 raw, 170 849 gzip |
| `ui-models`: the models on `scalajs-ui`'s Property | 245 619 | 41 527 | |
| `ui-json`: and `scalajs-ui-json` 1.1.7 | 1 422 115 | 197 117 | 1 176 496 raw, 155 590 gzip |

The mapper's share is 10 % larger than `scalajs-ui-json`'s (J0: 145 kB; J3 to J6 added 26 kB). A page of Scala EE UI
links Property and Reflection anyway, so the share is the comparison that matters; the whole programs differ by 172 kB
gzip, most of it the base.

## 6. B-J7: `changes` on a form model

An order of twelve values, an embedded address and twenty identified lines of five values (2393 characters), pinned
to the performance cores, medians of 30 rounds of 200 calls:

| Question | Node.js | HotSpot |
|---|---|---|
| `isChanged`, nothing changed | 32.5 µs | 7.4 µs |
| `changes`, nothing changed | 32.8 µs | 7.3 µs |
| `changes`, one value | 32.9 µs | 5.6 µs |
| `changes`, one value in one of the lines | 72.5 µs | 16.5 µs |
| `changes`, a line added | 73.6 µs | 15.9 µs |
| `reset` | 23.0 µs | 3.1 µs |

Proposed budget (18.2): under 1 ms on Node.js for a form of this size. The owner may set it.

## 7. Findings

| | Finding | Done |
|---|---|---|
| F-J6-1 | 6.9 said that unknown keys go into an inlined map on input; the reader never did it: an inlined map was output only | Built: unknown keys are gathered under the map's name before a merge or a creation, and the map's own name with an object gives its whole content |
| F-J6-2 | Two inlined maps that input takes cannot be told apart: a key could go into either | A `BindingException` at startup (6.9, 6.10). The test model `Labelled`, which had two, makes them output only; `Tagged` is the new model with one |
| F-J6-3 | An inlined map that became empty cannot be stated by a whole document, whose missing keys leave the map as it is | The difference names the map by its own name, `"extra":{}`; the scenario checks it against the model, not against the whole document |
| F-J6-4 | 12.3 said "a nested object, the same as before: its identity and what differs"; an object without an identity has no counterpart a document could name | It is sent whole where it differs, as a whole document states it; 12.3 says so |
| F-J6-5 | A computed holder was in the first baseline: the writer writes it, input never reads it | The baseline holds what a document can write on creation, and identities |
| F-J6-6 | One changed value in one of twenty lines sends every line, as identity or difference (989 characters of 2393) | By design: a document states a collection whole (9.5, E-J3). Recorded for the forms of Scala EE UI |
| F-J6-7 | `scalajs-ui-json` 1.1.7 needed four changes to map the ten models: it refuses enums, writes a case class with `productArity` and its other members and cannot read one, fails on a `Vector` at run time, and its derivation expands at every call, so that five calls in one method exceed the JVM's method size | Noted in `size/models-ui`; for the comparison only |
| F-J6-8 | `apiCheck` compares with a release only once one exists | As in Property; the self-test shows that both tools find what breaks |

## 8. Open

* For the owner: the B-J7 budget (section 6); Q-J1 and Q-J2 (20.3) stay open; the validator's bundle cost (F-J3 of the
  J0 report), the SPI descriptors' 3.9 kB gzip (F-J5-2) and `Found`'s descriptor (F-J5b-1) as before.
* Next in the roadmap is J7, migration aids and a pilot on one feature of the application, which waits for Q-J5 and
  for the ORM.
