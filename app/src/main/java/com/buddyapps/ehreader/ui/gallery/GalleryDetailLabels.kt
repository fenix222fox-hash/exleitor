package com.buddyapps.ehreader.ui.gallery

import com.buddyapps.ehreader.domain.model.DownloadStatus

fun galleryReadUsesContinue(lastReadPage: Int): Boolean = lastReadPage > 1

fun downloadProgressPercent(downloadedPages: Int, pageCount: Int): Int {
    if (pageCount <= 0) return 0
    return ((downloadedPages.coerceAtLeast(0) * 100) / pageCount).coerceIn(0, 100)
}

fun downloadButtonKind(status: DownloadStatus?): DownloadButtonKind = when (status) {
    DownloadStatus.QUEUED -> DownloadButtonKind.QUEUED
    DownloadStatus.DOWNLOADING -> DownloadButtonKind.DOWNLOADING
    DownloadStatus.PAUSED -> DownloadButtonKind.PAUSED
    DownloadStatus.COMPLETED -> DownloadButtonKind.COMPLETED
    DownloadStatus.FAILED -> DownloadButtonKind.FAILED
    DownloadStatus.CANCELLED, DownloadStatus.UNKNOWN, null -> DownloadButtonKind.IDLE
}

enum class DownloadButtonKind { IDLE, QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }
