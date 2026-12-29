package dev.capslock.automeet

import java.util.Locale


/** The texts that the app shows to the user, in one language. */
trait Messages:
  def openAutomatically: String
  def showTitle: String
  def showCountdown: String
  def logIn: String
  def logInAgain: String
  def quit: String

  def untitled: String

  def cannotStart: String
  def cannotReadSettings: String
  def cannotSaveSettings: String
  def loginRequired: String

  /** Tells the user to choose `menuItem` from the tray menu. */
  def chooseFromMenu(menuItem: String): String
  def cannotLogIn: String

  def fileMissing(file: String): String
  def notDesktopClient(file: String): String

  /** Tells the user, in the browser, that the login continues in the app. */
  def closeThisTab: String
  def googleAnswered(error: String): String
  def loginTimedOut(minutes: Long): String
  def noRefreshToken: String

  def usage: String
  def alreadyRunning: String
  def useTrayIcon: String

  def aboutToInstall: String
  def startAtLogin: String
  def installed(startsAtLogin: Boolean): String
  def nothingChanged: String
  def cannotChange(file: String, reason: String): String
end Messages

object Messages:
  /** Returns the texts in the language of `locale`, or in English if there is no translation. */
  def of(locale: Locale): Messages =
    if locale.getLanguage == "ja" then Japanese else English

  private object English extends Messages:
    def openAutomatically = "Open automatically"
    def showTitle = "Show title"
    def showCountdown = "Show time left"
    def logIn = "Log in"
    def logInAgain = "Log in again"
    def quit = "Quit"
    def untitled = "(No title)"
    def cannotStart = "Auto Meet cannot start"
    def cannotReadSettings = "Cannot read the settings file"
    def cannotSaveSettings = "Cannot save the settings"
    def loginRequired = "Log in to Google"
    def chooseFromMenu(menuItem: String) = s"Choose “$menuItem” from the menu of the tray icon."
    def cannotLogIn = "Cannot log in to Google"
    def fileMissing(file: String) = s"$file does not exist."
    def notDesktopClient(file: String) = s"$file is not the JSON of an OAuth client for a desktop app."
    def closeThisTab = "Close this tab and return to the desktop."
    def googleAnswered(error: String) = s"Google answered: $error"
    def loginTimedOut(minutes: Long) = s"The login was not completed within $minutes minutes."
    def noRefreshToken = "Google did not return a refresh token."

    def usage =
      """Usage: auto-meet [setup]
        |
        |Without an argument, stays in the tray and opens meetings when they start.
        |
        |  setup  Install the app and add it to the applications menu""".stripMargin

    def alreadyRunning = "Auto Meet is already running"
    def useTrayIcon = "Use the menu of its tray icon."
    def aboutToInstall = "This installs Auto Meet as ~/.local/bin/auto-meet and adds it to the applications menu."
    def startAtLogin = "Start it automatically at login?"

    def installed(startsAtLogin: Boolean) =
      s"""Installed. You can start Auto Meet from the applications menu.
         |${if startsAtLogin then "It starts automatically at login." else "It does not start automatically at login."}
         |If Auto Meet is running, quit it and start it again.""".stripMargin

    def nothingChanged = "Stopped without changing anything."
    def cannotChange(file: String, reason: String) = s"Cannot change $file: $reason"
  end English

  private object Japanese extends Messages:
    def openAutomatically = "自動で開く"
    def showTitle = "会議名を表示"
    def showCountdown = "残り時間を表示"
    def logIn = "ログイン"
    def logInAgain = "再ログイン"
    def quit = "終了"
    def untitled = "(タイトルなし)"
    def cannotStart = "Auto Meet を起動できません"
    def cannotReadSettings = "設定ファイルを読めませんでした"
    def cannotSaveSettings = "設定を保存できませんでした"
    def loginRequired = "Googleへのログインが必要です"
    def chooseFromMenu(menuItem: String) = s"トレイアイコンのメニューから「$menuItem」を選んでください。"
    def cannotLogIn = "Googleにログインできませんでした"
    def fileMissing(file: String) = s"$file がありません。"
    def notDesktopClient(file: String) = s"$file が、デスクトップアプリ用のOAuthクライアントのJSONではありません。"
    def closeThisTab = "このタブを閉じて、デスクトップに戻ってください。"
    def googleAnswered(error: String) = s"Googleの応答: $error"
    def loginTimedOut(minutes: Long) = s"${minutes}分以内にログインが完了しませんでした。"
    def noRefreshToken = "Googleからリフレッシュトークンが返りませんでした。"

    def usage =
      """使い方: auto-meet [setup]
        |
        |引数を付けないと、トレイに常駐し、会議を開始時刻に開きます。
        |
        |  setup  インストールし、スタートメニューに登録します""".stripMargin

    def alreadyRunning = "Auto Meet はすでに起動しています"
    def useTrayIcon = "トレイアイコンのメニューから操作できます。"
    def aboutToInstall = "Auto Meet を ~/.local/bin/auto-meet にインストールし、スタートメニューに登録します。"
    def startAtLogin = "ログイン時に自動で起動しますか?"

    def installed(startsAtLogin: Boolean) =
      s"""インストールしました。スタートメニューの「Auto Meet」から起動できます。
         |${if startsAtLogin then "ログイン時に自動で起動します。" else "ログイン時に自動では起動しません。"}
         |Auto Meet を実行中の場合は、終了してから起動し直してください。""".stripMargin

    def nothingChanged = "何も変更せずに終了しました。"
    def cannotChange(file: String, reason: String) = s"$file を変更できませんでした: $reason"
  end Japanese
end Messages
