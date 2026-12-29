scalaVersion := "3.10.1"
semanticdbEnabled := true
scalacOptions ++= Seq("-deprecation", "-feature", "-Wunused:all")

lazy val root = (project in file("."))
  .aggregate(e2e)
  .enablePlugins(ScalaNativePlugin)
  .settings(
    name := "auto-meet",
    libraryDependencies ++= Seq(
      "com.lihaoyi" %% "upickle" % "4.4.3",
      "com.softwaremill.sttp.client4" %% "core" % "4.2.0",
      "io.github.cquiroz" %% "scala-java-time" % "2.11.0",
      "io.github.cquiroz" %% "scala-java-time-tzdb" % "2.11.0",
      "org.ekrich" %% "sconfig" % "2.2.0",
      "org.scalameta" %% "munit" % "1.2.1" % Test,
    ),
    // munit is built with an earlier 0.5 version of Scala Native, which stays compatible within 0.5.
    libraryDependencySchemes += "org.scala-native" % "test-interface_native0.5_3" % "always",
    Compile / mainClass := Some("dev.capslock.automeet.main")
  )

// Tests that run the released program.
lazy val e2e = project
  .settings(
    libraryDependencies += "org.scalameta" %% "munit" % "1.2.1" % Test,
    Test / fork := true,
    Test / envVars +=
      "AUTO_MEET" -> fileConverter.value.toPath((LocalRootProject / Compile / nativeLinkReleaseFast).value).toString,
  )
