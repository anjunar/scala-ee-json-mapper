# Releasing Scala EE JSON Mapper

For the owner: the steps that publish a release to Maven Central. They follow Scala EE Reflection's
(`docs/guide/release.md` there), Validation's and Property's (`docs/release.md` there) and the owner's other
repositories under `com.anjunar`. Nothing in the build publishes by itself, and nothing here runs without the owner's
credentials and key. No session signs, uploads, tags or pushes.

The owner's plan (2026-12-05): the Scala EE family is published to Maven Central **together, once every member is at
1.0**. The mapper is a member of that release (Q-J10). Until then its siblings come from the local Ivy repository.

## 1. What 1.0 contains

Phases J1 to J7 (`docs/ARCHITECTURE.md` 21.2, the reports `docs/j1/report.md` to `docs/j7/report.md`): the JSON layer,
the mapper with `read`, `prepare`, `write`, views, schemas, `Patch` and change tracking, and its five modules for
Validation, `java.time`, CDI, Validation under CDI and the Property Policy. J7 added no module: its pilot ported one
feature of the application and compared the documents with `json-mapper` 1.2.0's (`pilot/`, not published). The public
API is frozen since J6 (15, `apiCheck`). Scala EE JAX-RS's pilot found one gap, F-RS7-1, fixed in 1.0 without a
change of the API (6.7). What comes after 1.0 is in its 21.4: the reference SPI the ORM asks
for (XR-O4) and the `@Owner` member of an owned child, never read and written at most as an identity (XR-O6, Q-J1 (a′)), are decided for 1.1
and are not part of 1.0.

## 2. What the build has

| Item | Where |
|---|---|
| One version for every published artifact: a snapshot between releases; a release commit sets the release version and is tagged `v<version>`, the commit after it the next snapshot | `version.sbt` |
| The published artifacts, each for the JVM and Scala.js: `scala-ee-json`, `scala-ee-json-mapper`, `scala-ee-json-mapper-validation`, `scala-ee-json-mapper-time`, `scala-ee-json-mapper-cdi`, `scala-ee-json-mapper-validation-cdi`, `scala-ee-json-mapper-policy` and, since 1.1, `scala-ee-json-mapper-policy-cdi`. The conformance programs, the pilot, the benchmark, the size programs and the API check's tool are not published | `publishedProjects` in `build.sbt` |
| One command for all of them | `publishAllLocal` (into the local Ivy repository) and `publishAllSigned` (signed, into `target/sona-staging`) |
| POM metadata: description, home page, SCM (`https://github.com/anjunar/scala-ee-json-mapper`), developer (`anjunar`, no e-mail address), licence MIT, `versionScheme := "early-semver"`, no repositories | `build.sbt`, `ThisBuild / ...` |
| The licence: MIT, the owner's choice for every member of the family (2026-12-05). Nothing is ported from code under another licence | `LICENSE`, `ThisBuild / licenses` |
| Signing: `sbt-pgp` 2.4.0 with the GnuPG of `GPG_COMMAND`, else `C:/Program Files/GnuPG/bin/gpg.exe`, else `gpg` | `project/plugins.sbt`, `build.sbt` |
| Staging: `publishTo` is sbt's `localStaging` (`target/sona-staging`) for releases, Central's snapshot repository for snapshots | `build.sbt` |
| The upload: zips `target/sona-staging`, uploads it to the Central Portal API, waits for its state; refuses snapshots and a checkout other than the clean tag `v<version>` | `scripts/publish-central.ps1`, ported from Validation |
| The API check against a release: `SCALA_EE_API_BASELINE=<release>` makes `apiCheck` compare the seven modules' JVM rows with it, each released JAR without Reflection's generated classes (`ApiCheck.withoutGenerated`); tried with the local 1.0.0-SNAPSHOT as the baseline | `project/ApiCheck.scala` |

What the owner already has for Reflection serves here as well: the verified namespace `com.anjunar` in the Central
Portal, the Portal user token (`SONATYPE_CENTRAL_USERNAME` and `SONATYPE_CENTRAL_PASSWORD`, or
`~/.sbt/sonatype_central_credentials`; never committed, the repository is public) and the GPG key.

## 3. Before the release

1. Reflection 1.0.1, Property 1.0.0 (with `scala-ee-property-policy`), Validation 1.0.0 (with
   `scala-ee-validation-property` and, for the CDI program, `scala-ee-validation-cdi`) and CDI 1.0.0 on Maven Central,
   published by the owner with the rest of the family. `propertyV`, `validationV` and `cdiV` in `build.sbt` set to
   `1.0.0` instead of the snapshots.
   **Reflection 1.0.1** (decided by the owner on 2026-12-08): Reflection's fix after its tag (`0f3c37d`) is released
   as 1.0.1 and published together with 1.0.0, and every member of the family moves to 1.0.1 at once, so that no
   application mixes two Reflection releases: here `reflectionV` in `build.sbt` and `sbt-scala-ee-reflection` in
   `project/plugins.sbt`, then step 2 again. **Done on 2026-12-08 against the snapshot:** both name `1.0.1-SNAPSHOT`
   (Reflection `510ca35` in the local Ivy repository), and step 2 passed on it with the siblings republished on it.
   Left for the release: once Reflection's release commit sets 1.0.1, both drop `-SNAPSHOT` (no other change).
2. The README's checks green with Scala 3.9.0 and with 3.10.1 (`SCALA_EE_SCALA_VERSION=3.10.1`): the unit tests on the
   JVM and on Node.js, `forbiddenApiCheck`, the four conformance programs on HotSpot, as a native image and on Node.js,
   `pilotCheck`, `apiCheck`.

## 4. Releasing 1.0.0

**The release commit**, on `master`, when the owner asks for it:

1. `version.sbt`: `ThisBuild / version := "1.0.0"`; `CHANGELOG.md`'s heading `1.0.0` with the date.
2. Commit as "Release 1.0.0" and tag that commit `v1.0.0` (annotated).
3. The next commit sets `version.sbt` to the next snapshot (`1.0.1-SNAPSHOT` or `1.1.0-SNAPSHOT`); from then on
   `apiCheck` runs with `SCALA_EE_API_BASELINE=1.0.0`.

**Publishing** (the owner), from PowerShell and a clean checkout of the tag:

```powershell
git checkout v1.0.0
```

```powershell
sbt --server -batch "clean; publishAllSigned"
```

Inspect `target/sona-staging` (every artifact with `.jar`, `-sources.jar`, `-javadoc.jar`, `.pom` and an `.asc` per
file; the POM with licence, SCM and developer; fourteen artifacts, seven modules for two platforms), then

```powershell
pwsh -File scripts/publish-central.ps1 -SkipPublishSigned -PublishingType USER_MANAGED
```

and publish the deployment in the Portal's web interface. Central may stay in PUBLISHING longer than the script polls;
a timeout is not a failed release, so check the deployment's state and never upload twice.

## 1.1.0, released on 2026-12-13

The twelve members of the family were published together, on the owner's word: in a release clone the branch `1.1.x`,
the release commit and the tag `v1.1.0`, the signed bundle from that tag, the upload as `USER_MANAGED`, and the Portal's
release of each member after the ones it depends on. Every sibling and plug-in is named at 1.1.0. `1.1.x` goes on as
1.1.1-SNAPSHOT and `master` as 1.2.0-SNAPSHOT, both on the siblings' releases from Maven Central; the API is compared with 1.1.0 from here on.
