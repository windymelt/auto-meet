package dev.capslock.automeet.calendar

import java.nio.charset.StandardCharsets.UTF_8
import java.util.{ List as JList, Map as JMap }
import org.freedesktop.dbus.annotations.{ DBusInterfaceName, Position }
import org.freedesktop.dbus.connections.impl.{ DBusConnection, DBusConnectionBuilder }
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.types.Variant
import org.freedesktop.dbus.{ DBusPath, Struct, Tuple }
import scala.annotation.meta.field
import scala.jdk.CollectionConverters.*


/** One secret of the application `id` in the desktop's keyring, shown to the user as `label`. */
private[automeet] class Keyring(id: String, label: String):
  import SecretService.*

  private val attributes = JMap.of("application", id)

  /** Returns the saved secret. Throws if the keyring is locked. */
  def load(): Option[String] = withSession: (connection, service, session) =>
    val found = service.SearchItems(attributes)
    if found.first.isEmpty && !found.second.isEmpty then sys.error("The keyring is locked")
    found.first.asScala.headOption.map: path =>
      val item = connection.getRemoteObject(BusName, path.getPath, classOf[Item])
      String(item.GetSecret(session).value, UTF_8)

  /** Saves `secret` in place of the previous one. */
  def save(secret: String): Unit =
    withSession: (connection, _, session) =>
      val collection = connection.getRemoteObject(BusName, DefaultCollection, classOf[Collection])
      val properties = JMap.of[String, Variant[?]](
        "org.freedesktop.Secret.Item.Label",
        Variant(label),
        "org.freedesktop.Secret.Item.Attributes",
        Variant(attributes, "a{ss}"),
      )
      val value = Secret(session, Array.empty[Byte], secret.getBytes(UTF_8), "text/plain")
      val created = collection.CreateItem(properties, value, true)
      if created.first.getPath == "/" then sys.error("The keyring is locked")

  private def withSession[A](use: (DBusConnection, Service, DBusPath) => A): A =
    val connection = DBusConnectionBuilder.forSessionBus().withShared(false).build()
    try
      val service = connection.getRemoteObject(BusName, ServicePath, classOf[Service])
      use(connection, service, service.OpenSession("plain", Variant("")).second)
    finally connection.close()
end Keyring


/** The parts of the freedesktop.org Secret Service API that [[Keyring]] calls. */
private[calendar] object SecretService:
  val BusName = "org.freedesktop.secrets"
  val ServicePath = "/org/freedesktop/secrets"
  val DefaultCollection = "/org/freedesktop/secrets/aliases/default"

  @DBusInterfaceName("org.freedesktop.Secret.Service")
  trait Service extends DBusInterface:
    def OpenSession(algorithm: String, input: Variant[?]): Pair[Variant[?], DBusPath]
    def SearchItems(attributes: JMap[String, String]): Pair[JList[DBusPath], JList[DBusPath]]

  @DBusInterfaceName("org.freedesktop.Secret.Collection")
  trait Collection extends DBusInterface:
    def CreateItem(properties: JMap[String, Variant[?]], secret: Secret, replace: Boolean): Pair[DBusPath, DBusPath]

  @DBusInterfaceName("org.freedesktop.Secret.Item")
  trait Item extends DBusInterface:
    def GetSecret(session: DBusPath): Secret

  class Pair[A, B](@(Position @field)(0) val first: A, @(Position @field)(1) val second: B) extends Tuple

  class Secret(
      @(Position @field)(0) val session: DBusPath,
      @(Position @field)(1) val parameters: Array[Byte],
      @(Position @field)(2) val value: Array[Byte],
      @(Position @field)(3) val contentType: String,
  ) extends Struct
end SecretService
