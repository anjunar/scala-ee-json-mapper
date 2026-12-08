package com.anjunar.stack.inquiry

import com.anjunar.json.mapper.{EntityLoader, ErrorRequestException, JsonMapper}
import com.anjunar.json.mapper.intermediate.{JsonGenerator, JsonParser}
import com.anjunar.json.mapper.intermediate.model.{JsonArray, JsonNode, JsonNumber, JsonObject, JsonString}
import com.anjunar.scala.universe.TypeResolver
import com.anjunar.stack.user.security.CurrentIdentity
import jakarta.persistence.{AttributeNode, EntityGraph, NamedAttributeNode, NamedEntityGraph, NamedSubgraph, Subgraph}
import jakarta.validation.Validation

import java.lang.reflect.{InvocationHandler, Method, Proxy}
import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, Paths}
import java.time.LocalDateTime
import java.util
import java.util.Locale
import scala.jdk.CollectionConverters.*

/**
 * J7 of scala-ee-json-mapper (docs/j7/report.md): the documents of the feature "requests" as json-mapper 1.2.0 writes
 * and reads them, on the application's own classes, rules and entity graph, without a database. It is copied into a
 * clone of the application (pilot/README.md) and run there; the application itself is not changed.
 *
 * What the REST glue adds around these documents (the Data hull with schema and links, RFC 9457 around the errors,
 * the version check of EntityChanges) is the glue's and not written here. The calls are the glue's own:
 * RestMapperSupport.serialize, EntityChanges.prepare and RestMapperSupport.deserialize, with the rule beans built for
 * an administrator.
 */
object J7OldDocuments {

  private val Administrator: CurrentIdentity = new CurrentIdentity {
    override def isAuthenticated: Boolean = true
    override def hasRole(role: String): Boolean = role == "Administrator"
  }

  /** RuntimeContext.rule: a rule takes the caller, or nothing. */
  private val rules: [T] => Class[T] => T = [T] =>
    (clazz: Class[T]) =>
      clazz.getConstructors
        .find(c => c.getParameterCount == 1 && c.getParameterTypes()(0) == classOf[CurrentIdentity])
        .map(_.newInstance(Administrator))
        .getOrElse(clazz.getDeclaredConstructor().newInstance())
        .asInstanceOf[T]

  def main(args: Array[String]): Unit = {
    Locale.setDefault(Locale.ENGLISH)
    val out = Paths.get(args(0))
    Files.createDirectories(out)
    val validator = Validation.buildDefaultValidatorFactory().getValidator
    val full = graph(classOf[Inquiry], "Inquiry.full")
    val inquiryType = TypeResolver.resolve(classOf[Inquiry])
    val submissionType = TypeResolver.resolve(classOf[InquirySubmission])
    def writer = new JsonMapper(inject = rules)

    write(out, "read-full", writer.serialize(fixture(), inquiryType, Some(full)))
    write(out, "list-row", writer.serialize(fixture(), inquiryType, None))

    def update(name: String, body: String): Unit = {
      val target = fixture()
      val loader: EntityLoader = (id, clazz) =>
        if (id == target.id) target
        else target.answers.asScala.find(_.id == id).orNull
      val mapper = new JsonMapper(Some(validator), loader, rules)
      val change = mapper.prepare(JsonParser.parse(body), target, inquiryType, Some(full))
      try {
        change.applyChanges()
        write(out, name, writer.serialize(target, inquiryType, Some(full)))
      } catch {
        case e: ErrorRequestException => write(out, name, errors(e))
      }
    }

    update(
      "update-accepted",
      s"""{"id":"${InquiryId}","version":4,"status":"ANSWERED","note":"Callback on Monday"}"""
    )
    update(
      "update-read-only",
      s"""{"id":"${InquiryId}","version":4,"name":"Mallory","status":"CLOSED","answers":[{"id":"${answerId(0)}","value":"changed"}]}"""
    )
    update("update-too-long", s"""{"id":"${InquiryId}","version":4,"note":"${"x" * 2001}"}""")
    update("update-wrong-values", s"""{"id":"${InquiryId}","version":4,"status":"UNKNOWN","note":42}""")
    update("update-unknown-key", s"""{"id":"${InquiryId}","version":4,"note":"ok","priority":"high"}""")
    update("update-null", s"""{"id":"${InquiryId}","version":4,"note":null}""")

    def submit(name: String, body: String): Unit = {
      val mapper = new JsonMapper(Some(validator), EntityLoader.none, rules)
      val target = new InquirySubmission
      try {
        mapper.deserialize(JsonParser.parse(body), target, submissionType, None)
        write(out, name, writer.serialize(target, submissionType, None))
      } catch {
        case e: ErrorRequestException => write(out, name, errors(e))
      }
    }

    submit(
      "submit",
      """{"name":"Ada Lovelace","email":"ada@example.org","privacyConsent":true,"answers":[{"key":"topic","value":"Business"},{"key":"hope","value":"More clarity"}]}"""
    )
    submit("submit-wrong-values", """{"name":7,"email":"ada@example.org","privacyConsent":"yes","answers":{}}""")
    submit("submit-unknown-key", """{"name":"Ada","email":"ada@example.org","privacyConsent":true,"phone":"123"}""")
    submit("submit-empty", """{}""")
  }

