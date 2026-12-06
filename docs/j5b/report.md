# Phase J5b — the Property Policy's bridge: report

| | |
|---|---|
| Phase | The second half of J5 of docs/ARCHITECTURE.md 21.2: the bridge `scala-ee-json-mapper-policy`, and in the core points 1 to 3 of 11.6 |
| Started | 2026-12-06, when the Property Policy was built ("policy ist fertig") |
| Owner's decisions | Q-J17 and Q-J18 on 2026-12-06 ("Alles ja so..."): a nested object changes only under a holder that may be written; a property that may be written and not read is written without a comparison, for properties that hold no objects. Q-J4 the same day: the client uses `JsonMapper.permitAll` and links no policy. His consent to publish the policy and its test kit from `scala-ee-property` `6307966` to `~/.ivy2/local` ("oh ja mache das mal"); the policy's thread published `3df3bb1` the same way, which makes `Policy.resolver` public for 11.6 point 7 |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, not pushed |
| Acceptance (21.2) | J5b: A-J11; the application's 19 rules expressed and asked through the SPI; the eight points of 11.6: **met** (section 3), points 6 and 8 by their own phases |
| Evidence | `docs/j5b/evidence/`, cited as E-J9 |

## 1. The result in brief

* **The policy is the mapper's access control.** `PolicyAccess(session, mapper)` implements `AccessControl` on a policy session: `root` and `nested` hand on to the session, `mayRead` and `mayWrite` are its decisions, `ObjectState` becomes the policy's `State`. A request's mapper is `mapper.withAccess(PolicyAccess(session, mapper))`. No method of the SPI changed; one was added with a default (`found`).
* **Facts are loaded before the call, from what the call reaches.** `prepare(root, view, mode)` turns the view into the policy's bounds through the mapper's new `reach`, and the session loads every fact the call needs in one query per fact. Without it, a managed rule fails with `FactNotLoaded`, as the policy promises.
* **Objects the resolver finds are prepared in a turn after each round** (11.6, point 2): the mapper calls `AccessControl.found` with them and the reach below each place, and the bridge prepares each group. The program shows the turn and, with a wrapper that drops it, the `FactNotLoaded` it prevents.
* **A password can be set** (Q-J18, 11.6, point 1). A property the caller may write and not read is written without a comparison: planned whatever its value, with `before` undisclosed. What the caller may neither read nor write stays unknown.
* **The startup check** (`PolicyAccess.check`) fails when mapper and policy use two property resolvers, and lists every class the mapper binds outside the policy's coverage.
* **The application's rule classes run through the mapper.** The 19 classes that extend `VisibilityRule` directly, as the policy's program writes them, plus `MailTemplateStoredRule`, give per caller exactly the reads and writes the application's table states (PP 2.2), for stored and for new objects.
* **The bridge's conformance program prints the same 178 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`**, identical to 7 golden files, on Scala 3.9.0; on 3.10.1 on HotSpot and Node.js too. The mapper's program changed in two scenarios, as Q-J18 demands; the JSON layer's and the CDI program are unchanged.
* **Cost**: 2.7 kB gzip more in the mapper's program on Scala.js, of which the descriptors of `Found` and `Reach` and the walker they keep are the larger part (F-J5b-1). B-J2 holds (3.6).

## 2. What was built

| Path | Content |
|---|---|
| `mapper/…/spi/AccessControl.scala`, `…/spi/Found.scala` | `found(objects: Seq[Found]): Unit = ()`; `Found` with `value`, `request` and `reach` |
| `mapper/…/Reach.scala`, `…/internal/Reaches.scala` | `Reach`: the root type and the member-name paths a call reaches, or everything; the walker over the forms and bindings the reader and the writer use |
| `mapper/…/JsonMapper.scala`, `…/internal/Bindings.scala` | `reach(view)`, `reach(tpe, view)`, `boundClasses` |
| `mapper/…/internal/Reader.scala` | Refinement 2 for write-only properties (Q-J18); the turn after each round of the resolver |
| `mapper/…/Changes.scala` | `PlannedChange.undisclosed`, `PlannedChange.Undisclosed` |
| `mapper-policy/…/policy/PolicyAccess.scala` | The bridge: `PolicyAccess(session, mapper)`, `prepare`, `prepareAsync`, `found`; `PolicyAccess.check`, `bounds` |
| `mapper-policy-tests/…/tests/model/Model.scala`, `…/tests/Access.scala` | The program's model (users with a nested profile, posts with comments, a `Rulebook` with one property per rule class of the application, a mail template, an uncovered `Secret`) and its policy |
| `mapper-policy-tests/…/tests/Main.scala`, `mapper-policy-tests/golden/` | The conformance program and its golden files: `policy-startup`, `policy-reach`, `policy-write`, `policy-merge`, `policy-rounds`, `policy-holder`, `policy-rules` |
| `mapper-tests/…/conformance/InputScenarios.scala`, `mapper-tests/golden/` | Refinement 2's scenario split into its two cases; `merge-rules.log` and `merge-access.log` rewritten (3.4) |
| `build.sbt` | The modules `mapperPolicy` and `mapperPolicyTests`, the task `policyConformanceCheck`, the bridge in `forbiddenApiCheck` |

