# Scala EE JSON Mapper — Architecture Document

| | |
|---|---|
| Status | Draft 0.36: what a document may cost (5.1, 6.4, 9.4, 9.5, 14.2, E-J30), after the family's security review of 2026-12-12 (its JS-1, JS-2 and JS-3): names of one hash code, plain sets and maps, the places of one identity and a decimal's exponent no longer let a small document keep a server busy or fill its memory; the new problem `hash-collisions`; also for 1.0.1. Draft 0.35: a reach without a property is not taken to the policy session (11.6 point 9, E-J29), found by the Anjunar Stack's move (its F-C4-14): the bridge's `prepare`, `prepareAsync` and `found` skip a reach that selects nothing, a string's, a JSON tree's or a codec value's, which the session would walk without loading, so that such an answer, a 404's problem, needs no caller; additive. Draft 0.34: two findings of the Anjunar Stack's move. Its F-C4-5 (6.2, E-J27): under `BindingMode.Annotated` the builder's identity, version and owner pointers opt their members in, as `@JsonId` does, so that the ORM's `Entity.id` and `Root.version` are bound. Its F-C4-7 (10.3, 15.2, E-J28): `forMapper` no longer installs `NoCascade`, so that its factory also serves calls outside the mapper; the mapper's results are unchanged. Both change behaviour without a change of signature. Draft 0.33: the builder's JSON names before `build()` (10.4, 15.2, E-J26), found by the Anjunar Stack's move (its F-C4-3): `memberNames`, and with it Validation's `propertyNames` and `forMapper`, answer from the builder's configuration as it is until a mapper is built, also for a builder that is never built, where 1.0 answered with the members' own names; additive. Draft 0.32: whether one view covers another, `covers(tpe, reading, writing)` (7.3, 15.1, E-J25), asked by Scala EE JAX-RS after the owner decided its F-ER-1 on 2026-12-08: a client refuses to save an object under a view wider than the one it read it with; additive. Draft 0.31: the Property Policy as the mapper bean's access control under CDI (11.6 point 10, 16.3, E-J24), asked by Scala EE Property for its CDI module (XR-PP-C1): the new module `scala-ee-json-mapper-policy-cdi` adds a request-scoped `AccessControl` bean over the request's `PolicySession` bean and runs `PolicyAccess.check` when the deployment is validated, after the observers that preload views; additive. Draft 0.30: the access control's turn before a call (11.1, 11.6 point 9, 15.1, E-J23), asked by Scala EE Property for its CDI module (XR-PP-C2) and shaped with Scala EE JAX-RS: the mapper hands `AccessControl.prepare` the root, the reach and the kind of each call before its first decision, and `JsonMapper.prepareAsync` gives the glue what to await where loaders answer through a `Future`, so that no application prepares the Property Policy's facts itself; additive. Draft 0.29: a version, `Builder.version` (6.8, 9.2, 14.2, E-J22), asked by the ORM after its WP21: a document never writes it, and a stale one is the problem `stale` under every rule, so that every `prepare` refuses a client's stale document; additive. Draft 0.28: `Tracked.view` and `Tracked.always` (12.2, E-J21), asked by Scala EE JAX-RS after the mapper reviewed its `Change[T]` (16.8, A-RS11 (2) and (3)): a client refuses to send a tracked model's changes where the server prepares them under another view; additive. Draft 0.27: the plan's A-J7 for Scala EE JAX-RS's A-RS11, the owner's one REST contract of 2026-12-08: `identityJson` gives an object's identity as a document writes it, for a path or query parameter that names an object (15.1, 16.8, E-J20); additive. Draft 0.26: two parts of Scala EE JAX-RS's XR-RS3 built for 1.1 on the owner's delegation of 2026-12-08 (16.8): `Problems.fromJson` and `Problem.fromJson` read the JSON form of 14.3 back, and a form that takes a `Type` refuses a view of another class (15.1); and the ORM's F-W7-1: a bare identity where a reference is read (8.4); E-J19, additive. Draft 0.25: the plan's A-J6, documents only. The requests other members made of the mapper are recorded in a new 16.8 (the Anjunar Stack audit's F-AS1): Scala EE JAX-RS's XR-RS3 part by part, Servlet's XR-S5, Scala EE UI's XR-UI4 and XR-UI11, scalajs-ui's XR-U4 and the ORM's four. 16.5 is revised, since the glue is Scala EE JAX-RS's module (its Q-RS3). The stale texts the audit's F-AS11 names are corrected: the summary, 2.5 with the family's state in 1.1, the ORM as one design in 16.4, 16.6 and R-J2, the documents this one builds on. Draft 0.24: the plan's A-J5 is built on `master`: every problem and note carries the parameters its message is made of, and a builder's `messages(ProblemMessages.german)` gives the mapper's messages in German, or an application's own; `Problem.in`, `Problems.in` and `Note.in` translate afterwards, and a violation keeps Validation's message (14.1, 14.2, 15.2, E-J18); additive. Draft 0.23: the plan's A-J4 is built on `master`: views by name on the builder (`view(name, v)`, `mapper.view[E](name)`), a default view per class for the calls that name none (`defaultView`), and a view mounted below a position (`mount`), the entity graph's subgraph by value (7.2 rule 10, 7.3, 7.4, E-J17); additive. `at` on a path that ends at a collection's elements now gives a view of the element class, which 1.0 got wrong (7.2 rule 10). Draft 0.22: the plan's A-J3 is built on `master`: what `@JsonProperty` and `@JsonIgnore` say can be said on the builder, per member, for classes one cannot annotate, `bind[E](_.name(_.href, "url").ignore(_.internal))`, along the class hierarchy (6.9, 15.2, E-J16); additive. Draft 0.21: the Anjunar Stack plan's A-J2 is built on `master`: the JDK types its models bind are forms of the core, `java.math.BigDecimal` and `BigInteger`, `java.net.URI`, `java.util.Locale` on the JVM, `java.util.Optional`, boxed Java values and arrays other than bytes (6.4, E-J15); additive. Draft 0.20: the first part of 1.1 is built on `master` (1.1.0-SNAPSHOT), the ORM's two requests, which the Anjunar Stack's plan names A-J1 (the owner's yes of 2026-12-08): reference types for its `Ref[T]` through a `ReferenceAdapter` on the builder (XR-O4, 8.4), and owner pointers for its `@Owner` members through `ownerPointer[A]` (XR-O6, 8.5). Both are additive, `apiCheck` against 1.0.0 finds no problem, and the scenarios `references` and `owner-pointers` give the same log on every target (E-J14). Two differences from XR-O4 are for the ORM to take over: a resolver accepts an identity without loading as `Existing(Ref(id))`, so the adapter has no `unresolved`, and a reference is written as `{"id": …}`, not as the id string of the ORM's 1.0 codec (16.4). The plan's A-J2 to A-J6 follow on `master` (21.4). Draft 0.19: Scala EE JAX-RS's pilot found that the application's service root, `Seq[DTO]`, cannot be written, since `DTO` has generic subtypes (its F-RS7-1); the owner wants the fix in 1.0 (2026-12-08, "Mach es in 1.0"). A subtype with type parameters of its own is no candidate of a position of its supertype, and a value of it there is refused with its reason (6.7, E-J13); an internal change, no change of the API. Draft 0.18: the owner decided bidirectional relations for 1.1 (2026-12-08, the ORM's Q-O15): an owned child names its owner in an `@Owner` member, which the ORM sets through a hook in Property 1.1 (its XR-O5). Its XR-O6 (ORM 14.1, 14.3) asks the mapper's 1.1 never to read or merge that member and to write it as nothing, or as the owner's identity where a view selects it, never as a nested object, so that it makes no cycle (8.5). This refines Q-J1: (b) holds for 1.0, (b) with (a′) comes in 1.1 (20.3.1, 21.4); nothing of 1.0 changes. Draft 0.17: the ORM's XR-O4, the reference SPI for its `Ref[T]`, is decided by the owner for the mapper's 1.1 (2026-12-08, "Nach 1.0, im Mapper 1.1"); 16.4 records the request, 21.4 is the plan after 1.0, and nothing of 1.0 changes. Draft 0.16: the owner answered the J7 round on 2026-12-08 ("alles wie empfohlen"), every question as recommended, and with it every question of this document is decided. No inverse members (Q-J1 (b)); the view is the entity graph's successor, with no second declaration beside it, since the ORM loads on access (Q-J2, ADR-J06 accepted); no aid for Hibernate entities (Q-J5); the wire format kept and the deviations D1 to D5 accepted, today's clients on `Inclusion.NonEmpty` (Q-J7); into objects only (Q-J6); the mapper's own annotations (Q-J9); the mapper is part of the family's joint 1.0 and XR-J1 is not needed (Q-J10); `scala-ee-json` is offered to the ORM (Q-J12); B-J7 is under 1 ms on Node.js; the bundle costs F-J3, F-J5-2 and F-J5b-1 are accepted. The ORM's two requests are met without a change to the mapper's code: a resolver may suspend between rounds, never in phase 2, so R-J13 does not occur and A-J10 is not needed for 1.0 (XR-O1, 9.4); `write` reads what the view selects, phase 1 reads every collection the document names and phase 2 none it did not, and a resolver round may give an object whose collections are not loaded (XR-O3, 8.1, 9.1, 9.4), shown by the conformance program's `merge-loading` on every target (E-J12). Draft 0.15: phase J7 is done and 1.0 is prepared. The pilot ports the application's feature "requests" to Scala EE Property, a view, the Property Policy and the mapper and compares twelve documents with those of `json-mapper` 1.2.0 on the application's own classes: every difference is one of five deviations, D1 to D5, which Q-J7 is asked to accept, and the log is the same on HotSpot and on Node.js (16.7, 21.2; `docs/j7/report.md`, E-J11). No migration aid is built, as Q-J5 recommends, and the published modules are unchanged. On 2026-12-08 the owner was asked Q-J1, Q-J2, Q-J5, Q-J7, B-J7, the bundle costs and the ORM's requests XR-O1 and XR-O3 together, each with a recommendation; they stay open until he answers, and the pilot follows the recommendations. `docs/release.md` describes the release, which is his. Draft 0.14: phase J6 is done. The owner answered every open question of the J5b round on 2026-12-07 ("alle mit ja beantwortet"): change tracking, the prepared change, `Patch` and schema export are in 1.0 (Q-J8), the access field ships as an opt-in, and the API is frozen and guarded by `apiCheck`. Q-J13 and Q-J14 are decided as this document recommended, by that blanket yes. `track`, the access field and input through an inlined map are built and verified on every target (12, 13.3, 6.9; `docs/j6/report.md`, E-J10); B-J4 is measured against `scalajs-ui-json` and B-J7 on a form model; the guide is `docs/guide.md`. Draft 0.13: the owner decided Scala EE UI's request XR-UI11 on 2026-12-07 ("ja mach das so =)"): an input rule, `InputRules.unknownType`, reads an object with an unknown or missing type key as a concrete declared class, noted, for a client that reads a projection of a server's hierarchy; both presets still refuse (6.7, 9.2, 16.6; built and verified with `MapperSuite` and the conformance program on every target). Draft 0.12: phase J5b is done, and with it J5: the bridge `scala-ee-json-mapper-policy` runs the Property Policy as built behind the SPI of 11.1, which gained one method with a default, `found`; the core writes a property that may be written and not read (Q-J18), gives the access control a turn after each round of the resolver and describes what a call reaches (11.6, points 1 to 3). Its conformance program, with the application's rule classes asked through the mapper, gives the same log on every target (`docs/j5b/report.md`, E-J9); A-J11 is verified, R-J1 retired. 4.1, 9.2, 9.4, 11, 18.2, 20.1 to 20.4 and 21.2 are revised. Draft 0.11: the owner decided Q-J17 and Q-J18 on 2026-12-06 ("Alles ja so..."), as recommended: a nested object changes only under a holder that may be written, as built; a property that may be written and not read is written without a comparison, for properties that hold no objects, in J5b (11.1, 11.6). 11.1, 11.6 and 20.3.4 are revised. Draft 0.10: section 11 is revised against the Property Policy's architecture, draft 0.4, after its independent review (`scala-ee-property/docs/policy/ARCHITECTURE.md`, cited "PP"): the policy is closed by default (PP Q-PP2, decided), 11.3's thirteen points are answered on paper, and the mapper answers the eight points the policy asks of it in a new 11.6 (PP XR-PP1). The review found that 11.1 contradicted the build: a holder that may not be written blocks every change below it, as in the old mapper; 11.1 is corrected and Q-J17 asks whether that stays. Q-J18 asks whether the mapper writes a property that may be written and not read. 11, 13.3, 20.3.4, 20.4 and 21.2 are revised; nothing is built. Draft 0.9: the owner decided Q-J4 on 2026-12-06 ("Wir brauchen noch einen Modus in dem alles erlaubt ist damit wir im client auch den mapper nutzen können, dort brauchen wir aber keine policy"): the client uses the mapper with everything allowed, `JsonMapper.permitAll`, and without a policy; nothing of the policy or its bridge is linked into a client. The mode is the mapper's, built in J2; the Property Policy's architecture, written the same day, gives the policy none (11.4). 2.7, 11.4, 20.3.4 and 20.4 are revised. Draft 0.8: the first half of phase J5 is done: the CDI modules `scala-ee-json-mapper-cdi` and `scala-ee-json-mapper-validation-cdi` make the mapper a bean built from beans, `@Singleton` so that no program pays for a descriptor of `JsonMapper`, give Validation's factory the JSON names and the mapper the validator, and are verified with request-scoped access control and resolver behind client proxies on all targets (`docs/j5/report.md`, E-J8; A-J9 verified). The owner decided Q-J3 on 2026-12-06 ("Ja, genauso machen, ohne alternative"): in turn, the CDI modules now, then the Property Policy's architecture on paper, then the policy, then the bridge (ADR-J07 accepted). The owner's decision of the same day widens what the policy must bring by per-user visibility as data, `ManagedProperty` of the application (11.3, XR-J5). 1, 4.1, 11.3, 11.5, 15.3, 16.2, 16.3, 19, 20.1 to 20.4 and 21.2 are revised. Draft 0.7: phase J4 is done: validation per written object, JSON names in violation paths, constraints in schemas and the codecs of `java.time` are implemented and verified on all targets (`docs/j4/report.md`, E-J7). The owner decided Q-J11 on 2026-12-06 ("@Valid brauchen wir ja nicht, weil der Mapper ja eh den kompletten baum durchgeht"): every object a document writes into or creates is validated by a call of its own, without cascading (10.1, ADR-J08 accepted). 1, 2.7, 6.4, 10, 13.1, 14.1, 14.3, 15.1 to 15.3, 16.2, 17, 19, 20.1, 20.3.4, 20.4 and 21.2 are revised. Draft 0.6: the owner decided Q-J15 and Q-J16 on 2026-12-06. A set has no order: a document that only reorders a set holder changes nothing, as built (9.5). One call has one object per class and identity: the places of an identity agree or the document has the problem `identity-conflict`, and a later place gives what an earlier one lacks; implemented and verified on all targets (9.4, rule 9; `docs/j3/report.md`, F-J3-3, decision 13). 9.4, 9.5, 14.1, 14.2, 18.2, 20.3.4 and 21.2 are revised. Draft 0.5: phase J3 is done: `read`, `prepare` and `apply`, the resolver's rounds, collections, the input rules, problems and `Patch` are implemented and verified on all targets, with the pilot's scenarios, the old mapper's tests and random graphs (`docs/j3/report.md`, E-J6), and B-J2 is met; 5.1, 6.4, 6.8, 6.10, 7.2, 9.2 to 9.8, 14.1, 14.2, 14.4, 15.1, 15.2, 18.2 and 20.2 are revised in details, and two questions are new (Q-J15, Q-J16). The owner decided F-J2-4 of the J2 report: mapper annotations on private members stay unsupported (6.10). Draft 0.4: phase J2 is done: bindings, views, `write` and schemas without constraints are implemented and verified on all targets (`docs/j2/report.md`, E-J5); 6.9, 6.10, 7.2, 13.1, 15.1, 15.2 and 18.1 are revised in details. Draft 0.3: phase J1 is done: `scala-ee-json` is implemented and verified on all targets (`docs/j1/report.md`, E-J4), which settles the shapes of 5.1 and revises 5.1 to 5.4 in details. Draft 0.2: draft 0.1 revised with the results of the proof of concept J0 (21.1), which the owner started on 2026-12-06; its report is `docs/j0/report.md` (E-J3). J0 is throwaway code; the mapper itself is not implemented yet, and nothing in this document is decided by the owner beyond his request (marked **[R]**) and what the sibling documents have already fixed (marked **[D]** with the citation). Everything this document adds is a proposal **[P]** until the owner accepts it. Three decisions that shape the design are the owner's and open: bidirectional relations (Q-J1), the successor of the entity graph (Q-J2) and the order of work with the Property Policy (Q-J3). The document does not settle them: each is written as a question with its options, a recommendation and what depends on it (20.3), and the sections that depend on one say so. Draft 0.1 ran no experiment of its own and rested on readings of source, on the survey of 2026-12-05 (`docs/MATERIAL.md`, E-J1), on text counts (E-J2) and on the siblings' evidence, cited by their ids. Draft 0.2 adds J0's measurements: seven of the nine assumptions that name J0 are verified, A-J6 is refuted and A-J11 partly verified (20.2), and J0's findings F-J1 to F-J14 changed the sections listed in Appendix C. |
| Project | Scala EE JSON Mapper, a member of the Scala EE family; directory and build name `scala-ee-json-mapper`, organisation `com.anjunar`; root packages `com.anjunar.scalaee.json` (the JSON layer) and `com.anjunar.scalaee.json.mapper` (the mapper), artifacts `scala-ee-json` and `scala-ee-json-mapper-*` (Q-J13, decided 2026-12-07) |
| Date | 2026-12-08 |
| Responds to | The owner's request of 2026-12-05 (cited as "request"): *"So wir brauchen als nächstes den scala-ee-json-mapper. Wir haben extra für SQL und die Property Policy scala-ee-property erweitert. Also über die Properties soll die Property Policy laufen. Bis jetzt […] haben wir ein extra Meta-Model in anjunar Stack und wir haben den Hibernate Entity Graph, der den json-mapper steuert. […] Was wir im neuen scala-ee-json-mapper nicht mehr brauchen ist die JPA Abhängigkeit zum setzen von Bidirektionalen Relationen im Entity Graph. Das wird das Property Framework übernehmen die Arbeit. […] Den Konzeptionell brauchen wir genau so etwas nochmal. Das ganze soll natürlich einmal im Backend laufen, da brauchen wir die Policy und einmal im Frontend laufen, da brauchen wir die Policy nicht (bin mir aber nicht sicher). Der Mapper macht auch die Validierung mit scala-ee-validation dann. Wenn noch etwas fehlt müssen wir das Validation Framework erweitern, wie auch alle anderen Frameworks, falls was hochkommen sollte."* |
| Builds on | Scala EE Property, draft 0.19 ("Prop.", cited by section; above all 12.4, 13 and 23); Scala EE Validation, draft 0.15 ("Val."; 6.1, 7.2, 7.3, 9.5) and its core's source; Scala EE Reflection 1.0, revision 15 ("Refl.") and its `api` sources; Scala EE CDI, draft 0.37 ("CDI"); the Property Policy, `scala-ee-property/docs/policy/ARCHITECTURE.md` ("PP"), and its build up to `3df3bb1`; the ORM drafts, both undecided: draft 0.2 of 2026-12-03 ("ORM") and draft 0.1 ("ORM 0.1"). The systems it replaces, read on 2026-12-05: `json-mapper` 1.2.0 (`cb3382d`, "the old mapper"), its use in `anjunar-stack` (`38b80ce8`, "the application") and the frontend mapper `scalajs-ui-json` of `scalajs-ui` 1.1.7 (`bd67654`). In 1.1 (2026-12-08) the mapper builds against Reflection 1.0.1, Property 1.0.0 with its policy, Validation 1.0.0 and CDI 1.0.0; the family's documents stand at Property's draft 0.25, the policy's 0.8, Validation's 0.21, CDI's 0.41, the ORM's 0.36 (one design since, 2.5), Scala EE Servlet's 0.17, Scala EE JAX-RS's 0.14 ("JAX-RS") and Scala EE UI's 0.12 ("UI"). A citation names a section of the draft named first unless it says otherwise |
| Scope | The JSON layer, the binding of classes to JSON, views, serialisation, deserialisation into existing objects, validation, access control, change tracking for clients, schema export, the error model, the modules and the public API, the integration with Property, Validation, Reflection, CDI, the Property Policy and the ORM, the platforms, the decisions, risks and questions, and the roadmap |
| Not in scope | An implementation; the Property Policy, the ORM and the REST and MCP glue of the application themselves (only where they meet the mapper); the migration of `scalajs-ui` to Scala EE Property |

## How to read this document

Every non-trivial statement carries one of these markers, as in the Reflection, CDI, Property and Validation documents. Section 20 collects the risks, assumptions and questions.

| Marker | Meaning |
|---|---|
| **[R]** | Requirement: the owner's request, or a rule of the family. |
| **[D]** | Decided elsewhere: a decision recorded in a sibling document, cited. This document decides nothing itself. |
| **[P]** | Proposal of this document. It becomes a decision when the owner accepts it; the larger ones have a decision record (ADR-J*nn*, section 19), all in the state *Proposed*. Later sections build on proposals as working assumptions. |
| **[V]** | Verified. Either this project's evidence (Appendix A: `E-J1` is the survey of `docs/MATERIAL.md`, `E-J2` the text counts in `docs/evidence/E-J2-usage-counts.txt`, `E-J3` the proof of concept J0 in `docs/j0/report.md` and `docs/j0/evidence/`, whose findings are cited as F-J*n*), or a sibling's evidence, cited by its id (`E-P…` Property, `E-V…` Validation, `E-O…` ORM). |
| **(src)** | Read in source code on 2026-12-05 or 2026-12-06; **(doc)** read in a sibling document. A reading is not an experiment. |
| **[A]** | Assumption: designed for, not yet verified. Each names the phase that verifies it (20.2). |
| **[Q-Jn]** | Question for the owner, with options and a recommendation (20.3). |
| **[E]** | Experimental: may ship behind an explicit opt-in, may be removed. |
| **[U]** | Explicitly unsupported in 1.0. |

Identifiers carry the letter J for this project: ADR-J*nn*, Q-J*n*, A-J*n*, R-J*n* (risks), E-J*n* (evidence), B-J*n* (budgets), XR-J*n* (requirements on the sibling projects), RR-J*n* (requirements on Reflection). `G1` to `G12` are the gaps of the survey (`docs/MATERIAL.md`, section 5); section 2.6 says where each went.

**Names used throughout.** Quotations from the request are given in translation; the original is in the header. A *document* is a JSON value that is read or written. A *model* is an object of a class that Scala EE Reflection describes. A *logical property* is what the Property Framework's resolution engine makes of a member (Prop. 12.4): a holder `val name = Property("")` is the logical property `name` of type `String`; a plain `var` is a logical property too. A *binding* is what the mapper derives from a class: which logical properties are part of documents, under which names and in which JSON form. A *view* selects properties of a graph for one use. *Access control* answers whether the current caller may read or write a property; the *Property Policy* is the future module that implements it (Prop. 23.5). An *identified* class has an identity property (an `id`); an *embedded* one has none. Reflection's member descriptor `com.anjunar.scalaee.reflection.Property[T, V]` is written `MemberProperty` wherever the Property Framework's `Property[T]` could be meant (Prop. 12.6).

## Contents

1. [Executive summary](#1-executive-summary)
2. [Starting point](#2-starting-point)
3. [Goals and non-goals](#3-goals-and-non-goals)
4. [Module architecture](#4-module-architecture)
5. [The JSON layer](#5-the-json-layer)
6. [Binding](#6-binding)
7. [Views](#7-views)
8. [Serialisation](#8-serialisation)
9. [Deserialisation](#9-deserialisation)
10. [Validation](#10-validation)
11. [Access control](#11-access-control)
12. [Change tracking for clients](#12-change-tracking-for-clients)
13. [Schema export and the client's meta-model](#13-schema-export-and-the-clients-meta-model)
14. [Errors and results](#14-errors-and-results)
15. [Public API](#15-public-api)
16. [Integration](#16-integration)
17. [Platforms](#17-platforms)
18. [Performance and budgets](#18-performance-and-budgets)
19. [Decision records](#19-decision-records)
20. [Risks, assumptions and open questions](#20-risks-assumptions-and-open-questions)
21. [Roadmap and acceptance criteria](#21-roadmap-and-acceptance-criteria)

Appendices: [A — Evidence](#appendix-a--evidence), [B — Sources](#appendix-b--sources), [C — Change log](#appendix-c--change-log)

---

## 1. Executive summary

Scala EE JSON Mapper is the successor of `json-mapper` 1.2.0. The owner asked for the same thing again, conceptually **[R]**: a mapper that writes object graphs as JSON and merges JSON into existing objects, keeping their identity, in two phases, with all errors collected. What changes is what it stands on:

| The old mapper | The new mapper |
|---|---|
| Binds through `scala-universe` (run-time reflection, `setAccessible`) and `scala-reflect`; JVM only | Binds through Scala EE Reflection and the Property Framework's resolution engine; the JVM, a native image and Scala.js from one source **[R]** |
| Members opt in with `@JsonbProperty`; a schema class per entity restates them (139 companions) | The class is the schema: its public logical properties are bound; nothing is restated **[P]** (6.2) |
| A rule class per schema property decides visibility and writability | The Property Policy decides, asked through an SPI of the mapper **[R]** (11) |
| A JPA entity graph says which properties and how deep (230 uses on REST methods) | A view: a set of canonical property paths (7); the ORM loads on access, so nothing else is declared beside it **[D]** (Q-J2) |
| Sets the other side of JPA relations itself (`mappedBy`) | No relation code and no JPA **[R]**; who keeps both sides of a relation consistent, if anyone, is the owner's decision (Q-J1) |
| `validateValue` per property, no cross-property rules | Scala EE Validation's `validateChanges`: the objects as they would be after the write **[R]** **[D]** (Val. 9.5), for every object the document writes into **[P]** (10) |
| Setters fire for unchanged values; collections are cleared and refilled | Phase 2 is one `Property.batch`; equal values change nothing; collections are reconciled and written by one `setAll` **[D]** (Prop. 13.3, 13.5) |
| A second mapper in the frontend (`scalajs-ui-json`, 1,464 lines) with other rules | The same mapper in the browser, without the policy **[R]** (12, 17) |

**What the foundations already fix.** The mapper's side of two contracts is written down in the sibling documents, and this document starts from them instead of restating them:

* Property 13 **[D]**: two phases with one batch around the second; the mapper writes *into* holders and never replaces, unbinds or downcasts one; collections are matched by the mapper's policy and written by one `setAll`; nested objects are merged or replaced. The table of 13.4 (missing, read-only, bound, `null`, wrong type, non-public) is left to the mapper as recommended defaults; section 9.2 adopts it.
* Property 23.5 and 23.7: the Property Policy is a module of its own above the engine **[D]** (Q-P52). As proposed there **(doc)**, it keys its rules by one-step paths per type, and the mapper walks models, asks the policy with the type it is at, and reports error positions as a canonical path plus indices.
* Validation 9.5 **[D]**: the mapper depends on Validation's core, calls `validateChanges` in phase 1, supplies JSON names for violation paths and owns the JSON Schema mapping.

Both contracts were prototyped on the real engine: a two-phase JSON merge with id matching, a lenient and a strict policy and nine collected errors **[V]** (E-P39, E-P40), and a policy over canonical paths with inherited rules, a recursive reference and an owner rule **[V]** (E-P64). The JSON pilot led to one change in the core, the minimal diff of `setAll` (Q-P41), which is built; the policy pilot needed none **(doc)**.

**What this document proposes [P].**

1. **A JSON layer of its own** (`scala-ee-json`): an immutable tree, a reader and a writer, with no dependency, the same on every platform, numbers kept as written. On Scala.js a seam leads to `JSON.parse` (5).
2. **Bindings derived from the class** (6): every public logical property that is state (a holder, a `val`, a `var`) is bound; computed plain members opt in; a handful of Scala annotations name, exclude and mark. Subtypes come from Reflection's registry (sealed children, `subtypesOf`), with the key `@type`. Objects are created through Reflection's constructor dispatcher, with defaults; immutable values are rebuilt, mutable models are merged.
3. **Views** (7): a view is a set of canonical paths, compiled once into a tree that the mapper walks beside the data. It selects; it never permits.
4. **Deserialisation in two phases with a prepared change** (9): phase 1 decodes, resolves identities, creates new objects, plans writes and validates, and changes no existing object; phase 2 writes the plan in one batch. `PreparedChange[T]` is phase 1's result as a value, applied at most once, as today.
5. **One resolver for every identity the document names** (9.4): the successor of `EntityLoader`, asked in bulk, deciding per identity whether it is an existing object, a new one or refused. It is the application's authorisation boundary, as today.
6. **Validation of every object the document writes into** (10): a changed object by its changes, a created object whole, each without cascading. This covers what the old mapper covered and adds cross-property constraints. Validation's public API already allows the calls without cascading (J0); the approach revises the wording of Val. 9.5, and the owner accepted it (Q-J11, decided 2026-12-06; built in J4). It lives in a module of its own, so that a browser without constraints carries no Validation (4.1).
7. **Access control as an SPI** (11) with a permit-all implementation. The Property Policy implements it through a bridge module; the browser runs without it.
8. **Change tracking by a baseline document** (12): the frontend mapper's "send what changed" worked on the old properties' dirty flag, which Scala EE Property does not have **[D]** (Prop. 6.7, Q-P18). The mapper compares a model with the document it was last read from or written to.
9. **An immutable, shareable mapper** (15): built once; what belongs to a request (the caller, the resolver) comes through CDI or a cheap derived mapper.

**What was missing in the family** when this design began (2.5, 20.4): the Property Policy beyond its pilot, a relation's other side in Property, a validation of one object without cascading, and one ORM instead of two undecided drafts. None of these blocked the mapper's phases. Since then (2.5): the policy is built and the mapper's bridge runs it (11); the mapper reads no inverse member, and writes an owned child's `@Owner` member at most as the owner's identity (Q-J1, 8.5); a validator that does not cascade is built with a `TraversalPolicy` (10.3); the ORM is one design, whose `Ref[T]` the mapper's 1.1 serves (8.4, 16.4).

**The three decisions that were the owner's** (20.3), all three decided. The document described the mapper so that it worked under every answer, and marked what an answer changed:

| | Question | Decision | Mainly affects |
|---|---|---|---|
| Q-J1 | Who keeps both sides of a bidirectional relation consistent, now that the mapper does not? | **[D]** 2026-12-08, as recommended: (b), no inverse members, as the ORM's rule 3; a child's way to its owner is a query. Refined the same day for 1.1: (b) with (a′), an `@Owner` member in the child, which the mapper never reads and writes at most as an identity (XR-O6, 21.4) | Property, the ORM's model, 8.5, 9.6, the migration of 44 `mappedBy` relations |
| Q-J2 | What replaces the entity graph, which today steers both loading and JSON? | **[D]** 2026-12-08, as recommended: the view. The ORM withdrew its fetch plans and loads on access, so what a view selects is also what `write` loads (8.1); there is no second declaration | 7, 16.4, 230 `@EntityGraph` uses |
| Q-J3 | Is the Property Policy designed and built first, together with the mapper, or in parallel? | **[D]** 2026-12-06, in turn: the mapper fixes only the SPI it asks (11); after the CDI modules (J5a) the policy's architecture is written, on paper, then the policy is built, then the bridge (J5b); the API freeze waits for the bridge | 11, 13.3, 21, the backend's go-live |

**What J0 showed** (21.1, E-J3). The proof of concept met its four exit criteria: 18 scenarios give byte-identical logs on HotSpot, in a native image without metadata files and on Node.js; validation per object reports what one call on the root misses; the pilot policy's owner rule passes through the access SPI; and `write` of a page of 50 posts takes 0.6 times the old mapper's time. It refuted one assumption: a browser keeps Validation's validators once the mapper reads annotations (A-J6, 4.1). Its other findings change the number formatter (17), the seam's recommendation (5.4), the access SPI for new objects (11.1), the rules for created objects and equal values (9.2, 9.3), identity in hierarchies (6.8) and the tracking difference (12.3).

**The largest risks** (20.1): the policy and the ORM do not exist, so two of the mapper's four integration surfaces are designed against drafts and a pilot (R-J1, R-J2); opt-out binding exposes members when a mapper runs without access control (R-J6); and a prepared change can go stale between its two phases (R-J4).

---

## 2. Starting point

The survey of 2026-12-05 is in `docs/MATERIAL.md` (E-J1). This section keeps what the design needs from it.

### 2.1 The old mapper

`json-mapper` 1.2.0 **(src)**: Scala 3.3, JVM only, 3,922 lines in two modules **[V]** (E-J2). `json-mapper-core` knows no persistence; `json-mapper` adds JPA and Hibernate. It has its own JSON tree, parser and generator.

* **API.** `JsonMapper(validator, loader, inject)`, built per request, with `serialize(instance, resolvedClass, graph, projection)`, `deserialize(json, instance, resolvedClass, graph)`, `prepare(json, entity, resolvedClass, graph): PreparedChange[T]` and `JsonMapper.schema(...)`. A `MappingRun` holds the state of one call.
* **Four layers decide per property what is read and written:**

  | Layer | What it is |
  |---|---|
  | Membership | Members annotated `@JsonbProperty` |
  | Schema | A companion `SchemaProvider[S]` names a `BeanSchema[T]` or `EntitySchema[T]`; only properties registered there are mapped |
  | Rule | Per schema property a `VisibilityRule[E]` class with `isVisible(instance, property)` and `isWriteable(instance, property)`; the default is visible and not writable; instances come from an injector per run |
  | Entity graph | A JPA `EntityGraph` limits the properties of entity types, recursively through subgraphs. An attribute node without a subgraph does not filter below it. `@JsonbGraphProperty(transitive = true)` and `links` bypass the graph. On input the graph limits only stored entities (`version > -1`); a new entity is written as a whole |

* **Serialisation** omits `null`, `""`, empty collections and `false`, unless a projection marks the property `required`. Subtypes carry the key `@type` (`@JsonbTypeInfo`, `@JsonbSubtype`). `@UseConverter` gives a property a string form of its own.
* **Deserialisation merges into existing objects.** A missing key leaves the value untouched. A nested object of an entity type with an `id` is loaded through `EntityLoader.load(id: UUID, clazz)`, which is the application's authorisation boundary: even an unchanged id goes through it, and `null` rejects the id. Collection elements with an `id` are loaded, those without are created; existing elements are not matched, the collection is cleared and refilled. Each value is validated with Jakarta's `validateValue` before its write is recorded. Phase 1 reads, resolves, validates and records write closures; phase 2 runs them only if the whole document had no error. Errors are collected with paths such as `["tags", 0, "label"]` and thrown together.
* **Bidirectional JPA relations.** After writing a relation the mapper reads `@OneToOne`, `@OneToMany(mappedBy)`, `@ManyToOne` and `@ManyToMany(mappedBy)` and sets the other side; on replacing a to-one it disconnects the previous target's other side. This is the JPA dependency the request removes.
* **Contracts.** `PreparedChange[T]` defers phase 2 until the application has checked its preconditions and applies at most once. `JsonPatch[T]` is a typed partial document that is bound without loading anything. `Projection[E]` is a typed selection of schema properties, for output and as a write whitelist. `JsonSchemaDerivation` exports JSON Schema from the class and its Jakarta constraints.
* **Known weaknesses** (Prop. 2.3; the mapper's own review of 2026-10-24): setters fire for unchanged values, there is no change event and no batch, `null` for a collection throws `NullPointerException`, collections are cleared and refilled, a `Property` member would be treated as a bean, and schema classes restate every member.

### 2.2 How the application uses it

Text counts in `anjunar-stack` **[V]** (E-J2); they are approximate.

| Use | Count |
|---|---|
| `@JsonbProperty` on members | 1,440 |
| `SchemaProvider[...]` companions, each with a schema class | 139 |
| `VisibilityRule` implementations | 19 |
| `@EntityGraph("…")` on REST methods | 230 |
| Named entity graphs, with subgraphs | 83 (38 as `@NamedEntityGraph`, 45 inside `@NamedEntityGraphs`), 73 subgraphs |
| `PreparedChange[...]` | 174 |
| Classes that extend `DTO` | 178 |
| `@JsonbSubtype` | 47 |
| `@JsonbGraphProperty` | 21 |
| `JsonMapper.schema(...)`, for MCP tool schemas | 21 |
| `@UseConverter` | 5 |
| `JsonPatch[...]` | 4 |
| `@JsonbAnyProperty` | 0 |
| `mappedBy` | 44 |
| `@OneToMany`, `@ManyToOne`, `@OneToOne`, `@ManyToMany` | 45, 156, 11, 6 |
| `@Valid` | 32 |

What stands around the mapper **(src)**:

* **The REST glue.** `MapperMessageBodyReader` and `MapperMessageBodyWriter` handle every `DTO`, collection and map; the graph comes from the resource method's `@EntityGraph` name. `PreparedChangeMessageBodyReader` turns a body into a `PreparedChange[E]` against a new instance, a parameter converter does it for a path id (load, then prepare), and the process layer calls `applyChanges()` after its preconditions.
* **Optimistic locking** is the application's, on top of the mapper (`EntityChanges`): it reads the `version` the client sent, compares it (409 on conflict), locks with `PESSIMISTIC_FORCE_INCREMENT` and then prepares. Its loader is `EntityManager.find` plus a `ReferenceAccess` bean (`canReference(entity)`, 403).
* **The meta-model.** `AbstractEntitySchema[E]` declares the inherited members once (`id`, `version`, `links`, `modified`, `created`); every entity has a schema class that restates each mapped member with its rule. The schema properties double as JPA metamodel attributes for Criteria queries and the search framework (Prop. 23.6).
* **The rules.** Administrator and operator rules, "written only while new" (`AdministratorCreateRule`, `version == -1`), and the owner rule `ManagedRule`: the owner reads and writes, others read according to per-user visibility settings.
* **The client's meta-model.** `SchemaHateoas.enhance(entity, schema)` sends, with the data, per property its name, type, nested schema and `$links`, which tell the UI what the caller may do.

**The entity graph does two jobs at once.** It tells Hibernate what to fetch, and it tells the mapper what to emit and accept. `BlogPost` declares `BlogPost.list` and `BlogPost.full` with subgraphs for its author, cover image, tags and series; the controller names `BlogPost.full` on read, create, update and delete.

### 2.3 The frontend mapper

`scalajs-ui-json` **(src)**: 1,464 lines of Scala.js **[V]** (E-J2), a second mapper with rules of its own.

* It works on `js.Dynamic` and **always creates new instances**: it does not merge into an existing model.
* Its annotations are `JsonId`, `JsonIgnore(serializable, deserializable)`, `JsonProperty(value, model)`, `JsonSubType`, `JsonSubTypes` and `JsonType`; the type key is `@type`; a map property can be inlined into its object; a member can hold raw JSON.
* Parameterless methods are part of the document unless ignored (`@JsonIgnore() def authorName`).
* **It sends changed properties only.** `serialize(model)` writes an id whenever its holder's value is not `null`, and another property when the old property's `isDirty` says so, or when something below it is dirty. The application's HTTP layer then adds the expected `version` and removes blank `id` and `@id` strings from the payload (`HttpJson.omitEmptyIds`). Scala EE Property has no dirty flag **[D]** (Prop. 6.7, Q-P18): "each records its own baseline from change events or a snapshot".
* It has no policy, no validation and no graph. The server's rules and `$links` decide what the UI offers.

In the application 334 files import it; they carry 113 `JsonId`, 185 `JsonIgnore` and 83 `JsonProperty` annotations, call the mapper in 231 places and use the old holders in about 2,100 places **[V]** (E-J2). The models are classes with constructor `var`s with defaults, `Option`, `Seq` and holders side by side:

```scala
final class BlogComment(
  @(JsonId @field)() var id: String = "",
  var user: Option[User] = None,
  var comments: Seq[BlogCommentReply] = Nil,
  @(JsonProperty @field)("$links") var links: Seq[RestLink] = Nil
)
```

`scalajs-ui` is to move to Scala EE Property (Prop. 2.2); that migration is its own project. The ORM's draft 0.2 goes further: its `api` module links in the browser, so that "the same class serves both" (ORM 10.2).

### 2.4 What the sibling projects fix

| Fact | Source |
|---|---|
| Holders `Property`, `ListProperty`, `SetProperty`, `MapProperty`; `setAll` with a minimal diff; `Property.batch` with one coalesced notification per property **[D]** | Prop. 4, 7.4, 11 |
| The resolution engine: `PropertyResolver`, a cached `PropertyModel` per class and applied type, logical properties `Scalar`, `ListOf`, `SetOf`, `MapOf` and `Plain`, with `isWritable`, `isBound`, `visibility`, `annotations` and the logical types **[D]** | Prop. 12.4 |
| Canonical paths `PropertyPath[E, V]` from selectors (`_.addresses.each.city`), `PropertyPath.all`, composition, resolution in about 10 to 35 ns when cached **[D]** **[V]** | Prop. 23.3, 23.8, E-P63 |
| The mapper's contract with Property: two phases, one batch, `setAll`, identity kept, what the mapper must not do **[D]**; the cases of 13.4 as recommended defaults, the mapper's decision | Prop. 13 |
| No dirty flag, no default value, no annotation in the core **[D]** | Prop. 6.7, 12.5, ADR-P11 |
| The Property Policy is a module of its own above the engine, asked by the mapper, forms and API layers **[D]**. Proposed there and built in its pilot **(doc)** **[V]**: rules per type by one-step paths, inherited through `baseTypes`; the owner passed down the walk | Prop. 23.5, Q-P52, E-P64 |
| `validateChanges(value, changes, scope, groups*)` with `Change.Set` and `Change.Merge` and the scopes `Affected` and `All`: the object as it would be after the write, cross-property constraints included **[D]** **[V]** | Val. 6.1, E-V21 |
| Violation paths as plain sequences, `segments` such as `Vector("addresses", 1, "zip")`; a `PropertyNameProvider` gives external names; the JSON form of a violation is produced by the mapper **[D]** | Val. 7.2, 7.3 |
| The mapper reads `constraintsOf[T]` for JSON Schema and owns the mapping **[D]**; a table of constraints is proposed there **(doc)** | Val. 9.5, XR-V3 |
| `PropertyValueAccess` reads holders as logical values for constraints; `Validator` and `ValidatorFactory` are CDI beans, with the factory's SPIs picked up as beans **[D]** (built) | Val. 9.3, 9.4 |
| Described classes with constructors, defaults, properties, annotations, sealed children, enums; `subtypesOf`, `annotatedWith`, `ofInstance`; no run-time reflection, no bytecode generation; the JVM, a native image, Scala.js **[D]** | Refl. 7, 9.4 |
| CDI 1.0: extensions, synthetic beans, request scope, generated client proxies **[D]** | CDI |

### 2.5 What was missing in the family

**State in 1.1** (2026-12-08; the Anjunar Stack audit's F-AS11). The list below is what draft 0.1 found, kept as the record of what this design answered. Since then: (1) the Property Policy is built (`scala-ee-property-policy`, its draft 0.8), and the mapper's bridge runs it (11, `docs/j5b/report.md`); (2) the mapper reads no inverse member (Q-J1 (b)); an owned child's `@Owner` member is set by a hook of Property 1.1 (the ORM's XR-O5) and written by the mapper's 1.1 at most as the owner's identity (8.5); (3) validation per object is built with Validation's public API (10.3, J4); (4) the ORM is one design, `scala-ee-orm` (its draft 0.36), along draft 0.2's line: `Ref[T]` (8.4), collections and references that load on access, fetch plans withdrawn (its Q-O2; here Q-J2, XR-O3); draft 0.1 is superseded; (5) the browser's side moves onto Property as Scala EE UI, with `scalajs-ui` 2.0 as its browser module (UI's Q-UI1), whose REST client runs this mapper as its JSON provider (16.6; JAX-RS 12.4).

1. **The Property Policy does not exist.** There is a pilot of 193 lines (E-P64) and the frame of Prop. 23.5. Its rule model, how a rule reaches the caller, what "only while new" and per-user visibility become, its default for a type without rules, its name and its platforms are undesigned (Q-J3, XR-J5).
2. **Property has no notion of a relation's other side.** `bindBidirectional` keeps the *values* of two properties equal (Prop. 9.2); it does not relate `post.author` to `user.posts`. Nothing in Property 1.0 or its document sets the other side of a relation **(doc)**. The request expects it ("Das wird das Property Framework übernehmen die Arbeit") (Q-J1).
3. **Validation cascades only along `@Valid`** **(src)** (`Engine.visit`, level 3). A nested object that the document changes, under a property without `@Valid`, is not validated by a call on the root; and a call per object would cascade where `@Valid` is written. Draft 0.1 read this as "no call without cascading" and asked for one; J0 found that a factory built with a `TraversalPolicy` that never cascades gives exactly that, with public API (10.3, XR-J1).
4. **The ORM is two undecided drafts** with eleven open questions (ORM 14). They differ where the mapper meets them:

   | | Draft 0.1 | Draft 0.2 |
   |---|---|---|
   | References | Relation handles, loaded explicitly | `Ref[T]` values: empty, an id, or an id with its loaded target |
   | The other side of a relation | Navigational; each relationship declares its writing side | "There are no inverse members" (3.1, rule 3) |
   | Writing | `merge` of a graph, or a sparse command: "expected version plus explicitly changed fields and relation operations" | `save` writes the difference to the snapshot the entity carries |
   | Loading shape | — | Fetch plans; "the plan can shape JSON as well" (4.2) |
   | Identity | Application-generated UUIDv7 preferred | UUIDv7 assigned at construction, in the browser too |
   | Node.js | `Future` at the I/O boundaries | Direct style through WebAssembly and JSPI, or a `Future` facade (Q-O5) |

5. **`scalajs-ui` is not on Scala EE Property yet.** The mapper can serve the browser only after that move, or on models that use plain members.

### 2.6 Where the survey's gaps went

| Gap (`docs/MATERIAL.md`, 5) | In this document |
|---|---|
| G1 Bidirectional relations | Q-J1 (20.3.1); the mapper has no relation code in any answer (9.6) |
| G2 The entity graph's successor | Views (7), Q-J2 (20.3.2) |
| G3 The policy module is missing | The SPI of 11; Q-J3 (20.3.3), XR-J5 |
| G4 The `Change` tree has no element-level merges | Not needed with validation per object (10.2); what is needed instead is XR-J1 |
| G5 `PropertyNameProvider` takes a property name only | Closed: owner class and property name are enough, because JSON names are per class (6.3, 10.4) |
| G6 Mapping annotations | Own Scala annotations in the mapper (6.9, Q-J9) |
| G7 Identity and loading | 6.8, the resolver of 9.4, XR-J4 |
| G8 Optimistic locking, sparse commands | `version` is an ordinary property; the planned changes are a value (9.7); Q-J6 |
| G9 The client's meta-model | 13.3, designed with the policy |
| G10 The frontend mapper, changed properties | 12, 16.6 |
| G11 JSON text | `scala-ee-json` (5), Q-J12 |
| G12 Plain JPA entities | Q-J5 (16.7) |

### 2.7 The request, challenged

1. **"Conceptually the same again."** Agreed, and section 3.1 lists what is kept. Seven behaviours change on purpose; each is a proposal, and Q-J7 asks which of them existing clients can take: binding without `@JsonbProperty` (6.2), validation of changes instead of single values (10), reconciled collections (9.5), a resolver that can also answer "new" (9.4), values written that the old mapper omitted (8.2), a view that also limits new objects (7.2), and rules that may make ignored input an error (9.2).
2. **"The Property Framework takes over bidirectional relations."** It cannot today (2.5). The mapper's part of the request holds either way: it has no relation code and no JPA. What replaces the old behaviour is a decision about the model, not about the mapper (Q-J1).
3. **"The entity graph is replaced."** The graph did two jobs (2.2). The mapper needs a successor for one of them, selection; whether the same object also drives loading is a question to the ORM as much as to the mapper (Q-J2).
4. **"In the frontend we do not need the policy (not sure)."** The browser does not need to *evaluate* a policy: the server has already filtered what it sends and checks what it receives. The browser does need to *know* what the caller may change, to offer or disable a field; today `$links` and the schema sent with the data say so. That knowledge is data the server sends, not a policy that runs in the browser (11.4, 13.3). The owner decided it on 2026-12-06: the client needs no policy (Q-J4).
5. **"The mapper does the validation."** Yes, with one finding: Validation follows `@Valid`, the old mapper validated every bean it wrote into. To keep that coverage the mapper's walk of the document must be the cascade (10). J0 found that Validation's public API already allows it, so Validation needs no change; the owner accepted the approach (Q-J11) and J4 built it.

---

## 3. Goals and non-goals

### 3.1 Requirements

| # | Requirement **[R]** | Source |
|---|---|---|
| 1 | Conceptually the old mapper again: serialise; merge into existing objects with identity kept; references by id through an authorising loader; a two-phase write with all errors collected and their paths; subtypes, converters, projections, JSON Schema export, typed partial documents | request; the old mapper |
| 2 | Works on Scala EE Property models through the resolution engine, holders and plain members alike, and writes as Prop. 13 fixes it | request; Prop. 13 |
| 3 | Access is decided by the Property Policy over the properties, not by schema classes and rule classes | request; Prop. 23.5 |
| 4 | No JPA dependency; setting the other side of a relation is not the mapper's work | request |
| 5 | No Hibernate entity graph; what the graph did for the mapper comes from elsewhere | request |
| 6 | Validates with Scala EE Validation; what is missing there is added there | request; Val. 9.5 |
| 7 | Runs in the backend with the policy and in the frontend, where the policy is perhaps not needed | request |
| 8 | A gap in a family framework is closed in that framework, not worked around in the mapper | request |
| 9 | The family's rules: Scala 3.9 LTS and Scala Next, sbt 2, a `projectMatrix` with rows for the JVM and Scala.js, described classes instead of run-time reflection, no bytecode generation, only Scala annotations, native image first, the smallest coherent foundation, MIT | family |

What "conceptually the same" means, concept by concept **[P]**:

| Old | New | |
|---|---|---|
| `serialize` | `write` (8) | kept |
| `deserialize` into an instance | `merge` (9) | kept |
| `prepare`, `PreparedChange.applyChanges()` | `prepare`, `PreparedChange.apply()` (9.7) | kept |
| `EntityLoader.load(id, class)` | `EntityResolver`, asked in bulk, which may also answer "new" (9.4) | kept as the authorisation boundary, widened |
| `ErrorRequest(path, message)`, thrown together | `Problem(path, code, message, …)`, collected in `Problems` (14) | kept, with a code |
| `@JsonbProperty` on every member | bound by default; `@JsonProperty` to name or to opt in (6.2, 6.9) | changed |
| `SchemaProvider`, `BeanSchema`, `EntitySchema`, schema properties | nothing: the class and its logical properties (6.1); queries name members by canonical paths (Prop. 23.6) | dropped |
| `VisibilityRule` classes per property | `AccessControl`, implemented by the Property Policy (11) | moved out |
| JPA `EntityGraph` and subgraphs | `View[E]` (7) | replaced |
| `@JsonbGraphProperty(transitive = true)`, the hard-wired `links` | `@JsonAlways` (6.9) | kept, generalised |
| `@JsonbTypeInfo`, `@JsonbSubtype` lists | subtypes from Reflection's registry, key `@type`, `@JsonTypeName` for an alias (6.7) | kept, without the lists |
| `@UseConverter(classOf[C])` | `JsonCodec[T]`, per type or `@JsonWith` per property (6.5) | kept, not only strings |
| `@JsonbAnyProperty` | `@JsonInline` (6.9) | kept; the frontend uses it |
| `Projection[E]` | `View[E]` (7) | merged into views |
| `JsonPatch[T]` | `Patch[T]` (9.8) | kept |
| `JsonSchema`, `JsonSchemaDerivation` | `schema[T]` (13.1) | kept, from Validation's metadata |
| Setting the other side of JPA relations | nothing (9.6, Q-J1) | dropped |
| Markers `DTO`, `EntityProvider`; `id: UUID` | none; identity by `@JsonId` or registration, of any scalar type (6.8) | generalised |
| The frontend's dirty properties | a baseline document (12) | replaced |

### 3.2 Goals

1. **One mapper for the server and the browser**, with the same documents from the same model on every platform.
2. **Nothing restated.** No schema class, no rule class, no list of subtypes, no member annotated merely to take part.
3. **A correct merge**: identities, listeners and bindings survive; equal values change nothing and notify nobody; every error of a document is reported at once with its position; on any error nothing is written.
4. **Safe by construction**: every identity a document names passes the application's resolver; only described subtypes of the declared type can be created; every property read or written is put to the access control; the reader has limits.
5. **Deterministic output**, so that the conformance suite can compare text across platforms, as the siblings' suites do.
6. **No slower than the old mapper** for the application's documents (18).
7. **Small.** A handful of annotations, four SPIs, no feature that an SPI can carry.

### 3.3 Non-goals

* **Relations.** The mapper sets no other side, knows no ownership and no cascade (9.6).
* **Persistence, transactions, optimistic locking.** `version` is a property like any other; who compares it is the application or the ORM (16.4).
* **HTTP, JAX-RS, MCP.** The glue stays in the application; 16.5 maps the old glue to the new API.
* **Rules.** The mapper asks the access control and evaluates nothing itself.
* **Streaming.** Documents are trees in memory, as in the old mapper **[P]** (ADR-J04).
* **Other formats and other mappers' annotations.** No XML or YAML; no Jackson or JSON-B annotation is read, and no Java annotation at all (Refl. ADR-022).
* **Graph encodings.** A document is a tree. A shared object is written where it is reached; a cycle ends in a reference (8.5). There is no `$ref` between parts of a document.
* **Patch languages.** A document states values, not operations; RFC 6902 is not implemented. The merge is close to RFC 7396 (a missing key leaves the value), but arrays are reconciled by identity and `null` follows 9.2.
* **Validating documents against a JSON Schema.** The mapper exports schemas; it checks documents against bindings and constraints.

---

## 4. Module architecture

### 4.1 Modules

| Module | Platforms | Depends on | Content |
|---|---|---|---|
| `scala-ee-json` | JVM, Scala.js | the Scala library | The tree `Json`, the reader, the writer; on Scala.js the seam to JavaScript values (5) |
| `scala-ee-json-mapper` | JVM, Scala.js | `scala-ee-json`, `scala-ee-reflection-api`, `scala-ee-property`, `scala-ee-property-path`, `scala-ee-property-resolution` | Bindings, annotations, views, writing, reading and merging, schema export, change tracking, the SPIs, among them the one validation is plugged in through |
| `scala-ee-json-mapper-validation` | JVM, Scala.js | the mapper, `scala-ee-validation`, `scala-ee-validation-property` | Validation per object on Scala EE Validation (10): the non-cascading policy, JSON names for violation paths, holders as values, violations as problems, constraints in schemas (13.1) |
| `scala-ee-json-mapper-time` | JVM, Scala.js with `scala-java-time` | the mapper | Codecs for `java.time`, as `scala-ee-validation-time` holds the temporal constraints |
| `scala-ee-json-mapper-cdi` | JVM, Scala.js | the mapper, `scala-ee-cdi-api` | The mapper as a `@Singleton` bean built from the beans of its SPIs, `JsonMapperCustomizer`; the client proxies of the access control and the resolver (16.3) |
| `scala-ee-json-mapper-validation-cdi` | JVM, Scala.js | `-cdi`, `-validation`, `scala-ee-cdi-api` | The mapper's `ObjectValidator` on the `ValidatorFactory` bean, JSON names for that factory, the mapper's unwrapper adapted from Validation's (16.3). Not on `scala-ee-validation-cdi`: any factory bean will do |
| `scala-ee-json-mapper-policy` | as the policy | the mapper, the Property Policy (`scala-ee-property-policy`) | The bridge: `AccessControl` on the policy (11.6). **[V]** Built in J5b (E-J9) |
| `scala-ee-json-mapper-policy-cdi` | JVM, Scala.js | `-policy`, `-cdi`, `scala-ee-cdi-api` | Since 1.1: the policy as the mapper bean's access control, a request-scoped `AccessControl` bean over the `PolicySession` bean, and `PolicyAccess.check` at startup (11.6 point 10, 16.3). **[V]** Built in 1.1 (E-J24) |
| `…-tests`, `…-cdi-tests`, `…-bench` | | | Conformance programs, suites, benchmarks; not published |

**[P]** Notes:

* **Two artifacts for two jobs.** The JSON layer has no dependency and is useful without the mapper: to the ORM, whose draft 0.2 plans a JSON reader and writer of its own "so that it does not depend on the JSON mapper" (ORM 6), and to the application's glue (Q-J12).
* **Validation is a module of its own.** A mapper built without a validator validates nothing. Draft 0.1 had Validation as a compile dependency of the mapper and assumed that a browser's linker would drop it when no validator is configured (A-J6). J0 refuted that **[V]** (E-J3, F-J3): once the mapper reads annotations, Reflection keeps the construction of every described annotation, and Validation's `@Constraint(validatedBy = …)` keeps 39 of its 58 validators with it, about 160 kB raw and 20 kB gzip. In a module of its own, Validation is on a browser's class path only where the models carry constraints or the browser validates. Where the models carry constraints, only RR-J2 or XR-J6 removes the validators (20.4). **[D]** The owner accepted the cost on 2026-12-08, as recommended ("alles wie empfohlen"): against 244 of 477 KiB in Scala EE UI it does not decide anything, and neither request is made.
* **CDI in two modules** **[V]** (E-J8). `-cdi` needs CDI's API only; what joins the mapper and Validation under CDI is `-validation-cdi`, so that an application with the mapper under CDI but without Validation carries no Validation.
* **No JPA, no Hibernate, no Jakarta artifact** in any module **[R]**.
* **No sbt plugin in 1.0.** Bindings are checked when a mapper is built or preloaded (6.10). A build check in the manner of `cdiValidate` is a candidate for later **[E]**.
* **Scala Native** has no rows in 1.0 **[U]**. Shared code uses nothing that would prevent them.

### 4.2 Dependency directions

```text
                         scala-library
                               ▲
        scala-ee-json ─────────┤
              ▲                │
              │      scala-ee-reflection-api ◀── scala-ee-property-path
              │                ▲                         ▲
              │                │        scala-ee-property (core)
              │                │                 ▲       │
              │                │            scala-ee-property-resolution
              │                │                 ▲
              └──────── scala-ee-json-mapper ────┘
                        ▲      ▲        ▲      ▲
                        │      │        │      └── scala-ee-json-mapper-validation ──▶ scala-ee-validation
                        │      │        └── scala-ee-json-mapper-time
     scala-ee-json-mapper-cdi  │
       ──▶ scala-ee-cdi-api    scala-ee-json-mapper-policy ──▶ the Property Policy ──▶ resolution
                        ▲
        the application's glue, the ORM's integration, scalajs-ui
```

**[P]** Rules, in the family's manner:

* The mapper is a consumer of Property and sits above it; its validation module is a consumer of Validation. Nothing points back down (Prop. 3.2, Val. 9.1, XR-V3).
* The mapper never depends on the policy, the ORM, CDI or a web framework. Each of them meets the mapper through an SPI the mapper defines (15.3), in an integration module that depends on both sides.
* The mapper uses only public API of its siblings. A scan of its sources finds no `java.lang.reflect`, no internal package of a sibling, no `jakarta.` and no `javax.` (21.3).

### 4.3 Packages

| Package | Content |
|---|---|
| `com.anjunar.scalaee.json` | `Json` and its cases, `Json.parse`, the writer, `JsonSyntaxException`, the reader's limits |
| `com.anjunar.scalaee.json.js` | Scala.js only: conversion between `Json` and JavaScript values |
| `com.anjunar.scalaee.json.mapper` | `JsonMapper`, `View`, `PreparedChange`, `Patch`, `Tracked`, `Problems`, the options |
| `com.anjunar.scalaee.json.mapper.annotation` | The annotations of 6.9 |
| `com.anjunar.scalaee.json.mapper.spi` | `AccessControl`, `ObjectAccess`, `ObjectState`, `EntityResolver`, `JsonCodec`, `NamingStrategy` |
| `com.anjunar.scalaee.json.mapper.internal` | Not API |

### 4.4 Build

As the siblings **[R]**: sbt 2.1, Scala 3.9.0 LTS with 3.10.1 as Next, JDK 25, a `projectMatrix` with rows for the JVM and Scala.js; Reflection's plugin describes the test models; the siblings' artifacts are consumed as published, from the local Ivy repository until the family is on Maven Central. Conformance programs are `main` programs whose logs are compared with golden files on HotSpot, in a native image built with `--exact-reachability-metadata` and no metadata file, and on Node.js after `fastLinkJS` and `fullLinkJS`.

---

## 5. The JSON layer

### 5.1 The tree

**[P]** (ADR-J02) An immutable tree with six cases:

```scala
package com.anjunar.scalaee.json

sealed trait Json
object Json:
  case object Null                                      extends Json
  final case class Bool(value: Boolean)                 extends Json
  final class Num private (val lexeme: String)          extends Json   // the number as written, RFC 8259's grammar
  final case class Str(value: String)                   extends Json
  final case class Arr(elements: Vector[Json])          extends Json
  final class Obj(val fields: Vector[(String, Json)])   extends Json   // in document order
    // def get(name: String): Option[Json]; apply, contains, keys, size
  val True: Bool; val False: Bool

  def parse(text: String, limits: Limits = Limits.default): Json       // or JsonSyntaxException with line and column
  extension (json: Json) def render: String                            // compact; render(indent = 2) for people
```

* **A number is its lexeme.** The tree does not decide whether `10` is an `Int`, a `Long` or a `BigDecimal`; the binding does, by the logical type (6.4). `9007199254740993` and `0.10` survive a round trip unchanged on every platform.
* **An object keeps the order of its fields.** Output is deterministic. An object of more than eight fields builds an index of its names when it is created; smaller ones are searched. **[V]** (1.0.1 and 1.1, E-J30) The index is a hash table, which a sender can attack with names of one `String.hashCode`; once the names need more than eight probes each on average, it is the order of the names instead, built in n log n and searched in log n. Built on first use, as draft 0.2 had it, the index would need a lazy val or a lock, or would be published by a data race (E-J4). Where a name occurs twice (only if the reader accepts duplicates, 5.2), `get` answers the last occurrence, as `JSON.parse` does. **[V]** (E-J6) `distinctNames` says whether every name occurs once: known without a search for an object the reader built while it rejected duplicates, and for `fromJs`; searched otherwise. Phase 1 uses it so that it does not look for a later field of each name (F-J3-9).
* **Immutable.** A tree can be kept as a baseline (12), shared between threads and compared with `==`. Two objects are equal when they have the same fields with equal values, whatever their order; two numbers when their lexemes denote the same decimal number (`1.0` and `1.00` are equal, `1` and `1.0` too).
* **The shapes, settled in J1** **[V]** (E-J4): `Null` a case object; `Bool`, `Str` and `Arr` case classes; `Num` and `Obj` plain classes with their own equality. `Num(lexeme)` checks the grammar; `Num(Int)`, `Num(Long)`, `Num(Double)`, `Num(Float)`, `Num(BigInt)` and `Num(BigDecimal)` produce valid lexemes; `toDouble`, `toBigDecimal` and `isIntegerLexeme` read them. Equality of numbers is computed from the lexemes, not through `java.math.BigDecimal`, which throws for an exponent beyond `Int` (J0's defect D1: a twelve-character lexeme made `==` throw). No `lazy val` anywhere in the layer.

### 5.2 The reader

**[P]** RFC 8259, strictly: no comments, no trailing commas, no single quotes, no `NaN`. Beyond the grammar:

| Rule | Default | Why |
|---|---|---|
| Duplicate keys in one object | An error | Two parsers that disagree on which one wins are an injection path |
| Nesting depth | At most 256 | A document must not exhaust the stack |
| Length of a number's lexeme | At most 512 characters | Converting a huge exponent or mantissa is a cost the sender chooses |
| Invalid UTF-16 in strings (a lone surrogate) | An error | Such a string does not survive a round trip |
| Size of the document | Not checked | The transport's limit |

Every limit is a field of `Limits`. A syntax error is one error with line, column and offset; the reader does not recover. White space is RFC 8259's four characters; a byte order mark is refused, as the strict reading of RFC 8259 allows (the HTTP layer can strip it). Duplicate keys, where accepted, are kept, and `get` answers the last (5.1). The reader recurses once per level: a `maxDepth` far above the default needs a larger stack.

### 5.3 The writer

**[P]** Compact by default, indented on request. It escapes what RFC 8259 requires and writes everything else as it is. Fields are written in the tree's order. A string with a lone surrogate, which only code can build, is refused with an `IllegalArgumentException`: escaped as `\udXXX` it would be text the reader refuses. The same tree gives the same text on every platform, which is what lets the conformance suite compare bytes. Floating-point numbers are formatted per platform, by the JDK's shortest digits on the JVM and by `String(d)` on Scala.js, both in ECMAScript's notation and both tested against one slow reference algorithm (17; E-J3, F-J1).

### 5.4 The seam on Scala.js

**[P]** In the browser, a response usually arrives as text or as a value that `JSON.parse` has already built. Both ways are offered:

```scala
package com.anjunar.scalaee.json.js      // Scala.js only

object JsJson:
  def fromJs(value: scala.scalajs.js.Any): Json     // from JSON.parse, fetch's json(), a message
  def toJs(json: Json): scala.scalajs.js.Any        // for JSON.stringify, postMessage, a JavaScript library
```

* `Json.parse(text)` is the shared reader: the same behaviour as on the JVM, exact numbers, the limits of 5.2.
* `JsJson.fromJs` is quicker, because `JSON.parse` is native code, and it loses what a JavaScript number cannot hold: an integer beyond 2^53 arrives rounded. The seam cannot repair that; it makes it visible: an integral number that is not a safe integer gets its lexeme in exponent form, which the binding refuses for `Long` and `BigInt` (6.4), with an error that says to send such a value as a string. `fromJs` applies the depth limit and has no duplicate keys to find, since `JSON.parse` has already dropped them. It refuses what no JSON text produces (`undefined`, `NaN`, the infinities, functions, symbols, `bigint`) with the path where it was found. 2^53 itself counts as unsafe. `toJs` makes a field named `__proto__` an own property, as `JSON.parse` does, never the object's prototype, and refuses a number beyond the range of a double (E-J4).
* **The shared reader is the recommendation** (B-J5; E-J3, F-J2). The seam reads 100 kB in about two thirds of the reader's time on Node.js (0.32 ms against 0.49 ms), but `JSON.parse` puts integer-like keys first, as ECMAScript's property order prescribes. A map with such keys then arrives in another order than on the JVM and is written back differently. The reader keeps the document's order everywhere. The seam stays for documents without such maps and for JavaScript libraries; which of the two the browser's HTTP layer uses remains its choice.

### 5.5 Why not an existing library

**[P]** The old mapper already had its own tree, parser and generator. An existing tree (uJson, circe) would add a dependency to every consumer of the mapper, on every platform, for about as much code as the pilot's parser has; a mutable tree could not serve as a baseline; and the family's cores depend on the Scala library and Reflection's api only (Prop. 3.1; Val. ADR-V08). What the platform offers is used where it exists: `JSON.parse` behind the seam.

---

## 6. Binding

### 6.1 What a binding is

**[P]** (ADR-J03) For every described class it meets, the mapper derives a *binding* from three sources: the class's `PropertyModel` (Prop. 12.4), the mapper annotations on its members (6.9) and the mapper's configuration. A binding says:

* which logical properties are part of documents, for output, for input or both (6.2);
* the JSON name of each (6.3) and the JSON form of its value (6.4, 6.5);
* how an object of the class is created (6.6);
* which subtypes a position of this type admits (6.7);
* which property is the identity, if any (6.8).

Bindings are immutable, hold no application object, and are cached in the mapper per class and applied type, as the engine caches its models (Q-P43): `Data[BlogPost]` and `Data[User]` have bindings of their own. They are public as read-only metadata (`mapper.bindingOf[T]`), as Validation's `constraintsOf[T]` is, for schema export, the client's meta-model and the application's glue.

There is no schema class and nothing to register. What the old mapper's four layers did (2.1) is done by three independent parts, each with one job:

| Part | Answers | Changes with |
|---|---|---|
| Binding | Is this member part of documents at all, and in which form? | the class |
| View (7) | Is it wanted in this use? | the call |
| Access control (11) | May this caller read or write it on this object? | the caller and the object |

### 6.2 Which members are bound

**[P]** State is bound; code opts in.

| Member | Bound | Output | Input |
|---|---|---|---|
| A writable holder: `val name = Property("")`, `ListProperty`, `SetProperty`, `MapProperty` | yes | yes | yes |
| A holder declared read-only, a computed value: `val label = computed { … }` | yes | yes | no: the cases of 9.2 |
| A plain `var` | yes | yes | yes |
| A plain `val`, a constructor `val` included | yes | yes | only when the object is created (6.6) |
| A `lazy val` or a parameterless `def` | only with `@JsonProperty`, or since 1.1 a name on the builder (6.9) | yes | no |
| A member that is not public | never (Prop. 13.4, Q-P45) | | |
| A member Reflection cannot read (`isReadable` is false) | never; an error at startup if it carries a mapper annotation | | |
| A member with `@JsonIgnore` | as its arguments say | | |
| A member the builder's `bind` names or excludes (1.1) | as its rules say, beside the annotations (6.9) | | |
| Under `BindingMode.Annotated` | only a member with a mapper annotation or a name on the builder, and since 1.1 one the builder declares the identity or the version, or one with an owner pointer's annotation (F-C4-5) | | |

* **Why opt-out.** The application annotates 1,440 members with `@JsonbProperty` and restates them in 139 schema classes (2.2); the owner's own review names the restating as a weakness (2.1). A model class exists to be read and written; what must not leave the server is the access control's to say, per caller, and `@JsonIgnore`'s, for everyone.
* **Why code opts in.** Reading a `def` runs code. The frontend mapper binds methods unless they are ignored, which is what many of its 185 `@JsonIgnore` annotations are for (2.3).
* **The price** is R-J6: a mapper that runs with no access control exposes every bound member. Three measures answer it: a mapper cannot be built without naming its access control, even if it is `AccessControl.permitAll` (15.2); `@JsonIgnore` excludes for every caller; and a mapper can be configured to bind annotated members only, which is the old rule (`Binding.Annotated`). **[D]** The default is `BindingMode.All` (Q-J14, decided 2026-12-07); `BindingMode.Annotated` stays available. **[V]** (1.1, E-J27; the Anjunar Stack's F-C4-5) Under it, what the builder declares of a member opts the member in, as `@JsonId` does: a name (`bind`, 6.9), an identity (`identity`, 6.8), a version (`version`) and a member with an owner pointer's annotation (`ownerPointer`, 8.5). Before only a name did, so the ORM's `Entity.id` and `Root.version`, which its JSON module declares on the builder and its base classes do not annotate, were not bound: an entity's JSON had no identity and no version, and a reference to one could not be read ("no identity"). The exclusions still hold: a declared member that is not public, or that `@JsonIgnore` excludes both ways, is not bound.
* **Holders are written through, never replaced.** A holder in a `var` is bound like one in a `val`; the mapper never assigns the `var` (Prop. 12.4, rule 2; 13.8).

### 6.3 Names

**[P]** The JSON name of a property is its member name. `@JsonProperty("$links")` gives another one. A `NamingStrategy` can change the convention for a whole mapper (snake case for a foreign API); the default is the identity. Names are unique within a class and checked at startup; the type key (6.7) cannot be a property's name.

Names belong to the class, not to a view or a caller. That is why Validation's `PropertyNameProvider.name(owner, property)` is enough to put JSON names into violation paths (10.4; gap G5 is closed).

### 6.4 The JSON forms of values

**[P]** The form follows the logical type the engine reports (`valueType`, `elementType`, `keyType`).

| Logical type | Written as | Read from |
|---|---|---|
| `String` | a string | a string |
| `Boolean` | `true`, `false` | a boolean |
| `Byte`, `Short`, `Int`, `Long` | a number | a number whose lexeme is an integer (no fraction, no exponent) in the type's range; for `Long` also a string of digits |
| `Float`, `Double` | a number; `NaN` and the infinities are an error | a number |
| `BigInt`, `BigDecimal` | a number in plain notation, as the old mapper writes it **(src)**; since 1.0.1 a decimal whose exponent stands for more than 100 zeros with its exponent (`1E+300`) | a number or a string of at most 4,096 characters; for `BigInt` the lexeme must be an integer, as above. A decimal whose exponent stands for more than 1,000 zeros is a `type-mismatch` since 1.0.1: 33 characters, `{"name":"p","amount":1e300000000}`, became 300 MB when they were written back, and any rounding or addition would do the same **[V]** (E-J30) |
| `Char` | a string of one character | the same |
| `java.util.UUID` | its canonical string | a canonical UUID string, in either case, as the old mapper requires **(src)**; its digits are ASCII **[V]** (F-J3-10) |
| An enum Reflection describes: singleton cases of a Scala 3 `enum`, a Java enum | the case's name | a name; `EnumDescriptor.valueOf` |
| `Option[T]` | `null` for `None`, else the form of `T` | `null` gives `None` |
| `Json` | itself | any value |
| `Array[Byte]` | a base64 string | the same |
| `java.math.BigDecimal`, `java.math.BigInteger` (1.1) | as `BigDecimal` and `BigInt` | as `BigDecimal` and `BigInt`; two `java.math.BigDecimal`s that differ only in their scale (`12.5`, `12.50`) are one value, so a document that gives the other asks no change |
| `java.net.URI` (1.1) | its string | a string `URI` accepts (RFC 2396); schema `format: uri-reference`. A value: of `java.net` the forbidden-API scan allows exactly its constructor and `URISyntaxException` (4.2, 21.3) |
| `java.util.Locale` (1.1, the JVM only) | its BCP 47 language tag, `de-DE` | a well-formed language tag. Scala.js's library has no `Locale`; a program there that has one registers a codec |
| `java.util.Optional[T]` (1.1) | `null` for empty, else the form of `T` | `null` gives `Optional.empty`; left out of a constructor, as an `Option` |
| Boxed Java values: `java.lang.Integer`, `Long`, `Short`, `Byte`, `Double`, `Float`, `Boolean`, `Character` (1.1) | `null` for `null`, else the primitive's form | `null` gives `null`: a box is optional, as `Option` is |
| `Array[T]` other than `Array[Byte]` (1.1): of a primitive, `String`, `UUID`, `BigDecimal`, `BigInt`, `Json` or a described class | an array | an array, compared by its elements (9.5). An array of a described class is created through Reflection's `ClassDescriptor.newArray`, which the class's module generates where the class is an array element in a described signature (or carries `@arrays`); without it, an error at startup |
| A described class | an object (6.6 to 6.8) | an object |
| A type with described subtypes | an object with the type key (6.7) | an object |
| A list or set holder; a plain `Seq`, `List`, `Vector`, `IndexedSeq`, `Iterable`, `Set` | an array | an array (9.5) |
| A map holder; a plain `Map`, with keys that have a string form: `String`, enums, `UUID`, integers | an object | an object (9.5) |
| `java.time` types | by the codecs of `-time`: ISO 8601 strings **[V]** (E-J7) | the same; text that does not parse is `invalid-value` |
| Anything else: tuples, `Either`, unions, intersections, opaque types, arrays of other elements, standard classes not named here | by a registered codec (6.5) | the same; without one, an error at startup |

* **The plain collections** are those of the engine's closed table (Prop. 23.3). Its `java.util` members (`Collection`, `List`, `Set`, `SortedSet`, `Map`) would be bound only if Q-J5 were answered with yes: they are mutable, and Hibernate requires that the instance is kept. **[D]** Q-J5 is answered no (2026-12-08), so they stay unbound.
* **The JDK types of 1.1** **[V]** (E-J15, the Anjunar Stack plan's A-J2): the types its models bind that 1.0 left to codecs. Each is a form of the core, without a dependency: a box and an `Optional` are optional values as `Option` is, an array is a plain collection, and `Locale`, which Scala.js lacks, comes from a platform source of the JVM's only. `LocalDateTime` and `LocalTime` are `-time`'s since 1.0.
* **`Long` as a number** is what the old mapper writes and what JSON Schema calls an integer. The mapper reads and writes it exactly on every platform; a JavaScript client that does not use the mapper loses precision beyond 2^53 (R-J5). A mapper option writes `Long` as a string for such clients.
* **Type arguments** are resolved per applied type; a member of a type parameter's type takes the form of the argument (`Data[BlogPost].data` is a `BlogPost`).
* **The `java.time` forms** **[V]** (E-J7, F-J4-6). `scala-ee-json-mapper-time` registers twelve codecs with one builder call, `javaTime()`. Each writes the type's `toString`, which the old mapper wrote too, and reads it with the type's `parse`, with three exceptions. `Instant`, `OffsetDateTime`, `ZonedDateTime` and `OffsetTime` always write their seconds (the ISO formatters), so that `Instant` and `OffsetDateTime` are RFC 3339 date-times. `LocalDateTime` and `LocalTime` keep their seconds and fractions; the old mapper cut them to the minute, which loses data, so this is a deviation from the old mapper. `Year` is read as its number, up to nine digits and an optional minus sign, because `Year.parse` reads differently on the JVM and on Scala.js (F-J4-5).

| Type | Written as | Schema (13.1) |
|---|---|---|
| `Instant` | `2026-12-06T10:15:30Z` (fractions as needed) | `format: date-time` |
| `OffsetDateTime` | `2026-12-06T11:15:00+01:00` | `format: date-time` |
| `ZonedDateTime` | `2026-12-06T11:15:30+01:00[Europe/Berlin]` | a string; JSON Schema has no format for it |
| `LocalDateTime`, `LocalTime` | `2026-12-06T11:15:30.000000001`, `11:15` | a `pattern` |
| `LocalDate` | `2026-12-06` | `format: date` |
| `OffsetTime` | `11:15:30-05:00` | `format: time` |
| `Duration`, `Period` | `PT1H30M0.5S`, `P1Y2M3D` | `format: duration` |
| `YearMonth`, `Year`, `MonthDay` | `2026-12`, `-44`, `--02-29` | a `pattern` |

### 6.5 Codecs

**[P]** A codec gives one type, or one property, a form of its own. It replaces `@UseConverter` (5 uses) and is not limited to strings:

```scala
package com.anjunar.scalaee.json.mapper.spi

trait JsonCodec[T]:
  def encode(value: T): Json
  def decode(json: Json): Either[String, T]     // Left: the reason; the mapper reports it at the value's path
  def schema: Json = Json.Obj.empty             // what 13.1 exports for it; by default no constraint
```

* **Per type**, on the builder: `.codec[Money](MoneyCodec)`. **Per property**: `@JsonWith(MarkdownCodec) val text = Property(…)`, with an `object` as the annotation's argument, which Reflection supports as it does Validation's `@Satisfies(Rule)` **[V]** (E-V2).
* **A codec's value is a leaf.** The mapper does not look inside it: no view, no access control and no merge below it. On input it is replaced as a whole.

### 6.6 Creating objects

**[P]** An object is created when `read[T]` is called, when the resolver answers "new" (9.4), where an embedded object or an element has no counterpart, and where an immutable value is replaced.

1. **Through the primary constructor**, with Reflection's dispatcher: `primaryConstructor.newInstanceWith(Arguments.named(…))` **(src)**. A parameter that is a bound property (`MemberProperty.constructorParameter`) takes the document's value. A parameter the document does not name takes its default (`Parameter.hasDefault`); without a default it is `None` for an `Option`, empty for a collection or a map, and otherwise the error `required` at the property's path.
2. **Then the rest.** Bound properties that are not constructor parameters (holders, `var`s in the body) are written into the new object directly. It is new, unobserved and not yet reachable from anything that exists, so this changes no existing object (9.1).
3. **What cannot be created**: a trait or an abstract class (only its concrete subtypes, 6.7), a class whose primary constructor Reflection does not describe, and a class with a constructor parameter that is neither a bound property nor has a default. A binding knows this at startup; it is an error only where a document asks for such an object.
4. **A constructor that throws** `IllegalArgumentException` (a `require`) gives the problem `construction-failed` at the object's path, with the exception's message. Any other exception propagates unchanged (Refl. ADR-014).
5. **Limit**: Reflection fills at most 64 parameters from defaults **(src)**.

**Immutable values.** A class whose bound properties are all constructor `val`s (a case class of values) cannot be merged into. Where a document meets an existing value of such a class, the mapper *rebuilds* it: each constructor property takes the document's value if the key is present and the current object's value if it is not, so that "a missing key leaves the value" also holds for immutable values. The new value is then written to the place that held the old one: a holder, a `var`, or, if the owner is immutable as well, the owner is rebuilt in turn. An immutable *root* cannot be merged into, because there is no place to write the result; `merge` refuses it and `read` creates one. A class that mixes constructor `val`s with mutable members is merged in place; a different value for one of its `val`s is the read-only case of 9.2.

### 6.7 Subtypes

**[P]** (ADR-J11) A position is *polymorphic* when its declared type has more than one concrete described class: a sealed hierarchy (`ClassDescriptor.sealedChildren`, followed to the leaves), or an open one (`registry.subtypesOf[T]`, computed once when the binding is built, as Reflection's guide asks). No list of subtypes is written anywhere; the 47 `@JsonbSubtype` entries of the application have no successor.

* **The type key** is `@type`, as in the old mapper and the frontend mapper. Its value is the class's simple name, the old convention **(src)**, or the alias of `@JsonTypeName`. Aliases are unique within a hierarchy; a clash is an error at startup.
* **Output.** At a polymorphic position the key is the object's first field. At a position with one possible class it is not written; a mapper option writes it for every object of a class that belongs to a hierarchy, for clients that dispatch on it everywhere.
* **Input, creating.** At a polymorphic position the key is required (`missing-type`) and must name a candidate (`unknown-subtype`).
* **Input, merging.** Without the key the existing object's class is meant. A key that names another class than the existing object's replaces an embedded object by a new one; for an identified object with the same id it is the error `type-change`, since an object does not change its class.
* **Closed world.** The candidates are the concrete described subtypes of the declared type. No class is ever looked up by a name from a document.
* **A projection of a hierarchy** (decided by the owner on 2026-12-07, Scala EE UI's XR-UI11). A client often knows a few classes of a server's hierarchy and reads every other one as one concrete class: the application's service root lists modules, of which each feature describes the one it knows, `class Module extends ApplicationModule`, and reads the others for their links (`scalajs-ui-json` took the declared class for an unknown or missing key). `InputRules.unknownType` decides: `Refuse`, in both presets, gives `unknown-subtype` and `missing-type` as above; `Declared` reads such an object as the declared class where that class is concrete, and notes it with the same code (9.2). Its keys are then those of the declared class: what only the unknown class has is an unknown property. The world stays closed: the class read is the declared one, never one named by the document; where the declared class is abstract, `Declared` refuses as `Refuse` does.
* **Enums.** Singleton cases are strings (6.4). An `enum` with class cases is a sealed hierarchy like any other.
* **A subtype with type parameters of its own** **[D]** (2026-12-08, the owner's "Mach es in 1.0" on JAX-RS's F-RS7-1) is no candidate of a position of its supertype: the declared type does not fix its parameters, so it has no JSON form there. The application's service root writes its modules as `Seq[DTO]`, and `DTO`'s subtypes include `Table[C]` and `Data[E]`; before, building the position failed for every value ("no JSON form for Table#0"). Now the other classes are candidates and are written and read; an object of such a class at the position is the problem `not-described`, and a type key that names it `unknown-subtype`, each with the reason; schemas list the candidates only. Where its own type is declared (`Table[User]`, `Data[Grid[Int]]`) its parameters are fixed and it is written as any class. **[V]** (E-J13) The unit test and the scenario `generic-subtypes`. **[U]** A subtype whose parameters the position fixes through its parent (`class Box[T] extends Holder[T]` at `Holder[String]`, the cases of a generic `enum`): no candidate either, until a later version substitutes them.

### 6.8 Identity

**[P]** A class is *identified* when one of its bound properties is its identity:

* `@JsonId` on the member, inherited by subclasses, as the frontend mapper has it (113 uses); or
* on the builder, for classes that should not carry a mapper annotation: `.identity[Entity](_.id)` makes `id` the identity of every subtype of the ORM's `Entity`.

The identity's type is any type whose JSON form is a string or a number (`UUID`, `String`, `Long`); the old mapper knew `UUID` only. A composite identity is **[U]**.

Rules:

1. **The mapper never changes the identity of an existing object.** A document's `id` either equals it, and then means this object, or names another object (9.4).
2. **At the root** a different id is the error `identity-mismatch`: the caller chose the target, and a body that names another object is a mistake or an attack.
3. **A new object** takes the id the document gives it, if the access control allows writing it on a new object; otherwise it keeps the one its constructor assigned. ORM draft 0.2 assigns UUIDv7 ids at construction, also in the browser, which "lets JSON match elements by id" (ORM 3.3).
4. **`null` and the empty string** as an id mean "no identity yet". The application's frontend removes blank `id` and `@id` strings from every payload today (`HttpJson.omitEmptyIds`) **(src)**; with this rule the mapper covers the usual case itself, an id that is still `""`. **[V]** (E-J6) It holds at every place: such an object is new, and a new object keeps the identity its constructor gave it (F-J3-5); an `Option` identity is `None` until assigned. The old mapper refused both values; its test is marked as changed in the regression list.
5. **Output.** The identity and the type key are written whenever an object is written, whatever the view selects; the identity only if the caller may read it (11.2).
6. **At a polymorphic position the identity is the declared type's.** An element is matched with the one held at its position before its class is known, because a client sends a held element back without its type key (6.7, input when merging); the mapper therefore reads the identity through the declared type's binding. A hierarchy whose identity is declared below the declared type of such a position is an error at startup (E-J3, F-J11).

**A version** **[V]** (1.1, E-J22; the ORM's request after its WP21): `.version[Root](_.version)` on the builder makes a member the version of a class and its subclasses, as `identity` makes one its identity. Its JSON form is a string or a number; a class has one, which is not its identity and not an owner pointer. A document never writes a version: on an existing object, the root or one matched below it, a version equal to the current one asks nothing, whatever the view selects, and another is `stale` under every input rule (9.2), with the parameters `property`, `version` (the document's) and `current`; the document was written against an older state, and `prepare` refuses it before anything is planned. A missing version and `null` ask nothing; a new object, and a root declared new, keep their own. A patch takes the version whatever its view selects and leaves the comparison to `prepare`. Output and tracking are unchanged: a view selects the version as any property, and a client that should send it names it in `always` (12.2). Without the declaration a version is an ordinary property, as in 1.0. The declaration is the server's half only: a client reads the server's version from every answer as an ordinary property, so its mapper does not declare it; declared there, an object read from an answer is new and keeps its own version, and a merge of an answer into a held object is `stale` whenever the version moved (the audit thread's run, 2026-12-08).

### 6.9 Annotations

**[P]** Seven Scala annotations, in `com.anjunar.scalaee.json.mapper.annotation`, read through `LogicalProperty.annotations` and so inherited along the override chain (Prop. 12.5). The core of Property defines none (ADR-P11); these are the mapper's (Q-J9).

| Annotation | On | Meaning |
|---|---|---|
| `@JsonProperty(name: String = "")` | a member | Gives the JSON name; opts a `lazy val` or `def` in |
| `@JsonIgnore(output: Boolean = true, input: Boolean = true)` | a member | Excludes it from output, from input, or from both |
| `@JsonId` | a member | The identity (6.8) |
| `@JsonAlways` | a member | No view filters it, nor anything below it: the successor of `@JsonbGraphProperty(transitive = true)` and of the hard-wired `links` |
| `@JsonWith(codec)` | a member | The form of this property, a `JsonCodec` (6.5) |
| `@JsonInline` | a member that is a map with string keys | Its entries are fields of the owner's object; on input the keys the class does not bind go into it, and the map's own name with an object value gives its whole content (12.3). **[V]** (J6) A class inlines at most one map that input takes, since the keys of two cannot be told apart: two are a `BindingException` (6.10); maps that input does not take (`@JsonIgnore(output = false)`) may be several |
| `@JsonTypeName(name)` | a class | Its alias under the type key (6.7) |

**[V]** (1.1, E-J16; the Anjunar Stack plan's A-J3) What `@JsonProperty` and `@JsonIgnore` say can also be said on the builder, for classes one cannot or does not want to annotate: `.bind[RestLink](_.name(_.href, "url").ignore(_.internal))`, with `ignoreOnInput` and `ignoreOnOutput` for `@JsonIgnore(output = false)` and `@JsonIgnore(input = false)`, and `nameOf` and `ignoreOf` for paths built elsewhere. A rule names a member of the class itself, never a path through it, and holds for the class and every subclass, as `identity` does (6.8). Where both speak, the builder's name wins over `@JsonProperty`, a subclass's rule over its base class's, and of two for one class the later; exclusions add up. A name on the builder is a marker as an annotation is: it opts a `lazy val` or a `def` in, binds the member under `BindingMode.Annotated`, and on a member that is not bound it is a `BindingException` (6.10). `@JsonId` has `identity[E]` on the builder (6.8) and `@JsonWith` a codec per type (6.5); `@JsonAlways`, `@JsonInline` and `@JsonTypeName` have no builder form, since nothing in the Anjunar Stack needs one (its audit, 6.5). That a mapper annotation written on a constructor parameter is found on the logical property without a meta-annotation such as `@field`, which the frontend models write today, is an assumption **[A]** (A-J7).

### 6.10 Errors at startup

**[P]** A binding that cannot be built is a `BindingException` that names the class, the member and the reason: a type without a form or codec, two properties with one JSON name, two identities, an alias clash, `@JsonInline` on something that is not a map, a polymorphic position without a concrete subtype, an annotation on a public member that is not bound, and since 1.1 a name on the builder for one (6.9). A private member is not seen: Reflection describes private members only for classes that derive `PrivateAccess`, so its annotation cannot be checked (F-J2-4 of `docs/j2/report.md`). **[D]** The owner decided on 2026-12-06 that this stays so ("nein ist völlig okay so wie es ist"): the mapper binds public members only, and Reflection is not asked for a change. The positions of a property are checked whenever it is written, also when its collection is empty (F-J2-2). Bindings are built on first use; `mapper.preload(classes*)` builds them at startup, as `ValidatorFactory.preload` does, so that a mistake fails the start and not the first request. The same holds for views (7.3).

---

## 7. Views

> **Q-J2 is decided** **[D]** (2026-12-08, as recommended): the view is the entity graph's successor, and nothing is declared beside it. The ORM loads on access (ORM 4.2, Q-O12), so what a view selects is also what `write` loads (7.4, 8.1, 20.3.2).

### 7.1 What a view is

**[D]** (ADR-J06, accepted with Q-J2) A view is an immutable value: a set of canonical paths (Prop. 23.3) from one root type. The mapper compiles it once into a tree whose nodes are keyed by resolved steps, and walks that tree beside the object graph, which allocates nothing per node, as Prop. 23.8 asks of a consumer.

A view **selects**. It never permits: inside any view the access control still decides (11). And it never fetches: a view names what to write, not what to load. Where collections load on first access, as the ORM's do (ORM 4.2), `write` reads only what the view selects, so a view that leaves a collection out also leaves it unloaded (8.1, XR-O3).

### 7.2 Semantics

1. `View.all[E]` selects everything; the binding and the access control decide alone.
2. A view built from paths selects a property when a path goes through it.
3. **Below a selected property**: if a path continues below it, only what the paths select there; if a path ends at it, everything below it. This is the entity graph's rule that an attribute node without a subgraph does not filter (2.1).
4. A path through a collection or a map (`_.tags.each.label`) selects in every element or value; a canonical path has no index.
5. `Option` and holders are transparent, as in the paths themselves.
6. The identity, the type key and the properties marked `@JsonAlways` belong to every object that is written (6.8, 6.9).
7. **Subtypes.** A path is typed by the declared type and cannot narrow to a subtype (Prop. 23.9 **[U]**). A view therefore takes selections for a subtype explicitly, `view.narrow[Admin](View[Admin](_.permissions))`; without one, a subtype's own properties are selected only where rule 3 selects everything. `narrow` applies at the view's root; `view.narrowAt(PropertyPath[Board](_.members.each), View[Admin](_.permissions))` applies at the polymorphic position the path reaches, for output and input alike **[V]** (E-J6). A narrowing at a position the view does not reach, or below one where rule 3 selects everything, has no effect.
8. **On input** a view is a whitelist with the same rules. It applies to new and to existing objects alike. The old mapper let the graph limit stored entities only; that exception existed because its graphs were written for fetching (Q-J7).
9. A view does not rename, order or compute, and it carries no access rule.
10. **Mounting** (1.1). `view.mount(_.author, User.summary)` selects the position the selector reaches and, below it, what the mounted view selects, as if its paths were written out from there: `View.all` as a path that ends there (rule 3), `View.none` the position with nothing below it but what every object carries (rule 6), its narrowings at that position (rule 7). The selector ends where a path may end: at the `Option` (`_.author`, a `Property[Option[User]]`, not `_.author.get.get`), at a collection's elements (`_.tags.each`), at a map's values; a position inside a collection or a map is mounted in every element or value (rule 4). `sub` is a view of the class found there; its paths are resolved there when the view is compiled (7.3). `at` gives the mounted selection back: `v.mount(_.tags.each, s).at(PropertyPath[BlogPost](_.tags.each)) == s` for a view `v` that does not already select `tags` whole (since 1.1 `at` also leaves out the steps its path takes after its last member, which 1.0 kept: `View(Tag[*].label)` for `at(_.tags.each)`). `mountAt` takes a path built elsewhere. A view that selects everything below the position already stays as it is.

### 7.3 API

```scala
package com.anjunar.scalaee.json.mapper

final class View[E]:                                    // immutable; equal views are equal
  def paths: Seq[PropertyPath[E, ?]]
  def ++(other: View[E]): View[E]                       // both selections
  def at[V](path: PropertyPath[E, V]): View[V]          // the selection below `path`, as a view of what it reaches
                                                        //   (1.1: after the steps `path` takes past its last member, 7.2 rule 10)
  def narrow[S <: E](sub: View[S]): View[E]             // selections for a subtype (7.2, rule 7)
  inline def mount[V](inline at: E => Any, sub: View[V]): View[E] // 1.1: `sub` below a position (7.2, rule 10)
  def mountAt[V](at: PropertyPath[E, ?], sub: View[V]): View[E]

object View:
  def all[E]: View[E]
  def none[E]: View[E]                                  // nothing but what every object carries (7.2, rule 6)
  inline def apply[E](inline selectors: (E => Any)*)(using TypeToken[E]): View[E]   // PropertyPath.all (Prop. 23.3)
  def of[E](paths: PropertyPath[E, ?]*): View[E]        // from paths built elsewhere, also from names at run time
```

```scala
object BlogPost:
  val list = View[BlogPost](_.title, _.created, _.author.get.get.nickName, _.tags.each.label)
  val full = list ++ View[BlogPost](_.content, _.version, _.coverImage, _.series.get.get.title)
```

The selectors are Prop. 23.3's: `.get` is notation for a holder's value and for the content of an `Option`, so `author`, a `Property[Option[User]]` as in 15.4, takes two; `.each` goes through a collection. A selector is never run, and nothing is read.

* A view is a value: it can be named in a companion object, combined and tested, as the ORM's draft says of its fetch plans (ORM 4.2).
* A mapper resolves a view's paths when it first uses the view, or at startup through `mapper.preload(views*)`; a path into a class Reflection does not describe fails there (R-P14).
* A selection that arrives at run time, such as a `fields` parameter, is built from names with `PropertyPath.fromSteps` after the glue has looked each name up in the model, as Prop. 23.6 describes for sort keys.
* **Names and defaults** **[V]** (1.1, E-J17; the Anjunar Stack plan's A-J4). The builder names views, `view("BlogPost.full", BlogPost.full)`, for what names them at run time: a glue's configuration, an annotation's string, the application's old graph names; `mapper.view[BlogPost]("BlogPost.full")` gives one back, typed: a name the builder did not give is a `NoSuchElementException`, a view of another class an `IllegalArgumentException`, and a name given twice the builder's `IllegalArgumentException`. `mapper.views` lists them. `defaultView(BlogPost.list)` is the view of every call on `BlogPost` or a subclass that names none: `write(value)`, `read`, `prepare`, `patch`, `track`, `schema`, `reach`, also where the root is an `Option`, a collection or a map of it; the nearest base class's default holds for a class without one, and `mapper.defaultView[E]` answers which. A default applies to a call's root, never to an object below it, which the call's view selects. A call that wants everything names `View.all`. `preload` also resolves the named views and the defaults, so that a path that does not resolve fails the start.
* **One view covers another** **[V]** (1.1, E-J25; Scala EE JAX-RS's F-ER-1, the owner's decision of 2026-12-08). `mapper.covers(reading, writing)` and its `Type` form, `covers(tpe, reading, writing)`, say whether `reading` selects everything `writing` selects on the type, as the calls compile the two: every member `writing` selects, through nested objects, collections, `Option` and maps, mounts written out, is selected by `reading` with what is below it, and for each subtype `writing` narrows to, `reading` with its own narrowings covers it there. `null` is the class's default view, as a call takes it. A position below which `writing` selects everything is covered only where `reading` does too, not where it names every property there, which the model may change; what every object carries is in both (rule 6). Only selections are compared, never what the access control permits, so a property written and never read is covered by a view that selects it. A view of another class is an `IllegalArgumentException` (15.1). The answer is kept per pair of compiled views. A client that read an object under one view refuses to save it under a view the first does not cover, since it would send defaults for what it never received.

### 7.4 Views and the entity graph

| Today | With views |
|---|---|
| A named graph with subgraphs (83 graphs, 73 subgraphs) | A view value, usually in the entity's companion |
| An attribute node; a subgraph | A path through the property; paths below it |
| `@EntityGraph("BlogPost.full")` on a REST method (230 uses) | The glue names a view value (`@UseView(BlogPost.full)`), or a name the builder registered (`mapper.view[BlogPost]("BlogPost.full")`, 1.1); how is the glue's design (16.5) |
| A default graph of an entity | `defaultView` on the builder (1.1) |
| A subgraph used in several graphs | a view value mounted below each position, `mount` (1.1) |
| `Projection[E]`: `fields`, `and`, `items`, `refine`, `patch` | `View[E]`: `apply`, `++`, `at`; `required` moves to the options of schema export (13.1) |
| The same graph tells Hibernate what to fetch | Nothing: the ORM loads on access (ORM 4.2, Q-O12); what a view selects is what `write` loads (8.1) |

**[D]** Q-J2 is answered on 2026-12-08: the view alone. With the ORM's fetch plans withdrawn (ORM Q-O2), answer (a) has no plan beside the view and (b) no object to serve both. What was weighed, what the mapper needed under each answer:

| Answer | The mapper |
|---|---|
| (a) The mapper has views, the ORM has fetch plans, both are built from canonical paths | as described here |
| (b) One object serves both | unchanged: the ORM's integration turns that object into a view (`View.of(paths)`). The mapper does not depend on the ORM in any answer |
| (c) No selection besides the policy | `View.all` everywhere; views remain for MCP tools and input whitelists |

---

## 8. Serialisation

### 8.1 The walk

**[P]** `write(value, view)` walks the object graph with three companions: the binding of the object's class, the view's node for this position, and the access control's answer for this object (11.1).

```text
object o at a position:
  o       := unwrapper.unwrap(o)                         // a proxy gives the instance behind it (15.3)
  binding := the binding of Reflection.ofInstance(o)     // the run-time class, not the declared type
  access  := the access control's ObjectAccess for o
  for each bound property p, in the binding's order:
    skip unless  p is bound for output  and  the view selects p  and  access.mayRead(p)
    v := the logical value of p                           // a holder's get; a collection's elements; never the holder
    write p's JSON name and the form of v, by 6.4         // nested objects recursively, with the view's node below p
```

* The mapper writes logical values, never a holder's structure, and a computed read-only property like any other **[D]** (Prop. 13.2).
* An object whose class Reflection does not describe, after unwrapping, is the problem `not-described` at its path, not a `toString`.
* Writing fails as a whole: a problem anywhere gives no document (14).
* **`write` reads what the view selects, and nothing else** **[D]** (the ORM's XR-O3, decided 2026-12-08 as recommended): the selected properties, the identity, the type key and the properties marked `@JsonAlways` (7.2, rule 6). The access field reads no values (13.3). A collection that loads on first access, as the ORM's do (ORM 4.2), is loaded by a view that selects it and by no other. **[V]** (E-J12) The conformance program's `merge-loading` writes a shelf whose collections load on first use: a view of its name loads nothing, with the access field too; a view with its books loads the books; `View.all` loads both.

### 8.2 Inclusion

**[P]** By default every selected, readable property is written, and `None` is written as `null`.

The reason is the receiver. Under merge semantics a missing key means "unchanged" (9.2). A server that omits `false`, an empty list or `None`, as the old mapper does, leaves a stale `true`, a stale list or a stale value in a client model that merges the answer into itself. The old frontend never noticed, because it creates new instances for every answer (2.3); a client on Scala EE Property that keeps its models, with their listeners and bindings, would.

Two other modes exist, per mapper and per call:

| Mode | Omits | For |
|---|---|---|
| `Inclusion.All` (default) | nothing | clients that merge |
| `Inclusion.NonNull` | `None`, `null` | APIs where absent and `null` mean the same |
| `Inclusion.NonEmpty` | also `""`, empty collections and maps, `false`: the old mapper's rule | existing clients; small payloads for MCP tools |

Which mode existing clients and tools get was part of Q-J7. **[D]** (2026-12-08, as recommended) `Inclusion.All` stays the default; today's clients get a mapper built with `Inclusion.NonEmpty` (and `typeKeyEverywhere(true)`) until they merge, and see the deviations D1 to D5 of the J7 report.

### 8.3 Order

**[P]** The type key first, then the identity, then the properties in Reflection's order: a class's own members in declaration order before inherited ones. Validation relies on the same order and has asked Reflection to document and pin it (RR-V4; observed on all targets **[V]** E-V20); the mapper joins that request (RR-J1).

### 8.4 References

**[P]** In 1.0 the mapper has no reference type of its own: an object appears as a reference only through **a view that selects only its identity** (`_.author.get.get.id` writes `{ "id": "…" }`). **[V]** (E-J14) 1.1 adds **reference types** for the ORM's `Ref[T]` (XR-O4, 16.4): a class the builder names with `reference(adapter)` is a position of its own kind, neither a leaf nor an object.

* **The adapter** (`spi.ReferenceAdapter[R]`, 15.3) names the reference class (`referenceClass`); the target type of a declared reference type (`target`: by default the type argument of `Ref[T]`, or its upper bound; a reference class without one overrides it, or binding fails); the identity a reference carries (`id`, `None` for the empty one); its target only where it is in memory (`loaded`); the empty reference (`empty`) and a reference to an object (`of`); and the member through which a view continues into the target (`targetMember`, `"get"` by default). The target must be a described class with an identity, the declared type's at a polymorphic position (6.8, rule 6); otherwise binding fails (6.10).
* **Written** as `null` for the empty reference, `{"id": …}` for every other, loaded or not, and as the target through the view where the reference is loaded **and** the view continues through `targetMember`: `_.assignee.get.get.name` (the holder's `get`, then the reference's) writes a loaded assignee's identity and name, and the identity alone for one that is not loaded. A path that ends at the reference, as every path of `View.all` does, writes only its identity: everything below it is another aggregate. `write` never loads. A polymorphic target is written with its type key only where it is expanded, so that a loaded and an unloaded reference with one identity write the same document.
* **Read** (9.4): an object with the target's identity, and optionally the type key, is a `ReferenceRequest` in the same rounds as every identity, without a held object (`held` is `None`). `Existing(target)` gives `adapter.of(target)`; `Existing` with a reference to the requested identity is taken as it is, which is how a resolver accepts an identity without loading its target; `New` is the problem `reference-not-found`, since a document does not create the target of a reference; `Refused` is `reference-refused`; `null` is the empty reference. An answer of another class or identity breaks the contract (9.4, rule 6). A reference with the identity of the one held asks nothing (9.2, refinement 1), also where the held one is loaded and the document's is not; a type key that names another class than a loaded target's is `type-change` (6.7). Keys beside the identity and the type key are `not-accepted` (9.2): a document never merges into the target. References take no part in Q-J16's places (9.4, rule 9), since a reference is no object of the call.
* **Planned and tracked by identity**: a reference is one planned write of its holder. Two references are the same if their identities are, in a holder, a list, a set and a map's values, so that a loaded and an unloaded reference to one target are no change for the merge, the stale check (9.7) and tracking (12).
* **A bare identity** **[V]** (E-J19; the ORM's F-W7-1, 2026-12-08): a string or a number where a reference is read is read as an object with that identity alone, `"0190…"` as `{"id": "0190…"}`, so that a server whose ORM writes references as objects still takes the id strings its 1.0 codec `OrmJson.ref` wrote (the ORM's D-W1). The identity's own form decides, as inside the object: a number where the identity is a number, a UUID's string where it is a UUID; a problem is at the reference's position, and an empty string is `reference-not-found`. Writing is unchanged, and a schema still names the object, the form the mapper writes.
* **Schemas** (13.1): `{"anyOf": [identity object, null]}`, with the target's schema first where an output schema's view expands it. An `Option` of a reference adds nothing; the reference admits `null` itself.
* **A codec** for the applied type (`codec[Ref[Member]]`) still wins (6.5), as the ORM's 1.0 writes references as id strings; the reference is then a leaf again.

A relation that is not loaded is the model's business, not the mapper's: the mapper reads what the logical property returns. With the ORM that read loads a collection that is not loaded yet (ORM 4.2); which reads `write` makes is what the view selects (8.1). Hibernate entities are not served (Q-J5, answered no).

### 8.5 Cycles and shared objects

**[P]** The mapper keeps the objects on the current path, by identity, as Validation does for cascades (Val. 6.7).

* **An object met again on its own path** is written as a reference if it is identified: its identity and, at a polymorphic position, the type key. If it is embedded, the cycle cannot be written and is the problem `cycle`.
* **An object reached on two different paths** is written at each.

How often cycles occur depended on Q-J1: a model without inverse members has few; a model that keeps `post.author` and `user.posts` meets one in every view that selects both. **[D]** Q-J1 is answered (b), no inverse members (2026-12-08), so cycles are rare. In 1.1 (a′) adds one way back per owned child, its `@Owner` member; the mapper writes it as nothing, or as the owner's identity where a view selects it, never as a nested object, so it makes no cycle (the ORM's XR-O6, 21.4).

**[V]** (E-J14) **Owner pointers**, built in 1.1: the builder's `ownerPointer[A]` names an annotation, and every member carrying it is one (`BoundProperty.ownerPointer`, flag `owner` in `describe`). It holds one described object with an identity, or an `Option` of one, and is neither the identity, `@JsonAlways` nor inlined; anything else fails at binding (6.10). It is never read (9.2) and is written only where a view **names** it, explicitly and not through `View.all` or a path that ends above it: as `{"id": …}`, with the type key at a polymorphic position, or `null`, never nested, even where the view's path continues through it. Schemas and `reach` follow the writer; tracking's baseline holds it only where the view names it.

---

## 9. Deserialisation

### 9.1 Two phases

The two phases and the batch are fixed **[D]** (Prop. 13.3). What each phase contains is the mapper's **[P]** (ADR-J04):

```text
phase 1   changes no existing object
  decode     walk the document beside the target, with the binding, the view and the access control;
             apply the input rules (9.2); decode values by their forms (6.4); collect problems with their paths
  resolve    put every identity the document names to the resolver, in one call per round (9.4);
             continue below what it answered; repeat until no identity is pending
  create     construct and fill the objects the document adds (6.6, 9.3)
  plan       per existing object, record the writes that make it match the document (9.5)
  validate   each changed object by its changes, each created object whole (10)
  result     a PreparedChange: problems, notes, planned changes, created objects (9.7)

phase 2   only without problems, at most once
  check      no planned property has changed since phase 1, none is bound now (9.7)
  write      Property.batch { the planned writes }     // scalar: set; list, set, map: one setAll; plain var: set
```

* **Phase 1 reads, phase 2 writes.** Phase 1 reads existing objects, calls the resolver, which may load, and constructs new objects that nothing existing points to yet. It checks every condition under which a write would throw: writability, binding state, the value's class (Prop. 13.3).
* **Phase 1 reads every collection the document names, phase 2 none it did not** **[D]** (the ORM's XR-O3, decided 2026-12-08 as recommended). On an existing object phase 1 reads the current value of every property the document names and that exists for the caller (9.2, refinement 2), a refused one included, because the plan and refinement 1 compare with it; it reads no property the document does not name. Phase 2 reads again only the properties it plans to write, for its check, before the batch, and inside the batch it writes. A collection that loads on first access (ORM 4.2) is therefore loaded in phase 1, where a load may suspend (9.4, rule 8), and never inside the batch, where the ORM refuses a load (`LoadInBatch`, ORM Q-O13). A validator (10.1) and the access control (11) read what they need, in phase 1 too. **[V]** (E-J12) The conformance program's `merge-loading` merges into a shelf whose collections load on first use: a document without a collection loads none; one that names a collection loads it in `prepare`, whether it is unchanged, changed, merged by position or refused because the view does not select it; `apply()` loads nothing. Property's holders have no state "not loaded" yet (Property's XR-O2), so the scenario uses plain members whose sequences load on first use; the mapper takes both from their members by the same call.
* **No rollback is needed.** Listeners do not run inside the batch; a listener's exception surfaces when the batch ends, after every write was made and delivered **[D]** (Prop. 11.5, 13.3).
* **One notification per property**, after the whole graph is written; equal values and unchanged elements produce none **[D]** (Prop. 13.3).
* **[V]** (E-J6) J3 builds both phases as shown, without `validate`, which is J4's. The pilot's graph merge gives the same listener calls as the pilot, all after the whole graph is written; on random graphs no listener runs in phase 1 and every holder is notified at most once in phase 2.

### 9.2 The rules for input

The cases of Prop. 13.4 are the mapper's decision. It adopts the recommended defaults and adds its own cases **[P]**. Two presets exist; `lenient` is the default and is what the old mapper does **(src)**, `strict` is for tools and tests. Every case can be set on its own.

| Incoming | Property | `InputRules.lenient` | `InputRules.strict` |
|---|---|---|---|
| The key is missing | any | unchanged | unchanged |
| A key the binding does not know | — | ignored, noted | `unknown-property` |
| A value | not bound for input, or not selected by the view | ignored, noted | `not-accepted` |
| A value | the access control denies the write | ignored, noted | `denied` |
| A value | read-only: a holder declared read-only, a computed value, a `val` of an existing object; in 1.1 an owner pointer (8.5), selected by the view or not | ignored, noted | `read-only` |
| A key beside a reference's identity and type key (1.1, 8.4) | the target, which a document does not change through a reference | ignored, noted | `not-accepted` |
| A value | writable but bound (`isBound`) | ignored, noted; never unbound | `bound` |
| A value other than the current one (1.1, 6.8) | the version of an existing object | `stale` | `stale` |
| A value | writable; a bidirectionally bound one included | planned | planned |
| `null` | an `Option` | `None` | `None` |
| `null` | not optional | `null-not-allowed` | `null-not-allowed` |
| `null` | a list, set or map | cleared, noted | `null-not-allowed` |
| A value of the wrong JSON type, out of range, an unknown enum name | any | `type-mismatch` | `type-mismatch` |
| An object with an unknown type key, or none where more than one class is admitted | a position whose declared class is concrete | `unknown-subtype`, `missing-type` | `unknown-subtype`, `missing-type` |
| any | a member that is not public | not part of the document | not part of the document |

The last case but one is the closed world of 6.7, not a choice between the presets: both refuse. `InputRules.unknownType = UnknownType.Declared` reads the object as the declared class instead and notes it with the same code, for a client that reads a projection of a server's hierarchy (6.7, XR-UI11 of Scala EE UI; **[V]** `MapperSuite` and the conformance program's `read-problems`).

Three refinements:

1. **A value equal to the current one asks for nothing.** It plans no write, and it is neither noted nor an error, in either preset and whatever the reason a write would have been refused. Clients send back whole documents, read-only values included. For a property that holds objects and may not be written, the incoming subtree is compared with the current value as written under the same view (the comparison of 12.2) instead of being decoded: decoding would merge, create objects and ask the resolver for a write that is refused anyway. J0 compared values without objects only (E-J3, F-J8).
2. **What the caller may neither read nor write does not exist for the caller.** The mapper compares an incoming value with the current one only if the caller may read the property. A property the caller may write and not read, that holds no objects and is not the identity, is written without a comparison (Q-J18, 11.6 point 1): its value is decoded and planned whatever it is, the plan's `before` is `PlannedChange.Undisclosed`, and a refusal that does not depend on the stored value (`not-accepted`, `read-only`, `bound`) is reported without refinement 1. Otherwise the key is treated as unknown: ignored leniently, `unknown-property` strictly. A strict error that depended on the stored value would reveal it.
3. **A note is not a problem.** Notes say what was ignored and why, with paths (`PreparedChange.notes`); the old mapper ignores silently. A note carries the code the strict preset would give, `cleared` for `null` given for a collection, or `not-placed` (9.3).

**[V]** (E-J6) Every case of the table under both presets, and refinements 1 and 2, are scenarios of the conformance program (`merge-rules`); the write-only case of refinement 2 is a scenario of the bridge's program (`policy-merge`, E-J9). Refinement 1 applies to existing objects: a created object is not compared, and a value for a read-only property of a new object is noted (decision 5 of the J3 report).

### 9.3 New objects

**[P]** Phase 1 constructs the objects a document adds and fills them completely (6.6). The pilot filled them in phase 2 (E-P39); the mapper cannot, because a created object is validated whole before anything is written (10.1).

This is safe as long as creating and filling a new object changes nothing that exists: the object has no listener, and nothing existing refers to it until phase 2 places it. Two things can break that, and both are named risks (R-J7): a constructor with side effects, and a property whose write changes another object. The second is exactly what a relation feature in Property would be (Q-J1, answer (a)). Under that answer, the writes of a new object's relation properties move to phase 2, and phase 1 validates the new object with those writes pending (`validateChanges` with the scope `All`); the plan distinguishes the two kinds of write from the start. **[D]** Q-J1 is answered (b) on 2026-12-08: there is no relation feature, and no write moves to phase 2.

Where the new object comes from:

| Call | The root |
|---|---|
| `prepareNew[T](json, view)` | created by the mapper from the document |
| `prepare(json, target, view, MergeOptions(target = ObjectState.New))` | constructed by the caller, declared new |
| `prepare(json, target, view)` | existing |

An object is *new* in a run when the mapper created it in that run, when the caller declared the root new, or when it is an embedded object held by a new object. The access control and validation see that state (10.1, 11.1). The old mapper derived it from `version > -1` **(src)**, which only an entity has.

**A created object that nothing places is no part of the change** (E-J3, F-J7). Phase 1 creates new objects before the plan decides whether the write that places each one is allowed. When that write is refused, because the caller may not write the collection that would hold it for instance, the object is dropped with the note `not-placed` and is not validated. **[V]** (E-J6) Besides a refused write, two spellings of one map key (`"0"` and `"-0"` for an `Int` key) drop the first value created (F-J3-7). Otherwise a refused write would surface as constraint violations of objects that are never written.

### 9.4 Identity and the resolver

**[P]** (ADR-J05) Every object in a document that carries an identity, at a position of an identified class, is put to one SPI. It is the successor of `EntityLoader` and remains the application's authorisation boundary.

```scala
package com.anjunar.scalaee.json.mapper.spi

trait EntityResolver:
  /** One answer per request, in the same order. Called once per round of phase 1. */
  def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution]

final class ReferenceRequest(
    val declared: ClassDescriptor[?],     // the class the position declares
    val actual: ClassDescriptor[?],       // the class the document asks for: declared, or the subtype its type key names
    val id: Any,                          // decoded by the identity's form (6.8)
    val held: Option[AnyRef],             // the object the target holds under this identity at this position, if any
    val owner: Option[AnyRef],            // the object whose property this is; None while the owner is being created
    val property: Option[LogicalProperty[?]],   // None for an element of a collection at the root of a call
    val path: Vector[Any])                // the position in the document

enum Resolution:
  case Existing(value: AnyRef)            // use this object; it is merged into where view and access control allow
  case New                                // create it, with this identity
  case Refused(reason: String)            // the problem `reference-refused` at the path

object EntityResolver:
  val contained: EntityResolver           // Existing(held) if the target holds it, else New; nothing is loaded
  val none: EntityResolver                // Existing(held) if the target holds it, else Refused
```

Rules:

1. **Every identity passes**, also one the target already holds at that position (`held`). The old mapper says "even an unchanged ID goes through the application's authorization boundary" **(src)**; an application that wants to check again whether the caller may still reference the object can.
2. **The root is not resolved.** The caller supplied it; a different id in the document is `identity-mismatch` (6.8).
3. **An object without an identity is not resolved.** At a position of an identified class it is new, as in the old mapper.
4. **The resolver decides between "existing" and "new".** The old loader could only load or refuse, so an id always meant an existing entity. With ids assigned by clients (ORM 3.3; the browser's models) an unknown id can be a new object. Only the application knows which of its types may be created through a document, so the answer is the resolver's.
5. **In bulk.** A round passes all pending requests at once, so that an application can load each type with one query; the old loader is called once per id. Identities below a resolved object are requests of the next round. The application's documents need few rounds **[A]** (A-J8).
6. **The contract is checked**, as today **(src)**: `Existing(v)` must be an instance of the position's declared class and carry the requested identity, and there is one answer per request. A resolver that answers otherwise has a fault; that is an `IllegalStateException`, not a problem of the document. An object of another class than the document's type key names is the problem `type-change` (6.7), not a fault of the resolver (F-J3-4).
7. **Per request.** A resolver belongs to a session and a caller. It reaches the mapper as a request-scoped bean behind a CDI proxy, or through `mapper.withResolver(r)` (15.1).
8. **Synchronous.** On the JVM a resolver blocks. On Node.js the ORM's resolver suspends under JSPI (ORM Q-O5, 10.1.2): **[D]** (the ORM's XR-O1, decided 2026-12-08 as recommended) a resolver may suspend between rounds, inside phase 1, and never in phase 2, which calls no resolver and runs its writes in one batch. The mapper needs no asynchronous entry point: R-J13 does not occur, and A-J10 is not needed for 1.0.
9. **One object per class and identity in a call.** **[D]** The owner decided Q-J16 on 2026-12-06 ("Ja, hört sich sehr gut an, genauso bauen"). Every place of an identity still goes to the resolver (rule 1). The places of one class and identity are one object: the object an answer names as existing, also at a place of the same round that the resolver answered `New`; otherwise the object the first `New` creates. A later place decodes only the names that none of the places already decoded into the object gives, so that it adds what they lack and plans nothing twice. A place below the root that names the root's identity is the root. The places must agree: objects on the names both give, arrays element by element and of the same length, values by equality. A place that gives a value an earlier place gives otherwise is the problem `identity-conflict` at its path, whose message and parameter `first` name the earlier path, and nothing is written. A new object's `required` waits until every place of its identity is decoded. New objects that refer to each other through properties written after construction are constructed: the cycle closes on an object once its constructor has run. A cycle through constructor parameters cannot be constructed; it is the problem `cycle`. Two limits: an identity that one round created and a later round's resolver answers `Existing` is `identity-conflict` too, because the created object cannot be withdrawn (with `contained` this happens where the target holds the identity only below another identity); and a resolver that answers two different objects for one identity gets both, each merged into on its own **[V]** (E-J6, `merge-identities`). The old mapper loaded each place through its `EntityLoader`, so that a store with one instance per id gave one object, and created nothing. **[V]** (E-J30) A later place is compared with what the earlier ones give together, not with each of them, so that a document with n places of one identity (the lines of an order that name one article) costs n and not n².

10. **The access control's turn after each round** **[V]** (J5b, E-J9; 11.6, points 2 and 5). After a round's answers and before any object of the round is asked about, the mapper calls `AccessControl.found` with each object the round answered `Existing`, as a `Found`: the object, its request and what the call reaches below its place (`Found.reach`). The default does nothing; the policy's bridge loads the facts those objects need. A resolver should answer `Existing` for a type whose owner the policy derives from its holder (PP 5.5) only where the position holds the object (`held`), and refuse or create elsewhere; the policy does not widen an owner through an answer in any case, since an inherited owner follows containment as it was before the call.
11. **An object a round answers may hold collections that are not loaded** **[D]** (the ORM's XR-O3, decided 2026-12-08 as recommended). The mapper reads those the document names in the object, after the round, in phase 1 (9.1); it reads none the document does not name. **[V]** (E-J12) In `merge-loading` a library's document names a shelf that the resolver answers: a document with the shelf's name only loads nothing; one with its labels loads them after the round and before `prepare` returns; its books are never loaded.
12. **A reference is a request too** **[V]** (1.1, E-J14; 8.4). Its identity is asked in the same round as the identities beside it, with `held = None`; the answers differ from an object's: `New` is `reference-not-found` and `Existing` may be a reference to the requested identity, which accepts it without loading the target. Whether a caller may point at a target is the resolver's to decide, as for every identity (rule 1); the access control's turn (rule 10) is not taken for a reference's target, which the call neither reads nor writes. An unchanged reference is no request (9.2, refinement 1), so a document sent back as written asks nothing.

**[V]** (E-J6) The rounds, the requests' fields, `held` for an identity the target holds, the answers and the contract are scenarios of the conformance program (`merge-references`, `merge-rounds`): an order's lines and their articles take two rounds of one call each. Phase 1 resolves references before anything is written; the old mapper loaded them while it wrote (decision 2 of the J3 report).

Who answers how:

| Environment | Resolver |
|---|---|
| The browser; services that map DTOs only | `EntityResolver.contained`, the default |
| Today's application on Hibernate | The successor of its `referenceLoader`: `EntityManager.find` per type, `ReferenceAccess.canReference`, otherwise `Refused`; for the child types it lets clients create, `New` |
| ORM draft 0.2 | The ORM's integration: an owned entity is `Existing(held)` or `New`; a root is loaded through the session, with the application's authorisation, or `Refused` (XR-J4) |
| The ORM with 1.1's references | The same; a `Ref`'s identity is loaded and authorised as a root's, or accepted without loading as `Existing(Ref(id))`, which the ORM's authorisation decides (8.4, XR-O4) |

### 9.5 Collections and maps

The frame is fixed **[D]** (Prop. 13.5): match incoming elements to existing ones, merge matched ones in place, create or load the others, compute the resulting sequence and call `setAll` once. How elements are matched is the mapper's **[P]**:

| Elements | Matched | Then |
|---|---|---|
| Identified objects | by identity, through the resolver | matched ones are merged in place; the others are what the resolver answers |
| Embedded objects that can be merged into | by position | merged in place; further ones are created; surplus ones leave |
| Values: strings, numbers, enums, immutable classes, codec values | not at all | decoded anew; `setAll` finds the minimal steps by equality (Prop. 7.4) |

* **A document states the whole collection.** An element it does not list leaves the collection. Operations on a collection (add this, remove that) are not expressible in a plain document and not offered **[U]**.
* **The result is in the document's order**, for lists. Because it consists mostly of the existing elements, `setAll` reports only real insertions, removals and moves; an element merged in place reports its changes as its own properties' events **[D]** (Prop. 13.5).
* **Sets**: identified elements by identity, values by equality. Embedded mutable objects in a set have no stable counterpart and are replaced. A set holder keeps the elements it keeps in place and appends new ones in the document's order (Prop. 7.5), so a document that only reorders a set changes nothing, and the plan says the order the holder will have **[V]** (F-J3-1). **[D]** The owner decided Q-J15 on 2026-12-06 ("Ein Set hat doch keine Reihenfolge?"): a set has no order, and the holder's order stays. The old mapper replaced the set and took the document's order.
* **Maps**: by key. A key that exists is merged into or replaced by 9.2's rules, a new key is added, a key the document does not list is removed; one `setAll(entries)`.
* **Plain immutable collections** (`var tags: Seq[String]`) are matched the same way and written by one `set` of the new collection, or not at all if it equals the current one.
* **The same identity twice** in one array is `duplicate-identity`. At places outside one array, the places of an identity are one object, and they must agree (9.4, rule 9; F-J3-3, Q-J16).
* **What a document costs** **[V]** (1.0.1 and 1.1, E-J30): reading costs in proportion to the document, whatever its values are. A plain set is an insertion-ordered set of its own (`OrderedSet`), since a `ListSet` is built in n²; a map's superseded entries are found in one pass. A hash code is the sender's choice, so the mapper finds its document's values by tables whose slots depend on a random factor, and counts the comparisons of different values that share one hash code: after ten million in a call (4,500 values of one hash code in one collection) the call ends with the problem `hash-collisions` at the document's root. An application's class whose instances all have one hash code stays usable within that bound. The bound also holds for the hash tables that a set or map holder and the application fill with the values afterwards. Their slots depend on no random factor: Scala's and Java's take the low bits of `h ^ (h >>> 16)`, so a sender can also choose values of different hash codes for one slot. The mapper therefore counts, for a set or a map of 1,024 values or more, the steps such a table would take past them, eight for one comparison, against the same ten million: 12,600 values for one slot.

### 9.6 Phase 2 and relations

**[P]** Phase 2 runs the planned writes in the plan's order inside one `Property.batch`: the document's order within a round, the properties of objects reached through an identity in their round. It writes the planned properties and nothing else.

**[R]** The mapper sets no other side of any relation, under any answer to Q-J1. What happens to the other side is not the mapper's doing:

| Answer to Q-J1 | The other side | What the mapper notices |
|---|---|---|
| (a) A relation feature in Property | Property changes it with the write | Nothing in phase 2. In phase 1: relation writes of new objects are deferred (9.3), and constraints on the other side are not validated before the write (10.6) |
| (b) No inverse members | There is none | Nothing |
| (c) The ORM | Consistent after the ORM's load and save, not in between | Nothing |

**[D]** The answer is (b) (2026-12-08): a relation has one side, and the other is a query. For 1.1 the owner refined it to (b) with (a′), the way from an owned child to its owner as an `@Owner` member (20.3.1, 21.4); Property's hook sets it (the ORM's XR-O5), and the mapper still sets no other side and never reads that member (XR-O6).

No migration period on Hibernate entities is planned (Q-J5, answered no). Should one ever be needed, the code the old mapper has today (`synchronizeBidirectionalRelations`, `disconnectToOne`) moves into the application's glue, which runs it after `apply()` over the applied changes (9.7), with the JPA knowledge it has and the mapper no longer does.

### 9.7 The prepared change

**[P]** `PreparedChange[T]` is phase 1's result as a value. The application has 174 uses of its predecessor: a resource method receives it, checks its preconditions and applies it.

```scala
final class PreparedChange[T]:
  def target: T
  def problems: Problems                    // empty: it may be applied
  def notes: Vector[Note]                   // input the rules ignored: path, code, reason (9.2); objects not placed (9.3)
  def changes: Vector[PlannedChange]        // per object and logical property: the value now, the value planned
  def created: Vector[AnyRef]               // the objects phase 1 created and a planned write places
  def rounds: Int; def requests: Int        // the resolver's rounds and the identities put to it (9.4, A-J8)
  def isEmpty: Boolean                      // the document asks for nothing the target does not already hold
  def orThrow(): PreparedChange[T]          // throws JsonMappingException if there are problems
  def apply(): Applied[T]                   // phase 2; a second call is an IllegalStateException

final class Applied[T]:
  def target: T
  def changes: Vector[PlannedChange]        // the planned changes, now made: before the old value, after the new one
```

* **The planned changes are data.** An application can look for the `version` the client sent, authorise a change of state, write an audit record, or build the command an ORM wants. ORM draft 0.1 describes a sparse command as "expected version plus explicitly changed fields and relation operations"; `changes` is that list, in the mapper's terms (Q-J6).
* **`isEmpty`** lets an application skip a save and a version increment when a client sends back what it received.
* **Staleness** (R-J4). A plan is computed against the state phase 1 saw. Before its first write, `apply()` checks, for every planned property, that the current value is still the one phase 1 saw and that the property is not bound now; if not, it throws `StaleChangeException` and writes nothing. A prepared change belongs to the thread that prepared it and to one unit of work (Prop. 16).
* **[V]** (E-J6) `merge-stale` shows a property changed or bound since phase 1, a second `apply()`, and a write meanwhile that leaves the value phase 1 saw, which is no staleness. A `PlannedChange` prints as one line, `/home/city scalar: "Berlin" -> "London"`, the same on every platform.

### 9.8 Typed partial documents

**[P]** `Patch[T]` is the successor of `JsonPatch[T]` (4 uses, in MCP tools): a document that has been checked against the binding of `T` without a target and without the resolver. `mapper.patch[T](json, view)` checks names, forms, the view and what can be known without an object; it throws `JsonMappingException` with the problems, or gives a `Patch[T]`. Later, `mapper.prepare(patch, target)` does the rest. A patch has a JSON form, which is its document, and a schema, `schema[T](view, SchemaFor.Update)` (13.1). **[V]** (E-J6) Without a target, `patch` checks names, forms, type keys, the view and whether a property is bound for input, with the mapper's rules; at a polymorphic position without a type key a key is known if a candidate class knows it. Whether a value may be written to an object, and whether it equals the current one, is decided by `prepare(patch, target)` with the rules of that call.

---

## 10. Validation

> **Q-J11 is decided** **[D]**: on 2026-12-06 the owner accepted validation per written object ("@Valid brauchen wir ja nicht, weil der Mapper ja eh den kompletten baum durchgeht"). This section revises the wording of Val. 9.5. J4 implemented and verified it on all targets **[V]** (E-J7, `docs/j4/report.md`).

### 10.1 What is validated

**[D]** (ADR-J08, Q-J11) **[V]** (E-J7) Every object the document writes into or creates, and nothing else:

| Object | Call | Covers |
|---|---|---|
| An existing object with at least one planned write | `validateChanges(o, changes, Affected, groups)` | The changed properties' constraints, and every cross-property constraint that depends on one of them (Val. 5.9) |
| An object phase 1 created and the plan places | `validate(o, groups)` | All its constraints |
| A value phase 1 rebuilt (6.6) | `validateChanges(v, given, scope, groups)` | The constraints of the properties the document gives it |
| A root the caller declared new (`MergeOptions.newTarget`) | `validateChanges(root, changes, All, groups)` | All its constraints, with the changes pending; also when the document changes nothing |

Each call is made **without cascading**: the mapper's walk of the document is the cascade. An object the document does not touch is not validated, however it is reached; stored data that is invalid does not block an unrelated update, which is the intent of `Affected` **[D]** (Val. 9.5).

Compared with the old mapper this keeps the coverage, since every object written into is validated whether or not a `@Valid` leads to it, and adds two things: cross-property constraints, which `validateValue` could never evaluate (Val. 2.5), and missing required properties of a new root, which only JPA's validation before persisting caught.

An object that phase 1 creates and the plan does not place (9.3) is not validated, and a document that changes nothing makes no call. The calls are made in the order phase 1 met the objects, in pre-order of the document.

**Violations beside other problems** **[V]** (E-J7, F-J4-1). The calls are made also when phase 1 found other problems, so that a client learns everything wrong with a document at once, as the old mapper reported decode errors and violations together. The plan is then made from what can be realized. Three rules keep a constraint from judging a state the document does not describe:

1. **An object with a problem at one of its own keys is not validated**: a decode problem at a key of the object (a type mismatch, `null` where it is not allowed, a strict rule's problem, an unknown key under strict rules) or a value that cannot be realized. The document's other objects are validated: a type mismatch in a line does not hide a violation of the order.
2. **A new object that cannot be built** (a missing required value, a failed constructor, a part that cannot be built) is not validated, and neither is any object that holds it.
3. **A problem anywhere means nothing is written**, as before: the target is not returned and the plan is empty (9.7).

Without a validator a call with problems ends before the plan, as in J3, and phase 1 collects nothing for validation: only a call with a validator does, and only it indexes existing objects by identity. B-J2 holds on average after J4 (18.2).

### 10.2 The changes of one object

The map the mapper passes is keyed by member names, which is what Validation's engine looks up **(src)**; the values are the logical values as the factory's `ValueAccess` would read them after the write: the value of a scalar, a `Vector` of the resulting elements of a list or set holder, a `VectorMap` of a map holder's entries, as `PropertyValueAccess` reads holders **(src)**. The core passes them through its SPI as plain values (15.3), in the plan's order; the validation module makes each a `Change.Set(v)` **[V]** (E-J7). `Change.Merge` is not used: a nested object that is merged in place has a call of its own.

The application's `ValidatorFactory` must read holders as logical values, `valueAccess(PropertyValueAccess.default)` (Val. 9.3), as every validation of property models must.

### 10.3 Why not one call with a change tree

Val. 9.5 describes the alternative: decode the document into one tree of `Change.Set` and `Change.Merge` and call `validateChanges` once, on the root. Reading the engine shows three things that this cannot do **(src)**:

1. **It follows `@Valid` only.** `Engine.visit` cascades into a property only if the property carries `@Valid`, as Jakarta does (Val. 6.3). A `Change.Merge` below a property without `@Valid` registers an overlay that nothing reads: the nested object's changes are not validated. The old mapper validates every bean it writes into **(src)**; the application has 32 `@Valid` on 139 mapped classes (E-J2).
2. **`Change.Set` validates the new value whole**, in its present state. For a collection the tree says `Set(sequence)` (Val. 6.1). An element that is merged in place is then validated as it is *before* the write, because its pending changes have no overlay. And an existing object that a `@Valid` property newly refers to is validated whole, so that stored data can block the update after all.
3. **The tree has no form for "this element, merged"** (gap G4).

Calls per object have none of these problems and need no tree. They need one thing: that a call reports only its own object. Otherwise an object under a `@Valid` property is reported twice, and finding 2 returns through the cascade. A call that does not cascade does that, and since J4 so does a filter on the violations (below).

**Validation already offers it** **[V]** (E-J3, F-J5). Its factory builder takes a `TraversalPolicy` (`traversal(policy)`), and a policy whose `isCascadable` answers `false` stops every cascade. The application builds the mapper's validator that way; the mapper's validation module supplies the policy, `NoCascade`, and a builder step that applied it until 1.1 (F-C4-7, below). J0 reproduced all three findings above on Validation's published engine with it and changed nothing in the engine. What is left of the request **XR-J1** is a convenience: a non-cascading validator derived from an application's existing factory, beside `withLocale` and `withFailFast`, so that both share one catalogue and its settings (16.2).

**If the application passes a cascading validator** nonetheless, the mapper makes the same calls with it. **[V]** (E-J7, F-J4-2) The validation module keeps of each call's violations those whose `leaf` is the validated object itself; Validation's engine names as `leaf` the object a constraint was evaluated on **(src)**. A violation the cascade finds in another object is dropped: if the document touches that object, its own call reports it; if not, it is not validated. This makes the fallback exact, the second half of finding 2 included: J4 runs the four documents of the findings with a cascading factory and gets the problems of `NoCascade`. Draft 0.6 expected that half to stay inexact. One condition remains: the factory unwraps the object it is given before validating it, so its unwrapper and the mapper's must agree (16.2, R-J3). `NoCascade` saves the cascade's work. **[V]** (1.1, E-J28; the Anjunar Stack's F-C4-7) `forMapper` no longer installs it (15.2): a factory built with it also serves calls outside the mapper, a test's or a tool's, and with `NoCascade` such a call missed the violations of nested objects without a word. The mapper's results are the same, as above. The cost is the cascade's work: an object the document creates is also validated by the call on each created object above it along `@Valid`, as with the factory under CDI (16.3). A factory that serves the mapper alone adds `traversal(NoCascade)`; one whose models are the ORM's sets the ORM's traversal policy, which never loads and never follows a reference (ORM 8.3).

Draft 0.1 considered a `TraversalPolicy` that the mapper switches for the duration of its calls, through hidden state per thread. J0 showed that none is needed: the policy is fixed when the factory is built, and the mapper's validator is a factory of its own.

### 10.4 Names and paths

* **Paths.** A call's violations have paths from the validated object. The mapper puts the object's position in the document in front, which it tracks for decoding anyway: `["lines", 2]` and `["quantity"]` give `["lines", 2, "quantity"]`.
* **Names.** The mapper offers a `PropertyNameProvider` that answers with JSON names (6.3). It is installed on the factory, so that paths name what the client sent, also for violations of an explicit `validate` elsewhere **[D]** (Val. 7.2, 9.5). The provider depends on the mapper's configuration only, so the builder hands it out before `build()` and the factory can be built first (15.2). **[V]** (E-J7) The core's builder offers `memberNames`, which answers from the bindings of the mapper it has built last. Before that, and for a builder that is never built, it answers from a preview of the builder's configuration as it is at the call, made anew once the configuration has changed **[V]** (1.1, E-J26; the Anjunar Stack's F-C4-3): 1.0 answered there with the member's own name, so a validator that ran before `build()`, or a factory given a builder that was never built, named members where the client sent JSON names. The preview's bindings are lazy, so it costs what the names asked for cost; before `build()` the names are for the thread that configures the builder, as the builder is. A member that is not bound keeps its own name; the validation module adapts it as `propertyNames`. A `@JsonProperty("e_mail")` and a snake-case naming strategy appear in violation paths, also for a call on the factory that does not go through the mapper.
* **JSON form.** A violation is one of the document's problems (14.3), in the form Val. 7.3 fixes.

### 10.5 Groups, scope, locale

**[V]** (E-J7) `MergeOptions.groups` (`withGroups`) passes validation groups; without them `Default` applies. `MergeOptions.scope` (`withScope`) can ask for `ValidationScope.All` on existing objects, "for a mapper policy that wants it" (Val. 9.5). `ValidationScope` is the core's own enum, with the cases `Affected` and `All`, so that the core does not depend on Validation (4.1); the module maps it to `ChangeScope`. Messages use the validator's locale; under CDI that is the request's (Val. 9.4).

### 10.6 Limits

1. **A rule that reads into another object** sees that object as it is before the write, if the same document changes it (R-J11). Validation has the same limit for live validation: "a change inside a dependency's value does not trigger re-validation" (Val. 5.9). A rule should depend on its own object's properties; what a nested object requires is the nested object's constraint.
2. **The other side of a relation** changes with or after phase 2 (9.6) and is not validated by the mapper.
3. **Validation does not load** (Val. 9.6). A check that needs the database is the application's, between `prepare` and `apply`.

---

## 11. Access control

> **Revised against the Property Policy's architecture** (draft 0.10 of this document). The policy is designed on paper and reviewed independently (`scala-ee-property/docs/policy/ARCHITECTURE.md`, draft 0.4, cited "PP"; its review E-PP3), and since built (its phases PP1 to PP3); the bridge runs against it (J5b, draft 0.12, E-J9). This section fixes what the mapper asks, as an SPI, and what it does for the policy's bridge (11.6, the policy's XR-PP1). The rule model is the policy's and is not restated here.

### 11.1 The SPI

**[P]** (ADR-J07) The mapper evaluates no rule. It asks, per object and per property, whether the current caller may read or write:

```scala
package com.anjunar.scalaee.json.mapper.spi

trait AccessControl:
  /** The access to the root object of one call. */
  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess
  /** The objects one round of the resolver found, before any of them is asked about (11.6, point 2; J5b). */
  def found(objects: Seq[Found]): Unit = ()
  /** A turn before the first decision of a call: its root, its reach, its kind (11.6, point 9; since 1.1). */
  def prepare(root: Any, reach: Reach, call: CallKind): Unit = ()
  /** The same where loaders answer through a `Future`: what the glue awaits, through `JsonMapper.prepareAsync`. */
  def prepareAsync(root: Any, reach: Reach, call: CallKind): Future[Unit] = Future.unit
  def preparesAsync: Boolean = false

enum CallKind:                       // since 1.1
  case Write                         // `write`: the value written
  case Merge                         // `prepare`, `merge`, a patch's `prepare`: the existing target
  case Create                        // `prepareNew`, `read` (no root), a merge into a target declared new (the target)

final class Found:                   // made by the mapper
  val value: AnyRef                  // an object the resolver answered `Existing` for
  val request: ReferenceRequest      // its place (9.4)
  def reach: Reach                   // what the call reaches below that place (11.6, point 3)

trait ObjectAccess:
  def mayRead(property: LogicalProperty[?]): Boolean
  def mayWrite(property: LogicalProperty[?]): Boolean
  /** The access to an object reached through `property` of this one: a nested object, an element, a map's value.
    * For a new object `value` is `null`: phase 1 asks before the constructor runs, because the answer decides which
    * fields of the document the new object may take, constructor arguments included. This access is then its context.
    */
  def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess

enum ObjectState:
  case Existing            // it existed before this call
  case New                 // created in this call, or declared new by the caller (9.3)

object AccessControl:
  val permitAll: AccessControl       // every read and every write; allocates nothing
```

Why this shape:

1. **Two levels, because rules need facts about the object.** The owner rule of the policy pilot first finds out whom an object belongs to and then looks up a rule per property (`ownerOf`, `entry`) **(src)** (E-P64). `ObjectAccess` is that first step, done once per object; `mayRead` and `mayWrite` are lookups.
2. **`nested` carries the walk's context.** "Objects nested in it belong to the same owner" (the pilot's `ownedBy`): the owner is passed down the walk **(src)**. The mapper does not know what an owner is. It asks the parent's access for the child's and hands on whatever that is.
3. **`ObjectState` is the one fact only the mapper has.** A rule such as "an administrator may set this while the object is new" (`AdministratorCreateRule`, today `version == -1`) needs to know which objects this call creates.
4. **The currency is the engine's.** The policy keys its rules by one-step paths per type, and the mapper asks it with "the one-step path of the type it is at" or with a node of a tree the policy compiled from its paths **(doc)** (Prop. 23.5, 23.7; proposals there). `PropertyModel` and `LogicalProperty` are what both sides already hold; no path is built per node (Prop. 23.8).
5. **No caller in the signature.** An `AccessControl` is bound to a caller by whoever supplies it; the mapper never sees an identity, a role or an owner.
6. **No JSON in the signature.** Names, forms and views are the mapper's. The policy stays usable by forms and other API layers through its own API (Prop. 23.5).
7. **A turn before the call, so that no glue prepares** (since 1.1, 11.6 point 9). A decision never loads (PP 7); what a call needs is loaded before it, from the call's root and reach. Only the mapper holds both at once (the glue knows the root, the mapper the view's reach), so it hands them over itself. Where loaders answer through a `Future`, a synchronous call cannot wait for them: the glue awaits `JsonMapper.prepareAsync` first, and the call's own `prepare` finds nothing left.

What the answers mean:

| Answer | Output | Input |
|---|---|---|
| `mayRead(p)` is false | `p` is not written | the key is treated as unknown (9.2, refinement 2); **[V]** if `mayWrite(p)` is true and `p` holds no objects and is not the identity, the value is planned without a comparison with the current one (Q-J18, decided by the owner on 2026-12-06; built in J5b, E-J9) |
| `mayWrite(p)` is false | — | the cases of 9.2: ignored and noted, or `denied` |
| `mayWrite(p)`, `p` a scalar or a plain member | — | the value may be set; for a nested object: it may be replaced by another |
| `mayWrite(p)`, `p` a list, set or map | — | elements may be added, removed, replaced and reordered |

* **Changing a nested object needs its holder's write grant, then its own.** **[V]** As built (J3), a property that holds objects and may not be written is compared with its current value under the same view and not decoded (9.2, refinement 1), so nothing below it changes, as in the old mapper **(src)** (`Reader.scala`, `BeanDeserializer.scala`). Where the holder may be written, every property of a nested object or an element is asked of that object's own `ObjectAccess`. Drafts up to 0.9 said here that the holder's grant was not needed, which contradicted the build; the policy's review found it (PP F19). So the grant to edit a post's comments through the post is also the grant to add and remove them; what a new comment may contain is still asked of its own access, and a reference to an existing one still goes to the resolver (9.4). Whether 1.0 should separate the two was Q-J17; **[D]** the owner decided on 2026-12-06 ("Alles ja so..."): no, as built.
* **Immutable values need both**: the value's own properties are asked, and because a change rebuilds the value (6.6), the property that holds it must be writable too.
* **A codec's value is a leaf** (6.5): the property decides, nothing is asked below.
* **No element is hidden** **[U]**. A collection the caller may read is written with all its elements, each with the properties the caller may read of it. The application's rules are per property today **(src)**; filtering rows is a query's work.

### 11.2 Where it is asked

For every bound property, in this order: the binding (6.2), the view (7.2), the access control. So a view never widens what a caller may see, and a property the binding excludes is never put to the access control at all.

* `root` is called once per call, `nested` once per object the walk enters, `mayRead` or `mayWrite` once per property that binding and view let through.
* The identity is a property and is asked like any other. The type key is not a property: an object that is written at all says what it is.
* The resolver comes before the access control for objects a document references (9.4): first the application decides whether the caller may reference the object at all, then the access control decides which of its properties the document may change.
* `permitAll` answers with one shared object. A policy can keep its `ObjectAccess` values per type and context; whether the bridge allocates per object is measured (B-J3).

* **The resolver's rounds** (9.4): objects a round finds are not in the graph the access control saw before the call. **[V]** The mapper gives the access control a turn after each round, before it asks about any object of that round, so that the policy's bridge loads their facts in one batch (11.6, point 2; 9.4, rule 10; J5b, E-J9).

**The default for a property without a rule is the access control's, not the mapper's.** `permitAll` permits. The policy is closed: a property no rule mentions is refused, a type may state a default for its own properties only, and a bound class the policy does not cover is reported at startup **[D]** (PP Q-PP2, decided 2026-12-06; PP 5.7, 11.2). The old mapper's default was visible and not writable **(src)**. With bindings that no longer need an annotation (6.2) this answers R-J6 on the server: nothing is exposed by omission. The client runs `permitAll` (11.4).

### 11.3 What the mapper needs from the policy

Requirement **XR-J5**, to the Property Policy when it is designed. The pilot (193 lines, E-P64) covers the first three.

| # | The policy provides | Why | Pilot |
|---|---|---|---|
| 1 | Rules per type, inherited along `baseTypes`, applied wherever an object of the type appears | The entities' inherited members (`id`, `version`, `created`, `modified`) are declared once today (`AbstractEntitySchema`) | yes |
| 2 | The owner, passed down the walk | The owner rule `ManagedRule` | yes |
| 3 | Every path resolved when the policy is built, so that a wrong one fails the start (R-P14) | The schema classes fail at compile time today | yes |
| 4 | An `AccessControl` for a caller: `policy.accessFor(identity)` or its CDI form | 11.1; the bridge module | no; `mayRead(identity, model, name, owner)` is close |
| 5 | Rules that depend on the object's state | "Written only while new" | no |
| 6 | Rules that read data of the object or of the caller | Per-user visibility settings (`ManagedRule`, 2.2) | no: a rule sees the identity and the owner only |
| 7 | A stated default for properties without a rule, and a short form for "everything of this type" | 11.2; 1,440 members are mapped today | closed by default, no short form |
| 8 | A check against bindings: a bound property that no rule mentions is reported at startup | Opt-out binding must not expose by omission (R-J6) | no |
| 9 | A description of what a caller may write on an object, as data | The client's meta-model (13.3) | no |
| 10 | Answers without allocation per property | B-J3 | — |
| 11 | Per-user visibility as data: the owner sets per property "visible to all" or "shared with these users"; the owner always sees, a stated default applies without a setting (public for `nickName` and `image` today), an anonymous caller sees only what is public; the settings of one request loaded at once | **[R]** the owner's requirement of 2026-12-06, "auch eine ManagedProperty wie im anjunar stack backend": `ManagedProperty`, `ManagedRule` and the per-request `ManagedVisibilityContext` on `User`, `UserInfo`, `Address` (2.2) | no |
| 12 | The same visibility rule as a predicate for queries, so that a search cannot find by what the caller may not see | `ManagedVisibility.visibleTo` in the application's search criteria; the ORM's queries (16.4) | no |
| 13 | What the owner may change about a property's visibility, as data, for the client | The application's schema gives the owner a link to the setting (`SchemaHateoas`); the client's meta-model (13.3) | no |

**Answered on paper** (PP 2.5): rows 1 and 7 in PP 5.3 and 5.4 (grants, inheritance, a type's `default`); 2 in 5.5 (owners, along containment only, F10); 3 and 8 in 5.7 and 11.2 (`coverage`); 4 in 6.1 and 11.2 (`PolicyAccess(session, mapper)`); 5 in 5.2 and 5.6 (`whileNew`); 6 and 11 in 7 and 8 (facts loaded per call, managed visibility); 9 and 13 in 8.4 and 10 (`describe`, `SettingRef`); 10 in 6.2 and 15; 12 in 9 (the same rule as a query condition). The policy is built (its phases PP1 to PP3), and J5b asks it through the mapper (11.6, E-J9): rows 1 and 2 (`policy-holder`, `policy-write`), 3 and 8 (`policy-startup`), 4 (`PolicyAccess`), 5 (`policy-merge`, `policy-rules`), 6 and 11 (`policy-write`, `policy-rounds`); the application's rule classes in `policy-rules`. Rows 9, 12 and 13 are the policy's own and the glue's (J6).

The bridge `scala-ee-json-mapper-policy` implements `AccessControl` on the policy and nothing else (11.6). The mapper's API is not frozen before the bridge has run against the real policy **[A]** (A-J11): A-J11 holds on paper for the owner passed down, "only while new" and rules that read data (PP 11.2, point 1); **[V]** J5b verified it against the policy as built, with the SPI of 11.1 unchanged but for `found` (E-J9).

### 11.4 The frontend

**[R]** "In the frontend we do not need the policy (not sure)." **[D]** The owner decided Q-J4 on 2026-12-06 ("Wir brauchen noch einen Modus in dem alles erlaubt ist damit wir im client auch den mapper nutzen können, dort brauchen wir aber keine policy"): the client's mapper runs with everything allowed and without a policy. That mode is the mapper's and is built: `JsonMapper.permitAll`, or a mapper built with `.access(AccessControl.permitAll)`, every read and every write, one shared object, nothing allocated (15.1, B-J3); under CDI the application produces `AccessControl.permitAll` as its access-control bean (16.3). It is written out where it is chosen, since no mapper is built without naming its access control (6.2). Neither the policy nor its bridge is on a client's class path, and the policy gets no mode that permits everything: a client that needs no policy links none (the Property Policy's architecture, `scala-ee-property/docs/policy/ARCHITECTURE.md` of 2026-12-06, 2.6 and RQ12). The reasons, as recommended:

* **Output and input are already decided on the server.** What the browser receives is what its caller may read; what it sends is checked again. A policy in the browser would protect nothing.
* **What the browser needs is knowledge, not enforcement**: which fields to offer, which to disable. Today the server sends it with the data (`$links`, the schema of `SchemaHateoas`). Section 13.3 proposes its successor.
* **Rules in the browser would need their inputs there**: the caller's roles, the owners, the per-user visibility settings of other users. Shipping those is a decision about data, not about the mapper.

The SPI does not prevent the other answer: if the policy is built for Scala.js, its bridge is too.

### 11.5 The caller

A mapper is immutable and shared (15.1); the caller changes per request. Two ways bring the two together:

* **Under CDI** the mapper's `AccessControl` and `EntityResolver` are beans. If they are request-scoped, the application-scoped mapper holds their client proxies, and every question reaches the current request's instance. Such a bean follows CDI's proxy rules, as a request-scoped `LocaleResolver` does for Validation (Val. 9.4): both SPIs consist of `def`s only. **[V]** (E-J8) A request-scoped access control made by a producer from the request's user or written as a `final class` with a cache, and a request-scoped resolver class, answer per request on every platform; the mapper itself is `@Singleton` (16.3); outside a request the mapper's call fails with CDI's `ContextNotActiveException` (A-J9).
* **Without CDI** `mapper.withAccess(access)` and `mapper.withResolver(resolver)` give a mapper for one caller. A derived mapper shares the bindings and the compiled views; deriving one allocates one small object.

### 11.6 The policy's bridge, and what it needs of the mapper

The bridge is phase J5b, built (`docs/j5b/report.md`, E-J9), and lives in this repository, module `scala-ee-json-mapper-policy`: `PolicyAccess(session, mapper)` is an `AccessControl`; `root` and `nested` hand on to the policy session's methods of the same names, `ObjectState` maps onto the policy's state, and the backend's mapper is `mapper.withAccess(PolicyAccess(session, mapper))` or, since 1.1, the CDI bean with the access-control bean of `scala-ee-json-mapper-policy-cdi` (point 10, 16.3; PP 11.2). No method or parameter of the SPI of 11.1 changed for it in 1.0; 1.1 adds the turn before a call (point 9). The policy's review asks eight things of the mapper (PP XR-PP1, F1, F2, F3, F10, F12, F13, F19), and its CDI module (A-P3) the turn before a call (XR-PP-C2, row 9) and the access control as a bean (XR-PP-C1, row 10); the mapper answers each **[P]**:

| # | The policy asks | The mapper's answer | When |
|---|---|---|---|
| 1 | Write a property that may be written and not read, without comparing it with the current value (F1). Today refinement 2 drops such a key, so a password or a site's secret can never be set; the old mapper asked only `isWriteable` and the application has four such rules **(src)** | Yes, for a property that holds no objects (Q-J18): refinement 2 becomes "what the caller may neither read nor write does not exist"; a write-only value is decoded and planned without reading the current value, refinement 1 does not apply, the plan and `Applied.changes` carry no value before (`PlannedChange.undisclosed`, `before` is `PlannedChange.Undisclosed`), and only problems that do not depend on the stored value are reported (`type-mismatch`, `null-not-allowed`, `not-accepted`, `read-only`, `bound`, validation). A write-only property that holds objects, and a write-only identity, stay unknown: merging into the one would compare, and the other is matched, not written (9.4). Nothing is refused at startup, since whether a property is write-only depends on the caller. On output nothing changes | **[V]** J5b (`policy-merge`) |
| 2 | A turn after each resolver round, in which the bridge prepares that round's objects; on Node.js the asynchronous entry point (F2) | One method with a default that does nothing, called after each round before any object of the round is asked about, so that `permitAll` and other access controls are unchanged: `AccessControl.found(objects: Seq[Found])`, with the objects the round answered `Existing`, each with its request and its reach (point 3; 9.4, rule 10). The bridge groups them by reach and prepares each group with `Mode.Input`; this needs synchronous loaders. The asynchronous entry point stays A-J10's, decided with the ORM's Q-O5 | **[V]** J5b (`policy-rounds`); Node.js with A-J10 |
| 3 | The bounds of a call from the bindings: the view's paths, its narrowings for subtypes, `@JsonAlways` and everything below it (F3) | A public, read-only description of what a binding and a view reach, computed from the compiled view and the bindings the reader and the writer use (7.2, 6.9): `mapper.reach(view)` and `mapper.reach(tpe, view)` give a `Reach`, the root type and the member-name paths reached from it, or everything; the identity and `@JsonAlways` are reached with everything below them, collections are transparent. The bridge turns it into the policy's bounds (`PolicyAccess.bounds`), and `PolicyAccess.prepare(root, view, mode)` does both. Nothing of the policy is named in the core | **[V]** J5b (`policy-reach`) |
| 4 | The holder's write grant: which of 11.1 and the build is meant (F19) | The build: a holder that may not be written is compared and not decoded, so nothing below it changes; 11.1 is corrected (Q-J17) | as built; Q-J17 |
| 5 | A resolver answers `Existing` for a type that inherits its owner only where the position holds the object; the policy lists those types (F10) | A rule for resolvers, written into 9.4's contract as a recommendation (rule 10). The policy keeps inherited owners to containment as it was before the call (PP 5.5), so no answer of a resolver widens an owner | **[V]** J5b, 9.4 |
| 6 | When the reference SPI reaches a loaded target, it calls `nested` at the reference's position (F12) | Yes. The reference SPI is still open (16.4, R-J2); this is a condition on its design | with the ORM's integration |
| 7 | One `PropertyResolver` for mapper and policy, checked by the bridge (F13): decisions are found by the logical property's identity, which holds within one resolver only (Prop. 23.9) | `mapper.properties` is public; the builder takes one (`properties`), and under CDI a `PropertyResolver` bean is used by the mapper bean (16.3), so an application declares one bean for both. `PolicyAccess.check(policy, mapper)`, called at startup after `preload`, fails if they differ (`Policy.resolver`, which the policy made public for it) and lists the classes the mapper binds outside the policy's coverage (11.3, row 8). A session does not name its policy, so the check is the startup's and not each session's | **[V]** J5b (`policy-startup`) |
| 8 | Whether the access field of 13.3 carries `SettingRef`s, or links stay the glue's | The glue's: the field of 13.3 lists names the caller may write, from `mayWrite`; the owner's links to a setting are written by the application from the policy's `describe` (PP 10, Q-PP8). Reconsidered with the client phase J6 | J6 |
| 9 | `prepare` where the mapper's call is, so that no glue writes it: an optional turn of `AccessControl` before the first decision of `write` and of a merge, with the root, the reach and the kind of call, which the bridge implements, and an asynchronous variant that the glue (Scala EE JAX-RS's `JsonMapperFeature`) awaits on Node.js (XR-PP-C2, Property's `docs/policy/cdi-module.md` section 4; with JAX-RS's three points through the coordinator, 2026-12-08). Without it the glue needs the root and the view of every call and a bean per application over the bridge's `prepare` | Yes, additive (since 1.1, 16.8): `AccessControl.prepare(root, reach, call: CallKind)`, `prepareAsync` with the default `Future.unit`, and `preparesAsync`, all with defaults that do nothing; `JsonMapper.prepareAsync(root, tpe, view, call)` computes the reach as the call will (`reach`, kept per type and compiled view) and is what the glue awaits, `JsonMapper.preparesAsync` tells whether to. The mapper calls `prepare` itself after its arguments are checked: `write` with the value (`Write`), a merge with its target (`Merge`), a creation without a root and a merge into a target declared new with it (`Create`); never for `permitAll`, not for `track`. The bridge maps `Write` to `Mode.Read`, `Merge` to `Mode.Input`, `Create` with a root to `Mode.Input` and `State.New`, and loads nothing for a creation without a root (PP 8.2; the objects a new document names are `found`'s, point 2). What the access control throws, or its future fails with, is its own exception, unwrapped: not the document's fault, so no `JsonMappingException`. A glue that still prepares itself, as in 1.0, costs a second walk that loads nothing. A reach that selects nothing, a string's, a JSON tree's or a codec value's, is not taken to the session, by the turn, `found` or the glue's `prepare`: the session would walk nothing and load nothing, and under CDI it needs the request's caller, which a request no resource matched may not have (1.1, the stack move's F-C4-14) | **[V]** 1.1 (`policy-prepare`, `MapperSuite`; E-J23; E-J29) |
| 10 | The access control as a bean of Scala EE CDI, from the request's `PolicySession` bean, and `PolicyAccess.check` when the container starts (XR-PP-C1, Property's `docs/policy/cdi-module.md` section 4). In a library bean beside the mapper's CDI module, which requires exactly one `AccessControl` bean, it would collide with an application's own, so a separate artifact the application adds when it wants the policy | Yes, a new module (since 1.1, 16.3): `scala-ee-json-mapper-policy-cdi`, its extension `PolicyAccessExtension`. A synthetic request-scoped `AccessControl` bean, `PolicyAccess(session, mapper)` on the `PolicySession` bean and the mapper bean, behind `AccessControl`'s client proxy, which forwards point 9's turn; the session is Scala EE Property's `scala-ee-property-policy-cdi`'s or the application's, and one that every caller would share is a deployment problem. `PolicyAccess.check` with the one `Policy` bean when the deployment is validated, at the priority `LibraryAfter`, after the observers that preload (Scala EE JAX-RS's deployment, 9.4 there); its failure, no session, or no or a second `Policy` bean is a deployment problem | **[V]** 1.1 (`cdi-policy`; E-J24) |

Points 1 to 3 are the mapper's code in J5b and each a scenario of its conformance program; **[D]** The owner answered Q-J17 and Q-J18 on 2026-12-06 ("Alles ja so..."), as recommended, so point 1 is built in J5b and the policy's fallback is not needed. **[V]** J5b built points 1, 2, 3, 5 and 7 and verified point 4 against the policy (`policy-holder`); 6 waits for the reference SPI, 8 for J6 (`docs/j5b/report.md`, E-J9). **[V]** 1.1 built point 9 (`docs/v1.1/report.md` section 15, E-J23), and point 10 (section 16, E-J24).

---

## 12. Change tracking for clients

### 12.1 The need

The frontend mapper sends changed properties only (2.3): `serialize(model)` consults the old holders' `isDirty`. Scala EE Property has no dirty flag **[D]** (Prop. 6.7, Q-P18), and most members of the browser's models are plain `var`s, which have no events to derive one from (2.3). An object that says what changed since it was loaded has to be built on something else.

### 12.2 A baseline document

**[D]** (ADR-J10; Q-J8, decided 2026-12-07) **[V]** (J6, E-J10) The mapper compares a model with the document it agreed with last:

```scala
val tracked = mapper.track(post, BlogPost.full, always = View[BlogPost](_.version))
…                                   // the user edits; nothing is registered anywhere
if tracked.isChanged then
  val answer = http.put(url, tracked.changes)         // only what differs
  mapper.merge(answer, post, BlogPost.full)           // the server's state, merged into the same model
  tracked.reset()                                     // the present state is the new baseline
```

```scala
// JsonMapper: track[T](model, view), track[T](model, view, always), track(model, tpe, view, always)
final class Tracked[T]:
  def model: T
  def baseline: Json           // the model as a document when tracking began or was last reset
  def changes: Json            // what differs now, as a document that `merge` understands
  def isChanged: Boolean
  def reset(): Unit
  def view: View[T]            // 1.1: the view given, else the default (7.3), else View.all
  def always: View[T]          // 1.1: track's always, View.none where none was given
```

The baseline is `write(model, view ++ always)` restricted to the properties a document can write when it creates the object, and identities: what the mapper would never read back is not tracked (a computed holder, `@JsonIgnore(input = false)` and `(output = false)` members alike, an object a view does not select). `changes` writes the model again and compares the two trees along the bindings.

**[V]** (1.1, E-J21) A tracked model names its views, `view` and `always`, for a client that sends `changes` to a server preparing them under a view of its own: a changed property the server's view does not select is `not-accepted` there (9.2), a note under lenient rules, so the client compares before it sends. The server must select `view ++ always`. Asked by Scala EE JAX-RS (16.8, A-RS11 (3)).

### 12.3 The difference as a document

The result must mean the same to `merge` on the server as the whole document would (9.2, 9.5):

| Position | In `changes` |
|---|---|
| The root | Its identity and type key, the properties named in `always`, and what follows |
| A value that differs | The new value; `null` for a value that became `None` |
| A nested identified object, the same identity | Its type key, its identity and what differs below; left out if nothing does |
| A nested object replaced by another, or one without an identity in which anything differs | The new object whole, as the view selects it: an object without an identity has no counterpart a document could name, and a document states it whole as well |
| A list, set or map in which nothing differs | Left out |
| A list or set in which anything differs: an element added, removed, moved or changed | All its elements, because a document states the whole collection (9.5): an identified element as its identity and what differs in it, any other element whole |
| A map in which anything differs | All its entries, by the same rule |
| An inlined map in which anything differs | All its entries as fields; where none is left, the map's own name with `{}`, which input reads as its whole content (6.9). No whole document can empty an inlined map, whose missing keys leave it as it is: there the difference says more than the document |

* **A value written to another value and back is no change**, without any bookkeeping. The ORM draft chose a snapshot for the same reason (Prop. 14.3; ORM 4.3).
* **Nothing is registered**, so nothing has to be disposed, and plain members are tracked like holders.
* **`isChanged` is a question, not an observable.** A form that shows a live "unsaved" mark asks it from the listeners it has anyway.
* **The cost** is one `write` and one comparison per question, on the size of a form's model: 0.05 ms for a model with 100 embedded objects on Node.js, 0.3 ms with 1 000 **[V]** (E-J3; A-J5). As built (B-J7, E-J10): on an order form of twenty lines, 33 µs for `changes` with nothing changed and 72 µs with one value changed in a line on Node.js, 7 and 16 µs on HotSpot.
* **The difference walks the bindings**, not just the two trees. Only the binding says which keys are identities and type keys and where a collection must be sent whole; a difference of trees alone sends a changed map entry without the others, which the merge reads as removals (E-J3, F-J9).
* A `Tracked` belongs to the thread of its model (Prop. 16).

Change tracking is a client feature, built in J6 and part of 1.0 (Q-J8, decided 2026-12-07). It is here because the rules of 12.3 must agree with those of `merge`, which one project can guarantee and two cannot; the conformance program checks each difference against them: merged into a copy of the baseline it gives what the whole document gives (`tracking` to `tracking-random`, 40 random edits).

---

## 13. Schema export and the client's meta-model

### 13.1 JSON Schema

**[P]** `mapper.schema[T](view, use)` gives a JSON Schema (draft 2020-12) as a `Json` tree. The application has 21 uses, for MCP tool schemas. The schema is derived from the binding and the view, so it describes exactly the documents the mapper writes or accepts; the logical types come from the engine **[D]** (Prop. 13.7).

```scala
enum SchemaFor:
  case Output     // what `write` produces
  case Create     // what `read` and `prepareNew` accept; names what creating requires
  case Update     // what `prepare` and `patch` accept for an existing object; nothing is required
```

| JSON form (6.4) | Schema |
|---|---|
| A string; a boolean | `"type": "string"`; `"boolean"` |
| `Byte`, `Short`, `Int` | `"integer"` with the type's `minimum` and `maximum` |
| `Long`, `BigInt` | `"integer"` |
| `Float`, `Double`, `BigDecimal` | `"number"` |
| `UUID`; the `java.time` types | `"string"` with `format`: `uuid`; for `java.time` the formats and patterns of 6.4 |
| An enum | `"enum"` with the names |
| `Option[T]` | `anyOf` of `T`'s schema and `"type": "null"` |
| `Json` | the empty schema |
| `Array[Byte]` | `"string"` with `"contentEncoding": "base64"` |
| A described class | `"object"` with `properties`; under `InputRules.strict` also `"additionalProperties": false` |
| A polymorphic position | `anyOf` of the candidates, each with the type key as a required `const` |
| A list; a set | `"array"` with `items`; for a set also `"uniqueItems": true` |
| A map; `@JsonInline` | `"object"` with `additionalProperties`; for an inlined map, on the owner's object |
| A codec's value | `codec.schema` (6.5) |
| A reference (1.1, 8.4) | `anyOf` of the identity object (`"object"`, the identity required) and `"type": "null"`; for `Output`, where the view expands it, the target's schema first. An `Option` of one is the same |
| An owner pointer (1.1, 8.5) | for `Output` where the view names it, `anyOf` of the owner's identity object (with the type key at a polymorphic position) and `"type": "null"`; otherwise absent |

* **Constraints** come from `factory.constraintsOf[T]` **[D]** (Val. 9.5), mapped by the table that section proposes **(doc)**; the mapping is the mapper's to own and to implement. A constraint the table does not name contributes nothing. **[V]** (E-J7) The validation module turns each property's constraints into facts of the core's SPI (15.3), for the value, a list's or set's elements, a map's keys and its values; the core turns a fact into keywords by the JSON form it describes:

| Constraint | Fact | Keywords |
|---|---|---|
| `@Size`, `@Length`, `@CodePointLength`; `@NotBlank`, `@NotEmpty` as size 1 or more | `Size(min, max)` | `minLength`, `maxLength` for a string; `minItems`, `maxItems` for an array; `minProperties`, `maxProperties` for an object |
| `@Min`, `@Max`, `@DecimalMin`, `@DecimalMax`, `@Positive`, `@PositiveOrZero`, `@Negative`, `@NegativeOrZero` | `Minimum`, `Maximum`, exclusive or not | `minimum`, `exclusiveMinimum`, `maximum`, `exclusiveMaximum` for an integer or a number; the stricter of the type's bound and the constraint's wins |
| `@Pattern` without flags | `Pattern(regex)` | `pattern`, anchored as `^(?:regex)$`, since a constraint matches the whole string; for a map's keys `propertyNames` |
| `@Email`, `@URL`, `@UUID` | `Format(name)` | `format`: `email`, `uri`, `uuid` |
| `@AssertTrue`, `@AssertFalse` | `Const(value)` | `const` |
| `@NotNull`, `@NotBlank`, `@NotEmpty` | required | `required` of `Create` |

  Only constraints of the group `Default` count, since a client sends without groups. A cross-property constraint gives nothing (13.2). A composed constraint gives what its parts give, read from its attributes, so that an overriding constraint such as `@Range` gives its own bounds. A `@Pattern` with flags gives nothing, since JSON Schema has no portable form for them. For an `Option`, the facts constrain the branch that is not `null`. Facts apply to `Create` and `Update`; `Output` describes what the mapper writes and carries none, and a mapper without a validator gives none.
* **`required`.** For `Create`: the properties creating needs (6.6) and those the constraints require (`@NotNull`, `@NotBlank`, `@NotEmpty`). For `Update`: none, since a missing key means unchanged. For `Output`: the identity and, at polymorphic positions, the type key; what a caller may read is not known to a schema. An export option names further paths as required, the successor of `Projection.requiring`; a call to `write` that is given the same option writes those properties whatever its inclusion mode (8.2).
* **Recursion and reuse.** A class that occurs more than once, or in itself, is defined once per selection under `$defs` and referenced with `$ref`. **[V]** (E-J5) The root is written inline and every described class below it under `$defs`, named by its type name (`_2`, `_3` for further selections of one class); a position that meets the root's own selection refers to `#`. A polymorphic position is `anyOf` of `allOf[$ref, {type key: const}]`. For `Update`, the constructor properties of an immutable value are accepted, since such a value is rebuilt (6.6).
* **Direction.** `Create` and `Update` leave out what is not bound for input (read-only holders, computed values, `@JsonIgnore(input = true)`); `Output` leaves out what is not bound for output.
* **Deterministic.** Properties are in the binding's order, so that a schema can be compared with a golden file.

### 13.2 What a schema cannot say

* **Access.** A schema is per type and view; access is per caller and object. A tool's schema is limited by its view, as today by its projection.
* **Rules across properties**, beyond the three the table of Val. 9.5 maps experimentally. A rule object has no schema.
* **Identity semantics**: that an `id` names an existing object and passes a resolver.

### 13.3 The client's meta-model

Today `SchemaHateoas.enhance(entity, schema)` sends, with every entity, per property its name, type, nested schema and `$links`; the UI builds forms from it and learns what the caller may do (2.2). The schema classes it reads are gone. What replaces it has two parts, and only the first is the mapper's alone:

1. **What a type looks like** is static: `schema[T](view, use)` once per type and view, fetched and cached by the client, instead of a schema inside every document.
2. **What this caller may change on this object** is the access control's answer and belongs to the data. **[D]** An opt-in (decided 2026-12-07): `WriteOptions.withAccess(true)` adds, at the end of every object, one field (by default `$access`, `Builder.accessField` names another) that lists the JSON names the caller may write on it: the written properties that are not the identity, not inlined, taken on update, and that the access control lets the caller read and write (`mayRead` and `mayWrite`). On input the field is ignored, also under `InputRules.strict` and by `patch`. **[V]** (J6, E-J10) How a form reads it is designed with `scalajs-ui`.

Part 2 is part of the frozen API as an opt-in that is off by default; what a form does with it is Scala EE UI's. **[P]** It lists names only: the owner's way to a setting of managed visibility is not part of the SPI, and the application writes those links from the policy's `describe` (PP 10, Q-PP8; 11.6, point 8). Links (`$links`) are the application's HATEOAS and stay an ordinary bound property.

---

## 14. Errors and results

### 14.1 Problems

**[P]** Everything a document does wrong is a `Problem`; all problems of a call are collected and reported together, as the old mapper's `ErrorRequest`s are **(src)**.

```scala
final class Problem(
    val path: Vector[Any],               // JSON names and indices from the root: Vector("lines", 2, "quantity")
    val code: String,                    // stable; the table of 14.2
    val message: String,                 // for people and logs
    val parameters: Map[String, Any],    // what the message was built from
    val template: String | Null,         // a violation's message template, for the code `constraint`
    val constraint: String | Null,       // a violation's annotation class name
    val source: AnyRef | Null)           // what it was made from: Validation's violation

// scala-ee-json-mapper-validation
extension (p: Problem) def violation: Option[Violation]

final class Problems(val all: Vector[Problem]):
  def isEmpty: Boolean
  def at(path: Any*): Vector[Problem]
  def toJson: Json                       // 14.3
  def in(messages: ProblemMessages): Problems   // 1.1: the messages in another language (14.2)
```

* **Paths are document positions**: JSON names, array indices, a map's key in its string form. The engine's canonical path plus indices gives the same position in member names (Prop. 23.7); the mapper reports JSON names because the client sent JSON names. Validation's `segments` have the same shape **[D]** (Val. 7.2).
* **Order**: the order in which phase 1 finds them: document order within a round of 9.4, and the problems below an identity in its round, after those of the levels above **[V]** (F-J3-2); `required` of a new object with an identity after the rounds, once every place of the identity is decoded (9.4, rule 9); the violations after all of these, by object in the order phase 1 met the objects, each object's in the validator's order **[V]** (E-J7). Clients find problems by path.
* **A problem holds no application object**, apart from the violation, whose `leaf` and `invalidValue` are dropped when it is rendered **[D]** (Val. 7.1, 7.3). **[V]** (E-J7) The core does not depend on Validation (4.1), so the violation is the problem's `source`, and the validation module offers it typed as `problem.violation`.

### 14.2 Codes

| Code | Meaning | Where | Parameters (1.1) |
|---|---|---|---|
| `syntax` | The text is not JSON, or exceeds a limit of the reader | 5.2 | `line`, `column` |
| `type-mismatch` | A value of the wrong JSON type, out of range, an unknown enum name | 6.4, 9.2 | `expected` (a token: `string`, `boolean`, `integer`, `number`, `decimal`, `object`, `array`, `character`, `uuid`, `base64`, `uri`, `language-tag`, `case`, `key`, `reference`), `found` (`null`, `boolean`, `number`, `string`, `array`, `object`), `value` (a string's content or a number's lexeme, at most 80 characters); `type` for an integer form, an enum, a map's key or a reference; `min` and `max` out of range |
| `invalid-value` | A codec refused the value; the message is its reason | 6.5 | `reason` |
| `null-not-allowed` | `null` for a property that is not optional | 9.2 | `position`: `property`, `collection`, `root` |
| `required` | Creating an object needs a property the document does not give | 6.6 | `property`, `class` |
| `unknown-property` | A key the binding does not know (strict) | 9.2 | `property`, `class` |
| `not-accepted` | A property that is not bound for input or not selected by the view (strict) | 9.2 | `property`, `reason`: `view`, `input`, `reference` |
| `denied` | The access control denies the write (strict) | 9.2, 11 | `property` |
| `read-only`, `bound` | A value for a read-only or a bound property (strict) | 9.2 | `property`; an immutable root `reason` `immutable` and `class` |
| `missing-type`, `unknown-subtype`, `type-change` | The type key | 6.7 | `class` and `key`; `name`; `class` (the object's) and `name` (the document's). A note that read the declared class adds `readAs` |
| `identity-mismatch` | The root's id is not the target's | 6.8 | none |
| `stale` | A version other than the current one of an existing object (1.1) | 6.8, 9.2 | `property`, `version` (the document's), `current` |
| `duplicate-identity` | One identity twice in one array | 9.5 | `id` |
| `identity-conflict` | A place of an identity gives a value that an earlier place gives otherwise; or a round created an object whose identity a later round finds existing | 9.4 | `id`, `first` |
| `hash-collisions` | Thousands of different values of one hash code, or of one slot of a hash table, in a set, a map or among the document's identities (1.0.1 and 1.1) | 9.5 | none |
| `reference-refused` | The resolver refused an identity | 9.4 | `reason` |
| `reference-not-found` | A reference names no existing target, or no identity | 8.4 | `class`, `id` where the document gives one |
| `construction-failed` | A constructor rejected its arguments | 6.6 | `class`, `reason` where the constructor gave one |
| `constraint` | A violation reported by Validation | 10 | the constraint's (10.4) |
| `not-described` | An object whose class Reflection does not describe | 8.1 | `class` |
| `cycle` | A cycle through embedded objects in output; new objects that refer to each other through constructor parameters | 8.5, 9.4 | `class` |
| `not-finite` | `NaN` or an infinity in output | 6.4 | `value` |

Notes (9.2) use the codes of the strict problems, and `cleared` and `not-placed` (9.3). The mapper's messages are English and written for developers; a client that shows them localises by code and parameters. Violations carry Validation's localised message. The default message of `reference-refused` does not say whether the object exists.

**[V]** **Messages in another language** (1.1, E-J18; the Anjunar Stack plan's A-J5, from its audit's finding that `type-mismatch`, `null-not-allowed` and `required` carried no parameters). Every problem and every note carries the parameters of the table, `cleared` none and `not-placed` the new object's `class`; the parameters are the same in every language, the message is made of them. A `ProblemMessages` makes a message from a code, the parameters and the English message, which it returns for what it has no text for:

```scala
trait ProblemMessages:
  def message(code: String, parameters: Map[String, Any], english: String): String
object ProblemMessages:
  val english: ProblemMessages                     // the mapper's own, the default
  val german: ProblemMessages                      // every code of the table, `cleared` and `not-placed`

JsonMapper.builder.messages(ProblemMessages.german) // every problem and note of its mappers; `mapper.messages` says which
problems.in(ProblemMessages.german)                 // afterwards, per request; also `Problem.in`, `Note.in`
Problems.of(e).in(mapper.messages)                  // a syntax error a glue reports itself
```

A violation (`constraint`) keeps Validation's message, which Validation localises (10.4). The messages are applied where a call's problems leave the mapper (`PreparedChange`, `JsonMappingException`), never on the path of phase 1 that finds none (B-J2). An application with its own texts implements `ProblemMessages` and falls back to `german` or `english`.

### 14.3 The JSON form

**[P]** An array of problems. A violation has exactly the form Val. 7.3 fixes **[D]**, with the code added:

```json
[
  { "path": ["lines", 2, "quantity"], "code": "type-mismatch", "message": "expected a number, found a string", "parameters": { "expected": "number", "found": "string" } },
  { "path": ["title"], "code": "constraint", "message": "darf nicht leer sein", "template": "{scalaee.validation.NotBlank.message}",
    "constraint": "com.anjunar.scalaee.validation.constraints.NotBlank", "parameters": {} }
]
```

This is the old form (`path`, `message`) with fields added, so that a client of today keeps working (Q-J7). **[V]** (E-J7) A violation's parameters are written without `message` and `groups`, which every constraint has; a parameter that is no JSON scalar is written as text that is the same on every platform: an array or a sequence as `"[a, b]"`, an enum by its name, a class by its name.

**[V]** (E-J19) Since 1.1 the form is read back where it is written (JAX-RS's XR-RS3, scalajs-ui's XR-U4): `Problems.fromJson(json)` reads an array in this form, `Problem.fromJson(json)` one problem. A path element is a string or an index; a parameter is a string, a number (an `Int`, a `Long` or a `BigInt` where it is whole, else a `BigDecimal`), a `Boolean`, `null`, or the tree of an array or an object; so `Problems.fromJson(p.toJson).toJson` is `p.toJson`. Validation's own form, without `code`, reads as `constraint`; an element without a string `message`, or without `code` and `constraint`, is left out, and anything but an array gives no problems (a glue unwraps RFC 9457's `errors` first). A client gives a server's problems in its own language with `in` (14.2).

### 14.4 Exceptions

| Exception | When |
|---|---|
| `JsonSyntaxException` (the JSON layer) | `Json.parse`, with line and column. `Problems.of(e)` turns it into a problem with the code `syntax`, so that a glue can answer in one form |
| `JsonMappingException(problems)` | `orThrow()`, and the calls that include it: `read`, `merge`, `patch`; `write`, for the three codes of output. **[V]** An `IllegalArgumentException`, as the old `ErrorRequestException` is, so that an application's handlers keep catching it (E-J6) |
| `BindingException` | A class cannot be bound, a view cannot be resolved: at startup with `preload`, else at first use (6.10) |
| `StaleChangeException` | `apply()` found the target changed since phase 1 (9.7) |
| `IllegalStateException` | A second `apply()`; a resolver that broke its contract (9.4) |
| `IllegalArgumentException` | A call that cannot start: `prepare` without a target, or at a root that is no described class |

Exceptions of application code propagate unchanged, as everywhere in the family (Refl. ADR-014): a constructor's other than `IllegalArgumentException`, a resolver's, an access control's, a codec's, and a listener's when the batch ends (Prop. 11.5).

---

## 15. Public API

**[D]** The public API is frozen from J6 on (decided 2026-12-07): `apiCheck` (MiMa and TASTy-MiMa, Scala EE Property's mechanism) compares each published module's JVM row with itself and, once 1.0 is released, with the release named by `SCALA_EE_API_BASELINE` (21.3, E-J10). The `internal` package and `private[json]`, `private[mapper]` members are not API (`api-check/exclusions.txt`). Signatures below show the shape; the source is authoritative.

### 15.1 The mapper

A mapper is immutable and thread-safe: it is built once and shared (ADR-J12). It is a described trait, as `Validator` is, so that CDI can put it behind a client proxy (Val. 9.4); in J2 it is a plain trait, and `@reflect` is added with the CDI module in J5. **[V]** (E-J5) Since a default `View.all[T]` would need the `TypeToken` of a later parameter list, the calls are overloads (`write(value)`, `write(value, view)`, `write(value, view, options)`) rather than default arguments as shown below; the forms that take a `Type` accept a `null` view: since 1.1 the default view of the root's class where the builder gave one, else all (7.3).

```scala
package com.anjunar.scalaee.json.mapper

@reflect trait JsonMapper:
  // writing (8)
  def write[T](value: T, view: View[T] = View.all[T], options: WriteOptions = WriteOptions.default)(using TypeToken[T]): Json

  // creating the root from a document (6.6, 9.3)
  def read[T](json: Json, view: View[T] = View.all[T], options: MergeOptions = MergeOptions.default)(using TypeToken[T]): T
  def prepareNew[T](json: Json, view: View[T] = View.all[T], options: MergeOptions = MergeOptions.default)(using TypeToken[T]): PreparedChange[T]

  // merging into an existing object (9)
  def merge[T](json: Json, target: T, view: View[T] = View.all[T], options: MergeOptions = MergeOptions.default)(using TypeToken[T]): Applied[T]
  def prepare[T](json: Json, target: T, view: View[T] = View.all[T], options: MergeOptions = MergeOptions.default)(using TypeToken[T]): PreparedChange[T]

  // typed partial documents (9.8)
  def patch[T](json: Json, view: View[T] = View.all[T])(using TypeToken[T]): Patch[T]
  def prepare[T](patch: Patch[T], target: T)(using TypeToken[T]): PreparedChange[T]

  // schema (13.1) and change tracking (12)
  def schema[T](view: View[T] = View.all[T], use: SchemaFor = SchemaFor.Output, required: View[T] = View.none[T])(using TypeToken[T]): Json
  def track[T](model: T, view: View[T] = View.all[T], always: View[T] = View.none[T])(using TypeToken[T]): Tracked[T]

  // metadata and startup (6.1, 6.10, 7.3)
  def bindingOf[T](using TypeToken[T]): Binding[T]
  def memberNames: MemberNames                            // JSON names, for Validation's paths (10.4)
  def validator: Option[ObjectValidator]                  // what phase 1 asks (10)
  def preload(classes: ClassDescriptor[?]*): Unit
  def preload(view: View[?], more: View[?]*): Unit

  // a mapper for one caller (11.5)
  def withAccess(access: AccessControl): JsonMapper
  def withResolver(resolver: EntityResolver): JsonMapper

object JsonMapper:
  def builder: Builder
  val permitAll: JsonMapper                               // AccessControl.permitAll, EntityResolver.contained, no validation
```

* `read` is `prepareNew(…).orThrow().apply().target`, and `merge` is `prepare(…).orThrow().apply()`. The two `prepare` calls return problems as a value; the two short forms throw `JsonMappingException`.
* **The type argument is the declared type of the root.** It decides the applied type (`Data[BlogPost]`) and whether the root is a polymorphic position; the object's run-time class decides its binding (8.1).
* **Every call has a second form that takes Reflection's `Type`** in place of the `TypeToken`, for glue that learns its types at run time (16.5). **[V]** (E-J19) Since 1.1 such a form refuses a view whose root is neither the class the call's root holds, through an `Option`, a collection or a map's values, nor a base class of it: an `IllegalArgumentException` before anything is read or written, for `always` and `required` too (JAX-RS's XR-RS3, its C45). A typed form's view is of its class already; where the root or the view's root is no described class, nothing is compared.
* **An object's identity** **[V]** (E-J20; the plan's A-J7, for JAX-RS's A-RS11): `identityJson(value)` and its `Type` form give the identity as a document writes it in `{"id": …}`, a `Json.Str` or a `Json.Num` for the usual identity types, so that a client sends an object where a path or query parameter names it, as the server's `EntityLoader` reads it. The binding is the run-time class's; through an `Option`, and for a reference type (8.4) its target's identity. `None` for `null`, a class without an identity and an empty one (`None`, `""`); an object of another class than the type is an `IllegalArgumentException`. The access control is not asked: the caller holds the object.
* **What the glue awaits before a call** **[V]** (E-J23; since 1.1, Property's XR-PP-C2): `prepareAsync(root, tpe, view, call)` and its typed form give the access control's `prepareAsync` with the reach the call will have (11.6, point 9), for loaders that answer through a `Future`; a failure, a view of another class included, is a failed future, never a throw, its exception unwrapped. `preparesAsync` says whether the access control may need it; `false` for `permitAll`. The call itself runs the synchronous `prepare`, which then finds nothing left to load.
* **Whether one view covers another** **[V]** (E-J25; since 1.1, Scala EE JAX-RS's F-ER-1): `covers(reading, writing)` and its `Type` form `covers(tpe, reading, writing)`, with `null` for the class's default view, say whether `reading` selects everything `writing` selects, as the calls compile the two (7.3). A client checks it before it saves an object under another view than it read it with.
* **The mapper takes and gives trees.** Text is the JSON layer's: `Json.parse(text)`, `json.render`. A glue that streams bytes converts at its edge.
* **`JsonMapper.permitAll`** is for the browser, tests and tools. Its name says what it does (6.2).
* **[V]** (E-J6) J3 builds `read`, `prepareNew`, `merge`, `prepare`, `patch`, `prepare(patch, target)` (with `MergeOptions` too), `withResolver` and `resolver`, as overloads like `write`. `track` is J6's.
* **[V]** (E-J7) J4 adds `validator: Option[ObjectValidator]` and `memberNames: MemberNames` to the mapper, `validator(v)` and `memberNames` to the builder. Validation's `PropertyNameProvider` is not a type of the core (4.1): `propertyNames` is an extension of the builder in the validation module (15.2), not a member of the trait.

### 15.2 Building one

```scala
val builder = JsonMapper.builder
  .access(access)                        // required; AccessControl.permitAll has to be written out (6.2)
  .resolver(references)                  // default: EntityResolver.contained (9.4)
  .properties(propertyResolver)          // the engine's resolver; default: one of the mapper's own
  .codec[Money](MoneyCodec)              // a form per type (6.5)
  .identity[Entity](_.id)                // an identity without an annotation (6.8)
  .reference(RefAdapter)                 // 1.1: a reference type such as the ORM's Ref[T] (8.4)
  .ownerPointer[Owner]                   // 1.1: members annotated @Owner are owner pointers (8.5)
  .bind[RestLink](_.name(_.href, "url").ignore(_.internal))     // what annotations say, for classes one cannot annotate (6.9)

import com.anjunar.scalaee.json.mapper.validation.*   // scala-ee-json-mapper-validation (4.1)

val factory = ValidatorFactory.builder
  .forMapper(builder)                    // names(builder.propertyNames), valueAccess(PropertyValueAccess.default)
  .build()

val mapper = builder.validation(factory).javaTime().build()   // javaTime(): scala-ee-json-mapper-time (6.4)
```

* **`validation(factory)`** and **`propertyNames`** are extensions of the builder from `scala-ee-json-mapper-validation`, which plugs Validation in through the mapper's `ObjectValidator` SPI (15.3). **[V]** (E-J7) `forMapper(builder)` is an extension of Validation's builder from the same module: the settings the mapper's factory needs (10.2 to 10.4), JSON names and holders as values; until 1.1 also `traversal(NoCascade)` (F-C4-7, 10.3). An application whose models share a resolver of its own sets `valueAccess(new PropertyValueAccess(resolver))` after it. `validation` takes the factory, not a validator: the mapper needs `factory.validator` for phase 1 and `factory.constraintsOf` for schemas. Without it nothing is validated and schemas carry no constraints. A factory that cascades gets the exact fallback of 10.3; one built with `traversal(NoCascade)` saves the cascade's work, and with XR-J1's convenience the module would derive the non-cascading validator itself.
* **`builder.propertyNames`** answers from the mapper the builder has built, and before that from the builder's configuration as it is (since 1.1, F-C4-3), so the order of the calls does not matter, the factory can be built first and its builder need not be built at all.
* **`properties(resolver)`**: an application has one `PropertyResolver`, shared (Prop. 23.8). A mapper that works with a policy uses the same one, so that both hold the same logical property objects.

| Option | On | Default | Section |
|---|---|---|---|
| `binding` | builder | `BindingMode.All` (Q-J14, decided; the enum is `BindingMode`, since `Binding` is the metadata of 6.1) | 6.2 |
| `naming` | builder | member names | 6.3 |
| `typeKey`; the type key on every object of a hierarchy | builder | `"@type"`; off | 6.7 |
| `Long` as a string | builder | off | 6.4 |
| `unwrapper` | builder | none | 8.1 |
| `inclusion` | builder, `WriteOptions` | `Inclusion.All` (Q-J7) | 8.2 |
| required paths | `WriteOptions`, schema export | none | 13.1 |
| the access field; its name | `WriteOptions` (`withAccess`); builder (`accessField`) | off; `"$access"` | 13.3 |
| `inputRules` | builder, `MergeOptions` (`withRules`) | `InputRules.lenient` | 9.2 |
| `target` | `MergeOptions` (`withTarget`, `MergeOptions.newTarget`) | `ObjectState.Existing` | 9.3 |
| `resolver` | builder, `withResolver` | `EntityResolver.contained` | 9.4 |
| `validator` | builder (`validator(v)`, or `validation(factory)` of the validation module) | none: nothing is validated, schemas carry no constraints | 10, 13.1 |
| `groups`, `scope` | `MergeOptions` (`withGroups`, `withScope`) | `Default`, `ValidationScope.Affected` | 10.5 |
| `reference(adapter)` (1.1) | builder, once per reference class | none: a reference class is an ordinary class | 8.4 |
| `ownerPointer[A]` (1.1) | builder, once per annotation | none | 8.5 |
| `bind[E](rules)` (1.1): `name`, `ignore`, `ignoreOnInput`, `ignoreOnOutput` per member | builder, per class and its subclasses | the annotations alone | 6.9 |
| `view(name, v)` (1.1) | builder, a name once | none | 7.3 |
| `defaultView(v)` (1.1) | builder, per class and its subclasses | `View.all` | 7.3 |
| `messages(m)` (1.1) | builder | `ProblemMessages.english` | 14.2 |

### 15.3 SPIs

| SPI | Asked for | Default | Section |
|---|---|---|---|
| `AccessControl` | whether the caller may read or write a property of an object | none: it must be named | 11.1 |
| `EntityResolver` | what an identity in a document refers to | `EntityResolver.contained` | 9.4 |
| `JsonCodec[T]` | the JSON form of a type or a property | — | 6.5 |
| `NamingStrategy` | the JSON name of a member without `@JsonProperty`: `def name(owner: ClassDescriptor[?], member: String): String` | the member's name | 6.3 |
| `ObjectValidator` | the problems of an object the document changes, given its changes, and of an object it creates (10.1); what a member's constraints say in a schema (13.1). **[V]** (E-J7) `validateChanges(obj, changes: Map[String, Any], scope: ValidationScope, groups): Seq[Problem]`, `validate(obj, groups): Seq[Problem]`, `constraints(owner: ClassDescriptor[?], member: String): ConstraintFacts`, the facts being `SchemaFact`s per level | none: nothing is validated. `scala-ee-json-mapper-validation` implements it on Scala EE Validation | 4.1, 10, 13.1 |
| `ReferenceAdapter[R]` (1.1) | what a reference class carries: `referenceClass`, `target(reference: Type): Type`, `id(r): Option[Any]`, `loaded(r): Option[AnyRef]`, `empty`, `of(target)`, `targetMember` | none | 8.4 |
| `MemberNames` | a member's JSON name in the mapper's bindings: `def name(owner: ClassDescriptor[?], member: String): String`; the mapper's, not to be implemented | — | 10.4 |

**[V]** (E-J8) `AccessControl` and `EntityResolver` carry `@reflect`: a client proxy for a trait dispatches through the trait's descriptor, and Reflection registers no proxy shape for an undescribed trait (R131). So a producer may make an access control or a resolver request-scoped, and a request-scoped class that CDI cannot subclass, a `final class` or one whose construction is not inert, is proxied through them (CDI 7.2). The descriptors, with the classes their signatures reach, cost 3.9 kB gzip (28 kB raw) in every program that links the mapper, the browser's included; **[D]** the owner accepted that on 2026-12-08, as recommended (F-J5-2). `JsonMapper` carries none: its descriptor would cost 13.6 kB gzip (110 kB raw), and the mapper bean, immutable and thread-safe, needs no proxy (16.3).

Draft 0.1 had the mapper take Validation's `Unwrapper` (`unwrap(value: AnyRef): AnyRef`, Val. 6.7) instead of defining a second trait of the same shape. With Validation in a module of its own (4.1) the core defines that one-method trait itself, and the validation module adapts Validation's to it, so that one object, or one bean, still serves both. The SPI for reference types such as the ORM's `Ref`, asked for in 16.4, is `ReferenceAdapter` since 1.1 (8.4); it is not described by Reflection, since the mapper calls it directly.

### 15.4 An example from end to end

```scala
@reflect final class Tag:
  @JsonId val id        = Property(UUID.randomUUID())
  @NotBlank val label   = Property("")

@reflect final class BlogPost:
  @JsonId val id        = Property(UUID.randomUUID())
  val version           = Property(-1L)
  @NotBlank @Size(max = 200)
  val title             = Property("")
  val content           = Property("")
  val author            = Property[Option[User]](None)
  val tags              = ListProperty[Tag]()
  val heading           = computed { title().toUpperCase }     // written, never read back

object BlogPost:
  val list = View[BlogPost](_.title, _.heading, _.author.get.get.nickName, _.tags.each.label)   // holder, then Option (Prop. 23.3)
  val full = list ++ View[BlogPost](_.content, _.version)
```

On the server:

```scala
// GET
val body = mapper.write(post, BlogPost.full).render

// PUT
val change = mapper.prepare(Json.parse(text), post, BlogPost.full)
if change.problems.isEmpty then
  versions.check(post, change)       // the application's precondition: the version the client sent (16.5)
  change.apply()                     // phase 2: one batch, one notification per property
else respond(400, change.problems.toJson.render)
```

```json
{ "id": "0193a5c0-…", "version": 3, "title": "", "heading": "X",
  "tags": [ { "id": "0193a5c1-…", "label": "scala" }, { "label": "new" } ] }
```

With this document: `title` is a violation of `@NotBlank` at `["title"]`, so nothing is written. Without that, `heading` would be ignored and noted (read-only), the first tag matched by its id and left as it is, a second tag created, and `tags` written by one `setAll`. `author` and `content` are missing and stay.

In the browser:

```scala
val mapper  = JsonMapper.permitAll
val post    = mapper.read[BlogPost](JsJson.fromJs(response), BlogPost.full)
val tracked = mapper.track(post, BlogPost.full, always = View[BlogPost](_.version))
…
if tracked.isChanged then send(JsJson.toJs(tracked.changes))
```

---

## 16. Integration

What the mapper does in this section is **[P]**; what the siblings fix is cited.

### 16.1 The Property Framework

The mapper is a consumer above the engine and keeps Prop. 13 to the letter:

| The mapper | Uses |
|---|---|
| Finds logical properties | `PropertyResolver`, `PropertyModel`, the kinds `Scalar`, `ListOf`, `SetOf`, `MapOf`, `Plain` (Prop. 12.4) |
| Reads | `get`, `instance(target)` and iteration: logical values, never the holder (Prop. 13.2) |
| Checks before writing | `isWritable`, `isBound`, `visibility`, the logical types (Prop. 13.3) |
| Writes | `set`; `setAll` on the writable collection; all inside `Property.batch` (Prop. 11, 13.3) |
| Selects | `PropertyPath`, `PropertyPath.all`, `fromSteps`, `resolver.resolve(path)` (Prop. 23.3, 23.4) |
| Never | replaces a holder, unbinds, downcasts a read-only holder, uses the core's internal package (Prop. 13.8) |

The mapper needs no change to Property (**XR-J2**: none). The JSON pilot's one finding, the diff of `setAll`, is in the core since Q-P41; the policy pilot needed none **(doc)**. Q-J1 may add one.

### 16.2 Validation

| The mapper | Uses |
|---|---|
| Validates in phase 1 | `validateChanges(o, changes, scope, groups*)` and `validate(o, groups*)`, per object (10.1) |
| Without cascading | a factory built with `traversal(NoCascade)`, which `forMapper` no longer installs (1.1, F-C4-7); the convenience **XR-J1** (10.3) |
| Supplies JSON names | its `PropertyNameProvider`, installed on the factory (10.4) |
| Renders violations | the JSON form of Val. 7.3 (14.3) |
| Exports constraints | `factory.constraintsOf[T]`, the table of Val. 9.5 (13.1) |
| Unwraps proxies | Validation's `Unwrapper`, adapted to the mapper's own trait with `unwrapperFor(u)` (15.3) |
| Keeps an object's own violations | each violation's `leaf` (10.3) |

**[V]** (E-J7) One condition joins the factory and the mapper: Validation unwraps the object it is given before it validates it and names the unwrapped object as `leaf` **(src)**, and the module keeps only violations whose `leaf` is the object the mapper passed, which the mapper has unwrapped with its own unwrapper. A factory that unwraps what the mapper leaves wrapped would have every violation dropped. An application gives both the same unwrapper, `builder.unwrapper(unwrapperFor(u))` beside `factoryBuilder.unwrapper(u)`. **[V]** (E-J8) Under CDI, `scala-ee-json-mapper-validation-cdi` adapts Validation's `Unwrapper` bean for the mapper, so that one bean serves both (16.3, R-J3).

**XR-J1, the request to Validation**, narrowed by J0 (E-J3, F-J5). (1) Optional: a non-cascading validator derived from an existing factory, beside `withLocale` and `withFailFast`; Validation's public `traversal` already gives the behaviour. (2) The wording of Val. 9.5, "decode the JSON into a change tree" and one `validateChanges(target, changes, scope = Affected)`, becomes "the mapper validates each object the document writes into" (10.1), if the owner accepts Q-J11. The change is additive. Whether it is part of Validation 1.0 or of a 1.1 was Q-J10. **[D]** Not needed (Q-J10, 2026-12-08): J4 built validation per object on Validation's public `traversal`, without the convenience (E-J7).

The application's factory reads holders as logical values (`PropertyValueAccess`, from `scala-ee-validation-property`), as any validation of property models does (Val. 9.3). The mapper's validation module depends on that module, which is to be published with Validation 1.0 (XR-J7; J0 carried a copy of its logic, F-J12). **[V]** (E-J7) J4 builds against Validation's master published to `~/.ivy2/local` with the owner's consent (core and `-property`, JVM and Scala.js), and needed nothing else of Validation. Everything in this section lives in `scala-ee-json-mapper-validation` (4.1).

### 16.3 CDI

**[V]** (E-J8) Two modules, after `scala-ee-validation-cdi` (Val. 9.4), and since 1.1 a third, for the Property Policy (E-J24). `scala-ee-json-mapper-cdi`, its extension `JsonMapperExtension`:

* **It adds a `JsonMapper` bean**, `@Singleton` and `@Default`, unless the application declares a `@Default` bean of that type, such as a producer; the application's is then used as it is and nothing else of this section applies. Draft 0.7 proposed `@ApplicationScoped`, as Validation's beans are. A normal scope needs a client proxy, and a client proxy for the trait needs its descriptor, 13.6 kB gzip in every program that links the mapper; the mapper is immutable and shared and gains nothing from a proxy. An application's own producer of the mapper is `@Singleton` or `@Dependent` for the same reason. The module registers the proxy shapes of `AccessControl` and `EntityResolver`, which carry `@reflect` for it (15.3).
* **It is built from beans.** An `AccessControl` bean is required: without one, or with two, `AfterDeploymentValidation` reports a deployment problem whose message says to declare one, which may produce `AccessControl.permitAll`; the start fails, not the first request. An `EntityResolver`, a `NamingStrategy`, an `Unwrapper`, a `PropertyResolver` and an `ObjectValidator` bean are used if they resolve. Everything else, codecs, identities, the type key, the input rules, `javaTime()`, is set by `JsonMapperCustomizer` beans, which receive the builder last, as `ValidatorFactoryCustomizer` beans do.
* **Request-bound beans** are reached through their client proxies (11.5, A-J9). A request-scoped bean needs an active request context when a mapper call reaches it; outside one the call fails with `ContextNotActiveException`.

`scala-ee-json-mapper-validation-cdi`, its extension `MapperValidationExtension`, adds three `@Dependent` beans, each unless the application declares a `@Default` bean of that type:

* **`ObjectValidator`** on the `ValidatorFactory` bean, which `scala-ee-validation-cdi` adds or the application produces (`objectValidator(factory)`, 10).
* **`PropertyNameProvider`** with the mapper's JSON names, which `scala-ee-validation-cdi` gives the factory it builds **(src)** (10.4). It looks the mapper bean up when it is asked for a name, not when it is made, so the factory does not wait for the mapper that waits for the factory. Draft 0.7 took the names from the builder; under CDI the lookup does it without a builder.
* **The mapper's `Unwrapper`**, adapted from Validation's `Unwrapper` bean with `unwrapperFor`, if the application declares one and no mapper unwrapper: both then see the same instance behind a proxy (16.2, R-J3). An object that implements both traits is both beans, and nothing is adapted.

The factory under CDI is the application's and cascades: the mapper keeps each call's own violations (10.3), so it needs no `NoCascade`, at the cost of the cascade's work. It has to read Property's holders as values, which `scala-ee-validation-cdi` does not set: the application adds `PropertyValueAccess` with a `ValidatorFactoryCustomizer`. The module does not depend on `scala-ee-validation-cdi`, so that it works with any factory bean; the conformance program uses Validation's.

`scala-ee-json-mapper-policy-cdi` (since 1.1, Scala EE Property's XR-PP-C1; 11.6 point 10), its extension `PolicyAccessExtension`, makes the Property Policy the mapper bean's access control **[V]** (E-J24):

* **A request-scoped `AccessControl` bean**, synthetic: `PolicyAccess(session, mapper)` on the `PolicySession` bean and the mapper bean. It is reached through `AccessControl`'s client proxy, which `scala-ee-json-mapper-cdi` generates and which forwards the turn before each call (11.6, point 9). It is the one `AccessControl` bean the mapper bean requires. It is a separate artifact, so that an application adds it when it wants the policy, and a library bean never collides with an application's own access control; with one of its own beside it, the mapper's extension reports two.
* **The session is not this module's.** Scala EE Property's `scala-ee-property-policy-cdi` produces it from the request's caller and the application's fact loaders, or the application does. None, or one of a scope every caller shares (`@Singleton`, `@ApplicationScoped`), is a deployment problem. A request-scoped session is reached through its own client proxy, which Property's module registers; an application that produces the session itself registers the proxy's shape in its build (`reflectionProxyShapes += Seq("com.anjunar.scalaee.property.policy.PolicySession")`), as the conformance program does.
* **The startup check** (11.6, point 7) runs `PolicyAccess.check` with the application's one `Policy` bean and the mapper bean. It runs in `AfterDeploymentValidation` at the priority `LibraryAfter`, after the observers of the default priority. Scala EE JAX-RS's deployment is among them and preloads the views of every resource method (its 9.4). An application that binds more classes before the first request preloads them in an observer of its own before that. A missing or second `Policy` bean, two property resolvers, or a bound class outside the policy is a deployment problem. A validation run (`BootstrapMode.Validate`) creates no bean, so it checks only that the beans are present.

**Nothing new is asked of CDI** (**XR-J3**: none) **[V]** (E-J8). Extensions are found as Reflection's subtypes of `Extension`; with discovery disabled they are passed explicitly.

### 16.4 The ORM

The ORM was two undecided drafts when this section was written (2.5). It is one design since, along draft 0.2's line (`scala-ee-orm`, its draft 0.36); the column "With draft 0.1" is kept as the record. The mapper depends on it nowhere; what meets it is an integration module that would live in the ORM's repository, as the draft plans for its `-validation` and `-cdi` (ORM 10.2). Requirement **XR-J4**, to the ORM's architecture:

| Meeting point | With draft 0.2 | With draft 0.1 |
|---|---|---|
| Identity | `.identity[Entity](_.id)`; ids exist from construction, also in the browser, so elements match by id (ORM 3.3) | the same; generated ids must exist before the merge |
| The resolver (9.4) | Over the session: an owned entity is `Existing(held)` or `New`; a root is loaded and authorised by the application, or `Refused` | The same, over its session |
| References | `Ref[T]`: three cases, immutable (ORM 3.2). Written as its target, through the mapper, if resolved, else as its id (ORM 4.2); since 1.1 through the reference SPI (8.4) | Relation handles, loaded explicitly |
| What is loaded | Since the ORM's draft 0.5: on access, in chunks; fetch plans withdrawn (ORM Q-O12, Q-O2). `write` loads what the view selects (8.1); a merge loads what the document names, in phase 1 (9.1) (Q-J2, XR-O3) | — |
| `version` | An ordinary property. The merge writes the client's value into it, and `save` uses it as the guard (ORM 3.3) | The "expected version" of a command, read from the planned changes (9.7) |
| After `apply()` | `save` writes the difference to the snapshot (ORM 4.3) and validates the aggregate again (ORM 8.3) | A sparse command built from `Applied.changes` (Q-J6) |
| "New" | An entity without a snapshot (ORM 3.3): the integration passes `ObjectState.New` | the session's knowledge |
| JSON text | The draft plans its own reader and writer for its wire format (ORM 6); `scala-ee-json` is offered instead (Q-J12) | — |

**References need a fifth SPI, deliberately left open.** A codec would be the obvious way to give `Ref[T]` its form, and it would be wrong: a codec's value is a leaf that passes neither the resolver nor the access control, so a client could point a reference at any id. A reference type has to tell the mapper three things: the identity it carries, the target if it holds one, and how to build itself from what the resolver answered. Then a reference in a document is a `ReferenceRequest` like every identity (9.4), and a resolved one is written through the mapper with view and access control. Whether the resolver may accept an identity without loading its target, as "setting a reference never needs the target" suggests (ORM 3.2), is a question of authorisation that the ORM's architecture has to answer. Only draft 0.2 has such a type, so the SPI is designed with it and not before (R-J2).

**[D]** The ORM asks for it as **XR-O4** (ORM 14.1, its 4.3.1): a reference adapter on the builder for a type constructor such as `Ref[_]` (its target class, `id`, the target only if it is in memory, and `empty`, `of`, `unresolved` to build one); writing `null`, `{"id": …}` or the loaded target through the view, never loading; reading an identity as a `ReferenceRequest` in the same rounds, `Existing` giving the reference, `Refused` the problem `reference-refused`, `New` the problem `reference-not-found`, and never merging into the target; one planned write per reference, compared by identity; a schema of `null` or `{id}`, or the target's where the view expands it. The owner decided on 2026-12-08, on a decision card ("Nach 1.0, im Mapper 1.1"): **after 1.0, in the mapper's 1.1**. The mapper's 1.0 is unchanged; the ORM's 1.0 writes references as ids and reads none, and the application's endpoints that set references wait for 1.1 (21.4). The request is additive: a builder method and a new kind of position.

**[V]** (E-J14) **Built in 1.1** as 8.4 describes, with two differences from the request that the ORM has to know:

* **No `unresolved` in the adapter.** A resolver that accepts an identity without loading its target answers `Resolution.Existing(Ref(id))`, a reference to the requested identity, which the mapper takes as it is (9.4, rule 12). So the adapter needs only `empty` and `of`, and the decision stays in one place, the resolver, with the ORM's authorisation.
* **A reference is written as an object**, `{"id": "…"}`, not as the id string the ORM's 1.0 codec `OrmJson.ref` writes. The object has room for the expanded target and for the type key, and reads back through the same position. The ORM's JSON module in 1.1 registers `reference(adapter)` instead of the codec; an application that keeps the codec keeps the strings (a codec wins, 6.5).

The ORM's XR-O6 is built with it (8.5): the module marks `@Owner` with `ownerPointer[Owner]`. The model `References.scala` of the conformance program stands in for the ORM's types (`Ref` with three cases, the loaded one unequal to the unloaded one, `OwnerMark` for `@Owner`); the ORM can run the scenarios `references` and `owner-pointers` against its own types (its WP7).

**The ORM's requests to the mapper** **[D]** (decided by the owner on 2026-12-08, as recommended; neither changes the mapper's code). XR-O1: the ORM's resolver suspends under JSPI between rounds, never in phase 2, and the mapper keeps its synchronous `EntityResolver` (9.4, rule 8; R-J13, A-J10). XR-O3: `write` reads what the view selects (8.1); phase 1 of a merge reads every collection the document names, so that loads happen there and never in phase 2 (9.1); a resolver round may give an object whose collections are not loaded (9.4, rule 11). The scenario `merge-loading` shows all three (E-J12).

**Two validations.** With draft 0.2 a change is validated twice: by the mapper, the changed objects, before anything is written; by `save`, the whole aggregate. They do not replace each other: the first gives the client all problems of its document with document paths and leaves the model untouched; the second guards the database against every writer.

### 16.5 The application's REST and MCP glue

Draft 0.1 left the glue in the application (3.3). **[D]** Since Scala EE JAX-RS's Q-RS3 (decided 2026-12-07) its REST half is that project's module `scala-ee-jax-rs-json-mapper` (its ADR-RS09; JAX-RS 12.4 says what it contains and what its RS5 built), and this section is revised as its XR-RS3 asked (16.8). The first seven rows are that module's; the rest stay the application's, the MCP tools among them. What each part becomes:

| Today **(src)** | With the new mapper |
|---|---|
| `MapperMessageBodyWriter`, `MapperMessageBodyReader` | The module's body writer and reader: `write` and `read` in the forms that take a `Type` (15.1), with the declared type and the view of the parameter or the method |
| `@EntityGraph("BlogPost.full")` on a resource method | `@UseView(FullPost)` on the resource method or on a parameter, where `FullPost` is an object that holds the view; read once at deployment and preloaded, so a view that does not resolve fails the deployment (JAX-RS 12.4). The mapper's 1.1 adds names and defaults: `mapper.view[BlogPost]("BlogPost.full")` gives a view the builder registered, and a default view per class serves the calls that name none (7.3) |
| `PreparedChangeMessageBodyReader`; the parameter converter that loads by path id and prepares | The module's binders for `PreparedChange[T]`: `prepareNew`; on a path parameter the target through its `EntityLoader`, a missing one 404, then `prepare` |
| `applyChanges()` in the process layer | `apply()`, in the resource method; the module never waits inside phase 2 |
| `EntityChanges`: read the client's `version`, compare, lock, prepare | Stays the application's until an ORM guards the version itself (16.4). The module runs it through its hook `ChangeCheck`, with the target and the parsed document, before `prepare` |
| `referenceLoader`: `EntityManager.find` and `ReferenceAccess.canReference` | An `EntityResolver` bean, request-scoped, answering in bulk |
| `ErrorRequestExceptionMapper` | The module's exception mappers: RFC 9457 problem details with the mapper's problems (14.3) as the member `errors`; `JsonMappingException` 400, `JsonSyntaxException` in the same form through `Problems.of`, `StaleChangeException` 409. The mapper's 1.1 gives the messages in another language through `Problems.in` (14.2), for a module that answers in the request's language |
| Schema classes, `AbstractEntitySchema`, `SchemaProvider` | Gone. Queries name members by canonical paths (Prop. 23.6) |
| `VisibilityRule` classes | Rules of the Property Policy (XR-J5) |
| `SchemaHateoas.enhance` | `schema[T]`, fetched once, and the access field (13.3) |
| `JsonMapper.schema(...)` for MCP tools, `JsonPatch[T]` | `schema[T](view, use)`, `Patch[T]` |

### 16.6 `scalajs-ui`

The browser's mapper replaces `scalajs-ui-json` once `scalajs-ui` has moved to Scala EE Property (2.5). That move is its own project: Scala EE UI, with `scalajs-ui` 2.0 as its browser module (UI's Q-UI1), whose REST client runs this mapper under `JsonMapper.permitAll` (JAX-RS 12.4; scalajs-ui's Q-U15). The mapper's part:

| `scalajs-ui-json` **(src)** | The new mapper |
|---|---|
| Always creates new instances | `read` creates; `merge` writes into the model the UI already shows, so that listeners and bindings survive |
| `JsonId`, `JsonIgnore(serializable, deserializable)`, `JsonProperty(value, model)` | `@JsonId`, `@JsonIgnore(output, input)`, `@JsonProperty(name)`: close enough for a mechanical rewrite. The `@field` meta-annotation is no longer written **[A]** (A-J7) |
| Methods are bound unless ignored | Methods opt in (6.2): the `@JsonIgnore` on a `def` disappears |
| `JsonSubType`, `JsonSubTypes`, `JsonType` | Reflection's registry; `@JsonTypeName` for an alias |
| An inlined map; a member of raw JSON | `@JsonInline`; a member of type `Json` |
| Dirty properties | `track` (12) |
| `js.Dynamic` | `JsJson.fromJs`, `JsJson.toJs` (5.4) |
| The declared class for an unknown or missing `@type` | Refused, unless the client's rules say `UnknownType.Declared` (6.7, 9.2) |

### 16.7 Migrating the application

The mapper cannot be swapped alone: the backend's models are Hibernate entities and Java-style beans today, and the browser's models use the old holders. Three paths exist, and Q-J5 chose between the last two. **[D]** It is answered no (2026-12-08, as recommended): the backend moves with the ORM, path 2, and path 3 is not built.

1. **The browser first.** After `scalajs-ui`'s move the browser can use the new mapper against the old server, since the wire format is kept (Q-J7). No policy and no ORM is needed.
2. **The backend with the ORM.** The entities are rewritten on Scala EE Property for the ORM anyway; the new mapper and the policy arrive with that rewrite.
3. **The backend before the ORM, on Hibernate entities** (Q-J5). The mapper then has to serve classes it was not designed for:

   | Need | Answer |
   |---|---|
   | Proxies | An `Unwrapper` with `Hibernate.unproxy`, in the application: `Reflection.ofInstance` knows enum cases and Reflection's generated proxies only **(src)** |
   | `java.util` collections | Bound from the engine's closed table (6.4), and changed in place instead of assigned, because Hibernate needs the instance kept |
   | The other side of relations | The application's glue, over `Applied.changes` (9.6) |
   | "New" | The caller says so (`version == -1`), through `MergeOptions` |
   | Lazy loading | Reading a property may load (R-J9); a view limits what is read |

   None of this brings a Hibernate or JPA type into the mapper. It would have been built last (J7), and only if the answer were yes.

In numbers **[V]** (E-J2): 1,440 `@JsonbProperty` and 47 `@JsonbSubtype` disappear, 139 schema classes disappear, 19 rule classes become policy rules, 230 `@EntityGraph` uses name views, 174 `PreparedChange` uses keep their concept; in the browser 231 mapper calls and 381 annotations change.

**J7's pilot** **[V]** (E-J11) took one feature, "requests", the way of path 2, and built nothing of path 3 (Q-J5, answered no). What a port does to a class, as the pilot found it: each member with `@JsonbProperty` becomes a holder and is bound by default, each member without it is `@JsonIgnore` (Q-J14); a column without `nullable = false` becomes `Property[Option[T]]`, so that a document's `null` clears it as before (F-J7-2, as the ORM maps it, ORM 3.4); the inverse member goes (Q-J1 (b)); a schema class becomes `rules[T]`, `AdministratorReadOnlyRule` a read grant for the administrator, `AdministratorRule` a read grant for everybody and a write grant for the administrator, and each member the old mapper never saw gets a decision too, because the policy is closed (F-J7-1); a named graph becomes a view and a method without one `View.all`; `EntityChanges.prepare` becomes `prepare` with the resolver and `apply()`. The mapper for today's clients is built with `Inclusion.NonEmpty` and `typeKeyEverywhere(true)`; their documents then differ only as D1 to D5 of the J7 report say (Q-J7).

---

### 16.8 Requests from other members

**[D]** What the other members asked of the mapper, recorded here as the Anjunar Stack audit asks (its F-AS1: requests lost at the receiver), with their state on 2026-12-08. What the mapper asks of them is 20.4.

| Request | From | What | State |
|---|---|---|---|
| XR-O1 | The ORM | Its resolver may suspend between rounds | **[D]** Met in 1.0 without a change: between rounds, never in phase 2 (9.4 rule 8, 16.4) |
| XR-O3 | The ORM | What `write` and phase 1 read of collections that load on access | **[D]** Met in 1.0 without a change (8.1, 9.1, 9.4 rule 11; scenario `merge-loading`) |
| XR-O4 | The ORM | A reference SPI for its `Ref[T]` | **[V]** Built in 1.1 (8.4, 16.4) |
| XR-O6 | The ORM | Its `@Owner` members never read, written at most as the owner's identity | **[V]** Built in 1.1 (8.5) |
| WP21 | The ORM (its F-OV1, after the mapper's answer to JAX-RS's `Change[T]`) | A way for the ORM to refuse a client's stale version in every `prepare`, not only through its `OrmJson.prepare` | **[V]** Built in 1.1 as `Builder.version` and the problem `stale` (6.8, E-J22); the ORM declares `.version[Root](_.version)` in `OrmJson.configure`. Its `VersionCheck.Required` stays the ORM's; a glue that maps problems to statuses may answer `stale` with 409 |
| F-W7-1 | The ORM (its WP7, on A-J1) | A bare string identity at a reference position read as `{"id": …}`, and a number the same way where identities are numbers, since its D-W1 promises that a server switched to the object form still takes the old strings | **[V]** Built in 1.1 (8.4, E-J19) |
| XR-RS3 | Scala EE JAX-RS (its 12.4) | (1) Revise 16.5, since its module is the glue | **[V]** Done in draft 0.25 (16.5) |
| | | (2) The inverse of `Problems.toJson`, so that 14.3's form is written and read in one place; scalajs-ui's XR-U4 asks for a violation document readable on the client too; a path element is a string or a number (its C49) | **[V]** Built in 1.1 on the owner's delegation of 2026-12-08: `Problems.fromJson`, `Problem.fromJson` (14.3, E-J19). JAX-RS read the form back itself since its RS5 (`MappedProblems`, its C121) and can read through these now |
| | | (3) From its RS0, proposed: the forms that take a `Type` refuse a view whose root is neither the class written nor a base class of it, looking through collections, `Option` and holders (its C45) | **[V]** Built in 1.1 on the owner's delegation of 2026-12-08 (15.1, E-J19), through collections, `Option` and a map's values; a holder is no root of a call. JAX-RS's check at deployment stays: it fails the deployment, the mapper a request |
| | | (4) From its RS7: a polymorphic position whose subtypes include a class with type parameters of its own (its F-RS7-1) | **[V]** Met in 1.0 at the owner's word: such a subtype is no candidate of the position (6.7, scenario `generic-subtypes`) |
| | | (5) `Json.parse` from bytes, to save the decoding copy of a large body | Not a request yet: a measurement of JAX-RS's RS5 and Servlet's S5 first. Not planned |
| | | (6) The asynchronous entry point A-J10 | The mapper's own, not a request; not needed for the ORM (XR-O1) |
| A-RS11 | Scala EE JAX-RS (the owner's one REST contract, 2026-12-08) | (1) An object's identity as text, for the client's half of its `EntityLoader`: a path or query parameter of an entity's type sent as the object's identity | **[V]** Built in 1.1 as `identityJson` (15.1, E-J20), with the signature JAX-RS confirmed |
| | | (2) One parameter type for a change on both sides, `Change[T]` | JAX-RS's own, in `scala-ee-jax-rs-json-mapper`, not a common parent of `Tracked[T]` and `PreparedChange[T]`: they share no member a contract needs, a contract also has the whole untracked object, and their constructors are the mapper's. What both halves need exists: `write` and `Tracked.changes` on the client, `prepareNew` and `prepare` on the server. **[V]** Reviewed on 2026-12-08 (JAX-RS's `docs/one-api/change-design.md`, `aa0f726`): nothing new of the mapper. Its answers, adopted by JAX-RS: an identity is one string or number (6.8); `tracked.changes` goes through `prepare` on the loaded target, never `prepareNew`, whose new object would take defaults for everything unchanged; a whole object is written with `Inclusion.All`, so that it states the whole state of the properties its view selects (8.2, 9.2); an `always` property such as a version is read as any other, no lock by itself. Since then the owner decided (2026-12-08, 18:35 and 18:48): a contract method takes the entity itself, `save(@PathParam("id") user: User, body: User): Future[User]`, the whole object on the wire, no `Change[T]`; the mapper builds nothing for it |
| | | (3) The views of a tracked model, so that a client refuses to send changes the server's view would not take | **[V]** Built in 1.1 as `Tracked.view` and `Tracked.always` (12.2, E-J21) |
| F-C4-3 | The Anjunar Stack's move (found by its stack thread, analysed by Property's and Validation's, through the coordinator) | `forMapper(builder)` with a builder that is not built yet, or never: its names answered with the members' own names, silently, so violation paths named members, not what the client sent | **[V]** Fixed in 1.1 as the coordinator proposed (10.4, E-J26): before `build()` the names answer from the builder's configuration as it is. The alternative, refusing a name before `build()`, would break the documented order (the factory first) for a validator that runs early, and leave a builder that is never built without names |
| F-C4-14 | The Anjunar Stack's move (its S76, through the coordinator) | `PolicyAccess.prepare` and `prepareAsync` take every reach to the request's policy session, which needs the request's caller, also a reach no property of which the policy rules: the problem of a request no resource matched (404), a JSON tree of the stack's, failed with "no caller is set for this request" until the stack set the caller before matching | **[V]** Fixed in 1.1 as proposed (11.6 point 9, E-J29): a reach without a property is not taken to the session |
| F-C4-5 | The Anjunar Stack's move (found by its content move, through the coordinator) | Under `BindingMode.Annotated` the ORM's `Entity.id` and `Root.version` are not bound, since the ORM's base classes carry no annotation: no identity and no version in an entity's JSON, and a reference cannot be read. The ORM's `OrmJson.configure` declares both on the builder | **[V]** Fixed in 1.1 (6.2, E-J27): the builder's identity, version and owner pointers opt their members in under `Annotated`, so `OrmJson.configure` suffices; the stack's own names for both (its S30) do no harm |
| F-C4-7 | The Anjunar Stack's move (analysed by Validation's thread, through the coordinator) | A validator from `forMapper`'s factory, used outside the mapper, misses nested violations without a word, since `forMapper` installs `NoCascade` | **[V]** Fixed in 1.1 as proposed (10.3, 15.2, E-J28): `forMapper` no longer installs it; `NoCascade` stays for a factory that serves the mapper alone |
| F-ER-1 | Scala EE JAX-RS (its `docs/one-api/report.md`; the owner's decision of 2026-12-08, through the coordinator) | An object read under a narrow view and saved whole under a wider one sends the client's defaults for what it never received, and the server writes them. The client remembers the view an object was read with and refuses a save under a view that selects more, so it needs a check that one view covers another | **[V]** Built in 1.1 as `covers(tpe, reading, writing)` and its typed form (7.3, E-J25), with the signature JAX-RS gave: the selections as the calls compile them, `null` the class's default view, a view of another class refused |
| XR-PP-C2 | Scala EE Property (its A-P3, `docs/policy/cdi-module.md` section 4), with JAX-RS | `prepare` where the mapper's call is: a turn of `AccessControl` before the first decision, and an asynchronous variant the glue awaits on Node.js, so that no application writes `prepare` | **[V]** Built in 1.1 (11.1, 11.6 point 9, 15.1; E-J23), with the shape JAX-RS proposed through the coordinator: `JsonMapper.prepareAsync(root, tpe, view, call)` and `preparesAsync`; its two questions answered: a merge and a creation are two kinds (`Merge`, `Create`), and a failure is the access control's own exception, unwrapped |
| XR-PP-C1 | Scala EE Property (its A-P3, `docs/policy/cdi-module.md` section 4) | The policy as the mapper bean's access control under CDI: a request-scoped `AccessControl` bean, `PolicyAccess(session, mapper)` on the `PolicySession` bean, and `PolicyAccess.check` when the container starts, in a separate artifact so that it never collides with an application's own access control | **[V]** Built in 1.1 (11.6 point 10, 16.3; E-J24): the module `scala-ee-json-mapper-policy-cdi`, its extension `PolicyAccessExtension`; the check runs at the priority `LibraryAfter`, after JAX-RS's deployment has preloaded its views. It does not depend on Property's `scala-ee-property-policy-cdi`, which produces the session |
| XR-S5 | Scala EE Servlet | None; possibly later `Json.parse` from bytes, as XR-RS3 (5) | Nothing to do |
| XR-UI11 | Scala EE UI | Read an object with an unknown or missing type key as its declared concrete class | **[D]** Decided by the owner on 2026-12-07, built in 1.0 (`InputRules.unknownType`, 6.7, 9.2) |
| XR-UI4 | Scala EE UI | Scala Native rows of the mapper, for iOS, if its Q-UI8 is answered (b) | Open, not in 1.1. Q-UI8 is decided after UI's spike S4, which needs a macOS runner (its Q-UI7) and has not run; its direction is (b), in the order Property, Validation, the mapper, the client. The mapper's rows would follow Property's and Validation's |
| XR-U4 | `scalajs-ui` 2.0 | `track` and the access field on its forms; a violation document readable on the client | The first part built in 1.0 (J6: 12, 13.3); the second is XR-RS3 (2) |

## 17. Platforms

| Platform | State in 1.0 | Notes |
|---|---|---|
| JVM (JDK 25) | supported | — |
| Native image | supported, tested first | `--exact-reachability-metadata`, no metadata file: the mapper reaches classes only through Reflection's descriptors and dispatchers, and no class is looked up by a name from a document (6.7). J0 ran its whole conformance program so, `subtypesOf` included (A-J2, E-J3) |
| Scala.js in the browser | supported | The shared reader, recommended, or the seam (5.4); bundle sizes measured in J0 (B-J4, E-J3) |
| Scala.js on Node.js | supported | As the browser; the resolver is synchronous and may suspend under JSPI between rounds (9.4, rule 8; XR-O1) |
| Scala Native | **[U]** | No rows in 1.0; nothing in the shared code prevents them (4.1) |

What the shared code must not rely on, and what the mapper does instead **[P]**:

* **Number text.** `Double.toString` gives `1.0` on the JVM and `1` in JavaScript. The writer writes `Float` and `Double` in one notation, ECMAScript's Number::toString, as the shortest text that reads back to the same value **[V]** (A-J3; E-J3, F-J1). Each platform has its own formatter. On the JVM and in a native image it is the JDK's shortest digits (`Double.toString`, Schubfach since JDK 19) in that notation, corrected where the JDK gives two digits and one suffices (`4.9E-324` is `5e-324`). On Scala.js it is `String(d)`, which is that notation, with negative zero kept as `-0`. Both are tested against one shared reference algorithm, which is correct but 18 times slower on the JVM and up to 1 700 times slower on Node.js. J0 found the same text on a million doubles on the JVM and on 120 000 on Node.js, and identical logs on all four targets.
* **Hash order.** A plain `Set` or `Map` is written in its iteration order, which for more than a few elements with identity hash codes differs between platforms and runs **[V]** (E-P2). Set and map holders iterate in insertion order **[D]** (Prop. 7.2). Models that need a stable order use holders or sequences; the conformance programs do.
* **`java.time`** exists on Scala.js only with `scala-java-time`; its codecs are in `-time` (4.1). `java.util.UUID`, `BigInt` and `BigDecimal` are part of the core. **[V]** (E-J7) The codecs give the same text on every target with `scala-java-time` 2.6.0; a program that uses zones needs its time-zone database on Scala.js (`scala-java-time-tzdb`), as the conformance program does. `Year.parse` differs between the JDK and `scala-java-time`, so the codec reads a year itself (F-J4-5).
* **Locales.** `java.util.Locale` does not link on Scala.js without a further library **[V]** (E-V12); the core has no codec for it and formats nothing by locale.
* **Threads.** A mapper is shared between threads; one call, a prepared change and a tracked model belong to one thread, as the models they touch do (Prop. 16). On Scala.js there is one thread.
* **Regular expressions, reflection, class loading, services**: none is used.

---

## 18. Performance and budgets

### 18.1 Concept

**[P]** Everything that depends on types is computed once; a call only walks.

| Computed once | Key | Holds |
|---|---|---|
| A binding | the class and its applied type | bound properties in order, names, forms, constructor plan, subtype table, identity |
| A view's tree | the view and its root type | per node: the selected bound properties, the node below each |
| The name index of a binding | the binding | JSON name to bound property, for input |
| A schema | the type, the view, the use | the tree |

* No cache holds an application object, and none grows with data: all grow with the number of classes, applied types and views a program names (Prop. 23.3 on caches).
* A walk allocates the document it builds, or the plan it records, and nothing per property for binding, view and `permitAll` (B-J3). J0 measured it **[V]** (E-J3, F-J10): what its walk allocated beyond a tree built by hand was the tree's `VectorBuilder`s; the product builds each object's fields and each array at their exact size, which binding and view know. **[V]** (E-J5) The J2 writer fills one reusable frame per depth of the walk and allocates less than the same tree built by hand; `write` of the page of 50 posts takes 0.52 to 0.64 times the old mapper's time.
* Reading goes through the engine's logical properties and Reflection's dispatchers. That is one indirection more than the old mapper's reflective field access. J0's first numbers: `write` of a page of 50 posts takes 0.6 times the old mapper's time with about the same allocation, and the dispatchers cost some 8 µs per page over a tree built by hand **[V]** (E-J3; A-J1, R-J8). Read and merge are measured in J3.
* A number's lexeme is converted once, to the type the binding asks for.
* Phase 1 keeps, per changed object, its planned writes; the plan is proportional to the document, not to the target.

### 18.2 Budgets

All are set after their first measurement, as the siblings do; until then they are directions. The reference documents are the application's: a page of 50 posts in `BlogPost.list`, one post in `BlogPost.full`, and the largest document the survey finds in its tests.

| | What | Direction | Phase |
|---|---|---|---|
| B-J1 | `write` of the reference documents on HotSpot | no slower than `json-mapper` 1.2.0; J0: 0.6 times on a page of 50 posts (E-J3) | J2 |
| B-J2 | `prepare` and `apply` of the same documents | no slower than the old `deserialize`; J3: creating the page of 50 posts from its text 0.86 times the old mapper's time (holders 0.98), merging it into the page it was written from 0.78 (E-J6); after the answer to Q-J16 (draft 0.6) 0.90, 0.98 and 0.79; after J4, without a validator, 0.86, 0.96 and 0.80 on average over five runs, holders 1.02 in two of them (E-J7); after J5b, with the turn after each round and the write-only path, 0.87, 0.97 and 0.78 on average over three runs, holders 1.00 in one (E-J9) | J3 |
| B-J3 | Binding lookup, view step and `permitAll` per property | no allocation; J0: none beyond the tree's builders (F-J10) | J2 |
| B-J4 | The browser bundle of a mapper with ten model classes, with and without a validator (`fullLinkJS`, gzip) | information; J0: the mapper adds 1.16 MB raw and 145 kB gzip to ten models, a validator 55 kB gzip more (E-J3). J6 (E-J10, `sizeReport`): the mapper as built adds 1.18 MB raw and 171 kB gzip to the ten models with Reflection's metadata (199 kB gzip), `scalajs-ui-json` 1.1.7 1.18 MB raw and 156 kB gzip to the same models on `scalajs-ui`'s Property (42 kB gzip), doing less (no merge into an existing object, no problems; it needed four changes to the models to map them at all). Whole programs: 370 kB against 197 kB gzip; the difference is mostly Scala EE Property and Reflection's metadata, which a Scala EE UI page links anyway | J0, J6 |
| B-J5 | `JsJson.fromJs` after `JSON.parse` against `Json.parse`, on a document of 100 kB in the browser | information; J0: 0.32 ms against 0.49 ms on Node.js, and the reader is recommended for its key order (5.4) | J0 |
| B-J6 | `preload` of the application's mapped classes | information | J2 |
| B-J7 | `tracked.changes` on a form model | information; J6 (E-J10), an order of twelve values, an address and twenty identified lines: 33 µs with nothing changed, 33 µs for one value, 72 µs for one value in a line or a line added on Node.js; 7, 6 and 16 µs on HotSpot. **Budget** **[D]** (2026-12-08, as proposed): under 1 ms on Node.js for a form of this size, a frame's sixteenth; met | J6 |

Benchmarks live in `…-bench`, are run on demand and are not part of the build's verification, as in the siblings.

---

## 19. Decision records

Each record states the decision and the alternatives that lost. Every record is in the state *Proposed*: none is accepted, and those that depend on an open question say so.

**ADR-J01 — A successor, not a port.** *Proposed.*

* **Decision.** A new project on Scala EE Reflection, the Property Framework's resolution engine and Scala EE Validation. The old mapper's concepts are kept (3.1): merging with identity kept, two phases, the prepared change, the loader as the authorisation boundary, collected errors with paths, `@type`. Its code is not ported.
* **Rejected:**
  * Porting `json-mapper` 1.2.0 to Scala 3.9 on Reflection, with its schema classes, rule classes and entity graphs. It would keep exactly what the request removes.
  * Extending the frontend mapper to the server. It does not merge, validate or select (2.3).
  * A codec library that derives encoders and decoders at compile time (circe, jsoniter-scala, uPickle). Such libraries build immutable values; they have no notion of writing into an existing object, of identity, or of a caller.
* **Evidence.** A two-phase merge and a policy walk on the real engine (E-P39, E-P40, E-P64); the one change they led to, the minimal diff of `setAll`, is in Property's core (Q-P41).

**ADR-J02 — A JSON tree, reader and writer of our own, in an artifact without dependencies.** *Proposed;* Q-J12.

* **Decision.** `scala-ee-json` (5): an immutable tree, numbers as lexemes, a strict reader with limits, a deterministic writer, a seam to JavaScript values.
* **Rejected:**
  * An existing tree (uJson, circe). A dependency for every consumer on every platform, for about the code a parser has; and a mutable tree cannot be a baseline (12).
  * The platform's parsers only. `JSON.parse` rounds numbers beyond 2^53; the JVM has none.
  * A streaming reader. Two phases need the whole document before the first write (ADR-J04).

**ADR-J03 — Bindings derived from the engine's models; state is bound by default; no schema classes.** *Accepted* 2026-12-07 with Q-J14.

* **Decision.** 6.1, 6.2: a binding per class and applied type, from the `PropertyModel`, the mapper annotations and the configuration. Public state is bound, code opts in, `@JsonIgnore` opts out.
* **Rejected:**
  * Opt-in per member as the only mode, as the old mapper. 1,440 annotations that say nothing. It remains available as `Binding.Annotated`.
  * Schema classes. They restate every member; the owner's own review names it a weakness (2.1).
  * Codecs generated per class by a macro. They would describe classes a second time beside Reflection, and a merge needs run-time models anyway.

**ADR-J04 — Documents as trees, two phases, the prepared change as a value, new objects completed in phase 1.** *Proposed;* the last part depended on Q-J1, answered (b) on 2026-12-08: no relation write moves to phase 2 (9.3).

* **Decision.** 9.1, 9.3, 9.7.
* **Rejected:**
  * Writing while reading. Not all errors are known before the first write, and nothing can be validated as it would be afterwards.
  * Writing, then undoing on error. Listeners have seen the changes; a batch is not a transaction (Prop. 11.6).
  * Filling new objects in phase 2, as the pilot did. They could not be validated whole before anything is written.

**ADR-J05 — Every identity a document names passes one resolver, in bulk.** *Proposed.*

* **Decision.** 9.4: `EntityResolver`, asked once per round, answering "existing", "new" or "refused".
* **Rejected:**
  * `load(id, class)` per identity, as today. One query per id, and no way to say that an unknown id is a new object.
  * Trusting an identity the target already holds. It would drop a property the old mapper guarantees.
  * Matching by id inside the mapper only. That is the default resolver, `contained`; a server needs more.

**ADR-J06 — Views are sets of canonical paths, compiled to trees; they select and never permit.** *Accepted* 2026-12-08 with Q-J2: the view is the entity graph's successor.

* **Decision.** Section 7.
* **Rejected:**
  * JPA entity graphs (the request).
  * Names as strings. Not checked, not refactored.
  * View classes on members (`@JsonView`). A fixed set of views per class, decided by the class's author rather than by the use.
  * No selection besides the policy: answer (c) of Q-J2.

**ADR-J07 — Access control is an SPI of the mapper; the policy lives outside.** *Accepted* with Q-J3 (2026-12-06).

* **Decision.** 11.1: `AccessControl`, `ObjectAccess`, `ObjectState`, with `permitAll`. The Property Policy implements it in a bridge module.
* **Rejected:**
  * Rules in the mapper, as `VisibilityRule` today. Forms and other API layers need the same rules (Prop. 23.5).
  * A dependency of the mapper on the policy. The policy does not exist, and the browser does not need it.
  * Rules as annotations on members. They cannot depend on the caller or the object.

**ADR-J08 — Validation per written object, without cascading.** *Accepted* by the owner on 2026-12-06 (Q-J11); verified in J4 (E-J7).

* **Decision.** 10.1: the mapper's walk is the cascade.
* **Rejected:**
  * One call on the root with a change tree, as Val. 9.5 words it. It follows `@Valid` only, validates merged elements in their old state, and has no form for a merged element (10.3).
  * `validateValue` per property, as today. It can evaluate no rule across properties (Val. 2.5).
  * Validating after writing. It needs the undoing that ADR-J04 rejects.

**ADR-J09 — No relation code in the mapper.** *Accepted* 2026-12-08 with Q-J1 (b); required by the request.

* **Decision.** 9.6: the mapper writes the properties a document names and nothing else.
* **Rejected:**
  * A relation SPI in the mapper. The knowledge would stay in the wrong place, as it is today, only behind an interface.
  * Annotations of the mapper's own for the other side. The same, as metadata.

**ADR-J10 — Change tracking by a baseline document.** *Accepted* 2026-12-07 (Q-J8); built in J6.

* **Decision.** Section 12.
* **Rejected:**
  * A dirty flag in the holders. Decided against in Property (Prop. 6.7, Q-P18).
  * Listeners on every holder of a graph. Plain members have no events; registrations need disposal.
  * Leaving it to `scalajs-ui`. The difference must follow the rules of `merge` (12.3).

**ADR-J11 — Subtypes from Reflection's registry, the key `@type`, a closed world.** *Proposed.*

* **Decision.** 6.7.
* **Rejected:**
  * Lists of subtypes in annotations, as today (47 entries).
  * Class names in documents. A document must never choose a class by name.
  * Guessing the subtype from the fields present.

**ADR-J12 — An immutable mapper; what belongs to a request comes through CDI or a derived mapper.** *Proposed.*

* **Decision.** 11.5, 15.1.
* **Rejected:**
  * A mapper per request, as `JsonMapper(validator, loader, inject)` today. Configuration and request are one object.
  * The caller in a thread-local or a context parameter of every call. Hidden on the JVM, meaningless in the browser.

---

## 20. Risks, assumptions and open questions

### 20.1 Risks

| Id | Risk | Likelihood, impact | Mitigation |
|---|---|---|---|
| R-J1 | The Property Policy does not exist; the SPI of 11 is designed against a pilot of 193 lines (**retired** in J5b: the policy exists and the bridge runs on the SPI, E-J9) | High, high | The SPI is small and speaks the engine's terms; phases J1 to J4 run with `permitAll`; the bridge is built before the API is frozen (A-J11); XR-J5 lists what the policy must bring; Q-J3 |
| R-J2 | The ORM is two undecided drafts that differ in references, identity, loading and asynchrony | High, medium | The mapper depends on neither; the resolver and the identity registration serve both; the reference SPI is left open until one is decided (16.4); XR-J4. The ORM asked for it as XR-O4, decided for the mapper's 1.1 (21.4). **Retired** in 1.1: the ORM is one design along draft 0.2 (2.5), and the reference SPI is built (8.4) |
| R-J3 | An application passes a cascading validator, or a factory whose unwrapper differs from the mapper's | Low, medium | Q-J11 is decided (10). **[V]** (E-J7) A cascading factory is exact: the module keeps each call's own violations by their `leaf` (10.3). A factory that unwraps what the mapper leaves wrapped would lose violations: both get the same unwrapper; under CDI `-validation-cdi` adapts one bean for both **[V]** (E-J8) (16.2, 16.3) |
| R-J4 | A prepared change goes stale between its two phases | Medium, medium | `apply()` checks every planned property before its first write and throws with nothing written; a prepared change belongs to one thread and one unit of work (9.7) |
| R-J5 | Numbers in JavaScript: a `Long` beyond 2^53 is rounded by `JSON.parse` and by clients that do not use the mapper | Medium, medium | Numbers are lexemes; the shared reader is exact; the seam makes the loss an error (5.4); `Long` as a string by option (6.4) |
| R-J6 | Binding by default exposes a member nobody meant to publish | Medium, high | The access control must be named (15.2); the policy's default and its check against bindings (XR-J5, items 7 and 8); `@JsonIgnore`; non-public members are never bound; `Binding.Annotated` (Q-J14) |
| R-J7 | New objects are completed in phase 1: a constructor with side effects, or a property whose write changes another object, breaks "phase 1 changes nothing that exists" | Medium, medium | Under answer (a) of Q-J1 relation writes of new objects move to phase 2 (9.3); a model's constructor must not act outside its object, which the guide states |
| R-J8 | Slower than the old mapper: the engine and the dispatchers are one indirection more | Medium, medium | Measured first in J0, with exit and kill criteria (21.1): `write` took 0.6 times the old mapper's time (E-J3); budgets B-J1 and B-J2; the caches of 18.1 |
| R-J9 | Hibernate entities, if Q-J5 is answered with yes: proxies, loads during `write`, `java.util` collections (**retired** 2026-12-08: Q-J5 is answered no) | Medium, medium | 16.7; an `Unwrapper`; views limit what is read; built last, in J7 |
| R-J10 | Existing clients and MCP tools see other documents: more values written, members bound by default | Medium, medium | `@type`, paths, the UUID form and the problem form are kept; `Inclusion.NonEmpty` and `Binding.Annotated` reproduce the old behaviour; the seven deviations are listed (2.7) and decided one by one (Q-J7); the application's documents as golden files in J7. **[D]** (2026-12-08) J7 found five on one feature, D1 to D5, and the owner accepted them (Q-J7) |
| R-J11 | A rule across properties that reads into a nested object sees the old state if the same document changes that object | Low, low | Documented (10.6); Validation has the same limit for live validation (Val. 5.9) |
| R-J12 | Names collide: `@JsonProperty` and `@JsonIgnore` have the simple names of Jackson's, which the application still imports; `Property` already means two things in the family | Medium, low | Different packages; the mapper defines no type named `Property`; Q-J9 and Q-J13 |
| R-J13 | A synchronous resolver on Node.js, if the ORM cannot offer direct style there (Q-O5) (**does not occur**, 2026-12-08: the ORM chose direct style through JSPI, and its resolver suspends between rounds, never in phase 2; XR-O1, 9.4 rule 8) | Medium, medium | Phase 1 is built in rounds, so that an asynchronous `prepare` can be added without touching phase 2 (A-J10); decided with Q-O5 |
| R-J14 | The API is frozen before its consumers exist: the policy, the ORM's integration, the forms of `scalajs-ui` | Medium, high | No freeze before J5; **[E]** on what is designed without its consumer (13.3, the reference SPI); the release is its own question (Q-J10) |

### 20.2 Assumptions

| Id | Assumption | Verified in |
|---|---|---|
| A-J1 | The engine's logical properties and Reflection's dispatchers are fast enough for B-J1 and B-J2 | J0: **verified** for `write`, 0.6 times the old mapper (18.1); J2: `write` 0.52 to 0.64; J3: **verified** for `prepare` and `apply`, 0.78 to 0.98 (18.2); J4: 0.77 to 1.02, holders at the line (18.2) |
| A-J2 | `registry.subtypesOf` gives every concrete described subtype of an open hierarchy, under the application's discovery scope, on every platform | J0: **verified** on HotSpot, in a native image and on Node.js |
| A-J3 | The same model gives the same text on HotSpot, in a native image and on Node.js, numbers included | J0: **verified**, with a formatter per platform (17); J1 for the JSON layer |
| A-J4 | Validation per object without cascading reports what an application expects, and switching cascading off is a small change to Validation's engine | J0: **verified**, and switching cascading off needs no change at all (10.3); J4 |
| A-J5 | Writing a form's model and comparing it with a baseline is cheap enough to ask on every change | J0: **verified** on Node.js (12.3); J6 |
| A-J6 | A browser's mapper without a validator does not carry Validation's engine and catalogue in its bundle | J0: **refuted** for the catalogue's validators (4.1) |
| A-J7 | A mapper annotation on a constructor parameter is found on the logical property without a meta-annotation such as `@field`. Validation left the same point unverified for its constraints (Val. 15.4, XR-V1) | J0: **verified** |
| A-J8 | The application's documents need few resolution rounds | J3, on the reference documents |
| A-J9 | The `JsonMapper` bean and a request-scoped `AccessControl` or `EntityResolver` bean work behind their generated client proxies on every platform | J5: **verified** on HotSpot, in a native image and on Node.js (E-J8), with a producer of the access control and a resolver class, the access control also as a `final class`; the mapper bean itself needs no proxy: it is `@Singleton` (16.3) |
| A-J10 | Phase 1 in rounds admits an asynchronous entry point later without changing the synchronous API or phase 2 | J0: **verified** as a sketch; decided with Q-O5. **Not needed for 1.0** (XR-O1, 2026-12-08): the ORM's resolver suspends under JSPI between rounds, so no asynchronous entry point is built |
| A-J11 | The access SPI carries what a real policy needs: the owner passed down, "only while new", rules that read data | J0: **partly verified** against the pilot's `Policy`: the owner passed down and rules that read data; "only while new" is carried but untested (11.1). J5b: **verified** against the Property Policy as built: the owner passed down along containment, `whileNew` on created objects, managed visibility from facts loaded per call, a `test` on the object; the SPI gained one method with a default, `found` (11.6, point 2) (E-J9) |

### 20.3 Questions for the owner

Every one of these is decided; the last, on 2026-12-08, by the owner's "alles wie empfohlen" to the J7 round: Q-J1, Q-J2, Q-J5, Q-J6, Q-J7, Q-J9, Q-J10 and Q-J12, each as recommended. The first three shape the design and are written out; the others are in the table of 20.3.4. Each kept its options and its recommendation, on which the body was written as a working assumption, and says what depended on it.

#### 20.3.1 Q-J1 — Who keeps both sides of a bidirectional relation consistent?

**What is known.** The old mapper sets the other side itself after it writes a relation, from JPA's annotations (2.1); the request removes that and expects that "the Property Framework takes over". Property 1.0 has nothing that could: `bindBidirectional` keeps the values of two properties of one type equal, it does not relate `post.author` to `user.posts` (2.5). The application has 44 `mappedBy` relations **[V]** (E-J2); the ORM's survey reads its 45 `@OneToMany` as owned collections with cascade and orphan removal **[V]** (E-O8).

**The options.**

| | Option | What it takes | What it means for the mapper |
|---|---|---|---|
| (a) | **A relation feature in Property.** Two properties are declared as the two ends of one relation; a write to one changes the other, whoever writes: the mapper, a form, application code | A new feature in Property, designed in its document: the semantics for one-to-many, one-to-one and many-to-many, the events of the second change, batches, `setAll`, and above all the other side that is not loaded: adding one post must not load all posts of a user. That last point is an ORM matter that Property cannot see | No relation code (9.6). Relation writes of new objects move to phase 2 (9.3). Cycles in every view that selects both ends (8.5). The other side is not validated before the write (10.6) |
| (a′) | **Only the way back from a contained child to its owner.** A child of an owning collection knows its owner; the collection sets it on add and remove | A small feature: one value, always present because the child is inside its owner, nothing to load. In Property, or in the ORM's base trait for entities | As (a), in the small: one back-reference per child |
| (b) | **No inverse members.** A relation has one side; the other is a query ("the orders of a customer"). This is rule 3 of ORM draft 0.2 (ORM 3.1) | A change of the model, not of a framework: the 44 inverse members go, or become queries | Nothing. Documents are trees, cycles are rare |
| (c) | **The ORM keeps them**, as JPA does: consistent after loading and after saving, the application's business in between | Nothing new in Property; the gap between merge and save stays, which is why the old mapper's code exists | Nothing in the mapper; the application's glue fills the gap (9.6) |

**Recommendation.** (b) for the models that are rewritten for the ORM anyway, with (a′) where the way from a child to its owner is really needed; decided together with the ORM's model. The reasons: the hard cases of (a) are not Property's to solve; (b) removes the problem rather than moving it; and the mapper is the same under every answer, so nothing here waits for the decision.

**If the answer is (a)**, it becomes a requirement on Property (XR-J2) and a section of Property's document; the mapper's part is limited to 9.3 and 8.5.

**What depends on it.** Property (a new feature, or none). The ORM's model: rule 3, its owned collections, Q-O7. In this document: 8.5, 9.3, 9.6, 10.6 and ADR-J04's last part. The migration of the 44 relations. The shape of the browser's models.

**Asked again on 2026-12-08** with the recommendation (b), which the ORM's draft 0.6 still proposes as its rule 3. J7's pilot follows it: `InquiryAnswer.inquiry` is gone and nothing in the feature needed it (E-J11).

**Decision** **[D]** (2026-12-08, "alles wie empfohlen"): (b), no inverse members. A relation has one side, the other is a query; Property gets no relation feature, and XR-J2 stays empty. The mapper is unchanged, as it was under every answer: 8.5 and 9.6 have no other side to meet, 9.3 defers no write, and ADR-J04's last part and ADR-J09 stand.

**Refined for 1.1** **[D]** (2026-12-08, the owner's answer to the ORM's Q-O15, ORM 14.3): (b) with (a′) in 1.1; (b) alone holds for 1.0, which does not change. An owned entity names its owner in an `@Owner` member. The ORM sets it inside the collection's mutating call through a hook in Property 1.1 (its XR-O5 to Property, so the mapper's XR-J2 stays empty) and while it hydrates. Its XR-O6 asks of the mapper's 1.1: the member, marked through the ORM's JSON module as `OrmJson.ref` marks references, is never read from a document and never merged; a document that sets it is refused under strict input rules and ignored with a note otherwise, which is 9.2's read-only case (`read-only`); `write` gives nothing for it by default, or the owner's identity where a view selects it, never the owner as a nested object, so that an owner and its children form no cycle (8.5). The mapper still sets no other side (9.6, ADR-J09): when phase 2 adds a child, Property's hook sets its owner, not a planned write. What the option table names for (a′), "as (a), in the small", shrinks with that: no cycle to meet (8.5), and no write to defer (9.3), to be confirmed in 1.1. Left to check: a new child added to an existing owner is validated in phase 1, before the hook sets its owner (10.6).

#### 20.3.2 Q-J2 — What replaces the entity graph?

**What is known.** A JPA entity graph does two jobs today: it tells Hibernate what to fetch and the mapper what to write and accept (2.2). The request removes it from the mapper. 230 resource methods name one; there are 83 graphs with 73 subgraphs **[V]** (E-J2). The mapper needs a successor for selection in every case (7). ORM draft 0.2 proposes fetch plans and adds that "the plan can shape JSON as well" (ORM 4.2).

**The options.**

| | Option | Consequence |
|---|---|---|
| (a) | **Two values in one currency.** The mapper has `View[E]`, the ORM has its fetch plan; both are built from canonical paths. Where one should follow from the other, the ORM's integration derives it | Each does one job. A view can select scalar properties and whitelist input, which a fetch plan does not do: a plan names references to resolve, and "owned children are not part of a plan; they always come" (ORM 4.2). Two declarations where the two differ, one where they coincide |
| (b) | **One object for both**, the ORM's fetch plan | One declaration. JSON then has no selection of its own: an aggregate is written whole, only references are shaped. Today's `BlogPost.list` against `BlogPost.full` has no successor, nor has the input whitelist; MCP tools keep a second mechanism |
| (c) | **No selection.** The policy decides what a caller sees; everything loaded and readable is written | The least to learn. Large documents for lists; no input whitelist; no view for tools |

**Recommendation.** (a), with the convenience of (b) as a derived view. The two jobs differ in kind, and the double use is what forced today's graphs to be written for fetching and reused for JSON (7.2, rule 8).

**What depends on it.** Section 7 stays in every answer, because the mapper needs selection for tools and for input at least. 16.4 and the ORM's design of `Fetch` (Q-O2). How the 230 uses are rewritten: as a view, or as a plan and a derived view. Schema export per view (13.1).

**Since the ORM's draft 0.6** the ORM has no fetch plan: Q-O2 is withdrawn and a collection is loaded when it is first read (ORM Q-O12). Option (b) has no object left to be, and (a) comes down to the view alone: what a view selects is what `write` reads, so it also decides what is loaded (XR-O3). **Asked again on 2026-12-08** with the recommendation that the view is the successor and that there is no second declaration. J7's pilot writes `Inquiry.full` as a view (E-J11).

**Decision** **[D]** (2026-12-08, "alles wie empfohlen"): the view is the successor of the entity graph, and nothing is declared beside it. ADR-J06 is accepted. The 230 uses name views; what a view selects is what `write` reads and so what it loads, and a merge loads what its document names, in phase 1 (8.1, 9.1; the ORM's XR-O3, decided the same day).

#### 20.3.3 Q-J3 — In which order are the mapper and the Property Policy designed and built?

**What is known.** The request wants the policy to run "over the properties" in the backend. Property's document makes it a module of its own above the engine, used by the mapper, forms and API layers (Prop. 23.5, Q-P52). It exists as a pilot (E-P64). The mapper meets it at one place, the SPI of 11. The owner works on one repository at a time.

**The options.**

| | Option | Consequence |
|---|---|---|
| (a) | **The policy first**: its architecture and its build, then the mapper | Section 11 is written against a real API. The mapper waits, and the policy is built without the consumer that walks graphs for it |
| (b) | **Together**: one architecture, the policy as a module of this project | One design. It contradicts Q-P52: forms and API layers would depend on the mapper's project to get the policy |
| (c) | **In turn, in two projects**: the mapper fixes only the SPI; the policy gets a project and an architecture of its own | The mapper's phases J1 to J4 need no policy. The SPI is at risk until the policy exists (R-J1) |

**Recommendation.** (c), in this order: (1) this document; (2) the policy's architecture on paper, after which section 11 is revised against it; (3) the mapper's J0 to J4; (4) the policy's build; (5) J5, the bridge. Both designs then exist before either API is frozen, and the mapper is usable in the browser after step 3.

**What depends on it.** Section 11 and 13.3. The module `scala-ee-json-mapper-policy` and its name. The order of the roadmap (21.2). When the backend can go live: not on `permitAll`.

**Decision** **[D]** (2026-12-06, "Ja, genauso machen, ohne alternative"): (c), in turn, in this order: (1) the mapper's CDI modules, J5a (16.3); (2) the Property Policy's architecture on paper, with the owner's `ManagedProperty` (11.3, rows 11 to 13), after which section 11 is revised against it; (3) the policy's build; (4) J5b, the bridge. Where the policy's module lives is for its architecture to say (Prop. 23.5).

#### 20.3.4 Further questions

| Id | Question | Recommendation | Depends on it |
|---|---|---|---|
| Q-J4 | Is a policy evaluated in the browser? | **[D]** Decided by the owner on 2026-12-06 ("Wir brauchen noch einen Modus in dem alles erlaubt ist damit wir im client auch den mapper nutzen können, dort brauchen wir aber keine policy"): no, as recommended. The client runs `JsonMapper.permitAll`, the mapper's mode, built in J2; the policy gets no such mode and is not linked into a client; the server sends what the caller may write as data (11.4, 13.3). The SPI allows the other answer later | 11.4, 13.3; the policy needs no Scala.js rows for the mapper (the policy's RQ10, RQ12) |
| Q-J5 | Must the mapper serve today's Hibernate entities, so that the backend can move before the ORM exists? | Only if the backend is to move before the ORM: then as a limited aid, built last (16.7). Otherwise no, and `java.util` collections stay unbound. Asked again on 2026-12-08 with the recommendation no, since the backend moves with the ORM. **[D]** Decided by the owner on 2026-12-08 ("alles wie empfohlen"): no. J7 built no aid; R-J9 is retired | 6.4, 16.7, J7; R-J9 |
| Q-J6 | Does the mapper write into objects only, or also produce commands without writing (ORM draft 0.1's sparse command)? | Into objects only. The planned and applied changes are values an ORM can read (9.7); no command mode in 1.0. **[D]** Decided by the owner on 2026-12-08 ("alles wie empfohlen"), as recommended | 9.7, 16.4 |
| Q-J7 | Which of the seven deviations from the old mapper (2.7) may existing clients and tools see? In particular: `Inclusion.All` or `NonEmpty` as the default (8.2), and a view that also limits new objects (7.2) | Keep the wire format: `@type`, paths, UUIDs, the problem form. Take each deviation as proposed for new clients; give the old clients a mapper configured with `Inclusion.NonEmpty` until they merge. **[V]** J7 measured what such a client sees on one feature (E-J11): five deviations, D1 to D5 of `docs/j7/report.md` (the problem form's added fields, the messages, a local time's seconds, no type key outside a hierarchy, key order); asked on 2026-12-08. **[D]** Decided by the owner on 2026-12-08 ("alles wie empfohlen"): the wire format is kept, D1 to D5 are accepted, and today's clients get a mapper with `Inclusion.NonEmpty` until they merge; `Inclusion.All` stays the default (8.2) | 8.2, 7.2, 9.2, 14.3; R-J10 |
| Q-J8 | What belongs to 1.0: the prepared change, schema export, `Patch[T]`, change tracking? | **[D]** Decided by the owner on 2026-12-07 ("alle mit ja beantwortet"): all four, as recommended. The first three are used today (174, 21 and 4 uses); tracking replaces the frontend's dirty flag | 9.7, 9.8, 12, 13; the size of J3 to J6 |
| Q-J9 | Annotations of the mapper's own (6.9), or shared with another member of the family? | Its own, in the mapper. No other member needs them; Property's core defines none (ADR-P11). **[D]** Decided by the owner on 2026-12-08 ("alles wie empfohlen"), as recommended and as built | 6.9; R-J12 |
| Q-J10 | The owner decided on 2026-12-05 that nothing is published until every member of the family is at 1.0 **[R]**. Does that rule include the mapper, which was not a project then? And does XR-J1 go into Validation 1.0 or into a 1.1? | The rule is the owner's, and this document does not reinterpret it. What it can say is the cost: the mapper's 1.0 follows J6 and needs the Property Policy (J5) and a form of `scalajs-ui` on Scala EE Property (J6), neither of which exists. The recommendation is to let the first release be the members that are at 1.0 and to add the mapper as a later member; XR-J1 is additive and can then be a Validation 1.1. If the mapper is included, XR-J1 belongs in Validation 1.0. **[D]** Decided by the owner on 2026-12-08 ("alles wie empfohlen", with the recommendation of the J7 round, which J5 to J7 had overtaken): the mapper is part of the family's joint 1.0, released with the others (`docs/release.md`), and XR-J1 is not needed, since J4 built validation per object on Validation's public `traversal` (16.2) | 21; Validation's release; when the finished members are published |
| Q-J11 | Does the mapper validate every object a document writes into (10.1), or only along `@Valid`, as a single call on the root would (Val. 9.5)? | **[D]** Decided by the owner on 2026-12-06 ("@Valid brauchen wir ja nicht, weil der Mapper ja eh den kompletten baum durchgeht"): every object a document writes into or creates, each by a call of its own, without cascading, as recommended. It revises the wording of Val. 9.5 and needs no change to Validation's engine (10.3). Built in J4 | 10, ADR-J08, XR-J1; R-J3 |
| Q-J12 | A JSON layer of the family's own, `scala-ee-json`, also offered to the ORM for its wire format? | Yes (5.5). One reader and writer in the family instead of two. **[D]** Decided by the owner on 2026-12-08 ("alles wie empfohlen"): offered; whether the ORM takes it is the ORM's decision | 4.1, 5, 16.4 |
| Q-J13 | Names: project `scala-ee-json-mapper`, packages `com.anjunar.scalaee.json` and `com.anjunar.scalaee.json.mapper`, artifacts `scala-ee-json` and `scala-ee-json-mapper-*`? | **[D]** Accepted, as recommended, by the owner's blanket yes of 2026-12-07 ("alle mit ja beantwortet"), which answered every open question of the J5b report; the J6 report lists this reading so that he can object | everything that is published |
| Q-J14 | Is public state bound by default (`Binding.All`), or only annotated members (`Binding.Annotated`), as today? | **[D]** `BindingMode.All`, as recommended, by the owner's blanket yes of 2026-12-07 ("alle mit ja beantwortet"); the J6 report lists this reading so that he can object. The access control is named and the policy checks against bindings (R-J6); `BindingMode.Annotated` stays available | 6.2, 11.2; R-J6; the migration of 1,440 annotations |
| Q-J15 | May a document reorder a set holder? `SetProperty.setAll` keeps the elements it keeps in place (Prop. 7.5), so a document that only reorders a set changes nothing (F-J3-1); the old mapper took the document's order | **[D]** Decided by the owner on 2026-12-06 ("Hmm??? Ein Set hat doch keine Reihenfolge?"): a set has no order; the holder's order stays, as recommended and built. A client that needs an order uses a list | 9.5; the old `OrderingSpec` |
| Q-J16 | Does one call create one object per class and identity, when the resolver answers `New` for the same identity at two places of a document? Until draft 0.6 each place got its own object (F-J3-3) | **[D]** Decided by the owner on 2026-12-06 ("Ja, hört sich sehr gut an, genauso bauen"): one object per class and identity; places that contradict each other are a problem of the document, `identity-conflict`, and nothing is written; places that agree, or a later place that gives only the identity, are fine. Implemented in draft 0.6 | 9.4 (rule 9), 9.5, 14.2 |
| Q-J17 | Does changing a nested object or an element need a write grant on the property that holds it? Drafts up to 0.9 said no in 11.1; the build says yes (PP F19) | **[D]** Decided by the owner on 2026-12-06 ("Alles ja so..."): yes, as recommended, as built and as the old mapper did: a holder that may not be written is compared, not decoded. Separating "edit the elements" from "add and remove them" would need a second question per holder in the SPI; no rule of the application needs it **(src)** | 11.1, 9.2 (refinement 1); the policy's grants (PP 5.3, 11.6) |
| Q-J18 | May the mapper write a property the caller may write and not read, such as a password or a site's secret (PP F1)? Today refinement 2 drops it | **[D]** Decided by the owner on 2026-12-06 ("Alles ja so..."): yes, as recommended, for properties that hold no objects: planned without a comparison, no value before in the plan, strict problems only where they do not depend on the stored value (11.6, point 1). **[V]** Built in J5b (E-J9). Otherwise the policy refuses a write grant without a read grant and secrets need an operation of their own | 9.2 (refinement 2), 11.1, 11.6; J5b; the migration of four rules (PP 11.6) |

### 20.4 Requirements on the sibling projects

* **XR-J1 Validation**, narrowed by J0. Optional: a non-cascading validator derived from an existing factory; Validation's public `traversal` already gives the behaviour (10.3). And the wording of Val. 9.5 (16.2). Additive. **Not needed** (Q-J10, 2026-12-08).
* **XR-J6 Validation**, an alternative to RR-J2. `@Constraint` names its validators without referencing their objects from the annotation's arguments, so that reading annotations does not keep the catalogue in a browser (4.1; F-J3). Only if the owner finds the cost too high. **Not made**: he accepted the cost on 2026-12-08.
* **XR-J7 Validation.** `scala-ee-validation-property` is published with Validation 1.0; the mapper's validation module depends on it (16.2). Already planned; J4 builds against it, published locally with the owner's consent.
* **XR-J2 Property.** Nothing. If Q-J1 had been answered with (a), or with (a′) in Property, the relation feature would have become a request, designed in Property's document. It is answered (b) (2026-12-08) for 1.0; (a′) follows in 1.1 as an `@Owner` member in the child (21.4). The hook in Property 1.1 that sets it is the ORM's request (its XR-O5), not the mapper's, so this stays empty.
* **XR-J3 CDI.** Nothing new (16.3).
* **XR-J4 The ORM**, to its architecture, whichever draft is chosen: a resolver over its session, with the application's authorisation; the reference type's contract with the mapper (16.4); the ORM in turn asks for the reference SPI (its XR-O4), which comes in the mapper's 1.1 (21.4); identities that exist before a merge; a view derived from a fetch plan, if Q-J2 is answered that way; `scala-ee-json` for its wire format, if Q-J12 is.
* **XR-J5 The Property Policy**, to its architecture: the thirteen points of 11.3; 11 to 13, `ManagedProperty`, are the owner's (2026-12-06). That architecture exists on paper since 2026-12-06 (`scala-ee-property/docs/policy/ARCHITECTURE.md`; the owner decided its four shaping questions and an independent review before it is built, Q-PP11) and asks the mapper in turn (its XR-PP1): the bridge on the SPI as built, the check of bound classes against the policy's coverage at startup, and a revision of 11.2, 11.3 and 13.3 against it, which is step 2 of the order of Q-J3. The review is done (PP draft 0.4, E-PP3), and draft 0.10 of this document revises 11, 13.3 and 21.2 against it: XR-J5 is answered on paper (11.3), and the mapper's answers to XR-PP1 are 11.6. It confirms Q-J4: the policy has no mode that permits everything. **[V]** J5b built the bridge and the mapper's answers 1 to 3, 5 and 7 (E-J9); the policy made `Policy.resolver` public for point 7.
* **RR-J1 Reflection.** The documented order of `properties`, own members before inherited ones. The mapper joins Validation's RR-V4, which Reflection's session has proposed to its owner for 1.0.1 **(doc)** (Val. 9.2).
* **RR-J2 Reflection**, an alternative to XR-J6. The construction of annotations reachable per annotation class that a program asks for, not for every described class at once (4.1; F-J3). **Not made**, as XR-J6.
* **RR-J3 Reflection.** Its TASTy inspector stopped on a Scala.js source that calls the `js.JSON.stringify` facade ("undefined: scala.scalajs.js.JSON.stringify", R111); a reproduction, and a fix or a documented limit (F-J13).
* **`scalajs-ui`** is no member of the family but a precondition for the browser: its move to Scala EE Property (2.5).

---

## 21. Roadmap and acceptance criteria

All of this section is **[P]**.

### 21.1 Proof of concept J0

**Goal.** To verify the assumptions of 20.2 before the product is designed in detail, as Validation's AP0 did. J0 is throwaway code; its results revise this document.

**Scope.**

1. **Binding and creation** for six shapes of model: a class of holders; a class with constructor `var`s and defaults, as the browser's models are; an immutable case class; a sealed hierarchy and an open one; a generic `Data[T]`; an enum. Written and read back, with one conformance log on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS` (A-J2, A-J3, A-J7).
2. **A merge** in two phases with resolution rounds, matching by identity, a plan and its stale check (A-J10).
3. **Validation per object** on Validation's real engine: the three findings of 10.3 as tests, and a prototype of the call without cascading on a private copy of the engine (A-J4). J0 needed no copy: Validation's public `traversal` was enough.
4. **A view's tree and the access walk**: no allocation per property with `permitAll`; the pilot's `Policy` behind the SPI, with its inherited rule and its owner rule (A-J11, B-J3).
5. **The browser**: bundle sizes with and without a validator; the seam against the shared reader (A-J6, B-J4, B-J5).
6. **A baseline difference** on a model shaped like the browser's (A-J5).
7. **First numbers** for `write` against `json-mapper` 1.2.0 on one reference document (A-J1).

**Exit criteria.** The logs are identical on all targets. Per-object validation reports all three cases of 10.3 that a call on the root misses. The SPI carries the pilot's owner rule without the mapper knowing an owner. `write` is within three times the old mapper's time before any optimisation. Each assumption of 20.2 that names J0 is marked verified or refuted, with its evidence.

**Kill criteria**, each of which sends the design back: Reflection cannot construct the browser's style of model on Scala.js; `subtypesOf` is incomplete in a native image; the engine's indirection costs more than ten times the old mapper with no way to remove it; a browser bundle that cannot drop the validator and exceeds what the owner accepts.

**Result** (2026-12-06; `docs/j0/report.md`, E-J3). All four exit criteria are met: 18 scenarios give identical logs on HotSpot, in a native image and on Node.js after both links; the calls per object report all three cases of 10.3; the pilot's owner rule passes through the SPI; `write` takes 0.6 times the old mapper's time. Of the kill criteria the first three do not apply. The fourth is half met and the owner's call: a browser drops the validator and its engine, but keeps about 20 kB gzip of Validation's validators when the mapper reads annotations and Validation is on its class path (4.1). J0 ran before the policy's architecture was written, against the order Q-J3 recommends; it used the pilot, so A-J11 is verified only as far as the pilot reaches.

### 21.2 Phases

| Phase | Content | Needs | Acceptance |
|---|---|---|---|
| J0 | The proof of concept | Reflection 1.0, Property and Validation as published locally | 21.1; a report |
| J1 | `scala-ee-json`: tree, reader, writer, limits, the seam | — | A conformance suite of accepted and rejected texts, identical on all targets; round trips; exact numbers; the scan finds no dependency |
| J2 | Bindings, annotations, codecs, views, `write`, schemas without constraints, `preload` | J1 | Conformance programs; every startup error of 6.10 as a negative test; B-J1, B-J3, B-J6 |
| J3 | `read`, `prepare` and `apply`, the resolver's rounds, collections, input rules, problems, `Patch` | J2 | The pilot's scenarios (E-P39); the old mapper's tests as a regression list; on random graphs, merging what was just written changes nothing and notifies nobody; B-J2 |
| J4 | Validation, JSON names in paths, constraints in schemas, `-time` | J3; XR-J1 in Validation, or the fallback | The findings of 10.3 as tests; violations with document paths; schemas as golden files |
| J5 | J5a: the CDI modules. J5b: the policy's bridge, and in the core points 1 to 3 of 11.6 (write-only properties, a turn after each resolver round, the reach of a view) | J5a: CDI 1.0. J5b: the Property Policy built (Q-J3), Q-J18 | J5a: A-J9; request-scoped resolver and access control. J5b: A-J11; the application's 19 rules expressed and asked through the SPI; the eight points of 11.6 |
| J6 | The client: `track`, `@JsonInline`, the access field; the API freeze, `apiCheck`, the guide | J5; a form of `scalajs-ui` on Scala EE Property | B-J4, B-J7; every **[E]** decided |
| J7 | Migration aids, if Q-J5 asks for them; a pilot on one feature of the application | Q-J5; the application | The feature's documents equal the old ones but for the deviations accepted in Q-J7 |

**J1 is done** **[V]** (E-J4): the conformance program of 11 scenarios prints the same 338 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`, on Scala 3.9.0 (and on HotSpot and Node.js on 3.10.1); the scan finds the Scala library only.

**J2 is done** **[V]** (E-J5): the mapper's conformance program of 14 scenarios prints the same 290 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`, on Scala 3.9.0 (and on HotSpot and Node.js on 3.10.1); sixteen kinds of startup error fail as `BindingException`s, one more cannot be seen (F-J2-4); B-J1 0.52 to 0.64, B-J3 met, B-J6 72 ms cold and under 1 ms warm for seven classes.

**J3 is done** **[V]** (E-J6): the mapper's conformance program of 35 scenarios prints the same 737 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`, on Scala 3.9.0 (and on HotSpot and Node.js on 3.10.1). It holds the pilot's merge scenarios on the pilot's model, the old mapper's input tests as a regression list of 29 lines, two of them changed by design, and 60 pairs of random graphs on which merging what was just written plans nothing, notes nothing and notifies nobody. B-J2 0.78 to 0.98 (0.79 to 0.98 after draft 0.6). Draft 0.6 adds the owner's answer to Q-J16 (9.4, rule 9) and its scenario `merge-identities`: 36 scenarios, 785 lines on every target; reading a written gallery creates one object per identity (4, not 6), and the random graphs give a customer's home and its addresses one object per identity.

**J4 is done** **[V]** (E-J7): every object a document writes into or creates is validated by a call of its own, without cascading, as the owner decided (Q-J11); violations have document paths with JSON names, schemas for `Create` and `Update` carry the constraints, and `-time` has the codecs of twelve `java.time` types. The mapper's conformance program of 42 scenarios prints the same 877 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`, on Scala 3.9.0 (and on HotSpot and Node.js on 3.10.1). The three findings of 10.3 are tests beside one call on the root with a change tree, a cascading factory gives the same problems, and the schemas are golden files. XR-J1 was not needed: Validation is consumed as published locally from its master.

**J5a is done** **[V]** (E-J8): `scala-ee-json-mapper-cdi` and `scala-ee-json-mapper-validation-cdi` (16.3). Their conformance program of 7 scenarios in CDI's test kit prints the same 54 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`, on Scala 3.9.0 (and on HotSpot and Node.js on 3.10.1): the mapper bean, injected without a proxy, and a bean that injects it, the deployment problems without and with two access controls, the application's own mapper and validator, a request-scoped access control and resolver per request, the SPIs and a customizer as beans, validation with JSON names through `scala-ee-validation-cdi`'s factory, and one unwrapper for both. The mapper's own conformance program is unchanged by the `@reflect` of two traits. J5b, the bridge, follows the policy (Q-J3).

**J5b is done** **[V]** (E-J9): `scala-ee-json-mapper-policy`, `PolicyAccess(session, mapper)` on the Property Policy as built, and in the core points 1 to 3 of 11.6: write-only properties (Q-J18), `AccessControl.found` after each round of the resolver, `JsonMapper.reach`. Its conformance program of 7 scenarios prints the same 178 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`, on Scala 3.9.0 (and on HotSpot and Node.js on 3.10.1): the startup check, reaches and bounds, writes for five callers with managed visibility loaded once per call, merges with a password written unseen, the turn after a round, the holder's grant, and the application's 19 rule classes asked through the mapper, each as the application's table states. A-J11 is verified. The mapper's program changed in two scenarios, as Q-J18 demands; B-J2 holds. It costs 2.7 kB gzip in the mapper's Scala.js program (F-J5b-1), which the owner accepted on 2026-12-08.

**J6 is done** **[V]** (E-J10): `track` and `Tracked` (12), the access field as an opt-in (13.3), input through an inlined map and the rule of one such map (6.9); the API frozen with `apiCheck` (self-test, seven modules against themselves, PASS); the guide (`docs/guide.md`, its examples a suite on the JVM and Node.js). The mapper's conformance program of 47 scenarios prints the same 955 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`; the policy's and the CDI programs are unchanged. B-J4 and B-J7 are measured (18.2). Every **[E]** of this document is decided: the access field ships as an opt-in.

**J7 is done** **[V]** (E-J11): no migration aid (Q-J5, answered no); a pilot on the application's feature "requests" (`pilot/`, `pilotCheck`). Twelve documents of `json-mapper` 1.2.0, written on the application's own classes, rules, graph and validator in a clone of it, against the same requests on the port; every difference is one of five deviations, D1 to D5, which Q-J7 is asked to accept. The pilot's 15 scenarios print the same 106 lines on HotSpot and on Node.js. The published modules are unchanged; 1.0 is prepared as in the siblings (`docs/release.md`), the version stays `1.0.0-SNAPSHOT` until the owner's release commit.

**The owner's answers to the J7 round** **[D]** (2026-12-08, "alles wie empfohlen"): every question as recommended (20.3), so J7's acceptance holds with Q-J7's five deviations accepted, and no question of this document is open. The ORM's XR-O1 and XR-O3 are met by documentation (8.1, 9.1, 9.4) and a scenario of the conformance program, `merge-loading` (E-J12): 48 scenarios, 1,007 lines, the same on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`. The published modules are unchanged.

**F-RS7-1, in 1.0** **[D]** (2026-12-08, "Mach es in 1.0"): Scala EE JAX-RS's pilot (its `docs/rs7/report.md`) met 6.7's open case at the application's service root, `Seq[DTO]` with `Table[C]` and `Data[E]` among `DTO`'s subtypes: no module could be written. A subtype with type parameters of its own is now no candidate of a position of its supertype, and an object or a type key of it there gets its reason (6.7). The change is inside `Form.Obj`, the writer's and the reader's messages; the API is unchanged (`apiCheck`). The scenario `generic-subtypes` makes 49 scenarios, 1,017 lines, the same on every target (E-J13).

Phases J1 to J4 need neither the policy nor the ORM. The browser can use the mapper after J4, with what J6 adds for it; the backend after J5.

### 21.3 Tests and conformance

* **Conformance programs** are `main` programs whose logs are compared with golden files on HotSpot, in a native image and on Node.js, as in the siblings (4.4).
* **Properties over random graphs**: `read(write(x))` equals `x`; merging what `write(x)` gave into `x` plans nothing; a merge keeps every holder's identity and delivers at most one notification per property; a failed `prepare` changes nothing.
* **A scan of the sources** finds no `java.lang.reflect`, no internal package of a sibling, no `jakarta.` and no `javax.` (4.2).
* **Security tests**: a document cannot name a class; an identity always reaches the resolver; the reader's limits hold; a property the caller may not read cannot be probed through strict errors (9.2).
* **`apiCheck`** guards the public API from 1.0 on.
* **The old mapper's review findings** (2.1) are a checklist: each has a test that shows it gone.

### 21.4 After 1.0

What is decided for a later version; none of it changes 1.0. The ORM's two rows are built on `master` (1.1.0-SNAPSHOT, E-J14); the rows from the Anjunar Stack's plan (its A-J2 to A-J6, the owner's yes of 2026-12-08) are 1.1's further work.

| Version | What | Source | Notes |
|---|---|---|---|
| 1.1 | The reference SPI (16.4): a reference adapter on the builder for the ORM's `Ref[T]`, references written as `null`, `{"id": …}` or the loaded target, read through the resolver's rounds and never merged into, planned and tracked by identity, with their schema | the ORM's **XR-O4** (ORM 14.1), **[D]** the owner, 2026-12-08 ("Nach 1.0, im Mapper 1.1") | **[V]** Built (8.4, E-J14): `reference(adapter)`, `spi.ReferenceAdapter`, `Form.Ref`. Additive; `apiCheck` against 1.0.0 at zero problems. Two differences from the request (16.4): no `unresolved`, and `{"id"}` instead of the 1.0 codec's id string |
| 1.1 | The owner pointer (Q-J1 (b) with (a′)): an owned entity's `@Owner` member, marked through the ORM's JSON module as `OrmJson.ref` marks references, is never read from a document and never merged; a document that sets it is 9.2's read-only case (`read-only` under `strict`, ignored and noted under `lenient`); `write` gives nothing for it, or the owner's identity where a view selects it, never the owner nested, so it makes no cycle (8.5). Property's hook sets it, the mapper sets no other side (9.6) | the ORM's **XR-O6** (ORM 14.1, design in its 14.3; Q-O15), **[D]** the owner, 2026-12-08 ("@Owner-Feld im Kind, in 1.1") | **[V]** Built (8.5, E-J14): `ownerPointer[A]`, `BoundProperty.ownerPointer`; written only where a view names it. Refines Q-J1 (20.3.1): (b) holds for 1.0. Needs Property 1.1 with the ORM's XR-O5 for the hook. A new child is validated in phase 1 with its owner pointer unset, since the hook sets it in phase 2 (10.6): a constraint on an owner pointer would refuse every new child, so the ORM puts none there. Additive; `apiCheck` against 1.0.0 at zero problems |
| 1.1 | JDK types: `java.math.BigDecimal` and `BigInteger`, `java.net.URI`, `java.util.Locale` (the JVM only), `java.util.Optional`, boxed Java values, arrays other than `Array[Byte]` (6.4) | the Anjunar Stack plan's **A-J2** (its audit, 6.5), **[D]** the owner, 2026-12-08 | **[V]** Built (6.4, E-J15). Forms of the core, additive; `apiCheck` against 1.0.0 at zero problems |
| 1.1 | Names and exclusions per member on the builder, `.bind[E](_.name(…).ignore(…))`, for classes one cannot annotate (6.9, 15.2) | the plan's **A-J3** | **[V]** Built (6.9, 15.2, E-J16). `Members[E]` and `Builder.bind`, additive; `apiCheck` against 1.0.0 at zero problems |
| 1.1 | Views by name, a default view per class, a view mounted below a position (7.3) | the plan's **A-J4**, for `@EntityGraph` to `@UseView` | **[V]** Built (7.2 rule 10, 7.3, E-J17). `View.mount`, `mountAt`, the builder's `view` and `defaultView`, the mapper's `views`, `view[E]`, `defaultView[E]` with defaults; additive, `apiCheck` against 1.0.0 at zero problems |
| 1.1 | Parameters for `type-mismatch`, `null-not-allowed`, `required` and the other codes, German messages (14.2) | the plan's **A-J5** | **[V]** Built (14.2, E-J18). Parameters for every code, `ProblemMessages` with `english` and `german`, the builder's `messages`, `Problem.in`, `Problems.in`, `Note.in`, `Note.parameters`; additive, `apiCheck` against 1.0.0 at zero problems |
| 1.1 | The requests of other members that this document did not record: JAX-RS's XR-RS3, Servlet's XR-S5, UI's XR-UI4 (the audit's F-AS1), and the stale texts its F-AS11 names | the plan's **A-J6** | **[V]** Done in draft 0.25: 16.8 records them, 16.5 is revised; the summary, 2.5, 16.4, 16.6, R-J2 and "Builds on" corrected. Two parts of XR-RS3 were then built in draft 0.26 (next row) |
| 1.1 | Two parts of JAX-RS's XR-RS3: the problems' JSON form read back (14.3); a view of another class refused in the forms that take a `Type` (15.1) | JAX-RS's **XR-RS3**, on the owner's delegation of 2026-12-08 | **[V]** Built (14.3, 15.1, E-J19) |
| 1.1 | A bare identity, a string or a number, read where a reference is read, as `{"id": …}` (8.4) | the ORM's **F-W7-1** | **[V]** Built (8.4, E-J19) |
| 1.1 | An object's identity as JSON, `identityJson` (15.1) | the plan's **A-J7**, for JAX-RS's A-RS11 | **[V]** Built (15.1, E-J20) |
| 1.1 | A tracked model's views, `Tracked.view` and `Tracked.always` (12.2) | JAX-RS's A-RS11 (3) | **[V]** Built (12.2, E-J21) |
| 1.1 | A version, `Builder.version`, and the problem `stale` (6.8) | the ORM's WP21 | **[V]** Built (6.8, E-J22) |
| 1.1 | The access control's turn before a call, `AccessControl.prepare` and `prepareAsync`, `JsonMapper.prepareAsync` (11.6 point 9) | Property's **XR-PP-C2** | **[V]** Built (11.6, E-J23) |
| 1.1 | The policy's access control as a CDI bean, with the startup check: `scala-ee-json-mapper-policy-cdi` (11.6 point 10, 16.3) | Property's **XR-PP-C1** | **[V]** Built (16.3, E-J24) |
| 1.1 | Whether one view covers another, `covers(tpe, reading, writing)` (7.3) | JAX-RS's **F-ER-1**, the owner's decision | **[V]** Built (7.3, E-J25) |
| 1.1 | The builder's JSON names before `build()` and for a builder never built (10.4) | the stack move's **F-C4-3** | **[V]** Fixed (10.4, E-J26) |
| 1.1 | The builder's identity, version and owner pointers bound under `BindingMode.Annotated` (6.2) | the stack move's **F-C4-5** | **[V]** Fixed (6.2, E-J27) |
| 1.1 | `forMapper` without `NoCascade` (10.3, 15.2) | the stack move's **F-C4-7** | **[V]** Fixed (10.3, E-J28) |
| 1.1 | A reach without a property not taken to the policy session (11.6 point 9) | the stack move's **F-C4-14** | **[V]** Fixed (11.6, E-J29) |

---

## Appendix A — Evidence

| Id | Kind | What | Where |
|---|---|---|---|
| E-J1 | src, doc | The survey of 2026-12-05: `json-mapper` 1.2.0 (`cb3382d`), its use in `anjunar-stack` (`38b80ce8`), `scalajs-ui-json` (`scalajs-ui` 1.1.7, `bd67654`), the sibling documents; the gaps G1 to G12 | `docs/MATERIAL.md` |
| E-J2 | code | Text counts in `anjunar-stack` and line counts of the two old mappers, with the patterns used. Counts are approximate: a pattern can match a comment, and the frontend's counts are limited to files that import the frontend mapper | `docs/evidence/E-J2-usage-counts.txt` |

| E-J3 | code, run | The proof of concept J0 of 2026-12-06: its report with the findings F-J1 to F-J14; the conformance log of 18 scenarios on four targets, bundle sizes and their attribution, the browser probe, the JVM bench against `json-mapper` 1.2.0. The code is `j0/`, throwaway | `docs/j0/report.md`, `docs/j0/evidence/` |

| E-J4 | code, run | Phase J1 of 2026-12-06: `scala-ee-json` built as a product; the conformance summaries on four targets (Scala 3.9.0) and two (3.10.1), the forbidden-API, source and dependency scans, the test run; the report lists the seven defects of J0's JSON layer it fixed (D1 to D7) | `docs/j1/report.md`, `docs/j1/evidence/` |

| E-J5 | code, run | Phase J2 of 2026-12-06: the mapper's bindings, views, `write` and schemas; the conformance summaries on four targets (Scala 3.9.0) and three (3.10.1), the unit tests, the scan of the mapper's class files, the benchmark (B-J1, B-J3, B-J6); the report lists six findings and ten decisions | `docs/j2/report.md`, `docs/j2/evidence/` |

| E-J6 | code, run | Phase J3 of 2026-12-06: `read`, `prepare`, `apply` and `Patch`; the conformance summaries on four targets (Scala 3.9.0) and three (3.10.1) with the pilot's scenarios, the old mapper's tests as a regression list and 60 random graphs, the unit tests, the scan of the mapper's class files, the JSON layer's conformance summaries and tests after its one addition, the benchmark (B-J2); the report lists ten findings and twelve decisions | `docs/j3/report.md`, `docs/j3/evidence/` |

| E-J7 | code, run | Phase J4 of 2026-12-06: validation per written object, JSON names in violation paths, constraints in schemas, the codecs of `java.time`; the conformance summaries on four targets (Scala 3.9.0) and three (3.10.1), the unit tests, the scans of the class files of the mapper and its two new modules, the first run's difference on Node.js (F-J4-5), the benchmark (B-J2); the report lists ten findings and ten decisions | `docs/j4/report.md`, `docs/j4/evidence/` |
| E-J8 | code, run | Phase J5a of 2026-12-06: the CDI modules; the CDI conformance summaries on four targets (Scala 3.9.0) and three (3.10.1), the mapper's and the JSON layer's summaries unchanged, the unit tests, the scans of the two new modules' class files, Reflection's refusal of proxy shapes for undescribed traits (R131); the report lists the findings and decisions | `docs/j5/report.md`, `docs/j5/evidence/` |
| E-J9 | code, run | Phase J5b of 2026-12-06: the policy's bridge and points 1 to 3 of 11.6 in the core; the bridge's conformance summaries on four targets (Scala 3.9.0) and two (3.10.1), the mapper's with two scenarios revised for Q-J18, the JSON layer's and the CDI program's unchanged, the unit tests, the scan of the bridge's class files, the bundle sizes and B-J2 | `docs/j5b/report.md`, `docs/j5b/evidence/` |
| E-J10 | code, run | Phase J6 of 2026-12-07: change tracking, the access field and inlined input; the conformance summaries on four targets, the unit and guide suites on the JVM and Node.js, `apiCheck`'s summary, the bundle sizes against `scalajs-ui-json` 1.1.7 (B-J4) and the timings of B-J7, pinned to the performance cores | `docs/j6/report.md`, `docs/j6/evidence/` |
| E-J11 | code, run | Phase J7 of 2026-12-08: the pilot on the feature "requests", its old documents from `json-mapper` 1.2.0 on the application at `52314401`, the comparison per scenario on HotSpot and Node.js; every check of 1.0 on Scala 3.9.0 and 3.10.1 | `docs/j7/report.md`, `docs/j7/evidence/`, `pilot/` |
| E-J12 | code, run | The owner's answers to the J7 round of 2026-12-08 ("alles wie empfohlen") and the ORM's XR-O1 and XR-O3: the scenario `merge-loading` of the mapper's conformance program, on four targets, on Scala 3.9.0 and 3.10.1 | `mapper-tests/golden/merge-loading.log`, `docs/j7/evidence/mapper-conformance-summary.txt`, `docs/j7/report.md` (section 8) |
| E-J13 | code, run | Scala EE JAX-RS's F-RS7-1 (its `docs/rs7/report.md`), fixed in 1.0 at the owner's word: a generic subtype is no candidate of a position of its supertype; reproduced first ("Grid.rows: no JSON form for Grid#0"), then `MapperSuite` and the scenario `generic-subtypes` on four targets, on Scala 3.9.0 and 3.10.1 | `mapper-tests/golden/generic-subtypes.log`, `docs/j7/evidence/`, `docs/j7/report.md` (section 9) |
| E-J14 | code, run | 1.1's references and owner pointers (the ORM's XR-O4 and XR-O6, the plan's A-J1): the scenarios `references` and `owner-pointers` of the mapper's conformance program on four targets, on Scala 3.9.0 and 3.10.1, five tests in `MapperSuite`, `apiCheck` against 1.0.0 | `mapper-tests/golden/references.log`, `mapper-tests/golden/owner-pointers.log`, `docs/v1.1/report.md` |
| E-J15 | code, run | 1.1's JDK types (the plan's A-J2): the scenario `jdk-types` on four targets, `MapperSuite`, `LocaleSuite` on the JVM | `mapper-tests/golden/jdk-types.log`, `docs/v1.1/report.md` |
| E-J16 | code, run | 1.1's names and exclusions on the builder (the plan's A-J3): the scenario `member-rules` on four targets, three tests in `MapperSuite` | `mapper-tests/golden/member-rules.log`, `docs/v1.1/report.md` |
| E-J17 | code, run | 1.1's views by name, by default and mounted (the plan's A-J4): the scenario `named-views` on four targets, tests in `MapperSuite` | `mapper-tests/golden/named-views.log`, `docs/v1.1/report.md` |
| E-J18 | code, run | 1.1's parameters and messages (the plan's A-J5): the scenario `messages` on four targets, the parameters in ten other scenarios' golden files, tests in `MapperSuite` | `mapper-tests/golden/messages.log`, `docs/v1.1/report.md` |
| E-J19 | code, run | 1.1's two parts of JAX-RS's XR-RS3 and the ORM's F-W7-1: the scenarios `view-roots` and `problems-read` and five cases in `references` on four targets, three tests in `MapperSuite` | `mapper-tests/golden/view-roots.log`, `mapper-tests/golden/problems-read.log`, `mapper-tests/golden/references.log`, `docs/v1.1/report.md` |
| E-J20 | code, run | 1.1's `identityJson` (the plan's A-J7): the scenario `identity-json` on four targets, a test in `MapperSuite` | `mapper-tests/golden/identity-json.log`, `docs/v1.1/report.md` |
| E-J21 | code, run | 1.1's `Tracked.view` and `Tracked.always`: the scenario `tracking-views` on four targets, tests in `MapperSuite` and `GuideSuite` | `mapper-tests/golden/tracking-views.log`, `docs/v1.1/report.md` |
| E-J22 | code, run | 1.1's `Builder.version`: the scenario `versions` on four targets, a test in `MapperSuite` | `mapper-tests/golden/versions.log`, `docs/v1.1/report.md` |
| E-J23 | code, run | 1.1's turn before a call (XR-PP-C2): the bridge's scenario `policy-prepare` and the revised `policy-write` on four targets, a test in `MapperSuite`, the bundle size | `mapper-policy-tests/golden/policy-prepare.log`, `docs/v1.1/report.md` section 15, `docs/v1.1/evidence/checks-c2-3.9.0.txt`, `checks-c2-3.10.1.txt` |
| E-J24 | code, run | 1.1's CDI module of the policy (XR-PP-C1): the scenario `cdi-policy` of the CDI conformance program on four targets (the access control per request's caller, the turn through the client proxy, the startup check and its deployment problems, a validation run) | `mapper-cdi-tests/golden/cdi-policy.log`, `docs/v1.1/report.md` section 16, `docs/v1.1/evidence/checks-c1-3.9.0.txt`, `checks-c1-3.10.1.txt` |
| E-J25 | code, run | 1.1's `covers` (JAX-RS's F-ER-1): a test in `MapperSuite` on the JVM and Scala.js rows (rules 3, 4, 6, 7 and 10, defaults, the `Type` form, views of another class) | `MapperSuite`, `docs/v1.1/report.md` section 17, `docs/v1.1/evidence/checks-er-3.9.0.txt`, `checks-er-3.10.1.txt` |
| E-J26 | code, run | 1.1's builder names before `build()` (the stack move's F-C4-3): a test in `MapperSuite` on the JVM and Scala.js rows (snake case and `@JsonProperty` before a build, a change of the configuration, the built mapper's names until the next build), a line of the scenario `validation-names` on four targets (a factory of a builder never built) | `MapperSuite`, `mapper-tests/golden/validation-names.log`, `docs/v1.1/report.md` section 18, `docs/v1.1/evidence/checks-cn-3.9.0.txt`, `checks-cn-3.10.1.txt` |
| E-J27 | code, run | 1.1's opt-in under `BindingMode.Annotated` (the stack move's F-C4-5): a test in `MapperSuite` on the JVM and Scala.js rows (the builder's identity, version in a subclass, an owner pointer's annotation, output, 1.0's rule without the declarations) | `MapperSuite`, `docs/v1.1/report.md` section 19, `docs/v1.1/evidence/checks-c4-3.9.0.txt`, `checks-c4-3.10.1.txt` |
| E-J28 | code, run | 1.1's `forMapper` without `NoCascade` (the stack move's F-C4-7): the scenario `validation-findings` on four targets, its comparison now between `forMapper` and a factory with `NoCascade`, and two lines with a nested violation outside the mapper | `mapper-tests/golden/validation-findings.log`, `docs/v1.1/report.md` section 19, `docs/v1.1/evidence/checks-c4-3.9.0.txt`, `checks-c4-3.10.1.txt` |
| E-J29 | code, run | 1.1's reach without a property in the bridge (the stack move's F-C4-14): the scenario `policy-prepare` on four targets, with a session that fails on every use as one without a caller does: a JSON tree's reach, its `prepareAsync` and write, a string, and a call that reaches a property, which still asks the session | `mapper-policy-tests/golden/policy-prepare.log`, `docs/v1.1/report.md` section 20, `docs/v1.1/evidence/checks-c414-3.9.0.txt`, `checks-c414-3.10.1.txt` |
| E-J30 | code, run | What a document may cost (the security review of 2026-12-12, `IdeaProjects/SCALA-EE-SECURITY-REVIEW.md`, JS-1 to JS-3): `CostSuite` on the JVM and Scala.js rows, two tests in `JsonSuite`; the review's probes before and after | `docs/v1.1/report.md` section 21 |

Draft 0.1 ran no experiment; draft 0.2 adds E-J3, draft 0.3 E-J4, draft 0.4 E-J5, draft 0.5 E-J6, draft 0.7 E-J7, draft 0.8 E-J8, draft 0.12 E-J9, draft 0.14 E-J10. The siblings' evidence it relies on, by id: E-P2 (platform semantics, hash order), E-P39 and E-P40 (the JSON pilot), E-P63 (the cost of paths), E-P64 (the policy pilot and the final verification of phase 6); E-V2 (objects as annotation arguments), E-V12 (what does not link on Scala.js), E-V20 (the property order), E-V21 (`validateChanges`); E-O8 (the ORM's survey of the application).

## Appendix B — Sources

Read on 2026-12-05 and 2026-12-06, all in the owner's working directory; none was changed.

| Source | Revision | Read |
|---|---|---|
| `scala-ee-property/docs/ARCHITECTURE.md` | draft 0.19 | 2.3, 6.7, 7.2, 7.4, 11, 12.4 to 12.9, 13, 14, 16, 23 |
| `scala-ee-property`: `docs/phase4/report.md`, the pilots `json/JsonMapper.scala` and `policy/Policy.scala`, `resolution/ResolvedPath.scala` | working tree | whole |
| `scala-ee-validation/docs/ARCHITECTURE.md` | draft 0.15 | 2.5, 5.8, 5.9, 6.1, 6.3, 6.7, 7, 9, 15 |
| `scala-ee-validation`: `Validator.scala`, `spi/Spi.scala`, `internal/Engine.scala`, `metadata/Metadata.scala`, `Results.scala`, `PropertyValueAccess.scala`, `ValidationExtension.scala`, `build.sbt` | working tree | whole; the engine in the parts that select and cascade |
| `scala-ee-reflection`: `Descriptors.scala`, `Reflection.scala`, `Annotations.scala`, `Type.scala` of `scala-ee-reflection-api` | 1.0, revision 15 | whole |
| `scala-ee-cdi/docs/ARCHITECTURE.md` | draft 0.37 | 7.2, 10 |
| `scala-ee-orm/docs/ARCHITECTURE.md`; `Scala-EE-ORM-Architecture.md` | draft 0.2 of 2026-12-03; draft 0.1 | 2.2, 3, 4, 6, 8.3, 10, 14; the sections on relations, merge and identity |
| `json-mapper` | 1.2.0, `cb3382d` | `core` and `jpa`, see E-J1 |
| `anjunar/anjunar-stack` | `38b80ce8` | the mapper's glue, schema and rule classes, one feature (blog) on both sides, see E-J1 |
| `scalajs-ui` | 1.1.7, `bd67654` | `scalajs-ui-json`, see E-J1 |

## Appendix C — Change log

| Draft | Date | Change |
|---|---|---|
| 0.1 | 2026-12-06 | First draft, written from the survey `docs/MATERIAL.md` at the owner's request. Nothing is decided: fourteen questions are open, three of them the owner's decisions on which the design turns (Q-J1 to Q-J3). No experiment was run. |
| 0.2 | 2026-12-06 | The results of the proof of concept J0 (E-J3), run at the owner's "wir können loslegen". Status, the executive summary and 2.5. 4.1 and 4.2: Validation moves to `scala-ee-json-mapper-validation`, since A-J6 is refuted (F-J3). 5.3 and 17: a number formatter per platform (F-J1). 5.4: the shared reader is recommended (F-J2). 6.8: rule 6, identity at polymorphic positions (F-J11). 9.2: refinement 1 for properties that hold objects (F-J8). 9.3: created objects that nothing places (F-J7). 10.3 and 16.2: no engine change, XR-J1 narrowed (F-J5). 11.1: `nested` receives `null` for a new object (F-J6). 12.3: the difference walks the bindings, and its cost (F-J9). 15.2 and 15.3: the builder's validation step comes from the validation module, through a new `ObjectValidator` SPI; the core has its own unwrapper trait. 16.2: the validation module. 18.1 and 18.2: first numbers (F-J10). 20.2: each J0 assumption marked. 20.4: XR-J6, XR-J7, RR-J2, RR-J3. 21.1: the result. Appendix A: E-J3. The owner's three questions are still open. |
| 0.3 | 2026-12-06 | Phase J1, at the owner's "dann mal weiter" (E-J4). Status. 5.1: the shapes settled, the index built with the object, equality of numbers from the lexeme. 5.2: white space, byte order mark, duplicates where accepted, the stack. 5.3: lone surrogates refused. 5.4: what `fromJs` refuses, `__proto__` in `toJs`. 21.2: J1 done. Appendix A: E-J4. |
| 0.4 | 2026-12-06 | Phase J2, at the owner's "Ja mache das mal alles" (E-J5). Status. 6.9: `@JsonAlways` below the property. 6.10: private members are not seen; positions checked when empty. 7.2: narrowings at the root. 13.1: how `$defs`, polymorphic positions and `Update` are written. 15.1: a plain trait in J2, overloads. 15.2: `BindingMode`. 18.1: exact sizes measured. 21.2: J2 done. Appendix A: E-J5. |
| 0.5 | 2026-12-06 | Phase J3, at the owner's "dann mal weiter" (E-J6). Status. 5.1: `distinctNames` (F-J3-9). 6.4: a UUID's digits are ASCII (F-J3-10). 6.8: rule 4 at every place, `null` or `""` for a new object's identity (F-J3-5). 6.10: F-J2-4 decided by the owner, annotations on private members stay unsupported. 7.2: rule 7, `narrowAt`. 9.1 to 9.8 verified; 9.2: the note codes; 9.3: `not-placed`; 9.4: the request's property, the contract of rule 6 (F-J3-4), the rounds; 9.5: the order of set holders (F-J3-1) and one identity at two places (F-J3-3); 9.6: the order of the plan; 9.7: notes, created objects, rounds and requests, `Applied.changes`. 14.1: the order of problems (F-J3-2). 14.2: note codes. 14.4: `JsonMappingException` is an `IllegalArgumentException`. 15.1 and 15.2: the reading calls and options. 18.2: B-J2 measured. 20.2: A-J1 verified for J3. 20.3.4: Q-J15, Q-J16. 21.2: J3 done. Appendix A: E-J6. |
| 0.6 | 2026-12-06 | The owner's decisions on Q-J15 ("Hmm??? Ein Set hat doch keine Reihenfolge?") and Q-J16 ("Ja, hört sich sehr gut an, genauso bauen"), the second implemented (E-J6, decision 13 of the J3 report). Status. 9.4: rule 9, one object per class and identity, `identity-conflict`, cycles among new objects. 9.5: Q-J15 decided; one identity at two places. 14.1: the order of `required`. 14.2: `identity-conflict`; `cycle` for constructor parameters. 20.3.4: Q-J15 and Q-J16 decided. 18.2: B-J2 remeasured. 21.2: the scenario `merge-identities`. |
| 0.7 | 2026-12-06 | Phase J4, at the owner's "Ja bitte starte die Validierung", and his decision on Q-J11 ("@Valid brauchen wir ja nicht, weil der Mapper ja eh den kompletten baum durchgeht"), with his consent to publish Validation's master locally (E-J7). Status. 1, 2.7: Q-J11 decided, no change to Validation needed. 6.4: the `java.time` forms and their table; local times keep their seconds (F-J4-6); a year read as its number (F-J4-5). 10: Q-J11 decided; 10.1: rebuilt values, a root declared new also without changes, violations beside other problems (F-J4-1); 10.2: values through the core's SPI; 10.3: the fallback is exact through each violation's `leaf` (F-J4-2), the condition on unwrappers (F-J4-3); 10.4: `memberNames`; 10.5: `ValidationScope`. 13.1: the table of constraint facts and keywords, `Output` without constraints. 14.1: `template`, `constraint`, `source` and `problem.violation` (F-J4-4); the order of violations. 14.3: parameters as text (F-J4-10). 15.1 to 15.3: `validator`, `memberNames`, `forMapper`, `javaTime()`, the option table, the SPIs `ObjectValidator` and `MemberNames`. 16.2: `unwrapperFor`, the `leaf` filter, Validation published locally. 17: `scala-java-time` and its time zones. 18.2: B-J2 after J4. 19: ADR-J08 accepted. 20.1: R-J3 narrowed. 20.3.4: Q-J11 decided. 20.4: XR-J7. 21.2: J4 done. Appendix A: E-J7. |
| 0.8 | 2026-12-06 | Phase J5a, at the owner's "ich glaub wir können mit de json mapper weitermachen", and his decision on Q-J3 ("Ja, genauso machen, ohne alternative"), with his consent to publish `scala-ee-validation-cdi` from Validation's master locally (E-J8). Status. 1: Q-J3 decided. 4.1: `scala-ee-json-mapper-validation-cdi`; the JSON names leave `-cdi`; CDI in two modules. 11.3: rows 11 to 13, the owner's `ManagedProperty` (per-user visibility as data, the same rule as a query predicate, the owner's link to the setting). 11.5: A-J9 verified. 15.3: `@reflect` on `AccessControl` and `EntityResolver`, for client proxies, and what it costs. 16.2: one unwrapper bean for both. 16.3: rewritten as built; the mapper bean is `@Singleton`, not `@ApplicationScoped`, so that no program carries a descriptor of `JsonMapper`; the names provider looks the mapper bean up at each name instead of taking the builder; an `ObjectValidator` bean instead of a `ValidatorFactory` bean in `-cdi`; deployment problems for a missing or ambiguous access control. 19: ADR-J07 accepted. 20.1: R-J3. 20.2: A-J9 verified. 20.3.3: the decision. 20.4: XR-J3 confirmed, XR-J5 with thirteen points. 21.2: J5 split into J5a and J5b; J5a done. Appendix A: E-J8. |
| 0.9 | 2026-12-06 | The owner's decision on Q-J4 ("Wir brauchen noch einen Modus in dem alles erlaubt ist damit wir im client auch den mapper nutzen können, dort brauchen wir aber keine policy"), given while he reviewed the Property Policy's architecture. Status. 2.7: item 4 decided. 11.4: decided; the client's mode is the mapper's `permitAll`, the policy gets none and is not linked into a client. 20.3.4: Q-J4 decided. 20.4: XR-J5, the policy's architecture exists and asks the mapper in turn (XR-PP1); section 11 is revised against it after its review. |
| 0.10 | 2026-12-06 | Section 11 revised against the Property Policy's architecture, draft 0.4, after its independent review (PP E-PP3), as step 2 of the owner's order (Q-J3). Status. 11: the note at its head. 11.1: the holder's write grant, as built (PP F19, Q-J17); a write-only property (PP F1, Q-J18). 11.2: the resolver's rounds (PP F2); the default is the policy's, closed (PP Q-PP2). 11.3: where the policy answers each row; A-J11 on paper. 11.6: new, the bridge `PolicyAccess(session, mapper)` and the mapper's answers to PP XR-PP1. 13.3: the access field lists names only (PP Q-PP8). 20.3.4: Q-J17, Q-J18. 20.4: XR-J5 answered on paper. 21.2: J5b's scope. |
| 0.11 | 2026-12-06 | The owner's decisions on Q-J17 and Q-J18 ("Alles ja so..."), both as recommended. Status. 11.1: the holder's grant decided. 11.6: point 1 is built in J5b, no fallback. 20.3.4: Q-J17 and Q-J18 decided. |
| 0.12 | 2026-12-06 | Phase J5b, when the policy was built ("policy ist fertig"), with the owner's consent to publish the policy locally (E-J9). Status. 4.1: the bridge built. 9.2: refinement 2 for write-only properties. 9.4: rule 10, the turn after each round and the resolvers' rule of 11.6 point 5. 11: the note at its head; 11.1: `found` and `Found` in the SPI, the write-only row verified; 11.2: the rounds verified; 11.3: the rows asked through the mapper, A-J11 verified; 11.6: built, point 1 corrected (a write-only holder or identity stays unknown, F-J5b-4), point 7 at startup (F-J5b-3). 18.2: B-J2 after J5b. 20.2: A-J11 verified. 20.1: R-J1 retired. 20.3.4: Q-J18 built. 20.4: XR-J5 built. 21.2: J5b done. |
| 0.14 | 2026-12-07 | Phase J6, after the owner's "alle mit ja beantwortet" to the J5b round. Status, project row. 6.2, 6.9: Q-J14 decided; input through an inlined map, one such map per class. 12.2, 12.3: decided and built; what is tracked, unidentified objects whole, an emptied inlined map by its name, the measured cost. 13.3: the access field an opt-in. 15: the API frozen, `apiCheck`; 15.2 rows. 18.2: B-J4, B-J7. ADR-J03 and ADR-J10 accepted. 20.3: Q-J8, Q-J13, Q-J14 decided. 21.2: J6 done. Appendix A: E-J10. |
| 0.15 | 2026-12-08 | Phase J7 and 1.0 prepared. Status, date. 16.7: what a port does to a class, as the pilot found it. 20.3.1, 20.3.2: asked again; the ORM's fetch plans withdrawn. 20.3.4: Q-J5 and Q-J7 asked again, Q-J7 with the pilot's five deviations. 21.2: J7 done. Appendix A: E-J11. |
| 0.16 | 2026-12-08 | The owner's answers to the J7 round ("alles wie empfohlen"), every one as recommended, and the ORM's XR-O1 and XR-O3. Status, the executive summary's tables. 4.1, 15: the bundle costs accepted (F-J3, F-J5-2, F-J5b-1). 6.4: `java.util` collections stay unbound (Q-J5). 7: Q-J2 decided, the view the successor; what a view selects is what `write` loads. 8.1: `write` reads what the view selects (XR-O3). 8.2: today's clients on `Inclusion.NonEmpty` (Q-J7). 8.4, 8.5, 9.3, 9.6: Q-J1 (b), Q-J5 no. 9.1: phase 1 reads every collection the document names, phase 2 none it did not (XR-O3). 9.4: rule 8, a resolver may suspend between rounds, never in phase 2 (XR-O1); rule 11, a round may give an object whose collections are not loaded (XR-O3). 16.2: XR-J1 not needed. 16.4, 16.7, 17. 18.2: B-J7 set. ADR-J06 and ADR-J09 accepted, ADR-J04's last part settled. 20.1: R-J9 retired, R-J10 decided, R-J13 does not occur. 20.2: A-J10 not needed for 1.0. 20.3: Q-J1, Q-J2, Q-J5, Q-J6, Q-J7, Q-J9, Q-J10, Q-J12 decided; no question is open. 20.4: XR-J1, XR-J6, RR-J2 not needed. 21.2: the answers; the scenario `merge-loading`. Appendix A: E-J12. The published modules are unchanged. |
| 0.17 | 2026-12-08 | The owner's decision on the ORM's XR-O4 ("Nach 1.0, im Mapper 1.1"): the reference SPI comes in the mapper's 1.1. Status. 16.4: the request recorded. 20.1 (R-J2), 20.4 (XR-J4): pointers. 21.4: new, what is decided after 1.0. 1.0 unchanged |
| 0.19 | 2026-12-08 | The owner's decision on JAX-RS's F-RS7-1 ("Mach es in 1.0"): a subtype with type parameters of its own is no candidate of a position of its supertype, with its reason in the problems. Status; 6.7 (the **[U]** narrowed to parameters a parent fixes); 21.2; E-J13 |
| 0.18 | 2026-12-08 | The owner's decision on bidirectional relations (the ORM's Q-O15): in 1.1, as an `@Owner` member in the child, set by a hook in Property 1.1 (the ORM's XR-O5); the ORM's XR-O6 (ORM 14.1, 14.3) asks the mapper never to read it and to write it at most as the owner's identity, so it makes no cycle. Q-J1 refined: (b) for 1.0, (b) with (a′) in 1.1. Status, the decisions table, 8.5, 9.6, 20.3.1, 20.4 (XR-J2), 21.4. 1.0 unchanged |
| 0.20 | 2026-12-08 | 1.1, first part: the ORM's XR-O4 and XR-O6 built on `master` (the Anjunar Stack plan's A-J1, the owner's yes). Status. 8.4: reference types, their adapter, writing, reading, planning, schemas. 8.5: owner pointers. 9.2: the owner pointer's and the reference's rows. 9.4: rule 12, the ORM's resolver with references. 13.1: two rows. 15.2: `reference`, `ownerPointer`. 15.3: `ReferenceAdapter`. 16.4: built, two differences from the request. 21.4: both rows built; the plan's further rows. Appendix A: E-J14 |
| 0.21 | 2026-12-08 | 1.1, the plan's A-J2: the JDK types its models bind. Status. 6.4: six rows and a note. 21.4: the plan's rows A-J2 to A-J6, A-J2 built. Appendix A: E-J15 |
| 0.22 | 2026-12-08 | 1.1, the plan's A-J3: names and exclusions per member on the builder. Status. 6.2: two rows. 6.9: the builder's rules replace the claim that everything an annotation says can be said on the builder. 6.10, 15.2: `bind`. 21.4: A-J3 built. Appendix A: E-J16 |
| 0.23 | 2026-12-08 | 1.1, the plan's A-J4: views by name, a default view per class, mounting. Status. 7.2: rule 10. 7.3: `mount`, names and defaults. 7.4: three rows. 15.2: two rows. 21.4: A-J4 built. Appendix A: E-J17 |
| 0.24 | 2026-12-08 | 1.1, the plan's A-J5: parameters and messages. Status. 14.1: `Problems.in`. 14.2: a column of parameters, `reference-not-found`, messages in another language. 15.2: `messages`. 21.4: A-J5 built. Appendix A: E-J18 |
| 0.25 | 2026-12-08 | 1.1, the plan's A-J6, documents only. Status, "Builds on", the summary. 2.5: the state in 1.1. 16.4, 16.6 and R-J2: the ORM is one design, the browser's side is Scala EE UI. 16.5: the glue is Scala EE JAX-RS's module. 16.8: the requests of other members (F-AS1). 21.4: A-J6 done |
| 0.26 | 2026-12-08 | 1.1, two parts of JAX-RS's XR-RS3 on the owner's delegation, and the ORM's F-W7-1. Status. 8.4: a bare identity. 14.3: `Problems.fromJson`, `Problem.fromJson`. 15.1: a form that takes a `Type` refuses a view of another class. 16.8: both parts built, F-W7-1. 21.4: two rows. E-J19 |
| 0.27 | 2026-12-08 | 1.1, the plan's A-J7 for JAX-RS's A-RS11. Status. 15.1: `identityJson`. 16.8: A-RS11's two parts. 21.4: a row. E-J20 |
| 0.28 | 2026-12-08 | 1.1, for JAX-RS's A-RS11 after the review of its `Change[T]`. Status. 12.2: `Tracked.view`, `Tracked.always`. 16.8: A-RS11 (2) reviewed, (3) added. 21.4: a row. E-J21 |
| 0.29 | 2026-12-08 | 1.1, for the ORM's WP21. Status. 6.8: a version. 9.2: a row. 14.2: `stale`. 16.8: WP21. 21.4: a row. E-J22 |
| 0.30 | 2026-12-08 | 1.1, Property's XR-PP-C2, with JAX-RS. Status. 11.1: `prepare`, `prepareAsync`, `preparesAsync`, `CallKind`, and why. 11.6: point 9. 15.1: `prepareAsync`, `preparesAsync`. 16.8: XR-PP-C2; A-RS11 (2) after the owner's decision. 21.4: a row. E-J23 |
| 0.31 | 2026-12-08 | 1.1, Property's XR-PP-C1. Status. 4.1: the module. 11.6: the intro, point 10. 16.3: the module `scala-ee-json-mapper-policy-cdi`. 16.8: XR-PP-C1. 21.4: a row. E-J24 |
| 0.32 | 2026-12-08 | 1.1, JAX-RS's F-ER-1. Status. 7.3: one view covers another. 15.1: `covers`. 16.8: F-ER-1. 21.4: a row. E-J25 |
| 0.33 | 2026-12-08 | 1.1, the stack move's F-C4-3. Status. 10.4: the builder's names before `build()`. 15.2: `propertyNames`. 16.8: F-C4-3. 21.4: a row. E-J26 |
| 0.34 | 2026-12-09 | 1.1, the stack move's F-C4-5 and F-C4-7. Status. 6.2: the builder's declarations under `Annotated`, a row. 10.3: `forMapper` without `NoCascade`. 15.2: `forMapper`. 16.2: a row. 16.8: F-C4-5, F-C4-7. 21.4: two rows. E-J27, E-J28 |
| 0.35 | 2026-12-09 | 1.1, the stack move's F-C4-14. Status. 11.6: row 9. 16.8: F-C4-14. 21.4: a row. E-J29 |
| 0.36 | 2026-12-12 | The security review's JS-1, JS-2 and JS-3, on the owner's word ("Bitte alles beheben"). Status. 5.1: the index of an object. 6.4: `BigInt`, `BigDecimal`. 9.4: rule 9's cost. 9.5: what a document costs, with the values that share a slot of a holder's hash table, found after the review: 65,536 of them, 1.2 MB, took a `SetProperty` 4.2 s. 14.2: `hash-collisions`. E-J30 |
