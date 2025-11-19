package MealPlaning.controller

import MealPlaning.model.Goals
import MealPlaning.repo.{FoodRepository, GoalRepository, MealPlanRepository}
import MealPlaning.util.SceneNavigator

import javafx.fxml.FXML
import javafx.scene.chart.{BarChart, CategoryAxis, LineChart, NumberAxis, XYChart}
import javafx.scene.control._
import javafx.application.Platform
import javafx.scene.control.Button

import java.time.LocalDate
import scala.jdk.CollectionConverters._
import scala.util.Try

final class GoalController {

  // ---- Nav
  @FXML private def goFoodDB(): Unit = SceneNavigator.switchTo("FoodDatabase.fxml")
  @FXML private def goBMI(): Unit     = SceneNavigator.switchTo("BMICalculator.fxml")
  @FXML private def goPlanner(): Unit= SceneNavigator.switchTo("MealPlanner.fxml")
  @FXML private def goGoal(): Unit    = () // already here
  @FXML private def onLogout(): Unit  = SceneNavigator.switchTo("Login.fxml")

  // ---- Inputs / labels
  @FXML private var goalKcalField: TextField = _
  @FXML private var goalProteinField: TextField = _
  @FXML private var goalCarbsField: TextField = _
  @FXML private var goalFatField: TextField = _
  @FXML private var goalWeightField: TextField = _
  @FXML private var goalTargetDate: DatePicker = _

  // Current Targets (aligned in a GridPane)
  @FXML private var ctKcal: Label = _
  @FXML private var ctProtein: Label = _
  @FXML private var ctCarbs: Label = _
  @FXML private var ctFat: Label = _
  @FXML private var ctWeight: Label = _
  @FXML private var ctByDate: Label = _

  // ---- Today progress widgets
  @FXML private var progressDate: DatePicker = _
  @FXML private var pbKcal: ProgressBar = _
  @FXML private var pbProtein: ProgressBar = _
  @FXML private var pbCarbs: ProgressBar = _
  @FXML private var pbFat: ProgressBar = _
  @FXML private var pbKcalText: Label = _
  @FXML private var pbProteinText: Label = _
  @FXML private var pbCarbsText: Label = _
  @FXML private var pbFatText: Label = _
  @FXML private var lblDailySummary: Label = _

  // ---- Charts
  @FXML private var kcalChart: BarChart[String, Number] = _
  @FXML private var kcalXAxis: CategoryAxis = _
  @FXML private var kcalYAxis: NumberAxis = _
  @FXML private var macroChart: LineChart[String, Number] = _
  @FXML private var macroXAxis: CategoryAxis = _
  @FXML private var macroYAxis: NumberAxis = _

  @FXML private var btnBMI: Button = _
  @FXML private var btnFoodDB: Button = _
  @FXML private var btnPlanner: Button = _
  @FXML private var btnGoals: Button = _

  // ---- Data
  private var goals: Goals = Goals.default
  private lazy val foodsByName = FoodRepository.load().map(f => f.name -> f).toMap
  

  @FXML
  def initialize(): Unit = {
    // Start blank (editor is already cleared)
    goals = Goals.Blank
    showGoalLabels(goals)

    clearEditorFields()
    progressDate.setValue(LocalDate.now())

    refreshToday()
    refreshWeekChart()
    Platform.runLater(() => btnGoals.requestFocus())
  }

  
  @FXML private def onSaveGoals(): Unit = {
    val g = readForm()
    val snapDate = Option(goalTargetDate.getValue).getOrElse {
      warn("Please choose a Target date before saving goals."); return
    }
    
    goals = g
    showGoalLabels(goals)
    
    GoalRepository.saveFor(snapDate, g)
    
    refreshToday()
    refreshWeekChart()

    info("Saved", s"Goals saved for $snapDate.")
  }
  
  @FXML private def onClearGoalForProgressDate(): Unit = {
    val d = selectedEndDate
    GoalRepository.deleteFor(d)
    goals = Goals.Blank
    refreshToday()
    refreshWeekChart()
    info("Goal removed", s"Removed goal snapshot for $d.")
  }
  
