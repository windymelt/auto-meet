package dev.capslock.automeet

import java.nio.file.{ Files, Path }
import java.util.concurrent.TimeUnit
import scala.jdk.CollectionConverters.*


/** A desktop session apart from the one of the person who runs the tests, with a bus and a config directory of its own.
 *
 *  Its user speaks English, has an OAuth client, and has no keyring.
 */
class DesktopSession:
  private val dir = Files.createTempDirectory("auto-meet")
  private val notified = dir.resolve("notified")
  writeFiles()

  private val bus = ProcessBuilder("dbus-daemon", s"--config-file=${dir.resolve("bus.conf")}", "--print-address")
    .redirectError(ProcessBuilder.Redirect.INHERIT)
    .start()

  private val address = bus.inputReader.readLine()
  private var apps = List.empty[Process]

  def startApp(): Process =
    val app = run(sys.env("AUTO_MEET")).inheritIO().start()
    apps ::= app
    app

  /** Returns the properties of the tray icon of `app` as text, waiting for the icon to appear. */
  def icon(app: Process): String =
    call(app, "/StatusNotifierItem", "org.freedesktop.DBus.Properties", "GetAll", "s", "org.kde.StatusNotifierItem")

  /** Returns the menu of the tray icon of `app` as text, waiting for the icon to appear. */
  def menu(app: Process): String = call(app, "/MenuBar", "com.canonical.dbusmenu", "GetLayout", "iias", "0", "-1", "0")

  /** Returns the text of the first notification, waiting for it to appear. */
  def notification(): String =
    eventually("a notification appears")(Option.when(Files.exists(notified))(Files.readString(notified)))

  def close(): Unit =
    (bus :: apps).foreach(_.destroyForcibly().waitFor())
    deleteRecursively(dir)

  private def call(app: Process, method: String*): String =
    val name = s"org.kde.StatusNotifierItem-${app.pid}-1"
    eventually(s"$name answers"):
      val busctl = run(Seq("busctl", "--user", "--timeout=2", "call", "--", name) ++ method*).start()
      val reply = String(busctl.getInputStream.readAllBytes())
      Option.when(busctl.waitFor() == 0)(reply)

  private def run(command: String*): ProcessBuilder =
    val builder = ProcessBuilder(command*)
    builder.environment.putAll(
      Map(
        "DBUS_SESSION_BUS_ADDRESS" -> address,
        "XDG_CONFIG_HOME" -> dir.toString,
        "LC_ALL" -> "C.UTF-8",
        "PATH" -> s"$dir:${sys.env("PATH")}",
      ).asJava
    )
    builder

  private def writeFiles(): Unit =
    Files.writeString(
      Files.createDirectory(dir.resolve("auto-meet")).resolve("client.json"),
      """{"installed": {"client_id": "", "client_secret": ""}}""",
    )
    // The file appears under its final name only when it is complete.
    Files
      .writeString(
        dir.resolve("notify-send"),
        s"#!/bin/sh\necho \"$$*\" > '$notified.new'\nmv '$notified.new' '$notified'\n",
      )
      .toFile
      .setExecutable(true)
    Files.writeString(
      dir.resolve("bus.conf"),
      s"""<!DOCTYPE busconfig PUBLIC "-//freedesktop//DTD D-Bus Bus Configuration 1.0//EN"
         | "http://www.freedesktop.org/standards/dbus/1.0/busconfig.dtd">
         |<busconfig>
         |  <type>session</type>
         |  <listen>unix:dir=$dir</listen>
         |  <policy context="default"><allow send_destination="*"/><allow receive_sender="*"/><allow own="*"/></policy>
         |</busconfig>
         |""".stripMargin,
    )
  end writeFiles

  private def deleteRecursively(path: Path): Unit =
    if Files.isDirectory(path) then Files.list(path).forEach(deleteRecursively)
    Files.delete(path)

  private def eventually[A](what: String)(attempt: => Option[A]): A =
    val deadline = System.nanoTime + TimeUnit.SECONDS.toNanos(10)
    Iterator
      .continually:
        val result = attempt
        if result.isEmpty then Thread.sleep(50)
        result
      .takeWhile(_.nonEmpty || System.nanoTime < deadline)
      .collectFirst:
        case Some(a) => a
      .getOrElse(sys.error(s"Waited in vain until $what"))
end DesktopSession
