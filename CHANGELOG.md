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
