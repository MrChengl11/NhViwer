package com.mangaviewer.app.ui.components.browse

/**
 * 父层回传的旧文本可能落后于输入框当前文本；命中已发送历史时只视为回声，
 * 避免快速输入被上一帧的 value 覆盖。真正的外部变更（清空、快捷筛选词）才回写输入框。
 */
internal fun shouldApplyExternalSearchText(
    current: String,
    incoming: String,
    sentTexts: Collection<String>,
): Boolean = current != incoming && incoming !in sentTexts
