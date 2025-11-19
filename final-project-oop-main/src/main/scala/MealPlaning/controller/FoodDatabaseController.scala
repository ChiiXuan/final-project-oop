package MealPlaning.controller

import MealPlaning.model._
import MealPlaning.repo.FoodRepository
import MealPlaning.util.SceneNavigator

import javafx.beans.property._
import javafx.collections.FXCollections
import javafx.collections.transformation.{FilteredList, SortedList}
import javafx.fxml.FXML
import javafx.scene.control._
import javafx.scene.image.ImageView
import javafx.application.Platform
import javafx.scene.control.Button

import scala.io.Source
import scala.util.Try
import scala.jdk.CollectionConverters._

final class FoodDatabaseController {

  // ---------- Header ----------
  @FXML private var profileImage: ImageView = _
  @FXML private var btnBMI: Button = _
  @FXML private var btnFoodDB: Button = _
  @FXML private var btnPlanner: Button = _
  @FXML private var btnGoals: Button = _

  // ---------- Table ----------
  @FXML private var foodsTable: TableView[Food] = _
  @FXML private var colName: TableColumn[Food, String] = _
  @FXML private var colServingAmt: TableColumn[Food, java.lang.Double] = _
  @FXML private var colServingUnit: TableColumn[Food, String] = _
  @FXML private var colCategory: TableColumn[Food, String] = _
  @FXML private var colCalories: TableColumn[Food, java.lang.Integer] = _
  @FXML private var colCarbs: TableColumn[Food, java.lang.Double] = _
  @FXML private var colProtein: TableColumn[Food, java.lang.Double] = _
  @FXML private var colFat: TableColumn[Food, java.lang.Double] = _

  // ---------- Search ----------
  @FXML private var searchField: TextField = _

  // ---------- ADD form ----------
  @FXML private var addNameField: TextField = _
  @FXML private var addServingAmtField: TextField = _
  @FXML private var addServingUnitBox: ComboBox[String] = _
  @FXML private var addCategoryBox: ComboBox[String] = _
  @FXML private var addCalField: TextField = _
  @FXML private var addCarbField: TextField = _
  @FXML private var addProteinField: TextField = _
  @FXML private var addFatField: TextField = _

  // ---------- UPDATE form ----------
  @FXML private var updNameField: TextField = _
  @FXML private var updServingAmtField: TextField = _
  @FXML private var updServingUnitBox: ComboBox[String] = _
  @FXML private var updCategoryBox: ComboBox[String] = _
  @FXML private var updCalField: TextField = _
  @FXML private var updCarbField: TextField = _
  @FXML private var updProteinField: TextField = _
  @FXML private var updFatField: TextField = _

  // ---------- Data ----------
  private val backing = FXCollections.observableArrayList[Food]()
  private var filtered: FilteredList[Food] = _
  
  private val repo = FoodRepository

  // ===================================================================
  // Init
  // ===================================================================
  @FXML
  def initialize(): Unit = {
    Platform.runLater(() => btnFoodDB.requestFocus())
    colName.setCellValueFactory(cd =>
      new SimpleStringProperty(cd.getValue.name)
    )
    colServingAmt.setCellValueFactory(cd => {
      cd.getValue.servingAmount match {
        case Some(v) => new SimpleDoubleProperty(v).asObject()
        case None    => null
      }
    })
    colServingUnit.setCellValueFactory(cd =>
      new SimpleStringProperty(cd.getValue.servingUnit.getOrElse(""))
    )
    colCategory.setCellValueFactory(cd => new SimpleStringProperty(cd.getValue.category))
    colCalories.setCellValueFactory(cd => new SimpleIntegerProperty(cd.getValue.nutrition.cal).asObject())
    colCarbs.setCellValueFactory(cd => new SimpleDoubleProperty(cd.getValue.nutrition.carbs).asObject())
    colProtein.setCellValueFactory(cd => new SimpleDoubleProperty(cd.getValue.nutrition.protein).asObject())
    colFat.setCellValueFactory(cd => new SimpleDoubleProperty(cd.getValue.nutrition.fat).asObject())

    // ─── Populate serving unit combo boxes ───
    val units = List("g","ml","table","other")
    addServingUnitBox.getItems.setAll(units: _*)
    updServingUnitBox.getItems.setAll(units: _*)

    // categories (both forms)
    val cats = List("Grain","Fruit","Vegetable","Protein","Dairy","Beverage","Snack","Supplement","Other")
    addCategoryBox.getItems.setAll(cats: _*)
    updCategoryBox.getItems.setAll(cats: _*)
    
    val initial: List[Food] = {
      val loaded = repo.load().toList
      if (loaded.nonEmpty) loaded
      else loadCsvFromResource("/data/foodlist.csv").getOrElse(SeedFoods.default)
    }
    backing.addAll(initial.asJava)

    // filter + sort
    filtered = new FilteredList(backing, _ => true)
    searchField.textProperty.addListener((_, _, newText) => {
      val q = Option(newText).getOrElse("").toLowerCase
      filtered.setPredicate { f =>
        q.isBlank || f.name.toLowerCase.contains(q) || f.category.toLowerCase.contains(q)
      }
    })
    val sorted = new SortedList(filtered)
    sorted.comparatorProperty().bind(foodsTable.comparatorProperty())
    foodsTable.setItems(sorted)

    // click row → fill UPDATE form
    foodsTable.getSelectionModel.selectedItemProperty.addListener((_, _, sel) => {
      if (sel != null) fillUpdateForm(sel) else clearUpdateForm()
    })
  }

