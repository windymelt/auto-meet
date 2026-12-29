package dev.capslock.automeet.tray;

import java.util.List;
import java.util.Map;
import org.freedesktop.dbus.Struct;
import org.freedesktop.dbus.annotations.Position;
import org.freedesktop.dbus.types.Variant;

// dbus-java derives D-Bus types from the generic signatures of fields. The Scala compiler does not
// emit them for vals, so structs that contain collections are declared in Java.

/** A menu item and its children, as com.canonical.dbusmenu represents them. */
class MenuNode extends Struct {
    @Position(0) final int id;
    @Position(1) final Map<String, Variant<?>> properties;
    @Position(2) final List<Variant<?>> children;

    MenuNode(int id, Map<String, Variant<?>> properties, List<Variant<?>> children) {
        this.id = id;
        this.properties = properties;
        this.children = children;
    }
}

/** The properties of one menu item. */
class MenuItemProperties extends Struct {
    @Position(0) final int id;
    @Position(1) final Map<String, Variant<?>> properties;

    MenuItemProperties(int id, Map<String, Variant<?>> properties) {
        this.id = id;
        this.properties = properties;
    }
}