## 3. Acceptance

### 3.1 The eight points of 11.6

| # | What the policy asked | Built | Scenario |
|---|---|---|---|
| 1 | Write a property that may be written and not read | Planned without a comparison, `before` undisclosed, also for a value equal to the stored one; a write-only property that holds objects, and a write-only identity, stay unknown | `policy-merge`, `merge-rules` |
| 2 | A turn after each resolver round | `AccessControl.found`, after the round's answers and before any object of the round is asked about; the bridge groups by reach and prepares with `Mode.Input` | `policy-rounds` |
| 3 | The bounds of a call from the bindings | `JsonMapper.reach`; `PolicyAccess.bounds`; the identity and `@JsonAlways` with everything below them, collections transparent | `policy-reach` |
| 4 | The holder's write grant | As built and decided (Q-J17): an administrator's edit of a comment is noted `denied` where the post's comments may not be written; the owner's goes through | `policy-holder` |
| 5 | A rule for resolvers | 9.4, rule 10; the policy keeps inherited owners to containment, so no answer widens one | (9.4) |
| 6 | `nested` at a reference's position | A condition on the reference SPI, still open (16.4, R-J2) | — |
| 7 | One property resolver | `PolicyAccess.check` compares `policy.resolver` with `mapper.properties` | `policy-startup` |
| 8 | The access field of 13.3 | The glue's, with J6 | — |

Excerpts (`policy-merge`, `policy-rounds`):

```
ann, lenient, no load:
  note /role denied
  change /nickName scalar: "ann" -> "ann2"
  change /email scalar: "ann@example.org" -> "ann@new.org"
  change /password scalar: (undisclosed) -> "n3w"
bob, strict, loads [u1/motto, u1/nickName]:
  problem /nickName denied
  problem /email unknown-property
  problem /role denied
  problem /password unknown-property
ann writes a post whose author is bob, found by the resolver:
  turn after the round: Found(User at /author), reach Reach(User: everything)
  rounds 1, loads [u2/motto, u2/nickName]
  note /author/nickName denied
the same without the turn after the round (11.6, point 2):
  FactNotLoaded sharing for User.nickName
```

### 3.2 A-J11 and the application's rules

A-J11 is verified against the policy as built: the owner passed down along containment (a profile is its user's, a comment its post's author's), `whileNew` on objects the document creates (an anonymous caller registers, with `role` noted `denied`), managed visibility from sharings loaded once per call (`policy-write`: Ann shares her nick name with Bob only and her motto with everyone; the anonymous caller, Bob, Cid, the administrator and Ann herself each see what the application's `ManagedRule` would show them), and a `test` on the object (`MailTemplateStoredRule`: a built-in template hides its subject; on a template being created the test is not called).

`policy-rules` asks the 19 rule classes that extend `VisibilityRule` directly, one property each in a `Rulebook` as the policy's own program expresses them, for five callers (anonymous, a member, the owner, an administrator, an operator), on a stored rulebook and on one being created. Each line agrees with the application's table (PP 2.2): `AdministratorSecretRule` and `OperatorSecretRule` are written and never read (Q-J18), `AdministratorCreateRule` and `MailTemplateIdentityRule` only while new, `PublicCreateRule` by anyone while new and afterwards by administrators, `PrivateOwnerRule` read by the owner alone. The other five of the application's 24 classes are kinds the program covers elsewhere: `ManagedRule` in `policy-write`, an owner through a holder (`CommissionBuyerRule`, `GroupBuyerRule`, `GroupRecordRule`) in the posts' author, a test on the object (`AudioLibraryRule`, `VideoLibraryRule`) in `MailTemplateStoredRule`.

