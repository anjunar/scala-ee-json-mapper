package com.anjunar.scalaee.json.mapper.cdi.tests

import com.anjunar.scalaee.cdi.context.ContextNotActiveException
import com.anjunar.scalaee.cdi.runtime.{Level, Validation as CdiValidation}
import com.anjunar.scalaee.cdi.spi.DeploymentException
import com.anjunar.scalaee.cdi.testkit.CdiTestKit
import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{JsonMapper, JsonMappingException, PreparedChange, SchemaFor, View}
import com.anjunar.scalaee.json.mapper.cdi.JsonMapperExtension
import com.anjunar.scalaee.json.mapper.policy.cdi.PolicyAccessExtension
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, CallKind, ObjectValidator, Unwrapper}
import com.anjunar.scalaee.json.mapper.validation.violation
import com.anjunar.scalaee.json.mapper.validation.cdi.MapperValidationExtension
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection}
import com.anjunar.scalaee.validation.{Validator, Violations}
import com.anjunar.scalaee.validation.cdi.ValidationExtension
import com.anjunar.scalaee.validation.spi.PropertyNameProvider

/** The CDI modules' conformance program (docs/ARCHITECTURE.md 16.3, 21.3, A-J9): deployments in Scala EE CDI's test
  * kit. One section per scenario, `=== <name>` and its log; `cdiConformanceCheck` compares each section with
  * `mapper-cdi-tests/golden/<name>.log` on HotSpot, in a native image and on Node.js after `fastLinkJS` and
  * `fullLinkJS`. The log is ASCII; a line with `FAIL` is an expectation that was not met.
  */
