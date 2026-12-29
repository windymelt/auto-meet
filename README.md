# Auto Meet

A GNOME tray app that opens the Google Meet meetings on your calendar in your browser when they start.

It opens meetings that you accepted or created on your primary Google calendar, using the account of that calendar. The tray menu lists the rest of today's meetings and turns automatic opening on and off.

## Requirements

- GNOME with the AppIndicator and KStatusNotifierItem Support extension
- Java 21 or later
- Scala CLI, to build

## Setup

1. In the Google Cloud console, [enable the Google Calendar API](https://console.cloud.google.com/flows/enableapi?apiid=calendar-json.googleapis.com).
2. In [Google Auth platform](https://console.cloud.google.com/auth/clients), create an OAuth client of the type "Desktop app" and save its JSON as `~/.config/auto-meet/client.json`.
3. Install the app and start it at login:

   ```sh
   scala-cli --power package . -o ~/.local/bin/auto-meet -f
   mkdir -p ~/.config/autostart && cp auto-meet.desktop ~/.config/autostart/
   ```

4. Run `auto-meet`, and choose ログイン from the tray menu.

The login is kept in the desktop's keyring and only allows reading calendar events.

## Development

```sh
scala-cli test .
```
