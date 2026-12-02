plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    maxHeapSize = "2g"
    testLogging { events("failed", "skipped"); showStandardStreams = true }
    // Slow exhaustive proofs (6x6 and above) are opt-in: -PslowTests
    systemProperty("kyd.slow", project.hasProperty("slowTests").toString())
}

// Development-time puzzle generator: gradle :engine:generatePuzzles
tasks.register<JavaExec>("generatePuzzles") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.keepyourdistance.engine.tools.GeneratePuzzlesKt")
    args(rootProject.file("app/src/main/assets/puzzles.json").absolutePath)
}
tasks.register<JavaExec>("enumerate") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.keepyourdistance.engine.tools.EnumerateKt")
}
