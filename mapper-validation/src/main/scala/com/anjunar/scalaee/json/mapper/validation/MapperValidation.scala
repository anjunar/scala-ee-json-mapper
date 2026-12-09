package com.anjunar.scalaee.json.mapper.validation

import java.util.concurrent.ConcurrentHashMap

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{JsonMapper, Problem, ValidationScope}
import com.anjunar.scalaee.json.mapper.spi.{ConstraintFacts, ObjectValidator, SchemaFact, Unwrapper as MapperUnwrapper}
import com.anjunar.scalaee.reflection.{ClassDescriptor, Type, TypeToken}
import com.anjunar.scalaee.validation.{Change, ChangeScope, Default, PathNode, ValidatorFactory, Violation, Violations}
import com.anjunar.scalaee.validation.constraints.{AssertFalse, AssertTrue, CodePointLength, DecimalMax, DecimalMin, Email, Length, Max, Min, Negative, NegativeOrZero, NotBlank, NotEmpty, NotNull, Pattern, Positive, PositiveOrZero, Size, URL, UUID}
import com.anjunar.scalaee.validation.metadata.{ConstraintDescriptor, ConstraintNode}
import com.anjunar.scalaee.validation.property.PropertyValueAccess
import com.anjunar.scalaee.validation.spi.{PropertyNameProvider, TraversalPolicy, Unwrapper as ValidationUnwrapper}

// scala-ee-json-mapper-validation (docs/ARCHITECTURE.md 4.1, 10, 13.1, 15.2, 16.2): Scala EE Validation plugged into the
// mapper through its `ObjectValidator` SPI.
//
//   val builder = JsonMapper.builder.access(access)
//   val factory = ValidatorFactory.builder.forMapper(builder).build()   // JSON names, holders as values
//   val mapper  = builder.validation(factory).build()

/** The traversal policy without cascades (10.3): the mapper's walk of the document is the cascade, so that each object
  * is validated once, by a call of its own. Install it on a factory that serves the mapper alone, to save the cascade's
  * work: `forMapper(builder).traversal(NoCascade)`. `forMapper` installed it until 1.1 and no longer does (F-C4-7).
  */
object NoCascade extends TraversalPolicy:
  def isReachable(owner: AnyRef, property: String): Boolean  = true
  def isCascadable(owner: AnyRef, property: String): Boolean = false
  override def toString: String                              = "NoCascade"

extension (b: JsonMapper.Builder)
  /** Validates every object a document writes into or creates with `factory`'s validator, and gives schemas the
    * constraints of `factory.constraintsOf` (10, 13.1). Each object is validated by a call of its own; of a call on a
    * factory that cascades, the mapper keeps the violations of that object and drops those the cascade finds in
    * others, which their own calls report if the document touches them (10.3). `traversal(NoCascade)` saves that work.
    */
  def validation(factory: ValidatorFactory): JsonMapper.Builder = b.validator(new FactoryValidator(factory))

  /** JSON names for violation paths (10.4): those of the mapper the builder has built, and before that, or for a builder
    * that is never built, those of its configuration as it is at the call (`JsonMapper.Builder.memberNames`).
    */
  def propertyNames: PropertyNameProvider =
    val names = b.memberNames
    new PropertyNameProvider:
      def name(owner: ClassDescriptor[?], property: String): String = names.name(owner, property)
      override def toString: String                                 = "PropertyNameProvider(mapper)"

extension (b: ValidatorFactory.Builder)
  /** The settings of the mapper's factory (15.2): its JSON names and holders read as logical values
    * (`PropertyValueAccess.default`, Val. 9.3). Its validator cascades along `@Valid` as any factory's does, so that it
    * also serves calls outside the mapper, a test's or a tool's (since 1.1, the stack move's F-C4-7: until then it was
    * built with `traversal(NoCascade)`, and such a call missed the violations of nested objects without a word). The
    * mapper's results are the same either way (10.3). An application whose models share a resolver of its own sets
    * `valueAccess(new PropertyValueAccess(resolver))` after it; one whose models are an ORM's sets the ORM's traversal
    * policy, which never loads; a factory that serves the mapper alone may add `traversal(NoCascade)`.
    */
  def forMapper(mapper: JsonMapper.Builder): ValidatorFactory.Builder =
    b.names(mapper.propertyNames).valueAccess(PropertyValueAccess.default)

extension (p: Problem)
  /** The violation a problem with the code `constraint` was made from (14.1). */
  def violation: Option[Violation] = p.source match
    case v: Violation => Some(v)
    case _            => None

/** The mapper's validator on `factory` (10.1, 13.1): what `validation(factory)` installs, for a builder that is given its
  * validator separately, as `scala-ee-json-mapper-validation-cdi` does with the factory bean.
  */
def objectValidator(factory: ValidatorFactory): ObjectValidator = new FactoryValidator(factory)

/** Validation's unwrapper as the mapper's (15.3), so that one object serves both. */
def unwrapperFor(u: ValidationUnwrapper): MapperUnwrapper = new MapperUnwrapper:
  def unwrap(value: AnyRef): AnyRef = u.unwrap(value)
  override def toString: String     = s"Unwrapper($u)"

