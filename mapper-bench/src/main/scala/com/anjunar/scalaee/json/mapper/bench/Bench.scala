package com.anjunar.scalaee.json.mapper.bench

import java.lang.management.ManagementFactory
import java.util.UUID

import com.anjunar.json.mapper.JsonMapper as OldMapper
import com.anjunar.scala.universe.TypeResolver
import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.json.mapper.*
import com.anjunar.scalaee.json.mapper.bench.model.*
import com.anjunar.scalaee.json.mapper.bench.old.*
import com.anjunar.scalaee.json.mapper.spi.AccessControl
import com.anjunar.scalaee.property.path.each
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.Reflection

/** The budgets of phase J2 (docs/ARCHITECTURE.md 18.2) on HotSpot:
  *
  *   - B-J1: `write` of a page of 50 posts and of one post, against json-mapper 1.2.0 on the same documents;
  *   - B-J3: what the walk allocates beyond the tree it builds (binding lookup, view step, `permitAll`);
  *   - B-J6: `preload` of the bench's classes, cold (first in the JVM) and warm (a new mapper).
  *
  * Medians of interleaved rounds after a warm-up; allocation from com.sun.management.ThreadMXBean. Numbers for the
  * report (docs/j2/report.md), not golden files.
  */
object Bench:
  val posts             = 50
  private val threads   = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]
  private var sink: Any = null

  def id(i: Int): UUID      = new UUID(0x1234L, i.toLong)
  def text(i: Int): String  = s"Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do eiusmod tempor $i"
  def ratio(i: Int): Double = i / 7.0

  def post(i: Int): Post =
    Post(id(i), User(id(1000 + i), s"user$i", "Ada", "Lovelace", s"user$i@example.org"), text(i), 1700000000000L + i, i % 17, ratio(i),
      List("scala", "json", s"t$i"), Vector(Link("self", s"/posts/$i"), Link("comments", s"/posts/$i/comments")))

  def plainPage(): Page = Page(Vector.tabulate(posts)(post), posts.toLong)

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

  def oldPost(i: Int): PostDto =
    val p = PostDto()
    val u = UserDto()
    u.id = id(1000 + i); u.nickName = s"user$i"; u.firstName = "Ada"; u.lastName = "Lovelace"; u.email = s"user$i@example.org"
    p.id = id(i); p.author = u; p.text = text(i); p.created = 1700000000000L + i; p.likes = i % 17; p.ratio = ratio(i)
    p.tags.add("scala"); p.tags.add("json"); p.tags.add(s"t$i")
    val self = LinkDto(); self.rel = "self"; self.href = s"/posts/$i"
    val comments = LinkDto(); comments.rel = "comments"; comments.href = s"/posts/$i/comments"
    p.links.add(self); p.links.add(comments)
    p

  def oldPage(): PageDto =
    val page = PageDto()
    for i <- 0 until posts do page.items.add(oldPost(i))
    page.total = posts.toLong
    page

  /** The same tree as the mapper's, built by hand at exact sizes: what a walk cannot avoid allocating (B-J3). */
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

  /** The hand-built tree with a VectorBuilder per object and array, as the writer builds them. */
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

  /** json-mapper 1.2.0 writes `@type` on every object; the new mapper only at polymorphic positions (6.7). */
  def withoutTypes(j: Json): Json = j match
    case o: Json.Obj  => new Json.Obj(o.fields.filter(_._1 != "@type").map((k, v) => k -> withoutTypes(v)))
    case Json.Arr(es) => Json.Arr(es.map(withoutTypes))
    case other        => other

  final case class Task(label: String, body: () => Any)

  def main(args: Array[String]): Unit =
    // B-J6 first, while nothing is loaded: a fresh mapper's preload of every class the bench maps.
    val classes = Seq(Reflection.of[Page], Reflection.of[HeldPage])
    val c0      = System.nanoTime()
    JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build().preload(classes*)
    val cold = (System.nanoTime() - c0) / 1e6

    val mapper  = JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build()
    val old     = new OldMapper()
    val oldType = TypeResolver.resolve(classOf[PageDto])
    val oldPostType = TypeResolver.resolve(classOf[PostDto])
    val page    = plainPage()
    val held    = heldPage()
    val dto     = oldPage()
    val one     = post(7)
    val oneDto  = oldPost(7)
    val listView = View[Page](_.items.each.id, _.items.each.text, _.items.each.author.nickName, _.items.each.tags, _.total)

    println(s"java ${System.getProperty("java.version")}, ${System.getProperty("java.vm.name")}; page of $posts posts")
    val oldText = old.serialize(dto, oldType)
    val newText = mapper.write(page).render
    println(s"json-mapper 1.2.0 writes ${oldText.length} chars, the new mapper ${newText.length}")
    println(s"the same document but for @type: ${withoutTypes(Json.parse(oldText)) == Json.parse(newText)}; one post the same: ${withoutTypes(Json.parse(old.serialize(oneDto, oldPostType))) == mapper.write(one)}")
    println(s"holders write the same: ${mapper.write(held) == mapper.write(page)}; the hand-built tree is the same: ${handTree(page) == mapper.write(page)}")

    val tasks = Vector(
      Task("json-mapper 1.2.0, page (String)", () => old.serialize(dto, oldType)),
      Task("new write, page, constructor vars (tree)", () => mapper.write(page)),
      Task("new write, page, constructor vars (String)", () => mapper.write(page).render),
      Task("new write, page, holders (String)", () => mapper.write(held).render),
      Task("new write, page, a list view (String)", () => mapper.write(page, listView).render),
      Task("json-mapper 1.2.0, one post (String)", () => old.serialize(oneDto, oldPostType)),
      Task("new write, one post (String)", () => mapper.write(one).render),
      Task("tree built by hand, exact sizes", () => handTree(page)),
      Task("tree built by hand, VectorBuilders", () => builderTree(page))
    )
    val ops       = 200
    val rounds    = 15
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
    def median(k: Int) = times(k).sorted.apply(rounds / 2)
    println(f"${"task"}%-44s ${"us/op"}%10s ${"bytes/op"}%12s")
    for (t, k) <- tasks.zipWithIndex do println(f"${t.label}%-44s ${median(k)}%10.1f ${bytes(k)}%12.0f")
    println(f"B-J1: page ${median(2) / median(0)}%.2f times json-mapper 1.2.0's time (holders ${median(3) / median(0)}%.2f), one post ${median(6) / median(5)}%.2f")
    val properties = posts * (8 + 5 + 2 * 2) + 2
    println(f"B-J3: the walk allocates ${bytes(1)}%.0f bytes per page, the tree built by hand at exact sizes ${bytes(7)}%.0f: ${(bytes(1) - bytes(7)) / properties}%.1f bytes per property beyond the tree ($properties properties; below zero: the walk allocates less)")
    println(f"B-J3: a VectorBuilder per object and array, as J0 and the first J2 draft had it, costs ${bytes(8) - bytes(7)}%.0f bytes per page more")

    val w0 = System.nanoTime()
    var n  = 0
    while n < 100 do
      JsonMapper.builder.properties(new PropertyResolver).access(AccessControl.permitAll).build().preload(classes*)
      n += 1
    val warm = (System.nanoTime() - w0) / 1e6 / 100
    println(f"B-J6: preload of ${classes.map(_.name).mkString(", ")} and what they reach: cold $cold%.1f ms, warm $warm%.3f ms per new mapper")
    if sink == null then println("")
