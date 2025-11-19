package MealPlaning.repo

import MealPlaning.model.{MealItem, MealType}
import java.nio.file.{Files, Paths, Path, StandardOpenOption}
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import scala.jdk.CollectionConverters._
import scala.util.Try

object MealPlanRepository {
  
  private val csvPath: Path = Paths.get("src/main/resources/data/meal.csv")
  private val UTF8 = StandardCharsets.UTF_8

  private def ensure(): Unit = {
    val parent = csvPath.getParent
    if (parent != null && Files.notExists(parent)) Files.createDirectories(parent)
    if (Files.notExists(csvPath)) {
      val header = "date,meal,name,grams\n"
      Files.write(
        csvPath,
        header.getBytes(UTF8),
        StandardOpenOption.CREATE,
        StandardOpenOption.TRUNCATE_EXISTING
      )
    }
  }

  def saveFor(date: LocalDate, items: Seq[MealItem]): Unit = synchronized {
    ensure()
    val allLines = Files.readAllLines(csvPath, UTF8).asScala.toList

    val (header, rows) = allLines match {
      case Nil => ("date,meal,name,grams", Nil)
      case h :: tail => (h, tail)
    }

    val kept = rows.filterNot(_.startsWith(date.toString + ","))
    val newRows = items.map(i => s"${date.toString},${i.meal.label},${esc(i.name)},${i.grams}")
    val body = (header +: (kept ++ newRows)).mkString("\n") + "\n"

    Files.write(
      csvPath,
      body.getBytes(UTF8),
      StandardOpenOption.TRUNCATE_EXISTING,
      StandardOpenOption.CREATE
    )
  }
  
  def loadFor(date: LocalDate): List[MealItem] = {
    ensure()
    Files.readAllLines(csvPath, UTF8).asScala
      .drop(1) // header
      .filter(_.startsWith(date.toString + ","))
      .flatMap(parse)
      .toList
  }

  // ================= helpers =================

  private def parse(line: String): Option[MealItem] = {
    val c = splitCsv(line)
    if (c.length < 4) return None
    for {
      meal  <- MealType.fromString(c(1))
      grams <- Try(c(3).toInt).toOption
    } yield MealItem(meal, unesc(c(2)), grams)
  }

  private def esc(s: String): String =
    if (s.exists(ch => ch == ',' || ch == '"' || ch == '\n'))
      "\"" + s.replace("\"", "\"\"") + "\""
    else s

  private def unesc(s: String): String =
    s.stripPrefix("\"").stripSuffix("\"").replace("\"\"", "\"")

  /** CSV splitter with quote support. */
  private def splitCsv(s: String): Array[String] = {
    val out = scala.collection.mutable.ArrayBuffer.empty[String]
    val b = new StringBuilder
    var inQ = false
    var i = 0
    while (i < s.length) {
      val ch = s.charAt(i)
      if (inQ) {
        if (ch == '"') {
          if (i + 1 < s.length && s.charAt(i + 1) == '"') { b += '"'; i += 1 }
          else inQ = false
        } else b += ch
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
