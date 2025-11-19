package MealPlaning.repo

import MealPlaning.model.Goals
import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, Paths, StandardOpenOption}
import java.time.LocalDate
import scala.jdk.CollectionConverters.*
import scala.util.Try

object GoalRepository {
  
  private val csvPath: Path = Paths.get("src/main/resources/data/goals.csv")
  private val UTF8          = StandardCharsets.UTF_8

  private def ensure(): Unit = {
    val dir = csvPath.getParent
    if (dir != null && Files.notExists(dir)) Files.createDirectories(dir)
    if (Files.notExists(csvPath)) {
      val header = "date,kcal,protein,carbs,fat,weight\n"
      Files.write(
        csvPath,
        header.getBytes(UTF8),
        StandardOpenOption.CREATE,
        StandardOpenOption.TRUNCATE_EXISTING
      )
    }
  }
  
  def saveFor(date: LocalDate, g: Goals): Unit = synchronized {
    ensure()
    val all         = Files.readAllLines(csvPath, UTF8).asScala.toList
    val header :: rows = all
    val dateStr     = date.toString
    
    val kept = rows.filterNot(_.startsWith(dateStr + ","))

    val row =
      s"$dateStr,${g.kcalPerDay},${fmt(g.proteinPerDay)},${fmt(g.carbsPerDay)},${fmt(g.fatPerDay)},${g.targetWeight.map(fmt).getOrElse("")}"

    val body = (header.trim + "\n" + (kept :+ row).mkString("\n")).trim + "\n"
    Files.write(csvPath, body.getBytes(UTF8), StandardOpenOption.TRUNCATE_EXISTING)
  }
  
  def loadFor(date: LocalDate): Option[Goals] = {
    ensure()
    val prefix = date.toString + ","
    Files.readAllLines(csvPath, UTF8).asScala
      .drop(1)
      .find(_.startsWith(prefix))
      .flatMap(parse)
  }
  
  def load(): Option[Goals] = {
    ensure()
    val rows = Files.readAllLines(csvPath, UTF8).asScala.drop(1).filter(_.trim.nonEmpty)
    val dated = rows.flatMap { r =>
      splitCsv(r).headOption
        .flatMap(s => Try(LocalDate.parse(s)).toOption)
        .map(_ -> r)
    }
    dated.sortBy(_._1).lastOption.flatMap { case (_, line) => parse(line) }
  }
  
  def loadAll(): List[(LocalDate, Goals)] = {
    ensure()
    Files.readAllLines(csvPath, UTF8).asScala
      .drop(1)
      .filter(_.trim.nonEmpty)
      .flatMap { line =>
        splitCsv(line).headOption
          .flatMap(s => Try(LocalDate.parse(s)).toOption)
          .flatMap(d => parse(line).map(g => d -> g))
      }
      .toList
      .sortBy(_._1)
  }

  def deleteFor(date: LocalDate): Unit = synchronized {
    ensure()
    val all = Files.readAllLines(csvPath, UTF8).asScala.toList
    if (all.isEmpty) return
    val header :: rows = all
    val datePrefix = date.toString + ","
    val kept = rows.filterNot(_.startsWith(datePrefix))
    val body = (header + "\n" + kept.mkString("\n")).trim + "\n"
    Files.write(csvPath, body.getBytes(UTF8), StandardOpenOption.TRUNCATE_EXISTING)
  }
  
  def loadBetween(start: LocalDate, end: LocalDate): Map[LocalDate, Goals] =
    loadAll().collect { case (d, g) if !d.isBefore(start) && !d.isAfter(end) => d -> g }.toMap

  // ----------------- internals -----------------

  private def parse(line: String): Option[Goals] = {
    val c = splitCsv(line)
    if (c.length < 6) return None

    val dateOpt = Try(LocalDate.parse(c(0))).toOption
    val kcal    = Try(c(1).toInt).getOrElse(2000)
    val protein = Try(c(2).toDouble).getOrElse(120.0)
    val carbs   = Try(c(3).toDouble).getOrElse(250.0)
    val fat     = Try(c(4).toDouble).getOrElse(70.0)
    val weight  = Option(c(5)).map(_.trim).filter(_.nonEmpty).flatMap(s => Try(s.toDouble).toOption)

    Some(Goals(kcal, protein, carbs, fat, weight, dateOpt))
  }

  private def fmt(d: Double): String = f"$d%.1f"
  
  private def splitCsv(s: String): Array[String] = {
    val out = scala.collection.mutable.ArrayBuffer.empty[String]
    val b   = new StringBuilder
    var inQ = false
    var i   = 0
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