  // ===================================================================
  // ADD handlers
  // ===================================================================
  @FXML private def onAdd(): Unit = {
    val name = addNameField.getText.trim
    val cat  = Option(addCategoryBox.getValue).getOrElse("Other")
    val kcal = parseInt(addCalField.getText)
    val carbs = parseDouble(addCarbField.getText)
    val protein = parseDouble(addProteinField.getText)
    val fat = parseDouble(addFatField.getText)

    // NEW: serving from separate fields
    val amountOpt = parseDouble(addServingAmtField.getText)   // Option[Double]
    val unitOpt   = Option(addServingUnitBox.getValue).filter(s => s != null && s.nonEmpty)

    if (name.isBlank || kcal.isEmpty || carbs.isEmpty || protein.isEmpty || fat.isEmpty) {
      warn("Please fill all Add fields with valid numbers."); return
    }

    val nf = NutritionFacts(kcal.get, carbs.get, protein.get, fat.get)
    backing.add(Food(name, cat, nf, amountOpt, unitOpt))
    clearAddForm()
  }

  @FXML private def onClearAdd(): Unit = clearAddForm()

  // ===================================================================
  // UPDATE handlers
  // ===================================================================
  @FXML private def onUpdate(): Unit = {
    val selected = foodsTable.getSelectionModel.getSelectedItem
    if (selected == null) { warn("Select a row in the table to update."); return }

    val name = updNameField.getText.trim
    val cat  = Option(updCategoryBox.getValue).getOrElse("Other")
    val kcal = parseInt(updCalField.getText)
    val carbs = parseDouble(updCarbField.getText)
    val protein = parseDouble(updProteinField.getText)
    val fat = parseDouble(updFatField.getText)

    // NEW: serving from separate fields
    val amountOpt = parseDouble(updServingAmtField.getText)
    val unitOpt   = Option(updServingUnitBox.getValue).filter(s => s != null && s.nonEmpty)

    if (name.isBlank || kcal.isEmpty || carbs.isEmpty || protein.isEmpty || fat.isEmpty) {
      warn("Please fill all Update fields with valid numbers."); return
    }

    val idx = backing.indexOf(selected)
    if (idx >= 0) {
      val nf = NutritionFacts(kcal.get, carbs.get, protein.get, fat.get)
      backing.set(idx, Food(name, cat, nf, amountOpt, unitOpt))
      foodsTable.getSelectionModel.clearSelection()
      clearUpdateForm()
    }
  }

  @FXML private def onClearUpdate(): Unit = {
    foodsTable.getSelectionModel.clearSelection()
    clearUpdateForm()
  }

  // ===================================================================
  // Delete / Save / Load
  // ===================================================================
  @FXML private def onDelete(): Unit = {
    val sel = foodsTable.getSelectionModel.getSelectedItem
    if (sel == null) warn("Select a row to delete.")
    else backing.remove(sel)
  }

  @FXML private def onSave(): Unit = {
    repo.save(backing.asScala.toList)
    info("Saved", "Food database saved to disk.")
  }

  @FXML private def onLoad(): Unit = {
    val loaded = repo.load()
    backing.setAll(loaded.asJava)
  }

  // ===================================================================
  // Header navigation
  // ===================================================================
  @FXML private def goFoodDB(): Unit = {} // already here
  @FXML private def goBMI(): Unit = { SceneNavigator.switchTo("BMICalculator.fxml") }
  @FXML private def goPlanner(): Unit = { SceneNavigator.switchTo("MealPlanner.fxml") }
  @FXML private def goGoal(): Unit = { SceneNavigator.switchTo("Goal.fxml") }
  @FXML private def onLogout(): Unit = { SceneNavigator.switchTo("Login.fxml") }

  // ===================================================================
  // Helpers
  // ===================================================================
  private val ServingR =
    """^\s*(.*?)\s*(?:\(\s*([0-9]+(?:\.[0-9]+)?)\s*([A-Za-z]+)\s*\))?\s*$""".r

  private def baseName(s: String): String = s match {
    case ServingR(n, _, _) => Option(n).getOrElse("").trim
    case _ => s
  }

