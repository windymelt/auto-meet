package dev.capslock.automeet

import java.time.Instant


class MeetingTest extends munit.FunSuite:
  private val start = Instant.parse("2027-01-05T01:00:00Z")

  private val meeting = Meeting(
    "e1",
    "定例",
    start,
    start.plusSeconds(1800),
    "https://meet.google.com/abc-defg-hij",
    confirmed = true,
  )

  test("a meeting is due from its start until 10 minutes later"):
    val seconds = Seq(-1, 0, 599, 600)
    assertEquals(seconds.map(s => meeting.isDue(start.plusSeconds(s))), Seq(false, true, true, false))
    assert(
      !meeting
        .copy(
          confirmed = false
        )
        .isDue(start)
    )
end MeetingTest
