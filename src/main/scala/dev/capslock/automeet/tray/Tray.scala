package dev.capslock.automeet.tray

import dev.capslock.automeet.dbus.{ Call, Service, Value }
import scala.scalanative.posix.unistd
import Value.*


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
  import Tray.*

  private case class State(icon: String, label: String, revision: Int, items: Vector[(Int, MenuItem)])

  @volatile private var state = State("", "", 0, Vector.empty)
  private val busName = s"org.kde.StatusNotifierItem-${unistd.getpid()}-1"
  // The host restarts when the screen is unlocked, and may start after this app at login.
  private val hostAppears = s"type='signal',sender='org.freedesktop.DBus',member='NameOwnerChanged',arg0='$Watcher'"
  private val service = Service(busName, Seq(hostAppears))(handle)

  register(service)

  /** Shows the themed icon named `icon`, `label` next to it, and `menu`, replacing the previous ones.
   *
   *  An empty `label` shows the icon alone.
   */
  def show(icon: String, label: String, menu: Seq[MenuItem]): Unit =
    val old = state
    val menuChanged = old.items.map(_._2.appearance) != menu.map(_.appearance)
    // Hosts cache items by id, so every replacement uses new ids.
    val firstId = old.items.lastOption.fold(1)(_._1 + 1)
    state =
      if menuChanged then
        State(icon, label, old.revision + 1, menu.toVector.zipWithIndex.map((item, i) => (firstId + i, item)))
      else old.copy(
        icon = icon,
        label = label,
      )
    if old.icon != icon then service.signal(ItemPath, Item, "NewIcon")
    if old.label != label then service.signal(ItemPath, Item, "XAyatanaNewLabel", Str(label), Str(label))
    if menuChanged then service.signal(MenuPath, Menu, "LayoutUpdated", U32(state.revision), I32(0))

  private def register(service: Service): Unit =
    service.post(Watcher, "/StatusNotifierWatcher", Watcher, "RegisterStatusNotifierItem", Str(busName))

  private def properties(path: String): Seq[(String, Value)] =
    if path == ItemPath then
      Seq(
        "Category" -> Str("ApplicationStatus"),
        "Id" -> Str(id),
        "Title" -> Str(title),
        "Status" -> Str("Active"),
        "IconName" -> Str(state.icon),
        "XAyatanaLabel" -> Str(state.label),
        "XAyatanaLabelGuide" -> Str(state.label),
        "ItemIsMenu" -> Bool(true),
        "Menu" -> Obj(MenuPath),
      )
    else Seq("Version" -> U32(3), "Status" -> Str("normal"), "TextDirection" -> Str("ltr"))

  private def handle(service: Service, call: Call): Option[Seq[Value]] =
    val State(_, _, revision, items) = state
    (call.member, call.args) match
      case ("NameOwnerChanged", Vector(_, _, Str(owner))) =>
        if owner.nonEmpty then register(service)
        None
      case ("Introspect", _)             => Introspection.get(call.path).map(xml => Seq(Str(xml)))
      case ("GetAll", _)                 => Some(Seq(Dict(properties(call.path)*)))
      case ("Get", Vector(_, Str(name))) => properties(call.path).collectFirst:
        case (`name`, v) => Seq(Var(v))
      case ("GetLayout", Vector(I32(parent), I32(depth), _)) =>
        val leaves = items.map((id, item) => node(id, look(item), Nil))
        val root =
          if parent == 0 then node(0, Root, if depth == 0 then Nil else leaves)
          else items
            .collectFirst:
              case (`parent`, item) => node(parent, look(item), Nil)
            .getOrElse(node(parent, Dict(), Nil))
        Some(Seq(U32(revision), root))
      case ("GetGroupProperties", Vector(Arr(_, ids), _)) =>
        val wanted = ids.collect:
            case I32(i) => i
          .toSet
        val all = (0, Root) +: items.map((id, item) => (id, look(item)))
        Some(Seq(Arr("(ia{sv})", all.collect:
          case (id, p) if wanted.isEmpty || wanted(id) => Struct(I32(id), p))))
      case ("Event", Vector(I32(id), Str("clicked"), _*)) =>
        items.collectFirst:
          case (`id`, item) => item
        .foreach:
          case MenuItem.Action(_, onClick, _) => onClick()
          case MenuItem.Check(_, _, onClick)  => onClick()
          case MenuItem.Separator             => ()
        Some(Nil)
      case ("Event", _)       => Some(Nil)
      case ("AboutToShow", _) => Some(Seq(Bool(false)))
      case _                  => None
    end match
  end handle
