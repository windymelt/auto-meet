package dev.capslock.automeet.calendar

import java.net.URLEncoder
import scala.concurrent.duration.*
import sttp.client4.*
import sttp.client4.curl.CurlBackend
import sttp.model.Uri


private[calendar] case class Response(statusCode: Int, body: String)


private[calendar] object Http:
  def get(url: String, headers: Map[String, String]): Response =
    send(basicRequest.headers(headers).get(Uri.unsafeParse(url)))

  def postForm(url: String, form: Map[String, String]): Response = send(
    basicRequest.body(formEncode(form)).contentType("application/x-www-form-urlencoded").post(Uri.unsafeParse(url))
  )

  private def send(request: Request[Either[String, String]]): Response =
    val backend = CurlBackend()
    try
      val r = request.response(asStringAlways).readTimeout(15.seconds).send(backend)
      Response(r.code.code, r.body)
    finally backend.close()

  def formEncode(parameters: Map[String, String]): String = parameters
    .map((k, v) => s"${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}")
    .mkString("&")
