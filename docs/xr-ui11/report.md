# XR-UI11: an unknown or missing type key read as the declared class

Requested by Scala EE UI in its phase UI8 (the application's pilot, `scala-ee-ui/docs/ui8/pilot-notes.md`, F2): the
application's service root lists modules, of which each feature describes the one it knows
(`class Module extends ApplicationModule` and one subtype) and reads the others for their links. `scalajs-ui-json` took
the declared class for an unknown or missing `@type`; this mapper refused it (6.7, closed world). Decided by the owner on
2026-12-07: "ja mach das so =)".

What was built (6.7, 9.2, 16.6 of draft 0.13): `InputRules.unknownType`, `UnknownType.Refuse` in both presets (as
before) or `UnknownType.Declared`, and `InputRules.withUnknownType`. Under `Declared` the reader takes a concrete
declared class's binding for an unknown or missing type key and notes the code `Refuse` would report; the check of a
typed partial document (9.8) follows it. Only failure branches of `Reader.bindingByKey` changed.

## Checks, 2026-12-07

* `MapperSuite`: seven new tests, written first and failing (the API did not exist), then passing on the JVM and on
  Scala.js.
* `mapperConformanceCheck`: `read-problems` has four new lines; JVM, Node.js fastLinkJS and fullLinkJS and the native
  image give 42 scenarios, 885 lines, identical to the golden files.
* `testFull`, `forbiddenApiCheck`, `cdiConformanceCheck`, `policyConformanceCheck`: pass.
* `ReadBench`, one run (the machine was loaded, absolute times about twice J5b's; the ratio is measured within the run):
    task                                                            us/op     bytes/op
    json-mapper 1.2.0, parse + deserialize into a new page          203,5       488945
    new, parse + prepareNew + apply, constructor vars               172,5       450432
    new, parse + prepareNew + apply, holders                        186,3       607440
    json-mapper 1.2.0, parse + deserialize into the page            204,9       477481
    new, parse + prepare + apply into the page, holders             170,8       437176
    new, prepare + apply into the page, tree given                   95,6       172920
    parse only, new JSON layer                                       66,5       264256
    parse only, json-mapper 1.2.0                                    63,1       266488
    B-J2: creating 0,85 times json-mapper 1.2.0's time (holders 0,92); merging into the page 0,83

  B-J2 holds: creating 0.85 (holders 0.92), merging 0.83, as in J4 and J5b (0.83 to 0.91, holders 0.95 to 1.00,
  merging 0.75 to 0.83).
