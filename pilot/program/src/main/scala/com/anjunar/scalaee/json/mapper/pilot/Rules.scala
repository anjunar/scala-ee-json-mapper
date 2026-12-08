package com.anjunar.scalaee.json.mapper.pilot

import com.anjunar.scalaee.json.mapper.View
import com.anjunar.scalaee.json.mapper.pilot.model.*
import com.anjunar.scalaee.property.path.each
import com.anjunar.scalaee.property.policy.*
import com.anjunar.scalaee.property.resolution.PropertyResolver

/** Who calls: the visitor who sends a request, or the site's administrator who handles it. */
final case class Visitor(name: String, user: Option[String], admin: Boolean)

/** The application's `CurrentIdentity` as the policy's vocabulary (PP 5.1). */
object Access extends PolicyDsl[Visitor, String]:
  def principal(caller: Visitor): Option[String] = caller.user
  /** `AdministratorOnlyRule.administrator`: authenticated and in the role. */
  val administrator = caller("administrator")(c => c.user.isDefined && c.admin)

/** The feature's schema classes (`Inquiry.Schema`, `InquiryAnswer.Schema`, `AbstractEntitySchema`) as grants (PP 2.2).
  * `AdministratorReadOnlyRule`: read by an administrator, written by nobody. `AdministratorRule`: read by everybody,
  * written by an administrator. A property without a rule (`DefaultRule`): read by everybody, written by nobody.
  * `InquirySubmission` has no schema class: the old mapper read and wrote every bound member of it.
  */
object Rules:
  import Access.*

  val inquiries: TypeRules[Visitor, String] = rules[Inquiry] { i =>
    readable(i.id); readable(i.version); readable(i.created); readable(i.modified)
    readable(i.formTitle, administrator)
    readable(i.name, administrator)
    readable(i.email, administrator)
    readable(i.answers, administrator)
    readable(i.status); writable(i.status, administrator)
    readable(i.note); writable(i.note, administrator)
    // The policy is closed (PP Q-PP2) and decides every property of the class, also those the mapper does not bind
    // (F-J7-1): the schema class had no rule for them because json-mapper 1.2.0 never saw them.
    hidden(i.source); hidden(i.privacyConsent)
  }

  val answers: TypeRules[Visitor, String] = rules[InquiryAnswer] { a =>
    readable(a.id); readable(a.version); readable(a.created); readable(a.modified)
    readable(a.position, administrator)
    readable(a.key, administrator)
    readable(a.label, administrator)
    readable(a.kind, administrator)
    readable(a.value, administrator)
  }

  val submissions: TypeRules[Visitor, String] = rules[InquirySubmission] { s =>
    readable(s.name); writable(s.name)
    readable(s.email); writable(s.email)
    readable(s.privacyConsent); writable(s.privacyConsent)
    readable(s.answers); writable(s.answers)
  }

  val submissionAnswers: TypeRules[Visitor, String] = rules[SubmissionAnswer] { a =>
    readable(a.key); writable(a.key)
    readable(a.value); writable(a.value)
  }

  def build(resolver: PropertyResolver): Policy[Visitor, String] =
    Policy.build(resolver, Access)(inquiries, answers, submissions, submissionAnswers)

/** The successors of the named entity graph and of a REST method without one (Q-J2): views of the mapper. */
object Views:
  /** `Inquiry.full`: what `read` and `update` write and accept. The identities are written without being named. */
  val full: View[Inquiry] = View[Inquiry](
    _.version, _.created, _.formTitle, _.name, _.email, _.status, _.note,
    _.answers.each.position, _.answers.each.key, _.answers.each.label, _.answers.each.kind, _.answers.each.value
  )

  /** `list`, which names no graph: everything bound. */
  val list: View[Inquiry] = View.all[Inquiry]
