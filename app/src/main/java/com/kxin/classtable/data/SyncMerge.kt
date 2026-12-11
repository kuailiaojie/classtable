package com.kxin.classtable.data

/** Pure local-first reconciliation shared by course and agenda sync. */
internal object SyncMerge {
    data class Snapshot<T>(val records: List<T>, val tombstones: Map<String, Long>)

    fun <T> reconcile(
        local: List<T>,
        remote: List<T>,
        localTombstones: Map<String, Long>,
        remoteTombstones: List<Pair<String, Long>>,
        id: (T) -> String,
        updatedAt: (T) -> Long,
    ): Snapshot<T> {
        val records = HashMap<String, T>()
        local.forEach { records[id(it)] = it }
        remote.forEach { candidate ->
            val current = records[id(candidate)]
            // Equal timestamps keep the local record, including locally pinned fields.
            if (current == null || updatedAt(candidate) > updatedAt(current)) {
                records[id(candidate)] = candidate
            }
        }

        val remoteDeletions = HashMap<String, Long>()
        remoteTombstones.forEach { (key, timestamp) ->
            val previous = remoteDeletions[key]
            if (previous == null || timestamp > previous) remoteDeletions[key] = timestamp
        }
        val surviving = records.values.filterNot { record ->
            val key = id(record)
            val timestamp = updatedAt(record)
            localTombstones[key]?.let { it >= timestamp } == true ||
                remoteDeletions[key]?.let { it >= timestamp } == true
        }

        // Preserve the existing wire policy even for historical nonpositive timestamps.
        val tombstones = HashMap(localTombstones)
        remoteTombstones.forEach { (key, timestamp) ->
            tombstones[key] = maxOf(tombstones[key] ?: 0L, timestamp)
        }
        return Snapshot(surviving, tombstones)
    }
}
