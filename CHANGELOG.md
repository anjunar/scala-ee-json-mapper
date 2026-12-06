# Changelog

## Unreleased (1.0.0-SNAPSHOT)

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
