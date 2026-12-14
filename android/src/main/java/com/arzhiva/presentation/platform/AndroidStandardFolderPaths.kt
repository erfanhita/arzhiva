package com.arzhiva.presentation.platform

import com.arzhiva.core.files.StandardBackupFolder
import com.arzhiva.presentation.platform.system.StandardFolderPaths

class AndroidStandardFolderPaths : StandardFolderPaths {

    override val camera: String
        get() = StandardBackupFolder.CAMERA.path

    override val pictures: String
        get() = StandardBackupFolder.PICTURES.path

    override val movies: String
        get() = StandardBackupFolder.MOVIES.path
}