/** The SPI on a factory (10.1, 10.2, 13.1). */
private[validation] final class FactoryValidator(factory: ValidatorFactory) extends ObjectValidator:
  private val validator = factory.validator
  private val facts     = new ConcurrentHashMap[(ClassDescriptor[?], String), ConstraintFacts]()

  def validateChanges(obj: AnyRef, changes: Map[String, Any], scope: ValidationScope, groups: Seq[Class[?]]): Seq[Problem] =
    val cs: Map[String, Change] = changes.map((k, v) => k -> Change.Set(v))
    val s                       = if scope == ValidationScope.All then ChangeScope.All else ChangeScope.Affected
    own(obj, validator.validateChanges(obj, cs, s, groups*))

  def validate(obj: AnyRef, groups: Seq[Class[?]]): Seq[Problem] = own(obj, validator.validate(obj, groups*))

  /** The violations of `obj` itself: a cascading factory also reports those of the objects below it, which the engine
    * names as their `leaf` and the mapper validates with calls of their own if the document touches them (10.3).
    */
  private def own(obj: AnyRef, vs: Violations): Seq[Problem] =
    if vs.isEmpty then Nil
    else vs.all.iterator.filter(_.leaf eq obj).map(FactoryValidator.problem).toVector

  def constraints(owner: ClassDescriptor[?], member: String): ConstraintFacts =
    val key    = (owner, member)
    val cached = facts.get(key)
    if cached != null then cached
    else
      val meta  = factory.constraintsOf[Any](using new TypeToken[Any](Type.Class(owner.id)))
      val found = meta.property(member).fold(ConstraintFacts.none)(pc => FactoryValidator.factsOf(pc.node))
      val prior = facts.putIfAbsent(key, found)
      if prior != null then prior else found

  override def toString: String = s"FactoryValidator($validator)"

private[validation] object FactoryValidator:
  /** A violation as a problem (14.1, 14.3; Val. 7.3): its path as segments, a map's key in its string form; its
    * parameters without `message` and `groups`, which every constraint has.
    */
  def problem(v: Violation): Problem =
    val path = v.path.nodes.map {
      case PathNode.Property(n) => n
      case PathNode.Index(i)    => i
      case PathNode.Key(k)      => String.valueOf(k)
      case PathNode.MapKey(k)   => String.valueOf(k)
    }
    new Problem(path, "constraint", v.message, v.parameters - "message" - "groups", v.messageTemplate, v.constraint.annotationClass.getName, v)

  /** What the constraints of one level say in a schema (13.1), after the table of Val. 9.5. A constraint of a group
    * other than `Default` is not part of the documents a client sends without one; a composed constraint says what its
    * parts say; one the table does not name says nothing.
    */
  def factsOf(node: ConstraintNode): ConstraintFacts =
    val value    = Vector.newBuilder[SchemaFact]
    var required = false
    def number(x: Any): BigDecimal = x match
      case l: Long   => BigDecimal(l)
      case i: Int    => BigDecimal(i)
      case s: String => BigDecimal(s)
      case other     => BigDecimal(String.valueOf(other))
    def int(c: ConstraintDescriptor, name: String, default: Int): Int = c.attributes.get(name) match
      case Some(i: Int) => i
      case _            => default
    def collect(c: ConstraintDescriptor): Unit = c.annotation match
      case _: NotNull => required = true
      case _: NotBlank | _: NotEmpty =>
        required = true
        value += SchemaFact.Size(1, Int.MaxValue)
      case _: Size | _: Length | _: CodePointLength => value += SchemaFact.Size(int(c, "min", 0), int(c, "max", Int.MaxValue))
      case _: Min            => value += SchemaFact.Minimum(number(c.attributes("value")), exclusive = false)
      case _: Max            => value += SchemaFact.Maximum(number(c.attributes("value")), exclusive = false)
      case _: DecimalMin     => value += SchemaFact.Minimum(number(c.attributes("value")), exclusive = c.attributes.get("inclusive").contains(false))
      case _: DecimalMax     => value += SchemaFact.Maximum(number(c.attributes("value")), exclusive = c.attributes.get("inclusive").contains(false))
      case _: Positive       => value += SchemaFact.Minimum(BigDecimal(0), exclusive = true)
      case _: PositiveOrZero => value += SchemaFact.Minimum(BigDecimal(0), exclusive = false)
      case _: Negative       => value += SchemaFact.Maximum(BigDecimal(0), exclusive = true)
      case _: NegativeOrZero => value += SchemaFact.Maximum(BigDecimal(0), exclusive = false)
      // A pattern with flags has no portable form in JSON Schema.
      case _: Pattern =>
        val flagged = c.attributes.get("flags") match
          case Some(a: Array[?]) => a.nonEmpty
          case _                 => false
        if !flagged then value += SchemaFact.Pattern(String.valueOf(c.attributes("regexp")))
      case _: Email          => value += SchemaFact.Format("email")
      case _: URL            => value += SchemaFact.Format("uri")
      case _: UUID           => value += SchemaFact.Format("uuid")
      case _: AssertTrue     => value += SchemaFact.Const(Json.True)
      case _: AssertFalse    => value += SchemaFact.Const(Json.False)
      case _                 => c.composing.foreach(collect)
    node.constraints.foreach(c => if !c.crossProperty && inDefault(c) then collect(c))
    def level(n: Option[ConstraintNode]): ConstraintFacts | Null = n match
      case Some(x) =>
        val f = factsOf(x)
        if f.isEmpty then null else f
      case None => null
    val v = value.result()
    val e = level(node.each)
    val k = level(node.eachKey)
    val w = level(node.eachValue)
    if v.isEmpty && e == null && k == null && w == null && !required then ConstraintFacts.none
    else new ConstraintFacts(v, e, k, w, required)

  private def inDefault(c: ConstraintDescriptor): Boolean = c.groups.exists(_.isAssignableFrom(classOf[Default]))