  @FXML private def onDeleteGoalForTargetDate(): Unit = {
    Option(goalTargetDate.getValue) match {
      case Some(d) =>
        GoalRepository.deleteFor(d)
        goals = Goals.Blank
        refreshToday()
        refreshWeekChart()
        info("Goal removed", s"Removed goal snapshot for $d.")
      case None =>
        warn("Pick a Target date to delete its goal.")
    }
  }

  private def clearEditorFields(): Unit = {
    goalKcalField.clear()
    goalProteinField.clear()
    goalCarbsField.clear()
    goalFatField.clear()
    goalWeightField.clear()
    goalTargetDate.setValue(null)
  }

  @FXML private def onResetGoals(): Unit = {
    clearEditorFields()
    goals = Goals.Blank
    refreshToday()
    refreshWeekChart()
  }
  
  @FXML private def onLoadProgress(): Unit = {
    refreshToday()
    refreshWeekChart()
  }
  
  // Today progress (for selected date)
  private def selectedEndDate: LocalDate =
    Option(progressDate.getValue).getOrElse(LocalDate.now())

  private def refreshToday(): Unit = {
    val day = selectedEndDate
    val (kc, cb, pr, ft) = totalsForDate(day)
    
    val gForDay = GoalRepository.loadFor(day).getOrElse(goals)

    def pct(v: Double, goal: Double): Double =
      if (goal <= 0) 0.0 else math.min(1.0, v / goal)

    pbKcal.setProgress(pct(kc, gForDay.kcalPerDay))
    pbProtein.setProgress(pct(pr, gForDay.proteinPerDay))
    pbCarbs.setProgress(pct(cb, gForDay.carbsPerDay))
    pbFat.setProgress(pct(ft, gForDay.fatPerDay))

    pbKcalText.setText(s"${kc.toInt} / ${gForDay.kcalPerDay} kcal")
    pbProteinText.setText(f"$pr%.1f / ${gForDay.proteinPerDay}%.0f g")
    pbCarbsText.setText(f"$cb%.1f / ${gForDay.carbsPerDay}%.0f g")
    pbFatText.setText(f"$ft%.1f / ${gForDay.fatPerDay}%.0f g")

    val rK = math.max(0, gForDay.kcalPerDay - kc).toInt
    val rP = math.max(0.0, gForDay.proteinPerDay - pr)
    val rC = math.max(0.0, gForDay.carbsPerDay - cb)
    val rF = math.max(0.0, gForDay.fatPerDay - ft)

    lblDailySummary.setText(
      f"Day $day: remaining – kcal $rK, carbs $rC%.1fg, protein $rP%.1fg, fat $rF%.1fg"
    )
  }
  
  // Weekly chart 
  private def refreshWeekChart(): Unit = {
    val end = selectedEndDate
    val start = end.minusDays(6)
    val days = (0 until 7).map(i => start.plusDays(i.toLong)).toVector
    val cats = days.map(_.toString)

    // Prefetch goals for the whole window once
    val goalsByDay: Map[java.time.LocalDate, Goals] =
      GoalRepository.loadBetween(start, end)

    // --- kcal: consumed vs goal ---
    val sConsumed = new XYChart.Series[String, Number]();
    sConsumed.setName("consumed")
    val sGoal = new XYChart.Series[String, Number]();
    sGoal.setName("goal")

    days.foreach { d =>
      val (kc, _, _, _) = totalsForDate(d)
      sConsumed.getData.add(new XYChart.Data[String, Number](d.toString, kc.toInt))

      goalsByDay.get(d).foreach { g =>
        sGoal.getData.add(new XYChart.Data[String, Number](d.toString, g.kcalPerDay))
      }
    }

    kcalXAxis.getCategories.clear()
    kcalXAxis.getCategories.addAll(cats.asJava)
    kcalChart.getData.clear()
    kcalChart.getData.addAll(sConsumed, sGoal)

    // --- macros line chart (consumed only) ---
    val sProt = new XYChart.Series[String, Number]();
    sProt.setName("protein (g)")
    val sCarb = new XYChart.Series[String, Number]();
    sCarb.setName("carbs (g)")
    val sFat = new XYChart.Series[String, Number]();
    sFat.setName("fat (g)")

    days.foreach { d =>
      val (_, c, p, f) = totalsForDate(d)
      sProt.getData.add(new XYChart.Data[String, Number](d.toString, p))
      sCarb.getData.add(new XYChart.Data[String, Number](d.toString, c))
      sFat.getData.add(new XYChart.Data[String, Number](d.toString, f))
    }

    macroXAxis.getCategories.clear()
    macroXAxis.getCategories.addAll(cats.asJava)
    macroChart.getData.clear()
    macroChart.getData.addAll(sProt, sCarb, sFat)
  }
  
