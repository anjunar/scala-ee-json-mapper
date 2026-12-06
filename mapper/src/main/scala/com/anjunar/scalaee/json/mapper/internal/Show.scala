package com.anjunar.scalaee.json.mapper.internal

import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.reflection.{ClassKind, Reflection}

/** Values as one line for planned changes and notes (9.7): the same text on every platform. A described object is
  * `<Class id>` (the identity's last four characters) or `<Class>`, an immutable case-class value `Class(a, b)`; a set's
  * elements are sorted, whose order differs between platforms.
  */
private[mapper] final class Show(bindings: Bindings) extends (Any => String):
  def apply(v: Any): String = v match
    case null                           => "null"
    case s: String                      => "\"" + s + "\""
    case d: Double                      => Numbers.formatDouble(d)
    case f: Float                       => Numbers.formatFloat(f)
    case Some(x)                        => s"Some(${apply(x)})"
    case None                           => "None"
    case j: Json                        => j.render
    case b: Array[Byte]                 => b.mkString("bytes[", ",", "]")
    case m: scala.collection.Map[?, ?] => m.iterator.map((k, x) => s"${apply(k)}: ${apply(x)}").mkString("{", ", ", "}")
    case s: scala.collection.Set[?]    => s.iterator.map(apply).toVector.sorted.mkString("{", ", ", "}")
    case s: Iterable[?]                 => s.iterator.map(apply).mkString("[", ", ", "]")
    case e: scala.reflect.Enum          => e.toString
    case o: AnyRef if !o.getClass.getName.startsWith("java.") && !o.getClass.getName.startsWith("scala.") =>
      Reflection.ofInstance(o) match
        case Some(d) if d.kind == ClassKind.Object => d.name
        case Some(d) =>
          val b =
            try bindings.bindingOf(d)
            catch case _: RuntimeException => null
          if b == null then s"<${d.name}>"
          else if b.immutableValue && d.modifiers.isCase then
            o.asInstanceOf[Product].productIterator.map(apply).mkString(d.name + "(", ", ", ")")
          else
            val id = b.identityOf(o)
            if id == null then s"<${d.name}>" else s"<${d.name} ${String.valueOf(id).takeRight(4)}>"
        case None => o.toString
    case other => other.toString
