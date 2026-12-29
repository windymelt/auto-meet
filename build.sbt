scalaVersion := "3.10.1"
semanticdbEnabled := true

lazy val root = (project in file("."))
  .enablePlugins(NativeImagePlugin)
  .settings(
    name := "auto-meet",
    scalacOptions ++= Seq("-deprecation", "-feature", "-Wunused:all"),
    libraryDependencies ++= Seq(
      "com.github.hypfvieh" % "dbus-java-core" % "5.2.2",
      "com.github.hypfvieh" % "dbus-java-transport-native-unixsocket" % "5.2.2",
      "com.lihaoyi" %% "upickle" % "4.4.3",
      "com.typesafe" % "config" % "1.4.10",
      "org.slf4j" % "slf4j-nop" % "2.0.17",
      "org.scalameta" %% "munit" % "1.2.1" % Test,
    ),
    Compile / mainClass := Some("dev.capslock.automeet.main"),
    nativeImageInstalled := true,
    // By default the app would need a CPU with AVX2.
    nativeImageOptions ++= Seq("--no-fallback", "-march=compatibility"),
    // nativeImageRunAgent adds the classes that the run used by reflection to the list that
    // nativeImage reads. Merging keeps the classes that the run did not use.
    nativeImageAgentMerge := true,
    nativeImageAgentOutputDir := (Compile / resourceDirectory).value / "META-INF" / "native-image" / "automeet"
  )
