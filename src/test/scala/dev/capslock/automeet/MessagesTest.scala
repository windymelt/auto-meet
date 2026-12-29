package dev.capslock.automeet

import java.util.Locale

class MessagesTest extends munit.FunSuite:
  test("the texts are Japanese for a Japanese locale and English for the others") {
    val quit = Seq("ja-JP", "ja", "en-US", "de-DE", "und").map(tag => Messages.of(Locale.forLanguageTag(tag)).quit)
    assertEquals(quit, Seq("終了", "終了", "Quit", "Quit", "Quit"))
  }
