package MealPlaning.controller

import java.time.LocalDate

import MealPlaning.model._
import MealPlaning.repo.{FoodRepository, MealPlanRepository}
import javafx.beans.property.SimpleStringProperty
import javafx.collections.{FXCollections, ObservableList}
import javafx.collections.transformation.FilteredList
import javafx.fxml.FXML
import javafx.scene.chart.{BarChart, CategoryAxis, NumberAxis, XYChart}
import javafx.scene.control._
import javafx.application.Platform
import javafx.scene.control.Button

import scala.jdk.CollectionConverters._
import scala.util.Try

final class MealPlannerController {

  // ---------- Top ----------
  @FXML private var datePicker: DatePicker = _
  @FXML private var mealsTab: TabPane = _
  @FXML private var btnBMI: Button = _
  @FXML private var btnFoodDB: Button = _
  @FXML private var btnPlanner: Button = _
  @FXML private var btnGoals: Button = _

  // ---------- Navigation ----------
  @FXML private def goFoodDB(): Unit = MealPlaning.util.SceneNavigator.switchTo("FoodDatabase.fxml")
  @FXML private def goBMI(): Unit     = MealPlaning.util.SceneNavigator.switchTo("BMICalculator.fxml")
  @FXML private def goPlanner(): Unit = () // already here
  @FXML private def goGoal(): Unit    = MealPlaning.util.SceneNavigator.switchTo("Goal.fxml")
  @FXML private def onLogout(): Unit  = MealPlaning.util.SceneNavigator.switchTo("Login.fxml")

  // ---------- Breakfast UI ----------
  @FXML private var tableBreakfast: TableView[PlanRow] = _
  @FXML private var bColName: TableColumn[PlanRow, String] = _
  @FXML private var bColServAmt: TableColumn[PlanRow, String] = _
  @FXML private var bColServUnit: TableColumn[PlanRow, String] = _
  @FXML private var bColKcal: TableColumn[PlanRow, String] = _
  @FXML private var bColCarbs: TableColumn[PlanRow, String] = _
  @FXML private var bColProt: TableColumn[PlanRow, String]  = _
  @FXML private var bColFat: TableColumn[PlanRow, String]   = _
  @FXML private var bTotalKcal: Label = _
  @FXML private var bTotalCarb: Label = _
  @FXML private var bTotalProt: Label = _
  @FXML private var bTotalFat:  Label = _

  // ---------- Lunch UI ----------
  @FXML private var tableLunch: TableView[PlanRow] = _
  @FXML private var lColName: TableColumn[PlanRow, String] = _
  @FXML private var lColServAmt: TableColumn[PlanRow, String] = _
  @FXML private var lColServUnit: TableColumn[PlanRow, String] = _
  @FXML private var lColKcal: TableColumn[PlanRow, String] = _
  @FXML private var lColCarbs: TableColumn[PlanRow, String] = _
  @FXML private var lColProt: TableColumn[PlanRow, String]  = _
  @FXML private var lColFat: TableColumn[PlanRow, String]   = _
  @FXML private var lTotalKcal: Label = _
  @FXML private var lTotalCarb: Label = _
  @FXML private var lTotalProt: Label = _
  @FXML private var lTotalFat:  Label = _

  // ---------- Dinner UI ----------
  @FXML private var tableDinner: TableView[PlanRow] = _
  @FXML private var dColName: TableColumn[PlanRow, String] = _
  @FXML private var dColServAmt: TableColumn[PlanRow, String] = _
  @FXML private var dColServUnit: TableColumn[PlanRow, String] = _
  @FXML private var dColKcal: TableColumn[PlanRow, String] = _
  @FXML private var dColCarbs: TableColumn[PlanRow, String] = _
  @FXML private var dColProt: TableColumn[PlanRow, String]  = _
  @FXML private var dColFat: TableColumn[PlanRow, String]   = _
  @FXML private var dTotalKcal: Label = _
  @FXML private var dTotalCarb: Label = _
  @FXML private var dTotalProt: Label = _
  @FXML private var dTotalFat:  Label = _

  // ---------- Day totals ----------
  @FXML private var dayKcal: Label = _
  @FXML private var dayCarb: Label = _
  @FXML private var dayProt: Label = _
  @FXML private var dayFat:  Label = _

