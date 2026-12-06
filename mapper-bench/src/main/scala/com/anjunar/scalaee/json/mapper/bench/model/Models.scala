package com.anjunar.scalaee.json.mapper.bench.model

import java.util.UUID

import com.anjunar.scalaee.property.*

// The reference document of B-J1 (docs/ARCHITECTURE.md 18.2), as in J0: a page of posts as the anjunar timeline sends
// it, in two shapes for the new mapper: constructor vars (the browser's models) and holders (the server's).

final class User(var id: UUID = new UUID(0L, 0L), var nickName: String = "", var firstName: String = "", var lastName: String = "", var email: String = "")
final case class Link(rel: String, href: String)
final class Post(
    var id: UUID = new UUID(0L, 0L),
    var author: User = User(),
    var text: String = "",
    var created: Long = 0L,
    var likes: Int = 0,
    var ratio: Double = 0.0,
    var tags: List[String] = Nil,
    var links: Vector[Link] = Vector.empty
)
final class Page(var items: Vector[Post] = Vector.empty, var total: Long = 0L)

final class HeldUser:
  val id        = Property(new UUID(0L, 0L))
  val nickName  = Property("")
  val firstName = Property("")
  val lastName  = Property("")
  val email     = Property("")
final class HeldPost:
  val id      = Property(new UUID(0L, 0L))
  val author  = Property(HeldUser())
  val text    = Property("")
  val created = Property(0L)
  val likes   = Property(0)
  val ratio   = Property(0.0)
  val tags    = ListProperty[String]()
  val links   = ListProperty[Link]()
final class HeldPage:
  val items = ListProperty[HeldPost]()
  val total = Property(0L)
