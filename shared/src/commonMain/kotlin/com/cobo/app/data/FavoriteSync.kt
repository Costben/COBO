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
        var added = 0
        var changed = false
        while (true) {
            currentCoroutineContext().ensureActive()
            val page = loader(cursor)
            if (page.items.isNotEmpty()) {
                withContext(main) {
                    added += store.prepareFavoritePage(sync, page.items, current.keys)
                    // 与原来的同步主线程循环一样，已开始的页完整提交，取消在页间生效。
                    withContext(NonCancellable) {
                        val index = withContext(ioDispatcher) { store.addFavoritePage(sync, page.items) }
                        store.publishFavorites(sync, index, current)
                    }
                }
                changed = true
            }
            cursor = page.sinceId?.takeIf { it.isNotBlank() && seenCursors.add(it) } ?: break
        }
        if (changed) withContext(main) { onComplete() }
        return added
    } finally {
        store.endFavoriteSync(sync)
    }
}
