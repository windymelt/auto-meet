# Auto Meet

[English](README.md) | 日本語

Google Meetの会議を、開始時刻にブラウザで開くGNOME用のトレイアプリです。

![次の会議と残り時間を表示したトレイアイコンと、そのメニュー](docs/tray.png)

- メインのGoogleカレンダーから、参加を承諾した会議と自分で作成した会議を、カレンダーと同じGoogleアカウントで開きます。Google Meetのリンクが無い予定は表示しません
- トレイアイコンの横に、次の会議のタイトルと開始までの残り時間を表示します。会議中は🟠とその会議のタイトルを表示します
- トレイメニューに、今日のこれからの会議を一覧表示します
- 回答していない招待と「未定」と答えた招待には `[?]` を付け、自動では開きません
- デスクトップの言語設定に合わせて、日本語か英語で表示します

## 必要なもの

- GNOMEと、拡張機能[AppIndicator and KStatusNotifierItem Support](https://extensions.gnome.org/extension/615/appindicator-support/)
- glibc 2.34以降
- libdbus、libcurl、OpenSSL 3、libidn2、zlib

## 導入

1. Google Cloudコンソールで、[Google Calendar APIを有効にします](https://console.cloud.google.com/flows/enableapi?apiid=calendar-json.googleapis.com)。
2. 種類が「デスクトップ アプリ」の[OAuthクライアントを作成](https://console.cloud.google.com/auth/clients)し、JSONを `~/.config/auto-meet/client.json` に保存します。アプリの対象が「外部」の場合は、自分を[テストユーザー](https://console.cloud.google.com/auth/audience)に追加します。
3. アプリをダウンロードし、`setup` を実行します。

   ```sh
   curl -fL https://github.com/windymelt/auto-meet/releases/latest/download/auto-meet-$(uname -m)-linux.tar.gz | tar xz
   ./auto-meet-$(uname -m)-linux/auto-meet setup
   ```

   アプリを `~/.local/bin/auto-meet` にインストールし、スタートメニューに登録します。ログイン時に自動で起動するかどうかは、実行中に選びます。

4. スタートメニューから「Auto Meet」を起動し、トレイメニューから「ログイン」を選びます。

アプリを更新するときは、手順3をもう一度実行し、Auto Meetを終了してから起動し直します。

アプリがカレンダーに対してできるのは、予定の読み取りだけです。ログイン情報は、デスクトップのキーリングに保存します。

## 設定

会議のタイトルと残り時間の表示は、トレイメニューの「会議名を表示」と「残り時間を表示」で切り替えます。選んだ内容は `~/.config/auto-meet/auto-meet.conf` に保存します。`XDG_CONFIG_HOME` を設定している場合は、`$XDG_CONFIG_HOME/auto-meet/auto-meet.conf` に保存します。

このファイルは[HOCON](https://github.com/lightbend/config/blob/main/HOCON.md)形式で、直接編集することもできます。編集した内容は、次の起動時に反映します。

```hocon
showTitle = true
showCountdown = true
```

## 開発

sbt、JDK、Clangと、libdbus、libcurl、OpenSSL、libidn2、zlibの開発用パッケージが必要です。

テストを実行します。`dbus-daemon` と `busctl` も必要です。

```sh
sbt test
```

コードを整形し、未使用のコードを取り除きます。このコマンドで変わるコードは、CIが不合格にします。

```sh
sbt "scalafixAll; scruff check --fix; scruffFmt"
```

アプリをビルドして導入します。

```sh
sbt nativeLinkReleaseFast
target/out/native0.5/scala-*/auto-meet/auto-meet-release-fast setup
```

## ライセンス

[BSD 3-Clause](LICENSE)
