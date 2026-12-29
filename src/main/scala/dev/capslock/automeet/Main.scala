package dev.capslock.automeet

import dev.capslock.automeet.calendar.GoogleCalendar
import java.util.concurrent.CountDownLatch
import java.util.Locale

@main def main(): Unit =
  given messages: Messages = Messages.of(Locale.getDefault)
  GoogleCalendar.load() match
    case Left(problem) =>
      Desktop.notify(messages.cannotStart, problem)
      Console.err.println(problem)
      sys.exit(1)
    case Right(calendar) =>
      App(calendar, SettingsFile(Desktop.configFile("auto-meet.conf")), Desktop.openUrl, Desktop.notify).start()
      CountDownLatch(1).await()
