package dev.capslock.automeet

import java.lang.ProcessBuilder.Redirect
import java.nio.file.Path


/** Operations on the user's desktop session. */
object Desktop:

  def notify(title: String, body: String): Unit = run("notify-send", "--app-name=Auto Meet", "--", title, body)

  /** Opens `url` in the default browser. */
  def openUrl(url: String): Unit = run("xdg-open", url)

  /** Returns the path of this app's file `name` in the user's config directory. */
  def configFile(name: String): Path = configHome.resolve("auto-meet").resolve(name)

  def configHome: Path = sys.env.get("XDG_CONFIG_HOME").fold(home.resolve(".config"))(Path.of(_))
  def dataHome: Path = sys.env.get("XDG_DATA_HOME").fold(home.resolve(".local/share"))(Path.of(_))

  /** The directory of the user's own programs. */
  def executables: Path = home.resolve(".local/bin")

  private def home: Path = Path.of(sys.props("user.home"))

  private def run(command: String*): Unit =
    ProcessBuilder(command*).redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD).start()