  private def amountOf(s: String): java.lang.Double = s match {
    case ServingR(_, a, _) if a != null => java.lang.Double.valueOf(a.toDouble)
    case _ => null
  }

  private def unitOf(s: String): String = s match {
    case ServingR(_, _, u) => Option(u).getOrElse("")
    case _ => ""
  }

  private def stripServingSuffix(s: String): String = baseName(s)

  private def fillUpdateForm(f: Food): Unit = {
    updNameField.setText(f.name)
    updCategoryBox.getSelectionModel.select(f.category)
    updCalField.setText(f.nutrition.cal.toString)
    updCarbField.setText(f.nutrition.carbs.toString)
    updProteinField.setText(f.nutrition.protein.toString)
    updFatField.setText(f.nutrition.fat.toString)
    updServingAmtField.setText(f.servingAmount.map(_.toString).getOrElse(""))
    updServingUnitBox.getSelectionModel.clearSelection()
    f.servingUnit.foreach(u => updServingUnitBox.getSelectionModel.select(u))
  }

  private def clearAddForm(): Unit = {
    addNameField.clear()
    addCategoryBox.getSelectionModel.clearSelection()
    addCalField.clear();
    addCarbField.clear();
    addProteinField.clear();
    addFatField.clear()
    addServingAmtField.clear()
    addServingUnitBox.getSelectionModel.clearSelection()
  }

  private def clearUpdateForm(): Unit = {
    updNameField.clear()
    updCategoryBox.getSelectionModel.clearSelection()
    updCalField.clear();
    updCarbField.clear();
    updProteinField.clear();
    updFatField.clear()
    updServingAmtField.clear()
    updServingUnitBox.getSelectionModel.clearSelection()
  }


  private def parseInt(s: String): Option[Int] =
    Option(s).map(_.trim).filter(_.nonEmpty).flatMap(x => Try(x.toInt).toOption)

  private def parseDouble(s: String): Option[Double] =
    Option(s).map(_.trim.replace(',', '.')).filter(_.nonEmpty).flatMap(x => Try(x.toDouble).toOption)

  private def warn(msg: String): Unit = {
    val a = new Alert(Alert.AlertType.WARNING, msg, ButtonType.OK)
    a.setHeaderText(null)
    a.showAndWait()
  }

  private def info(title: String, msg: String): Unit = {
    val a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK)
    a.setHeaderText(title)
    a.showAndWait()
  }

  // ---------- CSV resource fallback ----------
  private def loadCsvFromResource(path: String): Option[List[Food]] = {
    val is = getClass.getResourceAsStream(path)
    if (is == null) return None
    val lines =
      try Source.fromInputStream(is, "UTF-8").getLines().toVector
      finally is.close()
    parseFoodsFromCsvLines(lines)
  }

  private def parseFoodsFromCsvLines(lines: Vector[String]): Option[List[Food]] = {
    if (lines.isEmpty) return None
    val cleaned = lines.map(_.trim).filterNot(l => l.isEmpty || l.startsWith("#"))
    if (cleaned.isEmpty) return None

    val header = cleaned.head.toLowerCase.replaceAll("\\s+", "")
    if (header != "name,category,kcal,carbs,protein,fat") return None

    val foods = cleaned.drop(1).flatMap { raw =>
      val parts = splitCsv(raw)
      if (parts.length >= 6) {
        val name = unquote(parts(0))
        val cat  = defaultIfBlank(unquote(parts(1)), "Other")
        val kcal = parseInt(parts(2))
        val carbs = parseDouble(parts(3))
        val protein = parseDouble(parts(4))
        val fat = parseDouble(parts(5))
        (kcal, carbs, protein, fat) match {
          case (Some(k), Some(c), Some(p), Some(fa)) if name.nonEmpty =>
            Some(Food(name, cat, NutritionFacts(k, c, p, fa)))
          case _ => None
        }
      } else None
    }.toList

    if (foods.nonEmpty) Some(foods) else None
  }

  private def unquote(s: String): String =
    s.stripPrefix("\"").stripSuffix("\"").trim

  private def defaultIfBlank(s: String, d: String): String =
    if (s == null || s.trim.isEmpty) d else s.trim

  // simple CSV splitter that respects quotes
  private def splitCsv(line: String): Array[String] = {
    val b = new StringBuilder
    var inQuotes = false
    val parts = scala.collection.mutable.ArrayBuffer.empty[String]
    var i = 0
    while (i < line.length) {
      val c = line.charAt(i)
      if (c == '"') {
        inQuotes = !inQuotes
      } else if (c == ',' && !inQuotes) {
        parts += b.result(); b.clear()
      } else {
        b += c
      }
      i += 1
    }
    parts += b.result()
    parts.toArray
  }
}
