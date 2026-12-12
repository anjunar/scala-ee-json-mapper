package com.anjunar.scalaee.json.mapper

/** The text of a problem's or a note's `message`, from its code and parameters (docs/ARCHITECTURE.md 14.2; since 1.1, the
  * Anjunar Stack plan's A-J5). The mapper's own messages are English and written for developers; `ProblemMessages.german`
  * gives them in German, for an application that shows them to people. A violation (`constraint`) keeps Validation's
  * message, which Validation localises.
  *
  * A builder takes one (`messages`), and every problem and note of its mappers then has its text; `Problem.in` and
  * `Problems.in` give problems another's afterwards, such as a glue does per request.
  */
trait ProblemMessages:
  /** The message of a problem with `code` and `parameters`; `english` is the mapper's own, which an implementation
    * returns for a code or a case it has no text for.
    */
  def message(code: String, parameters: Map[String, Any], english: String): String

object ProblemMessages:
  /** The mapper's own messages. */
  val english: ProblemMessages = new ProblemMessages:
    def message(code: String, parameters: Map[String, Any], english: String): String = english
    override def toString: String                                                      = "ProblemMessages.english"

  /** German messages for every code of 14.2 and the notes' `cleared` and `not-placed`, built from the parameters. */
  val german: ProblemMessages = new ProblemMessages:
    override def toString: String = "ProblemMessages.german"

    def message(code: String, parameters: Map[String, Any], english: String): String =
      def p(name: String): String | Null = parameters.get(name) match
        case Some(null) | None => null
        case Some(Some(v))     => String.valueOf(v)
        case Some(v)           => String.valueOf(v)
      def has(names: String*): Boolean = names.forall(n => p(n) != null)
      code match
        case "syntax" =>
          if has("line", "column") then s"Der Text ist kein gültiges JSON (Zeile ${p("line")}, Spalte ${p("column")})"
          else "Der Text ist kein gültiges JSON"
        case "type-mismatch" =>
          if has("value", "type", "min", "max") then s"${p("value")} liegt außerhalb des Wertebereichs von ${p("type")} (${p("min")} bis ${p("max")})"
          else if p("expected") == "case" && has("value", "type") then s"„${p("value")}“ ist kein Wert von ${p("type")}"
          else if p("expected") == "key" && has("value", "type") then s"„${p("value")}“ ist kein Schlüssel der Form ${p("type")}"
          else if has("expected", "found") then
            val found =
              if has("value") && p("found") == "string" then s"„${p("value")}“"
              else if has("value") && p("found") == "number" then p("value").nn
              else noun(p("found").nn)
            s"Erwartet: ${expected(p("expected").nn, p("type"))}, gefunden: $found"
          else "Der Wert hat den falschen Typ"
        case "invalid-value" =>
          if has("reason") then s"Ungültiger Wert: ${p("reason")}" else "Ungültiger Wert"
        case "null-not-allowed" =>
          p("position") match
            case "collection" => "null ist für eine Sammlung nicht erlaubt"
            case "root"       => "null ist für das Wurzelobjekt nicht erlaubt"
            case _            => "null ist hier nicht erlaubt: der Wert ist nicht optional"
        case "required" =>
          if has("property") then s"Die Pflichtangabe ${p("property")} fehlt" else "Eine Pflichtangabe fehlt"
        case "unknown-property" =>
          if has("property", "class") then s"${p("property")} ist keine Eigenschaft von ${p("class")}" else "Unbekannte Eigenschaft"
        case "not-accepted" =>
          val name = if has("property") then p("property").nn else "Die Eigenschaft"
          p("reason") match
            case "view"      => s"$name ist in dieser Sicht nicht vorgesehen"
            case "reference" => s"$name gehört zum Ziel einer Referenz, das ein Dokument nicht ändert"
            case _           => s"$name wird nicht eingelesen"
        case "denied" =>
          if has("property") then s"${p("property")} darf nicht geschrieben werden" else "Diese Eigenschaft darf nicht geschrieben werden"
        case "read-only" =>
          if p("reason") == "immutable" && has("class") then s"${p("class")} ist unveränderlich: ein Dokument kann nicht hineingeschrieben werden"
          else if has("property") then s"${p("property")} kann nur gelesen werden"
          else "Diese Eigenschaft kann nur gelesen werden"
        case "bound" =>
          if has("property") then s"${p("property")} ist gebunden und kann nicht geschrieben werden" else "Diese Eigenschaft ist gebunden"
        case "missing-type" =>
          val base = if has("class", "key") then s"${p("class")} braucht hier ${p("key")}" else "Die Typangabe fehlt"
          if has("readAs") then s"$base; gelesen als ${p("readAs")}" else base
        case "unknown-subtype" =>
          val base = if has("name") then s"${p("name")} ist hier kein zulässiger Typ" else "Unbekannter Typ"
          if has("readAs") then s"$base; gelesen als ${p("readAs")}" else base
        case "type-change" =>
          if has("class", "name") then s"Das Objekt ist vom Typ ${p("class")}, das Dokument nennt ${p("name")}: ein Objekt ändert seine Klasse nicht"
          else "Ein Objekt ändert seine Klasse nicht"
        case "identity-mismatch" => "Das Dokument nennt ein anderes Objekt als das Ziel"
        case "stale" =>
          if has("version", "current") then s"Das Dokument wurde zu Version ${p("version")} geschrieben, das Objekt ist bei ${p("current")}: es wurde inzwischen geändert"
          else "Das Dokument wurde zu einem älteren Stand geschrieben"
        case "duplicate-identity" =>
          if has("id") then s"${p("id")} kommt in einem Array zweimal vor" else "Eine Identität kommt in einem Array zweimal vor"
        case "identity-conflict" =>
          if has("id", "first") then s"${p("id")} widerspricht der Angabe bei ${p("first")}: eine Identität ist ein Objekt"
          else "Eine Identität ist ein Objekt: zwei Angaben widersprechen sich"
        case "hash-collisions"     => "Das Dokument enthält zu viele verschiedene Werte mit demselben Hashcode"
        case "reference-refused"   => "Die Referenz wurde abgelehnt"
        case "reference-not-found" =>
          if has("class") then s"Kein Objekt vom Typ ${p("class")} mit dieser Identität" else "Kein Objekt mit dieser Identität"
        case "construction-failed" =>
          val what = if has("class") then s"Ein Objekt vom Typ ${p("class")}" else "Das Objekt"
          if has("reason") then s"$what kann nicht erzeugt werden: ${p("reason")}" else s"$what kann nicht erzeugt werden"
        case "not-described" =>
          if has("class") then s"${p("class")} ist hier nicht zulässig" else "Diese Klasse ist hier nicht zulässig"
        case "cycle" =>
          if has("class") then s"Ein Zyklus über Objekte vom Typ ${p("class")}" else "Ein Zyklus"
        case "not-finite" =>
          if has("value") then s"${p("value")} hat keine JSON-Form" else "Der Wert hat keine JSON-Form"
        case "cleared"    => "null für eine Sammlung: geleert"
        case "not-placed" =>
          if has("class") then s"Ein neues Objekt vom Typ ${p("class")} wurde erzeugt und nirgends eingefügt" else "Erzeugt und nirgends eingefügt"
        case _            => english

  private def noun(found: String): String = found match
    case "null"    => "null"
    case "boolean" => "ein Wahrheitswert"
    case "number"  => "eine Zahl"
    case "string"  => "eine Zeichenkette"
    case "array"   => "ein Array"
    case "object"  => "ein Objekt"
    case other     => other

  private def expected(token: String, tpe: String | Null): String = token match
    case "string"       => "eine Zeichenkette"
    case "boolean"      => "ein Wahrheitswert"
    case "integer"      => if tpe == null then "eine ganze Zahl" else s"eine ganze Zahl ($tpe)"
    case "number"       => "eine Zahl"
    case "decimal"      => "eine Dezimalzahl"
    case "object"       => "ein Objekt"
    case "array"        => "ein Array"
    case "character"    => "ein einzelnes Zeichen"
    case "uuid"         => "eine UUID"
    case "base64"       => "eine Base64-Zeichenkette"
    case "uri"          => "eine URI"
    case "language-tag" => "ein Sprach-Tag (BCP 47)"
    case "reference"    => "null oder ein Objekt mit einer Identität"
    case "case"         => if tpe == null then "ein Wert der Aufzählung" else s"ein Wert von $tpe"
    case "key"          => if tpe == null then "ein Schlüssel" else s"ein Schlüssel der Form $tpe"
    case other          => other
