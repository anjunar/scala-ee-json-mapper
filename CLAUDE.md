# Scala EE JSON Mapper — instructions for agents

## What this project is

The JSON layer (`scala-ee-json`) and the JSON mapper of the Scala EE family, successor of `json-mapper` 1.2.0. It binds
classes described by Scala EE Reflection to JSON, reads documents into existing objects held in Scala EE Property's
properties, validates with Scala EE Validation and asks an access-control SPI (the Property Policy) per property. It
runs on the JVM, in a GraalVM native image and on Scala.js.

State (2026-12-08): 1.0.0 is released; `master` is 1.1.0-SNAPSHOT, architecture draft 0.36. The security review of 2026-12-12 (JS-1 to JS-3) is fixed (`docs/v1.1/report.md` section 21): every comparison of a document's own values goes through `ValueIndex` with the call's `Budget` (`internal/Distinct.scala`), never through a hash set of the library or a `ListSet`; new code in `Reader` keeps to that. 1.1 builds the Anjunar Stack plan's A-J1 to A-J6 (`IdeaProjects/ANJUNAR-STACK-PLAN.md`, section 3; the owner's yes of 2026-12-08), each as a local commit on `master`; tell the coordinator after each commit. A-J1 is done (`docs/v1.1/report.md`): reference types for the ORM's `Ref[T]` (`reference(adapter)`, `spi.ReferenceAdapter`, 8.4, XR-O4) and owner pointers for its `@Owner` (`ownerPointer[A]`, 8.5, XR-O6). A-J2 is done (report section 6): the JDK types
`java.math.BigDecimal`/`BigInteger`, `java.net.URI`, `java.util.Locale` (JVM only, `FormsPlatform` in `src/main/scalajvm`
and `scalajs`), `java.util.Optional`, boxed Java values and arrays as forms of the core (6.4); `forbiddenApiCheck` allows
exactly `java.net.URI`'s constructor and `URISyntaxException` (`uriApi` in `build.sbt`). A-J3 is done (report section 7):
`Builder.bind[E](_.name(…).ignore(…))` with `Members[E]`, rules read only in `Bindings.bind` beside the annotations
(`BindingConfig.memberRules`). A-J4 is done (report section 8): `View.mount`/`mountAt` (a mounted view is its paths written out; `View.none` mounted is kept apart in `View.bare`, which `ViewNode` compiles; the 1.0 constructor of `View` stays as a `@publicInBinary` secondary one for inlined `View.apply`), the builder's `view(name, v)` and `defaultView(v)`, the mapper's `views`, `view[E]`, `defaultView[E]`; every call that names no view goes through `Shared.nodeOf`, which takes the default of the root's class; `preload` calls `compileNamed`. A-J5 is done (report section 9): every problem and note has the parameters of 14.2's table (`Form.Refusal` carries code, message and parameters out of the forms; `refuse`/`ignored` in `Reader`, `PatchCheck`); `ProblemMessages` (`english`, `german`), the builder's `messages`, applied only where problems leave the mapper (`PreparedChange`, `Writer.result`, the patch check) through `Problems.in`/`Note.in`; a violation keeps its message. New problem sites need parameters and a German text in `ProblemMessages.german`; the conformance log is ASCII, so German text appears there as `\uXXXX`. A-J6 is done (report section 10, documents only): 16.8 records what other members asked of the mapper and its state (JAX-RS's XR-RS3 part by part, Servlet's XR-S5, UI's XR-UI4 and XR-UI11, scalajs-ui's XR-U4, the ORM's); add a new request there. Draft 0.26 (report section 11), on the owner's delegation: XR-RS3's two remaining parts, `Problems.fromJson`/`Problem.fromJson` (14.3) and `Shared.fits`, which refuses a view of another class in every form that takes a `Type` (`nodeOf`, `nodeOrElse`; 15.1); and the ORM's F-W7-1, a bare string or number at a reference position read as `{"id": …}` (`decodeRef` and `ask` in `Reader`, `PatchCheck.reference`; 8.4). Draft 0.27 (report section 12): the plan's A-J7 for JAX-RS's A-RS11 (the owner's one REST contract), `identityJson` (15.1), an object's identity in the form `{"id": …}` holds it, for a path or query parameter; a trait method with a default body (`None`), overridden in `Impl`, `JsonMapper.leafOf`. JAX-RS's `Change[T]` is its own type; the mapper reviewed its design (16.8, A-RS11 (2)). Draft 0.28 (report section 13): `Tracked.view` and `Tracked.always` (12.2), for JAX-RS to refuse sending changes under another view; the Type form of `track` resolves the view as `patch` does. Draft 0.29 (report section 14), the ORM's WP21: `Builder.version[E](_.member)` (6.8), a version never written from a document; on an existing object a different one is the problem `stale` under every rule (`Reader.version`, before `refusal`; `newFields` skips it; `PatchCheck` accepts it whatever the view); German text in `ProblemMessages`. Draft 0.30 (report section 15), Property's XR-PP-C2 with JAX-RS: the access control's turn before a call, `AccessControl.prepare(root, reach, call: CallKind)` with `prepareAsync` and `preparesAsync` (defaults that do nothing; `def`s, so that CDI's client proxy forwards them), called by the mapper after the arguments are checked (`prepareCall` in `Impl`; never for `permitAll`, not by `track`), the reach kept per type and compiled view (`Shared.reachOf`); `JsonMapper.prepareAsync` and `preparesAsync` for the glue; `PolicyAccess` implements all three. Draft 0.31 (report section 16), Property's XR-PP-C1: the new module `mapper-policy-cdi/` (`scala-ee-json-mapper-policy-cdi`, no release baseline yet, `apiCheck` compares it with itself), `PolicyAccessExtension` with a synthetic request-scoped `AccessControl` bean over the `PolicySession` bean and `PolicyAccess.check` in `AfterDeploymentValidation` at `@Priority(Interceptor.Priority.LibraryAfter)` on the event parameter, after JAX-RS's preload; its scenario `cdi-policy` is in the CDI program, which registers `PolicySession`'s proxy shape. Draft 0.32 (report section 17), JAX-RS's F-ER-1: `covers(tpe, reading, writing)` and its typed form on `JsonMapper` (`ViewNode.covers` on compiled views, `ViewNode.shape` for the trait's default, `Shared.coverOf` keeps the answer per pair of nodes). The stack move's F-C4-3 (report section 18, draft 0.33): `Builder.memberNames` answers before `build()` from a preview `Bindings` of the configuration as it is (key 1 of `built`, made anew when `current(config)` finds a setter replaced a value; `build()` drops it), so `forMapper` with a builder not built yet, or never, names JSON names. The stack move's F-C4-5 and F-C4-7 (report section 19, draft 0.34): under `BindingMode.Annotated` the builder's identity, version and owner-pointer annotation opt members in (`declared` in `Bindings.bind`); `forMapper` no longer installs `NoCascade` (the scenarios' main factory adds it explicitly, `cascading` is plain `forMapper`). The stack move's F-C4-14 (report section 20, draft 0.35): `PolicyAccess` skips a reach that selects nothing (`asks(reach)`) in `prepare`, `prepareAsync`, `found` and the glue's `prepare`; `policy-prepare` shows it with `NoCaller`, a session that fails on every use. 1.1 must stay additive: `apiCheck` with `SCALA_EE_API_BASELINE=1.0.0` at zero problems. Before 1.1, at 1.0: architecture draft 0.19; J7 is done (`docs/j7/report.md`): no migration aid, a pilot on the application's feature "requests" in `pilot/` (`pilotCheck`; old documents from `json-mapper` 1.2.0 via `pilot/old-documents.ps1` in a git-ignored clone), five deviations D1 to D5. 1.0 is prepared as in the siblings: `docs/release.md`, `scripts/publish-central.ps1`, `publishAllLocal` and `publishAllSigned`; the version stays `1.0.0-SNAPSHOT` until the owner's release commit. No owner question is open: on 2026-12-08 he answered the J7 round "alles wie empfohlen": Q-J1 (b), no inverse members; Q-J2, the view is the successor, nothing beside it; Q-J5 no; Q-J7, D1 to D5 accepted, old clients on `Inclusion.NonEmpty`; Q-J6, Q-J9, Q-J10 (the mapper in the joint 1.0, XR-J1 not needed), Q-J12; B-J7 under 1 ms on Node.js; the bundle costs F-J3, F-J5-2, F-J5b-1 accepted. The ORM's XR-O1 (a resolver may suspend between rounds, never in phase 2; 9.4 rule 8) and XR-O3 (`write` reads what the view selects, phase 1 every collection the document names, phase 2 none; 8.1, 9.1, 9.4 rule 11) are met without code changes; the scenario `merge-loading` guards XR-O3, with `Loading` standing in for a holder "not loaded" (Property's XR-O2, open). Keep these rules when changing `Reader` or `Writer`. After 1.0 (21.4): the ORM's XR-O4, the reference SPI for `Ref[T]`, is decided for 1.1 (ORM 14.1 has the request); 1.0 does not get it. So is Q-J1's refinement (b) with (a′): an owned child's `@Owner` member, set by a hook in Property 1.1, which the mapper never reads and writes at most as the owner's identity, never nested (the ORM's XR-O6, ORM 14.1 and 14.3); 1.0 keeps (b). In 1.0 at his word ("Mach es in 1.0", JAX-RS's F-RS7-1): a subtype with type parameters of its own is no candidate of a position of its supertype (6.7, `Form.Obj.candidates`, scenario `generic-subtypes`), so `Seq[DTO]` with `Table[C]` among the subtypes works. J6 is done (`docs/j6/report.md`): `track`, the access field as an opt-in, input through an inlined map, the API frozen with `apiCheck`, the guide `docs/guide.md`. Draft 0.13 decided Scala EE UI's XR-UI11 (`InputRules.unknownType`, 6.7, 9.2). J0, the proof of concept, is done (`docs/j0/report.md`, code in `j0/`,
throwaway, its own build). J1, `scala-ee-json`, J2, the mapper's bindings, views, `write` and schemas, J3, `read`,
`prepare`, `apply`, the resolver's rounds and `Patch`, J4, validation per object (`mapper-validation/`) and the
`java.time` codecs (`mapper-time/`), J5a, the CDI modules (`mapper-cdi/`, `mapper-validation-cdi/`), and J5b, the
Property Policy's bridge (`mapper-policy/`, program `mapper-policy-tests/`) with write-only properties, the turn after
each resolver round and `reach` in the core, are implemented and verified (`docs/j1/report.md` to `docs/j5/report.md`,
`docs/j5b/report.md`); B-J2 is met. Decided by the owner earlier: Q-J8, Q-J13 and Q-J14 and the API freeze, with the access field an opt-in ("alle mit ja beantwortet", 2026-12-07; Q-J13 and Q-J14 read as recommended); Q-J3, the order above; Q-J17, a nested object changes only under a writable holder, and Q-J18, write-only properties are written without comparison, in J5b (11.6); Q-J4, the client uses `JsonMapper.permitAll` and links
no policy, which gets no such mode (11.4); mapper annotations on private members stay unsupported, public members only
(F-J2-4, 6.10); a set has no order, a set holder keeps its order (Q-J15, 9.5); one object per class and identity in a
call, places that contradict each other are `identity-conflict` (Q-J16, 9.4 rule 9); every object a document writes
into or creates is validated by a call of its own, without cascading (Q-J11, 10.1).

Everything starts from `docs/ARCHITECTURE.md`. Cite its sections, records (ADR-Jnn), questions (Q-Jn), assumptions
(A-Jn), risks (R-Jn), budgets (B-Jn), requests (XR-Jn to siblings, RR-Jn to Reflection) and evidence (E-Jn) by id.

## Rules

* `scala-ee-json` depends on the Scala library only. The mapper uses only public API of its siblings; no
  `java.lang.reflect`, no `jakarta.`, no `javax.`, no JPA (4.2). `forbiddenApiCheck` checks the JSON layer and the
  class files of the mapper, `mapper-validation`, `mapper-time`, `mapper-cdi`, `mapper-validation-cdi`, `mapper-policy` and `mapper-policy-cdi`. The core
  never names a type of Validation (4.1): what Validation gives goes through `ObjectValidator`, and the validation
  module adapts it. No CDI module may reach CDI's runtime or `scala-ee-validation-cdi`.
* Every `@reflect` in the core costs bytes in every linked program, the browser's included: measure `fullLinkJS` of the
  conformance program before adding one (`docs/j5/evidence/bundle-sizes.txt`). The mapper bean is `@Singleton` so that
  `JsonMapper` stays undescribed (F-J5-1).
* The bridge and its program build against Scala EE Property's policy 1.0.0-SNAPSHOT (`scala-ee-property-policy`) in
  `~/.ivy2/local`, published from Property's `6307966` with the owner's consent and again from `3df3bb1` (`Policy.resolver`). The bridge names the policy; the core
  never does. Mapper and policy must share one `PropertyResolver` (`PolicyAccess.check`).
* The validation module and the conformance program build against Validation 1.0.0-SNAPSHOT (core and `-property`) in
  `~/.ivy2/local`, published from Validation's master with the owner's consent; refreshing it needs him again. The CDI
  modules build against Scala EE CDI 1.0.0-SNAPSHOT, and the CDI program also against `scala-ee-validation-cdi`
  (published from Validation's `393c8d5` with his consent, 2026-12-06).
* No `lazy val` in library code, the mapper included (the scan forbids `LazyVals`); what is found on first use goes into
  a `ConcurrentHashMap`. The tree is immutable and shared between threads.
* The mapper may reference `com/anjunar/scalaee/property/internal/Context`'s batch entry points only, which the inlined
  `Property.batch` expands to (`allowed` in `build.sbt`); nothing else of Property's `internal`.
* Phase 1 (`Reader`) is the hot path of B-J2: no identity hashing of the objects it creates or reads, no per-object
  maps, constructor arguments by position from the binding's precomputed `ctorParams`. The places of an identity are
  kept by class and identity value (Q-J16), never by object. A call with a validator may index the existing objects it
  validates by identity (10.1); a call without one must not pay for it. Measure with
  `sbt "mapperBench/runMain com.anjunar.scalaee.json.mapper.bench.ReadBench"` after changing it.
* The mapper's models for tests live in `mapper-tests/…/conformance/model/` (described through `reflectionInclude`);
  classes that must fail at startup in `model/bad/`. Run sbt only from PowerShell, never through `powershell.exe` from
  Git Bash (the server socket fails there).
* The same tree gives the same text on every platform; number text goes through `Numbers`, never `Double.toString`.
* The CDI program (`mapper-cdi-tests/`, `cdiConformanceCheck`) runs deployments in CDI's test kit; its classes are all
  described (default scope), as CDI's suites are.
* Conformance programs are `main` programs whose logs, ASCII only, are compared with golden files on HotSpot, in a native
  image and on Node.js (fastLinkJS, fullLinkJS). `SCALA_EE_UPDATE_GOLDEN=1` writes missing golden files; review them by
  hand. The sbt server reads environment variables when it starts: `sbt shutdown` first.
* J7's pilot (`pilot/`, `pilotCheck`) is evidence, not product: not aggregated, not published. Its old documents come
  from a git-ignored clone of the application (`pilot/anjunar-stack`, `pilot/old-documents.ps1`); the application's
  own repository is only read. Every difference from an old document is a listed deviation (`Deviations`) or `FAIL`.
* The public API is frozen (J6): run `apiCheck` after changing a public signature; `api-check/exclusions.txt` says what
  is not API. `SCALA_EE_API_BASELINE` names the release to compare with once 1.0 exists; its JARs are compared without Reflection's generated `$$Reflection` classes, whose TASTy they lack (`ApiCheck.withoutGenerated`; MiMa stops otherwise).
* Documents and code are in English. The owner writes German; answer him in German.

## Neighbouring repositories (read-only)

All in `C:\Users\Patrick\IdeaProjects`: `scala-ee-reflection`, `scala-ee-property`, `scala-ee-validation`,
`scala-ee-cdi`, `scala-ee-orm`, `json-mapper`, `anjunar`, `scalajs-ui`. Never change their files, branches, worktrees or
target directories (so no sbt `ProjectRef` into them); consume their artifacts from `~/.ivy2/local`. Copying source into
this repository is fine. Publishing to `~/.ivy2/local` needs the owner.

## Toolchain (Windows 11)

GraalVM 25.3.4.1 (JDK 25), Scala 3.9.0 and 3.10.1, sbt 2.1.2, Node.js 26.4.0. Run sbt from PowerShell
(`sbt "a; b"`); `.jvmopts` gives the server 4 GB and a 4 MB stack. `native-image` is found through `java.home`.

## Repository and commits

A local git repository since 2026-12-06 (branch `master`, first commit `e7b2ada` with J1, then a commit per phase; at
the owner's request), no remote.
Commit only when the owner asks; never push, tag or add a remote without his word. Nothing is published before the family's joint release; the owner signs and uploads.
