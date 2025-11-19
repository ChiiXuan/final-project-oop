package MealPlaning.model

final case class User(
                       username: String,
                       passwordHash: String,
                       salt: String,
                       weight: Option[Double],
                       age:    Option[Int],
                       height: Option[Double],
                       gender: Option[String],
                       createdAtEpochSec: Long
                     )