  val InquiryId = "6f1c2e4a-1a2b-4c3d-8e4f-000000000001"
  def answerId(i: Int): String = f"6f1c2e4a-1a2b-4c3d-8e4f-0000000001$i%02d"

  /** A request as the server keeps it after a visitor sent the mentoring form. */
  def fixture(): Inquiry = {
    val inquiry = new Inquiry
    setId(inquiry, InquiryId)
    inquiry.version = 4L
    inquiry.tenant = "anjunar"
    inquiry.created = LocalDateTime.of(2026, 11, 28, 9, 30, 15)
    inquiry.modified = LocalDateTime.of(2026, 12, 1, 17, 5, 0)
    inquiry.formTitle = "Mentoring"
    inquiry.source = util.UUID.fromString("6f1c2e4a-1a2b-4c3d-8e4f-0000000000ff")
    inquiry.name = "Ada Lovelace"
    inquiry.email = "ada@example.org"
    inquiry.privacyConsent = true
    inquiry.status = InquiryStatus.NEW
    Seq(
      ("topic", "Topic", "choice", "Business"),
      ("experience", "Experience", "yesno", "true"),
      ("hope", "What do you hope for?", "longtext", "More clarity")
    ).zipWithIndex.foreach { case ((key, label, kind, value), position) =>
      val answer = new InquiryAnswer
      setId(answer, answerId(position))
      answer.version = 0L
      answer.tenant = "anjunar"
      answer.created = LocalDateTime.of(2026, 11, 28, 9, 30, 15)
      answer.modified = LocalDateTime.of(2026, 11, 28, 9, 30, 15)
      answer.inquiry = inquiry
      answer.position = position
      answer.key = key
      answer.label = label
      answer.kind = kind
      answer.value = value
      inquiry.answers.add(answer)
    }
    inquiry
  }

  private def setId(entity: AnyRef, id: String): Unit = {
    val field = classOf[com.anjunar.stack.platform.entity.AbstractGlobalEntity].getDeclaredField("id")
    field.setAccessible(true)
    field.set(entity, util.UUID.fromString(id))
  }

  /** The errors as Problem.field writes them into the problem's `errors`: path and message. */
  private def errors(e: ErrorRequestException): String = {
    val all = e.errors.asScala.map { error =>
      val path = Option(error.path).map(_.asScala.toSeq).getOrElse(Nil).map {
        case n: Number => new JsonNumber(n.toString): JsonNode
        case other     => new JsonString(String.valueOf(other)): JsonNode
      }
      new JsonObject()
        .put("path", new JsonArray(new util.ArrayList[JsonNode](path.asJava)))
        .put("message", error.message): JsonNode
    }
    JsonGenerator.generate(new JsonObject().put("errors", new JsonArray(new util.ArrayList[JsonNode](all.asJava))))
  }

  private def write(out: Path, name: String, text: String): Unit = {
    Files.writeString(out.resolve(name + ".json"), text + "\n", StandardCharsets.UTF_8)
    println(s"$name: $text")
  }

  /** The named graph as Hibernate builds it from the annotation: only what MappingRun asks for. */
  private def graph(entity: Class[?], name: String): EntityGraph[?] = {
    val declared = entity.getAnnotationsByType(classOf[NamedEntityGraph]).find(_.name == name).get
    val named = declared.subgraphs.map(s => s.name -> s).toMap
    val built = new util.HashMap[String, Subgraph[?]]()
    def nodes(attributes: Array[NamedAttributeNode]): util.List[AttributeNode[?]] =
      new util.ArrayList[AttributeNode[?]](attributes.toSeq.map { a =>
        val below: util.Map[Class[?], Subgraph[?]] =
          if (a.subgraph.isEmpty) util.Map.of()
          else util.Map.of(classOf[Object], built.computeIfAbsent(a.subgraph, n => subgraph(named(n))))
        proxy[AttributeNode[?]](Map("getAttributeName" -> a.value, "getSubgraphs" -> below))
      }.asJava)
    def subgraph(s: NamedSubgraph): Subgraph[?] = {
      val list = nodes(s.attributeNodes)
      proxy[Subgraph[?]](Map("getAttributeNodes" -> list))
    }
    val list = nodes(declared.attributeNodes)
    proxy[EntityGraph[?]](Map("getAttributeNodes" -> list, "getName" -> name))
  }

  private def proxy[T](answers: Map[String, AnyRef])(using tag: scala.reflect.ClassTag[T]): T = {
    lazy val self: AnyRef = Proxy.newProxyInstance(
      getClass.getClassLoader,
      Array[Class[?]](tag.runtimeClass),
      new InvocationHandler {
        override def invoke(p: AnyRef, method: Method, args: Array[AnyRef]): AnyRef = method.getName match {
          case "equals"   => Boolean.box(p eq args(0))
          case "hashCode" => Int.box(System.identityHashCode(p))
          case "toString" => s"${tag.runtimeClass.getSimpleName}(${answers.getOrElse("getAttributeName", "")})"
          case other =>
            answers.getOrElse(other, throw new UnsupportedOperationException(s"J7 graph: $other"))
        }
      }
    )
    self.asInstanceOf[T]
  }
}
