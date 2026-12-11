package com.drdisagree.teledrive.presentation.platform

import com.drdisagree.teledrive.core.files.StandardBackupFolder
import com.drdisagree.teledrive.presentation.platform.system.StandardFolderPaths

class AndroidStandardFolderPaths : StandardFolderPaths {

    override val camera: String
        get() = StandardBackupFolder.CAMERA.path

    override val pictures: String
        get() = StandardBackupFolder.PICTURES.path

    override val movies: String
        get() = StandardBackupFolder.MOVIES.path
}
