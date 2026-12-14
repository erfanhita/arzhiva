package com.drdisagree.teledrive.data.sync

import com.drdisagree.teledrive.core.files.FileNameUtils
import com.drdisagree.teledrive.data.local.dao.FileDao

internal suspend fun FileDao.freeNameIn(
    folderId: String?,
    desired: String,
    excludeId: String? = null,
    chatId: Long? = null
): String {
    val taken = when {
        chatId != null && excludeId == null -> namesInFolderScoped(folderId, chatId)
        chatId != null -> namesInFolderExcludingScoped(folderId, excludeId!!, chatId)
        excludeId == null -> namesInFolder(folderId)
        else -> namesInFolderExcluding(folderId, excludeId)
    }
    return FileNameUtils.uniqueName(desired) { candidate ->
        taken.any { it.equals(candidate, ignoreCase = true) }
    }
}
