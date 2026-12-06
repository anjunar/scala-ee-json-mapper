package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.internal.BoundPropertyImpl
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.Type

/** One planned write (docs/ARCHITECTURE.md 9.7): per object and logical property, the value phase 1 saw and the value
  * planned. A list, set or map is planned as its whole new content, written with one `setAll`. After `apply()` the same
  * value describes the write that was made: `before` the old value, `after` the new one.
  *
  * A property the caller may write and not read, such as a password, is planned without a comparison with its value
  * (11.6, point 1; Q-J18): `undisclosed` is true, and `before` is [[PlannedChange.Undisclosed]] instead of the value.
  */
final class PlannedChange private[mapper] (
    val owner: AnyRef,
    val ownerPath: Vector[Any],
    private[mapper] val impl: BoundPropertyImpl,
    private[mapper] val seen: Any,
    val after: Any,
    show: Any => String,
    val undisclosed: Boolean
):
  def property: BoundProperty = impl

  /** The value phase 1 saw; [[PlannedChange.Undisclosed]] for a property the caller may not read. */
  def before: Any = if undisclosed then PlannedChange.Undisclosed else seen

  /** The property's position in the document. */
  def path: Vector[Any] = ownerPath :+ impl.name

  def pathText: String = path.mkString("/", "/", "")

  /** One line for logs: the path, the kind of write, the values. */
  override def toString: String = s"$pathText ${impl.logical.kindName}: ${show(before)} -> ${show(after)}"

object PlannedChange:
  /** The `before` of a write the caller may not read (11.6, point 1). */
  object Undisclosed:
    override def toString: String = "(undisclosed)"

/** What `apply()` wrote (9.7). */
final class Applied[T] private[mapper] (val target: T, val changes: Vector[PlannedChange]):
  override def toString: String = s"Applied(${changes.size} changes)"

/** Phase 1's result as a value (9.7): the problems, the notes, the planned writes and the objects phase 1 created.
  * `apply()` is phase 2: the stale check, then one `Property.batch` with the planned writes. A prepared change belongs to
  * the thread that prepared it and to one unit of work.
  */
final class PreparedChange[T] private[mapper] (
    /** The root: the target of `prepare`, the created object of `prepareNew` (`null` there if there are problems). */
    val target: T,
    val problems: Problems,
    val notes: Vector[Note],
    val changes: Vector[PlannedChange],
    /** The objects phase 1 created and a planned write places, in the order they were created (9.3). */
    val created: Vector[AnyRef],
    /** How many rounds phase 1 asked the resolver, and how many identities in all (9.4, A-J8). */
    val rounds: Int,
    val requests: Int
):
  private var applied = false

  def ok: Boolean = problems.isEmpty

  /** The document asks for nothing the target does not already hold. */
  def isEmpty: Boolean = changes.isEmpty

  /** This change, or a `JsonMappingException` with its problems. */
  def orThrow(): PreparedChange[T] =
    if problems.nonEmpty then throw JsonMappingException(problems)
    this

  /** Phase 2 (9.1): only without problems, at most once. Checks every planned property first: still the value phase 1
    * saw, and not bound now, else a `StaleChangeException` and nothing is written. Then the writes, in the plan's order,
    * inside one `Property.batch`, so that every listener runs once, after the whole graph is written. A listener's
    * exception surfaces when the batch ends, after every write was made.
    */
  def apply(): Applied[T] =
    orThrow()
    if applied then throw IllegalStateException("a prepared change is applied at most once (9.7)")
    applied = true
    var i = 0
    while i < changes.size do
      val c = changes(i)
      if c.impl.isBound(c.owner) then throw StaleChangeException(s"${c.pathText} is bound now")
      val now = c.impl.current(c.owner)
      if !c.impl.same(now, c.seen) then throw StaleChangeException(s"${c.pathText} changed since phase 1")
      i += 1
    Property.batch {
      var j = 0
      while j < changes.size do
        val c = changes(j)
        c.impl.write(c.owner, c.after)
        j += 1
    }
    new Applied(target, changes)

  override def toString: String =
    s"PreparedChange(${problems.all.size} problems, ${notes.size} notes, ${changes.size} changes, ${created.size} created)"

/** A typed partial document (9.8): a document checked against the binding of `T` without a target and without the
  * resolver. Its JSON form is its document; its schema is `schema[T](view, SchemaFor.Update)`.
  */
final class Patch[T] private[mapper] (val json: Json, val view: View[T], private[mapper] val tpe: Type):
  def toJson: Json              = json
  override def toString: String = s"Patch(${json.render})"
