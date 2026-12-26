dependencies {
    implementation("com.formdev:flatlaf:3.8")
    implementation("com.google.code.gson:gson:2.15.0")
    // QUIC for the e4mc connection, with native code for every desktop system
    implementation("io.netty:netty-codec-classes-quic:4.2.22.Final")
    for (os in listOf("linux-x86_64", "linux-aarch_64", "osx-x86_64", "osx-aarch_64", "windows-x86_64"))
        runtimeOnly("io.netty:netty-codec-native-quic:4.2.22.Final:$os")
}
// One runnable jar: the panel, its libraries, and the game plugin it installs into the server.
tasks.jar {
    archiveFileName.set("MinigamesPanel.jar")
    manifest { attributes("Main-Class" to "dev.minigames.panel.Main", "Enable-Native-Access" to "ALL-UNNAMED") }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith("jar") }.map { zipTree(it) } })
    from(project(":plugin").tasks.named("jar")) { into("bundled") }
    exclude("META-INF/*.SF", "META-INF/*.RSA", "module-info.class", "META-INF/versions/*/module-info.class")
}
