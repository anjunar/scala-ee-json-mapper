# 1.1 — references and owner pointers: report

| | |
|---|---|
| Work | The ORM's XR-O4 (the reference SPI for its `Ref[T]`) and XR-O6 (its `@Owner` members), decided by the owner for the mapper's 1.1 (docs/ARCHITECTURE.md 21.4); the Anjunar Stack plan's A-J1 (`IdeaProjects/ANJUNAR-STACK-PLAN.md`, section 3), which the owner approved on 2026-12-08 |
| Started | 2026-12-08, at the owner's "Dann mal v1.1", on `master` (1.1.0-SNAPSHOT) after 1.0.0 was tagged |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, published to `~/.ivy2/local` as 1.1.0-SNAPSHOT, not pushed |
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
