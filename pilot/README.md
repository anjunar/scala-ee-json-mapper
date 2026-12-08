# J7: the pilot on the feature "requests"

Phase J7 of `docs/ARCHITECTURE.md` (21.2), reported in `docs/j7/report.md`: one feature of the application
(`anjunar-stack` at `52314401`, `features/inquiry`) ported to Scala EE Property, the mapper, its validation module, its
`java.time` codecs and the Property Policy, and every document compared with the one `json-mapper` 1.2.0 gives on the
application's own classes. Nothing here is published, and the application is not changed.

## Layout

| Path | What it is |
|---|---|
| `old/J7OldDocuments.scala` | The generator of the old documents. It runs inside a clone of the application, on its classes `Inquiry`, `InquiryAnswer` and `InquirySubmission`, its rules (`AdministratorRule`, `AdministratorReadOnlyRule`, built for an administrator), its entity graph `Inquiry.full` and its validator, with the calls of its REST glue (`RestMapperSupport.serialize`, `EntityChanges.prepare`, `RestMapperSupport.deserialize`), without a database |
| `old-documents.ps1` | Clones the application into `anjunar-stack/` (git-ignored), copies the generator into the clone's tests and runs it there; writes `golden/old/` |
| `golden/old/*.json` | The twelve old documents, one per scenario. The build compiles them into the program (`OldDocuments`), so that HotSpot and Node.js compare the same text |
| `program/` | The port and the comparison, a `main` program on the JVM and on Node.js (`migrationPilot` in `build.sbt`) |
| `golden/new/*.log` | The program's log per scenario, which `pilotCheck` compares |

## What maps to what

| The application (json-mapper 1.2.0, Hibernate) | The port (`program/`) |
|---|---|
| `Inquiry`, `InquiryAnswer`, `AbstractGlobalEntity` with `var`s and JPA annotations | `model/Model.scala`: classes of properties. A column without `nullable = false` is `Property[Option[T]]` (ORM 3.4, Q-O1). Members with `@JsonbProperty` are bound by default, the others are `@JsonIgnore` (Q-J14). No `InquiryAnswer.inquiry`: no inverse members (Q-J1 (b)). No `@Valid` (Q-J11) |
| `InquirySubmission` and its `Answer`, plain classes of `var`s | The same, plain classes of `var`s |
| `Inquiry.Schema`, `InquiryAnswer.Schema` with rule classes per property | `Rules.scala`: `rules[Inquiry]` and the others of the Property Policy, `administrator` as a caller condition (PP 2.2, 5.1). The policy is closed, so the two members the old mapper never saw are `hidden` (F-J7-1) |
| `@NamedEntityGraph("Inquiry.full")`, and the list without a graph | `Views.full` and `View.all[Inquiry]` (Q-J2) |
| `RestMapperSupport.serialize(entity, graph)` | `mapper.write(value, view)` |
| `EntityChanges.prepare` and its loader, then the merge | `mapper.prepare(json, target, view)` with the resolver, then `apply()` |
| `RestMapperSupport.deserialize[InquirySubmission]` | `mapper.read[InquirySubmission](json)` |
| `ErrorRequestException` as `{"errors":[{path, message}]}` | `Problems.toJson` under the same key |

The mapper is built as an old client needs it (Q-J7): `Inclusion.NonEmpty` and `typeKeyEverywhere(true)`, with the
validator of Scala EE Validation and the `java.time` codecs. The last scenario shows what a new client gets instead:
the default inclusion and the access field.

## The comparison

Each scenario prints the new document and then every difference from the old one, structurally (keys missing and
added, values, the order of common keys, array lengths). A difference is `accepted` with the deviation that explains it
(`Deviations` in `program/.../Compare.scala`, `docs/j7/report.md` section 4) or `FAIL`; a `FAIL` fails `pilotCheck`.

| Id | Deviation | Section |
|---|---|---|
| D1 | A problem entry adds `code`, `parameters` and, for a violation, `template` and `constraint` to `path` and `message` | 14.3 |
| D2 | The messages are the mapper's and Scala EE Validation's | 14.2 |
| D3 | A local date-time keeps its seconds, and is written without them when they are zero; the old mapper cut it to the minute and always wrote `:00` | 6.4 |
| D4 | No type key on a class outside a hierarchy (`typeKeyEverywhere` writes it on the classes of one) | 6.7 |
| D5 | An object's keys in the binding's order, the type key first | 8.3 |

## Running it

```powershell
sbt pilotCheck
```

compiles the program, runs it on HotSpot and on Node.js (`fastLinkJS`) and compares both logs with `golden/new/`.
`SCALA_EE_UPDATE_GOLDEN=1` (read when the sbt server starts: `sbt shutdown` first) writes missing golden files; review
them by hand. To write the old documents again, for instance from another commit of the application:

```powershell
pwsh -File pilot/old-documents.ps1
```
