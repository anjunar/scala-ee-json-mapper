# Phase J7 — the pilot and 1.0: report

| | |
|---|---|
| Phase | J7 of docs/ARCHITECTURE.md 21.2: migration aids if Q-J5 asks for them, a pilot on one feature of the application; then 1.0 prepared as in the siblings |
| Started | 2026-12-08, at the owner's request to bring the mapper to 1.0 locally, with J7 and the open questions Q-J1, Q-J2 and B-J7 |
| Owner's decisions | Asked on 2026-12-08, all at once and each with a recommendation (section 5). Answered the same day, "alles wie empfohlen": every question as recommended, the ORM's requests XR-O1 and XR-O3 included, which are applied (section 8). JAX-RS's F-RS7-1 fixed in 1.0 at his word, "Mach es in 1.0" (section 9) |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, not pushed |
| Acceptance (21.2) | "The feature's documents equal the old ones but for the deviations accepted in Q-J7": **met**, with five deviations (section 4), which the owner accepted (Q-J7) |
| Evidence | `docs/j7/evidence/`, cited as E-J11; the answers and XR-O3's scenario as E-J12; F-RS7-1 as E-J13 (section 9) |

## 1. The result in brief

* **One feature, ported and compared.** The application's feature "requests" (`anjunar-stack` at `52314401`,
  `features/inquiry`): reading a request with its answers through the entity graph `Inquiry.full`, a row of the list
  without a graph, the administrator's update through `EntityChanges` with read-only members, too long and wrong
  values, an unknown key and `null`, and the public submission with its validation. Twelve documents of
  `json-mapper` 1.2.0 on the application's own classes, rules, graph and validator, against the same requests on
  Scala EE Property, a view, the Property Policy and the mapper (`pilot/`).
* **Every difference is one of five deviations.** Key order, the problem form's added fields, the messages, a local
  time's seconds and no type key outside a hierarchy (D1 to D5). No value is lost, no member appears that should not,
  no write the old mapper refused is accepted and none it accepted is refused.
* **The same log on HotSpot and on Node.js**: 15 scenarios, 106 lines (`pilotCheck`).
* **No migration aid is built.** Q-J5 is answered no: the backend moves with the ORM, so the mapper does not serve
  Hibernate entities (16.7).
* **The mapper itself is unchanged.** J7 found nothing in the published modules to fix; its findings are for the
  port of a model (F-J7-1, F-J7-2), the guide and the ORM (F-J7-5).
* **1.0 is prepared as in the siblings**: `docs/release.md`, `scripts/publish-central.ps1`, `publishAllLocal` and
  `publishAllSigned`, the changelog; every check green on Scala 3.9.0, the unit tests, the conformance programs on
  Node.js and `pilotCheck` also on 3.10.1. The version stays `1.0.0-SNAPSHOT`: the release commit and the tag are the
  owner's.

## 2. What was built

| Path | Content |
|---|---|
| `pilot/old/J7OldDocuments.scala`, `pilot/old-documents.ps1` | The generator of the old documents, run in a git-ignored clone of the application, and the script that clones, copies and runs it |
| `pilot/golden/old/` | The twelve old documents |
| `pilot/program/` | The port (`model/Model.scala`), the rules as a policy and the views (`Rules.scala`), the scenarios (`Main.scala`), the structural comparison and the accepted deviations (`Compare.scala`) |
| `pilot/golden/new/` | The program's log per scenario |
| `build.sbt` | `migrationPilot` (JVM and Scala.js, not aggregated, not published; it compiles the old documents in), `pilotCheck`; `publishedProjects` with `publishAllLocal` and `publishAllSigned` |
| `docs/release.md`, `scripts/publish-central.ps1` | The release, ported from Validation |
| `pilot/README.md`, `docs/guide.md` | The pilot's layout and mapping; the guide's common mistakes gain F-J7-2 |

## 3. Verification

| What | Result |
|---|---|
| `pilotCheck` | 15 scenarios, 106 lines, identical on HotSpot and `fastLinkJS`; no `FAIL` (`evidence/pilot-summary.txt`) |
| `mapperConformanceCheck`, `policyConformanceCheck`, `cdiConformanceCheck`, `conformanceCheck` | PASS on HotSpot, native image, `fastLinkJS`, `fullLinkJS` (`evidence/*-summary.txt`) |
| Unit tests | `testFull`, every suite run and none taken from sbt's cache: 7 of 7 on the JVM and Node.js, on 3.9.0 and on 3.10.1 |
| `forbiddenApiCheck` | PASS |
| `apiCheck` | PASS: the self-test and the seven modules against themselves (`evidence/api-check-summary.txt`) |
| Scala 3.10.1 | `test`, the four programs without the native image, `pilotCheck`: PASS (`evidence/scala-3.10.1.txt`) |
| The release command | `publishAllLocal`: the fourteen artifacts into the local Ivy repository |

