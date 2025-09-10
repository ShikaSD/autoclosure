package me.shika

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.SubpluginArtifact
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption

class AutoClosurePlugin : KotlinCompilerPluginSupportPlugin {
    override fun apply(target: Project) {
        target.extensions.create(
            "autoclosure",
            AutoClosureExtension::class.java
        )
    }

    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> {
        val project = kotlinCompilation.target.project
        val extension = project.extensions.findByType(AutoClosureExtension::class.java) ?: AutoClosureExtension()

        return project.objects.listProperty(SubpluginOption::class.java).apply {
            add(
                SubpluginOption(
                    key = "enabled",
                    value = extension.enabled.toString()
                )
            )
        }
    }

    override fun getCompilerPluginId(): String = "autoclosure"

    override fun getPluginArtifact(): SubpluginArtifact =
        SubpluginArtifact(
            groupId = "me.shika",
            artifactId = "autoclosure",
            version = "1.0.0"
        )

    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean =
        kotlinCompilation.compilerOptions.options.languageVersion.get() >= KotlinVersion.KOTLIN_2_0
}

open class AutoClosureExtension {
    var enabled: Boolean = true
}
