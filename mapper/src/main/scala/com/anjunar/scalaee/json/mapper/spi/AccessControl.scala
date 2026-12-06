package com.anjunar.scalaee.json.mapper.spi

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

/** The answers for one object (11.1): asked once per property that binding and view let through. */
trait ObjectAccess:
  def mayRead(property: LogicalProperty[?]): Boolean
  def mayWrite(property: LogicalProperty[?]): Boolean

  /** The access to an object reached through `property` of this one: a nested object, an element, a map's value. For a
    * new object `value` is `null`: it is asked before the constructor runs.
    */
  def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess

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
