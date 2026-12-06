package com.anjunar.scalaee.json.mapper.annotation

import scala.annotation.StaticAnnotation

import com.anjunar.scalaee.reflection.annotation.reflect

// The mapper's annotations (docs/ARCHITECTURE.md 6.9), J0's subset. @reflect: Reflection describes the annotation classes,
// so that a member's annotation is read as a typed instance (`member.annotation[JsonProperty]`), as Validation's
// constraints are.

/** The JSON name of a member; opts a `lazy val` or `def` in. */
@reflect final class JsonProperty(val name: String = "") extends StaticAnnotation

/** Excludes the member from output, from input, or from both. */
@reflect final class JsonIgnore(val output: Boolean = true, val input: Boolean = true) extends StaticAnnotation

/** The identity of the class (6.8); inherited by subclasses. */
@reflect final class JsonId() extends StaticAnnotation

/** No view filters the member (7.2, rule 6). */
@reflect final class JsonAlways() extends StaticAnnotation

/** The class's alias under the type key (6.7). */
@reflect final class JsonTypeName(val name: String) extends StaticAnnotation
