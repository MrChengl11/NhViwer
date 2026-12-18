package com.mangaviewer.app.ui

import com.mangaviewer.app.data.model.GalleryUi
import java.util.Collections

/**
 * 跨页共享的轻量封面预览缓存。卡片点击前写入，详情首帧即可使用同一 Coil 模型，
 * 让 sharedBounds 不必等待详情接口响应。
 */
object GalleryPreviewCache {
    private const val MAX_ENTRIES = 12
    private val entries: MutableMap<Long, GalleryUi> = Collections.synchronizedMap(
        object : LinkedHashMap<Long, GalleryUi>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, GalleryUi>?): Boolean {
                return size > MAX_ENTRIES
            }
        },
    )

    fun put(item: GalleryUi) {
        entries[item.id] = item
    }

    fun get(id: Long): GalleryUi? = entries[id]
}
