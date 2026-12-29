package automeet.tray

import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.annotations.{DBusIgnore, DBusInterfaceName}
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.Variant

@DBusInterfaceName("org.kde.StatusNotifierWatcher")
private[tray] trait StatusNotifierWatcher extends DBusInterface:
  def RegisterStatusNotifierItem(service: String): Unit

private[tray] object StatusNotifierWatcher:
  val BusName = "org.kde.StatusNotifierWatcher"
  val Path = "/StatusNotifierWatcher"

@DBusInterfaceName("org.kde.StatusNotifierItem")
private[tray] trait StatusNotifierItem extends DBusInterface

private[tray] object StatusNotifierItem:
  val Path = "/StatusNotifierItem"
  val MenuPath = "/MenuBar"

  class NewIcon(path: String) extends DBusSignal(path)

/** The D-Bus object that describes the tray icon to the host. */
private[tray] class ItemObject(id: String, title: String) extends StatusNotifierItem, ReadOnlyProperties:
  @volatile private var icon = ""

  /** Sets the icon and returns whether it changed. */
  @DBusIgnore
  def replaceIcon(name: String): Boolean =
    val changed = icon != name
    icon = name
    changed

  def getObjectPath(): String = StatusNotifierItem.Path

  @DBusIgnore
  def properties: Map[String, Variant[?]] = Map(
    "Category" -> Variant("ApplicationStatus"),
    "Id" -> Variant(id),
    "Title" -> Variant(title),
    "Status" -> Variant("Active"),
    "IconName" -> Variant(icon),
    "ItemIsMenu" -> Variant(true),
    "Menu" -> Variant(DBusPath(StatusNotifierItem.MenuPath))
  )
