package com.anjunar.scalaee.json.mapper.policy.tests.model

import com.anjunar.scalaee.json.mapper.annotation.{JsonAlways, JsonId}
import com.anjunar.scalaee.property.{ListProperty, Property}

// The bridge's model (docs/ARCHITECTURE.md 11.6): the kinds of rules the application has, on a user who owns himself,
// a profile nested in him, posts owned by their author and comments nested in a post. Identities are strings given by
// the scenarios, so that every platform prints the same log.

/** Owned by himself. `nickName` and the profile's `motto` are managed (PP 8); `email` is the owner's; `password` may be
  * written and never read (Q-J18); `role` only an administrator writes.
  */
final class User:
  @JsonId val id = Property[String](null)
  val nickName   = Property("")
  val email      = Property("")
  val password   = Property("")
  val role       = Property("member")
  val profile    = Property[Profile](null)

/** Nested in a user, without an identity: it inherits his owner (PP 5.5). */
final class Profile:
  val motto = Property("")
  val city  = Property("")

/** Owned by its author, a reference to an existing user that a document names by identity (9.4). */
final class Post:
  @JsonId val id         = Property[String](null)
  @JsonAlways val version = Property(0L)
  val author             = Property[User](null)
  val title              = Property("")
  val comments           = ListProperty[Comment]()

/** Nested in a post: it inherits the post's owner. */
final class Comment:
  @JsonId val id = Property[String](null)
  val text       = Property("")

/** A class the policy has no section for (PP 5.7). */
final class Secret:
  @JsonId val id = Property[String](null)
  val code       = Property("")

/** The application's rule classes, one property each (PP 2.2, RQ11; after the policy's own `Rulebook` in
  * `scala-ee-property/policy-tests`), owned by `ownerId`: J5b's acceptance asks them through the mapper (21.2).
  */
final class Rulebook:
  val ownerId                  = Property[String](null)
  val defaultRule              = Property("")
  val defaultWritableRule      = Property("")
  val administratorRule        = Property("")
  val accountAdministratorRule = Property("")
  val administratorOnlyRule    = Property("")
  val administratorReadOnly    = Property("")
  val administratorSecretRule  = Property("")
  val administratorCreateRule  = Property("")
  val mailTemplateIdentityRule = Property("")
  val publicCreateRule         = Property("")
  val operatorAdministrator    = Property("")
  val operatorReadOnlyRule     = Property("")
  val operatorSecretRule       = Property("")
  val moduleOfferRule          = Property("")
  val moduleOfferIdentityRule  = Property("")
  val ownerRule                = Property("")
  val ownerOrAdministratorRule = Property("")
  val privateOwnerRule         = Property("")
  val grantReadRule            = Property("")

/** `MailTemplateStoredRule`, a rule that reads the object (PP 5.2): the subject is readable where the template is
  * stored, not a built-in default.
  */
final class MailTemplate:
  val builtIn = Property(false)
  val subject = Property("")
