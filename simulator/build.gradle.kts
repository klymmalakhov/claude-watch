// Runs the app's call code on a plain JVM, against fake Android classes.
plugins {
    java
}

// A copy, so that the IDE does not see the same source folder in two modules.
val appSources = tasks.register<Sync>("appSources") {
    from("../app/src/main/java")
    exclude("**/App.java", "**/MainActivity.java")
    into(layout.buildDirectory.dir("app-sources"))
}

sourceSets.main {
    java.srcDir(appSources)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    testLogging.events("passed", "failed", "skipped")
}
