package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.domain.model.FileCategory

enum class MyDataFilter(
    val label: String,
    val categories: List<FileCategory>
) {
    ALL("All", emptyList()),
    FOLDERS("Folders", emptyList()),
    PHOTOS("Photos", listOf(FileCategory.IMAGE)),
    VIDEOS("Videos", listOf(FileCategory.VIDEO)),
    MEDIA("Photos & Videos", listOf(FileCategory.IMAGE, FileCategory.VIDEO)),
    DOCUMENTS("Documents", listOf(FileCategory.DOCUMENT)),
    AUDIO("Audio", listOf(FileCategory.AUDIO)),
    ARCHIVES("Archives", listOf(FileCategory.ARCHIVE));

    val isCategoryScoped: Boolean
        get() = categories.isNotEmpty()

    companion object {
        val primaryTabs: List<MyDataFilter> = listOf(
            ALL,
            FOLDERS,
            PHOTOS,
            VIDEOS,
            DOCUMENTS,
            AUDIO,
            ARCHIVES
        )

        val homeTabs: List<MyDataFilter> = listOf(
            ALL,
            PHOTOS,
            VIDEOS,
            DOCUMENTS,
            AUDIO,
            ARCHIVES
        )

        fun fromRouteValue(value: String?): MyDataFilter =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ALL
    }
}
