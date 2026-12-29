package dev.capslock.automeet

import java.nio.file.{Files, Path}

class SettingsFileTest extends munit.FunSuite:
  private val dir = FunFixture[Path](_ => Files.createTempDirectory("auto-meet"), deleteRecursively)

  private def deleteRecursively(path: Path): Unit =
    if Files.isDirectory(path) then Files.list(path).forEach(deleteRecursively)
    Files.delete(path)

  dir.test("a part of the label is shown unless the file turns it off") { dir =>
    val file = dir.resolve("auto-meet.conf")
    val all = LabelPart.values.toSet
    assertEquals(SettingsFile(file).labelParts, Right(all))
    val parts = Seq("", "other = 1", "showTitle = false", "showCountdown = false, showTitle = true").map { text =>
      Files.writeString(file, text)
      SettingsFile(file).labelParts
    }
    assertEquals(parts, Seq(all, all, Set(LabelPart.Countdown), Set(LabelPart.Title)).map(Right(_)))
  }

  dir.test("saving creates the file and its directory") { dir =>
    val settings = SettingsFile(dir.resolve("auto-meet/auto-meet.conf"))
    assertEquals(settings.save(LabelPart.Title, false), Right(()))
    assertEquals(settings.labelParts, Right(Set(LabelPart.Countdown)))
  }

  dir.test("saving changes only the value") { dir =>
    val file = Files.writeString(dir.resolve("auto-meet.conf"), "# 会議\nshowTitle = true  # title\n\nshowCountdown = true\n")
    assertEquals(SettingsFile(file).save(LabelPart.Title, false), Right(()))
    assertEquals(Files.readString(file), "# 会議\nshowTitle = false  # title\n\nshowCountdown = true\n")
  }

  dir.test("saving adds a missing value at the end") { dir =>
    val file = Files.writeString(dir.resolve("auto-meet.conf"), "# note\nother = 1\n")
    assertEquals(SettingsFile(file).save(LabelPart.Title, false), Right(()))
    assert(Files.readString(file).startsWith("# note\nother = 1\nshowTitle"))
    assertEquals(SettingsFile(file).labelParts, Right(Set(LabelPart.Countdown)))
  }

  dir.test("saving through a symbolic link changes the linked file") { dir =>
    val target = Files.writeString(dir.resolve("dotfile.conf"), "showTitle = true\n")
    val link = Files.createSymbolicLink(dir.resolve("auto-meet.conf"), target)
    assertEquals(SettingsFile(link).save(LabelPart.Title, false), Right(()))
    assert(Files.isSymbolicLink(link))
    assertEquals(Files.readString(target), "showTitle = false\n")
  }

  for text <- Seq("showTitle = {", "showTitle = maybe") do
    dir.test(s"an invalid file is reported and not overwritten: $text") { dir =>
      val file = Files.writeString(dir.resolve("auto-meet.conf"), text)
      assert(SettingsFile(file).labelParts.isLeft)
      assert(SettingsFile(file).save(LabelPart.Title, false).isLeft)
      assertEquals(Files.readString(file), text)
    }

  dir.test("an unreadable file is reported") { dir =>
    val file = Files.writeString(dir.resolve("auto-meet.conf"), "showTitle = false")
    file.toFile.setReadable(false)
    assert(SettingsFile(file).labelParts.isLeft)
  }
