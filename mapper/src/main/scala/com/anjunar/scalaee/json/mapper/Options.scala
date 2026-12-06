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

  /** Only members that carry a mapper annotation, the old mapper's rule. */
  case Annotated

/** Which documents a schema describes (13.1). */
enum SchemaFor:
  /** What `write` produces. */
  case Output

  /** What creating accepts: names what creating requires. */
  case Create

  /** What an update of an existing object accepts: nothing is required. */
  case Update

/** The options of one `write` (15.2). `required` names properties written whatever the inclusion mode (13.1). */
final case class WriteOptions(inclusion: Option[Inclusion] = None, required: View[?] | Null = null):
  def withInclusion(i: Inclusion): WriteOptions = copy(inclusion = Some(i))
  def withRequired(v: View[?]): WriteOptions    = copy(required = v)

object WriteOptions:
  /** The mapper's inclusion mode, nothing required. */
  val default: WriteOptions = WriteOptions()
