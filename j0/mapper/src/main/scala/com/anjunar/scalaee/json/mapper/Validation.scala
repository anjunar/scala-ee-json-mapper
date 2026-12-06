package com.anjunar.scalaee.json.mapper

import java.util.concurrent.ConcurrentHashMap

import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel, PropertyResolver}
import com.anjunar.scalaee.property.{ReadOnlyListProperty, ReadOnlyMapProperty, ReadOnlyProperty, ReadOnlySetProperty}
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection, Property as MemberProperty}
import com.anjunar.scalaee.validation.spi.{PropertyNameProvider, TraversalPolicy, ValueAccess}

/** Reads holders as logical values for Validation (10.2): the same rule as Validation's `PropertyValueAccess`
  * (scala-ee-validation-property), which is not published yet; J0 carries this copy of its 30 lines of logic.
  */
final class PropertyValues(resolver: PropertyResolver) extends ValueAccess:
  private val models = new ConcurrentHashMap[Class[?], Option[PropertyModel[AnyRef]]]()

  private def modelOf(target: AnyRef): Option[PropertyModel[AnyRef]] =
    val cls    = target.getClass
    val cached = models.get(cls)
    if cached != null then cached
    else
      val model = Reflection.ofInstance(target).map(d => resolver.resolve(d).asInstanceOf[PropertyModel[AnyRef]])
      val prior = models.putIfAbsent(cls, model)
      if prior != null then prior else model

  def get(target: AnyRef, property: MemberProperty[?, ?]): Any =
    modelOf(target).flatMap(_.property(property.name)) match
      case Some(p) =>
        val h = p.member.asInstanceOf[MemberProperty[AnyRef, Any]].get(target)
        if h == null then null
        else
          p match
            case _: LogicalProperty.Scalar[?] => h.asInstanceOf[ReadOnlyProperty[Any]].get
            case _: LogicalProperty.ListOf[?] => h.asInstanceOf[ReadOnlyListProperty[Any]].snapshot
            case _: LogicalProperty.SetOf[?]  => h.asInstanceOf[ReadOnlySetProperty[Any]].snapshot
            case _: LogicalProperty.MapOf[?]  => h.asInstanceOf[ReadOnlyMapProperty[Any, Any]].snapshot
            case _: LogicalProperty.Plain[?]  => h
      case None => ValueAccess.Default.get(target, property)

/** JSON names in violation paths (10.4): the name provider answers from the mapper's bindings. */
final class JsonNames(bindings: Bindings) extends PropertyNameProvider:
  def name(owner: ClassDescriptor[?], property: String): String =
    try
      val p = bindings.bindingOf(owner).byMemberName(property)
      if p == null then property else p.name
    catch case _: BindingException => property

/** The call without cascading that 10.3 asks for (XR-J1), with Validation's public API only: a factory whose traversal
  * policy never cascades. Validation's engine asks `isCascadable` before it follows a `@Valid` (Engine.visit, level 3).
  */
object NoCascade extends TraversalPolicy:
  def isReachable(owner: AnyRef, property: String): Boolean  = true
  def isCascadable(owner: AnyRef, property: String): Boolean = false
