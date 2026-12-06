import java.nio.charset.StandardCharsets.UTF_8

import scala.collection.mutable

import sbt.*
import sbt.util.Logger

/** The source and dependency scan of docs/ARCHITECTURE.md 21.3 for `scala-ee-json` (4.1, 4.2):
  *
  *   1. its sources mention no `java.lang.reflect`, no `jakarta.`, no `javax.` and no package of another module of the
  *      family (`com.anjunar.` outside `com.anjunar.scalaee.json`);
  *   2. its resolved compile dependencies, on the JVM and on Scala.js, are the Scala library and, on Scala.js, Scala.js's
  *      own libraries: nothing else.
  */
object SourceScan {
  private val forbidden: Seq[(scala.util.matching.Regex, String)] = Seq(
    """java\.lang\.reflect""".r                          -> "java.lang.reflect",
    """\bjakarta\.""".r                                  -> "a Jakarta API",
    """\bjavax\.""".r                                    -> "a javax API",
    """com\.anjunar\.(?!scalaee\.json\b)[a-z]""".r       -> "another module of the family"
  )

  /** Artifacts every Scala 3 program has: the Scala library, and Scala.js's own libraries on Scala.js. */
  private val allowed: Seq[String] = Seq("scala-library", "scala3-library", "scalajs-library", "scalajs-scalalib",
    "scalajs-javalib", "scala3-library_sjs1")

  def run(sourceRoots: Seq[File], jvmDeps: Seq[File], jsDeps: Seq[File], report: File, log: Logger): Unit = {
    val text     = new StringBuilder
    var failures = 0
    text ++= "Source and dependency scan (docs/ARCHITECTURE.md 21.3, 4.1, 4.2) of scala-ee-json\n"
    val sources = sourceRoots.flatMap(r => (r ** "*.scala").get()).sortBy(_.getPath)
    if (sources.isEmpty) sys.error(s"sourceScan: no sources under ${sourceRoots.mkString(", ")}")
    text ++= s"sources: ${sources.size} files under ${sourceRoots.map(_.getName).mkString(", ")}\n"
    for (f <- sources; (line, i) <- IO.readLines(f, UTF_8).zipWithIndex; (re, what) <- forbidden if re.findFirstIn(line).nonEmpty) {
      failures += 1
      text ++= s"VIOLATION: ${f.getName}:${i + 1}: $what: ${line.trim}\n"
    }
    def deps(label: String, files: Seq[File]): Unit = {
      text ++= s"$label compile dependencies: ${files.size}\n"
      for (f <- files.sortBy(_.getName)) {
        val ok = allowed.exists(a => f.getName.startsWith(a))
        text ++= s"  ${if (ok) "ok" else "VIOLATION"} ${f.getName}\n"
        if (!ok) failures += 1
      }
    }
    deps("JVM", jvmDeps)
    deps("Scala.js", jsDeps)
    text ++= s"result: ${if (failures == 0) "PASS" else "FAIL"} ($failures violations)\n"
    IO.write(report, text.toString, UTF_8)
    text.toString.linesIterator.foreach(l => if (l.contains("VIOLATION")) log.error(l) else log.info(l))
    if (failures > 0) sys.error(s"forbiddenApiCheck: $failures violations; see $report")
  }
}
