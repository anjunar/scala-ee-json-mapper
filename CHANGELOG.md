# Changelog

## Unreleased (1.0.0-SNAPSHOT)

* `scala-ee-json` (phase J1, `docs/j1/report.md`): the immutable tree `Json` (`Null`, `Bool`, `Num` as its lexeme, `Str`,
  `Arr`, `Obj` in document order), `Json.parse` with `Limits` and `JsonSyntaxException`, `render` and `renderTo`,
  `Numbers` (the same number text on every platform), and on Scala.js `JsJson.fromJs` and `toJs`.
