package dev.capslock.automeet

import java.lang.ProcessBuilder.Redirect
import java.nio.file.Path

/** Operations on the user's desktop session. */
object Desktop:

  def notify(title: String, body: String): Unit =
    run("notify-send", "--app-name=Auto Meet", "--", title, body)

  /** Opens `url` in the default browser. */
  def openUrl(url: String): Unit = run("xdg-open", url)

  /** Returns the path of this app's file `name` in the user's config directory. */
  def configFile(name: String): Path =
    val config = sys.env.getOrElse("XDG_CONFIG_HOME", s"${sys.props("user.home")}/.config")
    Path.of(config, "auto-meet", name)

  private def run(command: String*): Unit =
    ProcessBuilder(command*).redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD).start()
