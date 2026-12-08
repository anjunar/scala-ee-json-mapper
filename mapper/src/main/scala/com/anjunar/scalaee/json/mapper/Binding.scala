package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel}
import com.anjunar.scalaee.reflection.ClassDescriptor

/** What the mapper derived for one class and applied type (docs/ARCHITECTURE.md 6.1): which logical properties are part
  * of documents, under which JSON names and in which forms, and which is the identity. Immutable, holds no application
  * object, cached per class and applied type; public as read-only metadata for schema export, the client's meta-model
  * and the application's glue.
  */
trait Binding[T]:
  def descriptor: ClassDescriptor[?]
  def model: PropertyModel[?]

  /** The bound properties in Reflection's order (8.3). */
  def properties: Seq[BoundProperty]

  /** The property that is the identity (6.8), if the class is identified. */
  def identity: Option[BoundProperty]

  /** The name under the type key (6.7): the class's simple name or its `@JsonTypeName`. */
  def typeName: String

  /** The property with the JSON name `name`. */
  def property(name: String): Option[BoundProperty]

  /** A header line, then one line per bound property with its form and flags, for logs and tests. */
  def describe: String

/** One bound logical property (6.2). */
trait BoundProperty:
  def logical: LogicalProperty[?]

  /** The JSON name (6.3). */
  def name: String
  def memberName: String

  /** Written by `write`. */
  def output: Boolean

  /** Taken from documents: on any object if `writable`, else only when the object is created (6.6). */
  def input: Boolean
  def writable: Boolean
  def isIdentity: Boolean

  /** No view filters it (`@JsonAlways`). */
  def always: Boolean

  /** A map whose entries are fields of the owner (`@JsonInline`). */
  def inline: Boolean

  /** The way back from an owned object to its owner (`JsonMapper.Builder.ownerPointer`, 8.5, Q-J1 (a′), XR-O6): never
    * read from a document, written only where a view names it, and then as the owner's identity. Since 1.1.
    */
  def ownerPointer: Boolean = false

  /** The JSON form, as text: `String`, `Option[Long]`, `List[Tag]`, `enum Role`, a codec. */
  def form: String

/** The JSON name of a bound member (6.3), as a mapper's bindings give it; the member's own name for one that is not
  * bound or a class that cannot be bound. What Validation's `PropertyNameProvider` answers with, so that violation paths
  * name what the client sent (10.4).
  */
trait MemberNames:
  def name(owner: ClassDescriptor[?], member: String): String
