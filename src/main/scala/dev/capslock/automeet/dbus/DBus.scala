// scruff: file_ignore(no_null)
package dev.capslock.automeet.dbus

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*


/** A D-Bus value of one of the types that this app uses. */
enum Value:
  case Str(s: String)
  case Obj(path: String)
  case I32(i: Int)
  case U32(i: Int)
  case Bool(b: Boolean)
  case Bytes(bytes: Array[Byte])
  case Arr(element: String, items: Seq[Value])
  case Struct(fields: Value*)
  case Dict(entries: (String, Value)*)
  case StrDict(entries: (String, String)*)
  case Var(value: Value)
  case Other

  /** Returns the D-Bus type signature. */
  def signature: String = this match
    case Str(_)      => "s"
    case Obj(_)      => "o"
    case I32(_)      => "i"
    case U32(_)      => "u"
    case Bool(_)     => "b"
    case Bytes(_)    => "ay"
    case Arr(e, _)   => s"a$e"
    case Struct(fs*) => fs.map(_.signature).mkString("(", "", ")")
    case Dict(_*)    => "a{sv}"
    case StrDict(_*) => "a{ss}"
    case Var(_)      => "v"
    case Other       => sys.error("unsupported type")
end Value


/** The parts of libdbus that [[Connection]] calls. */
@link("dbus-1")
@extern
private object lib:
  type Ptr0 = CVoidPtr

  def dbus_threads_init_default(): CInt = extern
  def dbus_error_init(e: Ptr0): Unit = extern
  def dbus_error_free(e: Ptr0): Unit = extern
  def dbus_bus_get_private(bus: CInt, e: Ptr0): Ptr0 = extern
  def dbus_connection_set_exit_on_disconnect(c: Ptr0, b: CInt): Unit = extern
  def dbus_connection_close(c: Ptr0): Unit = extern
  def dbus_connection_unref(c: Ptr0): Unit = extern
  @blocking def dbus_bus_request_name(c: Ptr0, n: CString, flags: CUnsignedInt, e: Ptr0): CInt = extern
  @blocking def dbus_bus_add_match(c: Ptr0, rule: CString, e: Ptr0): Unit = extern
  @blocking def dbus_connection_read_write(c: Ptr0, ms: CInt): CInt = extern
  def dbus_connection_pop_message(c: Ptr0): Ptr0 = extern
  def dbus_connection_send(c: Ptr0, m: Ptr0, serial: Ptr0): CInt = extern
  @blocking def dbus_connection_send_with_reply_and_block(c: Ptr0, m: Ptr0, ms: CInt, e: Ptr0): Ptr0 = extern
  def dbus_message_new_method_call(d: CString, p: CString, i: CString, m: CString): Ptr0 = extern
  def dbus_message_new_signal(p: CString, i: CString, m: CString): Ptr0 = extern
  def dbus_message_new_method_return(m: Ptr0): Ptr0 = extern
  def dbus_message_new_error(m: Ptr0, n: CString, t: CString): Ptr0 = extern
  def dbus_message_unref(m: Ptr0): Unit = extern
  def dbus_message_get_type(m: Ptr0): CInt = extern
  def dbus_message_get_no_reply(m: Ptr0): CInt = extern
  def dbus_message_get_path(m: Ptr0): CString = extern
  def dbus_message_get_interface(m: Ptr0): CString = extern
  def dbus_message_get_member(m: Ptr0): CString = extern
  def dbus_message_iter_init(m: Ptr0, it: Ptr0): CInt = extern
  def dbus_message_iter_init_append(m: Ptr0, it: Ptr0): Unit = extern
  def dbus_message_iter_append_basic(it: Ptr0, t: CInt, v: Ptr0): CInt = extern
  def dbus_message_iter_open_container(it: Ptr0, t: CInt, sig: CString, sub: Ptr0): CInt = extern
  def dbus_message_iter_close_container(it: Ptr0, sub: Ptr0): CInt = extern
  def dbus_message_iter_get_arg_type(it: Ptr0): CInt = extern
  def dbus_message_iter_get_element_type(it: Ptr0): CInt = extern
  def dbus_message_iter_get_basic(it: Ptr0, v: Ptr0): Unit = extern
  def dbus_message_iter_recurse(it: Ptr0, sub: Ptr0): Unit = extern
  def dbus_message_iter_next(it: Ptr0): CInt = extern
end lib

import lib.*


/** A method call or signal that another process sent. */
case class Call(path: String, interface: String, member: String, args: Vector[Value], isSignal: Boolean)


