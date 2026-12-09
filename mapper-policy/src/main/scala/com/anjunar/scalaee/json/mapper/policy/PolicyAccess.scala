package com.anjunar.scalaee.json.mapper.policy

import scala.concurrent.Future

import com.anjunar.scalaee.json.mapper.{JsonMapper, Reach, View}
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, CallKind, Found, ObjectAccess, ObjectState}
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
  * **Facts.** A decision never loads (PP 7). Before a call, what the call reaches is prepared: `Mode.Read` before
  * `write`, `Mode.Input` before `prepare` or `merge`; the bounds come from the mapper's bindings, the view, its
  * narrowings and the `@JsonAlways` properties (11.6, point 3). Since 1.1 the mapper does it itself, in its turn before
  * the call (`prepare(root, reach, call)`, 11.6, point 9); a glue's own `prepare(root, view, mode)` beforehand, as in
  * 1.0, is not needed and costs a second walk that loads nothing. On Node.js, with asynchronous loaders, the glue awaits
  * `mapper.prepareAsync` before the call. The objects the resolver finds during a merge are prepared by `found`, one
  * `prepare` per reach, in the mapper's turn after each round (11.6, point 2); this needs synchronous loaders. A document
  * that only creates objects needs no facts: `managed` and `asks` are no on an object being created, without a fact
  * (PP 8.2). A reach without a property, a string's, a JSON tree's or a value's with a codec of its own, needs none
  * either, and is not taken to the session at all (since 1.1, the stack move's F-C4-14): a request whose answer is such
  * a value, a 404's problem, needs no caller for it.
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
    groups.foreach((reach, values) => if PolicyAccess.asks(reach) then session.prepare(values, PolicyAccess.bounds(reach), Mode.Input, State.Existing))

  /** The mapper's turn before a call (11.6, point 9; since 1.1): the session's `prepare` on the call's root within its
    * reach, `Mode.Read` and `State.Existing` for a write, `Mode.Input` for a merge, and `Mode.Input` with `State.New` for
    * a merge into a target declared new. A creation without a target loads nothing: an object being created asks no
    * fact (PP 8.2), and the objects its document names are prepared by `found`. With asynchronous loaders the glue
    * awaits `prepareAsync` first; this one then finds nothing open, and fails as the session's `prepare` does where
    * something still is. A reach without a property is not taken to the session (F-C4-14).
    */
  override def prepare(root: Any, reach: Reach, call: CallKind): Unit =
    if root != null && PolicyAccess.asks(reach) then
      session.prepare(root, PolicyAccess.bounds(reach), PolicyAccess.modeOf(call), PolicyAccess.stateOf(call))

  /** As `prepare`, with loaders of either kind (PP 7.4): the session's `prepareAsync`. Its failure is the session's or the
    * loader's own exception.
    */
  override def prepareAsync(root: Any, reach: Reach, call: CallKind): Future[Unit] =
    if root == null || !PolicyAccess.asks(reach) then Future.unit
    else session.prepareAsync(root, PolicyAccess.bounds(reach), PolicyAccess.modeOf(call), PolicyAccess.stateOf(call))

  /** Always: whether the session's loaders answer through a `Future` is not known here. With synchronous loaders the
    * future of `prepareAsync` is completed when it is returned.
    */
  override def preparesAsync: Boolean = true

  /** Loads the facts that a call with `view` on `root` needs (PP 7.2): `Mode.Read` for `write`, `Mode.Input` for a merge.
    * `root` is an object, or a collection of them (a page).
    */
  def prepare[T](root: Any, view: View[T], mode: Mode)(using t: TypeToken[T]): Unit = prepare(root, t.tpe, view, mode)

  /** As `prepare`, for glue that learns its types at run time; `null` for the view that selects everything. */
  def prepare(root: Any, tpe: Type, view: View[?] | Null, mode: Mode): Unit =
    val reach = mapper.reach(tpe, view)
    if PolicyAccess.asks(reach) then session.prepare(root, PolicyAccess.bounds(reach), mode, State.Existing)

  /** As `prepare`, with loaders of either kind (PP 7.4): on Node.js the glue awaits the future before the call. */
  def prepareAsync[T](root: Any, view: View[T], mode: Mode)(using t: TypeToken[T]): Future[Unit] =
    val reach = mapper.reach(t.tpe, view)
    if PolicyAccess.asks(reach) then session.prepareAsync(root, PolicyAccess.bounds(reach), mode, State.Existing) else Future.unit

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

  /** Whether a reach asks the session anything (F-C4-14): one without a property, a string's, a JSON tree's or a value's
    * with a codec of its own, selects no property the policy could rule, so `prepare` would walk nothing and load
    * nothing; the session, and with it the request's caller, is not needed for it.
    */
  private def asks(reach: Reach): Boolean = reach.everything || reach.paths.nonEmpty

  private[policy] def state(s: ObjectState): State = s match
    case ObjectState.Existing => State.Existing
    case ObjectState.New      => State.New

  private def modeOf(call: CallKind): Mode = if call == CallKind.Write then Mode.Read else Mode.Input

  private def stateOf(call: CallKind): State = if call == CallKind.Create then State.New else State.Existing

  /** One object's decisions as the mapper's `ObjectAccess` (11.1). */
  private final class Decisions(d: ObjectDecisions) extends ObjectAccess:
    def mayRead(property: LogicalProperty[?]): Boolean  = d.mayRead(property)
    def mayWrite(property: LogicalProperty[?]): Boolean = d.mayWrite(property)
    def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess =
      new Decisions(d.nested(property, value, model, PolicyAccess.state(state)))
