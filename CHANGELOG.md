# Changelog

## 2.0.0 (2026-12-28)

- Release the case-class JSON mapping and constructor-default support with Scala EE 2.0.

## 1.1.0 (2026-12-13)

* Security (`docs/ARCHITECTURE.md` 5.1, 6.4, 9.4, 9.5, E-J30): a document can no longer choose that reading it costs
  the square of its length, or that writing it back fills the memory. 1.0.0 is affected, and there is no 1.0.1: update
  to this release.
  * `scala-ee-json`: an object whose names share their hash codes is indexed by the order of its names.
  * `scala-ee-json-mapper`: a plain `Set` or `Map` member, the places of one identity and the keys beside a reference's
    identity are read in linear time. The `Set` a document makes keeps the document's order as before and is no longer
    a `ListSet`.
  * `scala-ee-json-mapper`: a document with thousands of different values of one hash code, or of hash codes that share
    one slot of a hash table, in one set, map or among its identities ends with the new problem `hash-collisions`.
  * `scala-ee-json-mapper`: a decimal whose exponent stands for more than 1,000 zeros (`1e300000000`) is a
    `type-mismatch`, and one beyond the range of `Int`, which threw a `NumberFormatException`, too. A decimal with more
    than 100 such zeros is written with its exponent (`1E+300`) instead of in plain notation. A decimal or an integer
    in a string has at most 4,096 characters.
* `scala-ee-json-mapper`: reference types (the ORM's XR-O4, `docs/ARCHITECTURE.md` 8.4). The builder's
  `reference(adapter)` names a reference class such as the ORM's `Ref[T]` through the new SPI
  `spi.ReferenceAdapter[R]` (`referenceClass`, `target`, `id`, `loaded`, `empty`, `of`, `targetMember`). A reference is
  written as `null` or `{"id": …}`, and as its target through the view only where it is loaded and the view continues
  through `get`; `write` never loads. On input its identity is a `ReferenceRequest` in the resolver's rounds (`held` is
  `None`): `Existing(target)` gives a reference to it, `Existing` with a reference is taken as it is, `New` is
  `reference-not-found`, `Refused` is `reference-refused`; keys beside the identity are `not-accepted`; an unchanged
  reference asks nothing; references are planned, checked for staleness and tracked by identity. Schemas: the identity
  object or `null`, with the target's schema where an output view expands it.
* `scala-ee-json-mapper`: owner pointers (the ORM's XR-O6, 8.5). The builder's `ownerPointer[A]` marks every member
  annotated with `A` (`BoundProperty.ownerPointer`). An owner pointer is never read (`read-only`) and is written only
  where a view names it, as the owner's identity, never nested. A member that holds no single identified object is a
  `BindingException`.
* `scala-ee-json-mapper`: the JDK types the Anjunar Stack's models bind (its plan's A-J2, 6.4), forms of the core:
  `java.math.BigDecimal` and `BigInteger` (as `BigDecimal` and `BigInt`; a `java.math.BigDecimal` compares by value, so
  `12.5` for `12.50` is no change), `java.net.URI` (a string, `format: uri-reference`), `java.util.Locale` on the JVM
  (its BCP 47 language tag), `java.util.Optional` (`null` for empty), boxed Java values (`null` for `null`) and arrays
  of primitives, `String`, `UUID`, `BigDecimal`, `BigInt`, `Json` and described classes (an array, compared by its
  elements).
