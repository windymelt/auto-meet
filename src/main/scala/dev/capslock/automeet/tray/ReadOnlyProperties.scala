package dev.capslock.automeet.tray

import java.util.Map as JMap
import org.freedesktop.dbus.annotations.DBusIgnore
import org.freedesktop.dbus.errors.{ PropertyReadOnly, UnknownProperty }
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.types.Variant
import scala.jdk.CollectionConverters.*


/** A D-Bus object whose properties other processes can read but not set.
 *
 *  dbus-java's @DBusBoundProperty is not used because it replies to Get without wrapping the value in a variant,
 *  which GNOME Shell rejects.
 */
private[tray] trait ReadOnlyProperties extends Properties:
  @DBusIgnore
  def properties: Map[String, Variant[?]]

  def Get[A](interfaceName: String, name: String): A =
    properties.getOrElse(name, throw UnknownProperty(name)).asInstanceOf[A]

  def GetAll(interfaceName: String): JMap[String, Variant[?]] = properties.asJava

  def Set[A](interfaceName: String, name: String, value: A): Unit = throw PropertyReadOnly(name)
