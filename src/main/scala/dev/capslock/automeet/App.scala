package dev.capslock.automeet

import dev.capslock.automeet.tray.{ MenuItem, Tray }
import java.time.format.DateTimeFormatter
import java.time.{ Duration, Instant, ZoneId }
import java.util.concurrent.{ Executors, TimeUnit }
import scala.util.control.NonFatal


/** The resident app: opens meetings when they start and shows them in the tray. */
class App(calendar: CalendarSource, settings: SettingsFile, openUrl: String => Unit, notify: (String, String) => Unit)(
    using messages: Messages
):
  import App.*

  // Every field below is read and written only on `mainThread`. Blocking calls to the calendar
  // run on virtual threads and post their results back to it.
  private val mainThread = Executors.newSingleThreadScheduledExecutor()
  private val tray = Tray("auto-meet", "Auto Meet")

  private var meetings = Vector.empty[Meeting]
  private var handled = Set.empty[(String, Instant)]
  private var autoOpen = true
  private var labelParts = LabelPart.values.toSet
  private var problem = Option.empty[FetchError]
  private var nextFetch = Instant.MIN
  private var fetching = false
  private var loggingIn = false

  def start(): Unit =
    onMain(loadSettings())()
    // The scheduler's clock stops during suspend, so each tick compares wall-clock times instead of
    // scheduling a task per meeting.
    mainThread.scheduleWithFixedDelay(() => guarded(tick()), 0, 1, TimeUnit.SECONDS)

  private def loadSettings(): Unit =
    settings.labelParts match
      case Right(parts) => labelParts = parts
      case Left(reason) => notify(messages.cannotReadSettings, reason)

  private def toggleAutoOpen(): Unit = autoOpen = !autoOpen

  private def toggle(part: LabelPart): Unit =
    val shown = !labelParts(part)
    labelParts = if shown then labelParts + part else labelParts - part
    settings.save(part, shown).left.foreach(notify(messages.cannotSaveSettings, _))

  private def tick(): Unit =
    val now = Instant.now()
    if !now.isBefore(nextFetch) then fetch(now)
    val due = meetings.filter(m => m.isDue(now) && !handled(keyOf(m)))
    due.foreach(m => if autoOpen then open(m) else handled += keyOf(m))
    render(now)

  private def fetch(now: Instant): Unit =
    val waitingForLogin = problem.exists(_.isInstanceOf[FetchError.LoginRequired])
    if !fetching && !waitingForLogin then
      fetching = true
      nextFetch = now.plus(FetchInterval)
      inBackground(calendar.fetch(now.minus(Meeting.OpenWindow), now.plus(Lookahead))): result =>
        fetching = false
        result match
          case Right(fetched) =>
            meetings = fetched
            problem = None
          case Left(error) => report(error)

  private def report(error: FetchError): Unit =
    problem = Some(error)
    error match
      case FetchError.LoginRequired(_) =>
        notify(messages.loginRequired, messages.chooseFromMenu(loginLabel(error)))
      case FetchError.Unavailable(reason) => Console.err.println(s"Cannot read the calendar: $reason")

  private def login(): Unit =
    if !loggingIn then
      loggingIn = true
      inBackground(calendar.login(openUrl)): result =>
        loggingIn = false
        result match
          case Right(()) =>
            problem = None
            nextFetch = Instant.MIN
          case Left(reason) => notify(messages.cannotLogIn, reason)

  private def open(meeting: Meeting): Unit =
    handled += keyOf(meeting)
    openUrl(meeting.url)

  private def render(now: Instant): Unit =
    val zone = ZoneId.systemDefault()
    val upcoming = Meeting
      .upcomingToday(meetings, now, zone)
      .map(m => MenuItem.Action(s"${TimeFormat.format(m.start.atZone(zone))}  ${m.mark}${m.title}", onMain(open(m)), m))
    val loginItem = problem.collect { case e: FetchError.LoginRequired =>
      MenuItem.Action(loginLabel(e), onMain(login()))
    }
    val separator = Option.when(upcoming.nonEmpty)(MenuItem.Separator)
    tray.show(
      icon = if problem.isEmpty then NormalIcon else WarningIcon,
      label = TrayLabel.text(meetings, now, zone, labelParts),
      menu = upcoming ++ separator ++ loginItem ++ Vector(
        MenuItem.Check(messages.openAutomatically, autoOpen, onMain(toggleAutoOpen())),
        MenuItem.Check(messages.showTitle, labelParts(LabelPart.Title), onMain(toggle(LabelPart.Title))),
        MenuItem.Check(messages.showCountdown, labelParts(LabelPart.Countdown), onMain(toggle(LabelPart.Countdown))),
        MenuItem.Action(messages.quit, () => sys.exit(0)),
      ),
    )

  private def loginLabel(error: FetchError): String =
    error match
      case FetchError.LoginRequired(false) => messages.logIn
      case _                               => messages.logInAgain

  private def onMain(action: => Unit): () => Unit =
    () => mainThread.execute(() => guarded { action; render(Instant.now()) })

  private def inBackground[A](work: => A)(andThen: A => Unit): Unit =
    Thread.startVirtualThread: () =>
      val result = work
      onMain(andThen(result))()
end App

object App:
  private val FetchInterval = Duration.ofMinutes(1)

  /** How far ahead meetings are fetched, so that they still open while the calendar is unreachable. */
  private val Lookahead = Duration.ofHours(24)
  private val NormalIcon = "camera-web-symbolic"
  private val WarningIcon = "dialog-warning-symbolic"
  private val TimeFormat = DateTimeFormatter.ofPattern("HH:mm")

  /** Identifies one opening: a meeting moved to another time is opened again. */
  private def keyOf(meeting: Meeting): (String, Instant) = (meeting.id, meeting.start)

  /** Runs `action`, logging failures, because an exception would cancel the periodic tick. */
  private def guarded(action: => Unit): Unit =
    try action
    catch case NonFatal(e) => e.printStackTrace()
