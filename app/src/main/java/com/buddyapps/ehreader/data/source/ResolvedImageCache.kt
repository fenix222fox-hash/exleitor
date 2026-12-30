package com.buddyapps.ehreader.data.source

import com.buddyapps.ehreader.domain.model.GalleryPage

class ResolvedImageCache(private val maxEntries: Int = 256) {
    private val entries = object : LinkedHashMap<String, GalleryPage>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, GalleryPage>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(key: String): GalleryPage? = entries[key]

    @Synchronized
    fun put(key: String, page: GalleryPage) {
        entries[key] = page
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun size(): Int = entries.size
}
