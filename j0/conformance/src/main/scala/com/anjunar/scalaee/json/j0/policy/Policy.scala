// A copy of Scala EE Property's policy pilot (pilots/src/main/scala/com/anjunar/scalaee/property/pilots/policy/Policy.scala,
// phase 6c, E-P64), taken for J0 (docs/ARCHITECTURE.md 21.1, scope 4) because the pilots are not published. Changed:
// the package; `ownerOf` is public; `mayWrite` added beside `mayRead`. The rule model is the pilot's, untouched.
package com.anjunar.scalaee.json.j0.policy

import scala.collection.mutable.ListBuffer

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.property.path.*
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel, PropertyResolver}
import com.anjunar.scalaee.reflection.{Reflection, Type, TypeToken}

// A Property Policy over canonical paths (docs/ARCHITECTURE.md 23.5; phase 6c pilot): a consumer above the engine, which
// decides which logical properties of which type an identity may read and write. Rules are keyed by one-step paths of
// the type they are written for and apply wherever an object of that type, or of a subtype, appears: a nested entity's
// rules are its own, a recursive reference needs nothing more, and the members every entity inherits are declared once,
// for their declaring class. Property stores no access information and evaluates no rule; the policy resolves all its
// paths when it is built, so that a wrong path fails at startup (R-P14).

/** Who asks. */
final case class Identity(name: String, userId: Long, admin: Boolean)

/** A rule: whether `identity` may access a property of an object whose owner, if the policy knows one, is `owner`. */
final class Rule(val name: String, test: (Identity, Option[Long]) => Boolean):
  def allows(identity: Identity, owner: Option[Long]): Boolean = test(identity, owner)
  override def toString: String = name

object Rule:
  val everyone: Rule = Rule("everyone", (_, _) => true)
  val admin: Rule    = Rule("admin", (i, _) => i.admin)
  /** The owner rule: the identity is the user the object belongs to, or an administrator. */
  val owner: Rule    = Rule("owner", (i, o) => i.admin || o.contains(i.userId))

enum Access:
  case Read, Write

final case class Grant(access: Access, path: PropertyPath[?, ?], rule: Rule)

/** Collects the grants of one `rules { … }` evaluation; created per evaluation. */
final class GrantBuilder:
  private val grants                        = ListBuffer.empty[Grant]
  private var ownerKey: Option[PropertyPath[?, ?]] = None
  def add(access: Access, c: Captured[?], rule: Rule): Unit = grants += Grant(access, c.path, rule)
  def owner(c: Captured[Long]): Unit                       = ownerKey = Some(c.path)
  def result(root: TypeToken[?]): TypeRules                = TypeRules(root, grants.toList, ownerKey)

/** The rules written for one type, as paths from it. */
final case class TypeRules(root: TypeToken[?], grants: List[Grant], owner: Option[PropertyPath[?, ?]])

/** The rules of `E`: `rules[User] { u => readable(u.nickName); writable(u.email, Rule.owner) }`. */
inline def rules[E](inline body: E => GrantBuilder ?=> Unit)(using root: TypeToken[E]): TypeRules =
  val builder = GrantBuilder()
  PathCapture.rooted1[E, GrantBuilder ?=> Unit](body)(using builder)
  builder.result(root)

// The operators: a holder's value type for holders, the member's type for plain members (23.3, the exact type check).
// `writable` on a holder takes the writable `Property` only, so `writable(u.score)` on a `ReadOnlyProperty` does not
// compile; a read-only plain member compiles and fails when the policy is built.
inline def readable[T](inline p: ReadOnlyProperty[T])(using b: GrantBuilder): Unit             = b.add(Access.Read, PathCapture.path[T](p), Rule.everyone)
inline def readable[T](inline p: ReadOnlyProperty[T], rule: Rule)(using b: GrantBuilder): Unit = b.add(Access.Read, PathCapture.path[T](p), rule)
inline def readable[V](inline p: V)(using b: GrantBuilder): Unit                               = b.add(Access.Read, PathCapture.path[V](p), Rule.everyone)
inline def readable[V](inline p: V, rule: Rule)(using b: GrantBuilder): Unit                   = b.add(Access.Read, PathCapture.path[V](p), rule)
inline def writable[T](inline p: Property[T])(using b: GrantBuilder): Unit                     = b.add(Access.Write, PathCapture.path[T](p), Rule.everyone)
inline def writable[T](inline p: Property[T], rule: Rule)(using b: GrantBuilder): Unit         = b.add(Access.Write, PathCapture.path[T](p), rule)
// Without these two, `writable(u.score)` would pick the overload for plain members and fail the exact type check with a
// message about types; with them, the message says what is wrong (phase 6c pilot).
inline def writable[T](inline p: ReadOnlyProperty[T])(using b: GrantBuilder): Unit =
  scala.compiletime.error("writable needs a writable Property; this holder is read-only (23.5)")
