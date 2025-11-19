package MealPlaning

import javafx.application.Application
import javafx.stage.Stage
import MealPlaning.util.SceneNavigator

object MainController {
  def main(args: Array[String]): Unit =
    Application.launch(classOf[MainControllerApp], args: _*)
}

class MainControllerApp extends Application {
  override def start(stage: Stage): Unit = {
    SceneNavigator.setStage(stage)
    SceneNavigator.switchTo("Login.fxml", title = "NutriSync — Login")
    stage.show()
  }
}
