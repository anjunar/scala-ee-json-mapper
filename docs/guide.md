# Scala EE JSON Mapper: user guide

This guide shows how to use the mapper (`scala-ee-json-mapper`) and the modules beside it. The rules behind it, and the
reasons for them, are in [`ARCHITECTURE.md`](ARCHITECTURE.md); section numbers in parentheses point there. The examples
are tests, run on the JVM and on Node.js: `mapper-tests/src/test/scala/com/anjunar/scalaee/json/mapper/GuideSuite.scala`.
Their models are the conformance program's (`mapper-tests/…/conformance/model/Model.scala`): `Customer` is a class of
holders with an `@JsonId`, `Person` a class of constructor `var`s with defaults, as the browser's models are.

```scala
import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
```

## 1. A mapper

A mapper is built once and shared; it is immutable and safe between threads. It cannot be built without naming its
access control (15.2, R-J6): a server names the Property Policy's bridge, a client `AccessControl.permitAll` (11.4).

```scala
val mapper = JsonMapper.builder.access(AccessControl.permitAll).build()
```

What it binds comes from Scala EE Reflection's descriptions: describe the model classes with Reflection's plug-in
(`reflectionInclude`). Public state is bound by default (`BindingMode.All`, Q-J14); `@JsonIgnore` leaves a member out,
`@JsonProperty("name")` renames it, `@JsonId` marks the identity (6.9). A class the mapper cannot bind fails when the
mapper first meets it, or at `preload`, with a `BindingException` that says why (6.10).

A class one cannot annotate, from a library or generated, gets the same on the builder (since 1.1). The rules hold for
the class and its subclasses; the builder's name wins over an annotation's.

```scala
JsonMapper.builder.access(AccessControl.permitAll)
  .bind[RestLink](_.name(_.href, "url").ignore(_.internal))        // {"rel": …, "url": …}
  .bind[Account](_.ignoreOnOutput(_.password).name(_.display, "display"))   // a def is opted in by its name
  .build()
```

The values a model holds have the forms of 6.4: strings, numbers, booleans, `UUID`, enums, `Option`, collections,
maps and described classes; since 1.1 also `java.math.BigDecimal` and `BigInteger`, `java.net.URI`, `java.util.Locale`
(on the JVM), `java.util.Optional`, boxed Java values such as `java.lang.Integer`, which may be `null`, and arrays. A
value of another type needs a codec on the builder (6.5).

## 2. Writing, with a view

`write` gives a `Json` tree; `render` gives its text, the same on every platform. A view selects what is written; with
none, everything bound is (7). The identity and, at a polymorphic position, the type key are always written.

```scala
mapper.write(c, View[Customer](_.name, _.home.get.city)).render
// {"id":"…","name":"Ada","home":{"city":"Berlin"}}

mapper.write(g, View[Gallery](_.items.each.title))           // `each` steps into a collection
```

A computed holder is written and never read back (6.2).

Since 1.1 a view can be mounted below a position, as an entity graph's subgraph: the position is selected and below it
what the mounted view selects (7.2, rule 10). The selector ends where a path may end, at the `Option` or at a
collection's elements.

```scala
object User:     val summary = View[User](_.nickName)
object BlogPost: val list    = View[BlogPost](_.title).mount(_.author, User.summary).mount(_.tags.each, View[Tag](_.label))
// the same as View[BlogPost](_.title, _.author.get.get.nickName, _.tags.each.label)
```

The builder names views for what names them at run time, an annotation's string or a configuration, and gives a class
a default view for the calls that name none (7.3):

```scala
val m = JsonMapper.builder.access(policy)
  .view("BlogPost.full", BlogPost.full)
  .defaultView(BlogPost.list)                 // for BlogPost and its subclasses
  .build()

m.view[BlogPost]("BlogPost.full")             // typed; an unknown name is a NoSuchElementException
m.write(post)                                 // as BlogPost.list
m.write(post, View.all[BlogPost])             // everything, named
```

A default applies to a call's root, also through an `Option` or a collection of it, for output and input alike; below
the root the call's view decides. `preload` resolves the named views and the defaults with the rest.

## 3. Reading a new object

```scala
val p = mapper.read[Person](Json.parse("""{"name":"Grace","age":85,"e_mail":"grace@example.org"}"""))
```

`read` throws `JsonMappingException` with every problem at once. Missing keys keep the constructor's defaults.

## 4. Merging into an existing object

Input runs in two phases (9.1): `prepare` reads the document against the target and plans every change without
writing; `apply` writes the plan in one batch. Between the two the application checks what it must.

```scala
val change = mapper.prepare(Json.parse("""{"name":"Ada L.","vip":true}"""), c)
change.ok                               // no problems
change.changes.map(_.pathText)          // Vector("/name", "/vip")
change.apply()                          // now c is changed, each holder notified once
```

