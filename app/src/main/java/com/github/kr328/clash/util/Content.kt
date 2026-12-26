package com.github.kr328.clash.util

import android.content.ContentResolver
import android.net.Uri
import com.github.kr328.clash.common.Global
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream

private fun fileNotFound(file: Uri): FileNotFoundException {
    return FileNotFoundException("$file not found")
}

@Suppress("BlockingMethodInNonBlockingContext")
suspend fun ContentResolver.copyContentTo(
    source: Uri,
    target: Uri
) {
    withContext(Dispatchers.IO) {
        // Stage full source content first so a mid-stream read error never truncates target.
        val staging = File.createTempFile(".copy-", ".tmp", Global.application.cacheDir)
        try {
            (openInputStream(source) ?: throw fileNotFound(source)).use { input ->
                FileOutputStream(staging).use { out ->
                    input.copyTo(out)
                    out.flush()
                }
            }
            val pfd = openFileDescriptor(target, "rwt")
            if (pfd != null) {
                pfd.use { descriptor ->
                    staging.inputStream().use { input ->
                        FileOutputStream(descriptor.fileDescriptor).use { output ->
                            input.copyTo(output)
                            output.flush()
                            runCatching { descriptor.fileDescriptor.sync() }
                        }
                    }
                }
            } else {
                staging.inputStream().use { input ->
                    (openOutputStream(target, "rwt") ?: throw fileNotFound(target)).use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
            }
        } finally {
            runCatching { staging.delete() }
        }
    }
}