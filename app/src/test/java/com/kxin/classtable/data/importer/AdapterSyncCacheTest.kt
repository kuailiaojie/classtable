package com.kxin.classtable.data.importer

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class AdapterSyncCacheTest {
    @Test
    fun replacesCacheAndRemovesBackup() {
        val root = Files.createTempDirectory("adapter-cache").toFile()
        try {
            val staging = File(root, "staging").apply { mkdir() }
            val target = File(root, "warehouse").apply { mkdir() }
            val backup = File(root, "backup")
            File(staging, "version").writeText("new")
            File(target, "version").writeText("old")

            replaceCacheDirectory(staging, target, backup)

            assertEquals("new", File(target, "version").readText())
            assertFalse(backup.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun restoresExistingCacheWhenStagingCannotBeActivated() {
        val root = Files.createTempDirectory("adapter-cache").toFile()
        try {
            val staging = File(root, "missing-staging")
            val target = File(root, "warehouse").apply { mkdir() }
            val backup = File(root, "backup")
            File(target, "version").writeText("old")

            assertThrows(IOException::class.java) {
                replaceCacheDirectory(staging, target, backup)
            }

            assertEquals("old", File(target, "version").readText())
            assertFalse(backup.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun recoversBackupLeftByInterruptedReplacement() {
        val root = Files.createTempDirectory("adapter-cache").toFile()
        try {
            val staging = File(root, "missing-staging")
            val target = File(root, "warehouse")
            val backup = File(root, "backup").apply { mkdir() }
            File(backup, "version").writeText("old")

            assertThrows(IOException::class.java) {
                replaceCacheDirectory(staging, target, backup)
            }

            assertEquals("old", File(target, "version").readText())
            assertFalse(backup.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
