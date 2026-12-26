package com.github.kr328.clash.service.util

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Atomically writes [target] via a same-directory temp file + fsync + rename.
 * If any step fails, the temp file is removed and any existing [target] remains untouched.
 */
fun writeFileAtomically(target: File, write: (FileOutputStream) -> Unit) {
    val parent = target.parentFile ?: throw IOException("Target has no parent directory: $target")
    if (!parent.exists() && !parent.mkdirs() && !parent.exists()) {
        throw IOException("Failed to create parent directory: $parent")
    }

    val tempFile = File.createTempFile(".${target.name}.", ".tmp", parent)
    try {
        FileOutputStream(tempFile).use { output ->
            write(output)
            output.flush()
            output.fd.sync()
        }
        if (!tempFile.renameTo(target)) {
            throw IOException("Failed to atomically replace $target")
        }
    } catch (t: Throwable) {
        runCatching { tempFile.delete() }
        throw t
    }
}

/**
 * Atomically replaces directory [target] with a copy of [source] using same-parent staging and swap.
 * Each copied file is fsynced before swap. If any step fails, [target] is preserved intact and
 * staging artifacts are cleaned up.
 */
fun copyDirectoryAtomically(source: File, target: File) {
    val parent = target.parentFile ?: throw IOException("Target directory has no parent: $target")
    if (!parent.exists() && !parent.mkdirs() && !parent.exists()) {
        throw IOException("Failed to create parent directory: $parent")
    }

    val token = UUID.randomUUID().toString().take(8)
    val staging = File(parent, ".${target.name}.staging-$token")
    val backup = File(parent, ".${target.name}.backup-$token")

    try {
        if (!staging.mkdirs()) {
            throw IOException("Failed to create staging directory: $staging")
        }

        if (source.exists()) {
            copyTreeWithFsync(source, staging)
        }

        val hadTarget = target.exists()
        if (hadTarget) {
            if (!target.renameTo(backup)) {
                throw IOException("Failed to move existing directory aside: $target")
            }
        }

        if (!staging.renameTo(target)) {
            if (hadTarget && backup.exists()) {
                backup.renameTo(target)
            }
            throw IOException("Failed to promote staging directory to $target")
        }

        if (backup.exists()) {
            runCatching { backup.deleteRecursively() }
        }
    } catch (t: Throwable) {
        runCatching { staging.deleteRecursively() }
        if (!target.exists() && backup.exists()) {
            runCatching { backup.renameTo(target) }
        }
        throw t
    }
}

private fun copyTreeWithFsync(sourceDir: File, destDir: File) {
    val children = sourceDir.listFiles() ?: return
    for (child in children) {
        val dest = File(destDir, child.name)
        if (child.isDirectory) {
            if (!dest.exists() && !dest.mkdirs() && !dest.exists()) {
                throw IOException("Failed to create directory: $dest")
            }
            copyTreeWithFsync(child, dest)
        } else if (child.isFile) {
            child.inputStream().use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                    output.flush()
                    output.fd.sync()
                }
            }
        }
    }
}
