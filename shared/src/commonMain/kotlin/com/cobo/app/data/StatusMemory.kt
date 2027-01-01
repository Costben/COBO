package com.cobo.app.data

import com.cobo.app.platform.DataLock
import com.cobo.app.platform.withLock

object StatusMemory {
    private val lock = DataLock()
    private const val Limit = 80
    private val byId = LinkedHashMap<String, Status>()
    private val idByMid = HashMap<String, String>()

    fun remember(status: Status) = lock.withLock {
        if (status.id.isBlank()) return
        val existing = byId[status.id]
        val toStore = if (existing != null && existing.editCount == status.editCount) {
            mergeDetailStatusWithSeeded(status, existing) ?: status
        } else {
            status
        }
        remove(status.id)
        byId[status.id] = toStore
        if (toStore.mid.isNotBlank()) idByMid[toStore.mid] = toStore.id
        while (byId.size > Limit) {
            val eldest = byId.keys.firstOrNull() ?: break
            remove(eldest)
        }
    }

    private fun remove(id: String) {
        val mid = byId.remove(id)?.mid ?: return
        if (idByMid[mid] == id) idByMid.remove(mid)
    }

    fun find(idOrMid: String): Status? = lock.withLock {
        if (idOrMid.isBlank()) return null
        byId[idOrMid]?.let { return it }
        val id = idByMid[idOrMid] ?: return null
        return byId[id]
    }
}
