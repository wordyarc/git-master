package dev.ashenarx.git.master

import dev.ashenarx.git.master.model.BranchItem
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.commons.ClassRemapper
import org.jetbrains.org.objectweb.asm.commons.Remapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.isDirectory
import kotlin.io.path.readBytes
import kotlin.io.path.relativeTo
import kotlin.streams.asSequence

class ArchitectureTest {

    private val classes: Map<String, Set<String>> by lazy { pluginClasses() }

    @Test
    fun `the plugin classes are found at all`() {
        assertTrue(classes.keys.any { it.startsWith(MODEL) }, "no model classes found, the rules below would pass vacuously")
        assertTrue(classes.keys.any { it.startsWith(SERVICE) }, "no service classes found")
        assertTrue(classes.keys.any { it.startsWith(UI) }, "no ui classes found")
    }

    @Test
    fun `the model depends on neither the UI toolkit, nor the services, nor Git`() {
        assertEquals(
            emptyMap<String, List<String>>(),
            violations(MODEL, forbidden = listOf(SERVICE, UI, GIT, "androidx/compose/", "org/jetbrains/jewel/", "javax/swing/", "java/awt/")),
            "model/ holds plain types; UI and platform services depend on it, not the other way round",
        )
    }

    @Test
    fun `services do not reach into the UI`() {
        assertEquals(
            emptyMap<String, List<String>>(),
            violations(SERVICE, forbidden = listOf(UI, "androidx/compose/", "org/jetbrains/jewel/")),
            "service/ talks to the platform and returns model types, never Compose state",
        )
    }

    @Test
    fun `only services talk to the Git plugin`() {
        assertEquals(
            emptyMap<String, List<String>>(),
            classes
                .filterKeys { !it.startsWith(SERVICE) }
                .mapValues { (_, references) -> references.filter { it.startsWith(GIT) }.sorted() }
                .filterValues { it.isNotEmpty() },
            "the popup works on model types, so it can be shown and tested without a repository",
        )
    }

    @Test
    fun `the clean up dialog works on model types only`() {
        assertEquals(
            emptyMap<String, List<String>>(),
            violations(CLEANUP, forbidden = listOf(SERVICE, UI, GIT)),
            "the dialog is handed the candidates and a callback, so it can be tested without a repository",
        )
    }

    @Test
    fun `the UI reaches services only through PlatformBranchActions`() {
        val bridge = "${UI}PlatformBranchActions"

        assertEquals(
            emptyMap<String, List<String>>(),
            violations(UI, forbidden = listOf(SERVICE)).filterKeys { !it.startsWith(bridge) },
            "everything else in ui/ works against the BranchActions port so that it can be tested without the platform",
        )
    }

    @Test
    fun `subpackages reach the root package only for the bundle`() {
        val bundle = "${ROOT}GitMasterBundle"

        assertEquals(
            emptyMap<String, List<String>>(),
            classes
                .filterKeys { !it.isInRootPackage() }
                .mapValues { (_, references) -> references.filter { it.isInRootPackage() && it != bundle }.sorted() }
                .filterValues { it.isNotEmpty() },
            "the root package wires the popup from the subpackages; a subpackage that calls back into it closes a cycle",
        )
    }

    private fun String.isInRootPackage(): Boolean = startsWith(ROOT) && '/' !in removePrefix(ROOT)

    private fun violations(packagePrefix: String, forbidden: List<String>): Map<String, List<String>> =
        classes
            .filterKeys { it.startsWith(packagePrefix) }
            .mapValues { (_, references) ->
                references
                    .filter { reference -> reference !in COMPILER_GENERATED && forbidden.any(reference::startsWith) }
                    .sorted()
            }
            .filterValues { it.isNotEmpty() }

    private fun pluginClasses(): Map<String, Set<String>> =
        classFilesUnder(rootOf(BranchItem::class.java))
            .filter { (name, _) -> name.startsWith(ROOT) }
            .associate { (name, bytes) -> name to referencesOf(bytes) }

    private fun rootOf(type: Class<*>): Path {
        val resource = type.name.replace('.', '/') + ".class"
        val url = checkNotNull(type.classLoader.getResource(resource)) { "cannot locate $resource" }

        if (url.protocol == "jar") return Path.of(URI(url.path.substringBefore("!/")))

        return generateSequence(Path.of(url.toURI())) { it.parent }.elementAt(resource.count { it == '/' } + 1)
    }

    private fun classFilesUnder(root: Path): List<Pair<String, ByteArray>> {
        if (root.isDirectory()) {
            return Files.walk(root).use { paths ->
                paths.asSequence()
                    .filter { it.extension == "class" }
                    .map { it.relativeTo(root).invariantSeparatorsPathString.removeSuffix(".class") to it.readBytes() }
                    .toList()
            }
        }

        return FileSystems.newFileSystem(root).use { jar ->
            classFilesUnder(jar.getPath("/")).map { (name, bytes) -> name.removePrefix("/") to bytes }
        }
    }

    private fun referencesOf(bytes: ByteArray): Set<String> {
        val references = mutableSetOf<String>()
        val recorder = object : Remapper() {
            override fun map(internalName: String): String {
                references += internalName
                return internalName
            }
        }

        val withBodies = object : ClassVisitor(Opcodes.ASM9) {
            override fun visitMethod(
                access: Int,
                name: String?,
                descriptor: String?,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor = object : MethodVisitor(Opcodes.ASM9) {}
        }

        ClassReader(bytes).accept(ClassRemapper(withBodies, recorder), 0)
        return references
    }

    private companion object {
        const val ROOT = "dev/ashenarx/git/master/"
        const val MODEL = "${ROOT}model/"
        const val SERVICE = "${ROOT}service/"
        const val UI = "${ROOT}ui/"
        const val CLEANUP = "${ROOT}cleanup/"
        const val GIT = "git4idea/"

        val COMPILER_GENERATED = setOf("androidx/compose/runtime/internal/StabilityInferred")
    }
}
