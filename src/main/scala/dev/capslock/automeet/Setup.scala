package dev.capslock.automeet

import java.nio.file.attribute.PosixFilePermissions
import java.nio.file.{ Files, Path, StandardCopyOption }
import scala.util.Try


/** Installs the app for one user: `program` goes into the directory `executables`, and the entries of the applications menu
 *  and of the apps that start at login go below `dataHome` and `configHome`.
 *
 *  `ask` shows a prompt and returns the line that the user enters, or None if the input ends.
 */
class Setup(program: Path, executables: Path, dataHome: Path, configHome: Path)(ask: String => Option[String])(
    using messages: Messages
):
  private val installed = executables.resolve("auto-meet")
  private val menuEntry = dataHome.resolve("applications/auto-meet.desktop")
  private val loginEntry = configHome.resolve("autostart/auto-meet.desktop")

  /** Asks the user and installs the app. Returns what to tell the user, or why the app is not completely installed. */
  def run(): Either[String, String] =
    for
      startAtLogin <- askYesNo(s"${messages.aboutToInstall}\n").toRight(messages.nothingChanged)
      _ <- change(installed)(copyProgram())
      _ <- change(menuEntry)(writeEntry(menuEntry))
      _ <- change(loginEntry)(if startAtLogin then writeEntry(loginEntry) else Files.deleteIfExists(loginEntry))
    yield messages.installed(startAtLogin)

  private def askYesNo(introduction: String): Option[Boolean] = ask(
    s"$introduction${messages.startAtLogin} [Y/n] "
  ).map(_.trim.toLowerCase).flatMap:
    case "" | "y" => Some(true)
    case "n"      => Some(false)
    case _        => askYesNo("")

  private def change(file: Path)(action: => Any): Either[String, Unit] = Try(action).toEither.left
    .map(e => messages.cannotChange(file.toString, e.toString))
    .map(_ => ())

  private def copyProgram(): Unit =
    createParent(installed)
    // The system refuses to write into a running program, but lets another file take its place.
    val copy = executables.resolve(".auto-meet.new")
    try
      Files.copy(program, copy, StandardCopyOption.REPLACE_EXISTING)
      Files.setPosixFilePermissions(copy, PosixFilePermissions.fromString("rwxr-xr-x"))
      Files.move(copy, installed, StandardCopyOption.REPLACE_EXISTING)
    finally Files.deleteIfExists(copy)

  private def writeEntry(file: Path): Unit =
    createParent(file)
    Files.writeString(
      file,
      s"""[Desktop Entry]
         |Type=Application
         |Name=Auto Meet
         |Comment=Opens Google Meet meetings when they start
         |Comment[ja]=Google Meetの会議を開始時刻に開きます
         |Exec="$installed"
         |Icon=camera-web
         |Terminal=false
         |""".stripMargin,
    )

  private def createParent(file: Path): Unit =
    if !Files.exists(file.getParent) then Files.createDirectories(file.getParent)
end Setup
