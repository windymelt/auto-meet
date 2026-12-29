package automeet

import java.time.{Duration, Instant}

/** A calendar event the user attends on Google Meet. */
case class Meeting(id: String, title: String, start: Instant, url: String):

  /** Returns whether the meeting should be opened automatically at `now`. */
  def isDue(now: Instant): Boolean =
    !now.isBefore(start) && now.isBefore(start.plus(Meeting.OpenWindow))

object Meeting:
  /** How long after its start a meeting is still opened automatically. */
  val OpenWindow: Duration = Duration.ofMinutes(10)
