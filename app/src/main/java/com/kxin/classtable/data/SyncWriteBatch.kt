package com.kxin.classtable.data

import org.json.JSONObject

/**
 * Firestore commit plan. Writes for one tombstone stay in one batch; callers only purge
 * the returned local IDs after every batch has reached the server successfully.
 */
internal class SyncWriteBatch(private val maxWrites: Int = 400) {
    private val completed = ArrayList<List<JSONObject>>()
    private var current = ArrayList<JSONObject>()

    init {
        require(maxWrites in 2..500) { "A batch must fit a deletion pair and respect Firestore's 500 write limit" }
    }

    val batches: List<List<JSONObject>>
        get() = completed.toList() + if (current.isEmpty()) emptyList() else listOf(current.toList())

    fun addUpdate(name: String, fields: JSONObject) = addGroup(listOf(updateWrite(name, fields)))

    fun addTombstones(
        tombstones: Map<String, Long>,
        localTombstones: Map<String, Long>,
        liveIds: Set<String>,
        liveName: (String) -> String,
        tombstoneName: (String) -> String,
        gcBefore: Long,
    ): List<String> {
        val purgeLocal = ArrayList<String>()
        tombstones.forEach { (id, timestamp) ->
            val live = id in liveIds
            val local = id in localTombstones
            val writes = ArrayList<JSONObject>()
            if (timestamp < gcBefore) {
                if (!live) writes.add(deleteWrite(liveName(id)))
                writes.add(deleteWrite(tombstoneName(id)))
                if (local) purgeLocal.add(id)
            } else {
                // Never replace a newer remote tombstone with an older local copy.
                if (local && (localTombstones[id] ?: 0L) >= timestamp) {
                    val fields = JSONObject().put(
                        "updatedAt", JSONObject().put("integerValue", timestamp.toString()),
                    )
                    writes.add(updateWrite(tombstoneName(id), fields))
                }
                if (!live) writes.add(deleteWrite(liveName(id)))
            }
            addGroup(writes)
        }
        return purgeLocal
    }

    private fun addGroup(writes: List<JSONObject>) {
        if (writes.isEmpty()) return
        require(writes.size <= maxWrites) { "An atomic write group exceeds the commit limit" }
        if (current.size + writes.size > maxWrites) {
            completed.add(current.toList())
            current = ArrayList()
        }
        current.addAll(writes)
    }

    companion object {
        fun updateWrite(name: String, fields: JSONObject): JSONObject =
            JSONObject().put("update", JSONObject().put("name", name).put("fields", fields))

        private fun deleteWrite(name: String): JSONObject = JSONObject().put("delete", name)
    }
}
