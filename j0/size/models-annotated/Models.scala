package com.anjunar.scalaee.json.j0.size.model

import java.util.UUID

import com.anjunar.scalaee.property.*
import com.anjunar.scalaee.validation.constraints.*

// The ten model classes of the size programs (docs/ARCHITECTURE.md 21.1, scope 5), shaped like the browser's models of
// the anjunar application: constructor vars with defaults, two classes of holders, an enum, a case class. This copy
// carries constraint annotations (A-J6: does the validation engine come along when no validator is configured?);
// size/models-plain has the same classes without them. Generated from one source: keep both in step.

enum Visibility:
  case Public, Friends, Private

final case class Address(@NotBlank street: String = "", @NotBlank city: String = "", @Pattern(regexp = "[0-9]{5}") zip: String = "")

final class User(
    var id: UUID = new UUID(0L, 1L),
    @NotBlank @Size(max = 40) var nickName: String = "",
    @Size(max = 80) var firstName: String = "",
    @Size(max = 80) var lastName: String = "",
    @Email var email: String = "",
    var birthday: Option[String] = None,
    var address: Address = Address(),
    var visibility: Visibility = Visibility.Public
)

final class Tag(@NotBlank @Size(max = 30) var name: String = "", var color: String = "#000000")

final class Media(
    var id: UUID = new UUID(0L, 2L),
    @NotBlank var name: String = "",
    var contentType: String = "image/png",
    @Min(1) var width: Int = 1,
    @Min(1) var height: Int = 1
)

final class Comment(var id: UUID = new UUID(0L, 3L), var author: Option[User] = None, @NotBlank @Size(max = 2000) var text: String = "", var created: Long = 0L)

final class Post(
    var id: UUID = new UUID(0L, 4L),
    var author: Option[User] = None,
    @NotBlank @Size(max = 5000) var text: String = "",
    var created: Long = 0L,
    var tags: Vector[Tag] = Vector.empty,
    @Min(0) var likes: Int = 0,
    var media: Option[Media] = None,
    var comments: Vector[Comment] = Vector.empty
)

final class Category(var id: UUID = new UUID(0L, 5L), @NotBlank var name: String = "", @Size(max = 500) var description: String = "")

final class Message(var id: UUID = new UUID(0L, 6L), var from: Option[User] = None, var to: Option[User] = None, @NotBlank var text: String = "", var read: Boolean = false)

final class Settings:
  @NotBlank val language   = Property("de")
  val notifications        = Property(true)
  @Min(5) @Max(100) val pageSize = Property(20)

final class Group:
  val id                    = Property(new UUID(0L, 7L))
  @NotBlank val name        = Property("")
  val members               = ListProperty[User]()
  @Size(max = 500) val description = Property("")

object Models:
  def user(): User = User(nickName = "ada", firstName = "Ada", lastName = "Lovelace", email = "ada@example.org", address = Address("Main St 1", "Berlin", "10115"))
  def post(): Post =
    val u = user()
    Post(
      author = Some(u),
      text = "Hello",
      created = 1700000000000L,
      tags = Vector(Tag("scala"), Tag("json", "#ff0000")),
      likes = 3,
      media = Some(Media(name = "sea.png", width = 640, height = 480)),
      comments = Vector(Comment(author = Some(u), text = "first"))
    )
  def group(): Group =
    val g = Group()
    g.name.set("readers")
    g.members.setAll(Seq(user()))
    g
  /** One instance of each class, for the program that has no mapper. */
  def all(): Seq[AnyRef] =
    Seq(user(), Address(), Tag("t"), Media(), Comment(), post(), Category(name = "c"), Message(text = "m"), Settings(), group(), Visibility.Friends)
