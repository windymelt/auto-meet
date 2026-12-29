# Auto Meet

English | [日本語](README.ja.md)

A GNOME tray app that opens your Google Meet meetings in the browser when they start.

![The tray icon with the next meeting and the time left, and its menu](docs/tray.png)

- Opens the meetings you accepted or created on your primary Google calendar, with the right Google account. Events without a Google Meet link are not shown
- Shows the next meeting and the time left next to the tray icon, or 🟠 and the title during a meeting
- Lists the rest of today's meetings in the tray menu
- Marks invitations you have not answered, or answered with "Maybe", with `[?]`, and does not open them automatically
- Speaks English and Japanese, following the language of your desktop

## Requirements

- GNOME with the [AppIndicator and KStatusNotifierItem Support](https://extensions.gnome.org/extension/615/appindicator-support/) extension
- glibc 2.34 or later

## Setup

1. In the Google Cloud console, [enable the Google Calendar API](https://console.cloud.google.com/flows/enableapi?apiid=calendar-json.googleapis.com).
2. [Create an OAuth client](https://console.cloud.google.com/auth/clients) of the type "Desktop app", and save its JSON as `~/.config/auto-meet/client.json`. If the app's audience is External, also add yourself as a [test user](https://console.cloud.google.com/auth/audience).
3. Download the app, and make it start at login:

   ```sh
   curl -fL https://github.com/windymelt/auto-meet/releases/latest/download/auto-meet-$(uname -m)-linux.tar.gz | tar xz
   install -Dm755 auto-meet-$(uname -m)-linux/auto-meet ~/.local/bin/auto-meet
   install -Dm644 auto-meet-$(uname -m)-linux/auto-meet.desktop ~/.config/autostart/auto-meet.desktop
   ```

4. Run `auto-meet`, and choose Log in from the tray menu.

The app can only read your calendar events. It keeps the login in the desktop's keyring.

## Settings

Turn the title and the time left on and off with Show title and Show time left in the tray menu. The app saves the choices in `~/.config/auto-meet/auto-meet.conf`, or in `$XDG_CONFIG_HOME/auto-meet/auto-meet.conf` if `XDG_CONFIG_HOME` is set.

You can also edit this file, which is in the [HOCON](https://github.com/lightbend/config/blob/main/HOCON.md) format. Edits apply when the app starts.

```hocon
showTitle = true
showCountdown = true
```

## Development

You need sbt and GraalVM 25, with `JAVA_HOME` set to GraalVM.

Run the tests:

```sh
sbt test
```

Format the code and remove what is unused. CI rejects code that these commands would change:

```sh
sbt "scalafixAll; scruff check --fix; scruffFmt"
```

Build the app and install it:

```sh
sbt nativeImage
install -Dm755 target/out/jvm/scala-*/auto-meet/native-image/auto-meet ~/.local/bin/auto-meet
```

After changing the D-Bus code or a dependency, update the native image's class list. This starts the app; use the changed features, then choose Quit from the tray menu:

```sh
sbt nativeImageRunAgent
```

Pushing a tag such as `v0.1.0` builds the app on GitHub Actions and creates a draft release.

## License

[BSD 3-Clause](LICENSE)
