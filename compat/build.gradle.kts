// Changed for Vilt, 25 December 2026.
subprojects {
    apply(plugin = "fabric-loom")

    dependencies {
        implementation(project(rootProject.path, configuration = "namedElements"))

        api("net.neoforged:bus:${property("eventbus_version")}") {
            exclude("org.ow2.asm")
        }
    }

    // The mods list shows each of these as a mod of its own, and they carry Vilt's icon.
    tasks.named<ProcessResources>("processResources") {
        from(rootProject.file("src/main/resources/assets/kilt/icon.png"))
    }
}