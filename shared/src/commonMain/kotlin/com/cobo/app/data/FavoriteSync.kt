package com.cobo.app.data

import com.cobo.app.platform.ioDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal suspend fun syncFavoritePages(
    store: Store,
    current: MutableMap<String, Boolean>,
    main: CoroutineDispatcher,
    loader: suspend (String?) -> FeedPage,
    onComplete: () -> Unit,
): Int {
    val sync = store.beginFavoriteSync()
    try {
        var cursor: String? = null
        val seenCursors = HashSet<String>()
        val newest = linkedMapOf<String, Status>()
        while (newest.size < MaxBackupFavoritesLimit) {
            currentCoroutineContext().ensureActive()
            val page = loader(cursor)
            for (item in page.items) {
                if (item.id.isNotBlank()) newest.getOrPut(item.id) { item }
                if (newest.size == MaxBackupFavoritesLimit) break
            }
            cursor = page.sinceId?.takeIf { it.isNotBlank() && seenCursors.add(it) } ?: break
        }
        if (newest.isEmpty()) return 0
        val items = newest.values.toList().asReversed()
        return withContext(main) {
            val added = store.prepareFavoritePage(sync, items, current.keys)
            withContext(NonCancellable) {
                val index = withContext(ioDispatcher) { store.addFavoritePage(sync, items) }
                store.publishFavorites(sync, index, current)
                onComplete()
            }
            added
        }
    } finally {
        store.endFavoriteSync(sync)
    }
}
