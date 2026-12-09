package com.anjunar.scalaee.json.mapper

/** What output leaves out (docs/ARCHITECTURE.md 8.2). */
enum Inclusion:
  /** Nothing: the default, for clients that merge. */
  case All

  /** `None` and `null`. */
  case NonNull

  /** Also `""`, empty collections and maps, `false`: the old mapper's rule. */
  case NonEmpty

/** Which members are bound (6.2; Q-J14). */
enum BindingMode:
  /** State is bound, code opts in with `@JsonProperty` (the proposal). */
  case All

  /** Only members that carry a mapper annotation, the old mapper's rule, and, since 1.1, those the builder names or
    * declares: a name (`bind`), an identity (`identity`), a version (`version`) and a member with an owner pointer's
    * annotation (`ownerPointer`).
    */
  case Annotated

/** Which documents a schema describes (13.1). */
enum SchemaFor:
  /** What `write` produces. */
  case Output

  /** What creating accepts: names what creating requires. */
  case Create

  /** What an update of an existing object accepts: nothing is required. */
  case Update

/** The options of one `write` (15.2). `required` names properties written whatever the inclusion mode (13.1).
  * `access`: every object gets the access field (13.3), the JSON names the caller may write on it; off by default, an
  * opt-in decided by the owner on 2026-12-07.
  */
final case class WriteOptions(inclusion: Option[Inclusion] = None, required: View[?] | Null = null, access: Boolean = false):
  def withInclusion(i: Inclusion): WriteOptions = copy(inclusion = Some(i))
  def withRequired(v: View[?]): WriteOptions    = copy(required = v)
  def withAccess(on: Boolean): WriteOptions     = copy(access = on)

object WriteOptions:
  /** The mapper's inclusion mode, nothing required. */
  val default: WriteOptions = WriteOptions()

/** The rules for input (docs/ARCHITECTURE.md 9.2): for each case whether it is reported as a problem (`strict`) or
  * ignored and noted (`lenient`). Two presets; every case can be set on its own. Missing keys, `null` for an `Option`,
  * `null` for a property that is not optional and values of the wrong type are the same in both.
  *
  * @param unknownProperty a key the binding does not know, or a property the caller may not read (`unknown-property`)
  * @param notAccepted     a property that is not bound for input or not selected by the view (`not-accepted`)
  * @param denied          a property the access control does not let the caller write (`denied`)
  * @param readOnly        a read-only property: a read-only holder, a computed value, a `val` of an existing object
  * @param bound           a writable property that is bound (`bound`); it is never unbound
  * @param nullCollection  `null` for a list, set or map: cleared and noted, or `null-not-allowed`
  * @param unknownType     an unknown or missing type key where the declared class is concrete (6.7): refused in both
  *                        presets, or read as the declared class and noted (`UnknownType`)
  */
final case class InputRules(
    unknownProperty: Boolean,
    notAccepted: Boolean,
    denied: Boolean,
    readOnly: Boolean,
    bound: Boolean,
    nullCollection: Boolean,
    unknownType: UnknownType = UnknownType.Refuse
):
  def withUnknownType(u: UnknownType): InputRules = copy(unknownType = u)

  override def toString: String =
    val rules = copy(unknownType = UnknownType.Refuse)
    val preset =
      if rules == InputRules.lenient then "lenient"
      else if rules == InputRules.strict then "strict"
      else
        val strictOnes = Seq("unknownProperty" -> unknownProperty, "notAccepted" -> notAccepted, "denied" -> denied,
          "readOnly" -> readOnly, "bound" -> bound, "nullCollection" -> nullCollection).collect { case (n, true) => n }
        strictOnes.mkString("InputRules(strict: ", ", ", ")")
    if unknownType == UnknownType.Declared then s"$preset, unknown types as declared" else preset

/** What input does with an object whose type key names no class the position admits, or which has none where the
  * position admits more than one, when the declared class is concrete (6.7). Requested by Scala EE UI (its XR-UI11)
  * and decided by the owner on 2026-12-07.
  */
enum UnknownType:
  /** `unknown-subtype` and `missing-type`: the closed world of 6.7, in both presets. */
  case Refuse

  /** The declared class, noted with the code `Refuse` reports: what `scalajs-ui-json` did (16.6), for a client that reads
    * a projection of a server's hierarchy, in which every class the client does not know is the declared one. The world
    * stays closed: no class is looked up by a name from a document. Where the declared class is abstract, as `Refuse`.
    */
  case Declared

object InputRules:
  /** Everything a rule refuses is ignored and noted: the default, and what the old mapper does. */
  val lenient: InputRules = InputRules(false, false, false, false, false, false)

  /** Everything a rule refuses is a problem: for tools and tests. */
  val strict: InputRules = InputRules(true, true, true, true, true, true)

/** Which constraints of an existing object the document writes into are validated (10.1, 10.5): those of the changed
  * properties and every cross-property constraint that depends on one of them (`Affected`), or all (`All`). The same
  * choice as Validation's `ChangeScope`, which the mapper's core does not depend on (4.1).
  */
enum ValidationScope:
  case Affected, All

/** The options of one `read`, `prepareNew`, `prepare` or `merge` (15.2). `rules`: the mapper's own when `None`.
  * `target`: whether the root given to `prepare` exists or was constructed by the caller for this call (9.3).
  * `groups`: the validation groups, `Default` when empty; `scope`: for existing objects (10.5). Both matter only to a
  * mapper with a validator.
  */
final case class MergeOptions(
    rules: Option[InputRules] = None,
    target: spi.ObjectState = spi.ObjectState.Existing,
    groups: Seq[Class[?]] = Nil,
    scope: ValidationScope = ValidationScope.Affected
):
  def withRules(r: InputRules): MergeOptions          = copy(rules = Some(r))
  def withTarget(s: spi.ObjectState): MergeOptions    = copy(target = s)
  def withGroups(gs: Class[?]*): MergeOptions         = copy(groups = gs.toVector)
  def withScope(s: ValidationScope): MergeOptions     = copy(scope = s)

object MergeOptions:
  /** The mapper's rules, an existing target. */
  val default: MergeOptions = MergeOptions()

  /** The root given to `prepare` is new: constructed by the caller and not yet reachable from anything that exists. */
  val newTarget: MergeOptions = MergeOptions(target = spi.ObjectState.New)
