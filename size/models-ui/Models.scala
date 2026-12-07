package com.anjunar.scalaee.json.size.ui.model

import java.util.UUID

import scala.scalajs.js

import ui.core.state.{ListProperty, Property}

// The ten model classes of size/models-ee on scalajs-ui's Property and ListProperty (B-J4), for scalajs-ui-json 1.1.7:
// the same fields and defaults. The holders are constructor parameters, the shape scalajs-ui-json's README shows; a
// ListProperty starts from a js.Array. What scalajs-ui-json maps no other way: User.visibility is a String (no enum),
// Address is a class of vars (a case class is written with productArity and the like, and not read: "not
// writeable"), and Post's lists are Lists (a Vector fails at run time: "Cannot resolve runtime descriptor"). Keep both
// in step.

enum Visibility:
  case Public, Friends, Private

final class Address(var street: String = "", var city: String = "", var zip: String = "")

final class User(
    var id: UUID = new UUID(0L, 1L),
    var nickName: String = "",
    var firstName: String = "",
    var lastName: String = "",
    var email: String = "",
    var birthday: Option[String] = None,
    var address: Address = Address(),
    var visibility: String = Visibility.Public.toString // scalajs-ui-json maps no enum: its case name, as its error asks
)

final class Tag(var name: String = "", var color: String = "#000000")

final class Media(
    var id: UUID = new UUID(0L, 2L),
    var name: String = "",
    var contentType: String = "image/png",
    var width: Int = 1,
    var height: Int = 1
)

final class Comment(var id: UUID = new UUID(0L, 3L), var author: Option[User] = None, var text: String = "", var created: Long = 0L)

final class Post(
    var id: UUID = new UUID(0L, 4L),
    var author: Option[User] = None,
    var text: String = "",
    var created: Long = 0L,
    var tags: List[Tag] = Nil,
    var likes: Int = 0,
    var media: Option[Media] = None,
    var comments: List[Comment] = Nil
)

final class Category(var id: UUID = new UUID(0L, 5L), var name: String = "", var description: String = "")

final class Message(var id: UUID = new UUID(0L, 6L), var from: Option[User] = None, var to: Option[User] = None, var text: String = "", var read: Boolean = false)

final class Settings(
    val language: Property[String] = Property("de"),
    val notifications: Property[Boolean] = Property(true),
    val pageSize: Property[Int] = Property(20)
)

final class Group(
    val id: Property[UUID] = Property(new UUID(0L, 7L)),
    val name: Property[String] = Property(""),
    val members: ListProperty[User] = ListProperty[User](),
    val description: Property[String] = Property("")
)

object Models:
  def user(): User = User(nickName = "ada", firstName = "Ada", lastName = "Lovelace", email = "ada@example.org", address = Address("Main St 1", "Berlin", "10115"))
  def post(): Post =
    val u = user()
    Post(
      author = Some(u),
      text = "Hello",
      created = 1700000000000L,
      tags = List(Tag("scala"), Tag("json", "#ff0000")),
      likes = 3,
      media = Some(Media(name = "sea.png", width = 640, height = 480)),
      comments = List(Comment(author = Some(u), text = "first"))
    )
  def group(): Group =
    val g = Group()
    g.name.set("readers")
    g.members.setAll(js.Array(user()))
    g
  /** One instance of each class, for the program that has no mapper. */
  def all(): Seq[AnyRef] =
    Seq(user(), Address(), Tag("t"), Media(), Comment(), post(), Category(name = "c"), Message(text = "m"), Settings(), group(), Visibility.Friends)
