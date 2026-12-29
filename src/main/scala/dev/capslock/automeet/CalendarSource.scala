package dev.capslock.automeet

import java.time.Instant


/** A calendar the app reads meetings from. Every method blocks. */
trait CalendarSource:
  /** Returns the meetings that end after `from` and start before `until`. */
  def fetch(from: Instant, until: Instant): Either[FetchError, Vector[Meeting]]

  /** Lets the user log in through `openUrl`, and returns the reason if the login fails. */
  def login(openUrl: String => Unit): Either[String, Unit]


enum FetchError:
  /** The calendar cannot be read until the user logs in. */
  case LoginRequired(hasLoggedInBefore: Boolean)

  /** The calendar could not be read this time. */
  case Unavailable(reason: String)
