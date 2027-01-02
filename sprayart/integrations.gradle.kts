// Only the client needs the implementation. Keep the API out of the shipped jar.
val luminelVersion = parent!!.property("luminel_api_version").toString()
dependencies {
    add("compileOnly", "dev.luminel:luminel-api:$luminelVersion")
}

// What Sable has for others to ask where its ships are. It comes with Sable, so it stays out of the shipped jar too.
findProperty("sable_companion_version")?.let { version ->
    repositories {
        exclusiveContent {
            forRepository { maven("https://maven.ryanhcode.dev/releases") { name = "Sable" } }
            filter { includeGroup("dev.ryanhcode.sable-companion") }
        }
    }
    val minecraftVersion = property("minecraft_version").toString()
    val fabric = name.endsWith("-fabric")
    val kind = if (fabric) "fabric" else "common"
    val configuration = if (fabric) "modCompileOnly" else "compileOnly"
    val companion = "dev.ryanhcode.sable-companion:sable-companion-$kind-$minecraftVersion:$version"
    dependencies { add(configuration, companion) { (this as ModuleDependency).isTransitive = false } }
}

// Pass absolute local jar paths only to the node being launched. Older loaders remap them for development.
val runtimeConfiguration = extra["integrationRuntime"].toString()
val runModsHere = gradle.startParameter.taskNames.any { it.startsWith("${project.path}:") }
val runMods = findProperty("sprayart.runMods")?.toString().orEmpty().split(",").map { it.trim() }
    .filter { it.isNotEmpty() && runModsHere }
val localMods = runMods.map { file(it) }
if (localMods.isNotEmpty()) {
    repositories {
        exclusiveContent {
            forRepository {
                flatDir {
                    name = "Local mods"
                    dirs(localMods.map { it.parentFile })
                }
            }
            filter { includeGroup("sprayart.local") }
        }
    }
}
// A local jar's version: the first 16 hex digits of the SHA-256 of what it holds. Loom keeps a mod's remap by its name
// and version, so a jar built again under the same file name, versioned alike, ran the first one's remap: old code
// under the new build's name, on 1.20.1 and Fabric up to 1.21.11 (26 Nov 2026).
fun heldVersion(jar: File) = java.security.MessageDigest.getInstance("SHA-256").digest(jar.readBytes())
    .joinToString("") { "%02x".format(it) }.take(16)
for (jar in localMods) {
    val notation = "sprayart.local:${jar.nameWithoutExtension}:${heldVersion(jar)}"
    dependencies { add(runtimeConfiguration, notation) { isTransitive = false } }
}
