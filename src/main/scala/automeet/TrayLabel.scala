package automeet

import java.time.{Duration, Instant, ZoneId}

/** The text shown next to the tray icon. */
object TrayLabel:
  private val MaxTitleLength = 20

  /** Returns the meeting in progress, or else today's next meeting with the time left until it starts.
    *
    * The text is empty if there is neither.
    */
  def text(meetings: Vector[Meeting], now: Instant, zone: ZoneId): String =
    val current = meetings.filter(_.isInProgress(now)).maxByOption(_.start)
    val next = Meeting.upcomingToday(meetings, now, zone).minByOption(_.start)
    current
      .map(m => s"🟠 ${shorten(m.title)}")
      .orElse(next.map(m => s"${shorten(m.title)} ${countdown(Duration.between(now, m.start))}"))
      .getOrElse("")

  private def shorten(title: String): String =
    if title.codePointCount(0, title.length) <= MaxTitleLength then title
    else title.substring(0, title.offsetByCodePoints(0, MaxTitleLength)) + "…"

  private def countdown(left: Duration): String =
    if left.toSeconds <= 600 then f"${left.toMinutes}%02d:${left.toSecondsPart}%02d"
    else if left.toHours == 0 then s"${left.toMinutes}m"
    else f"${left.toHours}h${left.toMinutesPart}%02dm"
