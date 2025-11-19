package MealPlaning.controller

import MealPlaning.repo.BMIRepository
import MealPlaning.util.SceneNavigator
import javafx.beans.property.SimpleStringProperty
import javafx.collections.{FXCollections, ObservableList}
import javafx.fxml.FXML
import javafx.scene.chart.{CategoryAxis, LineChart, NumberAxis, XYChart}
import javafx.scene.control._
import javafx.application.Platform
import javafx.scene.control.Button

import java.time.LocalDate
import scala.jdk.CollectionConverters._
import scala.util.Try

final class BMICalculatorController {

  @FXML private var btnBMI: Button = _
  @FXML private var btnFoodDB: Button = _
  @FXML private var btnPlanner: Button = _
  @FXML private var btnGoals: Button = _
  
  // nav
  @FXML private def goFoodDB(): Unit = SceneNavigator.switchTo("FoodDatabase.fxml")
  @FXML private def goBMI(): Unit     = ()
  @FXML private def goPlanner(): Unit= SceneNavigator.switchTo("MealPlanner.fxml")
  @FXML private def goGoal(): Unit    = SceneNavigator.switchTo("Goal.fxml")
  @FXML private def onLogout(): Unit  = SceneNavigator.switchTo("Login.fxml")

  // inputs
  @FXML private var datePicker: DatePicker = _
  @FXML private var heightField: TextField = _
  @FXML private var weightField: TextField = _
  @FXML private var bmiValue: Label = _
  @FXML private var bmiCategory: Label = _
  @FXML private var rangeBox: ComboBox[String] = _

  // table
  @FXML private var historyTable: TableView[BMIEntry] = _
  @FXML private var colDate: TableColumn[BMIEntry, String] = _
  @FXML private var colHeight: TableColumn[BMIEntry, String] = _
  @FXML private var colWeight: TableColumn[BMIEntry, String] = _
  @FXML private var colBMI: TableColumn[BMIEntry, String] = _
  @FXML private var colCategory: TableColumn[BMIEntry, String] = _

  // chart
  @FXML private var trendChart: LineChart[String, Number] = _
  @FXML private var xAxis: CategoryAxis = _
  @FXML private var yAxis: NumberAxis   = _

  // data
  private val entries: ObservableList[BMIEntry] = FXCollections.observableArrayList[BMIEntry]()

  @FXML
  def initialize(): Unit = {
    datePicker.setValue(LocalDate.now())
    rangeBox.getItems.setAll("Last 7 days", "Last 30 days", "All")
    rangeBox.getSelectionModel.select(0)
    Platform.runLater(() => btnBMI.requestFocus())

    // table columns
    colDate   .setCellValueFactory(cd => new SimpleStringProperty(cd.getValue.date.toString))
    colHeight .setCellValueFactory(cd => new SimpleStringProperty(f"${cd.getValue.heightCm}%.1f"))
    colWeight .setCellValueFactory(cd => new SimpleStringProperty(f"${cd.getValue.weightKg}%.1f"))
    colBMI    .setCellValueFactory(cd => new SimpleStringProperty(f"${cd.getValue.bmi}%.1f"))
    colCategory.setCellValueFactory(cd => new SimpleStringProperty(categoryOf(cd.getValue.bmi)))

    historyTable.setItems(entries)

    // load file
    entries.setAll(BMIRepository.loadAll().asJava)

    // react to timeframe change
    rangeBox.valueProperty().addListener((_,_,_) => refreshChart())

    refreshChart()
  }

  // ----- actions -----
  @FXML private def onCalculate(): Unit = {
    val h = parseDouble(heightField.getText)
    val w = parseDouble(weightField.getText)
    if (h.isEmpty || w.isEmpty || h.get <= 0 || w.get <= 0) {
      warn("Enter valid height (cm) and weight (kg)."); return
    }
    val bmi = calcBMI(h.get, w.get)
    bmiValue.setText(f"$bmi%.1f")
    bmiCategory.setText(categoryOf(bmi))
  }

  @FXML private def onSave(): Unit = {
    val date = Option(datePicker.getValue).getOrElse(LocalDate.now())
    val h = parseDouble(heightField.getText)
    val w = parseDouble(weightField.getText)
    if (h.isEmpty || w.isEmpty || h.get <= 0 || w.get <= 0) {
      warn("Enter valid height (cm) and weight (kg)."); return
    }
    val bmi = calcBMI(h.get, w.get)
    val e = BMIEntry(date, h.get, w.get, bmi)
    BMIRepository.append(e)
    entries.add(e)
    bmiValue.setText(f"$bmi%.1f")
    bmiCategory.setText(categoryOf(bmi))
    refreshChart()
  }

  @FXML private def onDelete(): Unit = {
    val sel = historyTable.getSelectionModel.getSelectedItem
    if (sel == null) { warn("Select a row to delete."); return }
    BMIRepository.delete(sel)
    entries.remove(sel)
    refreshChart()
  }

  // ----- helpers -----
  private def refreshChart(): Unit = {
    val now = LocalDate.now()

    val filtered = (rangeBox.getValue match {
      case "Last 7 days"  => entries.asScala.filter(e => !e.date.isBefore(now.minusDays(6)))
      case "Last 30 days" => entries.asScala.filter(e => !e.date.isBefore(now.minusDays(29)))
      case _              => entries.asScala
    }).toList.sortBy(_.date)

    if (filtered.isEmpty) {
      xAxis.getCategories.clear()
      trendChart.getData.clear()
      return
    }

    val sBmi    = new XYChart.Series[String, Number](); sBmi.setName("BMI")
    val sWeight = new XYChart.Series[String, Number](); sWeight.setName("Weight (kg)")

    filtered.foreach { e =>
      val d = e.date.toString
      sBmi.getData.add(new XYChart.Data(d, e.bmi))
      sWeight.getData.add(new XYChart.Data(d, e.weightKg))
    }

    // de-duplicate categories to avoid IllegalArgumentException
    val cats = filtered.map(_.date.toString).distinct
    val obs = xAxis.getCategories
    obs.clear()
    obs.addAll(cats.asJava)

    trendChart.getData.clear()
    trendChart.getData.addAll(sBmi, sWeight)
  }

  private def calcBMI(heightCm: Double, weightKg: Double): Double = {
    val m = heightCm / 100.0
    weightKg / (m * m)
  }

  private def categoryOf(bmi: Double): String =
    if (bmi < 18.5) "Underweight"
    else if (bmi < 25.0) "Normal"
    else if (bmi < 30.0) "Overweight"
    else "Obesity"

  private def parseDouble(s: String): Option[Double] =
    Option(s).map(_.trim.replace(',', '.')).filter(_.nonEmpty).flatMap(x => Try(x.toDouble).toOption)

  private def warn(msg: String): Unit = {
    val a = new Alert(Alert.AlertType.WARNING, msg, ButtonType.OK)
    a.setHeaderText(null); a.showAndWait()
  }
}

// simple model for this screen
final case class BMIEntry(date: java.time.LocalDate, heightCm: Double, weightKg: Double, bmi: Double)
