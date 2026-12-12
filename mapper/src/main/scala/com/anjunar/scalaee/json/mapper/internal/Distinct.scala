package com.anjunar.scalaee.json.mapper.internal

import scala.collection.{IterableFactory, IterableFactoryDefaults}
import scala.collection.generic.DefaultSerializable
import scala.collection.immutable.{AbstractSet, HashSet, StrictOptimizedSetOps}
import scala.collection.mutable.{ArrayBuffer, ReusableBuilder}

import com.anjunar.scalaee.json.Json

// What one call compares of a document's own values: a set's elements, a map's keys, the identities it names. The sender
// chooses them, and with them their hash codes, so nothing here may cost more because of that choice
// (docs/ARCHITECTURE.md 9.5).

/** The comparisons of different values of one hash code that a call may spend. Values that nobody made for it need
  * none; 4,000 of one hash code in one collection need 8 million. A hash table that the application or a holder fills
  * with the same values afterwards costs as many, and more where different hash codes share its slots
  * ([[ValueIndex.settle]]), so the budget bounds that too. Exceeded, the call ends with the problem
  * `hash-collisions` ([[Reader.guarded]]).
  */
private[mapper] final class Budget(private var left: Int = Budget.Comparisons):
  def spend(): Unit = spend(1)
  def spend(comparisons: Long): Unit =
    left = math.max(-1L, left - comparisons).toInt
    if left < 0 then throw Budget.Exhausted()

private[mapper] object Budget:
  final val Comparisons = 10000000

  /** The steps along the chain of a hash table's slot, past values of other hash codes, that cost as much as one
    * comparison of two values.
    */
  final val StepsPerComparison = 8

  /** Ends the call; carries nothing, the reader knows where it is. */
  final class Exhausted extends RuntimeException("the document's values share too few hash codes", null, false, false)

/** Values and their positions 0, 1, 2 … in the order they came, equal by Scala's `==` and found by `##`. The slot of a
  * hash code depends on a random factor, so that a sender cannot choose different hash codes that share a slot; values
  * of one hash code are compared, which the budget bounds. The order does not depend on the factor.
  */