object Main:

  def main(args: Array[String]): Unit =
    mapperBean()
    deploymentProblems()
    ownBeans()
    requestScope()
    spis()
    validation()
    unwrappers()
    policies()

  // -------------------------------------------------------------------------------------------------------------------
  // Helpers

  private def ascii(s: String): String =
    val b = new java.lang.StringBuilder
    var i = 0
    while i < s.length do
      val c = s.charAt(i)
      if c >= ' ' && c < 0x7f then b.append(c)
      else b.append("\\u").append(Integer.toHexString(c | 0x10000).substring(1))
      i += 1
    b.toString

  private def line(s: String): Unit                   = s.split("\n", -1).foreach(l => println(ascii(l)))
  private def check(label: String, ok: Boolean): Unit = line((if ok then "ok   " else "FAIL ") + label)
  private def section(name: String)(body: => Unit): Unit =
    println(s"=== $name")
    try body
    catch case e: Throwable => line(s"FAIL exception ${e.getClass.getName}: ${e.getMessage}")

  private def outcome(body: => Any): String =
    try
      body match
        case j: Json => j.render
        case other   => String.valueOf(other)
    catch
      case e: JsonMappingException      => s"JsonMappingException: ${e.problems.toJson.render}"
      case e: ContextNotActiveException => s"ContextNotActiveException: ${e.getMessage}"
      case e: IllegalStateException     => s"IllegalStateException: ${e.getMessage}"

  private def j(s: String): Json = Json.parse(s.replace('\'', '"'))

  private def described(simpleName: String): ClassDescriptor[?] =
    Reflection.registry
      .find("com.anjunar.scalaee.json.mapper.cdi.tests." + simpleName)
      .getOrElse(throw new IllegalStateException("not described: " + simpleName))

  /** A deployment with the mapper's extension. */
  private def kit(classes: ClassDescriptor[?]*): CdiTestKit = CdiTestKit.of(classes*).extensions(JsonMapperExtension())

  /** A deployment with the mapper's, the mapper's validation and Validation's extensions. */
  private def validating(classes: ClassDescriptor[?]*): CdiTestKit =
    CdiTestKit.of(classes*).extensions(JsonMapperExtension(), MapperValidationExtension(), ValidationExtension())

  private def member(id: Long, nick: String, email: String): Member =
    val m = Member()
    m.id.set(id); m.nickName.set(nick); m.emailAddress.set(email)
    m

  private def problems(pc: PreparedChange[?]): String =
    if pc.problems.isEmpty then "no problem"
    else pc.problems.all.map(p => s"${p.pathText} ${p.code}${p.violation.fold("")(v => " @" + v.constraint.name)}").mkString("; ")

  private def vs(v: Violations): String =
    if v.isEmpty then "no violation" else v.all.map(x => s"${x.path.render} @${x.constraint.name}").mkString("; ")

  private def problemsOf(k: CdiTestKit): Unit =
    try k.run(_ => line("FAIL the deployment started"))
    catch case e: DeploymentException => e.problems.foreach(p => line("  " + p.render))

  // -------------------------------------------------------------------------------------------------------------------
  // Scenarios

  private def mapperBean(): Unit = section("cdi-mapper-bean") {
    kit(described("OpenAccess"), Reflection.of[MemberService]).run { c =>
      val selected = c.select[JsonMapper]
      check("the mapper bean resolves", selected.isResolvable)
      val mapper = selected.get
      val m      = member(7, "ada", "ada@example.org")
      line(s"write: ${mapper.write(m).render}")
      line(s"through a bean that injects it: ${c.select[MemberService].get.show(m)}")
      line(s"read: ${mapper.write(mapper.read[Member](j("{'id':8,'nickName':'bob'}"))).render}")
      check("one mapper in the container, injected without a proxy (@Singleton)", mapper eq c.select[JsonMapper].get)
      check("one mapper in the container: its bindings are shared", mapper.bindingOf[Member] eq c.select[JsonMapper].get.bindingOf[Member])
      check("without -validation-cdi the mapper validates nothing", mapper.validator.isEmpty)
    }
  }

  private def deploymentProblems(): Unit = section("cdi-deployment-problems") {
    line("without an access control:")
    problemsOf(kit(Reflection.of[MemberService]))
    line("with two:")
    problemsOf(kit(described("OpenAccess"), described("SecondAccess")))
  }

  private def ownBeans(): Unit = section("cdi-own-beans") {
    kit(described("OwnMapper")).run { c =>
      check("an own mapper: one bean, and no access control asked for", c.select[JsonMapper].isResolvable)
      check("the application's mapper is used", c.select[JsonMapper].get.bindingOf[Member] eq OwnMapper.made.bindingOf[Member])
      line(s"its configuration, Long as text: ${c.select[JsonMapper].get.write(member(7, "ada", "ada@example.org")).render}")
    }
    validating(described("OpenAccess"), described("OwnValidator")).run { c =>
      check("an own validator: one bean", c.select[ObjectValidator].isResolvable)
      check("the application's validator is used", c.select[JsonMapper].get.validator.exists(_ eq OwnValidator.made))
    }
    validating(described("OpenAccess")).run { c =>
      check("Validation's factory takes the mapper's names", c.select[PropertyNameProvider].isResolvable)
      check("no mapper unwrapper without Validation's", c.select[Unwrapper].isUnsatisfied)
    }
  }

  private def requestScope(): Unit = section("cdi-request-scope") {
    kit(described("RequestPolicy"), Reflection.of[CurrentUser], Reflection.of[RequestStore]).run { c =>
      val mapper = c.select[JsonMapper].get
      val m      = member(7, "ada", "ada@example.org")
      c.inRequest {
        c.select[CurrentUser].get.login("ann")
        line(s"the request of ann: ${mapper.write(m).render}")
      }
      c.inRequest {
        c.select[CurrentUser].get.login("bob")
        line(s"the request of bob: ${mapper.write(m).render}")
      }
      line(s"outside a request: ${outcome(mapper.write(m))}")
      val doc = j("{'id':1,'name':'core','members':[{'id':7,'nickName':'ada2'}]}")
      c.inRequest {
        c.select[RequestStore].get.put(m)
        val team = mapper.read[Team](doc)
        check("the request's resolver gives its object", team.members(0) eq m)
        line(s"read in the request that holds member 7: ${mapper.write(team).render}")
      }
      c.inRequest {
        line(s"read in another request: ${outcome(mapper.read[Team](doc))}")
      }
    }
    line("a final request-scoped class with a cache:")
    kit(Reflection.of[CachingAccess], Reflection.of[CurrentUser]).run { c =>
      val mapper = c.select[JsonMapper].get
      line(s"  its client proxy is a CachingAccess: ${c.select[AccessControl].get.isInstanceOf[CachingAccess]}")
      val m      = member(7, "ada", "ada@example.org")
      c.inRequest {
        c.select[CurrentUser].get.login("ann")
        line(s"  the request of ann: ${mapper.write(m).render}")
      }
      c.inRequest {
        c.select[CurrentUser].get.login("bob")
        line(s"  the request of bob: ${mapper.write(m).render}")
      }
    }
  }

  private def spis(): Unit = section("cdi-spis") {
    kit(described("OpenAccess"), described("SnakeCase"), described("Unwrapping"), described("SharedProperties"), described("LongsAsText")).run { c =>
      val mapper = c.select[JsonMapper].get
      val m      = member(7, "ada", "ada@example.org")
      line(s"naming strategy and customizer: ${mapper.write(m).render}")
      line(s"unwrapper: ${mapper.write[Option[Member]](Some(Wrapped(m)).asInstanceOf[Option[Member]]).render}")
      check("the engine's resolver is the bean", mapper.properties eq SharedProperties.resolver)
    }
  }

  private def validation(): Unit = section("cdi-validation") {
    validating(described("OpenAccess"), described("SnakeCase"), described("HoldersAsValues")).run { c =>
      val mapper = c.select[JsonMapper].get
      check("the mapper validates with the factory bean", mapper.validator.isDefined)
      val pc = mapper.prepareNew[Account](j("{'id':1,'nick_name':'','e_mail':'not-an-address','home_page':'https://example.org/a'}"))
      line(s"a document: ${problems(pc)}")
      pc.problems.all.foreach(p => line(s"  ${p.toJson.render}"))
      val a = Account(); a.homePage.set("https://example.org/a")
      line(s"Validation's validator bean names what the client sends: ${vs(c.select[Validator].get.validate(a))}")
      line(s"schema, Create: ${mapper.schema[Account](View.all[Account], SchemaFor.Create).render}")
      val ok = mapper.prepareNew[Account](j("{'id':2,'nick_name':'ada','e_mail':'ada@example.org'}"))
      check("a valid document has no problem", ok.problems.isEmpty)
    }
    line("the factory first, the mapper made at the first name:")
    validating(described("OpenAccess"), described("SnakeCase"), described("HoldersAsValues")).run { c =>
      val a = Account(); a.homePage.set("https://example.org/a")
      line(s"  Validation's validator bean: ${vs(c.select[Validator].get.validate(a))}")
      val pc = c.select[JsonMapper].get.prepareNew[Account](j("{'id':1,'nick_name':'','e_mail':'ada@example.org'}"))
      line(s"  then the mapper: ${problems(pc)}")
    }
  }

  private def unwrappers(): Unit = section("cdi-validation-unwrapper") {
    validating(described("OpenAccess"), described("ValidationUnwrapping"), described("HoldersAsValues")).run { c =>
      check("the mapper's unwrapper is adapted from Validation's", c.select[Unwrapper].isResolvable)
      val mapper = c.select[JsonMapper].get
      val m      = member(7, "ada", "ada@example.org")
      line(s"the mapper behind a proxy: ${mapper.write[Option[Member]](Some(Wrapped(m)).asInstanceOf[Option[Member]]).render}")
      val a = Account()
      line(s"Validation behind a proxy: ${vs(c.select[Validator].get.validate(Wrapped(a)))}")
    }
    validating(described("OpenAccess"), described("ValidationUnwrapping"), described("Unwrapping")).run { c =>
      check("with the application's own mapper unwrapper none is adapted", c.select[Unwrapper].isResolvable)
      check("and the application's is used", c.select[Unwrapper].get eq Unwrapping.unwrapper)
    }
  }

  /** 1.1 (11.6 point 10, 16.3; Property's XR-PP-C1): `scala-ee-json-mapper-policy-cdi`, the Property Policy as the mapper
    * bean's access control: a request-scoped `PolicyAccess` behind `AccessControl`'s client proxy, which forwards the
    * mapper's turn before each call (point 9), and `PolicyAccess.check` when the deployment is validated, after the
    * observers of a lower priority.
    */
  private def policies(): Unit = section("cdi-policy") {
    def policyKit(classes: ClassDescriptor[?]*): CdiTestKit =
      CdiTestKit.of((classes ++ Seq(Reflection.of[CurrentUser], described("SharedProperties")))*)
        .extensions(JsonMapperExtension(), PolicyAccessExtension())
    def loads(): String =
      val s = if Sharings.loads.isEmpty then "no load" else Sharings.loads.mkString("loads ", " ", "")
      Sharings.loads.clear()
      s
    val ann = member(1, "ann", "ann@example.org")
    policyKit(described("RequestSession"), described("MemberPolicy")).run { c =>
      val mapper = c.select[JsonMapper].get
      line("ann's member, written for the request's caller; the mapper prepares the call through the proxy:")
      for who <- Seq("bob", "cid", "ann", "nobody") do
        c.inRequest {
          c.select[CurrentUser].get.login(who)
          line(s"  $who: ${mapper.write(ann).render}, ${loads()}")
        }
      c.inRequest {
        c.select[CurrentUser].get.login("bob")
        val f = mapper.prepareAsync(ann, View.all[Member], CallKind.Write)
        line(s"bob, preparesAsync ${mapper.preparesAsync}, prepareAsync completed ${f.isCompleted}, ${loads()}")
        val pc = mapper.prepare(j("{'id':1,'nickName':'ann2'}"), ann)
        line(s"bob changes ann's nick name: ${problems(pc)}, notes ${pc.notes.map(n => s"${n.pathText} ${n.code}").mkString("[", ", ", "]")}, ${loads()}")
      }
      line(s"outside a request: ${outcome(mapper.write(ann))}")
    }
    line("the policy on a property resolver of its own:")
    problemsOf(policyKit(described("RequestSession"), described("OwnResolverPolicy")))
    line("a class bound before the check that the policy does not cover:")
    problemsOf(policyKit(described("RequestSession"), described("MemberPolicy")).extensions(TeamPreload()))
    line("no session:")
    problemsOf(policyKit(described("MemberPolicy")))
    line("a session every caller would share:")
    problemsOf(policyKit(described("SharedSession"), described("MemberPolicy")))
    line("no policy bean:")
    problemsOf(policyKit(described("SessionWithoutPolicyBean")))
    line("a validation run (BootstrapMode.Validate) creates no bean, so it checks the beans only, not the policy:")
    def validated(classes: ClassDescriptor[?]*): Unit =
      val report = CdiValidation.runSelected(
        Level.Deployment,
        classes ++ Seq(Reflection.of[CurrentUser], described("SharedProperties")),
        Seq(JsonMapperExtension(), PolicyAccessExtension())
      )
      if report.diagnostics.isEmpty then line("  no problem") else report.diagnostics.foreach(d => line("  " + d.render))
    validated(described("RequestSession"), described("OwnResolverPolicy"))
    validated(described("SharedSession"), described("MemberPolicy"))
    validated(described("SessionWithoutPolicyBean"))
  }
