package com.anjunar.scalaee.json.mapper.policy.tests

import com.anjunar.scalaee.json.mapper.policy.tests.model.*
import com.anjunar.scalaee.property.policy.*
import com.anjunar.scalaee.property.resolution.PropertyResolver

/** Who calls: a user, or nobody, whether he is an administrator, and whether of the operator's own site. */
final case class Caller(name: String, user: Option[String], admin: Boolean = false, operator: Boolean = false)

/** The program's vocabulary (PP 5.1): the principal is the user's id. */
object Access extends PolicyDsl[Caller, String]:
  def principal(caller: Caller): Option[String] = caller.user
  val administrator                              = caller("administrator")(_.admin)
  val operator                                   = caller("operator")(c => c.admin && c.operator)
  val stored                                     = test[MailTemplate]("stored")((_, t) => !t.builtIn.get)

/** The managed settings (PP 8.1): the nick name public until its owner decides, the motto not. */
object Settings:
  val nickName = Managed("nickName", public = true)
  val motto    = Managed("motto")

/** The program's policy: every property of every class of the model but `Secret` has a rule. */
object Rules:
  import Access.*

  val users: TypeRules[Caller, String] = rules[User] { u =>
    ownedBy(u.id)
    readable(u.id); writable(u.id, whileNew)
    readable(u.nickName, managed(Settings.nickName)); writable(u.nickName, owner || whileNew)
    readable(u.email, owner || administrator); writable(u.email, owner || whileNew)
    writable(u.password, owner || whileNew)
    readable(u.role); writable(u.role, administrator)
    readable(u.profile); writable(u.profile, owner || whileNew)
  }

  val profiles: TypeRules[Caller, String] = rules[Profile] { p =>
    readable(p.motto, managed(Settings.motto)); writable(p.motto, owner || whileNew)
    readable(p.city, owner); writable(p.city, owner || whileNew)
  }

  val posts: TypeRules[Caller, String] = rules[Post] { p =>
    ownedBy(p.author.get.id)
    readable(p.id); writable(p.id, whileNew)
    readable(p.version)
    readable(p.author); writable(p.author, whileNew)
    readable(p.title); writable(p.title, owner || whileNew)
    readable(p.comments); writable(p.comments, owner || whileNew)
  }

  val comments: TypeRules[Caller, String] = rules[Comment] { c =>
    readable(c.id); writable(c.id, whileNew)
    readable(c.text); writable(c.text, owner || administrator || whileNew)
  }

  /** The application's rule classes as grants (PP 2.2, RQ11), as the policy's own program writes them. */
  val rulebooks: TypeRules[Caller, String] = rules[Rulebook] { r =>
    val own = whileNew || owner
    ownedBy(r.ownerId)
    readable(r.ownerId, administrator)
    readable(r.defaultRule)                                                          // DefaultRule
    readable(r.defaultWritableRule); writable(r.defaultWritableRule)                 // DefaultWritableRule
    readable(r.administratorRule); writable(r.administratorRule, administrator)      // AdministratorRule
    readable(r.accountAdministratorRule)                                             // AccountAdministratorRule
    writable(r.accountAdministratorRule, administrator)
    readable(r.administratorOnlyRule, administrator)                                 // AdministratorOnlyRule
    writable(r.administratorOnlyRule, administrator)
    readable(r.administratorReadOnly, administrator)                                 // AdministratorReadOnlyRule
    writable(r.administratorSecretRule, administrator)                               // AdministratorSecretRule
    readable(r.administratorCreateRule)                                              // AdministratorCreateRule
    writable(r.administratorCreateRule, whileNew && administrator)
    readable(r.mailTemplateIdentityRule)                                             // MailTemplateIdentityRule
    writable(r.mailTemplateIdentityRule, whileNew && administrator)
    readable(r.publicCreateRule); writable(r.publicCreateRule, whileNew || administrator) // PublicCreateRule
    readable(r.operatorAdministrator); writable(r.operatorAdministrator, operator)    // OperatorAdministratorRule
    readable(r.operatorReadOnlyRule, operator)                                       // OperatorReadOnlyRule
    writable(r.operatorSecretRule, operator)                                         // OperatorSecretRule
    readable(r.moduleOfferRule, administrator); writable(r.moduleOfferRule, operator) // ModuleOfferRule
    readable(r.moduleOfferIdentityRule, administrator)                               // ModuleOfferIdentityRule
    writable(r.moduleOfferIdentityRule, whileNew && operator)
    readable(r.ownerRule); writable(r.ownerRule, own)                                // OwnerRule
    readable(r.ownerOrAdministratorRule)                                             // OwnerOrAdministratorRule
    writable(r.ownerOrAdministratorRule, own || administrator)
    readable(r.privateOwnerRule, owner)                                              // PrivateOwnerRule
    readable(r.grantReadRule, administrator || owner)                                // GrantReadRule
  }

  /** `MailTemplateStoredRule`. */
  val templates: TypeRules[Caller, String] = rules[MailTemplate] { t =>
    readable(t.builtIn, administrator)
    readable(t.subject, stored); writable(t.subject, administrator)
  }

  def build(resolver: PropertyResolver): Policy[Caller, String] =
    Policy.build(resolver, Access)(users, profiles, posts, comments, rulebooks, templates)
