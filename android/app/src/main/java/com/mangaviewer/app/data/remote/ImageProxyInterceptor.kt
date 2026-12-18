package com.mangaviewer.app.data.remote

import coil3.Uri
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Coil 拦截器：把 nhentai 图床的图片地址改写成 [反代]/img?url=原始地址，并在候选主机
 * 间依次回退，避免首选图床偶发 5xx 时封面一直空白。
 *
 * [proxyBaseProvider] 返回 null 表示「直连模式」：设备自己能访问图床（例如挂了全局代理 / TUN），
 * 此时不做任何改写，让 Coil 直接请求原图床域名。
 */
class ImageProxyInterceptor(private val proxyBaseProvider: suspend () -> String?) : Interceptor {

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val raw = chain.request.data.toRemoteUrl()
        if (raw == null || !isNhentaiImage(raw)) return chain.proceed()

        val base = proxyBaseProvider()?.trimEnd('/')
        val cacheKey = diskCacheKey(chain.request.diskCacheKey, raw)
        val result = firstSuccessful(
            candidates = if (base.isNullOrBlank()) {
                directCandidates(raw)
            } else {
                proxyCandidates(raw, base)
            },
            attempt = { candidate ->
                val request = chain.request.newBuilder()
                    .data(candidate)
                    .apply { if (cacheKey != null) diskCacheKey(cacheKey) }
                    .build()
                chain.withRequest(request).proceed()
            },
            isSuccess = { it is SuccessResult },
        )
        return result ?: chain.proceed()
    }

    companion object {
        // 注意必须包含 i* 主机（阅读页大图走 i1..i4），否则这些地址不会被改写，
        // 会直连被 DNS 污染的域名而超时，表现为阅读器整屏黑。
        private val HOST_RE = Regex("^(i[0-9]{1,2}|tt?[0-9]{1,2})\\.nhentai\\.net$")

        fun isNhentaiImage(url: String): Boolean {
            val host = runCatching { normalizeRemoteUrl(url).toHttpUrl().host }.getOrNull() ?: return false
            return HOST_RE.matches(host) || host == "nhentai.net" || host == "www.nhentai.net"
        }

        /** 大图主机顺序：手机实测 i2/i3 常超时，i4 稳定；其余主机保留兜底。 */
        private val BIG_HOSTS = listOf("i4", "i1", "i3", "i2", "t4", "t3", "t2", "t1")

        /**
         * 缩略图主机顺序：手机实测 t2 会持续 10 秒超时，t4/t3 通常几十毫秒返回，
         * 因此把 t4、t3 放前面，t1/t2 保留为后备；tt* 实测返回 403/530，不再使用。
         */
        private val THUMB_HOSTS = listOf("t4", "t3", "t2", "t1")

        /**
         * 图片站候选地址（按成功率排序，调用方按序 failover）。
         *
         * 支持相对路径和完整 URL；完整 URL 不会再次拼接主机。已有首选主机时会优先保留它。
         */
        fun candidates(path: String, thumb: Boolean): List<String> {
            val value = path.trim()
            val hosts = if (thumb) THUMB_HOSTS else BIG_HOSTS
            if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("//")) {
                val normalized = normalizeRemoteUrl(value)
                if (isNhentaiImage(normalized)) {
                    return remoteCandidates(normalized, hosts)
                }
                return listOf(normalized)
            }
            val clean = value.trim('/')
            if (clean.isBlank()) return emptyList()
            return hosts.map { "https://$it.nhentai.net/$clean" }
        }

        /** 反代模式下的完整候选列表：每个远程图床地址分别改写成 /img?url=。 */
        internal fun proxyCandidates(raw: String, base: String): List<String> =
            remoteCandidates(normalizeRemoteUrl(raw)).map { proxyUrl(base, it) }

        /**
         * 直连模式只对缩略图/t* 主机自动回退；阅读页 i* 继续由 ReaderScreen 的
         * hostIndex 逐次重试，避免全断网时两层回退叠加出过长超时链。
         */
        internal fun directCandidates(raw: String): List<String> {
            val normalized = normalizeRemoteUrl(raw)
            val host = runCatching { normalized.toHttpUrl().host }.getOrNull()
            return if (host?.startsWith("i") == true) {
                listOf(normalized)
            } else {
                remoteCandidates(normalized)
            }
        }

        internal fun proxyUrl(base: String, raw: String): String =
            base.trimEnd('/') + "/img?url=" + java.net.URLEncoder.encode(raw, "UTF-8")

        /**
         * 同一图片在 t*、i* 主机上内容一致，因此磁盘缓存键只取规范 path，不包含主机。
         * 这样首选主机超时后由其他主机下载成功的图片，下次可直接命中磁盘缓存。
         */
        internal fun stableCacheKey(raw: String): String? {
            val url = runCatching { normalizeRemoteUrl(raw).toHttpUrl() }.getOrNull() ?: return null
            if (!HOST_RE.matches(url.host.lowercase()) && url.host != "nhentai.net" && url.host != "www.nhentai.net") {
                return null
            }
            val path = url.encodedPath.trimStart('/')
            if (path.isEmpty()) return null
            val query = url.encodedQuery?.takeIf { it.isNotEmpty() }?.let { "?$it" }.orEmpty()
            return "nhentai-image:$path$query"
        }

        /** 调用方显式设置的 cache key（如阅读器刷新 token）始终优先。 */
        internal fun diskCacheKey(requestKey: String?, raw: String): String? =
            requestKey?.takeIf { it.isNotBlank() } ?: stableCacheKey(raw)

        internal suspend fun <T, R> firstSuccessful(
            candidates: List<T>,
            attempt: suspend (T) -> R,
            isSuccess: (R) -> Boolean,
        ): R? {
            var lastResult: R? = null
            for (candidate in candidates) {
                val result = attempt(candidate)
                lastResult = result
                if (isSuccess(result)) return result
            }
            return lastResult
        }

        private fun Any?.toRemoteUrl(): String? = when (this) {
            is String -> this
            is HttpUrl -> toString()
            is Uri -> toString()
            is android.net.Uri -> toString()
            else -> null
        }

        private fun normalizeRemoteUrl(raw: String): String {
            val value = raw.trim()
            return if (value.startsWith("//")) "https:$value" else value
        }

        private fun remoteCandidates(
            raw: String,
            preferredHosts: List<String>? = null,
        ): List<String> {
            val normalized = normalizeRemoteUrl(raw)
            val url = runCatching { normalized.toHttpUrl() }.getOrNull() ?: return listOf(normalized)
            val host = url.host.lowercase()
            if (host == "nhentai.net" || host == "www.nhentai.net") return listOf(url.toString())

            val family = preferredHosts ?: when {
                host.startsWith("t") -> THUMB_HOSTS
                else -> BIG_HOSTS
            }
            val fullHosts = family.map { "$it.nhentai.net" }
            val hosts = if (host in fullHosts) {
                listOf(host) + fullHosts.filterNot { it == host }
            } else {
                fullHosts
            }
            return hosts.map { url.newBuilder().host(it).build().toString() }.distinct()
        }
    }
}
