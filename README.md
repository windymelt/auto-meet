# Auto Meet

A GNOME tray app that opens the Google Meet meetings on your calendar in your browser when they start.

It opens meetings that you accepted or created on your primary Google calendar, using the account of that calendar. The tray menu lists the rest of today's meetings and turns automatic opening on and off.

Next to the icon, the app shows the title of today's next meeting and the time left until it starts. While a meeting is in progress, it shows 🟠 and the title of that meeting instead.

## Requirements

- GNOME with the AppIndicator and KStatusNotifierItem Support extension
- To build: sbt and GraalVM 25, with `JAVA_HOME` set to GraalVM. The build uses about 4 GB of memory.

## Setup

1. In the Google Cloud console, [enable the Google Calendar API](https://console.cloud.google.com/flows/enableapi?apiid=calendar-json.googleapis.com).
2. In [Google Auth platform](https://console.cloud.google.com/auth/clients), create an OAuth client of the type "Desktop app" and save its JSON as `~/.config/auto-meet/client.json`.
3. Install the app and start it at login:

   ```sh
   sbt nativeImage
   install -Dm755 target/out/jvm/scala-*/auto-meet/native-image/auto-meet ~/.local/bin/auto-meet
   mkdir -p ~/.config/autostart && cp auto-meet.desktop ~/.config/autostart/
   ```

4. Run `auto-meet`, and choose ログイン from the tray menu.

The login is kept in the desktop's keyring and only allows reading calendar events.

## Settings

会議名を表示 and 残り時間を表示 in the tray menu turn the title and the time left on and off. The choices are saved in `~/.config/auto-meet/auto-meet.conf`, a [HOCON](https://github.com/lightbend/config/blob/main/HOCON.md) file that you can also edit yourself; edits apply when the app starts.

```hocon
showTitle = true
showCountdown = true
```

If `XDG_CONFIG_HOME` is set, the app looks for its `auto-meet` directory there instead of in `~/.config`.

## Development

```sh
sbt test
```

dbus-java looks up classes at run time, so the native image needs the list in `src/main/resources/META-INF/native-image/automeet`. After changing the D-Bus code or a dependency, update the list by running the app on the JVM, using the changed features, and quitting it from the tray menu:

```sh
sbt nativeImageRunAgent
```

## License

[BSD 3-Clause](LICENSE)
