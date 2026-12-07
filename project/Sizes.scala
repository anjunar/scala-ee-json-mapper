import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets.UTF_8
import java.util.zip.GZIPOutputStream

import sbt.*
import sbt.util.Logger

/** B-J4 (J0, J6; copied from j0/project): the size of each program's fullLinkJS bundle, raw and gzipped (level 9), in one table. */
object Sizes {
  private def gzip(bytes: Array[Byte]): Int = {
    val out = new ByteArrayOutputStream()
    val gz  = new GZIPOutputStream(out) { `def`.setLevel(9) }
    gz.write(bytes)
    gz.close()
    out.size()
  }

  def report(programs: Seq[(String, File)], out: File, log: Logger): Unit = {
    val rows = programs.map { case (name, dir) =>
      val bytes = IO.readBytes(dir / "main.js")
      (name, bytes.length, gzip(bytes))
    }
    val base  = rows.head
    val lines = Seq("B-J4: fullLinkJS bundles (main.js), bytes; gzip at level 9", f"${"program"}%-12s ${"raw"}%10s ${"gzip"}%10s ${"raw vs first"}%14s ${"gzip vs first"}%14s") ++
      rows.map { case (n, raw, gz) => f"$n%-12s $raw%10d $gz%10d ${raw - base._2}%+14d ${gz - base._3}%+14d" }
    IO.write(out, lines.mkString("", "\n", "\n"), UTF_8)
    lines.foreach(l => log.info("[size] " + l))
  }
}
