// What every node's build does alike: its identity, Java, license and tests, and its maven coordinates. The
// loader's own build script applies this and keeps what only that loader needs.
val modId = parent!!.property("mod_id").toString()
val modVersion = parent!!.property("mod_version").toString()
val minecraft = property("minecraft_version").toString()
val loader = name.substringAfterLast('-')

version = "$modVersion+$minecraft-$loader"
group = parent!!.property("mod_group_id").toString()

the<BasePluginExtension>().archivesName = modId

the<JavaPluginExtension>().toolchain.languageVersion =
    JavaLanguageVersion.of(property("java_version").toString().toInt())

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

// The license, named so it can't clash with another jar's.
tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE")) { rename { "${it}_$modId" } }
}

dependencies {
    "testImplementation"(platform("org.junit:junit-bom:5.11.4"))
    "testImplementation"("org.junit.jupiter:junit-jupiter")
    "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
}

val played = layout.buildDirectory.file("gametest/played").get().asFile
extra["gameTestProperties"] = mapOf(
    "sprayart.played" to played.path,
    // A mixin whose target is gone does nothing in a player's game, so that the rest of the mod goes on. Here it fails.
    "mixin.debug.countInjections" to "true",
)
// A GameTest run fails unless its tests left word that they played: a game that never started, or stopped as its mods
// loaded, ends its run without playing a test, and some loaders call that a success.
tasks.matching { it.name == "runGameTestServer" || it.name == "runGameTest" }.configureEach {
    doFirst { played.delete() }
    doLast {
        if (!played.exists()) {
            throw GradleException("The GameTests never played: the game did not start, or stopped as mods loaded")
        }
    }
}
// Compile only this loader's adapters. Forge and NeoForge also share the deferred registration code.
val platformHalves = mapOf(
    "fabric" to setOf("fabric"),
    "neoforge" to setOf("neoforge", "forgelike"),
    "forge" to setOf("forge", "forgelike"),
)
val otherLoaders = (platformHalves.values.flatten().toSet() - platformHalves.getValue(loader))
    .map { "dev/sprayart/platform/$it/**" }
val treeDir = parent!!.projectDir
// Select item models, item definitions and test structures matching the node's data format.
val dataFormat = property("data_format").toString()
// Sable, which has ships, is there for one version of Minecraft. Elsewhere nothing of ours that needs it is built.
val sableCompanion = findProperty("sable_companion_version")?.toString().orEmpty()
val withoutShips = if (sableCompanion.isEmpty()) {
    listOf("dev/sprayart/compat/sable/**", "dev/sprayart/mixin/sable/**")
} else {
    listOf()
}
val sourceSets = the<SourceSetContainer>()
sourceSets.named("main") {
    java.exclude(otherLoaders + withoutShips)
    resources.srcDir(treeDir.resolve("src/generated/$dataFormat"))
}
sourceSets.matching { it.name == "gametest" }.all {
    java.exclude(otherLoaders)
    resources.srcDir(treeDir.resolve("src/gametest/generated/$dataFormat"))
}

repositories {
    mavenCentral()
}

// The mod's own properties, which every metadata template takes, the GameTests' too.
val modMetadata = mapOf(
    "mod_id" to modId,
    "mod_name" to parent!!.property("mod_name").toString(),
    "mod_description" to parent!!.property("mod_description").toString(),
    "mod_version" to modVersion,
    "mod_license" to rootProject.property("mod_license").toString(),
    "luminel_min_version" to (findProperty("luminel_min_version")
        ?: parent!!.property("luminel_api_version")).toString(),
    "sable_companion_version" to sableCompanion,
    "minecraft_version_range" to property("minecraft_version_range").toString(),
)
extra["modMetadata"] = modMetadata

fun own(vararg names: String) = names.associateWith { property(it).toString() }
// The loader's metadata file, and what its template takes beside the mod's own.
val (metadataFile, loaderMetadata) = when (loader) {
    "fabric" -> "fabric.mod.json" to own("fabric_loader_min_version", "java_version") + mapOf(
        "fabric_api_version" to (findProperty("fabric_api_min_version")
            ?: property("fabric_api_version").toString().substringBefore('+')).toString(),
    )
    "neoforge" -> "META-INF/neoforge.mods.toml" to own("loader_version_range") + mapOf(
        "neo_version" to (findProperty("neo_min_version") ?: property("neo_version")).toString(),
        // NeoForge 26.2 and later read square icons from iconFile and warn about logoFile.
        "icon_key" to (findProperty("neo_icon_key") ?: "logoFile").toString(),
    )
    else -> "META-INF/mods.toml" to own("loader_version_range", "forge_version_range")
}
// What the mixins' config takes. Only Forge's refmap has a name of our choice: Loom adds its own, and NeoForge needs
// none.
val refmap = if (loader == "forge") "\n  \"refmap\": \"$modId.refmap.json\"," else ""
// Before 1.21.4 there are no item definitions, and so not what this one goes into.
val itemMixin = if (dataFormat in setOf("1.20.1", "1.21.1")) "" else "\n    \"client.IsUsingItemMixin\","
fun shipMixins(vararg names: String) =
    if (sableCompanion.isEmpty()) "" else names.joinToString("") { ",\n    \"sable.$it\"" }
val mixinConfig = own("java_version") + mapOf(
    "mixin_refmap" to refmap,
    "item_mixin" to itemMixin,
    "ship_mixins" to shipMixins("AssemblyTransformMixin", "SubLevelAssemblyHelperMixin"),
    "ship_client_mixins" to shipMixins("ClientSubLevelMixin"),
)
val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val properties = modMetadata + loaderMetadata + mixinConfig
    inputs.properties(properties)
    expand(properties)
    from(treeDir.resolve("src/main/templates")) {
        include(metadataFile, "$modId.mixins.json", "dev/sprayart/build.properties")
    }
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
}
sourceSets.named("main") {
    resources.srcDir(generateModMetadata)
}

tasks.named<Test>("test") {
    useJUnitPlatform()
    systemProperty("sprayart.project", treeDir.path)
    inputs.files(
        fileTree(treeDir.resolve("src")) { include("**/*.java") },
        treeDir.resolve("stonecutter.gradle.kts"),
        rootProject.file("settings.gradle.kts"),
    ).withPropertyName("sources").withPathSensitivity(PathSensitivity.RELATIVE)
}

// Local publication coordinates for development. dev.sprayart:sprayart-<loader>:<version>+<minecraft>.
pluginManager.withPlugin("maven-publish") {
    configure<PublishingExtension> {
        publications {
            register<MavenPublication>("mod") {
                artifactId = "$modId-$loader"
                version = "$modVersion+$minecraft"
                from(components["java"])
            }
        }
    }
}
