package com.mangaviewer.app.ui.screens.reader

import com.mangaviewer.app.data.remote.dto.PageInfo

internal data class PageThumbnailSource(
    val path: String,
    val useThumbnailHosts: Boolean,
)

/**
 * 在线页优先使用 API 的 thumbnail 字段走 t* 主机；缺失 thumbnail 时改用整页 path 走 i* 主机。
 * 本地文件始终直接读取原始路径。
 */
internal fun pageThumbnailSource(
    pagePath: String,
    thumbnailPath: String?,
    local: Boolean,
): PageThumbnailSource {
    if (pagePath.isBlank()) return PageThumbnailSource("", false)
    if (local) return PageThumbnailSource(pagePath, false)
    val thumbnail = thumbnailPath?.trim().orEmpty()
    return if (thumbnail.isNotEmpty()) {
        PageThumbnailSource(thumbnail, true)
    } else {
        PageThumbnailSource(pagePath.trim(), false)
    }
}

/** 保留服务端每页专用缩略图路径；缺失或空白时由 PageThumbItem 回退到整页路径。 */
internal fun pageThumbnailPaths(pages: List<PageInfo>): List<String?> =
    pages.map { page -> page.thumbnail?.takeIf { it.isNotBlank() } }
