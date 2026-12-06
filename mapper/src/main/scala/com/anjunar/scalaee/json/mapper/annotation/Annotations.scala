package com.anjunar.scalaee.json.mapper.annotation

import scala.annotation.StaticAnnotation

import com.anjunar.scalaee.json.mapper.spi.JsonCodec
import com.anjunar.scalaee.reflection.annotation.reflect

// The mapper's annotations (docs/ARCHITECTURE.md 6.9). Scala annotations only; Reflection describes the annotation
// classes (@reflect), so that a member's annotation is read as a typed instance through the logical property, and so
// inherited along the override chain (Prop. 12.5). Each is also expressible on the builder (15.2).

/** The JSON name of a member (6.3); opts a `lazy val` or a parameterless `def` in (6.2). */
@reflect final class JsonProperty(val name: String = "") extends StaticAnnotation

/** Excludes the member from output, from input, or from both (6.2). */
@reflect final class JsonIgnore(val output: Boolean = true, val input: Boolean = true) extends StaticAnnotation

/** The identity of the class, inherited by subclasses (6.8). */
@reflect final class JsonId() extends StaticAnnotation

/** No view filters the member (7.2, rule 6). */
@reflect final class JsonAlways() extends StaticAnnotation

/** The member's JSON form is `codec`'s, usually an `object` (6.5). The value is a leaf: no view, access control or merge
  * below it.
  */
@reflect final class JsonWith(val codec: JsonCodec[?]) extends StaticAnnotation

/** The entries of a map with string keys are fields of the owner's object (6.9). */
@reflect final class JsonInline() extends StaticAnnotation

/** The class's alias under the type key (6.7). */
@reflect final class JsonTypeName(val name: String) extends StaticAnnotation
