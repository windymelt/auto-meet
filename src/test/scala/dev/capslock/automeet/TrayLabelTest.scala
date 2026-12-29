package dev.capslock.automeet

import java.time.{ Instant, OffsetDateTime, ZoneId }


class TrayLabelTest extends munit.FunSuite:
  private val zone = ZoneId.of("Asia/Tokyo")

  private def at(time: String): Instant = OffsetDateTime.parse(s"2027-01-05T$time+09:00").toInstant

  private def meeting(title: String, start: String, end: String) = Meeting(
    title,
    title,
    at(start),
    at(end),
    "https://meet.google.com/abc-defg-hij",
    confirmed = true,
  )

  private def label(now: String, meetings: Meeting*): String =
    TrayLabel.text(meetings.toVector, at(now), zone, LabelPart.values.toSet)

  test("the time left is in hours and minutes, then minutes, then minutes and seconds"):
    val weekly = meeting("週次定例", "15:00:00", "16:00:00")
    val times = Seq("13:35:00", "13:55:00", "14:00:00", "14:00:01", "14:49:59", "14:50:00", "14:50:02", "14:59:59")
    val expected = Seq("1h25m", "1h05m", "1h00m", "59m", "10m", "10:00", "09:58", "00:01")
    assertEquals(times.map(label(_, weekly)), expected.map(left => s"週次定例 $left"))

  test("a meeting in progress is shown until it ends, even if another is about to start"):
    val first = meeting("A", "10:00:00", "11:00:00")
    val second = meeting("B", "11:00:00", "12:00:00")
    val times = Seq("10:00:00", "10:59:59", "11:00:00", "12:00:00")
    assertEquals(times.map(label(_, first, second)), Seq("🟠 A", "🟠 A", "🟠 B", ""))

  test("of overlapping meetings, the one that started last is shown"):
    val long = meeting("A", "10:00:00", "12:00:00")
    val short = meeting("B", "10:30:00", "11:00:00")
    assertEquals(Seq("10:30:00", "11:00:00").map(label(_, long, short)), Seq("🟠 B", "🟠 A"))

  test("of meetings that start at the same time, the first is shown"):
    val both = Seq(meeting("A", "10:00:00", "11:00:00"), meeting("B", "10:00:00", "11:00:00"))
    assertEquals(Seq("09:30:00", "10:00:00").map(label(_, both*)), Seq("A 30m", "🟠 A"))

  test("tomorrow's meetings are not shown"):
    val tomorrow = Meeting(
      "A",
      "A",
      at("10:00:00").plusSeconds(86400),
      at("11:00:00").plusSeconds(86400),
      "",
      confirmed = true,
    )
    assertEquals(label("23:00:00", tomorrow), "")

  test("only the chosen parts are shown"):
    val weekly = Vector(meeting("週次定例", "15:00:00", "16:00:00"))
    val choices = Seq(Set(LabelPart.Title), Set(LabelPart.Countdown), Set.empty[LabelPart])
    val labels = choices.map(parts => Seq("13:35:00", "15:00:00").map(t => TrayLabel.text(weekly, at(t), zone, parts)))
    assertEquals(labels, Seq(Seq("週次定例", "🟠 週次定例"), Seq("1h25m", "🟠"), Seq("", "")))

  test("an unconfirmed meeting is marked, whichever parts are shown"):
    val maybe = Vector(
      meeting("あ" * 21, "15:00:00", "16:00:00").copy(
        confirmed = false
      )
    )
    val choices = Seq(LabelPart.values.toSet, Set(LabelPart.Title), Set(LabelPart.Countdown), Set.empty[LabelPart])
    val cut = "あ" * 20 + "…"
    assertEquals(
      choices.map(TrayLabel.text(maybe, at("14:35:00"), zone, _)),
      Seq(s"[?]$cut 25m", s"[?]$cut", "[?] 25m", ""),
    )

  test("an unconfirmed meeting gives way to the others once it starts, and to one that starts with it"):
    val maybe = meeting("A", "10:00:00", "11:00:00").copy(
      confirmed = false
    )
    val sameTime = meeting("B", "10:00:00", "10:30:00")
    val later = meeting("C", "11:30:00", "12:00:00")
    val times = Seq("09:30:00", "10:00:00", "10:30:00")
    assertEquals(times.map(label(_, maybe, sameTime, later)), Seq("B 30m", "🟠 B", "C 1h00m"))

  test("a title longer than 20 characters is cut"):
    val titles = Seq("あ" * 20, "🎉" * 21)
    val expected = Seq("あ" * 20, "🎉" * 20 + "…")
    assertEquals(titles.map(t => label("10:00:00", meeting(t, "10:00:00", "11:00:00"))), expected.map(t => s"🟠 $t"))
end TrayLabelTest
