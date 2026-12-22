package com.mangaviewer.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaRootTabRefreshTest {

    @Test
    fun `home tab refreshes only when home is already current route`() {
        assertTrue(isHomeTabRefresh("home", "home"))
        assertFalse(isHomeTabRefresh("favorites", "home"))
        assertFalse(isHomeTabRefresh("settings", "home"))
        assertFalse(isHomeTabRefresh("home", "favorites"))
        assertFalse(isHomeTabRefresh(null, "home"))
    }
}
