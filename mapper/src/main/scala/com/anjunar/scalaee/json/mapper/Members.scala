package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.reflection.TypeToken

/** What the mapper's member annotations `@JsonProperty` and `@JsonIgnore` say, said on the builder for a class one cannot
  * or does not want to annotate (docs/ARCHITECTURE.md 6.9, 15.2):
  * `builder.bind[RestLink](_.name(_.href, "url").ignore(_.internal))`. A value: each call gives a new one.
  *
  * A selector names a member of `E` itself, `_.href`, never a path through it. The rules hold for `E` and every subclass,
  * as `identity` does. Where both say something, the builder's name wins over `@JsonProperty`, a subclass's rule over
  * one of its base class, and of two for one class the later; exclusions add up, the annotation's and the builder's.
  * Since 1.1.
  */
final class Members[E] private[mapper] (val root: TypeToken[E], private[mapper] val rules: Vector[Members.Rule]):

  /** The JSON name of `member`, as `@JsonProperty(json)` gives it: it also opts a `lazy val` or a `def` in, and binds the
    * member under `BindingMode.Annotated`.
    */
  inline def name(inline member: E => Any, json: String): Members[E] =
    nameOf(PropertyPath.all[E](member)(using root).head, json)

  /** Excludes each member from output and input, as `@JsonIgnore` does. */
  inline def ignore(inline members: (E => Any)*): Members[E] =
    ignoreOf(PropertyPath.all[E](members*)(using root), output = true, input = true)

  /** Excludes each member from input only, as `@JsonIgnore(output = false)` does: written, never read. */
  inline def ignoreOnInput(inline members: (E => Any)*): Members[E] =
    ignoreOf(PropertyPath.all[E](members*)(using root), output = false, input = true)

  /** Excludes each member from output only, as `@JsonIgnore(input = false)` does: read, never written. */
  inline def ignoreOnOutput(inline members: (E => Any)*): Members[E] =
    ignoreOf(PropertyPath.all[E](members*)(using root), output = true, input = false)

  /** `name` from a path built elsewhere: one member step from `E`. */
  def nameOf(member: PropertyPath[E, ?], json: String): Members[E] =
    if json.isEmpty then throw IllegalArgumentException(s"the JSON name of ${member.render} is empty (6.3)")
    new Members(root, rules :+ new Members.Rule(Members.memberOf(member), json, false, false))

  /** `ignore`, `ignoreOnInput` or `ignoreOnOutput` from paths built elsewhere: each one member step from `E`. */
  def ignoreOf(members: Seq[PropertyPath[E, ?]], output: Boolean, input: Boolean): Members[E] =
    new Members(root, rules ++ members.map(m => new Members.Rule(Members.memberOf(m), null, output, input)))

  override def toString: String = rules.mkString(s"Members[${root.tpe.show}](", ", ", ")")

object Members:
  /** One rule for one member: its JSON name, or what it is excluded from. */
  private[mapper] final class Rule(val member: String, val name: String | Null, val ignoreOutput: Boolean, val ignoreInput: Boolean):
    override def toString: String =
      if name != null then s"$member as \"$name\""
      else if ignoreOutput && ignoreInput then s"ignore $member"
      else if ignoreInput then s"ignore $member on input"
      else s"ignore $member on output"

  private def memberOf(path: PropertyPath[?, ?]): String = path.steps.toList match
    case List(PathStep.Member(n)) => n
    case _ => throw IllegalArgumentException(s"the builder names a member of the class itself, not ${path.render} (6.9)")
