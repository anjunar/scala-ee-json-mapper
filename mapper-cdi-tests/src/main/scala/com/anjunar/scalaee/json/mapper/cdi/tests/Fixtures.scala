package com.anjunar.scalaee.json.mapper.cdi.tests

import scala.collection.mutable

import com.anjunar.scalaee.cdi.context.{ApplicationScoped, RequestScoped}
import com.anjunar.scalaee.cdi.event.Observes
import com.anjunar.scalaee.cdi.inject.{Produces, Singleton}
import com.anjunar.scalaee.cdi.spi.{AfterDeploymentValidation, BeanManager, Extension}
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.json.mapper.annotation.{JsonId, JsonProperty}
import com.anjunar.scalaee.json.mapper.cdi.JsonMapperCustomizer
import com.anjunar.scalaee.json.mapper.spi.{AccessControl, EntityResolver, NamingStrategy, ObjectAccess, ObjectState, ObjectValidator, ReferenceRequest, Resolution, Unwrapper}
import com.anjunar.scalaee.json.mapper.{Problem, ValidationScope}
import com.anjunar.scalaee.json.mapper.spi.ConstraintFacts
import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.property.policy.{FactLoader, Managed, Policy, PolicyDsl, PolicySession, Sharing, SharingKey, TypeRules}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyModel, PropertyResolver}
import com.anjunar.scalaee.reflection.{ClassDescriptor, Reflection}
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.cdi.ValidatorFactoryCustomizer
import com.anjunar.scalaee.validation.constraints.{Email, NotBlank, Size}
import com.anjunar.scalaee.validation.property.PropertyValueAccess
import com.anjunar.scalaee.validation.spi.Unwrapper as ValidationUnwrapper

// The deployments of the CDI modules' conformance program (docs/ARCHITECTURE.md 16.3, A-J9). Identities are numbers
// given by the scenarios, so that every platform prints the same log.

// ---- Models ----------------------------------------------------------------------------------------------------------

final class Member:
  @JsonId val id   = Property(0L)
  val nickName     = Property("")
  val emailAddress = Property("")

final class Team:
  @JsonId val id = Property(0L)
  val name       = Property("")
  val members    = ListProperty[Member]()

/** Constraints read by Scala EE Validation, with a JSON name of its own and one the naming strategy gives. */
final class Account:
  @JsonId val id = Property(0L)
  @NotBlank
  val nickName = Property("")
  @JsonProperty("e_mail") @NotBlank @Email
  val email = Property("")
  @Size(max = 10)
  val homePage = Property("")

/** A proxy in the sense of 8.1 and Val. 9.3: the instance behind it is `target`. */
final class Wrapped(val target: AnyRef)

// ---- Access controls -------------------------------------------------------------------------------------------------

/** Every property but `emailAddress`, which only `user` "ann" reads: a policy bound to the caller (11.1). */
final class OwnerAccess(val user: String) extends AccessControl:
  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = new ObjectAccess:
    def mayRead(property: LogicalProperty[?]): Boolean  = property.name != "emailAddress" || user == "ann"
    def mayWrite(property: LogicalProperty[?]): Boolean = true
    def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess = this
  override def toString: String = s"OwnerAccess($user)"

/** The application's access control, application-scoped through the trait's client proxy (16.3). */
@Singleton object OpenAccess:
  @Produces @ApplicationScoped def access: AccessControl = AccessControl.permitAll

/** A second access control: two make the mapper bean ambiguous (16.3). */
@Singleton object SecondAccess:
  @Produces def access: AccessControl = new OwnerAccess("ann")

// ---- Request-bound beans (11.5, A-J9) --------------------------------------------------------------------------------

/** Who calls in the current request. */
@RequestScoped class CurrentUser:
  private var name = "anonymous"
  def login(n: String): Unit = name = n
  def user: String           = name