### 3.3 The startup

`policy-startup` prints the compiled policy's `describe`, the classes the mapper bound after `preload` and the two refusals of `PolicyAccess.check`:

```
the mapper binds classes outside the policy (docs/ARCHITECTURE.md 11.6, PP 5.7): Secret: Secret has no rules: neither it nor a base type has a section (5.7)
the mapper and the policy were built with different property resolvers; give both the same one (docs/ARCHITECTURE.md 11.6, point 7)
```

### 3.4 Platforms, tests and scans

* **The bridge's conformance program**: 7 scenarios, 178 lines, identical on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS` on 3.9.0 (`policy-conformance-summary-3.9.0.txt`), and on HotSpot and Node.js on 3.10.1 (`policy-conformance-summary-3.10.1.txt`). The policy is published for 3.9.0; 3.10.1 links the same artifact.
* **The mapper's program**: 42 scenarios, 881 lines, identical on every target (`mapper-conformance-summary-3.9.0.txt`, `…-3.10.1.txt`). Two scenarios changed on purpose, since Q-J18 changes refinement 2: `merge-rules` asks the two cases now, a property that may be neither read nor written (`unknown-property`, as before) and one that may be written and not read (planned, `(undisclosed) -> "x@example.org"`, also with the stored value); in `merge-access` the new author's `email`, which that access control lets write and not read, is taken instead of noted `unknown-property`. The golden files were rewritten from the program and the difference read line by line.
* **The JSON layer's program** (11 scenarios, 339 lines) and **the CDI program** (7 scenarios, 54 lines) are unchanged on every target; the CDI program's client proxy of `AccessControl` carries `found`.
* **The unit tests** are green on HotSpot and Node.js, on 3.9.0 and 3.10.1, 84 tests each, run uncached with `testFull` (`tests-3.9.0.txt`, `tests-3.10.1.txt`). The bridge has no unit tests of its own: its program is its test.
* **`forbiddenApiCheck`**: the bridge's 3 class files, 187 references, 0 violations; it may reference the mapper's and the policy's public API, never a package `internal` of the mapper, Property, the policy or Reflection (`forbidden-api-scan-policy.txt`). The scans of J1 to J5a pass unchanged.

### 3.5 What it costs

The mapper's conformance program, `fullLinkJS`, Scala 3.9.0 (`bundle-sizes.txt`):

| | Raw | gzip | Difference (gzip) |
|---|---|---|---|
| J5a | 6,309,127 | 807,916 | — |
| J5b | 6,330,566 | 810,617 | +2,701 |

### 3.6 B-J2

`ReadBench` as in J4, without a validator and with `permitAll`, after the reader's changes: the turn after each round and the write-only path of refinement 2 (`read-bench.txt`). Three runs of the J5b tree:

| Run | Creating, constructor vars | Creating, holders | Merging into the page |
|---|---:|---:|---:|
| 1 | 0.88 (95.2 µs against 107.5) | 1.00 (107.1) | 0.76 (93.7 against 122.9) |
| 2 | 0.83 (83.4 against 100.3) | 0.95 (95.0) | 0.75 (83.9 against 112.4) |
| 3 | 0.91 (87.1 against 96.0) | 0.97 (92.9) | 0.83 (88.1 against 106.6) |

J4 measured 0.84 to 0.89, holders 0.95 to 1.02, merging 0.77 to 0.82. The bytes per operation are those of J4 to within 0.1 % for creating; B-J2 holds as before, holders at the old mapper's time.

## 4. Findings

