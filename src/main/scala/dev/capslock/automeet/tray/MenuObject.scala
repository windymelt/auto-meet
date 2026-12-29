package dev.capslock.automeet.tray

import java.util.{ List as JList, Map as JMap }
import org.freedesktop.dbus.annotations.{ DBusIgnore, DBusInterfaceName, Position }
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.{ UInt32, Variant }
import org.freedesktop.dbus.Tuple
import scala.annotation.meta.field
import scala.jdk.CollectionConverters.*


@DBusInterfaceName("com.canonical.dbusmenu")
private[tray] trait DBusMenu extends DBusInterface:
  import DBusMenu.*

  def GetLayout(parentId: Int, recursionDepth: Int, propertyNames: JList[String]): Layout[UInt32, MenuNode]
  def GetGroupProperties(ids: JList[Integer], propertyNames: JList[String]): JList[MenuItemProperties]
  def GetProperty(id: Int, name: String): Variant[?]
  def Event(id: Int, eventId: String, data: Variant[?], timestamp: UInt32): Unit
  def AboutToShow(id: Int): Boolean

private[tray] object DBusMenu:
  type Properties = JMap[String, Variant[?]]

  class Layout[A, B](@(Position @field)(0) val revision: A, @(Position @field)(1) val root: B) extends Tuple

  class LayoutUpdated(path: String, val revision: UInt32, val parent: Int)
      extends DBusSignal(path, revision, Integer.valueOf(parent))


/** The D-Bus object that serves the menu to the tray host. The menu has one level under the root, whose id is 0. */
private[tray] class MenuObject extends DBusMenu, ReadOnlyProperties:
  import DBusMenu.*

  private case class State(revision: Int, items: Vector[(Int, MenuItem)])

  @volatile private var state = State(0, Vector.empty)

  /** Replaces the menu and returns its new revision, or None if it looks the same as before. */
  @DBusIgnore
  def replaceItems(items: Seq[MenuItem]): Option[UInt32] =
    val State(revision, current) = state
    Option.when(current.map(_._2.appearance) != items.map(_.appearance)):
      // Hosts cache items by id, so every replacement uses new ids.
      val firstId = current.lastOption.fold(1)(_._1 + 1)
      state = State(revision + 1, items.toVector.zipWithIndex.map((item, i) => (firstId + i, item)))
      UInt32(revision + 1)

  def getObjectPath(): String = StatusNotifierItem.MenuPath

  @DBusIgnore
  def properties: Map[String, Variant[?]] =
    Map("Version" -> Variant(UInt32(3)), "Status" -> Variant("normal"), "TextDirection" -> Variant("ltr"))

  def GetLayout(parentId: Int, recursionDepth: Int, propertyNames: JList[String]): Layout[UInt32, MenuNode] =
    val State(revision, items) = state
    val leaves = items.map((id, item) => MenuNode(id, MenuProperties.of(item), JList.of()))
    val node =
      if parentId != 0 then leaves.find(_.id == parentId).getOrElse(MenuNode(parentId, JMap.of(), JList.of()))
      else
        val children = if recursionDepth == 0 then Vector.empty else leaves
        MenuNode(0, MenuProperties.root, children.map(Variant(_, "(ia{sv}av)"): Variant[?]).asJava)
    Layout(UInt32(revision), node)

  def GetGroupProperties(ids: JList[Integer], propertyNames: JList[String]): JList[MenuItemProperties] =
    val wanted = ids.asScala.map(_.intValue).toSet
    val all = (0, MenuProperties.root) +: state.items.map((id, item) => (id, MenuProperties.of(item)))
    all.collect:
        case (id, properties) if wanted.isEmpty || wanted(id) => MenuItemProperties(id, properties)
      .asJava

  def GetProperty(id: Int, name: String): Variant[?] = state.items
    .collectFirst:
      case (`id`, item) => MenuProperties.of(item).get(name)
    .flatMap(Option(_))
    .getOrElse(Variant(""))

  def Event(id: Int, eventId: String, data: Variant[?], timestamp: UInt32): Unit =
    if eventId == "clicked" then
      state.items.collectFirst:
        case (`id`, item) => item
      .foreach:
        case MenuItem.Action(_, onClick, _) => onClick()
        case MenuItem.Check(_, _, onClick)  => onClick()
        case MenuItem.Separator             => ()

  def AboutToShow(id: Int): Boolean = false
end MenuObject


/** The dbusmenu properties of menu items. */
private object MenuProperties:
  val root: DBusMenu.Properties = JMap.of("children-display", Variant("submenu"))

  def of(item: MenuItem): DBusMenu.Properties =
    item match
      case MenuItem.Separator                => JMap.of("type", Variant("separator"))
      case MenuItem.Action(label, _, _)      => JMap.of("label", Variant(escape(label)))
      case MenuItem.Check(label, checked, _) =>
        JMap.of(
          "label",
          Variant(escape(label)),
          "toggle-type",
          Variant("checkmark"),
          "toggle-state",
          Variant(Integer.valueOf(if checked then 1 else 0)),
        )

  /** Escapes underscores, which mark access keys in menu labels. */
  private def escape(label: String): String = label.replace("_", "__")
