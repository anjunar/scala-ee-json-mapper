package com.anjunar.scalaee.json.mapper.spi

import scala.concurrent.Future

import com.anjunar.scalaee.json.mapper.Reach
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel}
import com.anjunar.scalaee.reflection.annotation.reflect

/** Whether the current caller may read or write a property of an object (docs/ARCHITECTURE.md 11.1). The mapper
  * evaluates no rule; an access control is bound to a caller by whoever supplies it.
  *
  * Described by Reflection (`@reflect`), so that a producer can make one request-scoped behind a client proxy (16.3,
  * A-J9).
  */
@reflect trait AccessControl:
  /** The access to the root object of one call. */
  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess

  /** A turn after each round of the resolver (11.6, point 2): the objects the round's answers name as existing, in the
    * order of the requests, before any of them is asked about. An access control that loads facts per call, such as
    * the Property Policy's bridge, loads those of these objects here, in one batch; the others do nothing.
    */
  def found(objects: Seq[Found]): Unit = ()

  /** A turn before the first decision of a call (11.6, point 9; since 1.1, Property's XR-PP-C2): its root object, what it
    * reaches from there under its view (`JsonMapper.reach`), and its kind. The mapper calls it once per `write`, per
    * merge (`prepare`, `merge`, a patch's `prepare`) and per creation (`prepareNew`, `read`), never for
    * `AccessControl.permitAll`, and not for `track`'s snapshots. The root is the value written (an object, or a
    * collection of them), the merge's target, or `null` for a creation without a target. An access control that loads
    * facts per call, such as the Property Policy's bridge, loads them here, so that no glue has to; the others do
    * nothing. What it throws leaves the call unwrapped.
    */
  def prepare(root: Any, reach: Reach, call: CallKind): Unit = ()

  /** As `prepare`, with loaders that answer through a `Future` (Node.js): the glue around the mapper awaits it, through
    * `JsonMapper.prepareAsync`, before the call, whose own `prepare` then finds nothing left to load. A failure is the
    * loader's or the access control's own exception, unwrapped. The default is a completed future.
    */
  def prepareAsync(root: Any, reach: Reach, call: CallKind): Future[Unit] = Future.unit

  /** Whether `prepareAsync` may do anything, so that the glue knows whether to await it at all: `false` by default. A
    * `def`, so that the client proxy of a request-scoped access control asks the request's.
    */
  def preparesAsync: Boolean = false

/** The answers for one object (11.1): asked once per property that binding and view let through. */
trait ObjectAccess:
  def mayRead(property: LogicalProperty[?]): Boolean
  def mayWrite(property: LogicalProperty[?]): Boolean

  /** The access to an object reached through `property` of this one: a nested object, an element, a map's value. For a
    * new object `value` is `null`: it is asked before the constructor runs.
    */
  def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess

/** The kind of a mapper call, as `AccessControl.prepare` is told it (11.6, point 9). Since 1.1. */
enum CallKind:
  /** `write`: the root and what the view reaches are read. */
  case Write

  /** A merge into an existing root (`prepare`, `merge`, a patch's `prepare`): what the view reaches may be written. */
  case Merge

  /** A creation: `prepareNew` and `read`, without a root, or a merge into a target declared new
    * (`MergeOptions.newTarget`), with it.
    */
  case Create

/** The one fact about an object only the mapper has (11.1). */
enum ObjectState:
  /** It existed before this call. */
  case Existing

  /** Created in this call, or declared new by the caller. */
  case New

object AccessControl:
  /** Every read and every write; one shared object, no allocation. */
  val permitAll: AccessControl = new AccessControl:
    def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = PermitAll
    override def toString: String = "AccessControl.permitAll"

  private object PermitAll extends ObjectAccess:
    def mayRead(property: LogicalProperty[?]): Boolean  = true
    def mayWrite(property: LogicalProperty[?]): Boolean = true
    def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess = this
