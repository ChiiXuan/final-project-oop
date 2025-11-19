package MealPlaning.repo

import MealPlaning.model.{Food, NutritionFacts}
import java.nio.file.{Files, Paths, Path, StandardOpenOption}
import java.nio.charset.StandardCharsets
import scala.jdk.CollectionConverters._
import scala.util.Try

object FoodRepository {
  
  private val csvPath: Path = Paths.get("src/main/resources/data/foodlist.csv")
  
  def load(): Seq[Food] = {
    if (Files.notExists(csvPath)) return Seq.empty

    val lines = Files.readAllLines(csvPath, StandardCharsets.UTF_8).asScala
      .map(_.trim)
      .filter(_.nonEmpty)
      .toVector

    if (lines.isEmpty) return Seq.empty

    val header = lines.head.toLowerCase.replaceAll("\\s+", "")
    val body   = lines.tail

    header match {
      case "name,category,servingamount,servingunit,kcal,carbs,protein,fat" =>
        body.flatMap(parse8)

      case "name,category,kcal,carbs,protein,fat" =>
        body.flatMap(parse6)

      case _ =>
        val as8 = body.flatMap(parse8)
        if (as8.nonEmpty) as8 else body.flatMap(parse6)
    }
  }
  
  def save(items: Seq[Food]): Unit = {
    val header = "name,category,servingAmount,servingUnit,kcal,carbs,protein,fat"
    val rows   = items.map(format8).mkString("\n")
    val body   = if (rows.isEmpty) header + "\n" else header + "\n" + rows + "\n"
    Files.createDirectories(csvPath.getParent)
    Files.write(
      csvPath,
      body.getBytes(StandardCharsets.UTF_8),
      StandardOpenOption.CREATE,
      StandardOpenOption.TRUNCATE_EXISTING
    )
  }

  // ───────────────────────── Parsers ─────────────────────────

  private def parse8(line: String): Option[Food] = {
    splitCsv(line) match {
      case Array(name, cat, amtS, unitS, kcalS, carbsS, protS, fatS) =>
        for {
          kcal <- toInt(kcalS)
          carbs <- toDouble(carbsS)
          prot <- toDouble(protS)
          fat  <- toDouble(fatS)
        } yield {
          val amountOpt = toDouble(amtS)
          val unitOpt   = Option(unitS).map(_.trim).filter(_.nonEmpty)
          Food(
            name = unquote(name),
            category = defaultIfBlank(unquote(cat), "Other"),
            nutrition = NutritionFacts(kcal, carbs, prot, fat),
            servingAmount = amountOpt,
            servingUnit = unitOpt
          )
        }
      case _ => None
    }
  }
  
  private val ServingR =
    """^\s*(.*?)\s*(?:\(\s*([0-9]+(?:\.[0-9]+)?)\s*([A-Za-z]+)\s*\))?\s*$""".r

  private def parse6(line: String): Option[Food] = {
    splitCsv(line) match {
      case Array(name, cat, kcalS, carbsS, protS, fatS) =>
        for {
          kcal <- toInt(kcalS)
          carbs <- toDouble(carbsS)
          prot <- toDouble(protS)
          fat  <- toDouble(fatS)
        } yield {
          val rawName = unquote(name)
          val (cleanName, amtOpt, unitOpt) = rawName match {
            case ServingR(n, a, u) =>
              (Option(n).getOrElse("").trim,
                Option(a).map(_.toDouble),
                Option(u))
            case _ =>
              (rawName, None, None)
          }
          Food(
            name = cleanName,
            category = defaultIfBlank(unquote(cat), "Other"),
            nutrition = NutritionFacts(kcal, carbs, prot, fat),
            servingAmount = amtOpt,
            servingUnit = unitOpt
          )
        }
      case _ => None
    }
  }

  // ───────────────────────── Formatting ─────────────────────────

  /** Format a Food to the 8-column schema. */
  private def format8(f: Food): String = {
    val nf = f.nutrition
    val amt  = f.servingAmount.map(fmtDouble).getOrElse("")
    val unit = f.servingUnit.getOrElse("")
    s"${esc(f.name)},${esc(f.category)},$amt,$unit,${nf.cal},${fmtDouble(nf.carbs)},${fmtDouble(nf.protein)},${fmtDouble(nf.fat)}"
  }

  // ───────────────────────── Utils ─────────────────────────

  private def toInt(s: String): Option[Int] =
    Try(s.trim.toInt).toOption

  private def toDouble(s: String): Option[Double] =
    Try(s.trim.replace(',', '.').toDouble).toOption

  private def defaultIfBlank(s: String, d: String): String =
    if (s == null || s.trim.isEmpty) d else s.trim

  private def unquote(s: String): String =
    s.stripPrefix("\"").stripSuffix("\"").trim

  /** CSV splitter with quote support (compatible with your old version). */
  private def splitCsv(s: String): Array[String] = {
    val out = scala.collection.mutable.ArrayBuffer[String]()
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

  private def esc(s: String): String = {
    val needsQuotes = s.exists(ch => ch == ',' || ch == '"' || ch == '\n')
    if (needsQuotes) "\"" + s.replace("\"", "\"\"") + "\"" else s
  }

  private def fmtDouble(d: Double): String = {
    val s = d.toString
    if (s.contains('E') || s.contains('e')) s // keep scientific as-is
    else if (s.endsWith(".0")) s.stripSuffix(".0")
    else s
  }
}
