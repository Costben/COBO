package com.cobo.app.data

object StatusMemory {
    private const val Limit = 80
    private val byId = LinkedHashMap<String, Status>()
    private val idByMid = HashMap<String, String>()

    fun remember(status: Status) {
        if (status.id.isBlank()) return
        val existing = byId[status.id]
        val toStore = if (existing != null && existing.editCount == status.editCount) {
            mergeDetailStatusWithSeeded(status, existing) ?: status
        } else {
            status
        }
        byId.remove(status.id)
        byId[status.id] = toStore
        if (toStore.mid.isNotBlank()) idByMid[toStore.mid] = toStore.id
        while (byId.size > Limit) {
            val eldest = byId.keys.firstOrNull() ?: break
            byId.remove(eldest)
        }
    }

    fun find(idOrMid: String): Status? {
        if (idOrMid.isBlank()) return null
        byId[idOrMid]?.let { return it }
        val id = idByMid[idOrMid] ?: return null
        return byId[id]
    }
}
