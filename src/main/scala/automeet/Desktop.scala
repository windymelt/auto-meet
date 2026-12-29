package automeet

import java.lang.ProcessBuilder.Redirect

/** Operations on the user's desktop session. */
object Desktop:

  def notify(title: String, body: String): Unit =
    run("notify-send", "--app-name=Auto Meet", "--", title, body)

  /** Opens `url` in the default browser. */
  def openUrl(url: String): Unit = run("xdg-open", url)

  private def run(command: String*): Unit =
    ProcessBuilder(command*).redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD).start()
