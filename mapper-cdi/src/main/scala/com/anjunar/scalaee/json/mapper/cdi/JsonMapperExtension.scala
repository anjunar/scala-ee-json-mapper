package com.anjunar.scalaee.json.mapper.cdi

import com.anjunar.scalaee.cdi.event.Observes
import com.anjunar.scalaee.cdi.inject.{AmbiguousResolutionException, Default, Instance, Singleton}
import com.anjunar.scalaee.cdi.spi.{AfterBeanDiscovery, AfterDeploymentValidation, Bean, BeanManager, Extension, ProcessBean, ProcessSyntheticBean}
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, NamingStrategy, ObjectValidator, Unwrapper}
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.{Reflection, Type}
import com.anjunar.scalaee.reflection.annotation.reflect

// scala-ee-json-mapper-cdi (docs/ARCHITECTURE.md 16.3): the mapper as a bean of Scala EE CDI, built from beans.

/** Adjusts the mapper that [[JsonMapperExtension]] builds, for what has no bean type of its own: codecs, identities,
  * bindings of classes one cannot annotate, the type key, the input rules, the inclusion mode. Every bean of this type
  * is applied, after the SPI beans, in no defined order.
  */
trait JsonMapperCustomizer:
  def customize(builder: JsonMapper.Builder): Unit

/** The mapper's CDI integration (16.3), after `scala-ee-validation-cdi`'s (Val. 9.4):
  *
  *   - **An injectable bean.** `JsonMapper`, `@Singleton` and `@Default`, added only if the application declares no
  *     `@Default` bean of that type itself, such as a producer. The mapper is immutable and thread-safe, so it needs no
  *     client proxy: injected directly, it costs no descriptor of `JsonMapper` in every program that uses the mapper.
  *   - **Built from beans.** An `AccessControl` bean is required: without one the deployment fails with a message that
  *     says to declare one, which may produce `AccessControl.permitAll` (6.2). An `EntityResolver`, a `NamingStrategy`,
  *     an `Unwrapper`, a `PropertyResolver` and an `ObjectValidator` bean are used if they resolve; every
  *     [[JsonMapperCustomizer]] last. `scala-ee-json-mapper-validation-cdi` contributes the `ObjectValidator` from
  *     Validation's factory.
  *   - **Request-bound beans** are reached through their client proxies: a `@RequestScoped` access control or resolver
  *     answers for the request in which the mapper is called (11.5). The proxies of the two traits, for producers that
  *     make them request-scoped, are generated in this module.
  *
  * Extensions are found as Reflection's subtypes of `Extension`; with discovery disabled, pass this one explicitly
  * (`addExtensions(JsonMapperExtension())`).
  */
@reflect final class JsonMapperExtension extends Extension:

  private var ownMapper = false

  /** Notes an application's own `@Default` bean of `JsonMapper`. */
  def found(@Observes event: ProcessBean[?]): Unit =
    event match
      case s: ProcessSyntheticBean[?] if s.source eq this => ()
      case _ =>
        val b = event.bean
        if JsonMapperExtension.isDefault(b) && b.types.contains(JsonMapperExtension.mapperType) then ownMapper = true

  def addBeans(@Observes event: AfterBeanDiscovery): Unit =
    if !ownMapper then
      val _ = event
        .addBean[JsonMapper]()
        .types(JsonMapperExtension.mapperType, Reflection.typeOf[Any])
        .scope[Singleton]
        .produceWith[JsonMapper](lookup => JsonMapperExtension.mapper(lookup))

  /** The mapper bean needs an access control (6.2): its absence fails the deployment, not the first request. */
  def required(@Observes event: AfterDeploymentValidation, bm: BeanManager): Unit =
    if !ownMapper then
      val beans = bm.getBeans(JsonMapperExtension.accessType)
      if beans.isEmpty then
        event.addDeploymentProblem(
          new IllegalStateException(
            "JsonMapper needs an AccessControl bean (docs/ARCHITECTURE.md 6.2, 16.3): declare one, for example " +
              "@Produces @ApplicationScoped def access: AccessControl = AccessControl.permitAll"
          )
        )
      else
        try { val _ = bm.resolve[Any](beans) }
        catch
          case _: AmbiguousResolutionException =>
            event.addDeploymentProblem(
              new IllegalStateException(
                s"JsonMapper needs one AccessControl bean (16.3), found ${beans.size}: " +
                  beans.toVector.map(_.toString).sorted.mkString(", ")
              )
            )

  override def toString: String = "JsonMapperExtension"

object JsonMapperExtension:
  def apply(): JsonMapperExtension = new JsonMapperExtension

  private[cdi] val mapperType: Type = Reflection.typeOf[JsonMapper]
  private[cdi] val accessType: Type = Reflection.typeOf[AccessControl]
  private val defaultSymbol         = Reflection.typeOf[Default].classSymbol

  private def isDefault(b: Bean[?]): Boolean = b.qualifiers.exists(q => defaultSymbol.contains(q.annotationType))

  /** The mapper built from the beans of 16.3. */
  def mapper(lookup: Instance[Any]): JsonMapper =
    val builder = JsonMapper.builder
    def one[S](select: Instance[S])(set: S => Any): Unit = if select.isResolvable then set(select.get)
    builder.access(lookup.select[AccessControl].get)
    one(lookup.select[EntityResolver])(builder.resolver)
    one(lookup.select[NamingStrategy])(builder.naming)
    one(lookup.select[Unwrapper])(builder.unwrapper)
    one(lookup.select[PropertyResolver])(builder.properties)
    one(lookup.select[ObjectValidator])(builder.validator)
    lookup.select[JsonMapperCustomizer].foreach(_.customize(builder))
    builder.build()
