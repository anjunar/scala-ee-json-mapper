package com.anjunar.scalaee.json.mapper.conformance.model

import java.util.UUID

import com.anjunar.scalaee.json.mapper.annotation.*
import com.anjunar.scalaee.json.mapper.spi.ReferenceAdapter
import com.anjunar.scalaee.property.*
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection}

// The models of 1.1's references and owner pointers (docs/ARCHITECTURE.md 8.4, 8.5; the ORM's XR-O4 and XR-O6). `Ref`
// stands in for the ORM's `Ref[T]` as its api module has it: an immutable value with three cases, never a proxy, whose
// case with the target at hand is unequal to the one with only its id. `OwnerMark` stands in for the ORM's `@Owner`,
// which Property 1.1's hook sets; here the scenarios set it by hand. The ORM can run the scenarios against its own
// types by the same adapter.

/** An aggregate's root, identified from construction, as the ORM's `Root`. */
abstract class Root:
  @JsonId val id = Property(Ids.next())

/** A reference to another aggregate's root: empty, an id, or an id with its target at hand. */
sealed trait Ref[T <: Root]:
  val id: Option[UUID]
  def isLoaded: Boolean
  def get: T

object Ref:
  final class Empty[T <: Root] extends Ref[T]:
    val id: Option[UUID]   = None
    def isLoaded: Boolean  = false
    def get: T             = throw IllegalStateException("an empty reference has no target")
    override def equals(other: Any): Boolean = other.isInstanceOf[Empty[?]]
    override def hashCode: Int    = 0
    override def toString: String = "Ref.empty"

  /** A target known by its id: unequal to a loaded reference with the same id, as in the ORM. */
  final class ById[T <: Root](key: UUID) extends Ref[T]:
    val id: Option[UUID]  = Some(key)
    def isLoaded: Boolean = false
    def get: T            = throw IllegalStateException(s"Ref($key) is not loaded")
    override def equals(other: Any): Boolean = other match
      case r: ById[?] => r.id == id
      case _          => false
    override def hashCode: Int    = key.hashCode * 31 + 1
    override def toString: String = s"Ref($key)"

  final class Loaded[T <: Root](target: T) extends Ref[T]:
    val id: Option[UUID]  = Some(target.id.get)
    def isLoaded: Boolean = true
    def get: T            = target
    override def equals(other: Any): Boolean = other match
      case r: Loaded[?] => r.id == id
      case _            => false
    override def hashCode: Int    = target.id.get.hashCode * 31 + 2
    override def toString: String = s"Ref.of(${target.id.get})"

  def empty[T <: Root]: Ref[T]            = new Empty[T]
  def apply[T <: Root](id: UUID): Ref[T]  = new ById[T](id)
  def of[T <: Root](target: T): Ref[T]    = new Loaded[T](target)

/** The adapter the ORM's JSON module would register for its `Ref` (XR-O4): the stand-in's, from its public API. */
object RefAdapter extends ReferenceAdapter[Ref[?]]:
  val referenceClass: ClassDescriptor[?]           = Reflection.of[Ref[Root]]
  def id(reference: Ref[?]): Option[Any]           = reference.id
  def loaded(reference: Ref[?]): Option[AnyRef]    = if reference.isLoaded then Some(reference.get) else None
  def empty: Ref[?]                                = Ref.empty[Root]
  def of(target: AnyRef): Ref[?]                   = Ref.of(target.asInstanceOf[Root])
  override def toString: String                    = "RefAdapter"

// Two aggregates a ticket refers to, one of them a hierarchy (6.7)
final class Member extends Root:
  val name    = Property("")
  val email   = Property("")
  val manager = Property[Ref[Member]](Ref.empty)

final class Label extends Root:
  val text = Property("")

sealed abstract class Party extends Root:
  val title = Property("")
final class Crew extends Party:
  val size = Property(0)
final class Solo extends Party:
  val handle = Property("")

/** An aggregate with references in every shape: scalar, in a list, a set, a map, optional, to a hierarchy, read-only. */
final class Ticket(val creator: Ref[Member] = Ref.empty) extends Root:
  val title    = Property("")
  val assignee = Property[Ref[Member]](Ref.empty)
  val labels   = ListProperty[Ref[Label]]()
  val watchers = SetProperty[Ref[Member]]()
  val reviewer = Property[Option[Ref[Member]]](None)
  val party    = Property[Ref[Party]](Ref.empty)
  val deputies = MapProperty[String, Ref[Member]]()

/** The ORM's `@Owner` (XR-O6): what the ORM's JSON module marks with `builder.ownerPointer[Owner]`. */
final class OwnerMark extends scala.annotation.StaticAnnotation

/** An aggregate whose owned lines point back at it. */
final class Invoice extends Root:
  val number = Property("")
  val lines  = ListProperty[InvoiceLine]()

final class InvoiceLine:
  @JsonId val id                  = Property(Ids.next())
  @OwnerMark val invoice          = Property[Option[Invoice]](None)
  val text                        = Property("")
  val quantity                    = Property(1)

/** Owner pointers the mapper refuses at startup (6.10, XR-O6). */
final class OwnerOfMany:
  @OwnerMark val invoices = ListProperty[Invoice]()

final class OwnerAsIdentity(@JsonId @OwnerMark var id: String = "")

final class OwnerWithoutIdentity:
  @OwnerMark val home = Property[Option[Address]](None)
