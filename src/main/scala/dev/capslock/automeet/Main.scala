package dev.capslock.automeet

import dev.capslock.automeet.calendar.GoogleCalendar
import dev.capslock.automeet.dbus.Client
import java.util.concurrent.CountDownLatch


/** The name that the resident app has on the session bus while it runs, which keeps a second one from starting. */
private val BusName = "dev.capslock.automeet"

@main def main(): Unit =
  given messages: Messages = Messages.of(Platform.locale)
  if !Client().takeName(BusName) then Desktop.notify(messages.alreadyRunning, messages.useTrayIcon)
  else
    GoogleCalendar.load() match
      case Left(problem) =>
        Desktop.notify(messages.cannotStart, problem)
        Console.err.println(problem)
        sys.exit(1)
      case Right(calendar) =>
        App(calendar, SettingsFile(Desktop.configFile("auto-meet.conf")), Desktop.openUrl, Desktop.notify).start()
        CountDownLatch(1).await()
