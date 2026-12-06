package com.anjunar.scalaee.json.mapper.spi

import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel}
import com.anjunar.scalaee.reflection.ClassDescriptor

// The SPIs of docs/ARCHITECTURE.md 11.1 and 9.4, as drafted there.

/** Whether the caller may read or write a property of an object (11.1). The mapper evaluates no rule. */
trait AccessControl:
  /** The access to the root object of one call. */
  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess

trait ObjectAccess:
  def mayRead(property: LogicalProperty[?]): Boolean
  def mayWrite(property: LogicalProperty[?]): Boolean
  /** The access to an object reached through `property` of this one. J0: `value` is `null` for an object that phase 1
    * is about to create, because it does not exist before its constructor has run (finding F-J6 of docs/j0/report.md).
    */
  def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess

enum ObjectState:
  case Existing, New

object AccessControl:
  /** Every read and every write; one shared object, no allocation. */
  val permitAll: AccessControl = new AccessControl:
    def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = PermitAll

  private object PermitAll extends ObjectAccess:
    def mayRead(property: LogicalProperty[?]): Boolean  = true
    def mayWrite(property: LogicalProperty[?]): Boolean = true
    def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess = this

/** What an identity in a document refers to (9.4). One call per round of phase 1, one answer per request. */
trait EntityResolver:
  def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution]

final class ReferenceRequest(
    val declared: ClassDescriptor[?],
    val actual: ClassDescriptor[?],
    val id: Any,
    val held: Option[AnyRef],
    val owner: Option[AnyRef],
    val property: LogicalProperty[?],
    val path: Vector[Any]
):
  override def toString: String =
    s"ReferenceRequest(${actual.name} $id at ${path.mkString("/")}${if held.isDefined then ", held" else ""})"

enum Resolution:
  case Existing(value: AnyRef)
  case New
  case Refused(reason: String)

object EntityResolver:
  /** `Existing(held)` if the target holds it, else `New`; nothing is loaded. */
  val contained: EntityResolver = (requests: Seq[ReferenceRequest]) =>
    requests.map(r => r.held.fold(Resolution.New)(Resolution.Existing(_)))

  /** `Existing(held)` if the target holds it, else `Refused`. */
  val none: EntityResolver = (requests: Seq[ReferenceRequest]) =>
    requests.map(r => r.held.fold(Resolution.Refused("unknown reference"))(Resolution.Existing(_)))
