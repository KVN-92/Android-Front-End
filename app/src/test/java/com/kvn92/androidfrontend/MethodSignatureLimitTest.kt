package com.kvn92.androidfrontend

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.net.URI
import java.util.zip.ZipFile

/**
 * Pure-JVM bytecode safety guard preventing any Kotlin function, @Composable,
 * Compose-generated $default overload, or captured lambda constructor from
 * approaching the hard 255-word JVM / Dalvik DEX `invoke-static/range` parameter slot limit.
 *
 * When a @Composable exceeds 255 parameter slots, kotlinc + D8/R8 can emit a truncated
 * 8-bit register count in `invoke-static/range` (e.g. 259 & 0xFF == 3), causing Android ART
 * to reject the class at runtime on cold start.
 */
class MethodSignatureLimitTest {

    @Test
    fun allAppBytecodeMethodsStayWellUnder255ParameterSlotLimit() {
        val codeLocation = MainActivity::class.java.protectionDomain?.codeSource?.location
            ?: error("Could not resolve compiled app classes location")
        val root = File(URI(codeLocation.toString()))
        assertTrue("Expected compiled classes location to exist: $root", root.exists())

        val violations = mutableListOf<String>()
        var inspectedClasses = 0
        var inspectedMethods = 0
        var maxSlots = 0
        var maxMethodDesc = ""

        fun inspectBytes(classLabel: String, bytes: ByteArray) {
            inspectedClasses += 1
            for (method in parseMethodSignatures(bytes)) {
                inspectedMethods += 1
                val slots = countParameterSlots(method.descriptor, method.isStatic)
                if (slots > maxSlots) {
                    maxSlots = slots
                    maxMethodDesc = "$classLabel.${method.name} ($slots slots)"
                }
                if (slots > MAX_SAFE_PARAM_SLOTS) {
                    violations += "$classLabel.${method.name}: $slots parameter slots (limit=$MAX_SAFE_PARAM_SLOTS, hard JVM/DEX max=255)"
                }
            }
        }

        if (root.isDirectory) {
            root.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".class") }
                .forEach { file ->
                    val rel = file.relativeTo(root).path.replace(File.separatorChar, '/')
                    if (rel.startsWith("com/kvn92/androidfrontend/")) {
                        inspectBytes(rel.removeSuffix(".class"), file.readBytes())
                    }
                }
        } else if (root.isFile && (root.name.endsWith(".jar") || root.name.endsWith(".zip"))) {
            ZipFile(root).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory &&
                        entry.name.startsWith("com/kvn92/androidfrontend/") &&
                        entry.name.endsWith(".class")
                    ) {
                        val bytes = zip.getInputStream(entry).use { it.readBytes() }
                        inspectBytes(entry.name.removeSuffix(".class"), bytes)
                    }
                }
            }
        }

        assertTrue("Expected to inspect compiled app classes, found $inspectedClasses", inspectedClasses > 50)
        assertTrue("Expected to inspect compiled app methods, found $inspectedMethods", inspectedMethods > 500)
        assertTrue(
            "Found method(s) exceeding $MAX_SAFE_PARAM_SLOTS parameter slots (max=$maxMethodDesc):\n" +
                violations.joinToString("\n"),
            violations.isEmpty()
        )
    }

    private data class ParsedMethod(
        val name: String,
        val descriptor: String,
        val isStatic: Boolean
    )

    private fun countParameterSlots(descriptor: String, isStatic: Boolean): Int {
        val openIdx = descriptor.indexOf('(')
        val closeIdx = descriptor.indexOf(')')
        if (openIdx < 0 || closeIdx <= openIdx) return 0
        var slots = if (isStatic) 0 else 1
        var i = openIdx + 1
        while (i < closeIdx) {
            if (descriptor[i] == '[') {
                while (i < closeIdx && descriptor[i] == '[') {
                    i += 1
                }
                if (i < closeIdx && descriptor[i] == 'L') {
                    val semi = descriptor.indexOf(';', i)
                    if (semi < 0 || semi >= closeIdx) break
                    i = semi + 1
                } else {
                    i += 1
                }
                slots += 1
            } else when (descriptor[i]) {
                'L' -> {
                    val semi = descriptor.indexOf(';', i)
                    if (semi < 0 || semi >= closeIdx) break
                    slots += 1
                    i = semi + 1
                }
                'J', 'D' -> {
                    slots += 2
                    i += 1
                }
                else -> {
                    slots += 1
                    i += 1
                }
            }
        }
        return slots
    }

    /**
     * Minimal JVMS §4.1 ClassFile reader extracting method names, descriptors, and static flags.
     */
    private fun parseMethodSignatures(classBytes: ByteArray): List<ParsedMethod> {
        val input = DataInputStream(BufferedInputStream(classBytes.inputStream()))
        val magic = input.readInt()
        if (magic != 0xCAFEBABE.toInt()) return emptyList()
        input.readUnsignedShort() // minor_version
        input.readUnsignedShort() // major_version

        val cpCount = input.readUnsignedShort()
        val utf8Pool = arrayOfNulls<String>(cpCount)
        var cpIndex = 1
        while (cpIndex < cpCount) {
            when (val tag = input.readUnsignedByte()) {
                1 -> utf8Pool[cpIndex] = input.readUTF() // CONSTANT_Utf8
                3, 4 -> input.skipBytes(4) // Integer, Float
                5, 6 -> { // Long, Double take 2 constant pool slots
                    input.skipBytes(8)
                    cpIndex += 1
                }
                7, 8, 16, 19, 20 -> input.skipBytes(2) // Class, String, MethodType, Module, Package
                9, 10, 11, 12, 17, 18 -> input.skipBytes(4) // Fieldref, Methodref, InterfaceMethodref, NameAndType, Dynamic, InvokeDynamic
                15 -> input.skipBytes(3) // MethodHandle
                else -> error("Unsupported JVM constant pool tag: $tag")
            }
            cpIndex += 1
        }

        input.skipBytes(6) // access_flags, this_class, super_class
        val interfacesCount = input.readUnsignedShort()
        input.skipBytes(interfacesCount * 2)

        val fieldsCount = input.readUnsignedShort()
        repeat(fieldsCount) {
            input.skipBytes(6) // access_flags, name_index, descriptor_index
            skipAttributes(input)
        }

        val methodsCount = input.readUnsignedShort()
        val methods = ArrayList<ParsedMethod>(methodsCount)
        repeat(methodsCount) {
            val accessFlags = input.readUnsignedShort()
            val nameIdx = input.readUnsignedShort()
            val descIdx = input.readUnsignedShort()
            skipAttributes(input)
            val name = utf8Pool.getOrNull(nameIdx).orEmpty()
            val desc = utf8Pool.getOrNull(descIdx).orEmpty()
            methods += ParsedMethod(
                name = name,
                descriptor = desc,
                isStatic = (accessFlags and ACC_STATIC) != 0
            )
        }
        return methods
    }

    private fun skipAttributes(input: DataInputStream) {
        val attrCount = input.readUnsignedShort()
        repeat(attrCount) {
            input.skipBytes(2) // attribute_name_index
            val length = input.readInt()
            var remaining = length
            while (remaining > 0) {
                val skipped = input.skipBytes(remaining)
                if (skipped <= 0) break
                remaining -= skipped
            }
        }
    }

    companion object {
        private const val ACC_STATIC = 0x0008
        private const val MAX_SAFE_PARAM_SLOTS = 200
    }
}
