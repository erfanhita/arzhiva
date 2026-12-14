package com.drdisagree.teledrive.core.files

/** References are platform URIs on Android and plain file paths on desktop. */
interface FileImporter {

    fun import(reference: String): ImportedFile?

    /** Non-destructive metadata lookup (display name, byte size) used for upload confirmation without copying. */
    fun inspect(reference: String): Pair<String, Long>? = null

    /** A folder yields one entry per file inside it; anything else yields the reference itself. */
    fun expand(reference: String): List<ImportSource>

    fun discard(imported: ImportedFile)

    fun isStaged(path: String): Boolean

    fun sweepOrphans(referencedPaths: Set<String>)
}
