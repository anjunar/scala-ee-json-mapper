# Scala EE JSON Mapper — collected material

**Status:** material for the architecture, collected on 2026-12-05. Not an architecture: no decision is taken here.
The architecture is to be written from this material (by Claude Fable, at the owner's wish).

**Sources read** (all read-only):

* the old mapper, `C:\Users\Patrick\IdeaProjects\json-mapper` (release 1.2.0, master `cb3382d`): README,
  `docs/architektur-review.md`, the sources of `core` and `jpa`;
* the application, `C:\Users\Patrick\IdeaProjects\anjunar\anjunar-stack`: the platform (`platform/jvm`, `platform/frontend`),
  the blog and user features;
* the frontend mapper `scalajs-ui-json` in `C:\Users\Patrick\IdeaProjects\scalajs-ui`;
* Scala EE Property (`docs/ARCHITECTURE.md` draft 0.19, sections 2.3, 13, 23; the pilots `pilots/policy`, `pilots/json`);
* Scala EE Validation (`docs/ARCHITECTURE.md` draft 0.15, sections 2.5, 6.1, 7.2, 9.5; the core's API);
* the ORM drafts (`scala-ee-orm/docs/ARCHITECTURE.md` 0.2, `Scala-EE-ORM-Architecture.md` 0.1).

The owner's request, in short (2026-12-05): build `scala-ee-json-mapper`, conceptually the same as the old mapper.
The Property Policy runs over the properties (Property was extended for SQL and the policy: canonical paths).
The old meta-model of the anjunar stack and the Hibernate entity graph that steers the mapper are replaced.
The JPA dependency for bidirectional relations goes away: "the Property framework takes over that work".
The mapper runs in the backend (with the policy) and in the frontend (the policy perhaps not needed).
It validates with Scala EE Validation. What is missing in Validation or in another framework is added there.

---

## 1. The old mapper (json-mapper 1.2.0)

### 1.1 Shape

* Scala 3.3; binds through the owner's older libraries `scala-universe` (run-time reflection, `setAccessible`)
  and `scala-reflect` (macros); JVM only.
* Two modules: `json-mapper-core` (no persistence; Jakarta JSON-B annotations, Jakarta Validation API) and
  `json-mapper` (adds JPA/Hibernate: `EntitySchema` whose properties double as JPA metamodel attributes for Criteria
  queries, `hibernate-core` 7.2).
* Its own JSON tree (`intermediate.model.JsonNode` …), parser and generator; Jackson only behind a converter.
* API, `JsonMapper(validator, loader, inject)` built per request:
  * `serialize(instance, resolvedClass, graph: Option[EntityGraph], projection: Option[JsonSchema]): String`
  * `deserialize(json, instance, resolvedClass, graph): Any` — merges into an existing instance
  * `prepare(json, entity, resolvedClass, graph): PreparedChange[T]` — deferred; `applyChanges()` at most once
  * `JsonMapper.schema(...)` — JSON Schema export (whole class, a `BeanSchema`, or a typed projection)
* `MappingRun`: state of one call (rule instances, graph lookups, errors, deferred writes). Shared serializers are
  stateless.

### 1.2 What decides what is read and written

Four layers, applied per property:

| Layer | What it is | Where |
|---|---|---|
| JSON membership | members annotated `@JsonbProperty` (name from its value) | `BeanMetadata.model` |
| Schema | a companion `SchemaProvider[S]` names a `BeanSchema[T]`/`EntitySchema[T]`; only registered properties are mapped | `BeanSchema.properties` |
| Rule | per schema property a `VisibilityRule[E]` class: `isVisible(instance, property)`, `isWriteable(instance, property)`; default `DefaultRule` = visible, not writable; instantiated per run through an injector (CDI in anjunar) | `MappingRun.rule` |
| Entity graph | a JPA `EntityGraph` (named, `@NamedEntityGraph`) limits the properties of `EntityProvider` types, recursively through subgraphs; below a non-entity the root graph applies again; `@JsonbGraphProperty(transitive = true)` and `links` bypass it | `BeanMetadata.excludedByGraph` |

On deserialisation the graph limits only *stored* entities (`version > -1`); a new entity is written as a whole (as far
as the rules allow).

### 1.3 Serialisation

* Omits `null`, `""`, empty collections, `false` (unless a projection marks the property `required`).
* Subtypes: `@JsonbTypeInfo`/`@JsonbSubtype`, key `@type`, written once the object is non-empty.
* `@UseConverter(classOf[C])` owns the wire form of a property (always a string), e.g. Lexical → Markdown.
* `@JsonbAnyProperty`: a map whose entries are inlined into the object.
* A projection (`JsonSchema`) narrows the output further (`context.includes(name)`).

### 1.4 Deserialisation

* **Merge into existing objects**: a missing key leaves the value untouched; collections and maps must be pre-initialised
  and are refilled (`clear(); addAll(...)`); nested beans without identity merge in place (or are created when empty).
* **References**: a nested object of a `DTO`/`EntityProvider` type with an `id` is loaded through
  `EntityLoader.load(id: UUID, clazz)`, which is the application's **authorisation boundary** (even an unchanged id goes
  through it); `null` from the loader rejects the id. Ids must be canonical UUID strings.
* **Collections**: object elements with `id` are loaded, without `id` created; no matching against existing elements
  (no reconciliation).
* **Validation**: per property, `validator.validateValue(clazz, name, value)` (Jakarta) before the write is recorded.
  No cross-property constraints (no owner).
* **Two phases**: phase 1 reads, resolves, validates and records write closures; phase 2 runs them only if the whole
  document had no error. Errors are collected (`ErrorRequest(path: List[Any], message)`, path like
  `["tags", 0, "label"]`) and thrown together as `ErrorRequestException`.
* **Bidirectional JPA relations** (this is what goes away): after writing a relation the mapper reads `@OneToOne`,
  `@OneToMany(mappedBy)`, `@ManyToOne`, `@ManyToMany(mappedBy)` and sets the other side; on replacing a to-one it
  disconnects the previous target's inverse (`disconnectToOne`). Inverse sides are found by `mappedBy` or by searching the
  target class for an annotation whose `mappedBy` names this property.
* `JsonPatch[T]`: a typed, unapplied partial document (an MCP/tool contract), bound without loading anything.

### 1.5 Schema export and projections

* `JsonSchemaDerivation`: JSON Schema from the class, `@JsonbProperty` names and Jakarta constraints (`@Size`,
  `@NotNull`/`@NotBlank` → required, `@Pattern`, `@AssertTrue`, partly `@Min`/`@Max`).
* `Projection[E]`: an immutable, typed selection of schema properties (`fields`, `and`, `requiring`, `patch`,
  `items(collection, elementProjection)`, `refine`, `envelope(target, collection)`); also usable as a write whitelist
  (`names`, `contains(path)`). Contract metadata only; rules, graphs and validation still decide.
* Per property, `$links` (HATEOAS `Link(rel, url, method, @type)`) and a nested `schema`.

### 1.6 Known weaknesses (from `docs/architektur-review.md`, 2026-10-24, and Property 2.3)

Concurrency of shared state (since fixed by `MappingRun`), JPA in the core (since split), setters fire for unchanged
values, no change events and no batch, `null` for a collection throws `NullPointerException`, collections are cleared and
refilled, a `Property` member would be treated as a bean, schema classes restate every member.

---

## 2. How anjunar uses it

### 2.1 Numbers (2026-12-05, `features`, `platform`, `application`)

| Use | Count |
|---|---|
| `@EntityGraph("…")` on REST methods | 230 |
| `@NamedEntityGraph` declarations | 83 (38 standalone, 45 inside `@NamedEntityGraphs`), with 73 subgraphs (corrected 2026-12-06; first counted as 45) |
| `PreparedChange[...]` parameters and uses | 174 |
| `SchemaProvider[...]` companions (schema classes) | 139 (Property 23.5 counted 136 classes, 715 member declarations) |
| `VisibilityRule` implementations | 19 |
| `@JsonbSubtype` | 47 |
| `@JsonbGraphProperty` | 21 |
| `@UseConverter` | 5 |
| `JsonMapper.schema(...)` (MCP tool schemas) | 21 |

### 2.2 The REST glue (`platform/jvm/.../rest`)

* `MapperMessageBodyReader`/`Writer` (JAX-RS, priority 3900) handle every `DTO`, `java.util.Collection` and (writer)
  `Map`. The graph name comes from the resource method's `@EntityGraph` annotation (`RestMethodSupport.entityGraphName`),
  the graph itself from `EntityManager.getEntityGraph(name)`.
* `PreparedChangeMessageBodyReader` (priority 3800) turns a body into `PreparedChange[E]` against a new instance;
  `PreparedChangeParamConverterProvider` does it for `@PathParam` ids (load the entity, then prepare). The process layer
  calls `applyChanges()` after its preconditions.
* `EntityChanges` (shared by REST and the MCP tools): optimistic locking on top of the mapper — `seen(json)` reads the
  sent `version`, `requireCurrent` compares it (409 on conflict), `claimNext` locks with
  `PESSIMISTIC_FORCE_INCREMENT`, then `prepare`. `referenceLoader` = `EntityManager.find` + the `ReferenceAccess` bean
  (`canReference(entity)`, 403).
* Rules are instantiated by `RuntimeContext.rule(clazz)` with the request's beans (e.g. `CurrentIdentity`).
* `ErrorRequestExceptionMapper` turns collected errors into the HTTP problem; `BeanConstraintViolationExceptionMapper`
  for explicit validation.

### 2.3 The meta-model of the stack

* `AbstractEntitySchema[E <: AbstractGlobalEntity](em)` declares the inherited members once: `id`, `version`, `links`,
  `modified`, `created`. Every entity has `object X extends RepositoryContext[X] with SchemaProvider[X.Schema]` and a
  `class Schema extends AbstractEntitySchema[X](RuntimeContext.entityManager())` restating each mapped member with its
  rule: `property(_.title, classOf[AdministratorRule[BlogPost]])`, `reference(_.author)`, `set(_.tags, rule)`.
* The schema properties are also JPA metamodel attributes, used by the search framework and Criteria queries
  (`context.root.get(Commission.schema.status)`, Property 23.6).
* Rules (`features/user`): `AdministratorRule` (all read, admins write), `AdministratorCreateRule` (written only while
  `version == -1`), `AdministratorOnlyRule`, `AdministratorReadOnlyRule`, `AdministratorSecretRule`, `Operator*Rule`,
  `ManagedRule` (owner-based: the owner reads and writes; others read according to per-user `ManagedProperty`
  visibility settings, `OwnerProvider.owner()`), `AccountAdministratorRule`. A marker trait `PublicVisibility` is read
  by an architecture test.
* `SchemaHateoas.enhance(entity, schema)` sends a client-side meta-model with the data (`Data[E](data, schema)`):
  per property its name, type, nested schema and `$links` (e.g. the link to configure a managed property's visibility),
  walking nested owners.

### 2.4 Example: the blog post

`BlogPost` (JPA entity, `@Localized` texts) declares the graphs `BlogPost.list` and `BlogPost.full` with subgraphs for
`author: User`, `coverImage: Media`, `tags`, `series: BlogTag`; `full` adds `version`. `BlogPostController` puts
`@EntityGraph("BlogPost.full")` on read, editor, create (`PreparedChange[BlogPost]`), update (`@PathParam("id")
change: PreparedChange[BlogPost]`) and delete. Transient presentation members (`locale`, `availableLocales`,
`seriesTotal`, `commentCount`) are `@JsonbProperty`; some carry `@JsonbGraphProperty(transitive = true)` so that no graph
filters them. Collections are `java.util.Set`/`List` initialised in the class; relations are `var` with `@ManyToOne`
etc. **The graph does two jobs at once:** it tells Hibernate what to fetch, and it tells the mapper what to emit and
accept.

### 2.5 The frontend

`platform/frontend/HttpJson` uses a second mapper, `scalajs-ui-json` (`ui.json.JsonMapper`, about 1,460 lines,
Scala.js): models are classes of `ui.core.state.Property`/`ListProperty` with a derived `JsonSchema[M]`;
`serialize(model)` sends the changed properties; `HttpJson` then adds the expected version for optimistic locking and
removes blank `id` and `@id` strings from the payload (`omitEmptyIds`; made precise 2026-12-06). It has no policy, no validation and no graph; the server's rules and `$links` decide what the UI offers.
Property 2.2 notes that `scalajs-ui` is to move to Scala EE Property.

---

## 3. What the foundations offer today

### 3.1 Scala EE Property (1.0, in `~/.ivy2/local` as 1.0.0-SNAPSHOT)

* Holders `Property`, `ReadOnlyProperty`, `ListProperty`, `SetProperty`, `MapProperty`; `setAll` with a minimal diff;
  `Property.batch` (one coalesced notification per property); `bindBidirectional` (value binding between two properties,
  **not** relation inverses).
* Resolution engine (`scala-ee-property-resolution`): `PropertyResolver`, `PropertyModel` per class (cached),
  `LogicalProperty` kinds `Scalar`, `ListOf`, `SetOf`, `MapOf`, `Plain` (plain members, `var` and `java.util` collections
  included), `isWritable`/`reason`, `isBound`, `visibility`, `annotations`, logical `valueType`/`elementType`/`keyType`.
* Paths (`scala-ee-property-path`, Reflection api only, also Scala.js and Native): `PropertyPath[E, V]` from a selector
  `PropertyPath[User](_.addresses.each.city)`, `PropertyPath.all`, `/` composition, `render`; resolution
  `resolver.resolve(path)` (≈10 to 35 ns cached, 0 B). The capture protocol (`PathCapture.rooted1..4`, `PathScope`,
  `Captured`) lets consumer DSLs write `policy[User] { u => readable(u.id); writable(u.name) }` and
  `query[Commission] { c => select(c).where(c.status === Open) }` without constructing an entity.
* Section 13 already fixes the mapper's contract with Property **[D]**: two phases with one `Property.batch` around
  phase 2; never replace a holder, never unbind, never downcast a read-only holder; collections reconciled by the
  mapper's matching then one `setAll`; nested objects merge or replace (13.6); the table of 13.4 (missing, read-only,
  bound, `null`, wrong type, non-public) as recommended defaults **[P]**, each the mapper's decision.
* Section 23.5 fixes the Property Policy's place **[D]** (Q-P52): a module of its own above the engine (name open, e.g.
  `scala-ee-policy`), asked by the JSON mapper, forms and API layers; rules keyed by one-step paths per type, applied
  wherever the type appears, inherited through `baseTypes`; owner passed down the walk; all paths resolved at startup.
  23.7: the mapper asks the policy by the one-step path of the type it is at, or by a node of a tree the policy compiled;
  error positions are canonical path + indices.
