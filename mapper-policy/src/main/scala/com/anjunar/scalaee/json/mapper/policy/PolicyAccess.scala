package com.anjunar.scalaee.json.mapper.policy

import scala.concurrent.Future

import com.anjunar.scalaee.json.mapper.{JsonMapper, Reach, View}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, Found, ObjectAccess, ObjectState}
import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.property.policy.{Bounds, Mode, ObjectDecisions, Policy, PolicySession, State}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel}
import com.anjunar.scalaee.reflection.{Type, TypeToken}

// scala-ee-json-mapper-policy (docs/ARCHITECTURE.md 11.6; the policy's docs/policy/ARCHITECTURE.md 11.2): the Property
// Policy as the mapper's access control.

/** The mapper's access control on one policy session: one caller, one request (11.6, PP 11.2). `root` and `nested` hand
  * on to the session's methods of the same names, `ObjectState` becomes the policy's `State`; `mayRead` and `mayWrite`
  * are the session's decisions. The backend's mapper is `mapper.withAccess(PolicyAccess(session, mapper))`, or the CDI
  * bean with a request-scoped bean of this class behind `AccessControl`'s client proxy (16.3).
  *
  * **Facts.** A decision never loads (PP 7). Before a call the glue prepares what the call reaches: `prepare(root, view,
  * Mode.Read)` before `write`, `Mode.Input` before `prepare` or `merge`; the bounds come from the mapper's bindings, the
  * view, its narrowings and the `@JsonAlways` properties (11.6, point 3). On Node.js, with asynchronous loaders,
  * `prepareAsync` and an await. The objects the resolver finds during a merge are prepared by `found`, one `prepare` per
  * reach, in the mapper's turn after each round (11.6, point 2); this needs synchronous loaders. A document that only
  * creates objects needs no facts: `managed` and `asks` are no on an object being created, without a fact (PP 8.2).
  *
  * **Startup.** [[PolicyAccess.check]] compares the classes the mapper binds with the policy's coverage, and the two
  * resolvers (11.3, row 8, and 11.6, point 7).
  */
final class PolicyAccess private (val session: PolicySession, mapper: JsonMapper) extends AccessControl:

  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess =
    new PolicyAccess.Decisions(session.root(target, model, PolicyAccess.state(state)))

  /** The objects of one round of the resolver, prepared for a merge: grouped by what the call reaches below their places,
    * in the order the round met them.
    */
  override def found(objects: Seq[Found]): Unit =
    val groups = scala.collection.mutable.LinkedHashMap.empty[Reach, Vector[AnyRef]]
    objects.foreach(f => groups.updateWith(f.reach)(g => Some(g.getOrElse(Vector.empty) :+ f.value)))
    groups.foreach((reach, values) => session.prepare(values, PolicyAccess.bounds(reach), Mode.Input, State.Existing))

  /** Loads the facts that a call with `view` on `root` needs (PP 7.2): `Mode.Read` for `write`, `Mode.Input` for a merge.
    * `root` is an object, or a collection of them (a page).
    */
  def prepare[T](root: Any, view: View[T], mode: Mode)(using t: TypeToken[T]): Unit =
    session.prepare(root, PolicyAccess.bounds(mapper.reach(t.tpe, view)), mode, State.Existing)

  /** As `prepare`, for glue that learns its types at run time; `null` for the view that selects everything. */
  def prepare(root: Any, tpe: Type, view: View[?] | Null, mode: Mode): Unit =
    session.prepare(root, PolicyAccess.bounds(mapper.reach(tpe, view)), mode, State.Existing)

  /** As `prepare`, with loaders of either kind (PP 7.4): on Node.js the glue awaits the future before the call. */
  def prepareAsync[T](root: Any, view: View[T], mode: Mode)(using t: TypeToken[T]): Future[Unit] =
    session.prepareAsync(root, PolicyAccess.bounds(mapper.reach(t.tpe, view)), mode, State.Existing)

  override def toString: String = "PolicyAccess"

object PolicyAccess:
  def apply(session: PolicySession, mapper: JsonMapper): PolicyAccess = new PolicyAccess(session, mapper)

  /** The startup check of 11.3, row 8, and 11.6, point 7: mapper and policy use one property resolver, since decisions are kept
    * per property of the engine that resolved it (PP 11.2); and every class the mapper has bound is covered by the
    * policy, so that nothing is refused by omission without a report (PP 5.7, R-J6). Call it after `mapper.preload`.
    * An `IllegalStateException` names the two resolvers, or lists every class outside the policy with the policy's reason.
    */
  def check(policy: Policy[?, ?], mapper: JsonMapper): Unit =
    if !(policy.resolver eq mapper.properties) then
      throw IllegalStateException(
        "the mapper and the policy were built with different property resolvers; give both the same one " +
          "(docs/ARCHITECTURE.md 11.6, point 7)"
      )
    val uncovered = policy.coverage(mapper.boundClasses)
    if uncovered.nonEmpty then
      throw IllegalStateException(
        uncovered.map(u => s"${u.cls.name}: ${u.reason}").mkString(
          "the mapper binds classes outside the policy (docs/ARCHITECTURE.md 11.6, PP 5.7): ", "; ", "")
      )

  /** The policy's bounds for a reach of the mapper (11.6, point 3): one path per path of the reach, member steps only;
    * collections are transparent in both.
    */
  def bounds(reach: Reach): Bounds =
    if reach.everything then Bounds.everything
    else
      val root = new TypeToken[Any](reach.root)
      Bounds(reach.paths.map(p => PropertyPath.fromSteps(root, p.map(PathStep.Member(_))*))*)

  private[policy] def state(s: ObjectState): State = s match
    case ObjectState.Existing => State.Existing
    case ObjectState.New      => State.New

  /** One object's decisions as the mapper's `ObjectAccess` (11.1). */
  private final class Decisions(d: ObjectDecisions) extends ObjectAccess:
    def mayRead(property: LogicalProperty[?]): Boolean  = d.mayRead(property)
    def mayWrite(property: LogicalProperty[?]): Boolean = d.mayWrite(property)
    def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess =
      new Decisions(d.nested(property, value, model, PolicyAccess.state(state)))
