package automeet.calendar

import java.net.URI
import java.net.http.HttpRequest
import java.nio.file.{Files, Path}
import java.time.Instant
import scala.util.Try
import scala.util.control.NonFatal
import automeet.{CalendarSource, FetchError, Meeting}

/** The primary Google Calendar of the logged-in user. */
class GoogleCalendar private (oauth: OAuth) extends CalendarSource:

  def fetch(from: Instant, until: Instant): Either[FetchError, Vector[Meeting]] =
    try
      oauth.accessToken().map { token =>
        Iterator
          .unfold(Option("")) { next =>
            next.map { pageToken =>
              val page = fetchPage(token, from, until, pageToken)
              (page.items, page.nextPageToken)
            }
          }
          .flatten
          .flatMap(_.toMeeting)
          .toVector
      }
    catch case NonFatal(e) => Left(FetchError.Unavailable(e.toString))

  def login(openUrl: String => Unit): Either[String, Unit] =
    try oauth.login(openUrl)
    catch case NonFatal(e) => Left(e.toString)

  private def fetchPage(token: String, from: Instant, until: Instant, pageToken: String): EventPage =
    val query = Map(
      "singleEvents" -> "true",
      "orderBy" -> "startTime",
      "timeMin" -> from.toString,
      "timeMax" -> until.toString,
      "maxAttendees" -> "1",
      "fields" -> GoogleCalendar.Fields
    ) ++ Option.when(pageToken.nonEmpty)("pageToken" -> pageToken)
    val request = HttpRequest
      .newBuilder(URI.create(s"${GoogleCalendar.EventsUrl}?${Http.formEncode(query)}"))
      .header("Authorization", s"Bearer $token")
    val response = Http.send(request)
    if response.statusCode == 401 then oauth.forgetAccessToken()
    if response.statusCode != 200 then sys.error(s"HTTP ${response.statusCode}: ${response.body}")
    upickle.default.read[EventPage](response.body)

object GoogleCalendar:
  private val EventsUrl = "https://www.googleapis.com/calendar/v3/calendars/primary/events"
  private val Fields =
    "nextPageToken,items(id,summary,description,location,hangoutLink,start,end,creator(self,email),attendees(self,email,responseStatus))"

  /** Returns the calendar for the OAuth client in the user's config directory, or why it cannot be used. */
  def load(): Either[String, GoogleCalendar] =
    val config = sys.env.getOrElse("XDG_CONFIG_HOME", s"${sys.props("user.home")}/.config")
    val file = Path.of(config, "auto-meet", "client.json")
    if !Files.exists(file) then Left(s"$file がありません。")
    else
      Try(upickle.default.read[OAuthClientFile](Files.readString(file)).installed).toEither.left
        .map(_ => s"$file が、デスクトップアプリ用のOAuthクライアントのJSONではありません。")
        .map(client => GoogleCalendar(OAuth(client, Keyring("auto-meet", "Auto Meet"))))