`merge(json, target)` is `prepare(...).orThrow().apply()`. Merging what was just written plans nothing:
`mapper.prepare(mapper.write(c), c).isEmpty`. Holders keep their identity; a list holder is changed in place (9.5).

Where collections load on first access, as the ORM's do, `prepare` loads every collection the document names on the
target, also one whose write is refused, and no other; `apply` loads nothing (9.1). `write` loads what the view selects
(8.1). A resolver may suspend between its rounds, never in `apply` (9.4).

## 5. Problems and input rules

A value of the wrong form is a problem; a key the class does not bind is, under the default rules, ignored and noted
(9.2). `InputRules.strict` makes every refusal a problem, for tools and tests.

```scala
val wrong = mapper.prepare(Json.parse("""{"name":7,"nope":1}"""), c)
wrong.problems.all.map(p => p.pathText -> p.code)   // Vector("/name" -> "type-mismatch")
wrong.notes.map(n => n.pathText -> n.code)          // Vector("/nope" -> "unknown-property")
wrong.orThrow()                                     // throws JsonMappingException

mapper.prepare(doc, c, View.all[Customer], MergeOptions().withRules(InputRules.strict))
```

`problems.toJson` is the answer a REST resource sends (14.3).

Since 1.1 every problem and note carries the parameters its message is made of, the same in every language (14.2):
`/name` above has `{"expected":"string","found":"number","value":"7"}`. A client builds its own text from them, or the
builder gives the mapper's messages in German, or in an application's own `ProblemMessages`:

```scala
val de = JsonMapper.builder.access(AccessControl.permitAll).messages(ProblemMessages.german).build()
de.prepare(Json.parse("""{"name":7}"""), c).problems.all.head.message   // Erwartet: eine Zeichenkette, gefunden: 7
wrong.problems.in(ProblemMessages.german)                               // afterwards, as a glue does per request
```

A violation keeps Validation's message, which Validation localises.

