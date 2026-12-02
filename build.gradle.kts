plugins {
    id("java")
}

group = "org.potatodesigns"
version = "1.0.0"

base {
    archivesName.set("PyroFarmingUtils")
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.265-stable")
    compileOnly(files("pyrofarmin jar/PyroFarming-1.3.2.jar", "pyrofarmin jar/PyroLib-1.6.0.jar"))
    compileOnly("beer.devs:itemsadder-api:4.0.18-beta-10") {
        exclude(group = "org.spigotmc", module = "spigot-api")
    }
    testImplementation("io.papermc.paper:paper-api:26.3.build.265-stable")
    testImplementation(files("pyrofarmin jar/PyroFarming-1.3.2.jar", "pyrofarmin jar/PyroLib-1.6.0.jar"))
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.129.0")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

configurations.testRuntimeClasspath {
    resolutionStrategy.force("io.papermc.paper:paper-api:26.3.build.200-stable")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.test {
    useJUnitPlatform()
}