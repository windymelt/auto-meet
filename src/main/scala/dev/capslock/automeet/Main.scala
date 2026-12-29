package dev.capslock.automeet

import java.util.concurrent.CountDownLatch
import dev.capslock.automeet.calendar.GoogleCalendar

@main def main(): Unit =
  GoogleCalendar.load() match
    case Left(problem) =>
      Desktop.notify("Auto Meet を起動できません", problem)
      Console.err.println(problem)
      sys.exit(1)
    case Right(calendar) =>
      App(calendar, SettingsFile(Desktop.configFile("auto-meet.conf")), Desktop.openUrl, Desktop.notify).start()
      CountDownLatch(1).await()
