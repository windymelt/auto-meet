package dev.capslock.automeet

import java.nio.file.{ Files, Path }
import java.util.Locale


class SetupTest extends munit.FunSuite:
  private given Messages = Messages.of(Locale.ENGLISH)

  /** The home directory of a user who sets up a program that contains "new". */
  private class Home(val dir: Path):
    val program = Files.writeString(dir.resolve("downloaded"), "new")
    val installed = dir.resolve(".local/bin/auto-meet")
    val menuEntry = dir.resolve(".local/share/applications/auto-meet.desktop")
    val loginEntry = dir.resolve(".config/autostart/auto-meet.desktop")

    /** Runs the setup for a user who enters `lines`. */
    def setUp(lines: String*): Either[String, String] =
      val input = lines.iterator
      Setup(program, dir.resolve(".local/bin"), dir.resolve(".local/share"), dir.resolve(".config"))(_ =>
        input.nextOption()
      ).run()

  private val home = FunFixture[Home](_ => Home(Files.createTempDirectory("auto meet")), h => deleteRecursively(h.dir))

  private def deleteRecursively(path: Path): Unit =
    if Files.isDirectory(path) then Files.list(path).forEach(deleteRecursively)
    Files.delete(path)

  home.test("the app is installed, and the applications menu starts the installed one"): home =>
    assert(home.setUp("y").isRight)
    assertEquals(Files.readString(home.installed), "new")
    assert(Files.isExecutable(home.installed))
    assert(Files.readString(home.menuEntry).contains(s"""Exec="${home.installed}""""))

  for (answer, starts) <- Seq("" -> true, "y" -> true, "Y" -> true, "n" -> false, "N" -> false) do
    home.test(s"the answer \"$answer\" makes the app start at login: $starts"): home =>
      assert(home.setUp(answer).isRight)
      assertEquals(Files.exists(home.loginEntry), starts)

  home.test("another answer is asked for again"): home =>
    assert(home.setUp("maybe", "n").isRight)
    assert(!Files.exists(home.loginEntry))

  home.test("setting up again updates the app and changes whether it starts at login"): home =>
    assert(home.setUp("y").isRight)
    Files.writeString(home.program, "newer")
    assert(home.setUp("n").isRight)
    assertEquals(Files.readString(home.installed), "newer")
    assert(!Files.exists(home.loginEntry))

  home.test("nothing changes if the input ends before the answer"): home =>
    assert(home.setUp().isLeft)
    assert(!Files.exists(home.dir.resolve(".local")))
    assert(!Files.exists(home.dir.resolve(".config")))

  home.test("a file that cannot be written is reported"): home =>
    Files.writeString(home.dir.resolve(".config"), "not a directory")
    assert(home.setUp("y").left.exists(_.contains(home.loginEntry.toString)))
end SetupTest
