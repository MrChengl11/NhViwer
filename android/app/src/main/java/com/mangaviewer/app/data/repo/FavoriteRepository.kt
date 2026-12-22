package com.mangaviewer.app.data.repo

import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.db.DEFAULT_FOLDER
import com.mangaviewer.app.data.db.FavoriteEntity
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.data.model.artistsJson
import com.mangaviewer.app.data.model.categoriesJson
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class FavoriteRepository(private val container: AppContainer) {

    /**
     * 全局共享的收藏快照。Eagerly 只订阅一次 Room（AppContainer.init 冷启动即会触碰 favorites），
     * 之后在内存里保存最近一次结果并由 Room 失效通知自动刷新。
     * 这样从任意 Tab 切回收藏页时，首帧就能同步拿到完整列表 / 文件夹计数 / 已收藏 id，
     * 不再每次重进都冷启动 Room 查询、先渲染空列表再异步回填触发整页二次重组。
     */
    private val allFlow: StateFlow<List<FavoriteEntity>> = container.favoriteDao.observeAll()
        .stateIn(container.appScope, SharingStarted.Eagerly, emptyList())

    private val folderCountsFlow: StateFlow<Map<String, Int>> = container.favoriteDao.observeFolderCounts()
        .map { rows -> rows.associate { it.folder to it.total } }
        .stateIn(container.appScope, SharingStarted.Eagerly, emptyMap())

    private val idsFlow: StateFlow<Set<Long>> = allFlow
        .map { list -> list.mapTo(HashSet(list.size)) { it.galleryId } }
        .stateIn(container.appScope, SharingStarted.Eagerly, emptySet())

    /** 热流：首帧可直接读取当前值；Room 数据变化时自动更新。 */
    fun observeAll(): StateFlow<List<FavoriteEntity>> = allFlow

    fun observeIds(): StateFlow<Set<Long>> = idsFlow

    fun observeFolderCounts(): StateFlow<Map<String, Int>> = folderCountsFlow

    suspend fun isFavorite(id: Long): Boolean = container.favoriteDao.find(id) != null

    /** 切换收藏，返回切换后的状态：true = 已收藏。 */
    suspend fun toggle(ui: GalleryUi, folder: String = DEFAULT_FOLDER): Boolean {
        if (container.favoriteDao.find(ui.id) != null) {
            container.favoriteDao.delete(ui.id)
            return false
        }
        container.favoriteDao.upsert(
            FavoriteEntity(
                galleryId = ui.id,
                title = ui.title,
                prettyTitle = ui.subtitle,
                thumbPath = ui.thumbPath,
                numPages = ui.numPages,
                numFavorites = ui.numFavorites,
                folder = folder,
                addedAt = System.currentTimeMillis(),
                artistsJson = ui.artistsJson(),
                categoriesJson = ui.categoriesJson(),
            ),
        )
        return true
    }

    /**
     * 详情页加载完成后顺手补全收藏的收藏量 / 页数 / 作者 / 分类（展示与筛选用）。
     * 每条都是列级条件 UPDATE：不读快照、不覆盖已有有效值，天然避开并发写。
     */
    suspend fun fillMetadata(ui: GalleryUi) {
        if (ui.numFavorites > 0L) container.favoriteDao.updateNumFavoritesIfPositive(ui.id, ui.numFavorites)
        if (ui.numPages > 0) container.favoriteDao.updateNumPagesIfPositive(ui.id, ui.numPages)
        ui.artistsJson()?.let { container.favoriteDao.fillArtistsIfMissing(ui.id, it) }
        ui.categoriesJson()?.let { container.favoriteDao.fillCategoriesIfMissing(ui.id, it) }
    }

    /** 冷启动时用下载记录里已有的元数据回填旧收藏（本地 SQL，不联网）。 */
    suspend fun backfillMetadataFromDownloads() {
        runCatching { container.favoriteDao.backfillArtistsFromDownloads() }
        runCatching { container.favoriteDao.backfillCategoriesFromDownloads() }
    }

    suspend fun remove(id: Long) = container.favoriteDao.delete(id)

    suspend fun moveToFolder(id: Long, folder: String) = container.favoriteDao.moveToFolder(id, folder)
}
