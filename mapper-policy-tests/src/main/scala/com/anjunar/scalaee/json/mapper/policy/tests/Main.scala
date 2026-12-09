package com.anjunar.scalaee.json.mapper.policy.tests

import scala.collection.mutable
import scala.concurrent.{Future, Promise}
import scala.util.{Failure, Success}

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{InputRules, JsonMapper, JsonMappingException, MergeOptions, PreparedChange, Reach, View, WriteOptions}
import com.anjunar.scalaee.json.mapper.policy.PolicyAccess
import com.anjunar.scalaee.json.mapper.policy.tests.model.*
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, CallKind, EntityResolver, Found, ObjectAccess, ObjectState, ReferenceRequest, Resolution}
import com.anjunar.scalaee.property.path.{each, PropertyPath}
import com.anjunar.scalaee.property.policy.{AsyncFactLoader, Bounds, Condition, Fact, FactLoader, FactNotLoaded, Mode, ObjectDecisions, OnMissing, PolicyException, PolicySession, PropertyAccess, Sharing, SharingKey, State}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel, PropertyResolver}
import com.anjunar.scalaee.reflection.{Reflection, TypeToken}

/** The policy bridge's conformance program (docs/ARCHITECTURE.md 11.6, 21.3, A-J11): the mapper with a real Property
  * Policy. One section per scenario, `=== <name>` and its log; `policyConformanceCheck` compares each section with
  * `mapper-policy-tests/golden/<name>.log` on HotSpot, in a native image and on Node.js after `fastLinkJS` and
  * `fullLinkJS`. The log is ASCII; a line with `FAIL` is an expectation that was not met.
  */
