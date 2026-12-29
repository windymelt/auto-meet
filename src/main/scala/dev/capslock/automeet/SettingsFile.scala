package dev.capslock.automeet

import com.typesafe.config.parser.ConfigDocumentFactory
import com.typesafe.config.{ ConfigFactory, ConfigParseOptions }
import java.nio.file.{ Files, Path }
import scala.util.Try


/** The user's settings in the HOCON file at `path`, which need not exist. */
class SettingsFile(path: Path):
  import SettingsFile.*

  /** Returns the parts of the tray label to show, or why the file cannot be used. */
  def labelParts: Either[String, Set[LabelPart]] =
    attempt:
      if !Files.exists(path) then LabelPart.values.toSet
      else
        val config = ConfigFactory.parseFile(path.toFile, Strict).resolve()
        LabelPart.values.toSet.filter(part => !config.hasPath(keyOf(part)) || config.getBoolean(keyOf(part)))

  /** Saves whether to show `part` and keeps the rest of the file, or returns why it cannot be saved.
   *
   *  A file that cannot be used is left as it is.
   */
  def save(part: LabelPart, shown: Boolean): Either[String, Unit] =
    labelParts.flatMap: _ =>
      attempt:
        val current = if Files.exists(path) then Files.readString(path) else ""
        val updated = ConfigDocumentFactory.parseString(current).withValueText(keyOf(part), shown.toString).render
        if !Files.exists(path.getParent) then Files.createDirectories(path.getParent)
        // Writing in place, rather than replacing the file, keeps symbolic links and permissions.
        Files.writeString(path, updated)
        ()
end SettingsFile

object SettingsFile:
  /** Without this, a file that cannot be read counts as empty. */
  private val Strict = ConfigParseOptions.defaults().setAllowMissing(false)

  private def keyOf(part: LabelPart): String =
    part match
      case LabelPart.Title     => "showTitle"
      case LabelPart.Countdown => "showCountdown"

  private def attempt[A](action: => A): Either[String, A] = Try(action).toEither.left.map(_.toString)
