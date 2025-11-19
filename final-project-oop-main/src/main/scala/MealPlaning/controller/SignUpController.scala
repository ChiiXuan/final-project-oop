package MealPlaning.controller

import MealPlaning.repo.UserRepository
import MealPlaning.util.SceneNavigator
import javafx.fxml.FXML
import javafx.scene.control._
import scala.util.Try

final class SignUpController {

  @FXML private var usernameField: TextField      = _
  @FXML private var passwordField: PasswordField  = _
  @FXML private var confirmField:  PasswordField  = _
  @FXML private var weightField:   TextField      = _
  @FXML private var heightField:   TextField      = _
  @FXML private var ageField:      TextField      = _
  @FXML private var genderBox:     ComboBox[String] = _

  @FXML
  def initialize(): Unit = {
    if (genderBox != null && genderBox.getItems.isEmpty)
      genderBox.getItems.addAll("Male", "Female", "Other", "Prefer not to say")
  }

  @FXML
  private def onClose(): Unit =
    SceneNavigator.switchTo("Login.fxml", title = "NutriSync — Login")

  @FXML
  private def onSignUp(): Unit = {
    val username = usernameField.getText.trim
    val pass     = passwordField.getText
    val confirm  = confirmField.getText

    val weightOpt = parseDouble(weightField.getText)
    val heightOpt = parseDouble(heightField.getText)
    val ageOpt    = parseInt(ageField.getText)
    val genderOpt = Option(genderBox.getValue)

    // basic validation
    if (username.isEmpty)                 { warn("Username is required."); return }
    if (pass.isEmpty || confirm.isEmpty)  { warn("Please enter and confirm your password."); return }
    if (pass != confirm)                  { warn("Passwords do not match."); return }
    if (weightOpt.forall(_ <= 0))         { warn("Enter a valid positive weight."); return }
    if (heightOpt.forall(_ <= 0))         { warn("Enter a valid positive height."); return }
    if (ageOpt.forall(a => a <= 0 || a >= 120)) { warn("Enter a valid age (1–119)."); return }
    if (genderOpt.forall(_.trim.isEmpty)) { warn("Please select a gender option."); return }
    
    UserRepository.createUser(
      username       = username,
      rawPassword    = pass,
      weight         = weightOpt,
      age            = ageOpt,
      height         = heightOpt,
      gender         = genderOpt
    ) match {
      case Left(err) =>
        error("Sign up failed", err)

      case Right(_) =>
        info("Account created", s"Welcome, $username! You can log in now.")
        usernameField.clear(); passwordField.clear(); confirmField.clear()
        weightField.clear(); heightField.clear(); ageField.clear()
        genderBox.getSelectionModel.clearSelection()
        SceneNavigator.switchTo("Login.fxml", title = "NutriSync — Login")
    }
  }

  // --- helpers ---
  private def parseDouble(s: String): Option[Double] =
    Option(s).map(_.trim).filter(_.nonEmpty).flatMap(x => Try(x.replace(",", ".").toDouble).toOption)

  private def parseInt(s: String): Option[Int] =
    Option(s).map(_.trim).filter(_.nonEmpty).flatMap(x => Try(x.toInt).toOption)

  private def warn(msg: String): Unit = {
    val a = new Alert(Alert.AlertType.WARNING, msg, ButtonType.OK)
    a.setHeaderText(null); a.showAndWait()
  }

  private def error(title: String, msg: String): Unit = {
    val a = new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK)
    a.setHeaderText(title); a.showAndWait()
  }

  private def info(title: String, msg: String): Unit = {
    val a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK)
    a.setHeaderText(title); a.showAndWait()
  }
}
