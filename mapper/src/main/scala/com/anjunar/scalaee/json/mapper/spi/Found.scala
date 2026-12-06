package com.anjunar.scalaee.json.mapper.spi

import com.anjunar.scalaee.json.mapper.Reach
import com.anjunar.scalaee.json.mapper.internal.{BindingImpl, Reaches, ViewNode}

/** An object a round of the resolver found (docs/ARCHITECTURE.md 9.4, 11.6 point 2), as `AccessControl.found` receives
  * it: the object, unwrapped, and the request it answers.
  */
final class Found private[mapper] (val value: AnyRef, val request: ReferenceRequest, binding: BindingImpl, node: ViewNode):
  /** What the call reaches below this object's place, from its class (11.6, point 3); computed when asked. */
  def reach: Reach = Reaches.of(binding, node)

  override def toString: String = s"Found(${binding.typeName} at ${request.path.mkString("/", "/", "")})"
