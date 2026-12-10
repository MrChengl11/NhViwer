package com.mangaviewer.app.data.repo
import com.mangaviewer.app.i18n.AppLocale


import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.db.DEFAULT_FOLDER
import com.mangaviewer.app.data.db.FavoriteEntity
import com.mangaviewer.app.data.model.artistsJson
import com.mangaviewer.app.data.model.categoriesJson
import com.mangaviewer.app.data.model.toUi
import com.mangaviewer.app.data.remote.ApiException
import com.mangaviewer.app.data.remote.AuthState
import com.mangaviewer.app.data.remote.NhentaiApi
import com.mangaviewer.app.data.remote.dto.UserMeDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 账号与云端收藏同步（只支持 API Key 登录）。
 *
 * 为什么只有这一条：访问令牌需要网页登录，而网页登录在本机网络下走不通
 * （DNS 污染 + Cloudflare Turnstile 与域名绑定）；账号密码登录被服务端强制
 * Turnstile 人机验证。API Key 是官方给第三方客户端准备的长期凭证，实测可用。
 */
class AccountRepository(private val container: AppContainer) {

    val auth: StateFlow<AuthState> = container.authStore.state

    private val _sync = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _sync.asStateFlow()
    @Volatile
    private var enrichJob: Job? = null

    private suspend fun api(): NhentaiApi = container.api(container.settings.current().effectiveBase)

    /** 校验一枚还没保存的 API Key，成功后写入登录态。 */
    suspend fun loginWithApiKey(key: String): UserMeDto {
        val trimmed = key.trim()
        require(trimmed.isNotEmpty()) { AppLocale.strings().messages.apiKeyEmpty }
        val me = try {
            api().meWithApiKey(trimmed)
        } catch (e: ApiException.Unauthorized) {
            throw ApiException.CredentialInvalid()
        }
        container.authStore.saveApiKey(
            apiKey = trimmed,
            username = me.username.ifBlank { null },
            userId = me.id,
            avatarUrl = me.avatarUrl.ifBlank { null },
        )
        return me
    }

    /** 拉取当前账号资料；未登录或凭证失效返回 null。 */
    suspend fun currentUser(): UserMeDto? {
        if (!container.authStore.state.value.isLoggedIn) return null
        return runCatching { api().me() }.getOrElse { e ->
            if (e is ApiException.Unauthorized) null else throw e
        }
    }

    fun logout() {
        enrichJob?.cancel()
        enrichJob = null
        container.authStore.logout()
        _sync.value = SyncState.Idle
    }

    /**
     * 收藏状态变化时把操作推给服务端（登录后才有效）。
     *
     * 成功判定只看「写入请求本身是否抛异常」，不再比较响应里的 favorite 字段：
     * 服务端不同版本/不同路径的响应体并不总是回显最新状态（也可能是空体），
     * 旧实现用 result.favorite == favorite 判定，会把实际成功的操作误报成「云端同步失败」。
     * 写入报错时先退避重试一次，仍失败再查询一次真实状态，只有确认未生效才返回 false。
     */
    suspend fun pushFavorite(galleryId: Long, favorite: Boolean): Boolean {
        if (!container.authStore.state.value.isLoggedIn) return false
        val first = runCatching { api().setFavorite(galleryId, favorite) }.getOrNull()
        if (first != null) {
            if (favorite) first.resolvedCount?.let { container.favoriteDao.updateNumFavoritesIfPositive(galleryId, it) }
            return true
        }
        delay(500)
        val retry = runCatching { api().setFavorite(galleryId, favorite) }.getOrNull()
        if (retry != null) {
            if (favorite) retry.resolvedCount?.let { container.favoriteDao.updateNumFavoritesIfPositive(galleryId, it) }
            return true
        }
        val check = runCatching { api().checkFavorite(galleryId) }.getOrNull() ?: return false
        if (check.isFavorited != favorite) return false
        if (favorite) check.resolvedCount?.let { container.favoriteDao.updateNumFavoritesIfPositive(galleryId, it) }
        return true
    }