* The pilots (`pilots/policy/Policy.scala`, `pilots/json/JsonMapper.scala`) are working prototypes of both on the
  engine: `rules[User] { u => readable(u.nickName); writable(u.email, Rule.owner); ownedBy(u.id) }`, `Policy.build`,
  `view`, `write`; a two-phase JSON merge with `strict` mode, id matching and `setAll`.

### 3.2 Scala EE Validation (1.0 with V1 to V5)

* `validateChanges[T](value, changes: Map[String, Change], scope: ChangeScope, groups*)`, with
  `Change.Set(value)` / `Change.Merge(changes)` and `ChangeScope.Affected | All`: validates the object *as it would be
  after the write* (snapshot overlay), cross-property constraints included. Designed for the mapper (Validation 9.5):
  phase 1 decodes into a change tree and calls it; phase 2 writes only without violations.
* `constraintsOf[T]` (`ClassConstraints[T]`) for JSON Schema export; 9.5 has the proposed constraint → JSON Schema table.
* `PropertyNameProvider.name(owner, property)`: the mapper supplies JSON names so that violation paths name what the
  client sent. `Violation(path: Path, constraint, messageTemplate, parameters, message, invalidValue, …)`, `Path` with
  `PathNode.Property/Index/MapKey`.
* `scala-ee-validation-property` (`PropertyValueAccess`, `LiveValidation`) and `scala-ee-validation-cdi`
  (`Validator`/`ValidatorFactory` injectable, request locale).

