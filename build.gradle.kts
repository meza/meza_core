import gg.meza.stonecraft.mod
import net.fabricmc.loom.task.RemapJarTask

plugins {
    id("gg.meza.stonecraft")
    `maven-publish`
}

val mcVersion = mod.prop("minecraft_version_virtual", stonecutter.current.version)
val isTesting = mod.prop("testing", "0") != "0"

repositories {
    maven("https://maven.shedaniel.me")
    exclusiveContent {
        forRepository {
            maven("https://api.modrinth.com/maven")
        }
        filter {
            includeGroup("maven.modrinth")
        }
    }
}

stonecutter {
    constants["isTesting"] = isTesting
    swaps["version"] = "private final String MC_VERSION = \"${mcVersion}\";"
    swaps["loader"] = "private final String LOADER = \"${mod.loader}\";"
    swaps["testing"] = when {
        isTesting -> "\"\${group}.supporters.SupportersTestMod\""
        else -> "\"\${group}.supporters.SupportersCore\""
    }
    replacements.string(stonecutter.current.parsed >= "26.2") {
        replace("Minecraft.getInstance().screen", "Minecraft.getInstance().gui.screen()")
    }
    replacements.string(stonecutter.current.parsed >= "26.4") {
        replace("net.minecraft.client.renderer.RenderPipelines", "net.minecraft.client.gui.GuiPipeline")
        replace("RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA", "GuiPipeline.TEXTURED_PREMULTIPLIED_ALPHA")
    }
}

if (isTesting) {
    if (mod.isFabric) {
        sourceSets["main"].java.srcDir("src/testmodFabric/java")
    }
    if (mod.isNeoforge) {
        sourceSets["main"].java.srcDir("src/testmodNeoforge/java")
    }
}

dependencies {

    implementation(libs.posthog)
    include(libs.posthog)

    api("me.shedaniel.cloth:cloth-config-${mod.loader}:${mod.prop("cloth_version")}") {
        exclude(group = "net.fabricmc.fabric-api")
    }

    if (isTesting && mod.isFabric) {
        api("maven.modrinth:modmenu:${mod.prop("modmenu_version")}")
    }

}

modSettings {
    clientOptions {
        fov = 90
        guiScale = 3
        narrator = false
        darkBackground = true
        musicVolume = 0.0
        accessWidenerLocation = project.rootProject.layout.projectDirectory
            .file(
                "src/main/resources/supporters_core.accesswidener",
            )
    }

    variableReplacements = mapOf(
        "minecraftVersionVirtual" to mcVersion,
        "clothVersion" to mod.prop("cloth_version", "*"),
        "entrypoint" to "${mod.group}.supporters.SupportersCore",
        "modmenuEntryPoint" to when {
            isTesting && mod.isFabric -> "[\"${mod.group}.supporters.ModMenuIntegration\"]"
            else -> "[]"
        },
        "neoforgeLogo" to
            when (stonecutter.current.parsed < "26.3") {
                true -> "logoFile"
                false -> "iconFile"
            },
    )
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId = "gg.meza"
            artifactId = "${mod.id}-${mod.loader}"
            version = "${mod.version}+${stonecutter.current.version}"
            artifact(tasks.named("jar"))

        }
    }

    repositories {
        maven {
            val isSnapshot =
                listOf("next", "beta", "alpha", "snapshot").any { it in project.version.toString().lowercase() }
            url = uri(if (isSnapshot) "https://maven.meza.gg/snapshots" else "https://maven.meza.gg/releases")

            name = "mezaRepo"
            url = url

            credentials {
                username = System.getenv("MEZA_MAVEN_USER") ?: ""
                password = System.getenv("MEZA_MAVEN_PASSWORD") ?: ""
            }
        }
    }
}
