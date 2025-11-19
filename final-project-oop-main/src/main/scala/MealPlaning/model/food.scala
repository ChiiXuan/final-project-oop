package MealPlaning.model

final case class NutritionFacts(cal: Int, carbs: Double, protein: Double, fat: Double)
final case class Food(name: String, category: String, nutrition: NutritionFacts, servingAmount: Option[Double] = None, servingUnit: Option[String]  = None)

object SeedFoods {
  val default: List[Food] = List(
    Food("Chicken breast", "Protein",
      NutritionFacts(165, 0.0, 31.0, 3.6),
      servingAmount = Some(100.0), servingUnit = Some("g")
    ),
    Food("Rice", "Grain",
      NutritionFacts(130, 28.0, 2.7, 0.3),
      servingAmount = Some(100.0), servingUnit = Some("g")
    ),
    Food("Banana", "Fruit",
      NutritionFacts(105, 27.0, 1.3, 0.4),
      servingAmount = Some(1.0),   servingUnit = Some("medium")
    )
  )
}

