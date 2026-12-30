package com.buddyapps.ehreader.ui.gallery

import com.buddyapps.ehreader.domain.model.GalleryTag

fun tagSearchTerm(tag: GalleryTag): String {
    val value = tag.name.replace("\"", "").trim()
    val quoted = "\"$value$\""
    return if (tag.namespace.isBlank() || tag.namespace == "misc") quoted else "${tag.namespace}:$quoted"
}

fun combinedTagSearchQuery(tags: List<GalleryTag>): String =
    tags.joinToString(" ") { tagSearchTerm(it) }