With `-validation`, violation paths name what the client sent: `ValidatorFactory.builder.forMapper(builder)` takes the
builder's JSON names, `@JsonProperty` and the naming strategy included. They are the built mapper's names; before
`build()`, or for a builder kept only for its names, they follow the builder's configuration as it is at the call
(since 1.1; 1.0 gave the members' own names there, F-C4-3).

## 6. A patch

A `Patch[T]` is a typed partial document, bound without a target, applied later (9.8):

```scala
val patch = mapper.patch[Customer](Json.parse("""{"email":"ada@example.com"}"""))
mapper.prepare(patch, c).orThrow().apply()
```

## 7. Identities and the resolver

An object with an `@JsonId` is looked up by its identity through the mapper's `EntityResolver`, in rounds, never one
by one (9.4); one call holds one object per class and identity (Q-J16). A client has no resolver: identified objects
are matched against what the target already holds. Validation per written object (`-validation`, 10), the codecs of
`java.time` (`-time`), the CDI beans (`-cdi`, `-validation-cdi`, 16.3) and the policy's bridge (`-policy`, 11.6) are
built on the builder; the README shows how.

## 8. Change tracking

A client sends what changed. `track` takes the model's document as a baseline; `changes` is what differs now, as a
document that `merge` on the server reads as it would the whole one (12).

```scala
val tracked = mapper.track(c, View.all[Customer], always = View[Customer](_.version))
c.name.set("Ada L.")
tracked.changes                 // {"id":"…","name":"Ada L.","version":0}: the identity, `always`, what differs
c.name.set("Ada")
tracked.isChanged               // false: written back is no change
c.tags.add("x")
tracked.changes                 // {"id":"…","tags":["x"],"version":0}: a collection whole
server.merge(tracked.changes, copyOnServer, view)
tracked.reset()                 // after the server's answer is merged: the new baseline
```

Nothing is registered, so nothing is disposed, and plain `var`s are tracked like holders. Only what input takes is
tracked: a computed holder or an `@JsonIgnore(input = false)` member is not. A list, set or map in which anything
differs is sent whole, an identified element as its identity and what differs in it; an object without an identity is
sent whole where it differs (12.3). A `Tracked` belongs to its model's thread. On a form of twenty lines a question
costs about 30 to 75 µs on Node.js, against a budget of 1 ms (B-J7).

A server takes every difference only where its view selects what the client tracked: a changed property outside it is
`not-accepted` there (9.2). A tracked model names both views for that comparison (1.1): `tracked.view`, the one given
or the mapper's default, and `tracked.always`, `View.none` where none was given; the server must select
`tracked.view ++ tracked.always`.

## 9. The access field

For a form that greys out what the caller may not change, a write option adds to every object the JSON names the
caller may write on it (13.3). It is off by default; input ignores it.

```scala
mapper.write(c, View[Customer](_.name, _.label), WriteOptions().withAccess(true))
// {"id":"…","name":"Ada","label":"Ada <>","$access":["name"]}
JsonMapper.builder.access(policy).accessField("_may")       // another name
```

It lists the written, non-identity properties that a document could change on an existing object and that the access
control lets the caller read and write.

## 10. Schemas

`schema[T](view, use)` gives JSON Schema for output, for creating or for updating (13.1); with `-validation` it carries
the constraints.

```scala
mapper.schema[Person](View.all[Person], SchemaFor.Create)
```

## 11. Inlined maps

`@JsonInline` on a `Map[String, …]` writes its entries as fields of the owner and reads the keys the class does not
bind into it (6.9). A class inlines at most one map that input takes: the keys of two could not be told apart, and the
binding fails. Change tracking names an emptied inlined map by its own name (`"extra":{}`), the one way a document can
empty it.

## 12. References and owner pointers (1.1)

A reference to another aggregate, such as the ORM's `Ref[T]`, is no object of the document: the builder names its
class through an adapter, `reference(adapter)`, which says what a reference carries (its identity, its target if it is
in memory) and how to build one (8.4). The conformance model's `Ref` and `RefAdapter` stand in for the ORM's here.

```scala
val refs = JsonMapper.builder.access(AccessControl.permitAll).reference(RefAdapter).resolver(resolver).build()

refs.write(ticket)                                       // {"id":"…","assignee":{"id":"…"},…}, loaded or not
refs.write(ticket, View[Ticket](_.assignee.get.get.name)) // a loaded assignee as {"id":"…","name":"Ada"}
refs.merge(Json.parse("""{"assignee":{"id":"…"}}"""), ticket) // asks the resolver; Existing(member) sets Ref.of(member)
```

A reference is written as `null` or `{"id": …}`; only where it is loaded and the view continues through its `get`
does the target appear, and never does `write` load it. On input the identity goes to the resolver in the same rounds
as every identity: `Existing` gives a reference, `New` is `reference-not-found` (a document does not create the
target), `Refused` is `reference-refused`; other keys beside the identity are `not-accepted`, since a document never
changes the target through a reference. An unchanged reference asks nothing. A resolver that lets a caller point at a
target without loading it answers `Existing` with a reference to that identity.

A bare identity in place of `{"id": …}`, a string or a number as the identity's form reads it, is read the same way,
so that a server takes the id strings an older client sends. The other way round, `identityJson` gives an object's
identity as a document writes it, for a path or query parameter that names an object (15.1), and `None` where there is
none to send (`null`, a class without an identity, an identity not yet assigned):

```scala
refs.merge(Json.parse("""{"assignee":"…"}"""), ticket)  // as {"assignee":{"id":"…"}}
refs.identityJson(ticket.assignee.get)                   // Some(Json.Str("…")): the target's, loaded or not
refs.identityJson(ada)                                   // the same form for the object itself
```

An owned child's member that points back at its owner, the ORM's `@Owner`, is marked by its annotation:
`ownerPointer[Owner]` (8.5). The mapper never reads it (a document that sets it is `read-only`) and writes it only
where a view names it, as the owner's identity:

```scala
val owners = JsonMapper.builder.access(AccessControl.permitAll).ownerPointer[OwnerMark].build()
owners.write(invoice)                                       // the lines without "invoice"
owners.write(invoice, View[Invoice](_.lines.each.invoice))  // each line with "invoice":{"id":"…"}
```

## 13. Common mistakes

* **A mapper without access control.** The builder refuses it. In a client, `AccessControl.permitAll`.
* **Annotations on private members.** They are not read; only public members are bound (6.10).
* **Reading with the wrong view.** A view restricts input as it restricts output: a key the view does not select is
  ignored and noted.
* **Comparing `changes` to `{}`.** The root's identity and `always` are in every difference; ask `isChanged`.
* **Expecting `$access` to be enforced.** It informs a form; the server's access control decides on input.
* **A value that may be absent in a plain holder.** A document's `null` for a `Property[String]` is the problem
  `null-not-allowed`; it clears a `Property[Option[String]]`. When porting a JPA entity, a column without
  `nullable = false` becomes `Property[Option[T]]`, which is also how the ORM maps it (F-J7-2).
* **A generic class among the subtypes.** At a position of a supertype (`Seq[DTO]`) a subtype with type parameters
  of its own (`Table[C]`) is no candidate: the position does not say what `C` is. The other subtypes are written and
  read there; a `Table` at that position is refused with the reason. Declare its own type where it is written
  (`Table[User]`, `Data[Table[User]]`) and it is written as any class (6.7).
