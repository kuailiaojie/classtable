package com.kxin.classtable.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMergeTest {
    private data class Record(val id: String, val updatedAt: Long, val value: String = "")

    private fun merge(
        local: List<Record> = emptyList(),
        remote: List<Record> = emptyList(),
        localTombstones: Map<String, Long> = emptyMap(),
        remoteTombstones: List<Pair<String, Long>> = emptyList(),
    ) = SyncMerge.reconcile(local, remote, localTombstones, remoteTombstones, { it.id }, { it.updatedAt })

    @Test
    fun `merge takes newest record but local wins a timestamp tie`() {
        val local = listOf(Record("tie", 5, "local"), Record("newer", 6), Record("local", 1))
        val remote = listOf(Record("tie", 5, "remote"), Record("newer", 7), Record("remote", 2))
        val records = merge(local, remote).records.associateBy { it.id }
        assertEquals(setOf("tie", "newer", "local", "remote"), records.keys)
        assertEquals("local", records.getValue("tie").value)
        assertEquals(7L, records.getValue("newer").updatedAt)
    }

    @Test
    fun `either device tombstone suppresses an equally old or older live record`() {
        val records = listOf(Record("localDelete", 10), Record("remoteDelete", 10), Record("keep", 11))
        val result = merge(
            local = records,
            localTombstones = mapOf("localDelete" to 10),
            remoteTombstones = listOf("remoteDelete" to 12, "keep" to 10),
        )
        assertEquals(listOf(Record("keep", 11)), result.records)
    }

    @Test
    fun `a recreated record newer than both tombstones survives`() {
        val recreated = Record("course", 20)
        val result = merge(
            local = listOf(Record("course", 5)), remote = listOf(recreated),
            localTombstones = mapOf("course" to 10), remoteTombstones = listOf("course" to 15),
        )
        assertEquals(listOf(recreated), result.records)
        assertEquals(mapOf("course" to 15L), result.tombstones)
    }

    @Test
    fun `tombstone union retains newest timestamps and remote-only deletions`() {
        val result = merge(
            localTombstones = mapOf("a" to 8, "b" to 6),
            remoteTombstones = listOf("a" to 3, "a" to 10, "b" to 4, "c" to 7),
        )
        assertEquals(mapOf("a" to 10L, "b" to 6L, "c" to 7L), result.tombstones)
        assertTrue(result.records.isEmpty())
    }

    @Test
    fun `older duplicate remote tombstones cannot resurrect a deletion`() {
        val result = merge(
            remote = listOf(Record("id", 9)), remoteTombstones = listOf("id" to 10, "id" to 1),
        )
        assertTrue(result.records.isEmpty())
    }

    @Test
    fun `historical nonpositive timestamps preserve existing merge and wire behavior`() {
        val result = merge(
            local = listOf(Record("id", -1)), remoteTombstones = listOf("id" to -2),
        )
        assertEquals(listOf(Record("id", -1)), result.records)
        assertEquals(mapOf("id" to 0L), result.tombstones)
    }
}
