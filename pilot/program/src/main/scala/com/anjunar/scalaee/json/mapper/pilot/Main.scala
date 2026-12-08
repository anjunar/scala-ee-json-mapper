package com.anjunar.scalaee.json.mapper.pilot

import java.time.LocalDateTime
import java.util.UUID

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{Inclusion, JsonMapper, JsonMappingException, PreparedChange, Problems, View, WriteOptions}
import com.anjunar.scalaee.json.mapper.pilot.model.*
import com.anjunar.scalaee.json.mapper.policy.PolicyAccess
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, ReferenceRequest, Resolution}
import com.anjunar.scalaee.json.mapper.time.*
import com.anjunar.scalaee.json.mapper.validation.*
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.Reflection
import com.anjunar.scalaee.validation.ValidatorFactory

/** J7's pilot (docs/ARCHITECTURE.md 21.2, docs/j7/report.md): the feature "requests" of the application on the new
  * mapper, its documents compared with those json-mapper 1.2.0 gives on the application's own classes
  * (`pilot/golden/old`, written by `pilot/old/J7OldDocuments.scala`). One section per scenario, `=== <name>`: the new
  * document, then every difference from the old one, each `accepted` with the deviation that explains it or `FAIL`.
  * `pilotCheck` compares the sections with `pilot/golden/new/<name>.log` on HotSpot and on Node.js.
  */
