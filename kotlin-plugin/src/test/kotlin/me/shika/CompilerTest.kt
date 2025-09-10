package me.shika

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCompilerApi::class)
class CompilerTest() {
    private val compiler = KotlinCompilation().apply {
        compilerPluginRegistrars = listOf(AutoclosureCompilerPluginRegistrar())
        classpaths = System.getProperty("java.class.path").split(File.pathSeparator).map { File(it) }
        supportsK2 = true
    }

    @Test
    fun `test`() {
        compiler.sources = listOf(
            """
                import me.shika.autoclosure.autoclosure
                
                inline fun test(@autoclosure i: () -> Int): Int = i()
                
                fun main(): Int = test(42)
            """.source()
        )
        val result = compiler.compile()

        val klass = result.classLoader.loadClass("SourceKt")
        val i = klass.methods.first { it.name == "main" }.invoke(null)
        assertEquals(42, i)
    }
}

fun String.source() = SourceFile.kotlin("Source.kt", this, trimIndent = true)
