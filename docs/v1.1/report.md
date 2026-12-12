# 1.1: report

One section per item of the Anjunar Stack plan (`IdeaProjects/ANJUNAR-STACK-PLAN.md`, section 3), in the order they
were built on `master`: A-J1, references and owner pointers, in sections 1 to 5; A-J2, the JDK types, in section 6; A-J3, names and
exclusions on the builder, in section 7; A-J4, views by name, by default and mounted, in section 8; A-J5, parameters and messages, in section 9; A-J6, the documents, in section 10; JAX-RS's XR-RS3 rest and the ORM's F-W7-1 in section 11; A-J7, an object's identity, in section 12; a tracked model's views in section 13; the ORM's version in section 14; Property's XR-PP-C2, the access control's turn before a call, in section 15; its XR-PP-C1, the policy's CDI module, in section 16; JAX-RS's F-ER-1, whether one view covers another, in section 17; the stack move's F-C4-3, the builder's names before `build()`, in section 18; its F-C4-5 and F-C4-7, the builder's declarations under `BindingMode.Annotated` and `forMapper` without `NoCascade`, in section 19; its F-C4-14, a reach without a property kept from the policy session, in section 20.

| | |
|---|---|
| Work | The ORM's XR-O4 (the reference SPI for its `Ref[T]`) and XR-O6 (its `@Owner` members), decided by the owner for the mapper's 1.1 (docs/ARCHITECTURE.md 21.4); the Anjunar Stack plan's A-J1 (`IdeaProjects/ANJUNAR-STACK-PLAN.md`, section 3), which the owner approved on 2026-12-08 |
| Started | 2026-12-08, at the owner's "Dann mal v1.1", on `master` (1.1.0-SNAPSHOT) after 1.0.0 was tagged |
| State | A-J1 implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master` (`5ebc6af`), published to `~/.ivy2/local` as 1.1.0-SNAPSHOT, not pushed. A-J2 committed as `c641ee8` and published the same way (section 6); A-J3 committed as `977141e` (section 7); A-J4 as `777ac67` (section 8), both published; A-J5 as `8bf9efa` (section 9), published; A-J6 as `15f5d06` (section 10); XR-RS3 and F-W7-1 as section 11 says |
| Acceptance | The ORM's WP7 gate: "the mapper's conformance cases for references run against the ORM". The cases are the scenarios `references` and `owner-pointers`, whose model stands in for the ORM's types, so the ORM can run them against its own (section 4) |
| Evidence | E-J14: `mapper-tests/golden/references.log`, `mapper-tests/golden/owner-pointers.log`, `MapperSuite`, `GuideSuite`, this report |

## 1. The result in brief

* **References are a kind of position.** `JsonMapper.builder.reference(adapter)` names a reference class through the
  new SPI `spi.ReferenceAdapter[R]`. A reference is written as `null` or `{"id": …}`, loaded or not, and as its target
  through the view only where it is loaded and the view continues through `get`; `write` never loads. On input its
  identity goes to the resolver in the same rounds as every identity; `Existing` gives a reference, `New` is
  `reference-not-found`, `Refused` is `reference-refused`, keys beside the identity are `not-accepted`, and an unchanged
  reference asks nothing. References are planned, checked for staleness and tracked by identity, so a loaded and an
  unloaded reference to one target are no change (8.4).
* **Owner pointers are never read.** `builder.ownerPointer[A]` marks every member annotated with `A`. Such a member is
  `read-only` on input, whatever the view, and is written only where a view names it, as the owner's identity, never
  nested, so it makes no cycle (8.5).
* **Additive.** `apiCheck` against 1.0.0 finds no problem: a builder method each, a new SPI trait, and
  `BoundProperty.ownerPointer` with a default.
* **The same log on every target**: 51 scenarios and 1,234 lines of the conformance program on HotSpot, in a native
  image and on Node.js after `fastLinkJS` and `fullLinkJS`, on Scala 3.9.0 and 3.10.1.

## 2. What was built

| Path | Content |
|---|---|
| `mapper/…/spi/ReferenceAdapter.scala` | The SPI: `referenceClass`, `target` (the type argument by default), `id`, `loaded`, `empty`, `of`, `targetMember` |
| `mapper/…/JsonMapper.scala` | `Builder.reference(adapter)`, `Builder.ownerPointer[A]` |
| `mapper/…/Binding.scala` | `BoundProperty.ownerPointer` (default `false`) |
| `mapper/…/internal/Forms.scala` | `Form.Ref`: the reference's adapter, declared type and target position; its identity, `idOf`, `expands` |
| `mapper/…/internal/Bindings.scala` | Reference forms for plain and applied reference classes; owner pointers and their startup errors; equality by identity (`sameValue`, `sameSeq`, `sameSet`, `sameMap`) |
| `mapper/…/internal/Writer.scala` | `reference`, `ownerPointer`, `identityOnly` |
| `mapper/…/internal/Reader.scala` | `decodeRef`, `peekReference`, `referenceTo`; references in the rounds without places; the owner pointer's refusal |
| `mapper/…/internal/PatchCheck.scala`, `SchemaWriter.scala`, `Reaches.scala`, `Show.scala`, `ViewNode.scala` | The same rules for patches, schemas, `reach`, planned changes and views (`ViewNode.names`) |
| `mapper-tests/…/conformance/model/References.scala` | The stand-ins: `Root`, `Ref` (three cases, the loaded one unequal to the unloaded one), `RefAdapter`, `Member`, `Label`, the hierarchy `Party`, `Ticket` with references in every shape, `OwnerMark`, `Invoice` and `InvoiceLine`, three classes that fail at startup |
| `mapper-tests/…/conformance/ReferenceScenarios.scala` | The scenarios `owner-pointers` and `references` |

## 3. Decisions taken in the work

1. **No `unresolved` in the adapter** (deviation from XR-O4's wording). A resolver that accepts an identity without
   loading its target answers `Existing(Ref(id))`; the mapper takes a reference to the requested identity as it is.
   The adapter needs only `empty` and `of`, and the decision stays with the resolver, where the ORM's authorisation is.
2. **`{"id": …}`, not the id string.** The ORM's 1.0 codec `OrmJson.ref` writes a reference as its id; 1.1 writes an
   object, which has room for the expanded target and the type key and reads back through the same position. A codec
   for the applied type still wins (6.5), so an application can keep the strings.
3. **Expansion only through `targetMember`.** A path that ends at the reference (as every path of `View.all`) writes
   its identity; only `…get.get.name` (the holder's `get`, then the reference's) expands a loaded target. A reference's
   target is another aggregate, and `write` must not decide to load it.
4. **No type key for an unexpanded reference.** An unloaded reference does not know its target's class, so a loaded one
   does not write it either: one identity, one document, whether loaded or not. A type key in input is optional; one
   that names another class than a loaded target's, or than what the resolver answers, is `type-change`.
5. **`New` is `reference-not-found`**, also from `EntityResolver.contained`, the default: a document does not create
   the target of a reference.
6. **References take no place in Q-J16 and no turn of the access control's `found`.** A reference is no object of the
   call; whether a caller may point at a target is the resolver's to decide.
7. **The owner pointer is read-only whatever the view** and written only where a view names it explicitly, not through
   `View.all`: a document sent back with a narrower view still carries it without a problem, since an equal value
   asks nothing (9.2, refinement 1).
8. **An `Option` of a reference** writes `null` for `None` and for `Some(empty)`, and reads `null` as `None`; its schema
   is the reference's, which admits `null` already.

## 4. For the ORM

* Register `reference(adapter)` for `Ref` in the ORM's JSON module, with an adapter from `Ref`'s public API (the
  model's `RefAdapter` shows one in eight lines), and `ownerPointer[Owner]`.
* The resolver answers a `Ref`'s identity as for a root: load and authorise, or accept without loading as
  `Existing(Ref(id))`, or `Refused`. `held` is `None` for a reference.
* To run the conformance cases against the ORM (WP7's gate): the scenarios in `ReferenceScenarios.scala` use only
  the public API and the stand-ins in `References.scala`; replacing `Ref`, `Root`, `RefAdapter` and `OwnerMark` with
  the ORM's types gives the same documents, but for identities and the class names in messages.
* A new child is validated in phase 1 with its owner pointer unset, since Property's hook sets it in phase 2: no
  constraint belongs on an `@Owner` member.

## 5. Verification

| What | Result |
|---|---|
| `mapperConformanceCheck` | 51 scenarios (49 of 1.0, `owner-pointers` and `references`), 1,234 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS` (`evidence/checks-3.9.0.txt`) |
| `conformanceCheck`, `cdiConformanceCheck`, `policyConformanceCheck` | PASS on the four targets, their logs unchanged |
| `pilotCheck` | 15 scenarios, 106 lines, unchanged on HotSpot and `fastLinkJS` |
| Unit tests | `testFull`, none taken from sbt's cache, on the JVM and Node.js: `MapperSuite` with five tests of 8.4 and 8.5, `GuideSuite` with section 12 |
| `forbiddenApiCheck` | PASS |
| `apiCheck` against 1.0.0 | PASS, no problem of MiMa or TASTy-MiMa in any of the seven modules (`evidence/api-check-summary.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 51 scenarios and 1,234 lines (`evidence/checks-3.10.1.txt`) |
| The release command | `publishAllLocal`: the artifacts as 1.1.0-SNAPSHOT into the local Ivy repository |

The checks ran on the E-cores while another session held `LOADRUN.lock`; no time is compared here.

## 6. A-J2: the JDK types

The types the stack's models bind that 1.0 left to codecs (the audit's 6.5) are forms of the core (6.4, E-J15):

| Type | Form | Where |
|---|---|---|
| `java.math.BigDecimal`, `BigInteger` | as `BigDecimal` and `BigInt`: a number in plain notation, read from a number or a string | `Form.JBigD`, `Form.JBigI` |
| `java.net.URI` | its string; schema `format: uri-reference` | `Form.Text` (`Form.Uri`) |
| `java.util.Locale` | its BCP 47 language tag; the JVM only | `FormsPlatform` in `src/main/scalajvm`, empty in `src/main/scalajs` |
| `java.util.Optional[T]` | `null` for empty | `Form.Opt` of the kind `Java` |
| `java.lang.Integer` and the other seven boxes | `null` for `null` | `Form.Opt` of the kind `Boxed` |
| `Array[T]` but bytes | an array | `Form.Coll` of the kind `Array`, created through `ClassDescriptor.newArray` for a described class |

Decisions taken in the work:

1. **A box and an `Optional` are optional values**, as `Option` is: one `Form.Opt` with a kind that knows the model's
   value for none and for a value, so that writing, reading, merging, planning, patches, schemas and tracking need no
   case of their own. A constructor parameter of such a type that a document leaves out gets none, as an `Option`'s does.
2. **A `java.math.BigDecimal` compares by value.** Its `equals` tells `12.5` from `12.50`; `BigDecimal` does not. A
   client that sends back `12.5` for a stored `12.50` asks no change, as with `BigDecimal`, and the stored scale stays.
3. **Arrays without `java.lang.reflect`.** Primitives, `String`, `UUID`, `BigDecimal`, `BigInt` and `Json` are created
   directly; a described class through Reflection's `newArray`, which its module generates where the class is an array
   element in a described signature (`Array[Point]` in `JdkTypes`), or with `@arrays`; an enum is a described class
   and takes the same way. Another element type (a box, `URI`, `Locale`, `Optional`) is a `BindingException` that
   names a `Seq` instead. Arrays compare by their elements, so an unchanged array asks no change.
4. **`Locale` on the JVM only.** Scala.js's library has none; the form comes from a platform source, and a Scala.js
   program that has its own `Locale` registers a codec. The conformance program, whose log is the same everywhere,
   leaves it out; `LocaleSuite`, a JVM-only suite, tests it.
5. **`java.net.URI` in the forbidden-API scan.** `java.net` is forbidden in the core as network access (4.2); `URI` is a
   value, and the scan allows exactly its constructor and `URISyntaxException`. Nothing that resolves or opens
   (`toURL`) is referenced.
6. **`LocalDateTime` and `LocalTime`** are `-time`'s since 1.0, so A-J2 adds nothing there.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 52 scenarios with the new `jdk-types`, 1,284 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the other 51 unchanged |
| Unit tests | `testFull`: `MapperSuite` with a test of the forms, `LocaleSuite` (JVM) with three |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, its summary unchanged (`evidence/checks-aj2-3.9.0.txt`, `evidence/api-check-summary.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 52 scenarios and 1,284 lines (`evidence/checks-aj2-3.10.1.txt`) |

The checks on 3.9.0 ran on the E-cores while another session held `LOADRUN.lock`, those on 3.10.1 on all cores.

## 7. A-J3: names and exclusions on the builder

What `@JsonProperty` and `@JsonIgnore` say can be said on the builder, for a class one cannot annotate (6.9, 15.2,
E-J16). 15.2 has shown `.bind[RestLink](…)` since draft 0.1; 1.0 did not build it, and the audit found the gap (its
6.5).

```scala
JsonMapper.builder.access(access)
  .bind[RestLink](_.name(_.href, "url").ignore(_.internal))
  .bind[UserLogin](_.name(_.login, "user").ignoreOnOutput(_.secret).ignoreOnInput(_.note).name(_.display, "display"))
  .bind[AdminLogin](_.name(_.login, "admin"))
```

`bind[E]` takes a function on `Members[E]`, an immutable value with `name`, `ignore`, `ignoreOnInput` and
`ignoreOnOutput` from selectors (Prop. 23.3) and `nameOf` and `ignoreOf` from paths built elsewhere.

Decisions taken in the work:

1. **A rule names a member of the class itself.** A selector with more than one step (`_.author.get.get.nickName`) is
   an `IllegalArgumentException` when the rule is made, as an empty name is; a rule is per class, as an annotation is.
2. **Rules follow the class hierarchy**, as `identity` does: a rule for `UserLogin` holds for `AdminLogin`. A subclass's
   rule wins over its base class's, and of two for one class the later. The builder's name wins over `@JsonProperty`,
   so that a class from a library whose annotations do not fit can be renamed.
3. **Exclusions add up.** `ignoreOnOutput` on the builder and `@JsonIgnore(output = false)` on the member exclude it
   both ways; nothing on the builder brings back what an annotation excludes.
4. **A name is a marker.** As `@JsonProperty` does, it opts a `lazy val` or a `def` in (`display`), binds the member
   under `BindingMode.Annotated`, and on a member that is not bound it is a `BindingException` (6.10): "UserLogin.secret
   carries a name on the builder (bind) but is not bound: the builder's bind excludes it from output and input".
5. **The other annotations get no builder form.** `@JsonId` has `identity[E]`, `@JsonWith` a codec per type;
   `@JsonAlways`, `@JsonInline` and `@JsonTypeName` have none, since the stack does not need them. 6.9 said before that
   everything an annotation says can be said on the builder; it now says what can.
6. **The names reach everything else.** Validation's names (`memberNames`), schemas, the planner and tracking read the
   binding, so a builder name is the name everywhere, as the scenario shows for `memberNames` and the schema.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 53 scenarios with the new `member-rules`, 1,334 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the other 52 unchanged |
| Unit tests | `MapperSuite`: three tests (the rules along the hierarchy and against `@JsonProperty`; `BindingMode.Annotated` and the startup error; the two `IllegalArgumentException`s), on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, its summary unchanged (`evidence/checks-aj3-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 53 scenarios and 1,334 lines (`evidence/checks-aj3-3.10.1.txt`) |

Both runs used all cores.

## 8. A-J4: views by name, by default and mounted

What the application's named entity graphs and their `@EntityGraph("BlogPost.full")` uses (230 of them) need of the
view (7.2 rule 10, 7.3, 7.4, E-J17); the audit found none of the three (its 6.5).

```scala
object User:     val summary = View[User](_.nickName)
object BlogPost:
  val list = View[BlogPost](_.title).mount(_.author, User.summary).mount(_.tags.each, View[Tag](_.label))
  val full = list ++ View[BlogPost](_.content)

val m = JsonMapper.builder.access(access)
  .view("BlogPost.list", BlogPost.list).view("BlogPost.full", BlogPost.full)
  .defaultView(BlogPost.list).defaultView(User.summary)
  .build()

m.view[BlogPost]("BlogPost.full")   // typed; m.views lists the names
m.write(post)                       // as BlogPost.list; m.write(post, View.all[BlogPost]) for everything
```

Decisions taken in the work:

1. **A mounted view is its paths written out.** `mount` joins the mounted view's paths below the position and keeps no
   reference to it, so `list` above equals `View[BlogPost](_.title, _.author.get.get.nickName, _.tags.each.label)`, and
   everything that reads a view (the planner, `track`, `schema`, `reach`, the policy's bridge) needed no change. The
   subgraph is a value, as the view is; `at` gives the mounted selection back.
2. **The position ends where a path may end.** Property's paths refuse a path that ends with `.get` on an `Option`, so
   the position is `_.author`, not `_.author.get.get`, and `mount`'s selector is `E => Any`, as `narrowAt`'s position
   is a path of any type. The mounted view's class is therefore not checked against the position by the compiler: its
   paths are resolved there when the view is compiled, at `preload` or first use, and a path that does not resolve
   fails there with the path's name (7.3).
3. **`View.none` mounted is the position alone.** A path that ends at a position selects everything below it (rule 3),
   so a mounted `View.none` cannot be a path: the view keeps such positions apart (`bare`, internal) and selects the
   position with only what every object carries below it (rule 6), the identity for an identified object. `View.all`
   mounted is a path that ends there; a view that already selects everything below the position stays as it is.
4. **A name is the builder's, once.** `view(name, v)` registers a view under a string; a name given twice is the
   builder's `IllegalArgumentException`, a name the builder did not give a `NoSuchElementException` from
   `mapper.view[E](name)`, and a view of another class (not `E` or a base class of it) an `IllegalArgumentException`.
   The names are not checked against any convention: the glue decides how `@UseView` names them.
5. **A default is per class and its subclasses, at a call's root only.** `defaultView(v)` holds for every call on
   `v`'s class or a subclass that names no view: `write`, `read`, `prepareNew`, `prepare`, `merge`, `patch`, `track`,
   `schema`, `reach`, also where the root is an `Option`, a collection or a map of the class. The nearest base class's
   default holds where a class has none; of two for one class the later. Below the root the call's view decides, so a
   default never changes what a parent's view writes of a child. A call that wants everything names `View.all`;
   `mapper.defaultView[E]` answers which view holds.
6. **`preload` resolves them.** The named views and the defaults are compiled with the classes `preload` binds, so a
   path that does not resolve fails the start, not the first request.
7. **`at` through elements.** `View.at` with a path that ends at a collection's elements (`_.tags.each`) kept the
   element step in the paths it gave, `View(Tag[*].label)`, a view of `Tag` that does not resolve. It now starts after
   the steps the path takes past its last member, so `mount` and `at` are inverse. A behaviour change of a 1.0 method,
   for a case that gave an unusable view; listed in the changelog.
8. **Binary compatibility.** `View` gained the private field for decision 3; its 1.0 constructor, which every inlined
   `View.apply` compiled against 1.0 calls, stays as a secondary constructor (`@publicInBinary`), so `apiCheck` against
   1.0.0 finds nothing.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 54 scenarios with the new `named-views`, 1,371 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the other 53 unchanged |
| Unit tests | `MapperSuite`: two tests (mounting: equality with the written-out paths, `at`, `View.all`, `View.none`, compiled nodes; names and defaults: the three errors, the nearest base class, a write through an `Option`, the default as the input's whitelist); `GuideSuite`: the guide's examples of A-J3 and A-J4; on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself (`evidence/checks-aj4-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 54 scenarios and 1,371 lines (`evidence/checks-aj4-3.10.1.txt`) |

Both runs used all cores.

## 9. A-J5: parameters and messages

The audit found the mapper's messages English only, and `type-mismatch`, `null-not-allowed` and `required` without
the parameters a client needs to say the same in its own words (its 6.5). Every problem and note now carries them, and
the mapper speaks German on request (14.2, E-J18).

```scala
val de = JsonMapper.builder.access(access).messages(ProblemMessages.german).build()
de.read[Coupon](Json.parse("""{"percent": "x"}"""))
// [{"path":["percent"],"code":"type-mismatch","message":"Erwartet: eine ganze Zahl (Int), gefunden: „x“",
//   "parameters":{"expected":"integer","found":"string","type":"Int","value":"x"}},
//  {"path":["code"],"code":"required","message":"Die Pflichtangabe code fehlt","parameters":{"class":"Coupon","property":"code"}}]
```

Decisions taken in the work:

1. **Parameters for every code, not only the three.** 14.2 now has a column of them. They are the facts a message is
   made of, with tokens where a message has words: `expected` is `integer` where the message says "an integer (Int)",
   with `type` `Int`; `found` the JSON type. A `value` is a string's content or a number's lexeme, cut at 80 characters
   so that a problem does not repeat a long document back. Names are JSON names, as paths are.
2. **Notes carry them too.** `Note` gained `parameters`; its 1.0 constructor stays. A note that read the declared class
   (XR-UI11) adds `readAs`, so that its message can say so.
3. **A message is made from code, parameters and the English message.** `ProblemMessages.message(code, parameters,
   english)` returns the English message for what it has no text for, so an application's own falls back without
   knowing every code, and a new code of a later version is never without a message.
4. **Applied where problems leave the mapper.** The reader, the writer and the patch check make English messages as
   before; `PreparedChange`, `JsonMappingException` and the patch check's exception get them in the builder's
   language. Nothing on phase 1's path changes, so B-J2 is untouched, and `Problems.in` gives a glue the same per
   request (a user's language) without a second mapper. `in` on English problems is all it needs: the English message
   is the fallback.
5. **A violation keeps Validation's message.** Validation localises its own (10.4); `in` leaves `constraint` alone.
6. **German, not a catalogue.** `ProblemMessages.german` is code, written for people who fill in a form: "Die
   Pflichtangabe code fehlt", "null ist für eine Sammlung nicht erlaubt". No resource bundle and no locale lookup, which
   the browser's bundle would pay for; an application with more languages implements the trait.
7. **The problems' JSON form changes by its parameters only.** Ten scenarios' golden files changed, each only where a
   problem's `parameters` were `{}`; the messages, paths and codes are the same. The pilot's deviation D1 (the problem
   form adds fields) covers it for `json-mapper` 1.2.0's clients; its two golden files with problems changed the same
   way.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 55 scenarios with the new `messages`, 1,419 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; ten others changed by their parameters only (decision 7), the remaining 44 unchanged |
| Unit tests | `MapperSuite`: two tests (the parameters of `type-mismatch`, `null-not-allowed`, `required`, a range and a long value; German by the builder and afterwards, a violation, a note, the 1.0 constructor of `Note`, `withAccess`); `GuideSuite`: the guide's example; on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself. `pilotCheck` first failed on its two golden files with problems, which it reported as the accepted deviation D1 with other text; updated, it passes (`evidence/checks-aj5-3.9.0.txt`, runs 1 to 3) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 55 scenarios and 1,419 lines (`evidence/checks-aj5-3.10.1.txt`) |

Both runs used all cores.

## 10. A-J6: the documents

Documents only; no code changed, so no check ran (draft 0.25). The audit found requests of other members that the
mapper's document did not record (its F-AS1) and texts that had gone stale (its F-AS11). Each request is now in the
new 16.8 with its state, read from the asking member's document on 2026-12-08:

| Request | State |
|---|---|
| The ORM's XR-O1, XR-O3 | Met in 1.0 without a change |
| The ORM's XR-O4, XR-O6 | Built in 1.1 (A-J1) |
| Scala EE JAX-RS's XR-RS3 | (1) 16.5 revised in this draft; (2) a reader of the problems' JSON form, and (3) a check of a view's class in the forms that take a `Type`, both open and recommended for 1.1, not built; (4) generic subtypes met in 1.0 (F-RS7-1); (5) `Json.parse` from bytes not a request yet; (6) A-J10 the mapper's own |
| Scala EE Servlet's XR-S5 | None |
| Scala EE UI's XR-UI11 | Met in 1.0 |
| Scala EE UI's XR-UI4 | Open, outside 1.1: Scala Native rows wait for UI's Q-UI8, which waits for its spike S4 on a macOS runner |
| `scalajs-ui`'s XR-U4 | `track` and the access field met in 1.0 (J6); the readable violation document is XR-RS3 (2) |

The stale texts: the summary and 2.5 (the family's state in 1.1 beside draft 0.1's list, which stays as the record),
16.4 and R-J2 (the ORM is one design, draft 0.36; R-J2 retired), 16.6 (the browser's side is Scala EE UI with
`scalajs-ui` 2.0), and "Builds on" (the versions the mapper builds against and the siblings' current drafts). 16.5 is
rewritten after JAX-RS 12.4: the module's body reader and writer, `@UseView` on a method or a parameter, its binders
with the `EntityLoader`, the hook `ChangeCheck`, its RFC 9457 problem details; with what 1.1 adds for it, named and
default views (7.3) and `Problems.in` (14.2).

**For the owner.** Two parts of XR-RS3 could join 1.1 and are not in the plan: a reader beside `Problems.toJson`, which
JAX-RS and `scalajs-ui` would then share instead of JAX-RS's own `MappedProblems`, and a refusal of a view of an
unrelated class in the forms that take a `Type`, which JAX-RS checks at deployment today. Both are small and additive;
neither is built without his word. He delegated it the same day; both are built in section 11.

## 11. Two parts of XR-RS3, and the ORM's F-W7-1

Built on 2026-12-08, draft 0.26 (E-J19). The two parts of Scala EE JAX-RS's XR-RS3 that section 10 recommended, on the
owner's delegation of the same day ("Kläre so viel wie möglich selbst"), and the ORM's F-W7-1 from its WP7 on A-J1.

```scala
Problems.fromJson(problems.toJson).in(ProblemMessages.german)   // a client: the server's problems, in German
mapper.write(post, summon[TypeToken[BlogPost]].tpe, View[User](_.nickName), WriteOptions.default)
// IllegalArgumentException: a view of User does not apply to BlogPost: its root is neither BlogPost nor a base class of it (15.1)
mapper.merge(Json.parse("""{"assignee": "0190…"}"""), ticket)   // as {"assignee": {"id": "0190…"}}
```

Decisions taken in the work:

1. **The reader is the writer's inverse, not a second form.** `Problems.fromJson` reads 14.3's array; what JAX-RS
   wraps (RFC 9457's `errors`) the glue unwraps, as it does today. An element without a string `message`, or without
   `code` and `constraint`, is left out rather than failing the whole read: a client that shows a failure should show
   what it can. Validation's own form without `code` reads as `constraint`, as JAX-RS's `MappedProblems` does; its
   default `invalid` for other objects is not a code of 14.2, so the mapper leaves those out.
2. **Numbers come back as the narrowest whole type**, `Int`, `Long`, `BigInt`, else `BigDecimal`; arrays and objects
   as their trees, since `toJson` writes a `Json` parameter as it is. `Problems.fromJson(p.toJson).toJson` is
   `p.toJson`, and `in(messages)` gives the same text from a problem read back as from the original.
3. **The view check compares classes, not types.** The class the call's root holds, through `Option`, collections and
   a map's values (the classes the default view of A-J4 is found by), must be the view's root or a subclass of it.
   Where either side is no described class (a map of numbers, `View.all[Any]`), nothing is compared, as in 1.0. The
   answer is cached per pair of types, so a request pays one lookup.
4. **Every view of a call is checked**: the main one, `always` of `track`, `required` of `schema` and of
   `WriteOptions`. The typed forms go through the same code; their view is of their class, so the first comparison,
   of the two types, decides.
5. **A bare identity is read by the identity's own form**, as inside `{"id": …}`: a number where the identity is a
   number, a UUID's text where it is a UUID. Its problems are at the reference's position, since the document has no
   `id` member there; an empty string is `reference-not-found`, as `{"id": ""}` is. Writing and schemas are unchanged:
   the mapper still writes the object, and the schema names the form it writes.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 57 scenarios with the new `view-roots` and `problems-read`, 1,482 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; `references` gained five cases, and its case of a bare number now fails on the identity's form (`expected a canonical UUID`) instead of on the reference's; the other 54 unchanged |
| Unit tests | `MapperSuite`: three tests (the reader and its values; the view check through collections, `Option` and the extra views; bare identities); on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself; the pilot unchanged (`evidence/checks-xr-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 57 scenarios and 1,482 lines (`evidence/checks-xr-3.10.1.txt`) |

Both runs used all cores.

## 12. A-J7: an object's identity as JSON

Built on 2026-12-08, draft 0.27 (E-J20). The plan's A-J7, for Scala EE JAX-RS's A-RS11: the owner's one REST contract
of the same day ("Ja, umstellen") has the client send an object where a path or query parameter names it, and the
server's `EntityLoader` load it by its identity. The client's half asks the mapper for that identity in the form a
document writes it; JAX-RS confirmed the signature before it was built. (The plan's A-J7 is not the assumption A-J7
of the architecture's assumptions table, an older id of another series.)

```scala
mapper.identityJson(post)                          // Some(Json.Str("0190…")), as in {"id": "0190…"}
mapper.identityJson(order, summon[TypeToken[Order]].tpe)
mapper.identityJson[Ref[Member]](Ref(id))          // the target's identity, loaded or not
mapper.identityJson(Draft())                       // None: no identity yet
```

Decisions taken in the work:

1. **The identity's own form, as a document writes it.** The result is what `write` puts in `{"id": …}`, a
   `Json.Str` for a UUID or a string, a `Json.Num` for a number, so that the server reads the parameter as it reads
   a bare identity (section 11). The scenario checks that it equals the `id` of `write(View[Member](_.id))`.
2. **The binding is the run-time class's**, as `write` takes it: a subclass at its base class gives its own
   identity, and the builder's `identity[T]` counts. A reference type (8.4) gives its target's identity whether the
   target is loaded or not; an `Option` its content's.
3. **`None` where there is nothing to send**: `null`, `None`, a class without an identity, a value type, an
   identity not yet assigned (`None` or `""`). An object of another class than the type given is a programming
   error and throws `IllegalArgumentException`, as a view of another class does (section 11).
4. **The access control is not asked.** The caller holds the object; the identity names it, it does not show it.
   A trait method with a default body (`None`), so `apiCheck` against 1.0.0 stays without a problem.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 58 scenarios with the new `identity-json`, 1,500 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the other 57 unchanged |
| Unit tests | `MapperSuite`: one test (UUID, number, base class, `Option`, references, the `None` cases, the refusal); `GuideSuite`'s section 12 with the bare identity and `identityJson` of the guide; on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself; the pilot unchanged (`evidence/checks-aj7-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 58 scenarios and 1,500 lines (`evidence/checks-aj7-3.10.1.txt`) |

Both runs used all cores.

## 13. The views of a tracked model, for JAX-RS's `Change[T]`

Built on 2026-12-08, draft 0.28 (E-J21). Scala EE JAX-RS sent the design of its `Change[T]` (A-RS11, its
`docs/one-api/change-design.md`, `aa0f726`) before building it. The mapper's review found nothing new to build for it
and gave four answers, which JAX-RS adopted:

1. An identity is one string or number (6.8); a binding refuses any other form at startup.
2. `tracked.changes` goes through `prepare` on the loaded target, under a view that selects what the client tracked; never
   through `prepareNew`, whose new object would take defaults for every property not changed since the baseline.
3. A whole object is written with `Inclusion.All`, which states the whole state of the properties its view selects (a
   missing key means "unchanged", 9.2); an inlined map is the one thing it cannot empty.
4. An `always` property such as a version is read like any other: written where the server's view selects it and it is
   writable, compared where it is read-only. It is no lock by itself.

The second answer needs the client to know the view it tracked with, which `Tracked` did not expose. JAX-RS asked for it,
so that a client refuses before sending a `Change.of(tracked)` whose view is not the parameter's:

```scala
val tracked = mapper.track(post, FullPost, always = View[BlogPost](_.version))
tracked.view                    // FullPost: the view given, else the mapper's default (7.3), else View.all
tracked.always                  // View(version); View.none where none was given
tracked.view ++ tracked.always  // what the server's view must select to take every difference
```

Both are plain members of `Tracked`; its constructor is the mapper's, so `apiCheck` against 1.0.0 stays without a
problem. The Type form, which may name no view, gives the view it tracked with.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 59 scenarios with the new `tracking-views`, 1,510 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the other 58 unchanged |
| Unit tests | `MapperSuite`: one test (the typed and the Type forms, the default view, `View.none`); `GuideSuite`'s section 8; on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself; the pilot unchanged (`evidence/checks-tv-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 59 scenarios and 1,510 lines (`evidence/checks-tv-3.10.1.txt`) |

Both runs used all cores.

## 14. A version, for the ORM's WP21

Built on 2026-12-08, draft 0.29 (E-J22). The mapper's answer to JAX-RS's `Change[T]` (section 13) noted that a version
is no lock by itself. The ORM confirmed the gap in its WP21 (F-OV1): a client that read version *n* overwrote another
writer's change, because the mapper only noted the document's version and the save compared with a root loaded in
the same request. The ORM closed it in `OrmJson.prepare`, which compares the version before the mapper plans, and asked
for a way to close it in every `prepare`, not only in its own.

```scala
val mapper = JsonMapper.builder.access(policy).version[Root](_.version).build()   // the ORM's OrmJson.configure
mapper.prepare(Json.parse("""{"version": 2, "title": "New"}"""), postAt3)
// problems: /version stale {property: version, version: 2, current: 3}, nothing planned
```

Decisions taken in the work:

1. **Declared like an identity.** `Builder.version[E](_.member)`, for `E` and its subclasses, the form a member must
   have checked when the binding is built: a string or a number, not the identity, not an owner pointer, one per class.
   A declaration rather than a callback: the mapper compares two values of one form, which needs no code of the ORM's,
   and a callback would see the document's value before its form is checked.
2. **`stale` is a problem under every rule**, like `identity-mismatch`: a lenient preset ignores what a client may send
   by mistake, not a document written against another state. It is a problem, not an exception, so that it travels with
   the others to the client; a glue that maps problems to statuses may answer it with 409.
3. **Never written, compared whatever the view selects**: equal asks nothing, without a note, so that clients can send
   back what they read. A missing version and `null` ask nothing, as the ORM's default `VersionCheck.IfPresent` does;
   its `Required` stays in the ORM. A new object, and a root declared new, keep their own.
4. **At every existing object**, the root and objects matched below it, since the binding knows the version wherever
   the class appears. A patch takes the version whatever its view selects; `prepare` compares it.
5. **Output and tracking unchanged.** A view selects the version as any property; a client sends it with
   `track(model, view, always = View[Post](_.version))`. Without the declaration a version is an ordinary property, as
   in 1.0.

| What | Result |
|---|---|
| `mapperConformanceCheck` | 60 scenarios with the new `versions`, 1,539 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the other 59 unchanged |
| Unit tests | `MapperSuite`: one test (the problem, its parameters and German text, equal and missing versions, a new object, the bindings refused); on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself; the pilot unchanged (`evidence/checks-ver-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same 60 scenarios and 1,539 lines (`evidence/checks-ver-3.10.1.txt`) |

Both runs used all cores.

## 15. The access control's turn before a call, for Property's XR-PP-C2

Built on 2026-12-08, draft 0.30 (E-J23). Scala EE Property's CDI module for the policy (its A-P3, Q-PP9;
`scala-ee-property/docs/policy/cdi-module.md` section 4) found that `prepare` before a mapper call is the one piece an
application still writes for every call: the glue knows the root object, the mapper the reach of the view, and only
together do they give the facts a call needs. It asked for a turn of `AccessControl` before the first decision, which
the bridge implements, and an asynchronous variant that Scala EE JAX-RS's `JsonMapperFeature` awaits on Node.js.
JAX-RS proposed the glue's side through the coordinator: `JsonMapper.prepareAsync(root, tpe, view, call)`, a cheap flag,
and the synchronous turn called by the mapper alone.

```scala
// the mapper, before each call's first decision (never for permitAll)
access.prepare(root, reach, CallKind.Write)                  // write: the value written
access.prepare(target, reach, CallKind.Merge)                // prepare, merge, a patch's prepare
access.prepare(null, reach, CallKind.Create)                 // prepareNew, read; a target declared new instead of null
// the glue, where loaders answer through a Future
if mapper.preparesAsync then await(mapper.prepareAsync(entity, tpe, view, CallKind.Write))
```

Decisions taken in the work:

1. **Three kinds, two of them for input.** A merge into an existing root and a creation differ in the root and its
   state, so they are two kinds (JAX-RS's question (a)). A merge into a target declared new (`MergeOptions.newTarget`)
   is a creation with a root. The bridge maps `Write` to `Mode.Read`, `Merge` to `Mode.Input`, `Create` with a root to
   `Mode.Input` with `State.New`, and loads nothing for a creation without one: an object being created asks no fact
   (PP 8.2), and the objects a new document names are the turn after each resolver round's (`found`, 11.6 point 2).
2. **A failure is the access control's own exception**, unwrapped, in the synchronous turn and in the failed future
   (JAX-RS's question (b)): a fact that cannot be loaded is not the document's fault, so it is no `JsonMappingException`
   and no 400. `JsonMapper.prepareAsync` never throws; a view of another class is a failed future too.
3. **After the arguments are checked, never for `permitAll`, not in `track`.** A call that cannot start loads nothing;
   the client's mapper, on `permitAll`, pays nothing, not even the reach; `track`'s snapshots run on the client.
4. **The reach is kept** per root type and compiled view, so a call computes it once; `reach` returns the kept one.
5. **`preparesAsync` is always true for the bridge**, which cannot see whether the session's loaders answer through a
   `Future`. With synchronous loaders, as on the JVM, the future is completed when it is returned, so the glue checks
   `isCompleted` and goes on without suspending. Behind CDI's proxy the flag is asked of the request's access control,
   so only within a request.
6. **A glue that prepares itself, as in 1.0, still works**: the call's own turn walks once more and loads nothing
   (`policy-prepare`). What changes is a call that nobody prepared: it now gets its facts, where 1.0 failed with
   `FactNotLoaded` (`policy-write`); with asynchronous loaders and no await it fails with the session's "use
   prepareAsync" instead.
7. **`Reach` and `CallKind` in the signatures of a described trait** are described as well, since a client proxy of a
   request-scoped access control must forward the three new members, which are `def`s for that reason.

| What | Result |
|---|---|
| `policyConformanceCheck` | 8 scenarios with the new `policy-prepare`, 214 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; `policy-write` now shows a call that nobody prepared getting its facts, the 1.0 failure kept with an access control that takes no turn |
| Unit tests | `MapperSuite`: one test (the turns of `write`, `prepare`, `prepareNew`, a target declared new and a patch, with root, reach and kind; the reach the same instance as `reach`; the arguments checked first; an exception unwrapped; `preparesAsync`; `prepareAsync` completed, failed and for a view of another class); on the JVM and Scala.js rows |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, the other programs, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself; `conformanceCheck` (11 scenarios, 339 lines), `mapperConformanceCheck` (60, 1,539), `cdiConformanceCheck` (7, 54) and the pilot unchanged (`evidence/checks-c2-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same scenarios and lines (`evidence/checks-c2-3.10.1.txt`) |
| Bundle | the conformance program after `fullLinkJS`: 7,289,708 bytes, 907,017 with `gzip -9`, against 7,280,029 and 905,560 before (+9,679, +1,457): the descriptions of `CallKind` and the three members, and the kept reaches |

Both runs used all cores.

## 16. The policy's access control as a CDI bean, for Property's XR-PP-C1

Built on 2026-12-08, draft 0.31 (E-J24). Scala EE Property's CDI module for the policy (its A-P3, Q-PP9;
`scala-ee-property/docs/policy/cdi-module.md` section 4) produces the request's `PolicySession` from the caller and the
application's fact loaders, and leaves the mapper's access control over it to the mapper. The mapper's CDI module
requires exactly one `AccessControl` bean, so a bean in Property's module, or in the bridge, would collide with an
application's own access control. Property therefore asked for a separate artifact that an application adds when it
wants the policy, with `PolicyAccess.check` when the container starts.

```scala
// build.sbt: "com.anjunar" %% "scala-ee-json-mapper-policy-cdi" % "1.1.0", beside -cdi and Property's -policy-cdi
@Singleton object Policies:
  @Produces @Singleton def policy(properties: PropertyResolver): Policy[Caller, String] = Policy.build(properties, Access)(users, posts)

@ApplicationScoped class Members(mapper: JsonMapper):
  def show(user: User): Json = mapper.write(user)   // in a request: the caller's policy, its facts loaded first (section 15)
```

Decisions taken in the work:

1. **A synthetic bean from an extension**, `PolicyAccessExtension`, not a producer in a described object. An extension
   is found as Reflection's subtype of `Extension`, as the mapper's own is, and needs no bean class that discovery
   would have to find. The bean is `PolicyAccess(session, mapper)` on the `PolicySession` bean and the mapper bean,
   request-scoped, with the types `AccessControl` and `Any`.
2. **Request-scoped, behind `AccessControl`'s client proxy**, which `scala-ee-json-mapper-cdi` generates and which
   forwards section 15's three members. The `@Singleton` mapper holds the proxy, and each request gets its caller's
   `PolicyAccess`. A mapper call outside a request fails with `ContextNotActiveException`, as with any request-scoped
   access control (16.3).
3. **The session is not this module's.** It does not depend on Property's `scala-ee-property-policy-cdi`, so an
   application may produce the session itself. A session bean of a scope every caller shares, `@Singleton` or
   `@ApplicationScoped`, is a deployment problem: a session is one caller's and keeps that caller's decisions and
   facts. No session bean is one too. A request-scoped session is reached through its own client proxy, whose shape
   Property's module registers; an application that produces the session itself registers it in its build.
4. **The check runs when the deployment is validated, after the preload.** `PolicyAccess.check` compares the classes
   the mapper has bound with the policy's coverage, so it needs them bound. Scala EE JAX-RS's deployment preloads the
   views of every resource method in an `AfterDeploymentValidation` observer of the default priority. This module's
   observer runs at `Interceptor.Priority.LibraryAfter`, after every observer of the default priority, so it sees what
   they bound. Its failure, and no or a second `Policy` bean, are deployment problems: the start fails, not the first
   request.
5. **A validation run checks presence only.** In `BootstrapMode.Validate` no bean is created, so the module reports a
   missing session or policy bean and a shared session, and leaves `PolicyAccess.check` to the run. Like every
   `AfterDeploymentValidation` observer it runs only when the container found no problem before; an unsatisfied
   injection point, such as a session producer without its policy, is reported first.

| What | Result |
|---|---|
| `cdiConformanceCheck` | 8 scenarios with the new `cdi-policy`, 77 lines, identical to the golden files on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the other 7 unchanged. `cdi-policy`: ann's member written for bob (her address shared with him), cid, ann and nobody, each in its own request, with the loads of the request's session; `preparesAsync` and a completed `prepareAsync` through the client proxy; bob's merge noted `denied`, its fact already loaded in the request; a call outside a request; the deployment problems (two property resolvers, a class bound before the check and outside the policy, no session, a shared session, no policy bean); a validation run that skips the check |
| `forbiddenApiCheck` | the new module's class files: CDI's API, the mapper's, the policy's and Reflection's public API only, PASS |
| `apiCheck` | the new module compared with itself, no release yet; every other module without a problem against 1.0.0 and against itself (`evidence/checks-c1-3.9.0.txt`) |
| The other programs, `testFull`, `pilotCheck` | PASS, unchanged |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS, the same scenarios and lines (`evidence/checks-c1-3.10.1.txt`) |

The run on 3.9.0 used the E-cores only, while another thread's load run held `LOADRUN.lock`; the one on 3.10.1 all cores. The core is unchanged, so the bundle of a program without the module is too.

## 17. Whether one view covers another, for JAX-RS's F-ER-1

Built on 2026-12-08, draft 0.32 (E-J25). Scala EE JAX-RS found that an object read under a narrow view and saved whole
under a wider one sends the client's defaults for what it never received, and the server writes them: both
properties are writable, so no rule refuses it (its F-ER-1, `docs/one-api/report.md`). The owner decided on 2026-12-08
that the client refuses such a save. The client remembers the view an object was read with; JAX-RS asked the mapper,
through the coordinator, for the check with a signature of its own.

```scala
mapper.covers[User](readWith, saveWith)            // false: the save would send what the client never read
mapper.covers(tpe, readWith, null)                 // null: the class's default view, as a call takes it
```

Decisions taken in the work:

1. **On the compiled views**, as the calls use them: rule 3 (a path that ends at a property selects everything below
   it), collections, `Option` and maps transparent, mounts written out, bare positions, and the narrowings per
   subtype, at the root and below it. `reading` covers `writing` when every member `writing` selects is selected by
   `reading` with what is below it, and, for each subtype `writing` narrows to, `reading` with its own narrowings for
   that subtype covers `writing`'s there. An object of a class neither narrows to gets the base selections of both,
   which the first comparison covers; one below several subtypes gets the union of theirs, which their comparisons
   cover.
2. **Everything is covered only by everything.** A position below which `writing` selects everything (`View.all`, or a
   path that ends there) is not covered by a `reading` that names every property there: the model may gain one, and
   a recursive model has no end. The check stays a comparison of the two views, without the model.
3. **Selections only.** What the access control permits and whether a property is read at all play no part, as JAX-RS
   asked: a property written and never read is covered by a view that selects it. The identity, the type key and the
   `@JsonAlways` properties belong to every object under both views (rule 6).
4. **`null` is the default view**, the class's own or its nearest base class's, else `View.all`, as a call takes it
   (7.3); a view of another class is an `IllegalArgumentException`, as in a call (15.1).
5. **Kept per pair of compiled views**, which the mapper already keeps per view, so a save asks a map. The trait's
   default, for an implementation other than the mapper's, compares the two views' trees with `null` as `View.all`.

| What | Result |
|---|---|
| Unit tests | `MapperSuite`: one test (a view and itself, `View.all`, rule 3 both ways, other members, `View.none`, a collection, a mount, a bare position, narrowings at the root and below it, the default view with and without one, the `Type` form through a collection and with a base class's view, views of another class refused); on the JVM and Scala.js rows |
| The programs, `forbiddenApiCheck`, `apiCheck` against 1.0.0, `pilotCheck` | PASS, every program unchanged; `apiCheck` without a problem in any module, against 1.0.0 and against itself (`evidence/checks-er-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS (`evidence/checks-er-3.10.1.txt`) |
| Bundle | the conformance program after `fullLinkJS`, which does not call `covers`: 7,289,791 bytes, 907,028 with `gzip -9`, against 7,289,708 and 907,017 after section 15 (+83, +11): the map that keeps the answers |

Both runs used all cores.

## 18. The builder's names before `build()`, for the stack move's F-C4-3

Built on 2026-12-08, draft 0.33 (E-J26). The Anjunar Stack's move found, and Property's and Validation's threads
analysed, that `ValidatorFactory.builder.forMapper(builder)` named members, not JSON names, whenever the builder had
not built a mapper yet: `propertyNames` wraps the builder's `memberNames`, which answered from the bindings of the
mapper built last and with the member's own name before that. A validator that ran before `build()`, or a factory
given a builder that is never built itself, put `strictOnly` where the client sent `strict_only`, without a warning.
The coordinator proposed two fixes, names from the builder's configuration as it is or a refusal before `build()`, and
left the choice to the mapper.

```scala
val builder = JsonMapper.builder.access(AccessControl.permitAll).naming(NamingStrategy.snakeCase)
val factory = ValidatorFactory.builder.forMapper(builder).build()   // builder never built
factory.validator.validate(Catalogued(), classOf[Strict])           // strict_only @Min (1.0: strictOnly @Min)
```

Decisions taken in the work:

1. **Names from the configuration, not a refusal.** A refusal before `build()` would break the documented order (the
   factory first, then `builder.validation(factory).build()`) for a validator that runs early, and would leave a
   builder kept only for its names without any. The names a mapper of the builder would use are known from the
   configuration alone, so the builder answers with them.
2. **A preview of the bindings, made anew when the configuration changes.** Until a mapper is built, `memberNames`
   answers from `Bindings` of the configuration as it is at the call, as `build()` makes them. Every setter replaces
   the value it changes, so a preview whose configuration holds the same values is current, and one that does not is
   made anew; no setter has to remember to drop it. `build()` drops it. Bindings are lazy, so a preview costs what the
   names asked for cost.
3. **Once built, the built mapper's names**, of the configuration it was built with, until the builder builds the
   next, as in 1.0: a factory belongs to the mapper it names, not to later changes of the builder.
4. **Threads as the builder.** Before `build()` the names are for the thread that configures the builder, which is
   not thread-safe; after it they are the built mapper's, for every thread, as in 1.0.
5. **Additive.** No signature changes; a builder that is built before its names are asked answers as in 1.0.

| What | Result |
|---|---|
| Unit tests | `MapperSuite`: one test (snake case and `@JsonProperty` before a build, a member that is not bound, a rule added by `bind` and a change of the naming strategy heeded, the built mapper's names after a later change, the next build's); on the JVM and Scala.js rows |
| The programs | `validation-names` gains one line, a factory of a builder that is never built: `strict_only @Min`, where 1.0 wrote `strictOnly @Min`; 60 scenarios, 1,540 lines, identical on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; every other program unchanged |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself (`evidence/checks-cn-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS (`evidence/checks-cn-3.10.1.txt`) |
| Bundle | the conformance program after `fullLinkJS`: 7,292,512 bytes, 907,422 with `gzip -9`, against 7,289,791 and 907,028 after section 17 (+2,721, +394): the preview's code and the scenario's new line |

Both runs used all cores.

## 19. Two findings of the stack move: F-C4-5 and F-C4-7

Built on 2026-12-09, draft 0.34 (E-J27, E-J28). Both came from the Anjunar Stack's move through the coordinator; both
change behaviour without a change of signature.

**F-C4-5.** The stack binds annotated members only (`BindingMode.Annotated`, its S10). The ORM's base classes carry no
mapper annotation, and its JSON module declares their identity and version on the builder
(`identity[Entity](_.id)`, `version[Root](_.version)`, `ownerPointer[Owner]`). Under `Annotated` neither was bound: an
entity's JSON had no `id` and no `version`, and no reference to one could be read ("no identity"). The stack named both
on the builder itself (its S30) to get on.

```scala
JsonMapper.builder.binding(BindingMode.Annotated)
  .identity[Keyed](_.key).version[Entity](_.version).ownerPointer[OwnerMark]   // each binds its member now
```

1. **A declaration on the builder opts a member in, as `@JsonId` does.** The builder's identity is the annotation's
   stand-in for classes that do not carry one (6.8), and a version and an owner pointer's annotation say as much of a
   member. A name on the builder (`bind`) already opted in; the three now do too. So `OrmJson.configure` suffices
   under either mode, and the ORM needs no change; the stack's own names for `id` and `version` do no harm.
2. **The exclusions still hold.** A declared member that is not public, that Reflection cannot read, or that
   `@JsonIgnore` excludes both ways stays unbound, as under `BindingMode.All`.
3. **Under `BindingMode.All` nothing changes**: the members were bound there already.

**F-C4-7.** `forMapper` installed `traversal(NoCascade)`, the right setting for the mapper's own calls. The stack also
used its factory's validator outside the mapper, in tests and tools (`ContentLab`), where it missed the violations of
nested objects, `items[0].question`, without a word. Validation's thread proposed to drop `NoCascade` from `forMapper`,
as the factory under CDI never had it.

1. **`forMapper` no longer installs `NoCascade`**; the object stays, for a factory that serves the mapper alone
   (`forMapper(builder).traversal(NoCascade)`).
2. **The mapper's results are the same.** Of each call the mapper keeps the violations of the object it validates
   (10.3, F-J4-2); the scenario `validation-findings` compares the four documents of the findings between the two
   factories, now plain `forMapper` against one with `NoCascade`, and they agree.
3. **The cost is the cascade's work**: an object the document creates is also validated by the call on each created
   object above it along `@Valid`, and an object a created one refers to along `@Valid` is validated whole, its
   violations dropped. A server whose models are the ORM's sets the ORM's traversal policy after `forMapper`
   (`traversal(OrmValidation.traversal)`), which never loads a collection and never follows a `Ref`; a server that
   wants none of the work adds `NoCascade`. A validator derived without cascades from any factory, Validation's XR-J1
   (1), which it declined as not needed, would let the mapper save the work whatever the factory; it is not asked
   again here.

| What | Result |
|---|---|
| Unit tests | `MapperSuite`: one test for F-C4-5 (the builder's identity, its version in a subclass, a member with an owner pointer's annotation, the output, 1.0's rule without the declarations); on the JVM and Scala.js rows |
| The programs | `validation-findings` gains two lines, `forMapper`'s validator outside the mapper on an order with an invalid line (`lines[0].quantity @Min`) and a factory with `NoCascade` on the same order (`no violation`); its four documents give the same problems with both factories; 60 scenarios, 1,542 lines, identical on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the pilot program, which builds its factory with `forMapper`, and every other program unchanged |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself (`evidence/checks-c4-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS (`evidence/checks-c4-3.10.1.txt`) |
| Bundle | the conformance program after `fullLinkJS`: 7,294,437 bytes, 907,589 with `gzip -9`, against 7,292,512 and 907,422 after section 18 (+1,925, +167): the scenario's two lines and the check of the builder's declarations in `Bindings` |

Both runs used all cores.

## 20. A reach without a property, for the stack move's F-C4-14

Built on 2026-12-09, draft 0.35 (E-J29). The stack found that the answer of a request no resource matched, a 404 with
its problem document, failed with "[scala-ee-property-policy-cdi] no caller is set for this request". Scala EE
JAX-RS's JSON feature gives every JSON answer the mapper's turn before the call (`prepareAsync`), and `PolicyAccess`
took the call's reach to the request's policy session, whose CDI producer needs the caller; the stack set it only
after matching. Its problem document is a JSON tree, whose reach selects no property: `Reach(Json: )`. The stack now
sets the caller before matching (its S76); the coordinator asked, at low priority, that such a reach not go to the
session at all.

Decisions taken in the work:

1. **A reach that selects nothing is not taken to the session**: one that is not `everything` and has no path, a
   string's, a JSON tree's, a value's with a codec of its own, or an object's whose view selects nothing of a class
   without an identity. The session's `prepare` would walk such a root without selecting a property, collect no
   question and load nothing (Property's `SessionImpl.collectAll`, 1.0.0), so skipping it changes no decision.
2. **Everywhere the bridge prepares**: the mapper's turn (`prepare`, `prepareAsync`), the rounds' `found`, and the
   glue's `prepare(root, view, mode)` and `prepareAsync` of 1.0. A call whose reach selects a property still asks the
   session, and fails as before where it has no caller: the scenario shows both.
3. **Decisions are untouched.** `root` and `nested` still go to the session; a JSON tree, a string or a codec value is
   no object the mapper asks about, so such an answer needs no session at all.

| What | Result |
|---|---|
| The programs | `policy-prepare` gains six lines, with a session that fails on every use as one without a caller does: a JSON tree's reach, `Reach(Json: )`; its `prepareAsync`, completed; its write; a string's write; and a write of a user, which still asks the session and fails; identical on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; every other program unchanged |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, `pilotCheck` | PASS; `apiCheck` without a problem in any module, against 1.0.0 and against itself (`evidence/checks-c414-3.9.0.txt`) |
| Scala 3.10.1 | `testFull` and the five programs without the native image: PASS (`evidence/checks-c414-3.10.1.txt`) |

Both runs used all cores.

## 21. What a document may cost, for the security review

Built on 2026-12-12, draft 0.36 (E-J30), on the owner's word ("Bitte alles beheben"), after the family's security
review of the same day (`IdeaProjects/SCALA-EE-SECURITY-REVIEW.md`, its JS-1, JS-2 and JS-3). A document of about a
megabyte kept a server busy for seconds, and one of 33 characters filled its memory. The same code is in 1.0.0, so the
fix also goes to `1.0.x`.

Decisions taken in the work:

1. **An object's index does not depend on its names' hash codes** (JS-1). The open-addressing table stays, since it is
   the faster one for every name nobody made for it. It counts its probes; beyond eight per name on average the index
   is the positions in the order of the names, built with n log n comparisons and searched in log n. While it reads,
   the reader finds duplicate keys through the JDK's `HashSet`, which keeps names of one hash code in a tree, and on
   Scala.js through a JavaScript `Map`, whose hash is seeded per process.
2. **`ListSet` is gone** (JS-3): `OrderedSet` keeps the document's order as it did and is built in linear time.
   Elements that are values are found by hash code. Objects are searched, as in a `ListSet`, since the plan may still
   write into one of them after the set exists.
3. **A budget instead of a limit on elements.** The mapper compares a document's values with each other for sets, map
   keys and identities. It uses one table for that, `ValueIndex`, whose slots depend on a random factor, and counts the
   comparisons of different values that share one hash code; after ten million the call ends with `hash-collisions`. A
   limit on the number of elements would refuse documents that are only large. An application's class with a constant
   `hashCode`, which some applications give their entities, stays usable up to some 4,000 new instances in one
   set. The bound holds for the application's own hash tables too, which meet the same values next. Found after the
   review: those tables, the one of a set or map holder among them, have no random factor, so values of 32,768
   different hash codes can share one slot. 65,536 such texts (1.2 MB) took a `SetProperty` 4.2 s. `ValueIndex.settle`
   counts the steps that such a table takes past them and spends them from the same budget, eight for one comparison.
4. **Three relatives found while fixing**: the places of one identity were compared with each other, so an order of
   40,000 lines that name one article cost 800 million comparisons (`Given` merges what the places give); the names a
   place had already given were searched in a list of documents; the keys beside a reference's identity each searched
   all later ones.
5. **Decimals** (JS-2): an exponent may stand for 1,000 zeros when a decimal is read and for 100 when it is written in
   plain notation. Refusing on reading protects the application too: `setScale` or an addition on `1e300000000`
   allocates what writing it did. A number in a string has at most 4,096 characters, since the JDK converts n digits in
   n² steps and only a number's own lexeme was bounded.

| What | Result |
|---|---|
| Unit tests | `CostSuite` (ten tests) and two in `JsonSuite`, on the JVM and Scala.js rows; each bound is far above what the call takes and far below what it took |
| The programs | 60 scenarios, 1,542 lines, identical on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`, without a changed golden file; the CDI, policy and pilot programs too |
| `forbiddenApiCheck`, `apiCheck` against 1.0.0, `pilotCheck` | PASS; `apiCheck` without a problem in any module |
| `ReadBench`, one run | creating 0.92 times json-mapper 1.2.0's time (holders 1.08), merging 0.67; J5b's three runs gave 0.83 to 0.91 (0.95 to 1.00) and 0.75 to 0.83; allocation unchanged |