/** A connection to the session bus for calling methods of other processes. One thread uses it at a time. */
final class Client:
  private val connection = Connection()

  /** Calls a method and returns its results, waiting up to 25 seconds for them. Throws if the reply is an error. */
  def call(dest: String, path: String, interface: String, member: String, args: Value*): Vector[Value] =
    connection.call(dest, path, interface, member, args*)

  /** Acquires `name` on the bus until this connection closes. Returns false if another process has it. */
  def acquireName(name: String): Boolean = connection.acquireName(name)

  def close(): Unit = connection.close()


/** A connection to the session bus that owns `name` and answers what other processes send to it.
 *
 *  A thread of its own receives the method calls, and the signals that match `signalRules`. It answers a call with
 *  what `handle` returns for it, or with an error for None. `handle` gets this service to send from.
 *  `post` and `signal` return without waiting for that thread.
 */
final class Service(name: String, signalRules: Seq[String])(handle: (Service, Call) => Option[Seq[Value]]):
  private val connection = Connection()
  if !connection.acquireName(name) then sys.error(s"Another process has the name $name")
  signalRules.foreach(connection.addMatch)
  Thread(() => connection.serve(handle(this, _))).start()

  /** Sends a call without waiting for its reply. */
  def post(dest: String, path: String, interface: String, member: String, args: Value*): Unit =
    connection.post(dest, path, interface, member, args*)

  /** Sends a signal to every process that listens. */
  def signal(path: String, interface: String, member: String, args: Value*): Unit =
    connection.signal(path, interface, member, args*)


/** A private connection to the session bus. `call` must not run while another thread is in `serve`. */
private class Connection:
  import Connection.*
  dbus_threads_init_default()

  private val c = withError(e => dbus_bus_get_private(0, e))
  dbus_connection_set_exit_on_disconnect(c, 0)

  def close(): Unit =
    dbus_connection_close(c)
    dbus_connection_unref(c)

  /** Lets other processes address this connection as `name`. Returns false if another process has the name. */
  def acquireName(name: String): Boolean =
    Zone(withError(e => dbus_bus_request_name(c, toCString(name), DoNotQueue, e))) != NameExists

  /** Receives the signals that match `rule`. */
  def addMatch(rule: String): Unit = Zone(withError(e => dbus_bus_add_match(c, toCString(rule), e)))

  def call(dest: String, path: String, interface: String, member: String, args: Value*): Vector[Value] =
    Zone:
      val m = dbus_message_new_method_call(toCString(dest), toCString(path), toCString(interface), toCString(member))
      append(m, args)
      try
        val reply = withError(e => dbus_connection_send_with_reply_and_block(c, m, 25000, e))
        try read(reply)
        finally dbus_message_unref(reply)
      finally dbus_message_unref(m)

  def post(dest: String, path: String, interface: String, member: String, args: Value*): Unit = Zone:
    send(dbus_message_new_method_call(toCString(dest), toCString(path), toCString(interface), toCString(member)), args)

  def signal(path: String, interface: String, member: String, args: Value*): Unit = Zone:
    send(dbus_message_new_signal(toCString(path), toCString(interface), toCString(member)), args)

  /** Answers incoming messages with `handle` until the connection closes. None answers with an error. */
  def serve(handle: Call => Option[Seq[Value]]): Unit =
    // A message that another thread sends during the wait stays queued until the wait ends, so each wait is brief.
    while dbus_connection_read_write(c, 100) != 0 do
      var m = dbus_connection_pop_message(c)
      while m != null do
        val kind = dbus_message_get_type(m)
        if kind == 1 || kind == 4 then
          val call = Call(
            str(dbus_message_get_path(m)),
            str(dbus_message_get_interface(m)),
            str(dbus_message_get_member(m)),
            read(m),
            kind == 4,
          )
          val answer = try handle(call) catch case e: Exception => { e.printStackTrace(); None }
          if kind == 1 && dbus_message_get_no_reply(m) == 0 then
            answer match
              case Some(values) => send(dbus_message_new_method_return(m), values)
              case None         =>
                send(dbus_message_new_error(m, c"org.freedesktop.DBus.Error.UnknownMethod", c"unsupported"), Nil)
        dbus_message_unref(m)
        m = dbus_connection_pop_message(c)

  private def send(m: CVoidPtr, args: Seq[Value]): Unit =
    append(m, args)
    // This returns without waiting. While another thread waits in `serve`, the message stays queued, and
    // that thread writes it out when its wait ends.
    dbus_connection_send(c, m, null)
    dbus_message_unref(m)
end Connection

