package MealPlaning.controller

import MealPlaning.repo.UserRepository
import MealPlaning.util.SceneNavigator
import javafx.fxml.FXML
import javafx.scene.control.{Alert, ButtonType, PasswordField, TextField}

final class LoginController {

  @FXML private var usernameField: TextField     = _
  @FXML private var passwordField: PasswordField = _

  @FXML
  private def onLogin(): Unit = {
    val user = Option(usernameField.getText).map(_.trim).getOrElse("")
    val pass = Option(passwordField.getText).map(_.trim).getOrElse("")

    if (user.isEmpty || pass.isEmpty) {
      showAlert(Alert.AlertType.WARNING, "Missing info", "Please enter both username and password.")
      return
    }

    // check against users.csv via UserRepository
    if (UserRepository.validateCredentials(user, pass)) {
      SceneNavigator.switchTo("BMICalculator.fxml", title = s"NutriSync — $user")
      usernameField.clear(); passwordField.clear()
    } else {
      showAlert(Alert.AlertType.ERROR, "Login failed", "Invalid username or password.")
    }
  }

  @FXML
  private def onSignUp(): Unit = {
    SceneNavigator.switchTo("SignUp.fxml", title = "NutriSync — Sign Up")
  }

  private def showAlert(tpe: Alert.AlertType, header: String, msg: String): Unit = {
    val a = new Alert(tpe, msg, ButtonType.OK)
    a.setHeaderText(header)
    a.showAndWait()
  }
}
