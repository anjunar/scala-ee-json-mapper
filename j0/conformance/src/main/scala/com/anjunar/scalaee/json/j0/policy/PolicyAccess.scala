package com.anjunar.scalaee.json.j0.policy

import com.anjunar.scalaee.json.mapper.spi.{AccessControl, ObjectAccess, ObjectState}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel}

/** The bridge of 11.3 (`scala-ee-json-mapper-policy`), against the pilot: an `AccessControl` for one caller. The owner
  * is found once per object and handed down the walk; the mapper never sees it (11.1, reasons 1 and 2).
  */
final class PolicyAccess(policy: Policy, who: Identity) extends AccessControl:
  var objects = 0 // ObjectAccess instances made, for the log (B-J3)

  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess =
    access(model, if target == null then None else policy.ownerOf(model.asInstanceOf[PropertyModel[Any]], target, None))

  private def access(model: PropertyModel[?], owner: Option[Long]): ObjectAccess =
    objects += 1
    new Access(model, owner)

  private final class Access(model: PropertyModel[?], owner: Option[Long]) extends ObjectAccess:
    def mayRead(p: LogicalProperty[?]): Boolean  = policy.mayRead(who, model, p.name, owner)
    def mayWrite(p: LogicalProperty[?]): Boolean = policy.mayWrite(who, model, p.name, owner)
    def nested(p: LogicalProperty[?], value: AnyRef | Null, child: PropertyModel[?], state: ObjectState): ObjectAccess =
      // A new object does not exist yet (value null): it belongs to the owner of the object that holds it.
      access(child, if value == null then owner else policy.ownerOf(child.asInstanceOf[PropertyModel[Any]], value, owner))
