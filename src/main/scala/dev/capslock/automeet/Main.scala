package dev.capslock.automeet

import dev.capslock.automeet.calendar.GoogleCalendar
import dev.capslock.automeet.dbus.Client
import java.util.concurrent.CountDownLatch
import scala.io.StdIn


/** The name that the resident app has on the session bus while it runs, which keeps a second one from starting. */
private val BusName = "dev.capslock.automeet"

@main def main(args: String*): Unit =
  given messages: Messages = Messages.of(Platform.locale)
  args match
    case Seq()        => reside()
    case Seq("setup") => setUp()
    case _            => fail(messages.usage, 2)

private def reside()(using messages: Messages): Unit =
  if !Client().acquireName(BusName) then Desktop.notify(messages.alreadyRunning, messages.useTrayIcon)
  else
    GoogleCalendar.load() match
      case Left(problem) =>
        Desktop.notify(messages.cannotStart, problem)
        fail(problem, 1)
      case Right(calendar) =>
        App(calendar, SettingsFile(Desktop.configFile("auto-meet.conf")), Desktop.openUrl, Desktop.notify).start()
        CountDownLatch(1).await()

private def setUp()(using Messages): Unit =
  val ask = (prompt: String) => Option(StdIn.readLine(prompt))
  Setup(Platform.executable, Desktop.executables, Desktop.dataHome, Desktop.configHome)(ask).run() match
    case Left(problem) => fail(problem, 1)
    case Right(result) => println(result)

private def fail(reason: String, exitCode: Int): Nothing =
  Console.err.println(reason)
  sys.exit(exitCode)
