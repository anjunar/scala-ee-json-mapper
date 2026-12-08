package com.anjunar.scalaee.json.mapper.conformance.model

// F-RS7-1 (docs/ARCHITECTURE.md 6.7): a hierarchy one of whose classes has type parameters of its own, as the
// application's `DTO` has `Table[C]` and `Data[E]`; a dashboard holds its panels at a position of the trait, as the
// application's service root holds its modules at `Seq[DTO]`.

trait Panel

final class Welcome(var title: String = "") extends Panel

final class Inbox(var unread: Int = 0) extends Panel

/** Its `C` is fixed where `Grid[C]` is the declared type, never at a position of `Panel`. */
final class Grid[C](var rows: Vector[C] = Vector.empty, var size: Long = 0L) extends Panel

final class Dashboard(var panels: Seq[Panel] = Nil)
