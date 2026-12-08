package com.anjunar.scalaee.json.mapper.spi

import com.anjunar.scalaee.reflection.{ClassDescriptor, Type}

/** A reference type of an integration (docs/ARCHITECTURE.md 8.4, 16.4; the ORM's XR-O4): a value that names another
  * object by its identity and holds the object only if it is at hand, such as the ORM's `Ref[T]`. A position whose type
  * is [[referenceClass]] applied to a target type is a reference to that target; registered with
  * `JsonMapper.Builder.reference`. Since 1.1.
  *
  * A reference is neither a nested object the mapper merges into nor a leaf a codec decodes: a codec's value would pass
  * neither the resolver nor the access control, so that a client could point a reference at any object. The mapper
  * writes a reference as `null`, as its target's identity (`{"id": …}`) or, where it is loaded and a view continues
  * through it, as its target; it reads one through the resolver's rounds and never merges into the target (8.4, 9.4).
  * The adapter never loads: the mapper asks it for what the reference holds and builds references from what the
  * resolver answers.
  *
  * @tparam R the reference type, `Ref[?]`
  */
trait ReferenceAdapter[R]:
  /** The class of the references: a position of this class applied to a type, `Ref[Customer]`, is a reference. */
  def referenceClass: ClassDescriptor[?]

  /** The type a reference of the applied type `reference` points at: by default its only type argument
    * (`Ref[Customer]` gives `Customer`). It must be a described class with an identity (6.8).
    */
  def target(reference: Type): Type = reference match
    case Type.Applied(_, Seq(Type.Wildcard(_, upper))) => upper
    case Type.Applied(_, Seq(t))                      => t
    case other                                        => throw IllegalArgumentException(s"${other.show} names no target; override target (8.4)")

  /** The member of [[referenceClass]] through which a view path continues to the target (`_.customer.get.get.name`, the
    * holder's `get` then the reference's): a view that names it below a reference expands a loaded target (8.4).
    */
  def targetMember: String = "get"

  /** The target's identity, `None` for an empty reference. */
  def id(reference: R): Option[Any]

  /** The target if the reference holds it in memory; never loads it. */
  def loaded(reference: R): Option[AnyRef]

  /** The empty reference: what `null` in a document gives. */
  def empty: R

  /** A reference to `target`, an object the resolver answered with (`Resolution.Existing`). */
  def of(target: AnyRef): R
