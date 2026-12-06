package com.anjunar.scalaee.json.mapper.validation.cdi

import com.anjunar.scalaee.cdi.context.Dependent
import com.anjunar.scalaee.cdi.event.Observes
import com.anjunar.scalaee.cdi.inject.{Default, Instance}
import com.anjunar.scalaee.cdi.spi.{AfterBeanDiscovery, Bean, Extension, ProcessBean, ProcessSyntheticBean}
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.json.mapper.spi.{ObjectValidator, Unwrapper as MapperUnwrapper}
import com.anjunar.scalaee.json.mapper.validation.{objectValidator, unwrapperFor}
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection, Type}
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.spi.{PropertyNameProvider, Unwrapper as ValidationUnwrapper}

// scala-ee-json-mapper-validation-cdi (docs/ARCHITECTURE.md 4.1, 16.3): Scala EE Validation for the mapper bean.

/** What the mapper bean of `scala-ee-json-mapper-cdi` needs from Scala EE Validation under CDI (16.3), each bean added
  * only if the application declares no `@Default` bean of that type itself:
  *
  *   - **`ObjectValidator`**, `@Dependent`, on the `ValidatorFactory` bean, which `scala-ee-validation-cdi` adds or the
  *     application produces: the mapper validates per object with it and gives schemas its constraints (10, 13.1).
  *   - **`PropertyNameProvider`**, `@Dependent`, with the mapper's JSON names, which `scala-ee-validation-cdi` gives
  *     the factory it builds (10.4). It looks the mapper bean up when it is asked for a name, not when it is made, so
  *     that the factory does not wait for the mapper that waits for the factory.
  *   - **The mapper's `Unwrapper`**, `@Dependent`, adapted from Validation's `Unwrapper` bean if the application
  *     declares one, so that both see the same instance behind a proxy (15.3, F-J4-3).
  *
  * The factory is the application's, with cascades: the mapper keeps only the violations of the object it asked about
  * (10.3), so no `NoCascade` is needed. It has to read Property's holders as values: an application installs
  * `PropertyValueAccess` with a `ValidatorFactoryCustomizer` (16.3).
  */
@reflect final class MapperValidationExtension extends Extension:

  private var ownValidator = false
  private var ownNames     = false
  private var ownUnwrapper = false
  private var unwrapper    = false

  /** Notes an application's own `@Default` beans of the three types, and a Validation `Unwrapper` bean. */
  def found(@Observes event: ProcessBean[?]): Unit =
    event match
      case s: ProcessSyntheticBean[?] if s.source eq this => ()
      case _ =>
        val b = event.bean
        if MapperValidationExtension.isDefault(b) then
          val types = b.types
          if types.contains(MapperValidationExtension.validatorType) then ownValidator = true
          if types.contains(MapperValidationExtension.namesType) then ownNames = true
          if types.contains(MapperValidationExtension.mapperUnwrapperType) then ownUnwrapper = true
          if types.contains(MapperValidationExtension.validationUnwrapperType) then unwrapper = true

  def addBeans(@Observes event: AfterBeanDiscovery): Unit =
    if !ownValidator then
      val _ = event
        .addBean[ObjectValidator]()
        .types(MapperValidationExtension.validatorType, Reflection.typeOf[Any])
        .scope[Dependent]
        .produceWith[ObjectValidator](lookup => objectValidator(lookup.select[ValidatorFactory].get))
    if !ownNames then
      val _ = event
        .addBean[PropertyNameProvider]()
        .types(MapperValidationExtension.namesType, Reflection.typeOf[Any])
        .scope[Dependent]
        .produceWith[PropertyNameProvider](lookup => MapperValidationExtension.names(lookup))
    if unwrapper && !ownUnwrapper then
      val _ = event
        .addBean[MapperUnwrapper]()
        .types(MapperValidationExtension.mapperUnwrapperType, Reflection.typeOf[Any])
        .scope[Dependent]
        .produceWith[MapperUnwrapper](lookup => unwrapperFor(lookup.select[ValidationUnwrapper].get))

  override def toString: String = "MapperValidationExtension"

object MapperValidationExtension:
  def apply(): MapperValidationExtension = new MapperValidationExtension

  private[cdi] val validatorType: Type           = Reflection.typeOf[ObjectValidator]
  private[cdi] val namesType: Type               = Reflection.typeOf[PropertyNameProvider]
  private[cdi] val mapperUnwrapperType: Type     = Reflection.typeOf[MapperUnwrapper]
  private[cdi] val validationUnwrapperType: Type = Reflection.typeOf[ValidationUnwrapper]
  private val defaultSymbol                      = Reflection.typeOf[Default].classSymbol

  private def isDefault(b: Bean[?]): Boolean = b.qualifiers.exists(q => defaultSymbol.contains(q.annotationType))

  /** The JSON names of the mapper bean (10.4), looked up at each name: the mapper may not exist yet when the factory
    * that asks is built, and it is a `@Singleton`, so a lookup gives the one instance.
    */
  def names(lookup: Instance[Any]): PropertyNameProvider =
    val mapper = lookup.select[JsonMapper]
    new PropertyNameProvider:
      def name(owner: ClassDescriptor[?], property: String): String = mapper.get.memberNames.name(owner, property)
      override def toString: String                                 = "PropertyNameProvider(mapper bean)"
