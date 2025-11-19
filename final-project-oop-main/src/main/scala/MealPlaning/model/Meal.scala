package MealPlaning.model

sealed trait MealType { def label: String }
object MealType {
  case object Breakfast extends MealType { val label = "Breakfast" }
  case object Lunch     extends MealType { val label = "Lunch" }
  case object Dinner    extends MealType { val label = "Dinner"  }

  val values = List(Breakfast, Lunch, Dinner)
  def fromString(s: String): Option[MealType] = values.find(_.label.equalsIgnoreCase(s.trim))
}

final case class MealItem(
                           meal: MealType,
                           name: String,
                           grams: Int,
                           servingAmountOverride: Option[Double] = None,
                           servingUnitOverride: Option[String] = None
                         )
