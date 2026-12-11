package com.kxin.classtable.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncWriteBatchTest {
    private fun SyncWriteBatch.tombstones(
        remote: Map<String, Long>,
        local: Map<String, Long> = emptyMap(),
        live: Set<String> = emptySet(),
        gcBefore: Long = 100,
    ) = addTombstones(remote, local, live, { "courses/$it" }, { "deleted/$it" }, gcBefore)

    @Test
    fun `a tombstone and live deletion move together past the commit boundary`() {
        val batch = SyncWriteBatch()
        repeat(399) { batch.addUpdate("courses/$it", JSONObject()) }
        val purge = batch.tombstones(mapOf("removed" to 101), mapOf("removed" to 101))
        assertEquals(listOf(399, 2), batch.batches.map { it.size })
        val deletion = batch.batches.last()
        assertEquals("deleted/removed", deletion[0].getJSONObject("update").getString("name"))
        assertEquals("101", deletion[0].getJSONObject("update").getJSONObject("fields")
            .getJSONObject("updatedAt").getString("integerValue"))
        assertEquals("courses/removed", deletion[1].getString("delete"))
        assertTrue(purge.isEmpty())
    }

    @Test
    fun `large live collections are split at the canonical 400 write limit`() {
        val batch = SyncWriteBatch()
        repeat(801) { batch.addUpdate("courses/$it", JSONObject()) }
        assertEquals(listOf(400, 400, 1), batch.batches.map { it.size })
        val names = batch.batches.flatten().map { it.getJSONObject("update").getString("name") }
        assertEquals((0..800).map { "courses/$it" }, names)
    }

    @Test
    fun `expiration is strict and local purge is deferred to the caller`() {
        val batch = SyncWriteBatch()
        val purge = batch.tombstones(
            mapOf("expired" to 99, "boundary" to 100),
            mapOf("expired" to 99, "boundary" to 100),
        )
        assertEquals(listOf("expired"), purge)
        val writes = batch.batches.flatten()
        assertEquals("courses/expired", writes[0].getString("delete"))
        assertEquals("deleted/expired", writes[1].getString("delete"))
        assertEquals("deleted/boundary", writes[2].getJSONObject("update").getString("name"))
        assertEquals("courses/boundary", writes[3].getString("delete"))
    }

    @Test
    fun `remote-only and newer remote tombstones are never overwritten`() {
        val batch = SyncWriteBatch()
        val purge = batch.tombstones(mapOf("remoteOnly" to 110, "newer" to 120), mapOf("newer" to 105))
        assertEquals(2, batch.batches.flatten().size)
        assertTrue(batch.batches.flatten().all { it.has("delete") })
        assertTrue(purge.isEmpty())
    }

    @Test
    fun `a recreated live record is not deleted while expired tombstones are reclaimed`() {
        val batch = SyncWriteBatch()
        val purge = batch.tombstones(
            mapOf("expired" to 99, "recent" to 101),
            mapOf("expired" to 99, "recent" to 101), setOf("expired", "recent"),
        )
        val writes = batch.batches.flatten()
        assertEquals(listOf("expired"), purge)
        assertEquals("deleted/expired", writes[0].getString("delete"))
        assertEquals("deleted/recent", writes[1].getJSONObject("update").getString("name"))
        assertFalse(writes.any { it.optString("delete").startsWith("courses/") })
    }

    @Test
    fun `two expired deletion writes stay atomic in a full batch`() {
        val batch = SyncWriteBatch(maxWrites = 2)
        batch.addUpdate("courses/live", JSONObject())
        batch.tombstones(mapOf("old" to 1))
        assertEquals(listOf(1, 2), batch.batches.map { it.size })
    }

    @Test
    fun `an empty plan has no commits and a published snapshot does not grow`() {
        val batch = SyncWriteBatch()
        assertTrue(batch.batches.isEmpty())
        batch.addUpdate("courses/first", JSONObject())
        val snapshot = batch.batches
        batch.addUpdate("courses/second", JSONObject())
        assertEquals(1, snapshot.single().size)
        assertEquals(2, batch.batches.single().size)
    }
}
