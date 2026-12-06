package com.anjunar.scalaee.json.j0.probe

import scala.scalajs.js

import com.anjunar.scalaee.json.{Json, Numbers}
import com.anjunar.scalaee.json.js.JsJson
import com.anjunar.scalaee.json.j0.Setup
import com.anjunar.scalaee.json.j0.model.*
import com.anjunar.scalaee.json.mapper.*

/** The browser measurements of J0 (docs/ARCHITECTURE.md 21.1, scopes 5 and 6), run with node on the fullLinkJS
  * output. Numbers for the report, not golden files: they vary with the machine.
  *
  *  1. B-J5: the seam. The JSON layer's reader against JSON.parse followed by JsJson.fromJs, on a page of posts.
  *  2. A-J3: the number writer against JavaScript's own Number::toString, which it imitates.
  *  3. A-J5: the cost of a baseline difference (Tracked.isChanged and changes) per keystroke.
  *  4. JSON.parse puts integer-like keys first; what the seam makes of a map with such keys.
  *
  * JSON.stringify is called through js.Dynamic: Reflection's TASTy inspector cannot read a file that calls the
  * js.JSON.stringify facade ("undefined: scala.scalajs.js.JSON.stringify"), a finding for Reflection.
  */
object Probe:
  private def now(): Double = js.Dynamic.global.performance.now().asInstanceOf[Double]
  private var sink: Any     = null

  /** The median of `runs` timed runs after `warm` untimed ones, in milliseconds. */
  private def time(warm: Int, runs: Int)(body: => Any): Double =
    for _ <- 0 until warm do sink = body
    val ts = Array.fill(runs) { val t0 = now(); sink = body; now() - t0 }
    java.util.Arrays.sort(ts)
    ts(runs / 2)

  private def ms(d: Double): String = f"$d%.3f ms"

  def main(args: Array[String]): Unit =
    seam()
    numbers()
    tracking()
    keyOrder()
    if sink == null then println("")

  /** A page of posts as the anjunar timeline sends it, about `posts` * 520 bytes. */
  def document(posts: Int): String =
    val b = new StringBuilder
    b ++= "{\"total\":" ++= posts.toString ++= ",\"items\":["
    for i <- 0 until posts do
      if i > 0 then b += ','
      val id = "00000000-0000-0000-0000-" + ("000000000000" + i).takeRight(12)
      b ++= s"""{"@type":"Post","id":"$id","author":{"id":"$id","nickName":"user$i","firstName":"Ada","lastName":"Lovelace","image":null},"""
      b ++= s""""text":"Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do eiusmod tempor \\u00e9 $i","created":${1700000000000L + i},"""
      b ++= s""""likes":${i % 17},"ratio":${Numbers.formatDouble(i / 7.0)},"tags":["scala","json","t$i"],"""
      b ++= s""""links":[{"rel":"self","href":"/posts/$i"},{"rel":"comments","href":"/posts/$i/comments"}]}"""
    b ++= "]}"
    b.toString

  def seam(): Unit =
    println("== seam (B-J5)")
    for posts <- Seq(20, 200, 2000) do
      val text   = document(posts)
      val ours   = Json.parse(text)
      val viaJs  = JsJson.fromJs(js.JSON.parse(text))
      val runs   = if posts >= 2000 then 15 else 41
      val reader = time(10, runs)(Json.parse(text))
      val native = time(10, runs)(js.JSON.parse(text))
      val seam   = time(10, runs)(JsJson.fromJs(js.JSON.parse(text)))
      val render = time(10, runs)(ours.render)
      val stringify = time(10, runs)(js.Dynamic.global.JSON.stringify(JsJson.toJs(ours)))
      println(s"$posts posts, ${text.length / 1024} kB: equal trees ${ours == viaJs}")
      println(s"  read:  reader ${ms(reader)}; JSON.parse ${ms(native)}; JSON.parse + fromJs ${ms(seam)}")
      println(s"  write: render ${ms(render)}; toJs + JSON.stringify ${ms(stringify)}")

  def numbers(): Unit =
    println("== numbers (A-J3)")
    val rnd = new java.util.Random(42)
    def finite(n: Int)(next: => Double): Vector[Double] = Iterator.continually(next).filter(d => !d.isNaN && !d.isInfinite).take(n).toVector
    val samples = Seq(
      "random bit patterns" -> finite(20000)(java.lang.Double.longBitsToDouble(rnd.nextLong())),
      "nextDouble"          -> finite(20000)(rnd.nextDouble()),
      "integers"            -> finite(20000)(rnd.nextInt().toDouble),
      "large integers"      -> finite(20000)(rnd.nextLong().toDouble),
      "cents"               -> finite(20000)(rnd.nextInt(10000000) / 100.0),
      "small"               -> finite(20000)(rnd.nextDouble() * 1e-9)
    )
    samples.foreach { (label, ds) =>
      val native = (d: Double) => js.Dynamic.global.String(d).asInstanceOf[String]
      val bad    = ds.filter(d => Numbers.exactDouble(d) != native(d))
      val ours   = time(3, 9)(ds.foreach(d => sink = Numbers.exactDouble(d)))
      val theirs = time(3, 9)(ds.foreach(d => sink = native(d)))
      println(s"$label: ${ds.size} doubles, ${bad.size} differ; exactDouble ${ms(ours / ds.size * 1000)} per 1000, String(d) ${ms(theirs / ds.size * 1000)} per 1000")
      bad.take(3).foreach(d => println(s"  ${java.lang.Long.toHexString(java.lang.Double.doubleToRawLongBits(d))}: ${Numbers.exactDouble(d)} vs ${native(d)}"))
    }

  def tracking(): Unit =
    println("== tracking (A-J5)")
    val mapper = Setup.plain
    for n <- Seq(10, 100, 1000) do
      val p = Profile(name = "Ada", age = 36, contacts = Vector.tabulate(n)(i => Contact("mail", s"a$i@example.org")), settings = Map("theme" -> "dark"))
      val t = mapper.track(p, View.all[Profile], always = Set("version"))
      val unchanged = time(20, 51)(t.isChanged)
      p.name = "Ada L"
      p.contacts = p.contacts.updated(n / 2, Contact("phone", "1"))
      val changed = time(20, 51)(t.isChanged)
      val changes = time(20, 51)(t.changes)
      val write   = time(20, 51)(mapper.write(p))
      println(s"Profile with $n contacts: isChanged ${ms(unchanged)} unchanged, ${ms(changed)} changed; changes ${ms(changes)}; write ${ms(write)}")
    val c = Customer()
    c.tags.setAll(Seq("a", "b", "c"))
    val t = mapper.track(c, View.all[Customer])
    val unchanged = time(20, 51)(t.isChanged)
    c.name.set("Ada")
    val changes = time(20, 51)(t.changes)
    println(s"Customer (holders): isChanged ${ms(unchanged)}; changes ${ms(changes)}: ${t.changes.render}")

  def keyOrder(): Unit =
    println("== key order")
    val text = """{"b":1,"2":2,"a":3,"1":4,"-1":5,"01":6}"""
    println(s"document:             $text")
    println(s"reader:               ${Json.parse(text).render}")
    println(s"JSON.parse + fromJs:  ${JsJson.fromJs(js.JSON.parse(text)).render}")
    val p = Setup.plain.read[Profile](JsJson.fromJs(js.JSON.parse("""{"settings":{"b":"x","2":"y","a":"z","1":"w"}}""")))
    println(s"a map read via the seam: ${p.settings.keys.mkString(", ")}")
    val q = Setup.plain.read[Profile](Json.parse("""{"settings":{"b":"x","2":"y","a":"z","1":"w"}}"""))
    println(s"the same via the reader: ${q.settings.keys.mkString(", ")}")
