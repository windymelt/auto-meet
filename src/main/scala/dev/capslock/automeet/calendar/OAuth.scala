package dev.capslock.automeet.calendar

import com.sun.net.httpserver.HttpServer
import dev.capslock.automeet.{ FetchError, Messages }
import java.net.http.{ HttpRequest, HttpResponse }
import java.net.{ InetAddress, InetSocketAddress, URI, URLDecoder }
import java.nio.charset.StandardCharsets.UTF_8
import java.security.{ MessageDigest, SecureRandom }
import java.time.Instant
import java.util.concurrent.{ CompletableFuture, TimeUnit, TimeoutException }
import java.util.Base64
import upickle.default.{ Reader, read }


/** The JSON file that Google Cloud provides for an OAuth client of the desktop app type. */
private[calendar] case class OAuthClientFile(installed: OAuthClient) derives Reader


private[calendar] case class OAuthClient(client_id: String, client_secret: String) derives Reader


/** The user's Google login. The refresh token is kept in `keyring`. */
private[calendar] class OAuth(client: OAuthClient, keyring: Keyring)(using messages: Messages):
  import OAuth.*

  @volatile private var cached = Option.empty[(String, Instant)]

  /** Returns an access token that is valid for at least a minute. */
  def accessToken(): Either[FetchError, String] =
    cached.collect { case (token, expiry) if Instant.now().plusSeconds(60).isBefore(expiry) => token } match
      case Some(token) => Right(token)
      case None        =>
        keyring.load() match
          case None => Left(
            FetchError.LoginRequired(
              hasLoggedInBefore = false
            )
          )
          case Some(refreshToken) => refresh(refreshToken)

  def forgetAccessToken(): Unit = cached = None

  /** Runs the authorization code flow with PKCE, receiving the code on a loopback port. */
  def login(openUrl: String => Unit): Either[String, Unit] =
    val verifier = randomString()
    val state = randomString()
    val redirect = CompletableFuture[Map[String, String]]()
    val server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
    try
      server.createContext("/", exchange => {
        val query = parseQuery(Option(exchange.getRequestURI.getRawQuery).getOrElse(""))
        val isRedirect = query.get("state").contains(state)
        val body = (if isRedirect then messages.closeThisTab else "Not found").getBytes(UTF_8)
        exchange.getResponseHeaders.set("Content-Type", "text/plain; charset=utf-8")
        exchange.sendResponseHeaders(if isRedirect then 200 else 404, body.length)
        exchange.getResponseBody.write(body)
        exchange.close()
        if isRedirect then redirect.complete(query)
      })
      server.start()
      val redirectUri = s"http://127.0.0.1:${server.getAddress.getPort}"
      openUrl(s"$AuthUrl?${Http.formEncode(Map(
          "client_id" -> client.client_id,
          "redirect_uri" -> redirectUri,
          "response_type" -> "code",
          "scope" -> Scope,
          "code_challenge" -> base64(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(UTF_8))),
          "code_challenge_method" -> "S256",
          "state" -> state
        ))}")
      val query = redirect.get(LoginTimeoutMinutes, TimeUnit.MINUTES)
      query.get("code") match
        case None       => Left(messages.googleAnswered(query.getOrElse("error", "?")))
        case Some(code) => exchangeCode(code, verifier, redirectUri)
    catch case _: TimeoutException => Left(messages.loginTimedOut(LoginTimeoutMinutes))
    finally server.stop(1)
  end login

  private def exchangeCode(code: String, verifier: String, redirectUri: String): Either[String, Unit] =
    val response = requestToken(
      "grant_type" -> "authorization_code",
      "code" -> code,
      "code_verifier" -> verifier,
      "redirect_uri" -> redirectUri,
    )
    if response.statusCode != 200 then Left(s"HTTP ${response.statusCode}: ${response.body}")
    else
      val token = read[TokenResponse](response.body)
      token.refresh_token match
        case None               => Left(messages.noRefreshToken)
        case Some(refreshToken) =>
          keyring.save(refreshToken)
          remember(token)
          Right(())

  private def refresh(refreshToken: String): Either[FetchError, String] =
    val response = requestToken("grant_type" -> "refresh_token", "refresh_token" -> refreshToken)
    response.statusCode match
      case 200 => Right(remember(read[TokenResponse](response.body)))
      case 400 if read[TokenError](response.body).error == "invalid_grant" =>
        Left(
          FetchError.LoginRequired(
            hasLoggedInBefore = true
          )
        )
      case status => Left(FetchError.Unavailable(s"HTTP $status: ${response.body}"))

  private def remember(token: TokenResponse): String =
    cached = Some((token.access_token, Instant.now().plusSeconds(token.expires_in)))
    token.access_token

  private def requestToken(parameters: (String, String)*): HttpResponse[String] =
    val form = parameters.toMap ++ Map("client_id" -> client.client_id, "client_secret" -> client.client_secret)
    Http.send(
      HttpRequest
        .newBuilder(URI.create(TokenUrl))
        .header("Content-Type", "application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString(Http.formEncode(form)))
    )
end OAuth

private[calendar] object OAuth:
  private val AuthUrl = "https://accounts.google.com/o/oauth2/v2/auth"
  private val TokenUrl = "https://oauth2.googleapis.com/token"
  private val Scope = "https://www.googleapis.com/auth/calendar.events.readonly"
  private val LoginTimeoutMinutes = 5L

  private case class TokenResponse(access_token: String, expires_in: Long, refresh_token: Option[String] = None)
      derives Reader

  private case class TokenError(error: String) derives Reader

  private def randomString(): String =
    val bytes = new Array[Byte](32)
    SecureRandom().nextBytes(bytes)
    base64(bytes)

  private def base64(bytes: Array[Byte]): String = Base64.getUrlEncoder.withoutPadding.encodeToString(bytes)

  private def parseQuery(query: String): Map[String, String] =
    query
      .split('&')
      .map(_.split("=", 2))
      .collect:
        case Array(k, v) => k -> URLDecoder.decode(v, UTF_8)
      .toMap
end OAuth
