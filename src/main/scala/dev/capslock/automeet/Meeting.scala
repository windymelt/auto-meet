package dev.capslock.automeet

import java.time.{Duration, Instant, ZoneId}

/** A calendar event the user attends on Google Meet. */
case class Meeting(id: String, title: String, start: Instant, end: Instant, url: String):

  /** Returns whether the meeting should be opened automatically at `now`. */
  def isDue(now: Instant): Boolean =
    !now.isBefore(start) && now.isBefore(start.plus(Meeting.OpenWindow))

  /** Returns whether the meeting has started and not yet ended at `now`. */
  def isInProgress(now: Instant): Boolean = !now.isBefore(start) && now.isBefore(end)

object Meeting:
  /** How long after its start a meeting is still opened automatically. */
  val OpenWindow: Duration = Duration.ofMinutes(10)

  /** Returns those of `meetings` that start after `now` on the same day in `zone`. */
  def upcomingToday(meetings: Vector[Meeting], now: Instant, zone: ZoneId): Vector[Meeting] =
    val today = now.atZone(zone).toLocalDate
    meetings.filter(m => m.start.isAfter(now) && m.start.atZone(zone).toLocalDate == today)
