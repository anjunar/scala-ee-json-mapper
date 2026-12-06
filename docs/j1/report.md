# Phase J1 — `scala-ee-json`: report

| | |
|---|---|
| Phase | J1 of docs/ARCHITECTURE.md 21.2: the JSON layer as a product: the tree, the reader, the writer, the limits, the seam |
| Started | 2026-12-06, at the owner's "dann mal weiter" after J0 |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; not committed (the directory has no repository yet) |
| Acceptance (21.2) | A conformance suite of accepted and rejected texts, identical on all targets; round trips; exact numbers; the scan finds no dependency: **met** (section 3) |
| Evidence | `docs/j1/evidence/`, cited as E-J4 |

## 1. The result in brief

* `scala-ee-json` is built as a product, in the repository's own build (`build.sbt` at the root, `json/`, `json-tests/`), with the family's conventions: sbt 2.1, a `projectMatrix` with a JVM and a Scala.js row, version `1.0.0-SNAPSHOT`, the MIT licence, POM metadata and signing set up as in the siblings. 806 lines of main code, 661 lines of tests and conformance program.
* **The conformance program prints the same 338 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`**, identical to the 11 golden files, on Scala 3.9.0; on Scala 3.10.1 on HotSpot and Node.js too (the native image was built on the LTS only).
* It reads 51 accepted texts and refuses 66, each refusal with its reason and position; checks the limits at their edges; writes 20,000 random doubles with the platform's own formatter, all equal to the shared reference, and 10,000 floats, all reading back; and round-trips 2,000 random trees, compact and indented.
* The class files of the JVM row use no forbidden API, the sources name no `java.lang.reflect`, `jakarta.`, `javax.` or other module of the family, and the resolved dependencies are the Scala library and Scala.js's own libraries only.
* Taking J0's code over found **seven defects in it** (section 4). The most serious: J0's number equality threw an exception for a valid twelve-character lexeme such as `1e9999999999`, so a client's document could make `==` or a hash map fail.

## 2. What was built

| Path | Content |
|---|---|
| `build.sbt`, `version.sbt`, `project/` | The root build; `conformanceCheck` and `forbiddenApiCheck`; `Conformance.scala` (from Property by way of J0), `ForbiddenApiScan.scala` and `ClassFileScan.java` (from Property, adapted), `SourceScan.scala` (new) |
| `json/src/main/scala/…/json/` | `Json` (the tree, `parse`, `render`, `renderTo`), `Limits`, `JsonSyntaxException`, `JsonReader`, `JsonWriter`, `Numbers` |
| `json/src/main/scalajvm`, `scalajs` | `NumbersPlatform` per platform, as in J0; `js/JsJson`, the seam |
| `json/src/test/` | `JsonSuite` (JVM and Node.js), `JsJsonSuite` (Node.js) |
| `json-tests/` | The conformance program (`Corpus`, `Main`) and `golden/` |
| `j0/` | Untouched; its own build |

### 2.1 The shape of the tree (settled, 5.1)

| Case | Shape | Why |
|---|---|---|
| `Null` | case object | |
| `Bool`, `Str`, `Arr` | final case classes | Structural equality is the right one; `Json.True` and `Json.False` are shared instances the reader uses |
| `Num` | final class, private constructor | Equality by decimal value needs its own `equals` and `hashCode`; `Num(lexeme)` checks the grammar, `Num(Int)`, `Num(Long)`, `Num(Double)`, `Num(Float)`, `Num(BigInt)`, `Num(BigDecimal)` produce valid lexemes; `toDouble`, `toBigDecimal`, `isIntegerLexeme` |
| `Obj` | final class over `Vector[(String, Json)]` | Equality ignores order; `get`, `apply`, `contains`, `keys`, `size` |

Everything is immutable and **without `lazy val`**: the scan forbids `LazyVals`, as in Property's core, and a tree is meant to be shared between threads (5.1). Two consequences:

* An object of more than eight fields **builds its index when it is created**, an open-addressing table of positions; smaller objects are searched. Draft 0.2 said "an index built on first use"; built on first use, the index would need a lazy val or a lock, or would be published by a data race.
* **Equality of numbers is computed from the lexeme as a string** (`0.digits × 10^exponent`, the exponent as a `BigInt`), not through `java.math.BigDecimal`. That is what fixed defect D1.

## 3. The acceptance criteria

| Criterion (21.2) | Evidence | Result |
|---|---|---|
| A conformance suite of accepted and rejected texts, identical on all targets | `conformance-summary-3.9.0.txt`: 11 scenarios, 338 lines, identical to the golden files on `jvm`, `js-fastLinkJS`, `js-fullLinkJS`, `native-image`; raw output identical to the JVM's on all three others. `conformance-summary-3.10.1.txt`: the same on HotSpot and Node.js | Met |
| Round trips | Scenario `round-trips`: 2,000 random trees (strings with escapes, control characters, surrogate pairs; integers, doubles, huge exponents, big integers), compact and indented: parse gives an equal tree with the same hash, rendering again gives the same text; 0 failures, the same checksums on all targets. `accepted`: every accepted text is stable. `JsonSuite`: 20,000 mutated documents never raise anything but `JsonSyntaxException`, and what is accepted round-trips | Met |
| Exact numbers | Scenarios `accepted`, `numbers`, `equality`: `9007199254740993`, `0.10`, `1e400`, `123456789012345678901234567890` survive unchanged; equality by decimal value, hashes agree. `doubles`: 32 hand-picked and 20,000 random doubles, 0 differences from `Numbers.exactDouble`, all read back; `floats`: 10,000, all read back | Met |
| The scan finds no dependency | `source-and-dependency-scan.txt`: JVM `scala-library`, `scala3-library_3`; Scala.js those and Scala.js's four libraries. `forbidden-api-scan.txt`: 26 class files, 944 references, 0 violations; the scanner's self-test finds the program's `println` | Met |

The command, from the repository's root (PowerShell; the scans and the conformance check are root tasks):

```text
sbt "clean; test; forbiddenApiCheck; conformanceCheck"                    # check-run-3.9.0.txt
$env:SCALA_EE_SCALA_VERSION='3.10.1'; $env:SCALA_EE_SKIP_NATIVE_IMAGE='1'  # after `sbt shutdown`
sbt "test; forbiddenApiCheck; conformanceCheck"                           # conformance-summary-3.10.1.txt
```

## 4. Defects found in J0's JSON layer

J0 was throwaway code; these were fixed while taking it over. Each has a line in the conformance logs or a test.

| Id | Defect in J0 | Effect | Now |
|---|---|---|---|
| D1 | `Num.equals` and `hashCode` went through `java.math.BigDecimal`, which throws for an exponent beyond the range of `Int` (checked with jshell: "Exponent overflow") | A valid lexeme of 12 characters, far inside the 512 limit, made `==`, `hashCode` and any hash map with the number in it throw | Equality from the lexeme (2.1); `equality`: `1e9999999999 == 10e9999999998` is `true`, hashes agree |
| D2 | `Obj.get` searched small objects from the front and indexed large ones with `toMap` (the last occurrence wins) | With duplicate keys accepted, the answer depended on the object's size | The last occurrence wins in both, as in `JSON.parse` (`limits`, `JsonSuite`) |
| D3 | `Obj.equals` compared by `get`, `hashCode` summed every field | With duplicate keys, equal objects could have different hashes, and `{"a":1,"a":2}` equalled `{"a":2,"a":2}` | Fields compared as pairs, counted when names repeat (`equality`) |
| D4 | The writer wrote a lone surrogate as it was | Text that is not valid UTF-16, which the reader itself refuses | `IllegalArgumentException` (`writer`) |
| D5 | `Num(lexeme)` accepted any string | `Num("NaN").render` wrote invalid JSON | The grammar is checked (`numbers`) |
| D6 | The seam turned `undefined` into `null` and failed on `NaN` without saying where; `toJs` assigned a field named `__proto__`, which sets the object's prototype | A value no JSON text can produce passed silently; a document could give the object it became a prototype | `fromJs` refuses `undefined`, `NaN`, infinities, functions, symbols and `bigint` with the path (`$.a.f`); `toJs` defines `__proto__` as an own property, as `JSON.parse` does (`JsJsonSuite`) |
| D7 | `01` was read as `0` followed by unexpected text | A misleading message | "a leading zero" at the number |

## 5. Decisions taken in J1 (proposals, [P])

1. **The shapes of 2.1**, which 5.1 left to J1.
2. **Duplicate keys, where accepted, are kept, and the last wins** (D2). Rejecting them stays the default (5.2).
3. **The writer refuses lone surrogates**; it does not escape them as `\udXXX`, since the reader refuses those escapes too, so the text would not round-trip.
4. **No byte order mark**, and only RFC 8259's four white-space characters (`rejected`: `byte-order-mark`, `no-break-space`, `form-feed`, `vertical-tab`). RFC 8259 allows a parser to ignore a BOM; the strict reading refuses it, and the HTTP layer can strip it.
5. **`toJs` refuses a number beyond the range of a double** instead of producing `Infinity`, which `JSON.stringify` would write as `null`. A number below the range becomes `0`, as `JSON.parse` does.
6. **An integer of exactly 2^53 counts as unsafe** in `fromJs` (exponent form), since `9007199254740993` arrives as the same double.
7. **`println` and its relatives are forbidden** in the scanned code. The copied scanner did not know them, so its self-test, which must find a violation in the conformance program, found none at first.
8. **No Scala Native row.** 4.1 says none in 1.0; the scan keeps shared code free of JVM-only API.

## 6. Limits of this verification

* The native image was built and run on Scala 3.9.0 only; the 3.10.1 run covered HotSpot and Node.js.
* Linux was not run; the siblings' CI covers it, and this repository has no CI workflow yet (it has no repository).
* No benchmark was run in J1. J0's numbers (B-J5; the 18-fold speed-up of the JVM's number formatter, F-J1) were taken on J0's reader and writer. Since then, objects of more than eight fields build their index eagerly and the writer checks surrogates, which costs something on every object and string. B-J1 is measured in J2, on this code.
* The reader recurses once per level. A `maxDepth` far above the default needs a larger stack; the depth of 1,000 is tested.

## 7. Next

* **J2**, bindings, annotations, codecs, views, `write`, schemas without constraints, `preload`. It needs Reflection's plugin and Property's artifacts, as J0 did, and no answer to Q-J1 to Q-J3.
* For the owner: whether the directory becomes a repository now (`git init`, first commit), and the open questions of 0.2 (Q-J1 to Q-J3, the validator's bundle cost of F-J3).