    /**
     * 双向同步收藏：
     * 1. 拉取远端全部分页 → 写入本地（已有条目保留原文件夹与加入时间）；
     * 2. 本地有、远端没有的 → 逐条推送到远端（受限流影响，失败计数返回）。
     */
    suspend fun syncFavorites(): SyncReport {
        if (!container.authStore.state.value.isLoggedIn) throw ApiException.Unauthorized
        _sync.value = SyncState.Running(0)
        val jp = container.settings.current().preferJapaneseTitle
        val remoteIds = LinkedHashSet<Long>()
        val remote = ArrayList<com.mangaviewer.app.data.model.GalleryUi>()
        var page = 1
        var pages = 1
        while (page <= pages) {
            val dto = api().favorites(page)
            remote += dto.result.map { it.toUi(jp) }
            pages = (dto.num_pages ?: 1).coerceAtLeast(1)
            if (page >= MAX_SYNC_PAGES) break
            page++
        }
        remote.forEach { remoteIds += it.id }

        var pulled = 0
        for (ui in remote) {
            // 不存在才插入；已存在的行只刷新展示字段 —— 文件夹、加入时间、作者 / 分类都不动。
            // 这样详情页并发补全的元数据不会被同步的旧快照整行覆盖。
            container.favoriteDao.insertIfAbsent(
                FavoriteEntity(
                    galleryId = ui.id,
                    title = ui.title,
                    prettyTitle = ui.subtitle,
                    thumbPath = ui.thumbPath,
                    numPages = ui.numPages,
                    numFavorites = ui.numFavorites,
                    folder = DEFAULT_FOLDER,
                    addedAt = System.currentTimeMillis(),
                    artistsJson = ui.artistsJson(),
                    categoriesJson = ui.categoriesJson(),
                ),
            )
            container.favoriteDao.updateDisplay(
                id = ui.id,
                title = ui.title,
                prettyTitle = ui.subtitle,
                thumbPath = ui.thumbPath,
                numPages = ui.numPages,
                numFavorites = ui.numFavorites,
            )
            ui.artistsJson()?.let { container.favoriteDao.fillArtistsIfMissing(ui.id, it) }
            ui.categoriesJson()?.let { container.favoriteDao.fillCategoriesIfMissing(ui.id, it) }
            pulled++
            _sync.value = SyncState.Running(pulled)
        }

        var pushed = 0
        var failed = 0
        val localOnly = container.favoriteDao.all().filter { it.galleryId !in remoteIds }
        for (entity in localOnly) {
            val resp = runCatching { api().setFavorite(entity.galleryId, true) }.getOrNull()
            if (resp != null) {
                pushed++
                resp.resolvedCount?.let { container.favoriteDao.updateNumFavoritesIfPositive(entity.galleryId, it) }
            } else {
                failed++
            }
        }

        // /api/v2/favorites 返回的 num_favorites 常为 0；上面 updateDisplay 已保留原有正数，
        // 对于仍为 0 的条目（新拉取或曾被旧版覆写），按展示倒序补全真实详情计数与标签。
        val missingIds = container.favoriteDao.all()
            .filter { it.numFavorites <= 0L }
            .sortedByDescending { it.addedAt }
            .map { it.galleryId }
        enrichFavoritesBatch(missingIds.take(INLINE_ENRICH_LIMIT), lowPriority = false)
        val remaining = missingIds.drop(INLINE_ENRICH_LIMIT)
        enrichJob?.cancel()
        if (remaining.isNotEmpty()) {
            enrichJob = container.appScope.launch {
                enrichFavoritesBatch(remaining, lowPriority = true)
            }
        }

        val report = SyncReport(pulled = pulled, pushed = pushed, failedPush = failed, pages = pages)
        _sync.value = SyncState.Last(report, System.currentTimeMillis())
        return report
    }

    private suspend fun enrichFavoritesBatch(ids: List<Long>, lowPriority: Boolean) {
        val jp = container.settings.current().preferJapaneseTitle
        for (id in ids) {
            if (!container.authStore.state.value.isLoggedIn) break
            val current = container.favoriteDao.find(id) ?: continue
            if (current.numFavorites > 0L) continue
            try {
                val dto = api().detail(id, lowPriority = lowPriority)
                val ui = dto.toUi(jp)
                container.favoriteDao.updateDisplay(
                    id = ui.id,
                    title = ui.title,
                    prettyTitle = ui.subtitle,
                    thumbPath = ui.thumbPath,
                    numPages = ui.numPages,
                    numFavorites = ui.numFavorites,
                )
                ui.artistsJson()?.let { container.favoriteDao.fillArtistsIfMissing(ui.id, it) }
                ui.categoriesJson()?.let { container.favoriteDao.fillCategoriesIfMissing(ui.id, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException.Unauthorized) {
                break
            } catch (e: ApiException.Network) {
                break
            } catch (e: ApiException.RateLimited) {
                break
            } catch (_: Exception) {
                // 单条 404 / 解析失败跳过，不中断其余收藏补全。
            }
        }
    }

    companion object {
        /** 服务端收藏分页上限保护，避免异常响应导致死循环。 */
        private const val MAX_SYNC_PAGES = 40
        /** 同步完成前先即时补全顶部 N 条缺失收藏量的条目，其余转后台慢速补全。 */
        private const val INLINE_ENRICH_LIMIT = 5
    }
}

data class SyncReport(
    val pulled: Int,
    val pushed: Int,
    val failedPush: Int,
    val pages: Int,
)

sealed interface SyncState {
    data object Idle : SyncState
    data class Running(val done: Int) : SyncState
    data class Last(val report: SyncReport, val at: Long) : SyncState
}
