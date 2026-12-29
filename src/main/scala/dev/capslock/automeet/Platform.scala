package dev.capslock.automeet

import java.nio.file.Path
import java.time.ZoneId
import java.util.Locale
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*


@link("crypto")
@extern
private object crypto:
  def SHA256(data: Ptr[Byte], n: CSize, out: Ptr[Byte]): Ptr[Byte] = extern
  def RAND_bytes(out: Ptr[Byte], n: CInt): CInt = extern


/** What the JDK does and Scala Native 0.5.14 does not. */
object Platform:
  def sha256(data: Array[Byte]): Array[Byte] =
    val out = new Array[Byte](32)
    crypto.SHA256(data.at(0), data.length.toCSize, out.at(0))
    out

  def randomBytes(n: Int): Array[Byte] =
    val out = new Array[Byte](n)
    if crypto.RAND_bytes(out.at(0), n) != 1 then sys.error("no randomness")
    out

  /** Returns the file of the running program. */
  def executable: Path = Path.of("/proc/self/exe").toRealPath()

  /** Returns the time zone of the system. */
  def zone: ZoneId =
    val name = sys.env.getOrElse("TZ", Path.of("/etc/localtime").toRealPath().toString.split("/zoneinfo/").last)
    ZoneId.of(name)

  /** Returns the language that the user chose for messages. */
  def locale: Locale =
    val name = Seq("LC_ALL", "LC_MESSAGES", "LANG").flatMap(sys.env.get).find(_.nonEmpty).getOrElse("en")
    Locale.forLanguageTag(name.takeWhile(_.isLetter))
end Platform