private object Connection:
  /** Asks for a name only if it is free, instead of waiting for it. */
  private val DoNotQueue = 4.toUInt

  /** The reply to a request for a name that another process has. */
  private val NameExists = 3

  /** Memory for a DBusMessageIter, which takes 72 bytes on 64-bit systems. */
  type Iter = CArray[Byte, Nat.Digit2[Nat._9, Nat._6]]

  def str(s: CString): String = if s == null then "" else fromCString(s, java.nio.charset.StandardCharsets.UTF_8)

  def withError[A](f: CVoidPtr => A): A =
    // A DBusError takes 32 bytes and starts with the name and the message.
    val e = stackalloc[CArray[CString, Nat._8]]()
    dbus_error_init(e)
    val result = f(e)
    if !e.at(0) != null then
      val text = s"${str(!e.at(0))}: ${str(!e.at(1))}"
      dbus_error_free(e)
      sys.error(text)
    result

  def append(m: CVoidPtr, args: Seq[Value]): Unit =
    Zone:
      val it = alloc[Iter]()
      dbus_message_iter_init_append(m, it)
      args.foreach(put(it, _))

  private def put(it: CVoidPtr, v: Value)(using Zone): Unit =
    def string(t: Char, s: String) =
      val p = alloc[CString]()
      !p = toCString(s, java.nio.charset.StandardCharsets.UTF_8)
      dbus_message_iter_append_basic(it, t.toInt, p)
    def int(t: Char, i: Int) =
      val p = alloc[CInt]()
      !p = i
      dbus_message_iter_append_basic(it, t.toInt, p)
    def container(parent: CVoidPtr, t: Char, sig: String)(fill: CVoidPtr => Unit) =
      val sub = alloc[Iter]()
      dbus_message_iter_open_container(parent, t.toInt, if sig == null then null else toCString(sig), sub)
      fill(sub)
      dbus_message_iter_close_container(parent, sub)
    def dict(sig: String, entries: Seq[(String, Value)]) = container(it, 'a', sig)(a =>
      entries.foreach((k, x) => container(a, 'e', null) { e => put(e, Value.Str(k)); put(e, x) }))
    v match
      case Value.Str(s)    => string('s', s)
      case Value.Obj(p)    => string('o', p)
      case Value.I32(i)    => int('i', i)
      case Value.U32(i)    => int('u', i)
      case Value.Bool(b)   => int('b', if b then 1 else 0)
      case Value.Bytes(bs) =>
        container(it, 'a', "y"): sub =>
          val p = alloc[Byte]()
          bs.foreach { b => !p = b; dbus_message_iter_append_basic(sub, 'y'.toInt, p) }
      case Value.Arr(e, xs)   => container(it, 'a', e)(sub => xs.foreach(put(sub, _)))
      case Value.Struct(fs*)  => container(it, 'r', null)(sub => fs.foreach(put(sub, _)))
      case Value.Dict(es*)    => dict("{sv}", es.map((k, x) => k -> Value.Var(x)))
      case Value.StrDict(es*) => dict("{ss}", es.map((k, x) => k -> Value.Str(x)))
      case Value.Var(x)       => container(it, 'v', x.signature)(sub => put(sub, x))
      case Value.Other        => sys.error("unsupported type")
  end put

  def read(m: CVoidPtr): Vector[Value] =
    Zone:
      val it = alloc[Iter]()
      if dbus_message_iter_init(m, it) == 0 then Vector.empty else all(it)

  private def all(it: CVoidPtr)(using Zone): Vector[Value] =
    val out = Vector.newBuilder[Value]
    while dbus_message_iter_get_arg_type(it) != 0 do
      out += get(it)
      dbus_message_iter_next(it)
    out.result()

  private def get(it: CVoidPtr)(using Zone): Value =
    def sub() =
      val s = alloc[Iter]()
      dbus_message_iter_recurse(it, s)
      s
    def string() =
      val p = alloc[CString]()
      dbus_message_iter_get_basic(it, p)
      str(!p)
    def int() =
      val p = alloc[CLongLong]()
      dbus_message_iter_get_basic(it, p)
      !p.asInstanceOf[Ptr[CInt]]
    dbus_message_iter_get_arg_type(it).toChar match
      case 's'                                                        => Value.Str(string())
      case 'o'                                                        => Value.Obj(string())
      case 'i'                                                        => Value.I32(int())
      case 'u'                                                        => Value.U32(int())
      case 'b'                                                        => Value.Bool(int() != 0)
      case 'v'                                                        => Value.Var(all(sub()).head)
      case 'r'                                                        => Value.Struct(all(sub())*)
      case 'a' if dbus_message_iter_get_element_type(it) == 'y'.toInt =>
        val s = sub()
        val p = alloc[Byte]()
        val out = Array.newBuilder[Byte]
        while dbus_message_iter_get_arg_type(s) != 0 do
          dbus_message_iter_get_basic(s, p)
          out += !p
          dbus_message_iter_next(s)
        Value.Bytes(out.result())
      case 'a' if dbus_message_iter_get_element_type(it) != 'e'.toInt => Value.Arr("", all(sub()))
      case _                                                          => Value.Other
  end get
end Connection