object Main:

  def main(args: Array[String]): Unit =
    startup()
    for (name, view) <- Seq("read-full" -> Views.full, "list-row" -> Views.list) do
      section(name)(written(name, administrator.mapper.write(fixture(), view)))
    update("update-accepted", s"""{"id":"$InquiryId","version":4,"status":"ANSWERED","note":"Callback on Monday"}""")
    update("update-read-only",
      s"""{"id":"$InquiryId","version":4,"name":"Mallory","status":"CLOSED","answers":[{"id":"${answerId(0)}","value":"changed"}]}""")
    update("update-too-long", s"""{"id":"$InquiryId","version":4,"note":"${"x" * 2001}"}""")
    update("update-wrong-values", s"""{"id":"$InquiryId","version":4,"status":"UNKNOWN","note":42}""")
    update("update-unknown-key", s"""{"id":"$InquiryId","version":4,"note":"ok","priority":"high"}""")
    update("update-null", s"""{"id":"$InquiryId","version":4,"note":null}""")
    nullClears()
    submit("submit",
      """{"name":"Ada Lovelace","email":"ada@example.org","privacyConsent":true,"answers":[{"key":"topic","value":"Business"},{"key":"hope","value":"More clarity"}]}""")
    submit("submit-wrong-values", """{"name":7,"email":"ada@example.org","privacyConsent":"yes","answers":{}}""")
    submit("submit-unknown-key", """{"name":"Ada","email":"ada@example.org","privacyConsent":true,"phone":"123"}""")
    submit("submit-empty", """{}""")
    newClients()

  // -------------------------------------------------------------------------------------------------------------------
  // The mapper as the application would build it: one engine resolver for mapper and policy (11.6, point 7), the
  // validator from Scala EE Validation with the JSON names, the codecs of java.time, and the two options that keep the
  // old documents for the clients of today (Q-J7): the old inclusion and the type key on every class of a hierarchy.

  private val properties = new PropertyResolver
  private val policy     = Rules.build(properties)

  /** The application's `EntityChanges.referenceLoader` for this feature: what the target holds, nothing else. */
  private val resolver: EntityResolver = (requests: Seq[ReferenceRequest]) =>
    requests.map(r => r.held.fold(Resolution.Refused("not held"))(Resolution.Existing(_)))

  private def builder(): JsonMapper.Builder =
    JsonMapper.builder.access(AccessControl.permitAll).properties(properties).resolver(resolver).javaTime()

  private val base: JsonMapper =
    val b       = builder().inclusion(Inclusion.NonEmpty).typeKeyEverywhere(true)
    val factory = ValidatorFactory.builder.forMapper(b).build()
    b.validation(factory).build()

  private final class Call(caller: Visitor, on: JsonMapper = base):
    val mapper: JsonMapper = on.withAccess(PolicyAccess(policy.session(caller), on))

  private val administrator = Call(Visitor("administrator", Some("admin"), admin = true))
  private val visitor       = Call(Visitor("visitor", None, admin = false))

  // -------------------------------------------------------------------------------------------------------------------
  // The request of J7OldDocuments.fixture.

  val InquiryId: String           = "6f1c2e4a-1a2b-4c3d-8e4f-000000000001"
  def answerId(i: Int): String    = s"6f1c2e4a-1a2b-4c3d-8e4f-0000000001${if i < 10 then "0" else ""}$i"

  def fixture(): Inquiry =
    val inquiry = Inquiry()
    inquiry.id.set(UUID.fromString(InquiryId))
    inquiry.version.set(4L)
    inquiry.created.set(LocalDateTime.of(2026, 11, 28, 9, 30, 15))
    inquiry.modified.set(LocalDateTime.of(2026, 12, 1, 17, 5, 0))
    inquiry.formTitle.set(Some("Mentoring"))
    inquiry.source.set(Some(UUID.fromString("6f1c2e4a-1a2b-4c3d-8e4f-0000000000ff")))
    inquiry.name.set("Ada Lovelace")
    inquiry.email.set("ada@example.org")
    inquiry.privacyConsent.set(true)
    inquiry.status.set(InquiryStatus.NEW)
    val answers = Seq(
      ("topic", "Topic", "choice", "Business"),
      ("experience", "Experience", "yesno", "true"),
      ("hope", "What do you hope for?", "longtext", "More clarity")
    ).zipWithIndex.map { case ((key, label, kind, value), position) =>
      val a = InquiryAnswer()
      a.id.set(UUID.fromString(answerId(position)))
      a.version.set(0L)
      a.created.set(LocalDateTime.of(2026, 11, 28, 9, 30, 15))
      a.modified.set(LocalDateTime.of(2026, 11, 28, 9, 30, 15))
      a.position.set(position); a.key.set(key); a.label.set(label); a.kind.set(kind); a.value.set(value)
      a
    }
    inquiry.answers.setAll(answers)
    inquiry

  // -------------------------------------------------------------------------------------------------------------------
  // Scenarios

  private def startup(): Unit = section("startup") {
    base.preload(Reflection.of[Inquiry], Reflection.of[InquirySubmission])
    line(s"bound: ${base.boundClasses.map(_.name).mkString(", ")}")
    PolicyAccess.check(policy, base)
    line("covered: every bound class has a section of the policy")
    line(s"Inquiry.full reaches: ${base.reach[Inquiry](Views.full)}")
  }

  /** `PUT /inquiries/{id}` as the administrator: prepare against the stored request, apply, write with the view. */
  private def update(name: String, body: String): Unit = section(name) {
    val target = fixture()
    val change = administrator.mapper.prepare(Json.parse(body), target, Views.full)
    show(change)
    if change.ok then
      val _ = change.apply()
      written(name, administrator.mapper.write(target, Views.full))
    else written(name, errors(change.problems))
  }

  /** `POST /inquiries/slot/{id}`: a visitor's submission, read as a new object. */
  private def submit(name: String, body: String): Unit = section(name) {
    try
      val s = visitor.mapper.read[InquirySubmission](Json.parse(body))
      written(name, visitor.mapper.write(s))
    catch case e: JsonMappingException => written(name, errors(e.problems))
  }

  /** F-J7-2: `null` clears a nullable column, a `Property[Option[T]]`, as json-mapper 1.2.0 cleared a `String`; on a
    * `Property[String]`, a `NOT NULL` column under the ORM's rule, it is `null-not-allowed`. The old mapper wrote the
    * request without a note either way, so this has no old document.
    */
  private def nullClears(): Unit = section("null-clears") {
    val stored = fixture()
    stored.note.set(Some("Callback on Monday"))
    val change = administrator.mapper.prepare(Json.parse(s"""{"id":"$InquiryId","version":4,"note":null}"""), stored, Views.full)
    show(change)
    if change.ok then
      val _ = change.apply()
      line(s"note after apply: ${stored.note.get}")
    val strict = administrator.mapper.prepare(Json.parse(s"""{"id":"$InquiryId","version":4,"status":null}"""), fixture(), Views.full)
    show(strict)
  }

  /** What a client of the new mapper sees instead (Q-J7): the default inclusion, and the access field. */
  private def newClients(): Unit = section("new-clients") {
    val plain = Call(Visitor("administrator", Some("admin"), admin = true), builder().build())
    line(s"default inclusion: ${plain.mapper.write(fixture(), Views.full).render}")
    line(s"with the access field: ${administrator.mapper.write(fixture(), View[Inquiry](_.status, _.note, _.name), WriteOptions().withAccess(true)).render}")
  }

  // -------------------------------------------------------------------------------------------------------------------
  // The comparison

  private def errors(p: Problems): Json = Json.Obj("errors" -> p.toJson)

  private def written(name: String, doc: Json): Unit =
    line(s"new: ${doc.render}")
    val old = Json.parse(OldDocuments.byName(name))
    val ds  = Compare.differences(old, doc)
    if ds.isEmpty then line("the same document")
    ds.foreach { d =>
      Deviations.explain(name, d) match
        case Some(why) => line(s"accepted $d ($why)")
        case None      => line(s"FAIL $d")
    }

  private def show(pc: PreparedChange[?]): Unit =
    pc.problems.all.foreach(p => line(s"problem ${p.pathText} ${p.code}"))
    pc.notes.foreach(n => line(s"note ${n.pathText} ${n.code}"))
    pc.changes.foreach(c => line(s"change $c"))

  // -------------------------------------------------------------------------------------------------------------------
  // Output, ASCII as the other conformance programs'

  private def ascii(s: String): String =
    val b = new java.lang.StringBuilder
    var i = 0
    while i < s.length do
      val c = s.charAt(i)
      if c >= ' ' && c < 0x7f then b.append(c)
      else b.append("\\u").append(Integer.toHexString(c | 0x10000).substring(1))
      i += 1
    b.toString

  private def line(s: String): Unit = s.split("\n", -1).foreach(l => println(ascii(l)))

  private def section(name: String)(body: => Unit): Unit =
    println(s"=== j7-$name")
    try body
    catch case e: Throwable => line(s"FAIL exception ${e.getClass.getName}: ${e.getMessage}")
