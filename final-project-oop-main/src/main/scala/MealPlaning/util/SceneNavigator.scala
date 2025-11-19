// MealPlaning/util/SceneNavigator.scala
package MealPlaning.util

import javafx.fxml.FXMLLoader
import javafx.scene.{Parent, Scene}
import javafx.stage.Stage

object SceneNavigator {
  private var mainStage: Stage = _
  def setStage(stage: Stage): Unit = { mainStage = stage }
  def switchTo(fxml: String, title: String = null, width: Double = -1, height: Double = -1): Unit = {
    require(mainStage != null, "SceneNavigator.setStage(stage) must be called before switchTo")

    val loader = new FXMLLoader(getClass.getResource(s"/view/$fxml"))
    val root: Parent = loader.load()

    if (title != null) mainStage.setTitle(title)
    
    val scene =
      if (mainStage.getScene == null) {
        val s = new Scene(root)
        mainStage.setScene(s)
        s
      } else {
        val s = mainStage.getScene
        s.setRoot(root)
        s
      }
    
    if (mainStage.isMaximized) mainStage.setMaximized(false)

    if (width > 0 && height > 0) {
      // Force a specific size
      mainStage.setMinWidth(0)
      mainStage.setMinHeight(0)
      mainStage.setWidth(width)
      mainStage.setHeight(height)
    } else {

      mainStage.setMinWidth(0)
      mainStage.setMinHeight(0)
      mainStage.sizeToScene()
    }

    mainStage.centerOnScreen()
  }
}
