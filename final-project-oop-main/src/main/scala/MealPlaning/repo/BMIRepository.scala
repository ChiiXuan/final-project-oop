package MealPlaning.repo

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, Paths, StandardOpenOption}
import java.time.LocalDate
import scala.jdk.CollectionConverters._
import scala.util.Try
import MealPlaning.controller.BMIEntry

object BMIRepository {
  private val UTF8 = StandardCharsets.UTF_8
  private val csvPath: Path = Paths.get("src/main/resources/data/bmi.csv")

  private def ensure(): Unit = {
    val parent = csvPath.getParent
    if (parent != null && Files.notExists(parent)) Files.createDirectories(parent)
    if (Files.notExists(csvPath)) {
      val header = "date,heightCm,weightKg,bmi\n"
      Files.write(csvPath, header.getBytes(UTF8),
        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)
    }
  }

  def loadAll(): List[BMIEntry] = {
    ensure()
    Files.readAllLines(csvPath, UTF8).asScala.drop(1).flatMap(parse).toList
  }

  def append(e: BMIEntry): Unit = synchronized {
    ensure()
    val row = s"${e.date},${fmt(e.heightCm)},${fmt(e.weightKg)},${fmt(e.bmi)}\n"
    Files.write(csvPath, row.getBytes(UTF8), StandardOpenOption.APPEND)
  }

  def delete(e: BMIEntry): Unit = synchronized {
    ensure()
    val all = Files.readAllLines(csvPath, UTF8).asScala.toList
    val header :: rows = all
    val target = s"${e.date},${fmt(e.heightCm)},${fmt(e.weightKg)},${fmt(e.bmi)}"
    val kept = rows.filterNot(_.trim == target)
    val body = (header +: kept).mkString("\n").trim + "\n"
    Files.write(csvPath, body.getBytes(UTF8), StandardOpenOption.TRUNCATE_EXISTING)
  }

  // ---- helpers ----
  private def parse(line: String): Option[BMIEntry] = {
    val c = splitCsv(line)
    if (c.length < 4) return None
    for {
      date <- Try(LocalDate.parse(c(0))).toOption
      h    <- Try(c(1).toDouble).toOption
      w    <- Try(c(2).toDouble).toOption
      bmi  <- Try(c(3).toDouble).toOption
    } yield BMIEntry(date, h, w, bmi)
  }

  private def fmt(d: Double): String = f"$d%.1f"

  private def splitCsv(s: String): Array[String] = {
    val out = scala.collection.mutable.ArrayBuffer.empty[String]
    val b = new StringBuilder
    var inQ = false
    var i = 0
    while (i < s.length) {
      val ch = s.charAt(i)
      if (inQ) {
        if (ch == '"') { if (i+1 < s.length && s.charAt(i+1) == '"') { b += '"'; i += 1 } else inQ = false }
        else b += ch
      } else {
        if (ch == ',') { out += b.result(); b.clear() }
        else if (ch == '"') inQ = true
        else b += ch
      }
      i += 1
    }
    out += b.result()
    out.toArray
  }
}