### 3.3 Scala EE CDI, Reflection

CDI 1.0 (extensions, synthetic beans, request scope) can carry the request-scoped parts (identity, loader, policy
context). Reflection 1.0 describes the classes (`@reflect`, scopes), on the JVM, native image and Scala.js.

### 3.4 The ORM drafts

`scala-ee-orm` 0.2: "No inverse collections. `customer.orders` is a query, not a member." The graph-persistence draft
0.1: each relationship declares its writing side; inverse relations are navigational; an inverse-only change is
rejected; explicit `merge` of a graph, versioned roots, sparse commands "expected version plus explicitly changed fields
and relation operations". Fetch plans by selectors, `Fetch[Order](_.customer, _.lines.each.product...)` (Property 23.7).

---

## 4. Requirements (as far as the owner stated them or the old mapper implies them)

| # | Requirement | Source |
|---|---|---|
| R1 | Conceptually the old mapper again: serialise, merge into existing objects with identity kept, references by id through an authorising loader, two-phase write with all errors collected and paths, subtypes, converters, projections, JSON Schema export, typed partial documents | owner; 1.x |
| R2 | Works on Scala EE Property models through the resolution engine (holders and plain members); writes per Property 13 (one batch, `setAll`, no holder replaced) | owner; Prop. 13 |
| R3 | Access through the Property Policy over canonical paths, not through schema classes and rule classes | owner; Prop. 23.5 |
| R4 | No JPA dependency; bidirectional relations are not the mapper's job | owner |
| R5 | No Hibernate entity graph; what the graph did for the mapper (which properties, how deep) comes from elsewhere | owner |
| R6 | Validates with Scala EE Validation (`validateChanges`, JSON names in paths); gaps are fixed in Validation | owner; Val. 9.5 |
| R7 | Runs in the backend (JVM, with policy) and in the frontend (Scala.js; policy perhaps not needed) | owner |
| R8 | Gaps in any family framework are fixed there, not worked around | owner |
| R9 | Family conventions: Scala 3.9 (and 3.10), sbt 2, projectMatrix JVM + JS, Reflection-based (no run-time Java reflection), MIT, 1.0 release with the family | family |

