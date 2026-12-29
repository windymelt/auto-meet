package dev.capslock.automeet.calendar

import java.time.OffsetDateTime
import upickle.default.Reader
import dev.capslock.automeet.{Meeting, Messages}

/** One page of the response of the Calendar API's events.list. */
private[automeet] case class EventPage(
    items: Vector[Event] = Vector.empty,
    nextPageToken: Option[String] = None
) derives Reader

private[automeet] case class Event(
    id: String,
    start: EventTime,
    end: EventTime,
    summary: Option[String] = None,
    description: String = "",
    location: String = "",
    hangoutLink: String = "",
    creator: Person = Person(),
    attendees: Vector[Person] = Vector.empty
) derives Reader:

  /** Returns the meeting to open for this event, if the user attends it on Google Meet.
    *
    * Its URL selects the user's account, because the browser may be logged in to several.
    */
  def toMeeting(using messages: Messages): Option[Meeting] =
    for
      start <- start.dateTime
      end <- end.dateTime
      url <- Event.MeetUrl.findFirstIn(s"$hangoutLink $location $description")
      user <- attendingUser
    yield Meeting(
      id,
      summary.getOrElse(messages.untitled),
      OffsetDateTime.parse(start).toInstant,
      OffsetDateTime.parse(end).toInstant,
      s"$url?${Http.formEncode(Map("authuser" -> user.email))}"
    )

  /** Returns the user as they appear in this event, if they accepted it or created it without answering. */
  private def attendingUser: Option[Person] =
    attendees.find(_.self).orElse(Option.when(creator.self)(creator)).filter { user =>
      user.responseStatus match
        case "accepted"    => true
        case "needsAction" => creator.self
        case _             => false
    }

private object Event:
  private val MeetUrl = """https://meet\.google\.com/[a-z]{3}-[a-z]{4}-[a-z]{3}\b""".r

/** The start or end of an event. All-day events have no `dateTime`. */
private[automeet] case class EventTime(dateTime: Option[String] = None) derives Reader

private[automeet] case class Person(
    self: Boolean = false,
    email: String = "",
    responseStatus: String = "needsAction"
) derives Reader
