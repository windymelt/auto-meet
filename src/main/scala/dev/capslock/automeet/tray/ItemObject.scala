package dev.capslock.automeet.tray

import org.freedesktop.dbus.annotations.{ DBusIgnore, DBusInterfaceName }
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.Variant
import org.freedesktop.dbus.DBusPath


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

  /** Tells the host the new label. `guide` is a text as wide as the label may become. */
  class XAyatanaNewLabel(path: String, label: String, guide: String) extends DBusSignal(path, label, guide)


/** The D-Bus object that describes the tray icon to the host. */
private[tray] class ItemObject(id: String, title: String) extends StatusNotifierItem, ReadOnlyProperties:
  @volatile private var icon = ""
  @volatile private var label = ""

  /** Sets the icon and returns whether it changed. */
  @DBusIgnore
  def replaceIcon(name: String): Boolean =
    val changed = icon != name
    icon = name
    changed

  /** Sets the label and returns whether it changed. */
  @DBusIgnore
  def replaceLabel(text: String): Boolean =
    val changed = label != text
    label = text
    changed

  def getObjectPath(): String = StatusNotifierItem.Path

  @DBusIgnore
  def properties: Map[String, Variant[?]] = Map(
    "Category" -> Variant("ApplicationStatus"),
    "Id" -> Variant(id),
    "Title" -> Variant(title),
    "Status" -> Variant("Active"),
    "IconName" -> Variant(icon),
    "XAyatanaLabel" -> Variant(label),
    "XAyatanaLabelGuide" -> Variant(label),
    "ItemIsMenu" -> Variant(true),
    "Menu" -> Variant(DBusPath(StatusNotifierItem.MenuPath)),
  )
end ItemObject
