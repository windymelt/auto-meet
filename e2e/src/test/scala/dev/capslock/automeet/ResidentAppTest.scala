package dev.capslock.automeet

import java.util.concurrent.TimeUnit


class ResidentAppTest extends munit.FunSuite:
  private val session = FunFixture[DesktopSession](_ => DesktopSession(), _.close())

  session.test("the app shows an icon with a menu in the tray"): session =>
    val app = session.startApp()
    assert(session.icon(app).contains("\"IconName\""))
    assert(session.menu(app).contains("\"Quit\""))

  session.test("starting the app while it runs only notifies the user"): session =>
    val first = session.startApp()
    session.icon(first)
    val second = session.startApp()
    assert(second.waitFor(10, TimeUnit.SECONDS), "the second app stays")
    assertEquals(second.exitValue, 0)
    assert(session.notification().contains("already running"))
    assert(first.isAlive)
