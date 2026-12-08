package com.anjunar.scalaee.json.mapper.spi

import com.anjunar.scalaee.property.resolution.LogicalProperty
import com.anjunar.scalaee.reflection.ClassDescriptor
import com.anjunar.scalaee.reflection.annotation.reflect

/** What an identity in a document refers to (docs/ARCHITECTURE.md 9.4, ADR-J05): the successor of the old mapper's
  * `EntityLoader` and the application's authorisation boundary. Every object of an identified class that carries its
  * identity in a document is put to it, also one the target already holds; the root of a call is not.
  *
  * Described by Reflection (`@reflect`), so that a producer can make one request-scoped behind a client proxy (16.3,
  * A-J9).
  */
@reflect trait EntityResolver:
  /** One answer per request, in the same order. Called once per round of phase 1: identities below an answer are the
    * next round's. Exceptions propagate unchanged; an answer that breaks the contract (another class, another identity,
    * a missing answer) is an `IllegalStateException`.
    */
  def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution]

/** One identity in a document (9.4).
  *
  * @param declared the class the position declares
  * @param actual   the class the document asks for: the declared one, the one its type key names, or the held object's
  * @param id       decoded by the identity's form (6.8); never `null` or `""`, which mean "no identity yet"
  * @param held     the object the target holds under this identity at this position, if any
  *                 (`None` at a reference, 8.4: a reference to the identity held asks for nothing)
  * @param owner    the object whose property this is; `None` while the owner is being created and at the root
  * @param property the property; `None` for an element of a collection that is itself the document's root
  * @param path     the position in the document
  */
final class ReferenceRequest(
    val declared: ClassDescriptor[?],
    val actual: ClassDescriptor[?],
    val id: Any,
    val held: Option[AnyRef],
    val owner: Option[AnyRef],
    val property: Option[LogicalProperty[?]],
    val path: Vector[Any]
):
  override def toString: String =
    s"ReferenceRequest(${actual.name} $id at ${if path.isEmpty then "/" else path.mkString("/", "/", "")}${if held.isDefined then ", held" else ""})"

/** The resolver's answer to one request (9.4). */
enum Resolution:
  /** Use this object: an instance of the requested class with the requested identity. It is merged into where view and
    * access control allow. At a reference (8.4, since 1.1) it is not merged into: the position takes a reference to it
    * (`ReferenceAdapter.of`); a resolver that accepts the identity without loading the object answers with a reference
    * to that identity instead, which the position takes as it is.
    */
  case Existing(value: AnyRef)

  /** Create it, with this identity if the access control lets the caller write it on a new object (6.8, rule 3). At
    * a reference the problem `reference-not-found`: a document does not create the target of a reference (8.4).
    */
  case New

  /** The problem `reference-refused` at the object's path. The reason goes into the problem's parameters; the message
    * does not say whether the object exists.
    */
  case Refused(reason: String)

object EntityResolver:
  /** `Existing(held)` if the target holds it, else `New`; nothing is loaded. The default, for the browser and for
    * services that map DTOs only.
    */
  val contained: EntityResolver = new EntityResolver:
    def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] =
      requests.map(r => r.held.fold(Resolution.New)(Resolution.Existing(_)))
    override def toString: String = "EntityResolver.contained"

  /** `Existing(held)` if the target holds it, else `Refused`: a document can neither create nor load. */
  val none: EntityResolver = new EntityResolver:
    def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] =
      requests.map(r => r.held.fold(Resolution.Refused("not held by the target"))(Resolution.Existing(_)))
    override def toString: String = "EntityResolver.none"