* `scala-ee-json-mapper`: names and exclusions per member on the builder (the plan's A-J3, 6.9):
  `bind[E](_.name(_.href, "url").ignore(_.internal))` with `ignoreOnInput`, `ignoreOnOutput`, `nameOf`, `ignoreOf`
  (`Members[E]`), for classes one cannot annotate. The rules hold for `E` and its subclasses; the builder's name wins
  over `@JsonProperty`, a subclass's rule over its base class's; exclusions add to `@JsonIgnore`'s. A name opts a
  `lazy val` or `def` in, binds under `BindingMode.Annotated`, and is a `BindingException` on a member that is not
  bound.
* `scala-ee-json-mapper`: views by name, by default and mounted (the plan's A-J4, 7.2 rule 10, 7.3), for the
  application's named entity graphs. `View.mount(_.author, User.summary)` and `mountAt(path, view)` select a position
  and below it what another view selects, as its paths written out from there (`View.none` the position alone,
  `View.all` everything below it). The builder's `view(name, v)` names a view, `mapper.view[E](name)` gives it back
  typed and `mapper.views` lists them; the builder's `defaultView(v)` is the view of every call on that class or a
  subclass that names none (`write`, `read`, `prepare`, `patch`, `track`, `schema`, `reach`, also through an `Option`
  or a collection), and `mapper.defaultView[E]` answers which. `preload` resolves both.
* `scala-ee-json-mapper`: `View.at` on a path that ends at a collection's elements or a map's values
  (`at(PropertyPath[BlogPost](_.tags.each))`) gives a view of the element class; 1.0 kept the element step in the
  paths it gave (`View(Tag[*].label)`).
* `scala-ee-json-mapper`: parameters and messages (the plan's A-J5, 14.2). Every problem carries the parameters its
  message is made of: `type-mismatch` its `expected` and `found` tokens, the `value` and, where it applies, the `type`,
  `min` and `max`; `null-not-allowed` its `position`; `required`, `unknown-property` and `not-accepted` the `property`
  and `class` or `reason`; the other codes theirs. Notes carry them too (`Note.parameters`). The new
  `ProblemMessages` makes a message from a code and its parameters: `english`, the default, and `german`. The builder's
  `messages(m)` sets it for a mapper's problems and notes, `mapper.messages` says which, and `Problem.in`,
  `Problems.in` and `Note.in` translate afterwards. A violation keeps Validation's message. The problems' JSON form
  now lists these parameters, which it listed as `{}` before.
* Documents: the requests of other members recorded in `docs/ARCHITECTURE.md` 16.8 (the plan's A-J6; the Anjunar Stack
  audit's F-AS1), 16.5 revised for Scala EE JAX-RS's module `scala-ee-jax-rs-json-mapper`, stale texts corrected
  (F-AS11). No code changed.
* `scala-ee-json-mapper`: the problems' JSON form read back (Scala EE JAX-RS's XR-RS3, 14.3): `Problems.fromJson` reads
  an array of problems, `Problem.fromJson` one; paths as strings and indices, parameters as strings, numbers, booleans,
  `null` or trees, so that writing what was read gives the same form. Validation's own form, without `code`, reads as
  `constraint`. A client shows a server's problems in its own language with `in`.
* `scala-ee-json-mapper`: the forms that take a `Type` refuse a view whose root is neither the class the call's root
  holds (through `Option`, collections and a map's values) nor a base class of it, with an `IllegalArgumentException`
  before anything is read or written (XR-RS3, its C45; 15.1). 1.0 applied such a view's names to the wrong class.
* `scala-ee-json-mapper`: a bare identity where a reference is read, a string or a number, reads as `{"id": …}`
  (the ORM's F-W7-1, 8.4), so that a server that writes references as objects still takes the id strings of the ORM's
  1.0 codec. Writing and schemas are unchanged.
* `scala-ee-json-mapper`: `identityJson(value)` and its `Type` form give an object's identity as a document writes it in
  `{"id": …}`, for a path or query parameter that names an object (the plan's A-J7, for Scala EE JAX-RS's A-RS11, 15.1):
  the run-time class's identity, through `Option` and references (8.4); `None` for `null`, a class without an identity
  and an identity not yet assigned; an object of another class is an `IllegalArgumentException`.
* `scala-ee-json-mapper`: `Tracked.view` and `Tracked.always`, the views a tracked model was tracked with (12.2), so that a
  client refuses to send changes a server's view would not take (Scala EE JAX-RS's A-RS11).
* `scala-ee-json-mapper`: a version, `Builder.version[E](_.version)` (6.8, the ORM's WP21): a document never writes it,
  and one whose version is not the current one of an existing object it writes into gets the new problem `stale` under
  every input rule, so that every `prepare` refuses a client's stale document before anything is planned. A missing
  version or `null` asks nothing; a new object keeps its own.
* `scala-ee-json-mapper`: the access control's turn before a call (11.6 point 9, Scala EE Property's XR-PP-C2, with Scala
  EE JAX-RS). `AccessControl.prepare(root, reach, call)`, with `spi.CallKind` (`Write`, `Merge`, `Create`), is called by
  the mapper after a call's arguments are checked and before its first decision, never for `permitAll` and not by
  `track`; `prepareAsync` (default `Future.unit`) and `preparesAsync` (default `false`) are for loaders that answer
  through a `Future`: the glue awaits `JsonMapper.prepareAsync(root, tpe, view, call)`, which never throws, where
  `JsonMapper.preparesAsync` says so. What an access control throws leaves the call unwrapped.
* `scala-ee-json-mapper-policy`: `PolicyAccess` prepares the session in that turn (`Mode.Read` for a write, `Mode.Input`
  for a merge, `State.New` for a merge into a target declared new, nothing for a creation without one) and in
  `prepareAsync`; `preparesAsync` is true. A glue no longer calls `PolicyAccess.prepare` before a call; where it still
  does, the call loads nothing more. A call that nobody prepared, which failed with `FactNotLoaded` in 1.0, now gets its
  facts; with asynchronous loaders it fails with the session's "use prepareAsync" unless the glue awaited
  `prepareAsync`.
* `scala-ee-json-mapper-policy-cdi`, a new module (11.6 point 10, 16.3, Scala EE Property's XR-PP-C1): its extension
  `PolicyAccessExtension` adds a request-scoped `AccessControl` bean, `PolicyAccess(session, mapper)` on the
  application's `PolicySession` bean (Property's `scala-ee-property-policy-cdi` produces one) and the mapper bean, and
  runs `PolicyAccess.check` with the one `Policy` bean when the deployment is validated, at the priority `LibraryAfter`,
  after the observers that preload views. No session, a session every caller would share (`@Singleton`,
  `@ApplicationScoped`), no or a second `Policy` bean and a failed check are deployment problems.
* `scala-ee-json-mapper`: `covers(reading, writing)` and `covers(tpe, reading, writing)` (7.3, Scala EE JAX-RS's F-ER-1):
  whether `reading` selects everything `writing` selects, as the calls compile the two (rule 3, collections, `Option`
  and maps, mounts, narrowings per subtype), `null` for the class's default view; a view of another class is an
  `IllegalArgumentException`. Only selections are compared, not access. For a client that refuses to save an object
  under a wider view than it read it with.
* `scala-ee-json-mapper`: the builder's `memberNames`, and with it `propertyNames` and `forMapper` of
  `scala-ee-json-mapper-validation`, answer before `build()` from the builder's configuration as it is at the call,
  also for a builder that is never built (10.4, the Anjunar Stack's F-C4-3). 1.0 answered there with the members' own
  names, so a validator that ran before `build()`, or a factory given a builder that was never built, named members in
  violation paths. Once a mapper is built the names are its own, until the builder builds the next.
* `scala-ee-json-mapper`: under `BindingMode.Annotated` the builder's `identity`, `version` and `ownerPointer` opt
  their members in, as `@JsonId` does (6.2, the Anjunar Stack's F-C4-5): the ORM's `Entity.id` and `Root.version`,
  which `OrmJson.configure` declares on the builder and its base classes do not annotate, were not bound before, so an
  entity's JSON had no identity and no version and a reference to one could not be read.
* `scala-ee-json-mapper-validation`: `forMapper` no longer installs `traversal(NoCascade)` (10.3, the Anjunar Stack's
  F-C4-7), so that its factory's validator, used outside the mapper by a test or a tool, reports the violations of
  nested objects along `@Valid`; the mapper's results are unchanged, at the cost of the cascade's work. `NoCascade`
  stays for a factory that serves the mapper alone: `forMapper(builder).traversal(NoCascade)`.
* `scala-ee-json-mapper-policy`: `PolicyAccess` takes a reach without a property, a string's, a JSON tree's or a codec
  value's, not to the policy session (11.6 point 9, the Anjunar Stack's F-C4-14): the mapper's turn before a call,
  `prepareAsync`, `found` and the glue's `prepare` skip it, since the session would walk nothing and load nothing.
  Under CDI the session needs the request's caller, so a 404's problem failed with "no caller is set for this
  request" where the caller was set only after matching.

## 1.0.0 (2026-12-08)

* `scala-ee-json` (phase J1, `docs/j1/report.md`): the immutable tree `Json` (`Null`, `Bool`, `Num` as its lexeme, `Str`,
  `Arr`, `Obj` in document order), `Json.parse` with `Limits` and `JsonSyntaxException`, `render` and `renderTo`,
  `Numbers` (the same number text on every platform), and on Scala.js `JsJson.fromJs` and `toJs`.
* `scala-ee-json-mapper` (phase J2, `docs/j2/report.md`): `JsonMapper` with its builder (`write`, `schema`,
  `bindingOf`, `preload`, `withAccess`), `Binding` and `BoundProperty`, `View`, the annotations `@JsonProperty`,
  `@JsonIgnore`, `@JsonId`, `@JsonAlways`, `@JsonWith`, `@JsonInline`, `@JsonTypeName`, the SPIs `AccessControl`,
  `JsonCodec`, `NamingStrategy`, `Unwrapper`, `Problem` and `Problems`, `Inclusion`, `BindingMode`, `SchemaFor`,
  `WriteOptions`.
* `scala-ee-json-mapper` (phase J3, `docs/j3/report.md`): reading documents into objects. `read`, `prepareNew`,
  `merge`, `prepare` and `patch` on `JsonMapper`; `PreparedChange` with its problems, notes, planned changes, created
  objects and `apply()` with a stale check inside one `Property.batch`; `PlannedChange`, `Applied`, `Patch`, `Note`,
  `StaleChangeException`; `InputRules` (`lenient`, `strict`) and `MergeOptions`; the resolver SPI `EntityResolver` with
  `ReferenceRequest`, `Resolution`, `EntityResolver.contained` and `.none`, asked a round at a time; `View.narrowAt`.
  `JsonMappingException` is now an `IllegalArgumentException`. A `UUID` is read only with ASCII hexadecimal digits.
  One call has one object per class and identity: the places of an identity agree, or the document has the problem
  `identity-conflict` and nothing is written; a later place adds what an earlier one lacks; new objects may refer to
  each other through properties written after construction (a cycle through constructor parameters is `cycle`).
* `scala-ee-json` (phase J3): `Json.Obj.distinctNames`, known without a search for objects the reader built while it
  rejected duplicate keys and for `JsJson.fromJs`.
* `scala-ee-json-mapper` (phase J4, `docs/j4/report.md`): validation of every object a document writes into or
  creates, each by a call of its own, also beside other problems of the document. The SPI `ObjectValidator` with
  `SchemaFact` and `ConstraintFacts`, `MemberNames`, `ValidationScope`; `validator` and `memberNames` on `JsonMapper`
  and its builder; `MergeOptions.groups` and `scope` (`withGroups`, `withScope`). `Problem` has `template`,
  `constraint` and `source`, which its JSON form writes for a violation. Schemas for `Create` and `Update` carry what
  the constraints say (lengths, sizes, bounds, patterns, formats, `const`, `required`).
* `scala-ee-json-mapper-validation` (phase J4): Scala EE Validation plugged into the mapper. `validation(factory)` and
  `propertyNames` on the mapper's builder, `forMapper(builder)` on Validation's builder, `NoCascade`,
  `problem.violation`, `unwrapperFor`. A cascading factory gives the same problems: only a call's own violations count.
* `scala-ee-json-mapper-time` (phase J4): `javaTime()` registers codecs for `Instant`, `OffsetDateTime`,
  `ZonedDateTime`, `LocalDateTime`, `LocalDate`, `LocalTime`, `OffsetTime`, `Duration`, `Period`, `YearMonth`, `Year`
  and `MonthDay`, as ISO 8601 strings with schema formats and patterns; on Scala.js through `scala-java-time`. A
  `LocalDateTime` and a `LocalTime` keep their seconds, which `json-mapper` 1.2.0 cut off.
* `scala-ee-json-mapper-cdi` (phase J5a, `docs/j5/report.md`): `JsonMapperExtension` adds a `@Singleton` `JsonMapper`
  bean unless the application declares one, built from the `AccessControl` bean, which is required (a missing or
  ambiguous one is a deployment problem), and the `EntityResolver`, `NamingStrategy`, `Unwrapper`, `PropertyResolver`
  and `ObjectValidator` beans that resolve; `JsonMapperCustomizer` beans adjust the builder last. Client proxies for a
  request-scoped `AccessControl` or `EntityResolver` made by a producer.
* `scala-ee-json-mapper-validation-cdi` (phase J5a): `MapperValidationExtension` adds an `ObjectValidator` on the
  `ValidatorFactory` bean, a `PropertyNameProvider` with the mapper's JSON names and the mapper's `Unwrapper` adapted
  from Validation's, each unless the application declares one. It does not depend on `scala-ee-validation-cdi`.
* `scala-ee-json-mapper` (phase J5a): `AccessControl` and `EntityResolver` are described by Reflection (`@reflect`),
  for their client proxies.
* `scala-ee-json-mapper-validation` (phase J5a): `objectValidator(factory)`.
* `scala-ee-json-mapper` (phase J5b, `docs/j5b/report.md`): a property the caller may write and not read, that holds
  no objects and is not the identity, is written without a comparison with its current value: `PlannedChange.undisclosed`,
  and `before` is `PlannedChange.Undisclosed`. What the caller may neither read nor write is still unknown. The SPI
  method `AccessControl.found(objects: Seq[Found])`, called after each round of the resolver with the objects it
  answered `Existing`, a no-op by default; `Found` with the object, its request and its reach. `JsonMapper.reach(view)`
  and `reach(tpe, view)` give a `Reach`, what a call reaches below its root; `JsonMapper.boundClasses`.
* `scala-ee-json-mapper-policy` (phase J5b): `PolicyAccess(session, mapper)`, Scala EE Property's policy as the
  mapper's access control; `prepare` and `prepareAsync` load the facts a call with a view needs, `found` those of the
  objects the resolver finds; `PolicyAccess.check(policy, mapper)` at startup, the same property resolver and every bound
  class covered; `PolicyAccess.bounds(reach)`.
* `scala-ee-json-mapper` (XR-UI11 of Scala EE UI, decided by the owner on 2026-12-07): `InputRules.unknownType`,
  `UnknownType.Refuse` (both presets, as before) or `UnknownType.Declared`, with `withUnknownType`. Under `Declared` an
  object whose type key names no class the position admits, or which has none where it admits more than one, is read as
  the declared class if that class is concrete, and noted with the code `Refuse` reports (`unknown-subtype`,
  `missing-type`); the check of a typed partial document follows it. What `scalajs-ui-json` did, for a client that
  reads a projection of a server's hierarchy. No class is looked up by a name from a document.
* Phase J7 (`docs/j7/report.md`) changes no published module. Its pilot ports the application's feature "requests" to
  Scala EE Property, a view, the Property Policy and the mapper, and compares every document with the one
  `json-mapper` 1.2.0 gives on the application's own classes (`pilot/`, `sbt pilotCheck`, not published): each
  difference is one of five listed deviations (key order, the problem form's added fields, messages, a local time's
  seconds, no type key outside a hierarchy).
* The release (`docs/release.md`): `scripts/publish-central.ps1` and the command aliases `publishAllLocal` and
  `publishAllSigned` for the fourteen published artifacts, as in the siblings.
* The owner's answers of 2026-12-08 change no published module. Two rules for collections that load on first access,
  as the ORM's do, are now stated and tested (`merge-loading`): `write` reads what the view selects; `prepare` reads
  every collection the document names and no other, and `apply()` none it did not. A resolver may suspend between
  rounds, never in `apply()`.
* `scala-ee-json-mapper` (Scala EE JAX-RS's F-RS7-1, in 1.0 at the owner's word, 2026-12-08): a subtype with type
  parameters of its own is no candidate of a position of its supertype, so a position like the application's
  `Seq[DTO]`, where `DTO` has `Table[C]` among its subtypes, writes and reads its other classes instead of failing for
  every value. An object of such a class there is the problem `not-described`, a type key naming it `unknown-subtype`,
  each with the reason; schemas list the candidates only. No change of the API.
