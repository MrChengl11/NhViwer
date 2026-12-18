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
        val result = firstSuccessful(
            candidates = if (base.isNullOrBlank()) {
                directCandidates(raw)
            } else {
                proxyCandidates(raw, base)
            },
            attempt = { candidate ->
                val request = chain.request.newBuilder().data(candidate).build()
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

        /** 大图主机顺序：i* 正常时优先，t* 作为实测更稳的后备。 */
        private val BIG_HOSTS = listOf("i2", "i3", "i4", "i1", "t3", "t4", "t2", "t1")

        /**
         * 缩略图主机顺序：实测部分移动网络/代理会把 t1 解析到异常地址，t2..t4 优先，
         * t1 仍保留为最后后备；tt* 实测返回 403/530，不再使用。
         */
        private val THUMB_HOSTS = listOf("t2", "t3", "t4", "t1")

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