## 4. The deviations the pilot shows (Q-J7)

The comparison is structural: keys missing and added, values, the order of an object's common keys, array lengths.
Each difference must be explained by one of these, or the scenario fails.

| Id | Deviation | Where it shows | Why |
|---|---|---|---|
| D1 | A problem entry keeps `path` and `message` and adds `code`, `parameters` and, for a violation, `template` and `constraint` | every refused update and submission | 14.3: a client localises and reacts by code; the old form is a subset |
| D2 | The messages are the mapper's ("expected a string, found a number", "UNKNOWN is not a case of InquiryStatus") and Scala EE Validation's ("size must be between 0 and 2000", the same text as Hibernate's here) | as D1 | 14.2; a client that shows `message` shows other words |
| D3 | `created` and `modified` keep their seconds (`09:30:15`, where the old mapper wrote `09:30:00`), and a time whose seconds are zero is written without them (`17:05`, old `17:05:00`) | every read | 6.4, F-J4-6, F-J7-3. Both forms are what `LocalDateTime.parse` reads, which the old client uses (`scalajs-ui`'s `JavaTimeBridge`) |
| D4 | No type key on `InquirySubmission` and its answers | the submission written back | 6.7: `typeKeyEverywhere` writes it on the classes of a hierarchy; these belong to none. The application never writes a submission, so no client sees it |
| D5 | Keys in the binding's order, `@type` first and the identity next; the old mapper wrote them last | every object | 8.3; a JSON object is unordered (RFC 8259, 4) |

What stays as it was: the paths, the UUID form, `@type` on the entities, the inclusion (`Inclusion.NonEmpty`), the
whitelist of the graph as a view, a read-only member ignored on update and an unknown key ignored, both now noted in
the prepared change (F-J7-4), the errors under `errors`. The last scenario shows what a new client gets instead: the
default inclusion (`"note":null`, no type keys where no hierarchy needs them) and the access field
(`"$access":["status","note"]`, the successor of the glue's `$links`).

## 5. The questions put to the owner

Sent on 2026-12-08 together, each with a recommendation; the pilot follows the recommendations. The owner answered
the same day: "alles wie empfohlen", every row as recommended (section 8).

| Question | Recommendation | In the pilot |
|---|---|---|
| Q-J1, bidirectional relations | (b): no inverse members, as the ORM's rule 3; a child's way to its owner is a query | `InquiryAnswer.inquiry` is gone; the answers are a `ListProperty` of the request |
| Q-J2, the entity graph's successor | The view. The ORM withdrew fetch plans and loads on access (ORM Q-O12), so a view also decides what is loaded: there is no second declaration | `Inquiry.full` is `Views.full`; the list is `View.all` |
| B-J7 | Under 1 ms on Node.js for a form of twenty lines; measured 33 to 74 µs (J6) | — |
| Q-J5, Hibernate entities | No: the backend moves with the ORM; J7 builds no aid | none built |
| The pilot's feature | "Requests": a graph with a list, read-only members, an update through the prepared change, a public submission, validation | as recommended |
| Q-J7, deviations for existing clients | Keep the wire format; take the deviations, the old clients on `Inclusion.NonEmpty` | D1 to D5 (section 4) |
| Q-J6, Q-J9, Q-J10, Q-J12 | As built: into objects only; the mapper's own annotations; the mapper is part of the joint 1.0; `scala-ee-json` offered to the ORM | — |
| F-J3, F-J5-2, F-J5b-1, the bundle's costs | Accept: about 20 kB gzip for the validators, 3.9 kB for the SPI descriptors and part of 2.7 kB for `Found`, against 244 of 477 KiB in Scala EE UI | — |
| ORM XR-O1 | Yes: R-J13 does not occur, A-J10 is not needed for 1.0, 9.4 says that a resolver may suspend between rounds, never in phase 2. Documentation only | applied after his answer (section 8) |
| ORM XR-O3 | Yes: `write` reads only what the view selects (and the identity and `@JsonAlways`), phase 1 reads every target collection the document names, a resolver round may meet unloaded collections. The code does all three already (`Reader.mergeInto` reads `current` of every named, visible property); documentation and a test | applied after his answer (section 8) |

## 6. Findings

| | Finding | Done |
|---|---|---|
| F-J7-1 | The policy decides every property of a class, also those the mapper does not bind: the closed policy refuses to build while `source` and `privacyConsent` are undecided. The old schema class had rules only for bound members, because the old mapper never saw the others | `hidden` for both in the port. A port of a schema class adds a decision for every unbound member; the policy names each one at startup, so none is missed |
| F-J7-2 | A nullable column must be `Property[Option[T]]`. On a `Property[String]` a document's `null` is `null-not-allowed`, where the old mapper set the field to `null` | The port follows the column's `nullable`, as the ORM maps it (ORM 3.4, Q-O1); scenario `null-clears` shows both. In the guide's common mistakes |
| F-J7-3 | A local time with zero seconds is written without them (`LocalDateTime.toString`), where the old mapper always wrote `:00`. J4 kept the type's own form on purpose and tested it | Kept: the old client reads both forms. D3 covers it. Jackson and JSON-B write the seconds always; that would be a change of `scala-ee-json-mapper-time`'s output, the owner's call if he prefers it |
| F-J7-4 | The old mapper ignored a read-only member and an unknown key in silence; the new one notes them (`denied`, `unknown-property`) | No change on the wire: notes are not in the answer. The glue may log them |
| F-J7-5 | A model that takes a random UUID in its constructor, as the application's entities do and as the ORM's identities do (ORM Q-O1), needs `java.security.SecureRandom` on Scala.js, which the Scala.js library leaves out | The pilot's JS row adds `scalajs-java-securerandom` 1.0.0. For the ORM's Node.js runtime and for browser programs that share entity classes; noted for the ORM |
| F-J7-6 | `json-mapper` 1.2.0 needs a database for none of the twelve documents: the graph is read through `EntityGraph`'s interface and the rules through their constructors | The generator builds both without a persistence unit, so the old documents can be written again from any commit of the application (`pilot/old-documents.ps1`) |
| F-J7-7 | `GuideSuite` failed once on the JVM under 3.10.1: one id more than it states. The test models draw identities from one counter, and sbt ran `GuideSuite` and `MapperSuite` beside each other in one JVM, so each took ids from the other; a flaky test since J6, hidden on 3.9.0 because sbt 2 took the suites' results from its cache | The suites of `mapper-tests` run one after the other (`Test / parallelExecution := false`). The evidence runs every suite with `testFull`, which takes nothing from the cache |

## 7. Reproducing

```powershell
sbt "testFull; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck; cdiConformanceCheck; policyConformanceCheck; pilotCheck; apiCheck"
```

```powershell
$env:SCALA_EE_SCALA_VERSION="3.10.1"; $env:SCALA_EE_SKIP_NATIVE_IMAGE="1"; sbt shutdown; sbt "testFull; conformanceCheck; mapperConformanceCheck; cdiConformanceCheck; policyConformanceCheck; pilotCheck"
```

## 8. The owner's answers and the ORM's requests

On 2026-12-08 the owner answered section 5 with "alles wie empfohlen", and the coordinator confirmed that it covers
the whole list, XR-O1 and XR-O3 included. Architecture draft 0.16 records each answer (20.3); no question of it is open.

| What | Applied |
|---|---|
| Q-J1 (b), Q-J2, Q-J5, Q-J6, Q-J7, Q-J9, Q-J10, Q-J12 | Marked decided where they stand (20.3.1, 20.3.2, 20.3.4) and in the sections that depended on them (7, 8.2, 8.5, 9.3, 9.6, 16.7); ADR-J06 and ADR-J09 accepted; R-J9 retired; XR-J1, XR-J6 and RR-J2 not needed |
| B-J7 | Set at under 1 ms on Node.js for a form of twenty lines (18.2), met by J6's 33 to 72 µs |
| F-J3, F-J5-2, F-J5b-1 | Accepted (4.1, 15, 21.2) |
| XR-O1 | 9.4, rule 8: a resolver may suspend between rounds, never in phase 2; R-J13 does not occur, A-J10 is not needed for 1.0. Documentation only |
| XR-O3 | 8.1, 9.1 and 9.4, rule 11, the guide's section 4, and a scenario of the mapper's conformance program, `merge-loading` (E-J12) |

**The scenario.** Property's holders have no state "not loaded" yet (Property's XR-O2, open), so `merge-loading` fills
the plain collections of a test class, `Shelf`, with a sequence that loads on first use and logs it (`Loading`, beside
the program's `Store`). The mapper takes a plain member's value and a holder from the object by the same call and reads
their elements only where the rules say. The log shows:

* `write` with a view of the name loads nothing, with the access field too; with the books it loads the books;
  `View.all` loads both (8.1).
* `prepare` of a document without a collection loads none; one that names the labels loads them, unchanged, changed or
  refused because the view does not select them; one that names the books, merged by position, loads them. No
  `apply()` loads anything (9.1).
* A library's document names a shelf that the resolver answers in a round: with its name only, nothing loads; with its
  labels, they load after the round, before `prepare` returns. The shelf's books are never loaded (9.4, rule 11).

The new classes are no entities: an `Entity` would join the subtypes that the scenario `narrowing` writes into a
schema. The other 47 scenarios are unchanged. Verification: `mapperConformanceCheck` on four targets on Scala 3.9.0 and
without the native image on 3.10.1 (`evidence/mapper-conformance-summary.txt`, `evidence/scala-3.10.1.txt`), the unit
tests with `testFull`, `apiCheck`.

**The API check against a release.** Scala EE Servlet found that MiMa 1.2.1 stops with a `NoSuchFileException` on a
released JAR: it holds the `$$Reflection` classes that Reflection's plug-in generates, but not their TASTy files
(Reflection's Q-18). The mapper has the same step (`apiCheck`, step 3, with `SCALA_EE_API_BASELINE`), which no run had
reached before 1.0. With the 1.0.0-SNAPSHOT just published locally as the baseline it failed on
`Reach$$Reflection.tasty`. The step now unpacks the released JAR without what the plug-in generates
(`ApiCheck.withoutGenerated`, copied from Servlet): those classes are not API, and the class directory compared with it
has none of them (they are compiled into `reflect-classes`). With that baseline every module gives MiMa 0 and
TASTy-MiMa 0 (`evidence/api-check-baseline-summary.txt`).

## 9. F-RS7-1: generic subtypes, in 1.0

Scala EE JAX-RS's pilot (its `docs/rs7/report.md`, F-RS7-1) ports the application's service root, which writes its
modules at a position `Seq[DTO]`. `DTO`'s subtypes include `Table[C]` and `Data[E]`, classes with type parameters of
their own that the position does not fix; 6.7 had them as **[U]**. The mapper built a binding for every candidate of
a polymorphic position before it wrote one, so every write there failed, even of a list with one plain module:
"Table.rows: no JSON form for Table#0". The pilot narrowed the position to a marker trait. The owner wants the fix in
1.0 ("Mach es in 1.0", 2026-12-08).

**The change.** A subtype with type parameters of its own is no candidate of a position of its supertype
(`Form.Obj.candidates`); the declared class stays one where it is generic, since the declared type gives its
arguments. Where such a class still turns up, the problem names the reason: an object of it is `not-described`, a type
key naming it `unknown-subtype`, both with "… has type parameters of its own, which a position of … does not fix; it
is no candidate there (6.7)"; schemas list the candidates only. No signature changes; every other message is as before.
A subtype whose parameters the position fixes through its parent (`class Box[T] extends Holder[T]` at
`Holder[String]`) stays **[U]**, no candidate either.

**Verification.** Reproduced first with the new unit test in `MapperSuite` (the error above), then green after the
change. The conformance program's new scenario `generic-subtypes` (test classes `Panel`, `Welcome`, `Inbox`,
`Grid[C]`, `Dashboard` in `model/Panels.scala`): the candidates, writing and reading the panels, a `Grid` among them
refused, `Grid[String]` and `Data[Grid[Int]]` written where their parameters are fixed, a type key `Grid` refused, the
schema. With it the program has 49 scenarios and 1,017 lines, the same on HotSpot, in a native image and on Node.js
after `fastLinkJS` and `fullLinkJS` on Scala 3.9.0, and on HotSpot and Node.js on 3.10.1. On 3.9.0 also the seven unit
suites (`testFull`), `forbiddenApiCheck`, the JSON layer's, the CDI and the policy programs on four targets,
`pilotCheck` and `apiCheck`, the last also against the local 1.0.0-SNAPSHOT published before the change: MiMa 0 and
TASTy-MiMa 0 for every module (`evidence/mapper-conformance-summary.txt`, `evidence/api-check-baseline-summary.txt`,
`evidence/scala-3.10.1.txt`). The fourteen artifacts are published locally again.

## 10. Open

* The release itself (`docs/release.md`): after Reflection, Property, Validation and CDI are on Maven Central, the
  versions in `build.sbt`, the release commit and the tag, all the owner's.