---

## 5. Gaps found

| # | Gap | Where it belongs |
|---|---|---|
| G1 | **Bidirectional relations.** Property has no notion of a relation inverse: `bindBidirectional` syncs *values* of two properties, not `post.author` ↔ `user.posts`. Nothing in Property 1.0 or its architecture would set the other side. The ORM drafts avoid the problem (no inverse members; inverse is navigational). So "Property takes over" is not yet true. | Property (a relation/inverse feature on top of the core?), or the ORM, or dropped by modelling (no inverse members) — the owner's decision |
| G2 | **What replaces the entity graph?** The graph steered both fetching and the mapper's output and input. Candidates: a projection of canonical paths (`PropertyPath.all`, Property 13.7/23.7), an ORM fetch plan (`Fetch[...]`), the policy alone, or one shared "view" type used by ORM, mapper and policy. | mapper / ORM / policy |
| G3 | **The Property Policy module does not exist.** Only a pilot. Name, module, rule model (rules as values, identity via CDI or parameter, owner propagation, `AdministratorCreateRule`'s "only while new", `ManagedRule`'s per-user visibility data), Scala.js support. | new module (Q-P52), designed before or with the mapper |
| G4 | **`Change` tree has no element-level merges.** `Change.Merge` is keyed by property name; a list element merged in place has no form (Validation 9.6 says "a collection is validated as the result of its reconciliation", i.e. `Set(sequence)`). For elements that are merged in place, cross-property constraints of the element would be checked only if the element is validated whole. | Validation (e.g. `Change.Elements(...)`/`MergeAt(index)`), if needed |
| G5 | **`PropertyNameProvider` takes a property name only.** If the mapper's names come from the policy or from per-path settings, `(owner, property)` may be enough; check. | Validation, if needed |
| G6 | **JSON names and other mapping annotations.** The core defines no annotation (ADR-P11); `@JsonbProperty` is Jakarta. The mapper needs its own annotations (name, ignore, subtype, converter, any-property) or a shared family annotation artifact. | mapper / `scala-ee-annotation` |
| G7 | **Identity and loading.** `EntityProvider`/`DTO` markers, `UUID id`, `version`; the loader per type. In the new world: what marks an entity, how ids are typed (`UUID` only?), how references to ORM entities are loaded (ORM `Ref`?), and how the loader authorises. | mapper / ORM |
| G8 | **Optimistic locking** lives in the application (`EntityChanges`) on top of `version`. The ORM draft has versioned roots and "sparse commands". Whether the mapper produces such a sparse command (changed fields + relation operations) for the ORM instead of writing into entities is open. | mapper / ORM |
| G9 | **HATEOAS / client meta-model** (`$links`, `SchemaHateoas`) is application code today but depends on schema classes; with the policy it needs another source (the policy can say per path what the caller may read/write). | application / mapper |
| G10 | **Frontend mapper.** `scalajs-ui-json` exists and works on `ui.core.state` properties; the new mapper on Scala.js would replace it once `scalajs-ui` moves to Scala EE Property. Its "send only changed properties" needs change tracking (Property listeners, or a diff). | mapper / scalajs-ui |
| G11 | **JSON text.** The old mapper has its own tree, parser and generator; on Scala.js the frontend works on `js.Dynamic`. A shared JSON AST and a parser/generator for JVM and JS (own, or an existing library) must be chosen. | mapper |
| G12 | **Plain JPA entities.** anjunar's entities are Hibernate classes (`var`, `java.util`). The engine resolves them as `Plain` properties (Property 23.6, E-P52), so the new mapper could serve them during a migration; but without JPA it cannot sync their inverses (G1), and Hibernate lazy proxies are not described by Reflection. | migration plan |

