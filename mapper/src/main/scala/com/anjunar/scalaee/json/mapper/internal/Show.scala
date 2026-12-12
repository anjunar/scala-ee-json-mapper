package com.anjunar.scalaee.json.mapper.internal

import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.reflection.{ClassKind, Reflection}

/** Values as one line for planned changes and notes (9.7): the same text on every platform. A described object is
  * `<Class id>` (the identity's last four characters) or `<Class>`, an immutable case-class value `Class(a, b)`; a set's
  * elements are sorted, whose order differs between platforms.
  */
private[mapper] final class Show(bindings: Bindings) extends (Any => String):
  private val adapters = bindings.config.references.values.toVector

  def apply(v: Any): String = v match
    case null                           => "null"
    case o: AnyRef if adapters.nonEmpty && adapters.exists(_.referenceClass.isInstance(o)) => reference(o)
    case s: String                      => "\"" + s + "\""
    case d: Double                      => Numbers.formatDouble(d)
    case f: Float                       => Numbers.formatFloat(f)
    case Some(x)                        => s"Some(${apply(x)})"
    case None                           => "None"
    case j: Json                        => j.render
    case b: Array[Byte]                 => b.mkString("bytes[", ",", "]")
    case a: Array[?]                    => scala.collection.mutable.ArraySeq.make(a).iterator.map(apply).mkString("array[", ", ", "]")
    case o: java.util.Optional[?]       => if o.isPresent then s"Optional(${apply(o.get)})" else "Optional.empty"
    case d: java.math.BigDecimal        => Form.decimalText(d)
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

  /** A reference (8.4): `ref empty`, `ref <1234>` (the identity's last four characters) or, loaded, `ref <Class 1234>`. */
  private def reference(o: AnyRef): String =
    val a = adapters.find(_.referenceClass.isInstance(o)).get
    a.id(o) match
      case None => "ref empty"
      case Some(id) =>
        a.loaded(o) match
          case Some(t) if t != null => s"ref ${apply(t)}"
          case _                    => s"ref <${String.valueOf(Bindings.identityValue(id)).takeRight(4)}>"
