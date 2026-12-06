# Scala EE JSON Mapper — instructions for agents

## What this project is

The JSON layer (`scala-ee-json`) and the JSON mapper of the Scala EE family, successor of `json-mapper` 1.2.0. It binds
classes described by Scala EE Reflection to JSON, reads documents into existing objects held in Scala EE Property's
properties, validates with Scala EE Validation and asks an access-control SPI (the Property Policy) per property. It
runs on the JVM, in a GraalVM native image and on Scala.js.

State (2026-12-06): architecture draft 0.3. J0, the proof of concept, is done (`docs/j0/report.md`, code in `j0/`,
throwaway, its own build). J1, `scala-ee-json`, is implemented and verified (`docs/j1/report.md`). Next: J2 (bindings,
views, `write`). Open owner questions: Q-J1 to Q-J3 (20.3), the validator's bundle cost (F-J3 of the J0 report).

Everything starts from `docs/ARCHITECTURE.md`. Cite its sections, records (ADR-Jnn), questions (Q-Jn), assumptions
(A-Jn), risks (R-Jn), budgets (B-Jn), requests (XR-Jn to siblings, RR-Jn to Reflection) and evidence (E-Jn) by id.

## Rules

* `scala-ee-json` depends on the Scala library only. The mapper uses only public API of its siblings; no
  `java.lang.reflect`, no `jakarta.`, no `javax.`, no JPA (4.2). `forbiddenApiCheck` checks the JSON layer.
* No `lazy val` in shared library code (the scan forbids `LazyVals`); the tree is immutable and shared between threads.
* The same tree gives the same text on every platform; number text goes through `Numbers`, never `Double.toString`.
* Conformance programs are `main` programs whose logs, ASCII only, are compared with golden files on HotSpot, in a native
  image and on Node.js (fastLinkJS, fullLinkJS). `SCALA_EE_UPDATE_GOLDEN=1` writes missing golden files; review them by
  hand. The sbt server reads environment variables when it starts: `sbt shutdown` first.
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

The directory is not a git repository yet. Do not create repositories, commit or push unless the owner asks for it in
so many words. Nothing is published before the family's joint release; the owner signs and uploads.