object Main:

  def main(args: Array[String]): Unit =
    startup()
    reach()
    writing()
    merging()
    rounds()
    holders()
    ruleClasses()
    prepared()

  // -------------------------------------------------------------------------------------------------------------------
  // Helpers

  private def ascii(s: String): String =
    val b = new java.lang.StringBuilder
    var i = 0
    while i < s.length do
      val c = s.charAt(i)
      if c >= ' ' && c < 0x7f then b.append(c)
      else b.append("\\u").append(Integer.toHexString(c | 0x10000).substring(1))
      i += 1
    b.toString

  private def line(s: String): Unit                   = s.split("\n", -1).foreach(l => println(ascii(l)))
  private def check(label: String, ok: Boolean): Unit = line((if ok then "ok   " else "FAIL ") + label)
  private def section(name: String)(body: => Unit): Unit =
    println(s"=== $name")
    try body
    catch case e: Throwable => line(s"FAIL exception ${e.getClass.getName}: ${e.getMessage}")

  private def j(s: String): Json = Json.parse(s.replace('\'', '"'))

  private def show(pc: PreparedChange[?]): Unit =
    pc.problems.all.foreach(p => line(s"  problem ${p.pathText} ${p.code}"))
    pc.notes.foreach(n => line(s"  note ${n.pathText} ${n.code}"))
    pc.changes.foreach(c => line(s"  change $c"))
    if pc.problems.all.isEmpty && pc.notes.isEmpty && pc.changes.isEmpty then line("  nothing")

  // -------------------------------------------------------------------------------------------------------------------
  // The world: one engine resolver for mapper and policy (11.6, point 7), the stored users and posts, the sharings.

  private val properties = new PropertyResolver
  private val policy     = Rules.build(properties)

  private def user(id: String, nick: String, email: String, password: String): User =
    val u = User()
    u.id.set(id); u.nickName.set(nick); u.email.set(email); u.password.set(password)
    val p = Profile()
    p.motto.set(s"motto of $nick"); p.city.set(s"city of $nick")
    u.profile.set(p)
    u

  private val ann = user("u1", "ann", "ann@example.org", "s3cret")
  private val bob = user("u2", "bob", "bob@example.org", "b0b")
  private val cid = user("u3", "cid", "cid@example.org", "c1d")
  private val users = Map("u1" -> ann, "u2" -> bob, "u3" -> cid)

  private def post(): Post =
    val p = Post()
    p.id.set("p1"); p.version.set(3L); p.author.set(ann); p.title.set("Hello")
    val c1 = Comment(); c1.id.set("c1"); c1.text.set("first")
    val c2 = Comment(); c2.id.set("c2"); c2.text.set("second")
    p.comments.setAll(Seq(c1, c2))
    p

  /** Ann shares her nick name with Bob only, and her motto with everybody who has a principal; Bob decided nothing. */
  private val sharings: Map[SharingKey[String], Sharing[String]] = Map(
    SharingKey("u1", "nickName") -> Sharing(false, Set("u2")),
    SharingKey("u1", "motto")    -> Sharing(true, Set.empty)
  )

  /** The questions each loader call received, sorted. */
  private val loads = mutable.ArrayBuffer.empty[String]
  private val store: FactLoader[SharingKey[String], Sharing[String]] = (questions: Set[SharingKey[String]]) =>
    loads += questions.toVector.map(k => s"${k.owner}/${k.setting}").sorted.mkString("[", ", ", "]")
    sharings.filter((k, _) => questions.contains(k))

  private def loaded(): String =
    val s = if loads.isEmpty then "no load" else loads.mkString("loads ", " ", "")
    loads.clear()
    s

  /** Users by identity, or refused; a held object is itself; a comment or post that is not held is new. */
  private val resolver: EntityResolver = (requests: Seq[ReferenceRequest]) =>
    requests.map { r =>
      r.held match
        case Some(h) => Resolution.Existing(h)
        case None if r.actual.runtimeClass eq classOf[User] =>
          users.get(String.valueOf(r.id)).fold(Resolution.Refused("no such user"))(Resolution.Existing(_))
        case None => Resolution.New
    }

  private val base: JsonMapper = JsonMapper.builder.access(AccessControl.permitAll).properties(properties).resolver(resolver).build()

  private val anonymous     = Caller("anonymous", None)
  private val asAnn         = Caller("ann", Some("u1"))
  private val asBob         = Caller("bob", Some("u2"))
  private val asCid         = Caller("cid", Some("u3"))
  private val administrator = Caller("administrator", None, admin = true)

  private final class Call(val caller: Caller):
    val session: PolicySession = policy.session(caller).using(Access.sharing, store)
    val access: PolicyAccess   = PolicyAccess(session, base)
    val mapper: JsonMapper     = base.withAccess(access)

  // -------------------------------------------------------------------------------------------------------------------
  // Scenarios

  private def startup(): Unit = section("policy-startup") {
    line("the compiled policy:")
    policy.describe.split("\n").foreach(l => line("  " + l))
    base.preload(Reflection.of[User], Reflection.of[Post])
    line(s"bound: ${base.boundClasses.map(_.name).mkString(", ")}")
    PolicyAccess.check(policy, base)
    line("covered: every bound class has a section")
    val other = JsonMapper.builder.access(AccessControl.permitAll).properties(properties).build()
    other.preload(Reflection.of[User], Reflection.of[Secret])
    try
      PolicyAccess.check(policy, other)
      line("FAIL a bound class outside the policy passed")
    catch case e: IllegalStateException => line(e.getMessage)
    val own = JsonMapper.builder.access(AccessControl.permitAll).properties(new PropertyResolver).build()
    own.preload(Reflection.of[User])
    try
      PolicyAccess.check(policy, own)
      line("FAIL a mapper with a resolver of its own passed")
    catch case e: IllegalStateException => line(e.getMessage)
    try
      val _ = com.anjunar.scalaee.property.policy.Policy.build(properties, Access)(Rules.users, Rules.users)
      line("FAIL two sections for one type built")
    catch case e: PolicyException => line(s"a policy that cannot be built: ${e.problems.size} problem(s)")
  }

  private def reach(): Unit = section("policy-reach") {
    for (label, r) <- Seq(
           "everything of a user"             -> base.reach[User](View.all[User]),
           "a post's title"                   -> base.reach[Post](View[Post](_.title)),
           "its author's nick and its texts" -> base.reach[Post](View[Post](_.author.get.nickName, _.comments.each.text)),
           "a page of posts, titles"          -> base.reach(summon[TypeToken[Vector[Post]]].tpe, View[Post](_.title))
         )
    do
      line(s"$label: $r")
      line(s"  bounds: ${PolicyAccess.bounds(r)}")
  }

  private def writing(): Unit = section("policy-write") {
    for c <- Seq(anonymous, asAnn, asBob, asCid, administrator) do
      val call = Call(c)
      call.access.prepare(ann, View.all[User], Mode.Read)
      line(s"${c.name}: ${loaded()}")
      line(s"  ${call.mapper.write(ann).render}")
    val call = Call(asBob)
    line(s"without the glue's prepare, bob, the mapper's own turn before the call (11.6, point 9): ${
        try
          val out = call.mapper.write(ann).render
          s"${loaded()}\n  $out"
        catch case e: FactNotLoaded => s"FactNotLoaded ${e.fact} for ${e.property}"
      }")
    val bare = Call(asBob)
    val noTurn = new AccessControl:
      def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = bare.access.root(target, model, state)
    line(s"an access control without that turn, bob: ${
        try base.withAccess(noTurn).write(ann).render
        catch case e: FactNotLoaded => s"FactNotLoaded ${e.fact} for ${e.property}"
      }")
  }

  private def merging(): Unit = section("policy-merge") {
    val doc = j("{'id':'u1','nickName':'ann2','email':'ann@new.org','role':'admin','password':'n3w'}")
    for (c, rules) <- Seq(asAnn -> InputRules.lenient, asAnn -> InputRules.strict, asBob -> InputRules.lenient,
                          asBob -> InputRules.strict, administrator -> InputRules.lenient) do
      val call = Call(c)
      call.access.prepare(ann, View.all[User], Mode.Input)
      line(s"${c.name}, ${if rules eq InputRules.strict then "strict" else "lenient"}, ${loaded()}:")
      show(call.mapper.prepare(doc, ann, View.all[User], MergeOptions.default.withRules(rules)))
    line("ann sends her password unchanged: it is planned, its value before undisclosed (Q-J18)")
    val call = Call(asAnn)
    call.access.prepare(ann, View.all[User], Mode.Input)
    val same = call.mapper.prepare(j("{'id':'u1','password':'s3cret'}"), ann)
    show(same)
    check("the plan does not show the stored password", same.changes.forall(c => !String.valueOf(c.before).contains("s3cret")))
    val _ = same.apply()
    check("applied, the password is what she sent", ann.password.get == "s3cret")
    line("an anonymous caller registers:")
    val reg = Call(anonymous).mapper.prepareNew[User](j("{'id':'u9','nickName':'neo','password':'pw','role':'admin','profile':{'motto':'m','city':'c'}}"))
    show(reg)
    val created = reg.apply().target
    line(s"  created: ${created.id.get} ${created.nickName.get}, password set: ${created.password.get == "pw"}, role ${created.role.get}")
  }

  private def rounds(): Unit = section("policy-rounds") {
    val doc = j("{'id':'p2','title':'Second','author':{'id':'u2','nickName':'bob2'},'comments':[{'id':'c9','text':'hi'}]}")
    line("ann writes a post whose author is bob, found by the resolver:")
    val call = Call(asAnn)
    val spy = new AccessControl:
      def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = call.access.root(target, model, state)
      override def found(objects: Seq[Found]): Unit =
        objects.foreach(f => line(s"  turn after the round: $f, reach ${f.reach}"))
        call.access.found(objects)
    val pc = base.withAccess(spy).prepareNew[Post](doc)
    line(s"  rounds ${pc.rounds}, ${loaded()}")
    show(pc)
    line("the same without the turn after the round (11.6, point 2):")
    val blind = Call(asAnn)
    val noTurn = new AccessControl:
      def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = blind.access.root(target, model, state)
    line(s"  ${
        try
          show(base.withAccess(noTurn).prepareNew[Post](doc))
          "no failure"
        catch case e: FactNotLoaded => s"FactNotLoaded ${e.fact} for ${e.property}"
      }")
    line("an unknown author is refused before any fact is asked:")
    val refused = Call(asAnn).mapper.prepareNew[Post](j("{'id':'p3','title':'Third','author':{'id':'u7'}}"))
    line(s"  ${loaded()}")
    show(refused)
  }

  private def holders(): Unit = section("policy-holder") {
    val edit = j("{'id':'p1','comments':[{'id':'c1','text':'edited'},{'id':'c2','text':'second'}]}")
    for c <- Seq(administrator, asAnn, asBob) do
      val p    = post()
      val call = Call(c)
      call.access.prepare(p, View.all[Post], Mode.Input)
      line(s"${c.name} edits the first comment of ann's post, ${loaded()}:")
      show(call.mapper.prepare(edit, p))
    line("ann adds a comment:")
    val p    = post()
    val call = Call(asAnn)
    call.access.prepare(p, View.all[Post], Mode.Input)
    show(call.mapper.prepare(j("{'id':'p1','comments':[{'id':'c1','text':'first'},{'id':'c2','text':'second'},{'id':'c3','text':'third'}]}"), p))
    line("ann writes the post for bob, who sees her nick name, and for cid, who does not:")
    for c <- Seq(asBob, asCid) do
      val call = Call(c)
      call.access.prepare(post(), View[Post](_.title, _.author.get.nickName), Mode.Read)
      line(s"  ${c.name}, ${loaded()}: ${call.mapper.write(post(), View[Post](_.title, _.author.get.nickName)).render}")
  }

  /** J5b's acceptance (21.2): the application's rule classes, expressed in the policy, asked through the mapper. Per
    * caller, what `write` gives of a stored rulebook, and what a document that sets every property does to a stored one
    * and to one being created: taken, `denied` (readable, not writable) or `unknown-property` (neither).
    */
  private def ruleClasses(): Unit = section("policy-rules") {
    def book(): Rulebook =
      val b = Rulebook()
      b.ownerId.set("u1")
      b
    val names = base.write(book()) match
      case o: Json.Obj => o.keys.filter(_ != "ownerId").toVector
      case other       => Vector(s"FAIL not an object: $other")
    val doc = Json.parse(names.map(n => s"\"$n\":\"x\"").mkString("{", ",", "}"))
    val operatorCaller = Caller("operator", None, admin = true, operator = true)
    def outcome(pc: PreparedChange[?]): String =
      val noted = pc.notes.map(n => String.valueOf(n.path.last) -> n.code).toMap
      val codes = names.map(n => noted.getOrElse(n, "taken"))
      Seq("taken", "denied", "unknown-property")
        .map(c => s"$c: ${names.zip(codes).collect { case (n, `c`) => n }.mkString(", ")}")
        .mkString("\n    ")
    for c <- Seq(anonymous, asBob, asAnn, administrator, operatorCaller) do
      val stored = book()
      val call   = Call(c)
      call.access.prepare(stored, View.all[Rulebook], Mode.Input)
      line(s"${c.name}:")
      val read = call.mapper.write(stored) match
        case o: Json.Obj => o.keys.mkString(", ")
        case other       => s"FAIL $other"
      line(s"  reads: $read")
      line(s"  stored:\n    ${outcome(call.mapper.prepare(doc, stored))}")
      line(s"  new:\n    ${outcome(call.mapper.prepareNew[Rulebook](doc))}")
    line("MailTemplateStoredRule, a rule that reads the object:")
    for builtIn <- Seq(false, true) do
      val t = MailTemplate(); t.builtIn.set(builtIn); t.subject.set("Welcome")
      line(s"  built in $builtIn, to bob: ${Call(asBob).mapper.write(t).render}; to the administrator: ${Call(administrator).mapper.write(t).render}")
    line(s"  being created, the administrator writes: ${
        val pc = Call(administrator).mapper.prepareNew[MailTemplate](j("{'subject':'Hi'}"))
        if pc.notes.isEmpty && pc.problems.all.isEmpty then "taken" else (pc.notes.map(_.code) ++ pc.problems.all.map(_.code)).mkString(", ")
      }")
  }

  /** Since 1.1 (11.6, point 9; Property's XR-PP-C2): the mapper prepares each call itself, in the access control's turn
    * before it, so that no glue writes `prepare`; where the loaders answer through a `Future` (Node.js), the glue awaits
    * `mapper.prepareAsync` first. An asynchronous loader is played by promises completed by hand, so the log is the same
    * on every target.
    */
  private def prepared(): Unit = section("policy-prepare") {
    def named(root: Any): String = root match
      case null           => "no root"
      case u: User        => s"user ${u.id.get}"
      case p: Post        => s"post ${p.id.get}"
      case s: Iterable[?] => s"a page of ${s.size}"
      case other          => String.valueOf(other)
    def settled(f: Future[Unit]): String = f.value match
      case None             => "not completed"
      case Some(Success(_)) => "completed"
      case Some(Failure(e)) => s"failed, ${e.getClass.getName}: ${e.getMessage}"

    line("the turn before each call, as an access control sees it, and what the bridge loads in it:")
    val seen = Call(asBob)
    val spy = new AccessControl:
      def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = seen.access.root(target, model, state)
      override def prepare(root: Any, reach: Reach, call: CallKind): Unit =
        line(s"  $call, ${named(root)}, $reach")
        seen.access.prepare(root, reach, call)
    val spied = base.withAccess(spy)
    def turn(body: => Any): Unit =
      val _ = body
      line(s"    ${loaded()}")
    turn(spied.write(ann))
    turn(spied.write(post(), View[Post](_.title, _.author.get.nickName)))
    turn(spied.write(Vector(post(), post()), summon[TypeToken[Vector[Post]]].tpe, View[Post](_.title), WriteOptions.default))
    turn(spied.prepare(j("{'id':'u2','nickName':'bob2'}"), bob))
    turn(spied.prepareNew[Post](j("{'id':'p5','title':'Fifth'}")))
    val fresh = Post(); fresh.id.set("p6")
    turn(spied.prepare(j("{'title':'Sixth'}"), fresh, View.all[Post], MergeOptions.newTarget))
    turn(spied.prepare(spied.patch[User](j("{'nickName':'bob3'}"), View[User](_.nickName)), bob))
    line(s"  the snapshots of track: ${spied.track(ann, View.all[User]).changes.render}")

    line("a glue that prepares first, as in 1.0:")
    val glued = Call(asBob)
    glued.access.prepare(ann, View.all[User], Mode.Read)
    line(s"  its prepare: ${loaded()}")
    line(s"  then the call: ${glued.mapper.write(ann).render}, ${loaded()}")

    line("prepareAsync with synchronous loaders, as on the JVM:")
    val sync = Call(asBob)
    line(s"  preparesAsync: ${sync.mapper.preparesAsync}; with permitAll: ${base.preparesAsync}")
    val now = sync.mapper.prepareAsync(ann, View.all[User], CallKind.Write)
    line(s"  when returned: ${settled(now)}, ${loaded()}")
    line(s"  then the call: ${sync.mapper.write(ann).render}, ${loaded()}")
    line(s"  with permitAll: ${settled(base.prepareAsync(ann, View.all[User], CallKind.Write))}")
    line(s"  a creation: ${settled(sync.mapper.prepareAsync(null, summon[TypeToken[User]].tpe, null, CallKind.Create))}, ${loaded()}")
    line(s"  a view of another class: ${settled(sync.mapper.prepareAsync(ann, summon[TypeToken[User]].tpe, View[Post](_.title), CallKind.Write))}")

    line("prepareAsync with an asynchronous loader, as on Node.js:")
    val answers = mutable.ArrayBuffer.empty[(Set[SharingKey[String]], Promise[Map[SharingKey[String], Sharing[String]]])]
    val later: AsyncFactLoader[SharingKey[String], Sharing[String]] = (questions: Set[SharingKey[String]]) =>
      loads += questions.toVector.map(k => s"${k.owner}/${k.setting}").sorted.mkString("[", ", ", "]")
      val p = Promise[Map[SharingKey[String], Sharing[String]]]()
      answers += questions -> p
      p.future
    val async  = base.withAccess(PolicyAccess(policy.session(asBob).using(Access.sharing, later), base))
    val merged = async.prepareAsync(ann, View.all[User], CallKind.Merge)
    line(s"  for a merge, when returned: ${settled(merged)}, ${loaded()}")
    line(s"  the call before the answer: ${
        try async.prepare(j("{'id':'u1','nickName':'ann3'}"), ann).changes.mkString(", ")
        catch case e: IllegalStateException => s"IllegalStateException: ${e.getMessage}"
      }")
    answers.foreach((questions, p) => p.success(sharings.filter((k, _) => questions.contains(k))))
    line(s"  answered: ${settled(merged)}")
    val pc = async.prepare(j("{'id':'u1','nickName':'ann3'}"), ann)
    line(s"  then the call, ${loaded()}:")
    show(pc)
    val failing: AsyncFactLoader[SharingKey[String], Sharing[String]] =
      (_: Set[SharingKey[String]]) => Future.failed(IllegalStateException("the store is down"))
    val down = base.withAccess(PolicyAccess(policy.session(asBob).using(Access.sharing, failing), base))
    line(s"  a loader that fails: ${settled(down.prepareAsync(ann, View.all[User], CallKind.Write))}")

    line("a call that reaches no property, on a request without a caller (F-C4-14):")
    val noCaller = base.withAccess(PolicyAccess(NoCaller, base))
    val problem  = j("{'status':404,'title':'Not Found'}")
    line(s"  the reach of a JSON tree: ${base.reach(summon[TypeToken[Json]].tpe, null)}")
    line(s"  prepareAsync of a 404's problem: ${settled(noCaller.prepareAsync(problem, summon[TypeToken[Json]].tpe, null, CallKind.Write))}")
    line(s"  then its write: ${noCaller.write(problem).render}")
    line(s"  a string: ${noCaller.write("not found").render}")
    line(s"  a call that reaches a property still asks the session: ${
        try noCaller.write(ann).render catch case e: IllegalStateException => s"IllegalStateException: ${e.getMessage}"
      }")
  }

  /** A request's session before its caller is known, as Property's CDI module gives one (F-C4-14): every use fails, as
    * the session's producer does there.
    */
  private object NoCaller extends PolicySession:
    private def refuse(): Nothing = throw IllegalStateException("no caller is set for this request (a stand-in)")
    def root(target: AnyRef | Null, model: PropertyModel[?], state: State, owner: Option[Any]): ObjectDecisions = refuse()
    def on(target: AnyRef, state: State, owner: Option[Any]): ObjectDecisions                                     = refuse()
    def explain(decisions: ObjectDecisions, property: LogicalProperty[?]): String                                  = refuse()
    def using[Q, A](fact: Fact[Q, A], loader: FactLoader[Q, A]): PolicySession                                    = refuse()
    def using[Q, A](fact: Fact[Q, A], loader: AsyncFactLoader[Q, A]): PolicySession                               = refuse()
    def onMissing(mode: OnMissing): PolicySession                                                                  = refuse()
    def prepare(root: Any, within: Bounds, mode: Mode, state: State, owner: Option[Any]): Unit                     = refuse()
    def prepareAsync(root: Any, within: Bounds, mode: Mode, state: State, owner: Option[Any]): Future[Unit]        = refuse()
    def load[Q, A](fact: Fact[Q, A], questions: Iterable[Q]): Unit                                                 = refuse()
    def loadAsync[Q, A](fact: Fact[Q, A], questions: Iterable[Q]): Future[Unit]                                    = refuse()
    def forget(fact: Fact[?, ?]): Unit                                                                             = refuse()
    def describe(target: AnyRef, state: State, owner: Option[Any]): Seq[PropertyAccess]                           = refuse()
    def misses: Int                                                                                                = refuse()
    def condition[E, V](path: PropertyPath[E, V], mode: Mode): Condition[E]                                        = refuse()
