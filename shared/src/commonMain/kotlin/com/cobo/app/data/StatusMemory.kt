package com.cobo.app.data

import com.cobo.app.platform.DataLock
import com.cobo.app.platform.withLock

object StatusMemory {
    private val lock = DataLock()
    private const val Limit = 80
    private val byId = HashMap<String, Status>(Limit * 2)
    private val order = ArrayDeque<String>(Limit)
    private val byMid = HashMap<String, Status>(Limit * 2)

    fun remember(status: Status) = lock.withLock {
        if (status.id.isBlank()) return
        val existing = byId[status.id]
        val toStore = if (existing != null && existing.editCount == status.editCount) {
            mergeDetailStatusWithSeeded(status, existing) ?: status
        } else {
            status
        }
        if (existing != null) {
            order.remove(status.id)
            removeAlias(existing)
        } else if (order.size == Limit) {
            byId.remove(order.removeFirst())?.let { removeAlias(it) }
        }
        order.addLast(status.id)
        byId[status.id] = toStore
        if (toStore.mid.isNotBlank()) byMid[toStore.mid] = toStore
    }

    private fun removeAlias(status: Status) {
        if (byMid[status.mid] === status) byMid.remove(status.mid)
    }

    fun find(idOrMid: String): Status? = lock.withLock {
        if (idOrMid.isBlank()) return null
        byId[idOrMid] ?: byMid[idOrMid]
    }
}
