package dev.capslock.automeet

import java.time.{ Duration, Instant, ZoneId }


/** A part of the tray label that the user can turn on and off. */
enum LabelPart:
  case Title, Countdown


/** The text shown next to the tray icon. */
object TrayLabel:
  private val MaxTitleLength = 20

  /** Returns the confirmed meeting in progress, or else today's next meeting with the time left until it starts.
   *
   *  It has only the given `parts`, and is empty if there are no parts or no such meeting.
   */
  def text(meetings: Vector[Meeting], now: Instant, zone: ZoneId, parts: Set[LabelPart]): String =
    val current = meetings.filter(m => m.confirmed && m.isInProgress(now)).maxByOption(_.start)
    val next = Meeting.upcomingToday(meetings, now, zone).headOption
    def name(meeting: Meeting) =
      val title = if parts(LabelPart.Title) then shorten(meeting.title) else ""
      Option(meeting.mark + title).filter(_.nonEmpty && parts.nonEmpty)
    val words = current
      .map(m => Option.when(parts.nonEmpty)("🟠") ++ name(m))
      .orElse(next.map: m =>
        name(m) ++ Option.when(parts(LabelPart.Countdown))(countdown(Duration.between(now, m.start)))
      )
    words.getOrElse(Nil).mkString(" ")

  private def shorten(title: String): String =
    if title.codePointCount(0, title.length) <= MaxTitleLength then title
    else title.substring(0, title.offsetByCodePoints(0, MaxTitleLength)) + "…"

  private def countdown(left: Duration): String =
    if left.toSeconds <= 600 then f"${left.toMinutes}%02d:${left.toSecondsPart}%02d"
    else if left.toHours == 0 then s"${left.toMinutes}m"
    else f"${left.toHours}h${left.toMinutesPart}%02dm"
end TrayLabel