  // Helpers
  private def totalsForDate(d: LocalDate): (Double, Double, Double, Double) = {
    val items = MealPlanRepository.loadFor(d)
    var kcal = 0.0; var carbs = 0.0; var protein = 0.0; var fat = 0.0
    items.foreach { it =>
      foodsByName.get(it.name).foreach { f =>
        val factor = it.grams / 100.0
        kcal    += f.nutrition.cal * factor
        carbs   += f.nutrition.carbs * factor
        protein += f.nutrition.protein * factor
        fat     += f.nutrition.fat * factor
      }
    }
    (kcal, carbs, protein, fat)
  }

  private def fillForm(g: Goals): Unit = {
    goalKcalField.setText(if (g.kcalPerDay == 0) "" else g.kcalPerDay.toString)
    goalProteinField.setText(if (g.proteinPerDay == 0.0) "" else f"${g.proteinPerDay}%.0f")
    goalCarbsField.setText(if (g.carbsPerDay == 0.0) "" else f"${g.carbsPerDay}%.0f")
    goalFatField.setText(if (g.fatPerDay == 0.0) "" else f"${g.fatPerDay}%.0f")
    goalWeightField.setText(g.targetWeight.map(w => f"$w%.1f").getOrElse(""))
    goalTargetDate.setValue(g.targetDate.orNull)
  }

  private def readForm(): Goals = {
    val kcal = parseInt(goalKcalField.getText).getOrElse(0)
    val p = parseDouble(goalProteinField.getText).getOrElse(0.0)
    val c = parseDouble(goalCarbsField.getText).getOrElse(0.0)
    val f = parseDouble(goalFatField.getText).getOrElse(0.0)
    val w = parseDouble(goalWeightField.getText)
    val td = Option(goalTargetDate.getValue)
    Goals(kcal, p, c, f, w, td)
  }

  private def showGoalLabels(g: Goals): Unit = {
    def vInt(n: Int) = if (n <= 0) ": —" else s": $n"

    def vGrams(d: Double) = if (d <= 0.0) ": —" else f": $d%.0f g"

    def vWeight(ow: Option[Double]) =
      ow.map(w => f": $w%.1f kg").getOrElse(": —")

    def vDate(od: Option[LocalDate]) =
      od.map(d => s"by $d").getOrElse("by —")
    ctKcal.setText(s": ${g.kcalPerDay}")
    ctProtein.setText(f": ${g.proteinPerDay}%.0f g")
    ctCarbs.setText(f": ${g.carbsPerDay}%.0f g")
    ctFat.setText(f": ${g.fatPerDay}%.0f g")
    ctWeight.setText(g.targetWeight.map(w => f": ${w}%.1f kg").getOrElse(":—"))
    ctByDate.setText(g.targetDate.map(d => s"by $d").getOrElse("by —"))
  }

  private def parseInt(s: String): Option[Int] =
    Option(s).map(_.trim).filter(_.nonEmpty).flatMap(x => Try(x.toInt).toOption)

  private def parseDouble(s: String): Option[Double] =
    Option(s).map(_.trim.replace(',', '.')).filter(_.nonEmpty).flatMap(x => Try(x.toDouble).toOption)

  private def info(title: String, msg: String): Unit = {
    val a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK)
    a.setHeaderText(title); a.showAndWait()
  }

  private def warn(msg: String): Unit = {
    val a = new Alert(Alert.AlertType.WARNING, msg, ButtonType.OK)
    a.setHeaderText("Warning"); a.showAndWait()
  }
}