/** The policy of the request, made by a producer from the request's user: reached through the trait's client proxy. */
@Singleton object RequestPolicy:
  @Produces @RequestScoped def access(user: CurrentUser): AccessControl = new OwnerAccess(user.user)

/** A policy with a cache per request, as the application's `ManagedVisibilityContext`, written as a final class: CDI
  * cannot subclass it and proxies it through its trait `AccessControl`, which the core describes for that (15.3).
  */
@RequestScoped final class CachingAccess(user: CurrentUser) extends AccessControl:
  private val answers = mutable.HashMap.empty[String, Boolean]
  def root(target: AnyRef, model: PropertyModel[?], state: ObjectState): ObjectAccess = new ObjectAccess:
    def mayRead(property: LogicalProperty[?]): Boolean =
      answers.getOrElseUpdate(property.name, property.name != "emailAddress" || user.user == "ann")
    def mayWrite(property: LogicalProperty[?]): Boolean = true
    def nested(property: LogicalProperty[?], value: AnyRef | Null, model: PropertyModel[?], state: ObjectState): ObjectAccess = this

/** The objects of the current request's session, as an ORM's resolver would hold them: a bean class, request-scoped
  * through its own client proxy.
  */
@RequestScoped class RequestStore extends EntityResolver:
  private var members: List[Member] = Nil
  def put(m: Member): Unit           = members = m :: members
  def resolve(requests: Seq[ReferenceRequest]): Seq[Resolution] =
    requests.map { r =>
      r.held match
        case Some(h) => Resolution.Existing(h)
        case None =>
          members.find(_.id.get == r.id) match
            case Some(m) => Resolution.Existing(m)
            case None    => Resolution.Refused("not in this request's session")
    }

// ---- SPIs as beans ---------------------------------------------------------------------------------------------------

@Singleton object SnakeCase:
  @Produces val naming: NamingStrategy = NamingStrategy.snakeCase

@Singleton object Unwrapping:
  @Produces val unwrapper: Unwrapper = new Unwrapper:
    def unwrap(value: AnyRef): AnyRef = value match
      case w: Wrapped => w.target
      case other      => other
    override def toString: String = "Unwrapping"

@Singleton object SharedProperties:
  val resolver: PropertyResolver = new PropertyResolver
  @Produces val properties: PropertyResolver = resolver

@Singleton object LongsAsText extends JsonMapperCustomizer:
  def customize(builder: JsonMapper.Builder): Unit = { val _ = builder.longAsString(true) }

// ---- An application's own beans --------------------------------------------------------------------------------------

@Singleton object OwnMapper:
  val made: JsonMapper = JsonMapper.builder.access(AccessControl.permitAll).longAsString(true).build()
  /** @Singleton, as the extension's: an @ApplicationScoped producer of the trait would need a descriptor of `JsonMapper`. */
  @Produces @Singleton def mapper: JsonMapper = made

@Singleton object OwnValidator:
  val made: ObjectValidator = new ObjectValidator:
    def validateChanges(obj: AnyRef, changes: Map[String, Any], scope: ValidationScope, groups: Seq[Class[?]]): Seq[Problem] = Nil
    def validate(obj: AnyRef, groups: Seq[Class[?]]): Seq[Problem]                                                     = Nil
    def constraints(owner: ClassDescriptor[?], member: String): ConstraintFacts                                       = ConstraintFacts.none
    override def toString: String                                                                                     = "OwnValidator"
  @Produces val validator: ObjectValidator = made

// ---- Validation under CDI (scala-ee-validation-cdi) ------------------------------------------------------------------

/** What the mapper's factory needs and `scala-ee-validation-cdi` does not set: Property's holders read as values. */
@Singleton object HoldersAsValues extends ValidatorFactoryCustomizer:
  def customize(builder: ValidatorFactory.Builder): Unit = { val _ = builder.valueAccess(PropertyValueAccess.default) }

