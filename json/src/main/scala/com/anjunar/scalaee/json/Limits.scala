package com.anjunar.scalaee.json

/** The reader's limits beyond RFC 8259's grammar (docs/ARCHITECTURE.md 5.2).
  *
  * @param maxDepth            the deepest nesting of arrays and objects; the outermost array or object is at depth 1.
  *                            The reader recurses once per level, so a limit far above the default needs a larger stack.
  * @param maxNumberLength     the longest lexeme of a number, in characters: converting a huge mantissa or exponent is a
  *                            cost the sender would choose
  * @param rejectDuplicateKeys whether a name that occurs twice in one object is an error: two parsers that disagree on
  *                            which occurrence wins are an injection path. If accepted, both are kept and
  *                            [[Json.Obj.get]] answers the last.
  */
final case class Limits(maxDepth: Int = 256, maxNumberLength: Int = 512, rejectDuplicateKeys: Boolean = true):
  require(maxDepth >= 1, s"maxDepth must be at least 1, not $maxDepth")
  require(maxNumberLength >= 1, s"maxNumberLength must be at least 1, not $maxNumberLength")

object Limits:
  /** Depth 256, numbers of at most 512 characters, duplicate keys rejected. */
  val default: Limits = Limits()

/** A syntax error or an exceeded limit, at `line` and `column` (both from 1; a line ends at a line feed, a column counts
  * UTF-16 code units) and at `offset` (from 0, in UTF-16 code units).
  */
final class JsonSyntaxException(val reason: String, val line: Int, val column: Int, val offset: Int)
    extends RuntimeException(s"$reason at line $line, column $column")
