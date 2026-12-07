package com.anjunar.scalaee.json.mapper

import com.anjunar.scalaee.json.Json

/** A model compared with the document it agreed with last (docs/ARCHITECTURE.md 12.2, ADR-J10): what a client sends
  * when only what changed should go. Nothing is registered anywhere: each question writes the model again and compares
  * the two trees along the bindings (12.3), so plain members are tracked like holders, and a value written to another
  * value and back is no change.
  *
  * {{{
  * val tracked = mapper.track(post, FullPost.view, always = View[BlogPost](_.version))
  * if tracked.isChanged then
  *   val answer = http.put(url, tracked.changes)
  *   mapper.merge(answer, post, FullPost.view)
  *   tracked.reset()
  * }}}
  *
  * Belongs to the thread of its model (Prop. 16).
  */
final class Tracked[T] private[mapper] (val model: T, snapshot: () => Json, differ: (Json, Json) => Json):
  private var base: Json = snapshot()

  /** The model as a document when tracking began or was last reset: the properties input takes, as the view selects
    * them.
    */
  def baseline: Json = base

  /** What differs now, as a document that `merge` understands as it would the whole one (12.3). */
  def changes: Json = differ(base, snapshot())

  /** Whether anything input takes differs from the baseline. */
  def isChanged: Boolean = snapshot() != base

  /** The present state becomes the baseline. */
  def reset(): Unit = base = snapshot()

  override def toString: String = s"Tracked(${model.getClass.getSimpleName})"
