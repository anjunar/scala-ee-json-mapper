package com.anjunar.scalaee.json.j0.bench

import java.lang.management.ManagementFactory
import java.util.UUID

import com.anjunar.json.mapper.JsonMapper as OldMapper
import com.anjunar.scala.universe.TypeResolver
import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.json.j0.bench.model.*
import com.anjunar.scalaee.json.j0.bench.old.*
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.resolution.PropertyResolver

/** The JVM measurements of J0 (docs/ARCHITECTURE.md 21.1, scope 7, and B-J3): write a page of 50 posts with the new
  * mapper and with json-mapper 1.2.0; the allocation of the new walk against a tree built by hand; the JVM's number
  * text, the shared algorithm against the JDK's own shortest digits. Medians of interleaved rounds after a warm-up;
  * allocation from com.sun.management.ThreadMXBean. Numbers for the report, not golden files.
  */
object Bench:
  val posts             = 50
  private val threads   = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]
  private var sink: Any = null

  def id(i: Int): UUID       = new UUID(0x1234L, i.toLong)
  def text(i: Int): String   = s"Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do eiusmod tempor $i"
  def ratio(i: Int): Double  = i / 7.0

  def plainPage(): Page =
    Page(
      Vector.tabulate(posts) { i =>
        Post(id(i), User(id(1000 + i), s"user$i", "Ada", "Lovelace", s"user$i@example.org"), text(i), 1700000000000L + i, i % 17, ratio(i),
          List("scala", "json", s"t$i"), Vector(Link("self", s"/posts/$i"), Link("comments", s"/posts/$i/comments")))
      },
      posts.toLong
    )

  def heldPage(): HeldPage =
    val page = HeldPage()
    page.items.setAll((0 until posts).map { i =>
      val p = HeldPost()
      val u = HeldUser()
      u.id.set(id(1000 + i)); u.nickName.set(s"user$i"); u.firstName.set("Ada"); u.lastName.set("Lovelace"); u.email.set(s"user$i@example.org")
      p.id.set(id(i)); p.author.set(u); p.text.set(text(i)); p.created.set(1700000000000L + i); p.likes.set(i % 17); p.ratio.set(ratio(i))
      p.tags.setAll(Seq("scala", "json", s"t$i")); p.links.setAll(Seq(Link("self", s"/posts/$i"), Link("comments", s"/posts/$i/comments")))
      p
    })
    page.total.set(posts.toLong)
    page

  def oldPage(): PageDto =
    val page = PageDto()
    for i <- 0 until posts do
      val p = PostDto()
      val u = UserDto()
      u.id = id(1000 + i); u.nickName = s"user$i"; u.firstName = "Ada"; u.lastName = "Lovelace"; u.email = s"user$i@example.org"
      p.id = id(i); p.author = u; p.text = text(i); p.created = 1700000000000L + i; p.likes = i % 17; p.ratio = ratio(i)
      p.tags.add("scala"); p.tags.add("json"); p.tags.add(s"t$i")
      val self = LinkDto(); self.rel = "self"; self.href = s"/posts/$i"
      val comments = LinkDto(); comments.rel = "comments"; comments.href = s"/posts/$i/comments"
      p.links.add(self); p.links.add(comments)
      page.items.add(p)
    page.total = posts.toLong
    page

  /** The same tree as the mapper's, built by hand: what a walk cannot avoid allocating (B-J3). */
  def handTree(page: Page): Json =
    def user(u: User): Json =
      new Json.Obj(Vector("id" -> Json.Str(u.id.toString), "nickName" -> Json.Str(u.nickName), "firstName" -> Json.Str(u.firstName),
        "lastName" -> Json.Str(u.lastName), "email" -> Json.Str(u.email)))
    def post(p: Post): Json =
      new Json.Obj(Vector("id" -> Json.Str(p.id.toString), "author" -> user(p.author), "text" -> Json.Str(p.text),
        "created" -> Json.Num(p.created), "likes" -> Json.Num(p.likes), "ratio" -> Json.Num(Numbers.formatDouble(p.ratio)),
        "tags" -> Json.Arr(p.tags.iterator.map(Json.Str(_)).toVector),
        "links" -> Json.Arr(p.links.map(l => new Json.Obj(Vector("rel" -> Json.Str(l.rel), "href" -> Json.Str(l.href)))))))
    new Json.Obj(Vector("items" -> Json.Arr(page.items.map(post)), "total" -> Json.Num(page.total)))

  /** The hand-built tree again, with a VectorBuilder per object and array as the J0 writer has: how much of the walk's
    * allocation is the builders'.
    */
  def builderTree(page: Page): Json =
    def obj(fields: (String, Json)*): Json =
      val b = new scala.collection.immutable.VectorBuilder[(String, Json)]
      fields.foreach(b += _)
      new Json.Obj(b.result())
    def arr(es: Iterator[Json]): Json =
      val b = new scala.collection.immutable.VectorBuilder[Json]
      es.foreach(b += _)
      Json.Arr(b.result())
    def user(u: User): Json =
      obj("id" -> Json.Str(u.id.toString), "nickName" -> Json.Str(u.nickName), "firstName" -> Json.Str(u.firstName),
        "lastName" -> Json.Str(u.lastName), "email" -> Json.Str(u.email))
    def post(p: Post): Json =
      obj("id" -> Json.Str(p.id.toString), "author" -> user(p.author), "text" -> Json.Str(p.text), "created" -> Json.Num(p.created),
        "likes" -> Json.Num(p.likes), "ratio" -> Json.Num(Numbers.formatDouble(p.ratio)), "tags" -> arr(p.tags.iterator.map(Json.Str(_))),
        "links" -> arr(p.links.iterator.map(l => obj("rel" -> Json.Str(l.rel), "href" -> Json.Str(l.href)))))
    obj("items" -> arr(page.items.iterator.map(post)), "total" -> Json.Num(page.total))

  def withoutTypes(j: Json): Json = j match
    case o: Json.Obj  => new Json.Obj(o.fields.filter(_._1 != "@type").map((k, v) => k -> withoutTypes(v)))
    case Json.Arr(es) => Json.Arr(es.map(withoutTypes))
    case other        => other

  final case class Task(label: String, body: () => Any)

  def main(args: Array[String]): Unit =
    val mapper  = JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build()
    val old     = new OldMapper()
    val oldType = TypeResolver.resolve(classOf[PageDto])
    val page    = plainPage()
    val held    = heldPage()
    val dto     = oldPage()

    println(s"java ${System.getProperty("java.version")}, ${System.getProperty("java.vm.name")}; page of $posts posts")
    val oldText = old.serialize(dto, oldType)
    val newText = mapper.write(page).render
    println(s"json-mapper 1.2.0 writes ${oldText.length} chars: ${oldText.take(160)}...")
    println(s"the new mapper writes ${newText.length} chars: ${newText.take(160)}...")
    println(s"same document without @type: ${withoutTypes(Json.parse(oldText)) == Json.parse(newText)}")
    println(s"holders write the same: ${mapper.write(held) == mapper.write(page)}; the hand-built tree is the same: ${handTree(page) == mapper.write(page)}")

    val doubles = (0 until posts).map(ratio).toArray
    val tasks = Vector(
      Task("json-mapper 1.2.0 serialize (String)", () => old.serialize(dto, oldType)),
      Task("new write, constructor vars (tree)", () => mapper.write(page)),
      Task("new write, constructor vars (String)", () => mapper.write(page).render),
      Task("new write, holders (String)", () => mapper.write(held).render),
      Task("tree built by hand", () => handTree(page)),
      Task("tree built by hand (String)", () => handTree(page).render),
      Task("formatDouble x 50 (JDK digits)", () => doubles.foreach(d => sink = Numbers.formatDouble(d))),
      Task("exactDouble x 50", () => doubles.foreach(d => sink = Numbers.exactDouble(d))),
      Task("tree by hand with VectorBuilders", () => builderTree(page))
    )
    val ops    = 200
    val rounds = 15
    val warmUntil = System.nanoTime() + 8_000_000_000L
    while System.nanoTime() < warmUntil do tasks.foreach(t => sink = t.body())
    val times = Array.fill(tasks.size)(new Array[Double](rounds))
    for r <- 0 until rounds; (t, k) <- tasks.zipWithIndex do
      val t0 = System.nanoTime()
      var i  = 0
      while i < ops do { sink = t.body(); i += 1 }
      times(k)(r) = (System.nanoTime() - t0) / 1000.0 / ops
    val bytes = tasks.map { t =>
      val a0 = threads.getCurrentThreadAllocatedBytes
      var i  = 0
      while i < ops do { sink = t.body(); i += 1 }
      (threads.getCurrentThreadAllocatedBytes - a0).toDouble / ops
    }
    println(f"${"task"}%-40s ${"us/op"}%10s ${"bytes/op"}%12s")
    for (t, k) <- tasks.zipWithIndex do
      val ts = times(k).sorted
      println(f"${t.label}%-40s ${ts(rounds / 2)}%10.1f ${bytes(k)}%12.0f")
    val properties = posts * (8 + 5 + 2 * 2) + 2
    println(f"B-J3: the walk allocates ${bytes(1) - bytes(4)}%.0f bytes per page more than the hand-built tree: ${(bytes(1) - bytes(4)) / properties}%.1f per property ($properties properties)")
    println(f"B-J3: of that, VectorBuilders instead of exact-size vectors: ${bytes(8) - bytes(4)}%.0f bytes per page")

    // A-J3 on the JVM: formatDouble (the JDK's shortest digits) against the shared algorithm
    val rnd     = new java.util.Random(42)
    var checked = 0
    var differ  = 0
    val shown   = Vector.newBuilder[String]
    while checked < 1_000_000 do
      val d = if checked % 2 == 0 then java.lang.Double.longBitsToDouble(rnd.nextLong()) else rnd.nextDouble() * Math.pow(10, rnd.nextInt(40) - 20)
      if !d.isNaN && !d.isInfinite && d != 0.0 then
        checked += 1
        val a = Numbers.exactDouble(d)
        val b = Numbers.formatDouble(d)
        if a != b then
          differ += 1
          if differ <= 5 then shown += s"  ${java.lang.Long.toHexString(java.lang.Double.doubleToRawLongBits(d))}: exactDouble $a, formatDouble $b"
    println(s"A-J3: $checked doubles, formatDouble (the JDK's digits) differs from exactDouble in $differ")
    shown.result().foreach(println)
    for d <- Seq(Double.MinPositiveValue, 2 * Double.MinPositiveValue, 1e23, 2e-323, 9007199254740993.0) do
      println(s"  ${java.lang.Double.toString(d)}: exactDouble ${Numbers.exactDouble(d)}, formatDouble ${Numbers.formatDouble(d)}")
    if sink == null then println("")
