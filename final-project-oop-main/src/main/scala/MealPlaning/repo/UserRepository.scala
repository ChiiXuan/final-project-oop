// src/main/scala/MealPlaning/repo/UserRepository.scala
package MealPlaning.repo

import MealPlaning.model.User
import java.nio.file.{Files, Paths, Path, StandardOpenOption}
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.security.SecureRandom
import scala.jdk.CollectionConverters._

object UserRepository {
  
  private val csvPath: java.nio.file.Path =
    java.nio.file.Paths.get("src/main/resources/data/users.csv")

  private val UTF8 = StandardCharsets.UTF_8
  private val rng  = new SecureRandom

  // ===== Public API =====
  def createUser(
                  username: String,
                  rawPassword: String,
                  weight: Option[Double],
                  age: Option[Int],
                  height: Option[Double],
                  gender: Option[String]
                ): Either[String, User] = synchronized {
    ensureCsv()

    val uname = username.trim
    if (uname.isEmpty)               return Left("Username cannot be empty.")
    if (rawPassword.trim.isEmpty)    return Left("Password cannot be empty.")
    if (findByUsername(uname).isDefined) return Left("Username already exists.")
    
    val salt: Array[Byte] = rng.generateSeed(16)
    val saltB64 = Base64.getEncoder.encodeToString(salt)

    val hashB64 = pbkdf2Hash(rawPassword, salt)

    val user = User(
      username           = uname,
      passwordHash       = hashB64,
      salt               = saltB64,
      weight             = weight,
      age                = age,
      height             = height,
      gender             = gender.map(_.trim).filter(_.nonEmpty),
      createdAtEpochSec  = Instant.now().getEpochSecond
    )

    append(user)
    Right(user)
  }
  
  def validateCredentials(username: String, rawPassword: String): Boolean = {
    findByUsername(username.trim) match {
      case Some(u) =>
        val salt = Base64.getDecoder.decode(u.salt)
        val givenHash = pbkdf2Hash(rawPassword, salt)
        constantTimeEquals(givenHash, u.passwordHash)
      case None => false
    }
  }
  
  def findByUsername(username: String): Option[User] = {
    if (Files.notExists(csvPath)) return None
    Files.readAllLines(csvPath, UTF8).asScala
      .drop(1)   
      .flatMap(parse)
      .find(_.username.equalsIgnoreCase(username))
  }

  // ===== Internals =====

  private def ensureCsv(): Unit = {
    val dir = csvPath.getParent
    if (dir != null && java.nio.file.Files.notExists(dir)) {
      java.nio.file.Files.createDirectories(dir)
    }
    if (java.nio.file.Files.notExists(csvPath)) {
      val header = "username,password_hash,salt,weight,age,height,gender,created_at\n"
      java.nio.file.Files.write(
        csvPath,
        header.getBytes(java.nio.charset.StandardCharsets.UTF_8),
        java.nio.file.StandardOpenOption.CREATE,
        java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
      )
    }
  }

  private def append(u: User): Unit = {
    val line = format(u) + "\n"
    Files.write(csvPath, line.getBytes(UTF8), StandardOpenOption.APPEND)
  }

  private def parse(line: String): Option[User] = {
    val c = splitCsv(line)
    if (c.length < 8) return None
    Some(
      User(
        username            = c(0),
        passwordHash        = c(1),
        salt                = c(2),
        weight              = optDouble(c(3)),
        age                 = optInt(c(4)),
        height              = optDouble(c(5)),
        gender              = Option(c(6)).filter(_.nonEmpty),
        createdAtEpochSec   = optLong(c(7)).getOrElse(0L)
      )
    )
  }

  private def format(u: User): String = {
    def esc(s: String) =
      if (s.exists(ch => ch == ',' || ch == '"' || ch == '\n')) "\"" + s.replace("\"", "\"\"") + "\""
      else s
    List(
      esc(u.username),
      esc(u.passwordHash),
      esc(u.salt),
      u.weight.map(_.toString).getOrElse(""),
      u.age.map(_.toString).getOrElse(""),
      u.height.map(_.toString).getOrElse(""),
      u.gender.getOrElse(""),
      u.createdAtEpochSec.toString
    ).mkString(",")
  }
  
  private def pbkdf2Hash(raw: String, salt: Array[Byte]): String = {
    val spec = new PBEKeySpec(raw.toCharArray, salt, 10000, 256)
    val skf  = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val key  = skf.generateSecret(spec).getEncoded
    Base64.getEncoder.encodeToString(key)
  }

  private def constantTimeEquals(a: String, b: String): Boolean = {
    val ab = a.getBytes(UTF8); val bb = b.getBytes(UTF8)
    if (ab.length != bb.length) return false
    var r = 0; var i = 0
    while (i < ab.length) { r |= (ab(i) ^ bb(i)); i += 1 }
    r == 0
  }

  private def optInt(s: String): Option[Int] =
    if (s == null || s.trim.isEmpty) None else scala.util.Try(s.trim.toInt).toOption

  private def optLong(s: String): Option[Long] =
    if (s == null || s.trim.isEmpty) None else scala.util.Try(s.trim.toLong).toOption

  private def optDouble(s: String): Option[Double] =
    if (s == null || s.trim.isEmpty) None else scala.util.Try(s.trim.replace(',', '.').toDouble).toOption

  /** CSV splitter (handles quotes and commas) */
  private def splitCsv(s: String): Array[String] = {
    val out = scala.collection.mutable.ArrayBuffer.empty[String]
    val b   = new StringBuilder
    var inQ = false
    var i   = 0
    while (i < s.length) {
      val ch = s.charAt(i)
      if (inQ) {
        if (ch == '"') {
          if (i + 1 < s.length && s.charAt(i + 1) == '"') { b += '"'; i += 1 }
          else inQ = false
        } else b += ch
      } else {
        if (ch == ',') { out += b.result(); b.clear() }
        else if (ch == '"') inQ = true
        else b += ch
      }
      i += 1
    }
    out += b.result()
    out.toArray
  }
}
