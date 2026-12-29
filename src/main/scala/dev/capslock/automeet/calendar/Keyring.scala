package dev.capslock.automeet.calendar

import dev.capslock.automeet.dbus.{ Connection, Value }
import java.nio.charset.StandardCharsets.UTF_8
import Value.*


/** One secret of the application `id` in the desktop's keyring, shown to the user as `label`. */
private[automeet] class Keyring(id: String, label: String):
  private val Bus = "org.freedesktop.secrets"
  private val attributes = StrDict("application" -> id)

  /** Returns the saved secret. Throws if the keyring is locked. */
  def load(): Option[String] = withSession: (c, session) =>
    c.call(Bus, "/org/freedesktop/secrets", "org.freedesktop.Secret.Service", "SearchItems", attributes) match
      case Vector(Arr(_, Seq(Obj(path), _*)), _) =>
        c.call(Bus, path, "org.freedesktop.Secret.Item", "GetSecret", Obj(session)) match
          case Vector(Struct(_, _, Bytes(value), _)) => Some(String(value, UTF_8))
          case _                                     => sys.error("unexpected reply")
      case Vector(_, Arr(_, locked)) if locked.nonEmpty => sys.error("The keyring is locked")
      case _                                            => None

  /** Saves `secret` in place of the previous one. */
  def save(secret: String): Unit =
    withSession: (c, session) =>
      val properties =
        Dict("org.freedesktop.Secret.Item.Label" -> Str(label), "org.freedesktop.Secret.Item.Attributes" -> attributes)
      val value = Struct(Obj(session), Bytes(Array.empty), Bytes(secret.getBytes(UTF_8)), Str("text/plain"))
      c.call(
        Bus,
        "/org/freedesktop/secrets/aliases/default",
        "org.freedesktop.Secret.Collection",
        "CreateItem",
        properties,
        value,
        Bool(true),
      ) match
        case Vector(Obj("/"), _) => sys.error("The keyring is locked")
        case _                   => ()

  private def withSession[A](use: (Connection, String) => A): A =
    val c = Connection()
    try
      c.call(
        Bus,
        "/org/freedesktop/secrets",
        "org.freedesktop.Secret.Service",
        "OpenSession",
        Str("plain"),
        Var(Str("")),
      ) match
        case Vector(_, Obj(session)) => use(c, session)
        case _                       => sys.error("unexpected reply")
    finally c.close()
end Keyring
