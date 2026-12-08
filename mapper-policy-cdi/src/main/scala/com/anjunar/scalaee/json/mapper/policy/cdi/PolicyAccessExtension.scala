package com.anjunar.scalaee.json.mapper.policy.cdi

import com.anjunar.scalaee.annotation.Priority
import com.anjunar.scalaee.cdi.context.{ApplicationScoped, RequestScoped}
import com.anjunar.scalaee.cdi.event.Observes
import com.anjunar.scalaee.cdi.inject.{AmbiguousResolutionException, Singleton}
import com.anjunar.scalaee.cdi.interceptor.Interceptor
import com.anjunar.scalaee.cdi.spi.{AfterBeanDiscovery, AfterDeploymentValidation, BeanManager, BootstrapMode, Extension}
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.json.mapper.policy.PolicyAccess
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.policy.{Policy, PolicySession}
import com.anjunar.scalaee.reflection.{Reflection, Type}
import com.anjunar.scalaee.reflection.annotation.reflect

// scala-ee-json-mapper-policy-cdi (docs/ARCHITECTURE.md 11.6 point 10, 16.3; Scala EE Property's XR-PP-C1): the Property
// Policy as the access control of the mapper's CDI bean.

/** The Property Policy as the mapper bean's access control (11.6, point 10; 16.3), for an application on Scala EE CDI:
  *
  *   - **The access control.** A request-scoped `AccessControl` bean, `PolicyAccess(session, mapper)` on the request's
  *     `PolicySession` bean and the mapper bean, reached through `AccessControl`'s client proxy, which
  *     `scala-ee-json-mapper-cdi` generates. It is the one `AccessControl` bean the mapper bean requires, so an
  *     application with this module declares none of its own. The mapper prepares each call itself (11.6, point 9); on
  *     Node.js the glue awaits `mapper.prepareAsync`.
  *   - **The session** is the application's, or Scala EE Property's `scala-ee-property-policy-cdi`'s: a `PolicySession`
  *     bean, request-scoped or `@Dependent`. One that every caller would share, `@Singleton` or `@ApplicationScoped`,
  *     fails the deployment, as does none.
  *   - **The startup check** (11.6, point 7): `PolicyAccess.check` with the application's one `Policy` bean and the
  *     mapper bean, when the deployment is validated, after every observer of a lower priority, Scala EE JAX-RS's
  *     deployment included, which preloads the views of every resource method (its 9.4): the same property resolver,
  *     and every class the mapper has bound by then covered by the policy. Its failure, or a missing or second `Policy`
  *     bean, is a deployment problem. A validation run (`BootstrapMode.Validate`) creates no bean, so it checks the beans'
  *     presence only.
  *
  * Found as Reflection's subtype of `Extension`; with discovery disabled, pass it explicitly
  * (`addExtensions(PolicyAccessExtension())`), beside `JsonMapperExtension`.
  */
@reflect final class PolicyAccessExtension extends Extension:

  /** The request-scoped access control of the mapper bean. */
  def addBeans(@Observes event: AfterBeanDiscovery): Unit =
    val _ = event
      .addBean[AccessControl]()
      .types(PolicyAccessExtension.accessType, Reflection.typeOf[Any])
      .scope[RequestScoped]
      .produceWith[AccessControl](lookup => PolicyAccess(lookup.select[PolicySession].get, lookup.select[JsonMapper].get))

  /** The session's bean, the policy's bean and `PolicyAccess.check`, after the deployments of a lower priority. */
  def check(@Observes @Priority(Interceptor.Priority.LibraryAfter) event: AfterDeploymentValidation, bm: BeanManager): Unit =
    def problem(message: String): Unit = event.addDeploymentProblem(new IllegalStateException(message))
    val sessions = bm.getBeans(PolicyAccessExtension.sessionType)
    if sessions.isEmpty then
      problem(
        "the policy's access control (scala-ee-json-mapper-policy-cdi, docs/ARCHITECTURE.md 16.3) needs a PolicySession bean: " +
          "add scala-ee-property-policy-cdi, or declare one, @Produces @RequestScoped def session(...): PolicySession"
      )
    else
      sessions.toVector.filter(b => PolicyAccessExtension.shared.contains(b.scope)).map(_.toString).sorted.foreach { b =>
        problem(s"the PolicySession bean $b would be shared by every caller: a session is one caller's, so make it request-scoped (16.3)")
      }
    val policies = bm.getBeans(PolicyAccessExtension.policyType)
    if policies.isEmpty then
      problem(
        "the policy's access control (16.3) checks the policy against the mapper at startup (PolicyAccess.check, 11.6 point 7) " +
          "and needs the application's Policy bean: declare it, @Produces @Singleton def policy(...): Policy[C, K]"
      )
    else
      val one =
        try { val _ = bm.resolve[Any](policies); true }
        catch
          case _: AmbiguousResolutionException =>
            problem(s"the policy's access control (16.3) needs one Policy bean, found ${policies.size}: " +
              policies.toVector.map(_.toString).sorted.mkString(", "))
            false
      if one && bm.bootstrapMode == BootstrapMode.Run then
        val lookup  = bm.createInstance()
        val mappers = lookup.select[JsonMapper]
        if mappers.isResolvable then
          try PolicyAccess.check(lookup.select[Policy[?, ?]].get, mappers.get)
          catch case e: IllegalStateException => event.addDeploymentProblem(e)

  override def toString: String = "PolicyAccessExtension"

object PolicyAccessExtension:
  def apply(): PolicyAccessExtension = new PolicyAccessExtension

  private val accessType: Type  = Reflection.typeOf[AccessControl]
  private val sessionType: Type = Reflection.typeOf[PolicySession]
  private val policyType: Type  = Reflection.typeOf[Policy[?, ?]]
  private val shared            = Seq(Reflection.typeOf[Singleton], Reflection.typeOf[ApplicationScoped]).flatMap(_.classSymbol).toSet
