package dev.capslock.automeet.calendar

import dev.capslock.automeet.{ Meeting, Messages }
import java.time.Instant
import java.util.Locale


class EventTest extends munit.FunSuite:
  private given Messages = Messages.of(Locale.ENGLISH)

  private val url = "https://meet.google.com/abc-defg-hij"
  private val urlForMe = s"$url?authuser=me%2Bwork%40example.com"
  private val time = """"start":{"dateTime":"2027-01-05T10:00:00+09:00"},"end":{"dateTime":"2027-01-05T10:30:00+09:00"}"""
  private val link = s""""hangoutLink":"$url""""

  private def meetings(event: String): Vector[Meeting] =
    upickle.default.read[EventPage](s"""{"items":[{"id":"e1","summary":"定例",$event}]}""").items.flatMap(_.toMeeting)

  private def response(
      status: String
  ) = s""""attendees":[{"self":true,"email":"me+work@example.com","responseStatus":"$status"}]"""

  test("an accepted invitation becomes a meeting"):
    val expected = Meeting(
      "e1",
      "定例",
      Instant.parse("2027-01-05T01:00:00Z"),
      Instant.parse("2027-01-05T01:30:00Z"),
      urlForMe,
      confirmed = true,
    )
    assertEquals(meetings(s"$time,$link,${response("accepted")}"), Vector(expected))

  test("an event the user created without attendees becomes a meeting"):
    val event = s"""$time,$link,"creator":{"self":true,"email":"me+work@example.com"}"""
    assertEquals(meetings(event).map(m => (m.url, m.confirmed)), Vector((urlForMe, true)))

  test("a Meet URL in the location is used"):
    assertEquals(meetings(s"""$time,"location":"$url",${response("accepted")}""").map(_.url), Vector(urlForMe))

  for status <- Seq("needsAction", "tentative") do
    test(s"an invitation with the answer $status becomes an unconfirmed meeting"):
      assertEquals(meetings(s"$time,$link,${response(status)}").map(_.confirmed), Vector(false))

  test("an event the user created with others and did not answer is confirmed"):
    val event = s"""$time,$link,"creator":{"self":true},${response("needsAction")}"""
    assertEquals(meetings(event).map(_.confirmed), Vector(true))

  test("a declined invitation is ignored"):
    assertEquals(meetings(s"$time,$link,${response("declined")}"), Vector.empty)

  test("an event the user created and then declined is ignored"):
    assertEquals(meetings(s"""$time,$link,"creator":{"self":true},${response("declined")}"""), Vector.empty)

  test("an event without a title is named so"):
    val event = s"""{"items":[{"id":"e1",$time,$link,${response("accepted")}}]}"""
    val titles = upickle.default.read[EventPage](event).items.flatMap(_.toMeeting).map(_.title)
    assertEquals(titles, Vector("(No title)"))

  test("all-day events and events without a Meet URL are ignored"):
    assertEquals(
      meetings(s""""start":{"date":"2027-01-05"},"end":{"date":"2027-01-06"},$link,${response("accepted")}"""),
      Vector.empty,
    )
    assertEquals(meetings(s"""$time,"location":"https://example.com/",${response("accepted")}"""), Vector.empty)
end EventTest