/** Validation's unwrapper only: the mapper's is adapted from it (F-J4-3). */
@Singleton object ValidationUnwrapping extends ValidationUnwrapper:
  def unwrap(value: AnyRef): AnyRef = value match
    case w: Wrapped => w.target
    case other      => other
  override def toString: String = "ValidationUnwrapping"

/** A bean that injects the mapper. */
@ApplicationScoped class MemberService(mapper: JsonMapper):
  def show(m: Member): String = mapper.write(m).render

// ---- The Property Policy as the access control (scala-ee-json-mapper-policy-cdi; 11.6 point 10, Property's XR-PP-C1) --

/** Who calls, as the policy sees him: a member's identity, or nobody. */
final case class Who(name: String, id: Option[Long])

object Who:
  def of(user: String): Who = user match
    case "ann" => Who("ann", Some(1L))
    case "bob" => Who("bob", Some(2L))
    case "cid" => Who("cid", Some(3L))
    case other => Who(other, None)

/** The vocabulary: the principal is the member's identity. */
object MemberAccess extends PolicyDsl[Who, Long]:
  def principal(caller: Who): Option[Long] = caller.id

/** A member owns himself, and his address is a managed setting, private until he shares it. `Team` has no section. */
object MemberRules:
  import MemberAccess.*
  val address = Managed("emailAddress")
  val members: TypeRules[Who, Long] = rules[Member] { m =>
    ownedBy(m.id)
    readable(m.id); writable(m.id, whileNew)
    readable(m.nickName); writable(m.nickName, owner || whileNew)
    readable(m.emailAddress, managed(address)); writable(m.emailAddress, owner || whileNew)
  }

/** The stored sharings: ann (1) shares her address with bob (2). The questions of each load, sorted. */
object Sharings extends FactLoader[SharingKey[Long], Sharing[Long]]:
  val loads = mutable.ArrayBuffer.empty[String]
  private val stored = Map(SharingKey(1L, "emailAddress") -> Sharing(false, Set(2L)))
  def load(questions: Set[SharingKey[Long]]): Map[SharingKey[Long], Sharing[Long]] =
    loads += questions.toVector.map(k => s"${k.owner}/${k.setting}").sorted.mkString("[", ", ", "]")
    stored.filter((k, _) => questions.contains(k))

/** The application's one policy, on the mapper's property resolver (11.6, point 7). */
@Singleton object MemberPolicy:
  @Produces @Singleton def policy(resolver: PropertyResolver): Policy[Who, Long] = Policy.build(resolver, MemberAccess)(MemberRules.members)

/** The same policy on a property resolver of its own: the startup check refuses it. */
@Singleton object OwnResolverPolicy:
  @Produces @Singleton def policy: Policy[Who, Long] = Policy.build(new PropertyResolver, MemberAccess)(MemberRules.members)

/** The request's session, as `scala-ee-property-policy-cdi` makes it: for the request's user, with the store's loader. */
@Singleton object RequestSession:
  @Produces @RequestScoped def session(policy: Policy[Who, Long], user: CurrentUser): PolicySession =
    policy.session(Who.of(user.user)).using(MemberAccess.sharing, Sharings)

/** A session from a policy that is no bean: the startup check has nothing to compare. */
@Singleton object SessionWithoutPolicyBean:
  @Produces @RequestScoped def session(user: CurrentUser, resolver: PropertyResolver): PolicySession =
    Policy.build(resolver, MemberAccess)(MemberRules.members).session(Who.of(user.user))

/** A session that every caller would share. */
@Singleton object SharedSession:
  @Produces @ApplicationScoped def session(policy: Policy[Who, Long]): PolicySession = policy.session(Who.of("anonymous"))

/** An application's own preload when the deployment is validated, as Scala EE JAX-RS's deployment preloads its views:
  * an observer of the default priority, so before the policy's check.
  */
final class TeamPreload extends Extension:
  def preload(@Observes event: AfterDeploymentValidation, bm: BeanManager): Unit =
    bm.createInstance().select[JsonMapper].get.preload(Reflection.of[Team])