| Id | Finding | Consequence |
|---|---|---|
| F-J5b-1 | **A described signature keeps what it reaches, methods included.** `AccessControl` is described for its client proxies (F-J5-2); its new method reaches `Found`, whose descriptor makes `Found.reach` callable and so links the walker `Reaches` and `Reach`'s descriptor into every program, the browser's too, which never asks for a reach. | Part of the 2.7 kB gzip of 3.5. If it matters, `Found` could be left undescribed (`@unreflected`) once CDI's proxies are shown to need only its type; not tried, since the CDI program passes as it is. The owner's call, with F-J5-2 |
| F-J5b-2 | **The turn after a round needs synchronous loaders.** `found` returns `Unit`; the bridge calls `session.prepare`, which refuses an asynchronous loader. | On the JVM nothing to do. On Node.js a merge whose resolver finds objects with managed rules needs A-J10's asynchronous entry point, decided with the ORM's Q-O5; until then the glue prepares what it can before the call, and a merge that only creates objects needs no facts |
| F-J5b-3 | **A session does not name its policy.** The policy's `PolicySession` has no resolver and no policy. | The resolver check is the startup's, `PolicyAccess.check`, not each `PolicyAccess`'s; 11.6, point 7, says so. Building a `PolicyAccess` per request stays one allocation |
| F-J5b-4 | **A write-only property that holds objects cannot be refused at startup**, as draft 0.11 proposed: whether a property is write-only depends on the caller. | It stays unknown, and so does a write-only identity, which is matched and not written (9.4); 11.6, point 1, is corrected |
| F-J5b-5 | **The bounds of a page.** A call on a collection has the collection as its root; the reach's paths start below each element, and the policy's bounds read member steps only. | `Reach(Vector[Post]: id, version, title)` gives the bounds the policy needs; the root type is printed but not used |
| F-J5b-6 | **One small object per object.** The bridge wraps each of the session's `ObjectDecisions` in an `ObjectAccess`; the per-property answers allocate nothing. | Not measured against B-J3; the policy's own benchmark covers the session (PP B-PP2) |

## 5. Decisions taken in J5b

1. **`found(objects: Seq[Found])`** with a default that does nothing, called once per round with the objects the round answered `Existing`; `Found` carries the object, its request and its reach. Objects the resolver answers `New` need no facts: the policy decides them without loading.
2. **`Reach` is the mapper's own value**, member names from the root; the policy's types appear in the bridge only. `everything` where the view selects all.
3. **Write-only planning** reuses `PlannedChange` with `undisclosed`; `before` is a marker, never the stored value, in the plan and in `Applied.changes`. Refusals that do not depend on the stored value (`not-accepted`, `read-only`, `bound`) are reported without refinement 1.
4. **`PolicyAccess.check`** at startup, after `preload`: one resolver, every bound class covered. `JsonMapper.boundClasses` gives the bound classes.
5. **The bridge has no allow-all mode** (Q-J4): a client uses `JsonMapper.permitAll` and links neither the policy nor the bridge.

## 6. Reproducing

```
sbt "test; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck; cdiConformanceCheck; policyConformanceCheck"
SCALA_EE_SCALA_VERSION=3.10.1 SCALA_EE_SKIP_NATIVE_IMAGE=1 sbt "test; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck; cdiConformanceCheck; policyConformanceCheck"
sbt "mapperBench/runMain com.anjunar.scalaee.json.mapper.bench.ReadBench"
```

The sbt server reads environment variables when it starts: `sbt shutdown` first. Besides what J5a needs, Scala EE Property's policy 1.0.0-SNAPSHOT (`scala-ee-property-policy`, JVM and Scala.js, from `3df3bb1` or later) must be in `~/.ivy2/local`.

## 7. Evidence (E-J9)

| File | Content |
|---|---|
| `policy-conformance-summary-3.9.0.txt`, `policy-conformance-summary-3.10.1.txt` | The bridge's program on four targets (3.9.0) and two (3.10.1), with the tool versions |
| `mapper-conformance-summary-3.9.0.txt`, `mapper-conformance-summary-3.10.1.txt` | The mapper's program with the two revised scenarios |
| `json-conformance-summary-3.9.0.txt`, `cdi-conformance-summary-3.9.0.txt` | The JSON layer's and the CDI program, unchanged |
| `tests-3.9.0.txt`, `tests-3.10.1.txt` | The unit tests on HotSpot and Node.js |
| `forbidden-api-scan-policy.txt` | The scan of the bridge's class files |
| `bundle-sizes.txt` | The measurements of 3.5 |
| `read-bench.txt` | B-J2, 3.6 |

## 8. Next

J5 is done. Open for the owner: F-J5b-1 and F-J5-2, the descriptors' bytes in the browser; Q-J1, Q-J2 and Q-J14 as they were. Next in the roadmap is J6, the client's change tracking and meta-model (12, 13), where point 8 of 11.6 is settled; points 2 on Node.js (A-J10) and 6 (the reference SPI) wait for the ORM.