  // ---------- Food picker (bottom-left) ----------
  @FXML private var foodSearchField: TextField = _
  @FXML private var foodsPickerTable: TableView[Food] = _
  @FXML private var fColName: TableColumn[Food, String] = _
  @FXML private var fColCategory: TableColumn[Food, String] = _
  @FXML private var gramsField: TextField = _
  // button handler: onAddFromPicker()

  // ---------- Day totals chart (bottom-right) ----------
  @FXML private var dayChart: BarChart[String, Number] = _
  @FXML private var chartXAxis: CategoryAxis = _
  @FXML private var chartYAxis: NumberAxis = _

  // ---------- Data ----------
  private var foods: List[Food] = Nil
  private var foodsByName: Map[String, Food] = Map.empty
  private var filteredFoods: FilteredList[Food] = _

  private val breakfast: ObservableList[PlanRow] = FXCollections.observableArrayList[PlanRow]()
  private val lunch:     ObservableList[PlanRow] = FXCollections.observableArrayList[PlanRow]()
  private val dinner:    ObservableList[PlanRow] = FXCollections.observableArrayList[PlanRow]()

  // =====================================================

  @FXML
  def initialize(): Unit = {
    datePicker.setValue(LocalDate.now())
    Platform.runLater(() => btnPlanner.requestFocus())

    // Bind meal tables
    setupMealTable(tableBreakfast, bColName, bColServAmt, bColServUnit, bColKcal, bColCarbs, bColProt, bColFat)
    setupMealTable(tableLunch,     lColName, lColServAmt, lColServUnit, lColKcal, lColCarbs, lColProt, lColFat)
    setupMealTable(tableDinner,    dColName, dColServAmt, dColServUnit, dColKcal, dColCarbs, dColProt, dColFat)
    tableBreakfast.setItems(breakfast)
    tableLunch.setItems(lunch)
    tableDinner.setItems(dinner)

    // Load foods and initialise picker
    reloadFoods()
    setupFoodPicker()

    // Update totals when any list changes
    Seq(breakfast, lunch, dinner).foreach(_.addListener(
      (_: javafx.collections.ListChangeListener.Change[_ <: PlanRow]) => refreshTotals()
    ))

    // Chart axes
    chartXAxis.setCategories(FXCollections.observableArrayList("kcal", "carbs", "protein", "fat"))
    chartYAxis.setForceZeroInRange(true)
    updateChart()

    // Load today's plan
    onLoadDay()
  }

  private def setupMealTable(tv: TableView[PlanRow],
                             cName: TableColumn[PlanRow, String],
                             cServAmt: TableColumn[PlanRow, String],
                             cServUnit: TableColumn[PlanRow, String],
                             cKcal: TableColumn[PlanRow, String],
                             cCarb: TableColumn[PlanRow, String],
                             cProt: TableColumn[PlanRow, String],
                             cFat: TableColumn[PlanRow, String]): Unit = {

    cName.setCellValueFactory(cd => new SimpleStringProperty(cd.getValue.name))
    cServAmt.setCellValueFactory(cd => new SimpleStringProperty(cd.getValue.grams.toString))
    cServUnit.setCellValueFactory(_ => new SimpleStringProperty("g"))
    cKcal.setCellValueFactory(cd => new SimpleStringProperty(cd.getValue.kcal.toString))
    cCarb.setCellValueFactory(cd => new SimpleStringProperty(f"${cd.getValue.carbs}%.1f"))
    cProt.setCellValueFactory(cd => new SimpleStringProperty(f"${cd.getValue.protein}%.1f"))
    cFat.setCellValueFactory(cd => new SimpleStringProperty(f"${cd.getValue.fat}%.1f"))
  }

  private def reloadFoods(): Unit = {
    foods = FoodRepository.load().toList
    foodsByName = foods.map(f => f.name -> f).toMap
  }

