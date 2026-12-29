package dev.capslock.automeet.calendar

import dev.capslock.automeet.{ Messages, Platform }


class OAuthTest extends munit.FunSuite:
  given Messages = Messages.of(java.util.Locale.ENGLISH)
  test("PKCE hash"):
    val d = Platform.sha256("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk".getBytes)
    assertEquals(
      java.util.Base64.getUrlEncoder.withoutPadding.encodeToString(d),
      "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
    )
  test("redirect with an error, after an unrelated request"):
    val oauth = OAuth(OAuthClient("dummy", "dummy"), Keyring("auto-meet-none", "none"))
    var stray = ""
    val r = oauth.login: url =>
      val q = url
        .split('?')(1)
        .split('&')
        .map(_.split("=", 2))
        .map(a => a(0) -> java.net.URLDecoder.decode(a(1), "UTF-8"))
        .toMap
      Thread: () =>
        val s = ProcessBuilder("curl", "-s", "-w", " %{http_code}", q("redirect_uri") + "/favicon.ico").start()
        stray = String(s.getInputStream.readAllBytes())
        ProcessBuilder(
          "curl",
          "-s",
          "-o",
          "/dev/null",
          s"${q("redirect_uri")}/?state=${q("state")}&error=access_denied",
        )
          .start()
          .waitFor()
        ()
      .start()
    assertEquals(stray, "Not found 404")
    assert(r.left.exists(_.contains("access_denied")), r.toString)
  test("no saved secret"):
    assertEquals(Keyring("auto-meet-none", "none").load(), None)
end OAuthTest
