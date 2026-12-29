package dev.capslock.automeet.calendar

import java.net.http.{ HttpClient, HttpRequest, HttpResponse }
import java.net.URLEncoder
import java.nio.charset.StandardCharsets.UTF_8
import java.time.Duration


private[calendar] object Http:
  private val Timeout = Duration.ofSeconds(15)
  private val client = HttpClient.newBuilder().connectTimeout(Timeout).build()

  def send(request: HttpRequest.Builder): HttpResponse[String] =
    client.send(request.timeout(Timeout).build(), HttpResponse.BodyHandlers.ofString())

  def formEncode(parameters: Map[String, String]): String = parameters
    .map((k, v) => s"${URLEncoder.encode(k, UTF_8)}=${URLEncoder.encode(v, UTF_8)}")
    .mkString("&")