---

## 6. Open questions for the owner

1. **Bidirectional relations (G1).** What exactly should "Property takes over" mean?
   (a) a relation feature in Property (e.g. a declared inverse pair that keeps both sides consistent on `set`/`setAll`);
   (b) no inverse members at all, as in the ORM drafts (`customer.orders` is a query);
   (c) the ORM keeps them in sync on `merge`.
2. **The entity graph's successor (G2).** Should one object describe "which properties, how deep" for the ORM's fetch
   and for the mapper's output/input (as the graph does today), or does the mapper take a projection of paths and the
   ORM its own fetch plan?
3. **The policy in the frontend (R7).** In the frontend the server's policy has already filtered the document. Options:
   (a) no policy on Scala.js; (b) the same policy, to hide or disable fields the user may not change (today done with
   `$links`); (c) the server sends a compiled view of the policy (the client meta-model of `SchemaHateoas`).
   Is the policy module itself meant to compile for Scala.js?
4. **Order of work.** Is the Property Policy designed and built first (its own module, its own architecture), or
   together with the mapper in one architecture?
5. **Target models.** Does the mapper have to work on anjunar's existing Hibernate entities (plain `var` members) for a
   migration, or only on Scala EE Property models and the future ORM?
6. **Write target.** Should the backend mapper write into entities (as today, then the ORM merges the graph), or produce
   a sparse change command for the ORM (ORM draft 4.1)?
7. **Compatibility with the wire format.** Must the new mapper keep the old JSON shape (`@type`, `$links`, omitted
   empty values, error paths `["tags", 0, "label"]`) so that existing clients and MCP tools keep working?
8. **Typed partial documents and MCP.** Are `JsonPatch[T]`, `PreparedChange[T]` and `JsonMapper.schema` for MCP tools
   (21 uses) part of 1.0?
9. **Annotations (G6).** Own mapper annotations, or a shared Scala EE annotation artifact?
10. **Release.** Is `scala-ee-json-mapper` part of the joint 1.0 publish of the family, or later?

---

## 7. Notes for the architect

* Property 13 and 23.5 to 23.8 and Validation 9.5 already describe the mapper's side of each contract; the architecture
  should start from them rather than restate them.
* The pilots in `scala-ee-property/pilots` (`policy`, `json`) are runnable prototypes of the policy and of a two-phase
  merge on the engine.
* The old mapper's `docs/architektur-review.md` lists the 15 findings that 1.2.0 fixed; they are a checklist of things
  not to regress (concurrency, error model, two-phase write, subtypes, graph semantics).
* `EntityLoader` as the authorisation boundary for references, and the version check before a write, are security
  properties of the application today and must have a place.