end Tray

object Tray:
  val Watcher = "org.kde.StatusNotifierWatcher"
  val Item = "org.kde.StatusNotifierItem"
  val Menu = "com.canonical.dbusmenu"
  val ItemPath = "/StatusNotifierItem"
  val MenuPath = "/MenuBar"
  val Root = Dict("children-display" -> Str("submenu"))

  /** What the tray icon and its menu answer when a host asks them to describe themselves, by object path.
   *
   *  A host reads from this whether a click can activate the app. GNOME's host shows the menu at once for an icon
   *  that has no Activate method, and waits for a possible second click when it cannot tell.
   */
  val Introspection: Map[String, String] =
    val properties =
      """<interface name="org.freedesktop.DBus.Properties">
        |  <method name="Get">
        |   <arg type="s" direction="in"/><arg type="s" direction="in"/><arg type="v" direction="out"/>
        |  </method>
        |  <method name="GetAll"><arg type="s" direction="in"/><arg type="a{sv}" direction="out"/></method>
        | </interface>
        | <interface name="org.freedesktop.DBus.Introspectable">
        |  <method name="Introspect"><arg type="s" direction="out"/></method>
        | </interface>""".stripMargin
    Map(
      ItemPath ->
        s"""<node>
           | <interface name="$Item">
           |  <property name="Category" type="s" access="read"/>
           |  <property name="Id" type="s" access="read"/>
           |  <property name="Title" type="s" access="read"/>
           |  <property name="Status" type="s" access="read"/>
           |  <property name="IconName" type="s" access="read"/>
           |  <property name="XAyatanaLabel" type="s" access="read"/>
           |  <property name="XAyatanaLabelGuide" type="s" access="read"/>
           |  <property name="ItemIsMenu" type="b" access="read"/>
           |  <property name="Menu" type="o" access="read"/>
           |  <signal name="NewIcon"/>
           |  <signal name="XAyatanaNewLabel"><arg type="s"/><arg type="s"/></signal>
           | </interface>
           | $properties
           |</node>""".stripMargin,
      MenuPath ->
        s"""<node>
           | <interface name="$Menu">
           |  <property name="Version" type="u" access="read"/>
           |  <property name="Status" type="s" access="read"/>
           |  <property name="TextDirection" type="s" access="read"/>
           |  <method name="GetLayout">
           |   <arg type="i" direction="in"/><arg type="i" direction="in"/><arg type="as" direction="in"/>
           |   <arg type="u" direction="out"/><arg type="(ia{sv}av)" direction="out"/>
           |  </method>
           |  <method name="GetGroupProperties">
           |   <arg type="ai" direction="in"/><arg type="as" direction="in"/><arg type="a(ia{sv})" direction="out"/>
           |  </method>
           |  <method name="Event">
           |   <arg type="i" direction="in"/><arg type="s" direction="in"/><arg type="v" direction="in"/>
           |   <arg type="u" direction="in"/>
           |  </method>
           |  <method name="AboutToShow"><arg type="i" direction="in"/><arg type="b" direction="out"/></method>
           |  <signal name="LayoutUpdated"><arg type="u"/><arg type="i"/></signal>
           | </interface>
           | $properties
           |</node>""".stripMargin,
    )
  end Introspection

  /** Returns a menu item and its children, as com.canonical.dbusmenu represents them. */
  def node(id: Int, properties: Value, children: Seq[Value]): Value =
    Struct(I32(id), properties, Arr("v", children.map(Var(_))))

  /** Returns the dbusmenu properties of `item`. Underscores mark access keys in labels, so they are doubled. */
  def look(item: MenuItem): Value =
    item match
      case MenuItem.Separator           => Dict("type" -> Str("separator"))
      case MenuItem.Action(label, _, _) => Dict("label" -> Str(label.replace("_", "__")))
      case MenuItem.Check(label, on, _) =>
        Dict(
          "label" -> Str(label.replace("_", "__")),
          "toggle-type" -> Str("checkmark"),
          "toggle-state" -> I32(if on then 1 else 0),
        )
end Tray
