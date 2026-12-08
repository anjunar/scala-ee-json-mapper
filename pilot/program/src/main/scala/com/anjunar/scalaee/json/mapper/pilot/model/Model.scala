package com.anjunar.scalaee.json.mapper.pilot.model

import java.time.LocalDateTime
import java.util.UUID

import com.anjunar.scalaee.json.mapper.annotation.{JsonId, JsonIgnore}
import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.validation.constraints.*

// J7 (docs/j7/report.md): the application's feature "requests" (anjunar-stack 52314401, features/inquiry) on Scala EE
// Property, one class for each of its classes and one holder for each of their members, so that what differs in the
// documents is the mapper's and not the model's. What the ORM will change in these classes (the tenant as its key, no
// version below the root, ORM 3.1 rule 4) is left as the application has it. Hibernate's annotations go; the JSON
// annotations turn around (Q-J14): a member without `@JsonbProperty` was not bound, now it is `@JsonIgnore`. A column
// without `nullable = false` is a `Property[Option[T]]`, the ORM's rule for a nullable column (ORM 3.4, Q-O1), so that a
// document's `null` clears it as it did (F-J7-2).

/** `AbstractGlobalEntity`: identity, version and the two timestamps. `$links` (`LinksContainer`) is the REST glue's,
  * and its successor is the access field (13.3); the tenant is the ORM's key (ORM Q-O10), not a member.
  */
abstract class Stored:
  @JsonId val id = Property(UUID.randomUUID())
  val version    = Property(-1L)
  val created    = Property[LocalDateTime](null)
  val modified   = Property[LocalDateTime](null)

/** Where a request stands while the site's owner handles it (`InquiryStatus.java`). */
enum InquiryStatus:
  case NEW, ANSWERED, CLOSED

/** `Inquiry`: a request a visitor sent through a form. */
final class Inquiry extends Stored:
  @Size(max = 300)
  val formTitle = Property(Option.empty[String])
  /** The section content it was sent through; never part of a document. */
  @JsonIgnore val source = Property(Option.empty[UUID])
  @NotBlank @Size(min = 2, max = 120)
  val name = Property[String](null)
  @NotBlank @Email @Size(max = 254)
  val email = Property[String](null)
  /** Records the acknowledgement of the privacy notice; never part of a document. */
  @JsonIgnore @AssertTrue
  val privacyConsent = Property(false)
  @NotNull
  val status = Property(InquiryStatus.NEW)
  @Size(max = 2000)
  val note = Property(Option.empty[String])
  /** Owned, in order. The application's `InquiryAnswer.inquiry`, the other side of `mappedBy`, is gone (Q-J1 (b)).
    * No `@Valid`: the mapper validates every object it writes into (Q-J11).
    */
  @Size(max = 30)
  val answers = ListProperty[InquiryAnswer]()

/** `InquiryAnswer`: one answer as it was sent. */
final class InquiryAnswer extends Stored:
  val position = Property(0)
  @NotBlank @Size(max = 40)
  val key = Property[String](null)
  @NotBlank @Size(max = 300)
  val label = Property[String](null)
  @NotBlank @Size(max = 12)
  val kind = Property[String](null)
  @NotBlank @Size(max = 4000)
  val value = Property[String](null)

/** `InquirySubmission`: what a visitor sends, a class of `var`s as the application's DTOs are. */
final class InquirySubmission:
  var name: String                       = ""
  var email: String                      = ""
  var privacyConsent: Boolean            = false
  var answers: Vector[SubmissionAnswer]  = Vector.empty

/** `InquirySubmission.Answer`. */
final class SubmissionAnswer:
  var key: String   = ""
  var value: String = ""