private[mapper] final class ValueIndex(budget: Budget):
  private var heads  = new Array[Int](8) // a position plus one, or 0
  private var shift  = 29
  private var values = new Array[Any](4)
  private var hashes = new Array[Int](4)
  private var next   = new Array[Int](4) // as heads: the rest of the slot
  private var count  = 0

  def size: Int = count

  /** The position of the value equal to `v`, or -1. */
  def find(v: Any): Int = find(v, v.##)

  /** The position of the value equal to `v`; `v` is added at the next position, `size` before the call, if there is none. */
  def add(v: Any): Int =
    val h     = v.##
    val found = find(v, h)
    if found >= 0 then found
    else
      if count == values.length then grow()
      values(count) = v
      hashes(count) = h
      link(count)
      count += 1
      count - 1

  private def find(v: Any, h: Int): Int =
    var e = heads(slot(h))
    while e != 0 do
      val i = e - 1
      if hashes(i) == h then
        if values(i) == v then return i
        budget.spend()
      e = next(i)
    -1

  /** Spends what the values found here cost a hash table that has no random factor, such as the one of a set holder
    * (Property's `SetProperty`) or of the application: Scala's and Java's take a slot from the low bits of
    * `h ^ (h >>> 16)` and follow the values in it one by one, also those of other hash codes. 65,536 short texts made
    * for one slot took a set holder 4 s.
    */
  def settle(): Unit =
    if count >= ValueIndex.Many then
      var slots = 2 * Integer.highestOneBit(count) // three quarters of them full at most
      if count >= slots / 4 * 3 then slots *= 2
      val in    = new Array[Int](slots)
      var steps = 0L
      var i     = 0
      while i < count do
        val h = hashes(i)
        val s = (h ^ (h >>> 16)) & (slots - 1)
        steps += in(s)
        in(s) += 1
        i += 1
      budget.spend(steps / Budget.StepsPerComparison)

  private def slot(h: Int): Int = (h * ValueIndex.factor) >>> shift

  private def link(i: Int): Unit =
    val s = slot(hashes(i))
    next(i) = heads(s)
    heads(s) = i + 1

  private def grow(): Unit =
    val n = count * 2
    values = Array.copyOf(values, n)
    hashes = java.util.Arrays.copyOf(hashes, n)
    next = new Array[Int](n)
    heads = new Array[Int](heads.length * 2)
    shift -= 1
    var i = 0
    while i < count do
      link(i)
      i += 1

private[mapper] object ValueIndex:
  private val factor = new java.util.Random().nextInt() | 1

  /** Below this, values are compared with each other. */
  final val Few = 8

  /** Below this, values that share a slot of a hash table cost it little ([[ValueIndex.settle]]). */
  final val Many = 1024

  /** Which of `values` equal an earlier one, which a set leaves out; `null` for none. */
  def repeated(values: IndexedSeq[Any], budget: Budget): java.util.BitSet | Null =
    var out: java.util.BitSet | Null = null
    val index                        = if values.size > Few then new ValueIndex(budget) else null
    var i                            = 0
    while i < values.size do
      val again =
        if index != null then
          val before = index.nn.size
          index.nn.add(values(i)) < before
        else
          var j = 0
          while j < i && values(j) != values(i) do j += 1
          j < i
      if again then
        if out == null then out = new java.util.BitSet(values.size)
        out.nn.set(i)
      i += 1
    if index != null then index.nn.settle()
    out

  /** Which of `keys` a later one equals, whose value a map keeps; `null` for none. */
  def superseded(keys: Array[Any], budget: Budget): java.util.BitSet | Null =
    var out: java.util.BitSet | Null = null
    def mark(i: Int): Unit =
      if out == null then out = new java.util.BitSet(keys.length)
      out.nn.set(i)
    if keys.length > Few then
      val index = new ValueIndex(budget)
      val last  = new Array[Int](keys.length)
      var i     = 0
      while i < keys.length do
        val before = index.size
        val at     = index.add(keys(i))
        if at < before then mark(last(at))
        last(at) = i
        i += 1
      index.settle()
    else
      var i = 0
      while i < keys.length do
        var j = i + 1
        while j < keys.length && keys(j) != keys(i) do j += 1
        if j < keys.length then mark(i)
        i += 1
    out

/** The plain `Set` a document's array becomes: immutable, its elements in the document's order (9.5), as `ListSet` kept
  * them, which the mapper built until a document's 80,000 short texts were found to take it ten seconds. `values` says
  * whether the elements are values, which do not change, and are found by their hash code. Objects are searched, as in a
  * `ListSet`: the plan may still write into one of them.
  */
private[mapper] final class OrderedSet[A] private (elements: Vector[A], lookup: HashSet[A] | Null)
    extends AbstractSet[A], StrictOptimizedSetOps[A, OrderedSet, OrderedSet[A]], IterableFactoryDefaults[A, OrderedSet], DefaultSerializable:
  def contains(a: A): Boolean                              = if lookup != null then lookup.nn.contains(a) else elements.contains(a)
  def incl(a: A): OrderedSet[A]                            = if contains(a) then this else new OrderedSet(elements :+ a, if lookup == null then null else lookup.nn.incl(a))
  def excl(a: A): OrderedSet[A]                            = if contains(a) then new OrderedSet(elements.filterNot(_ == a), if lookup == null then null else lookup.nn.excl(a)) else this
  def iterator: Iterator[A]                                = elements.iterator
  override def iterableFactory: IterableFactory[OrderedSet] = OrderedSet
  override def size: Int                                   = elements.size
  override def knownSize: Int                              = elements.size
  override def isEmpty: Boolean                            = elements.isEmpty
  override def head: A                                     = elements.head
  override def last: A                                     = elements.last

private[mapper] object OrderedSet extends IterableFactory[OrderedSet]:
  /** A set of `elements`, which are distinct ([[ValueIndex.repeated]]). */
  def of[A](elements: Vector[A], values: Boolean): OrderedSet[A] =
    new OrderedSet(elements, if values && elements.size > ValueIndex.Few then HashSet.from(elements) else null)

  def empty[A]: OrderedSet[A] = new OrderedSet(Vector.empty, HashSet.empty)

  def from[A](source: IterableOnce[A]): OrderedSet[A] = source match
    case s: OrderedSet[A @unchecked] => s
    case _                           => newBuilder[A].addAll(source).result()

  def newBuilder[A]: ReusableBuilder[A, OrderedSet[A]] = new ReusableBuilder[A, OrderedSet[A]]:
    private var elements = Vector.newBuilder[A]
    private var lookup   = HashSet.empty[A]
    def addOne(a: A): this.type =
      if !lookup.contains(a) then
        lookup = lookup.incl(a)
        elements += a
      this
    def clear(): Unit =
      elements = Vector.newBuilder[A]
      lookup = HashSet.empty
    def result(): OrderedSet[A] = new OrderedSet(elements.result(), lookup)

/** What the places of one identity give together (9.4, Q-J16), by name and by position in an array, each value with the
  * first place that gave it. A place is compared with this instead of with every place before it, which cost a document
  * that names one object n times n² / 2 comparisons.
  */
private[mapper] final class Given(val place: Int, value: Json, budget: Budget):
  private var names: ValueIndex | Null = null
  private val below                    = ArrayBuffer.empty[Given] // by the position in `names`, or in the array
  private var opened                   = false

  private def open(): Unit =
    if !opened then
      opened = true
      value match
        case o: Json.Obj =>
          names = new ValueIndex(budget)
          take(o, place, null)
        case Json.Arr(es) => es.foreach(e => below += new Given(place, e, budget))
        case _            => ()

  private def take(o: Json.Obj, by: Int, skip: String | Null): Unit =
    var i = 0
    while i < o.fields.size do
      val (k, v) = o.fields(i)
      if (skip == null || k != skip) && o.isLast(i) then
        val at = names.nn.find(k)
        if at >= 0 then below(at).add(v, by, null)
        else
          val _ = names.nn.add(k)
          below += new Given(by, v, budget)
      i += 1

  /** The first place whose value for something `json` gives too is another one, or `null`: objects on the names both
    * give (but `skip`), arrays element by element and of the same length, values by equality.
    */
  def conflict(json: Json, skip: String | Null): Given.Conflict | Null = (value, json) match
    case (a, b) if a.eq(b) && !opened => null
    case (_: Json.Obj, o: Json.Obj) =>
      open()
      var first: Given.Conflict | Null = null
      var i                            = 0
      while i < o.fields.size && (first == null || first.nn.place > 0) do
        val (k, v) = o.fields(i)
        if (skip == null || k != skip) && o.isLast(i) then
          val at = names.nn.find(k)
          if at >= 0 then first = Given.earlier(first, below(at).conflict(v, null), k)
        i += 1
      first
    case (Json.Arr(xs), Json.Arr(ys)) =>
      if xs.size != ys.size then new Given.Conflict(place, Nil)
      else
        open()
        var first: Given.Conflict | Null = null
        var i                            = 0
        while i < ys.size && (first == null || first.nn.place > 0) do
          first = Given.earlier(first, below(i).conflict(ys(i), null), i)
          i += 1
        first
    case (a, b) => if a == b then null else new Given.Conflict(place, Nil)

  /** Adds what `json` gives at the place `by`; they do not disagree ([[conflict]]). */
  def add(json: Json, by: Int, skip: String | Null): Unit = (value, json) match
    case (a, b) if a.eq(b) => ()
    case (_: Json.Obj, o: Json.Obj) =>
      open()
      take(o, by, skip)
    case (_: Json.Arr, Json.Arr(ys)) =>
      open()
      var i = 0
      while i < ys.size do
        below(i).add(ys(i), by, null)
        i += 1
    case _ => ()

private[mapper] object Given:
  /** The place that gave another value, and where below it. */
  final class Conflict(val place: Int, val at: List[Any])

  private def earlier(first: Conflict | Null, found: Conflict | Null, step: Any): Conflict | Null =
    if found == null || (first != null && first.nn.place <= found.nn.place) then first
    else new Conflict(found.nn.place, step :: found.nn.at)