  private def setupFoodPicker(): Unit = {
    fColName.setCellValueFactory(cd => new SimpleStringProperty(cd.getValue.name))
    fColCategory.setCellValueFactory(cd => new SimpleStringProperty(cd.getValue.category))

    // data + search
    val obs = FXCollections.observableArrayList(foods.asJava)
    filteredFoods = new FilteredList(obs, (_: Food) => true)
    foodsPickerTable.setItems(filteredFoods)

    foodSearchField.textProperty.addListener((_, _, t) => {
      val q = Option(t).getOrElse("").toLowerCase
      filteredFoods.setPredicate { f =>
        q.isBlank || f.name.toLowerCase.contains(q) || f.category.toLowerCase.contains(q)
      }
    })

    // still prefill grams from servingAmount when a row is selected
    foodsPickerTable.getSelectionModel.selectedItemProperty.addListener((_, _, f) => {
      if (f != null) gramsField.setText(f.servingAmount.map(_.toInt.toString).getOrElse(""))
    })

    // double-click to add
    foodsPickerTable.setRowFactory(_ => {
      val row = new TableRow[Food]()
      row.setOnMouseClicked(e => if (e.getClickCount == 2 && !row.isEmpty) addFoodToCurrentMeal(row.getItem))
      row
    })
  }
  // Buttons / Actions
  @FXML private def onAddFromPicker(): Unit = {
    val f = foodsPickerTable.getSelectionModel.getSelectedItem
    if (f == null) { warn("Pick a food from the table."); return }
    addFoodToCurrentMeal(f)
  }

  @FXML private def onRemoveSelected(): Unit = {
    val tv = currentMealTable()
    val sel = tv.getSelectionModel.getSelectedItem
    if (sel != null) tv.getItems.remove(sel)
  }

  @FXML private def onClearDay(): Unit = {
    breakfast.clear(); lunch.clear(); dinner.clear()
    refreshTotals()
  }

  @FXML private def onSaveDay(): Unit = {
    val date = Option(datePicker.getValue).getOrElse(LocalDate.now())
    val items =
      (breakfast.asScala.map(r => MealItem(MealType.Breakfast, r.name, r.grams)) ++
        lunch.asScala.map    (r => MealItem(MealType.Lunch,     r.name, r.grams)) ++
        dinner.asScala.map   (r => MealItem(MealType.Dinner,    r.name, r.grams))).toList

    MealPlanRepository.saveFor(date, items)
    info("Saved", s"Saved plan for $date.")
  }

  @FXML private def onLoadDay(): Unit = {
    reloadFoods()
    setupFoodPicker()

    val date = Option(datePicker.getValue).getOrElse(LocalDate.now())
    val items = MealPlanRepository.loadFor(date)

    val bRows = items.collect { case i if i.meal == MealType.Breakfast => toRow(i.name, i.grams) }
    val lRows = items.collect { case i if i.meal == MealType.Lunch     => toRow(i.name, i.grams) }
    val dRows = items.collect { case i if i.meal == MealType.Dinner    => toRow(i.name, i.grams) }

    breakfast.setAll(bRows: _*)
    lunch.setAll(lRows: _*)
    dinner.setAll(dRows: _*)
    refreshTotals()
  }
  

  private def addFoodToCurrentMeal(f: Food): Unit = {
    val gramsText =
      Option(gramsField.getText).map(_.trim).filter(_.nonEmpty)
        .getOrElse(f.servingAmount.map(_.toInt.toString).getOrElse(""))

    val gramsOpt = parseInt(gramsText)
    if (gramsOpt.isEmpty || gramsOpt.get <= 0) {
      warn("Enter grams > 0."); return
    }
    val g = gramsOpt.get

    val targetList = currentMealList()
    val factor = g / 100.0
    val nf = f.nutrition

    val row = PlanRow(
      name = f.name,
      servingAmount = f.servingAmount,
      servingUnit = f.servingUnit,
      grams = g,
      kcal = (nf.cal * factor).round.toInt,
      carbs = nf.carbs * factor,
      protein = nf.protein * factor,
      fat = nf.fat * factor
    )
    targetList.add(row)
    gramsField.clear()
  }

  private def toRow(name: String, grams: Int): PlanRow = {
    foodsByName.get(name) match {
      case Some(f) =>
        val factor = grams / 100.0
        val nf = f.nutrition
        PlanRow(
          name = name,
          servingAmount = f.servingAmount,
          servingUnit   = f.servingUnit,
          grams = grams,
          kcal = (nf.cal * factor).round.toInt,
          carbs = nf.carbs * factor,
          protein = nf.protein * factor,
          fat = nf.fat * factor
        )
      case None =>
        PlanRow(name, None, None, grams, 0, 0.0, 0.0, 0.0)
    }
  }