inline def writable[T](inline p: ReadOnlyProperty[T], rule: Rule)(using b: GrantBuilder): Unit =
  scala.compiletime.error("writable needs a writable Property; this holder is read-only (23.5)")
inline def writable[V](inline p: V)(using b: GrantBuilder): Unit                               = b.add(Access.Write, PathCapture.path[V](p), Rule.everyone)
inline def writable[V](inline p: V, rule: Rule)(using b: GrantBuilder): Unit                   = b.add(Access.Write, PathCapture.path[V](p), rule)
/** The member that says whom an object belongs to; objects nested in it belong to the same owner. */
inline def ownedBy(inline p: Property[Long])(using b: GrantBuilder): Unit                       = b.owner(PathCapture.path[Long](p))

/** One property's rules in one type. */
final case class Entry(typeName: String, property: String, read: Option[Rule], write: Option[Rule])

/** The outcome of a write through the policy. */
enum WriteResult:
  case Written
  case Denied(reason: String)

final class Policy private (
    resolver: PropertyResolver,
    entries: Map[(String, String), Entry],
    owners: Map[String, LogicalProperty[Any]]
):
  /** The entry for the property `name` of the class `model` describes: its own, or the first of its base types' (the
    * linearisation, starting with the class itself), so that a rule written for a base class applies to its subclasses.
    */
  def entry(model: PropertyModel[?], name: String): Option[Entry] =
    model.descriptor.baseTypes.iterator.flatMap(Policy.classKey).flatMap(k => entries.get((k, name))).nextOption()

  private def ownerProperty(model: PropertyModel[?]): Option[LogicalProperty[Any]] =
    model.descriptor.baseTypes.iterator.flatMap(Policy.classKey).flatMap(owners.get).nextOption()

  private def modelOf(value: Any): Option[PropertyModel[Any]] =
    if value == null then None
    else Reflection.registry.forClass(value.getClass).map(d => resolver.resolve(d).asInstanceOf[PropertyModel[Any]])

  def ownerOf(model: PropertyModel[Any], target: Any, outer: Option[Long]): Option[Long] =
    ownerProperty(model) match
      case Some(p) =>
        p match
          case s: LogicalProperty.Scalar[Any] => Some(s.get(target).asInstanceOf[Long])
          case p: LogicalProperty.Plain[Any]  => Some(p.get(target).asInstanceOf[Long])
          case _                              => outer
      case None => outer

  /** What `identity` may read of `root`, walked beside the object graph with the engine's models: no path per node. */
  def view(identity: Identity, root: AnyRef): String =
    def value(v: Any, owner: Option[Long], depth: Int): String = v match
      case null      => "null"
      case s: String => "\"" + s + "\""
      case other =>
        modelOf(other) match
          case Some(m) if depth < 8 => obj(m, other, owner, depth + 1)
          case Some(_)              => "…"
          case None                 => other.toString

    def obj(model: PropertyModel[Any], target: Any, outer: Option[Long], depth: Int): String =
      val owner = ownerOf(model, target, outer)
      val fields = model.properties.flatMap { p =>
        entry(model, p.name).flatMap(_.read) match
          case Some(rule) if rule.allows(identity, owner) =>
            val shown = p match
              case s: LogicalProperty.Scalar[Any] => value(s.get(target), owner, depth)
              case l: LogicalProperty.ListOf[Any] => l.instance(target).iterator.map(value(_, owner, depth)).mkString("[", ",", "]")
              case s: LogicalProperty.SetOf[Any]  => s.instance(target).iterator.map(value(_, owner, depth)).toSeq.sorted.mkString("[", ",", "]")
              case m: LogicalProperty.MapOf[Any]  => m.instance(target).iterator.map((k, v) => s"$k:${value(v, owner, depth)}").mkString("{", ",", "}")
              case p: LogicalProperty.Plain[Any]  => value(p.get(target), owner, depth)
            Some(s"${p.name}:$shown")
          case _ => None
      }
      fields.mkString("{", ",", "}")

    modelOf(root).map(m => obj(m, root, None, 0)).getOrElse(root.toString)

  /** Writes `value` to the scalar or plain property `name` of `target`, if `identity` may; `owner` as for reads. */
  def write(identity: Identity, target: AnyRef, name: String, value: Any, outer: Option[Long] = None): WriteResult =
    val model = modelOf(target).get
    val owner = ownerOf(model, target, outer)
    (model.property(name), entry(model, name).flatMap(_.write)) match
      case (None, _)       => WriteResult.Denied(s"no property $name")
      case (Some(_), None) => WriteResult.Denied(s"$name has no write rule")
      case (Some(p), Some(rule)) =>
        if !rule.allows(identity, owner) then WriteResult.Denied(s"$name: rule ${rule.name} denies ${identity.name}")
        else
          p match
            case s: LogicalProperty.Scalar[Any] => s.set(target, value); WriteResult.Written
            case p: LogicalProperty.Plain[Any]  => p.set(target, value); WriteResult.Written
            case other                          => WriteResult.Denied(s"$name is a ${other.kindName} property, written element by element")

  /** May `identity` read the property of `model` named `name`, for an object owned by `owner`? */
  def mayRead(identity: Identity, model: PropertyModel[?], name: String, owner: Option[Long] = None): Boolean =
    entry(model, name).flatMap(_.read).exists(_.allows(identity, owner))

  /** May `identity` write the property of `model` named `name`, for an object owned by `owner`? (J0) */
  def mayWrite(identity: Identity, model: PropertyModel[?], name: String, owner: Option[Long] = None): Boolean =
    entry(model, name).flatMap(_.write).exists(_.allows(identity, owner))

  /** One line per entry, sorted, for the log. */
  def describe: String =
    entries.values.toSeq.sortBy(e => (e.typeName, e.property)).map { e =>
      s"${e.typeName}.${e.property}: read ${e.read.fold("-")(_.name)}, write ${e.write.fold("-")(_.name)}"
    }.mkString("\n") + owners.keys.toSeq.sorted.map(k => s"\nowner of ${k.split('/').last.stripSuffix("#")}: ${owners(k).name}").mkString

object Policy:
  /** The key of the class a type names; `None` for types without a class. */
  def classKey(t: Type): Option[String] = t match
    case Type.Class(sym)                  => Some(sym.value)
    case Type.Applied(Type.Class(sym), _) => Some(sym.value)
    case Type.Annotated(u, _)             => classKey(u)
    case _                                => None

  /** Resolves every path; a path that does not resolve, is longer than one step or is written but not writable fails
    * here, at startup (23.5).
    */
  def build(resolver: PropertyResolver, sections: TypeRules*): Policy =
    val entries = scala.collection.mutable.LinkedHashMap.empty[(String, String), Entry]
    val owners  = scala.collection.mutable.LinkedHashMap.empty[String, LogicalProperty[Any]]
    for section <- sections do
      val key      = classKey(section.root.tpe).getOrElse(throw IllegalArgumentException(s"${section.root.tpe.show} names no class"))
      val typeName = section.root.tpe.show
      def single(path: PropertyPath[?, ?]): LogicalProperty[Any] =
        val resolved = resolver.resolve(path)
        if path.steps.size != 1 then
          throw IllegalArgumentException(s"${path.render}: a type's rules are paths of one step; the type of a nested object has rules of its own (23.5)")
        resolved.steps.head.property.get.asInstanceOf[LogicalProperty[Any]]
      for grant <- section.grants do
        val p = single(grant.path)
        if grant.access == Access.Write && !p.isWritable then
          throw IllegalArgumentException(s"${grant.path.render} is not writable: ${p.reason}")
        val old = entries.getOrElse((key, p.name), Entry(typeName, p.name, None, None))
        entries((key, p.name)) = grant.access match
          case Access.Read  => old.copy(read = Some(grant.rule))
          case Access.Write => old.copy(write = Some(grant.rule))
      for o <- section.owner do owners(key) = single(o)
    new Policy(resolver, entries.toMap, owners.toMap)
