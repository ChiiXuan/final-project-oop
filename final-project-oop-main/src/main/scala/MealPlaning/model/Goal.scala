package MealPlaning.model

import java.time.LocalDate

final case class Goals(
                        kcalPerDay: Int,
                        proteinPerDay: Double,
                        carbsPerDay: Double,
                        fatPerDay: Double,
                        targetWeight: Option[Double],
                        targetDate: Option[LocalDate]
                      )

object Goals {
  val Blank: Goals = Goals(
    kcalPerDay   = 0,
    proteinPerDay= 0.0,
    carbsPerDay  = 0.0,
    fatPerDay    = 0.0,
    targetWeight = None,
    targetDate   = None
  )

  // (optional) keep your previous default/preset if you use it elsewhere
  val default: Goals = Goals(2000, 120.0, 250.0, 70.0, None, None)
}