  private def currentMealList(): ObservableList[PlanRow] = {
    mealsTab.getSelectionModel.getSelectedIndex match {
      case 0 => breakfast
      case 1 => lunch
      case 2 => dinner
      case _ => breakfast
    }
  }

  private def currentMealTable(): TableView[PlanRow] = {
    mealsTab.getSelectionModel.getSelectedIndex match {
      case 0 => tableBreakfast
      case 1 => tableLunch
      case 2 => tableDinner
      case _ => tableBreakfast
    }
  }

  private def refreshTotals(): Unit = {
    def sum(list: java.util.List[PlanRow]) =
      list.asScala.foldLeft((0, 0.0, 0.0, 0.0)) {
        case ((kc, c, p, f), r) => (kc + r.kcal, c + r.carbs, p + r.protein, f + r.fat)
      }

    val (bk, bc, bp, bf) = sum(breakfast)
    bTotalKcal.setText(s"kcal: $bk"); bTotalCarb.setText(f"carbs: $bc%.1fg")
    bTotalProt.setText(f"protein: $bp%.1fg"); bTotalFat.setText(f"fat: $bf%.1fg")

    val (lk, lc, lp, lf) = sum(lunch)
    lTotalKcal.setText(s"kcal: $lk"); lTotalCarb.setText(f"carbs: $lc%.1fg")
    lTotalProt.setText(f"protein: $lp%.1fg"); lTotalFat.setText(f"fat: $lf%.1fg")

    val (dk, dc, dp, df) = sum(dinner)
    dTotalKcal.setText(s"kcal: $dk"); dTotalCarb.setText(f"carbs: $dc%.1fg")
    dTotalProt.setText(f"protein: $dp%.1fg"); dTotalFat.setText(f"fat: $df%.1fg")

    dayKcal.setText(s"kcal: ${bk + lk + dk}")
    dayCarb.setText(f"carbs: ${bc + lc + dc}%.1fg")
    dayProt.setText(f"protein: ${bp + lp + dp}%.1fg")
    dayFat.setText(f"fat: ${bf + lf + df}%.1fg")

    updateChart()
  }

  private def updateChart(): Unit = {
    val kcals = breakfast.asScala.map(_.kcal).sum +
      lunch.asScala.map(_.kcal).sum +
      dinner.asScala.map(_.kcal).sum
    val carbs = breakfast.asScala.map(_.carbs).sum +
      lunch.asScala.map(_.carbs).sum +
      dinner.asScala.map(_.carbs).sum
    val prots = breakfast.asScala.map(_.protein).sum +
      lunch.asScala.map(_.protein).sum +
      dinner.asScala.map(_.protein).sum
    val fats  = breakfast.asScala.map(_.fat).sum +
      lunch.asScala.map(_.fat).sum +
      dinner.asScala.map(_.fat).sum

    val series = new XYChart.Series[String, Number]()
    series.setName("Day totals")
    series.getData.add(new XYChart.Data("kcal", kcals))
    series.getData.add(new XYChart.Data("carbs", carbs))
    series.getData.add(new XYChart.Data("protein", prots))
    series.getData.add(new XYChart.Data("fat", fats))

    dayChart.getData.clear()
    dayChart.getData.add(series)
  }

  private def parseInt(s: String): Option[Int] =
    Option(s).map(_.trim).filter(_.nonEmpty).flatMap(x => Try(x.toInt).toOption)

  private def warn(msg: String): Unit = {
    val a = new Alert(Alert.AlertType.WARNING, msg, ButtonType.OK)
    a.setHeaderText(null); a.showAndWait()
  }
  private def info(title: String, msg: String): Unit = {
    val a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK)
    a.setHeaderText(title); a.showAndWait()
  }
}

// Row shown in the TableViews
final case class PlanRow(
                          name: String,
                          servingAmount: Option[Double],
                          servingUnit: Option[String],
                          grams: Int,
                          kcal: Int,
                          carbs: Double,
                          protein: Double,
                          fat: Double
                        )
