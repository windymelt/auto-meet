package dev.capslock.automeet.tray

import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.exceptions.DBusExecutionException
import org.freedesktop.dbus.interfaces.DBus


enum MenuItem:
  case Separator

  /** An item that runs `onClick`. Items with the same label and `key` are considered the same. */
  case Action(label: String, onClick: () => Unit, key: Any = ())
  case Check(label: String, checked: Boolean, onClick: () => Unit)

  private[tray] def appearance: Any =
    this match
      case Separator                => Separator
      case Action(label, _, key)    => (label, key)
      case Check(label, checked, _) => (label, checked)


/** An icon with a menu in the desktop's tray. It stays there until the process exits. */
class Tray(id: String, title: String):
  // dbus-java finds the interfaces, signals and structs of this package by reflection. The native
  // image includes only the ones listed in reachability-metadata.json, and a missing one fails when
  // it is first used, not at build time. `sbt nativeImageRunAgent` adds the classes used in that run.
  private val connection = DBusConnectionBuilder.forSessionBus().withShared(false).build()
  private val menu = MenuObject()
  private val item = ItemObject(id, title)
  private val busName = s"org.kde.StatusNotifierItem-${ProcessHandle.current.pid}-1"

  connection.exportObject(StatusNotifierItem.MenuPath, menu)
  connection.exportObject(StatusNotifierItem.Path, item)
  connection.requestBusName(busName)
  // The host restarts when the screen is unlocked, and may start after this app at login.
  connection.addSigHandler(
    classOf[DBus.NameOwnerChanged],
    signal => if signal.name == StatusNotifierWatcher.BusName && signal.newOwner.nonEmpty then register(),
  )
  register()

  /** Shows the themed icon named `icon`, `label` next to it, and `menu`, replacing the previous ones.
   *
   *  An empty `label` shows the icon alone.
   */
  def show(icon: String, label: String, menu: Seq[MenuItem]): Unit =
    if item.replaceIcon(icon) then connection.sendMessage(StatusNotifierItem.NewIcon(StatusNotifierItem.Path))
    if item.replaceLabel(label) then
      connection.sendMessage(StatusNotifierItem.XAyatanaNewLabel(StatusNotifierItem.Path, label, label))
    this.menu.replaceItems(menu).foreach: revision =>
      connection.sendMessage(DBusMenu.LayoutUpdated(StatusNotifierItem.MenuPath, revision, 0))

  private def register(): Unit =
    // Without a host there is nothing to register to; the signal handler registers when one appears.
    try
      connection
        .getRemoteObject(StatusNotifierWatcher.BusName, StatusNotifierWatcher.Path, classOf[StatusNotifierWatcher])
        .RegisterStatusNotifierItem(busName)
    catch case e: DBusExecutionException => Console.err.println(s"No tray host: $e")
end Tray
