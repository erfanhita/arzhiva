package com.drdisagree.teledrive.core.files

import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node

data class ExtractedTableSheet(
    val name: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val truncated: Boolean = false
)

data class ExtractedTable(
    val sheets: List<ExtractedTableSheet>,
    val format: String
)

data class ExtractedRichDocument(
    val title: String?,
    val markdown: String,
    val metadata: List<Pair<String, String>> = emptyList()
)

/**
 * Zero-bloat extractors using standard JDK XML/ZIP + pure-Kotlin parsers so users can preview
 * Office docs (.docx, .xlsx, .pptx, .odt, .ods, .odp), e-books (.epub), spreadsheets (.csv, .tsv),
 * emails (.eml), contacts/events (.vcf, .ics), RTF, HTML, PSD/ICO embedded previews, and arbitrary UTF-8 text
 * cleanly on both Android and Desktop without adding 18 MB of heavy Office libraries.
 */
object RichDocumentExtractor {

    private const val MAX_TABLE_ROWS = 400
    private const val MAX_TABLE_COLS = 40
    private const val MAX_DOC_CHARS = 90_000
    private const val TEXT_SNIFF_BYTES = 4096

    fun looksLikePlainText(file: File): Boolean = runCatching {
        if (!file.isFile || file.length() == 0L) return false
        val len = file.length().coerceAtMost(TEXT_SNIFF_BYTES.toLong()).toInt()
        val buf = ByteArray(len)
        val read = file.inputStream().use { it.read(buf) }
        if (read <= 0) return false
        var printable = 0
        for (i in 0 until read) {
            val b = buf[i].toInt() and 0xFF
            if (b == 0) return false // NUL byte strongly indicates binary
            if (b in 0x20..0x7E || b == 0x09 || b == 0x0A || b == 0x0D || b >= 0x80) {
                printable++
            }
        }
        printable.toDouble() / read >= 0.88
    }.getOrDefault(false)

    fun extractTable(file: File, fileName: String = file.name): ExtractedTable? = runCatching {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        when (ext) {
            "csv" -> parseDelimited(file, ',', "CSV")
            "tsv" -> parseDelimited(file, '\t', "TSV")
            "xlsx" -> parseXlsx(file)
            "ods" -> parseOds(file)
            else -> null
        }
    }.getOrNull()

    fun extractRichDocument(file: File, fileName: String = file.name): ExtractedRichDocument? = runCatching {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        when (ext) {
            "docx" -> parseDocx(file)
            "pptx" -> parsePptx(file)
            "odt" -> parseOdt(file)
            "odp" -> parseOdp(file)
            "epub" -> parseEpub(file)
            "rtf" -> parseRtf(file)
            "eml" -> parseEml(file)
            "vcf" -> parseVcf(file)
            "ics" -> parseIcs(file)
            "html", "htm", "xhtml" -> parseHtml(file, fileName)
            else -> null
        }
    }.getOrNull()

    /**
     * Extracts an embedded PNG/JPEG preview from `.psd` (Adobe Image Resource JPEG thumbnail) or
     * `.ico`/`.cur` (embedded PNG icon frame) so Android & Desktop can preview these without heavy native codecs.
     */
    fun extractEmbeddedRasterImage(file: File, fileName: String = file.name): ByteArray? = runCatching {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        when (ext) {
            "ico", "cur" -> extractPngFromIco(file)
            "psd" -> extractThumbnailFromPsd(file)
            else -> null
        }
    }.getOrNull()

    private fun extractPngFromIco(file: File): ByteArray? {
        if (file.length() < 22L || file.length() > 16L * 1024 * 1024) return null
        val bytes = file.readBytes()
        if (bytes.size < 22) return null
        val reserved = u16Le(bytes, 0)
        val type = u16Le(bytes, 2)
        val count = u16Le(bytes, 4)
        if (reserved != 0 || (type != 1 && type != 2) || count <= 0) return null

        var bestPng: ByteArray? = null
        for (i in 0 until count.coerceAtMost(32)) {
            val entryOff = 6 + i * 16
            if (entryOff + 16 > bytes.size) break
            val imgSize = u32Le(bytes, entryOff + 8)
            val imgOff = u32Le(bytes, entryOff + 12)
            if (imgOff in 6L until bytes.size.toLong() &&
                imgSize > 8L &&
                imgOff + imgSize <= bytes.size.toLong()
            ) {
                val off = imgOff.toInt()
                val end = off + imgSize.toInt()
                // PNG magic: 89 50 4E 47
                if (bytes[off] == 0x89.toByte() &&
                    bytes[off + 1] == 0x50.toByte() &&
                    bytes[off + 2] == 0x4E.toByte() &&
                    bytes[off + 3] == 0x47.toByte()
                ) {
                    val slice = bytes.copyOfRange(off, end)
                    if (bestPng == null || slice.size > bestPng.size) bestPng = slice
                }
            }
        }
        return bestPng
    }

    private fun extractThumbnailFromPsd(file: File): ByteArray? {
        if (file.length() < 34L) return null
        RandomAccessFile(file, "r").use { raf ->
            val sig = ByteArray(4)
            raf.readFully(sig)
            if (!sig.contentEquals("8BPS".encodeToByteArray())) return null
            // Skip fixed header (26 bytes total)
            raf.seek(26L)
            val colorModeLen = raf.readInt().toLong() and 0xFFFFFFFFL
            raf.seek(raf.filePointer + colorModeLen)
            val resourcesLen = raf.readInt().toLong() and 0xFFFFFFFFL
            val resourcesEnd = (raf.filePointer + resourcesLen).coerceAtMost(raf.length())
            while (raf.filePointer + 12L < resourcesEnd) {
                val resSig = ByteArray(4)
                raf.readFully(resSig)
                if (!resSig.contentEquals("8BIM".encodeToByteArray())) break
                val resId = raf.readUnsignedShort()
                val nameLen = raf.readUnsignedByte()
                val paddedNameBytes = if ((nameLen + 1) % 2 == 0) nameLen else nameLen + 1
                raf.seek(raf.filePointer + paddedNameBytes)
                if (raf.filePointer + 4L > resourcesEnd) break
                val dataSize = raf.readInt()
                if (dataSize <= 0 || raf.filePointer + dataSize > resourcesEnd) break
                // Photoshop Resource 1036 (PS5+ RGB JPEG thumbnail) or 1033 (PS4 BGR JPEG thumbnail)
                if (resId == 1036 && dataSize > 28) {
                    val headerSkip = 28
                    val jpegLen = dataSize - headerSkip
                    if (jpegLen in 512..8_000_000) {
                        raf.seek(raf.filePointer + headerSkip)
                        val jpeg = ByteArray(jpegLen)
                        raf.readFully(jpeg)
                        if (jpeg[0] == 0xFF.toByte() && jpeg[1] == 0xD8.toByte()) return jpeg
                    }
                }
                val paddedSize = if (dataSize % 2 == 0) dataSize.toLong() else dataSize + 1L
                raf.seek(raf.filePointer + paddedSize)
            }
        }
        return null
    }

    private fun u16Le(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)

    private fun u32Le(b: ByteArray, o: Int): Long =
        (b[o].toLong() and 0xFFL) or
                ((b[o + 1].toLong() and 0xFFL) shl 8) or
                ((b[o + 2].toLong() and 0xFFL) shl 16) or
                ((b[o + 3].toLong() and 0xFFL) shl 24)

    private fun parseDelimited(file: File, delimiter: Char, format: String): ExtractedTable {
        val parsedRows = mutableListOf<List<String>>()
        var truncated = false
        val reader = file.bufferedReader(Charsets.UTF_8)
        reader.use { br ->
            val currentRow = mutableListOf<String>()
            val cell = StringBuilder()
            var inQuotes = false
            while (true) {
                val chInt = br.read()
                if (chInt == -1) {
                    if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
                        currentRow.add(cell.toString())
                        parsedRows.add(currentRow.take(MAX_TABLE_COLS))
                    }
                    break
                }
                val ch = chInt.toChar()
                when {
                    ch == '"' -> {
                        if (inQuotes) {
                            br.mark(1)
                            val next = br.read()
                            if (next == '"'.code) {
                                cell.append('"')
                            } else {
                                if (next != -1) br.reset()
                                inQuotes = false
                            }
                        } else if (cell.isEmpty()) {
                            inQuotes = true
                        } else {
                            cell.append(ch)
                        }
                    }
                    ch == delimiter && !inQuotes -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                    }
                    (ch == '\n' || ch == '\r') && !inQuotes -> {
                        if (ch == '\r') {
                            br.mark(1)
                            if (br.read() != '\n'.code) br.reset()
                        }
                        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
                            currentRow.add(cell.toString())
                            parsedRows.add(currentRow.take(MAX_TABLE_COLS))
                            currentRow.clear()
                            cell.clear()
                            if (parsedRows.size >= MAX_TABLE_ROWS + 1) {
                                truncated = true
                                break
                            }
                        }
                    }
                    else -> cell.append(ch)
                }
            }
        }
        val headers = parsedRows.firstOrNull().orEmpty()
        val body = if (parsedRows.size > 1) parsedRows.drop(1) else emptyList()
        return ExtractedTable(
            sheets = listOf(
                ExtractedTableSheet(
                    name = file.nameWithoutExtension.ifBlank { format },
                    headers = headers,
                    rows = body,
                    truncated = truncated
                )
            ),
            format = format
        )
    }

    private fun parseXlsx(file: File): ExtractedTable? = ZipFile(file).use { zip ->
        val sharedStrings = zip.getEntry("xl/sharedStrings.xml")?.let { entry ->
            zip.getInputStream(entry).use(::parseXlsxSharedStrings)
        }.orEmpty()

        val workbookEntry = zip.getEntry("xl/workbook.xml")
        val sheetTargets: List<Pair<String, String>> = if (workbookEntry != null) {
            val rels = zip.getEntry("xl/_rels/workbook.xml.rels")?.let {
                zip.getInputStream(it).use(::parseRelationships)
            }.orEmpty()
            zip.getInputStream(workbookEntry).use { stream ->
                val doc = parseXml(stream)
                val nodes = doc.getElementsByTagName("*")
                buildList {
                    for (i in 0 until nodes.length) {
                        val el = nodes.item(i) as? Element ?: continue
                        if (el.localNameOrTag == "sheet") {
                            val name = el.getAttribute("name").ifBlank { "Sheet ${size + 1}" }
                            val rId = el.getAttribute("r:id").ifBlank { el.getAttribute("id") }
                            val target = rels[rId]?.let { raw ->
                                val cleaned = raw.removePrefix("/")
                                if (cleaned.startsWith("xl/")) cleaned else "xl/$cleaned"
                            } ?: "xl/worksheets/sheet${size + 1}.xml"
                            add(name to target)
                        }
                    }
                }
            }
        } else {
            emptyList()
        }

        val resolvedTargets = sheetTargets.ifEmpty {
            zip.entries().asSequence()
                .map { it.name }
                .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sorted()
                .mapIndexed { idx, path -> "Sheet ${idx + 1}" to path }
                .toList()
        }

        val sheets = resolvedTargets.take(12).mapNotNull { (sheetName, entryName) ->
            val entry = zip.getEntry(entryName) ?: return@mapNotNull null
            zip.getInputStream(entry).use { parseXlsxSheet(sheetName, it, sharedStrings) }
        }
        if (sheets.isEmpty()) null else ExtractedTable(sheets = sheets, format = "XLSX")
    }

    private fun parseXlsxSharedStrings(stream: InputStream): List<String> {
        val doc = parseXml(stream)
        val nodes = doc.getElementsByTagName("*")
        val out = mutableListOf<String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == "si") {
                out += collectTextByTag(el, "t")
            }
        }
        return out
    }

    private fun parseXlsxSheet(
        sheetName: String,
        stream: InputStream,
        sharedStrings: List<String>
    ): ExtractedTableSheet {
        val doc = parseXml(stream)
        val nodes = doc.getElementsByTagName("*")
        val rawRows = mutableListOf<List<String>>()
        var truncated = false
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag != "row") continue
            val rowCells = mutableListOf<String>()
            val children = el.childNodes
            for (c in 0 until children.length) {
                val cellEl = children.item(c) as? Element ?: continue
                if (cellEl.localNameOrTag != "c") continue
                val colRef = cellEl.getAttribute("r")
                val colIndex = colIndexFromRef(colRef, rowCells.size)
                while (rowCells.size < colIndex && rowCells.size < MAX_TABLE_COLS) {
                    rowCells += ""
                }
                if (rowCells.size >= MAX_TABLE_COLS) continue
                val cellType = cellEl.getAttribute("t")
                val value = when (cellType) {
                    "s" -> {
                        val idx = findChildText(cellEl, "v")?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> collectTextByTag(cellEl, "t")
                    "b" -> if (findChildText(cellEl, "v")?.trim() == "1") "TRUE" else "FALSE"
                    else -> findChildText(cellEl, "v") ?: ""
                }
                rowCells += value
            }
            if (rowCells.any { it.isNotEmpty() }) {
                rawRows += rowCells
                if (rawRows.size >= MAX_TABLE_ROWS + 1) {
                    truncated = true
                    break
                }
            }
        }
        val colCount = rawRows.maxOfOrNull { it.size }?.coerceAtMost(MAX_TABLE_COLS) ?: 0
        val normalized = rawRows.map { row ->
            if (row.size >= colCount) row.take(colCount) else row + List(colCount - row.size) { "" }
        }
        val headers = normalized.firstOrNull().orEmpty()
        val body = if (normalized.size > 1) normalized.drop(1) else emptyList()
        return ExtractedTableSheet(sheetName, headers, body, truncated)
    }

    private fun parseOds(file: File): ExtractedTable? = ZipFile(file).use { zip ->
        val content = zip.getEntry("content.xml") ?: return null
        val doc = zip.getInputStream(content).use(::parseXml)
        val tables = doc.getElementsByTagName("*")
        val sheets = mutableListOf<ExtractedTableSheet>()
        for (i in 0 until tables.length) {
            val tableEl = tables.item(i) as? Element ?: continue
            if (tableEl.localNameOrTag != "table") continue
            val name = tableEl.getAttribute("table:name").ifBlank { "Sheet ${sheets.size + 1}" }
            val rows = mutableListOf<List<String>>()
            var truncated = false
            val rowNodes = tableEl.childNodes
            for (r in 0 until rowNodes.length) {
                val rowEl = rowNodes.item(r) as? Element ?: continue
                if (rowEl.localNameOrTag != "table-row") continue
                val cells = mutableListOf<String>()
                val cellNodes = rowEl.childNodes
                for (c in 0 until cellNodes.length) {
                    val cellEl = cellNodes.item(c) as? Element ?: continue
                    if (cellEl.localNameOrTag != "table-cell") continue
                    val repeat = cellEl.getAttribute("table:number-columns-repeated")
                        .toIntOrNull()?.coerceIn(1, 20) ?: 1
                    val text = cellEl.textContent.trim().replace(Regex("\\s+"), " ")
                    repeat(repeat) {
                        if (cells.size < MAX_TABLE_COLS) cells += text
                    }
                }
                while (cells.isNotEmpty() && cells.last().isEmpty()) {
                    cells.removeAt(cells.lastIndex)
                }
                if (cells.isNotEmpty()) {
                    rows += cells
                    if (rows.size >= MAX_TABLE_ROWS + 1) {
                        truncated = true
                        break
                    }
                }
            }
            if (rows.isNotEmpty()) {
                val colCount = rows.maxOf { it.size }
                val normalized = rows.map { row ->
                    if (row.size >= colCount) row else row + List(colCount - row.size) { "" }
                }
                sheets += ExtractedTableSheet(
                    name = name,
                    headers = normalized.first(),
                    rows = normalized.drop(1),
                    truncated = truncated
                )
            }
        }
        if (sheets.isEmpty()) null else ExtractedTable(sheets = sheets, format = "ODS")
    }

    private fun parseDocx(file: File): ExtractedRichDocument? = ZipFile(file).use { zip ->
        val entry = zip.getEntry("word/document.xml") ?: return null
        val doc = zip.getInputStream(entry).use(::parseXml)
        val md = StringBuilder()
        val bodyNodes = doc.getElementsByTagName("*")
        for (i in 0 until bodyNodes.length) {
            val el = bodyNodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == "p" && el.parentNode?.localNameOrTag in setOf("body", "tc")) {
                val text = collectTextByTag(el, "t").trim()
                if (text.isEmpty()) continue
                val styleVal = findDescendantAttr(el, "pStyle", "w:val")
                    ?: findDescendantAttr(el, "pStyle", "val")
                val hasNumPr = hasDescendantTag(el, "numPr")
                val line = when {
                    styleVal?.contains("Title", ignoreCase = true) == true -> "# $text"
                    styleVal?.startsWith("Heading1", ignoreCase = true) == true -> "# $text"
                    styleVal?.startsWith("Heading2", ignoreCase = true) == true -> "## $text"
                    styleVal?.startsWith("Heading3", ignoreCase = true) == true -> "### $text"
                    hasNumPr -> "- $text"
                    else -> text
                }
                md.append(line).append("\n\n")
                if (md.length >= MAX_DOC_CHARS) break
            }
        }
        val text = md.toString().trim()
        if (text.isBlank()) return null
        val meta = extractCorePropertiesMeta(zip)
        ExtractedRichDocument(
            title = meta.firstOrNull { it.first == "Title" }?.second ?: file.nameWithoutExtension,
            markdown = text,
            metadata = listOf("Format" to "DOCX") + meta
        )
    }

    private fun parsePptx(file: File): ExtractedRichDocument? = ZipFile(file).use { zip ->
        val slideEntries = zip.entries().asSequence()
            .filter { it.name.matches(Regex("""ppt/slides/slide\d+\.xml""")) }
            .sortedBy { it.name.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 9999 }
            .toList()
        if (slideEntries.isEmpty()) return null

        val md = StringBuilder()
        slideEntries.forEachIndexed { idx, entry ->
            if (md.length >= MAX_DOC_CHARS) return@forEachIndexed
            val doc = zip.getInputStream(entry).use(::parseXml)
            val paragraphs = mutableListOf<String>()
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                if (el.localNameOrTag == "p") {
                    val line = collectTextByTag(el, "t").trim()
                    if (line.isNotEmpty()) paragraphs += line
                }
            }
            if (paragraphs.isNotEmpty()) {
                md.append("## Slide ${idx + 1}: ${paragraphs.first()}\n\n")
                paragraphs.drop(1).forEach { md.append("- $it\n") }
                md.append("\n")
            }
        }
        val body = md.toString().trim()
        if (body.isBlank()) return null
        ExtractedRichDocument(
            title = file.nameWithoutExtension,
            markdown = body,
            metadata = listOf("Format" to "PPTX", "Slides" to slideEntries.size.toString())
        )
    }

    private fun parseOdt(file: File): ExtractedRichDocument? = ZipFile(file).use { zip ->
        val entry = zip.getEntry("content.xml") ?: return null
        val doc = zip.getInputStream(entry).use(::parseXml)
        val md = StringBuilder()
        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            when (el.localNameOrTag) {
                "h" -> {
                    val text = el.textContent.trim().replace(Regex("\\s+"), " ")
                    if (text.isNotEmpty()) md.append("## $text\n\n")
                }
                "p" -> {
                    val text = el.textContent.trim().replace(Regex("\\s+"), " ")
                    if (text.isNotEmpty()) {
                        val prefix = if (el.parentNode?.localNameOrTag == "list-item") "- " else ""
                        md.append(prefix).append(text).append("\n\n")
                    }
                }
            }
            if (md.length >= MAX_DOC_CHARS) break
        }
        val body = md.toString().trim()
        if (body.isBlank()) null else ExtractedRichDocument(
            title = file.nameWithoutExtension,
            markdown = body,
            metadata = listOf("Format" to "OpenDocument Text")
        )
    }

    private fun parseOdp(file: File): ExtractedRichDocument? = ZipFile(file).use { zip ->
        val entry = zip.getEntry("content.xml") ?: return null
        val doc = zip.getInputStream(entry).use(::parseXml)
        val md = StringBuilder()
        val nodes = doc.getElementsByTagName("*")
        var slideNum = 0
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == "page") {
                slideNum++
                val text = el.textContent.trim().replace(Regex("\\s+"), " ")
                if (text.isNotEmpty()) {
                    md.append("## Slide $slideNum\n\n$text\n\n")
                }
            }
            if (md.length >= MAX_DOC_CHARS) break
        }
        val body = md.toString().trim()
        if (body.isBlank()) null else ExtractedRichDocument(
            title = file.nameWithoutExtension,
            markdown = body,
            metadata = listOf("Format" to "OpenDocument Presentation", "Slides" to slideNum.toString())
        )
    }

    private fun parseEpub(file: File): ExtractedRichDocument? = ZipFile(file).use { zip ->
        val containerEntry = zip.getEntry("META-INF/container.xml") ?: return null
        val opfPath = zip.getInputStream(containerEntry).use { stream ->
            val doc = parseXml(stream)
            val roots = doc.getElementsByTagName("*")
            (0 until roots.length)
                .mapNotNull { roots.item(it) as? Element }
                .firstOrNull { it.localNameOrTag == "rootfile" }
                ?.getAttribute("full-path")
        } ?: return null

        val opfEntry = zip.getEntry(opfPath) ?: return null
        val baseDir = opfPath.substringBeforeLast('/', "")
        val opfDoc = zip.getInputStream(opfEntry).use(::parseXml)
        val title = findFirstTagText(opfDoc, "title") ?: file.nameWithoutExtension
        val author = findFirstTagText(opfDoc, "creator")

        val manifest = mutableMapOf<String, String>()
        val items = opfDoc.getElementsByTagName("*")
        for (i in 0 until items.length) {
            val el = items.item(i) as? Element ?: continue
            if (el.localNameOrTag == "item") {
                val id = el.getAttribute("id")
                val href = el.getAttribute("href")
                if (id.isNotBlank() && href.isNotBlank()) manifest[id] = href
            }
        }

        val spinePaths = mutableListOf<String>()
        for (i in 0 until items.length) {
            val el = items.item(i) as? Element ?: continue
            if (el.localNameOrTag == "itemref") {
                val idref = el.getAttribute("idref")
                val href = manifest[idref] ?: continue
                val full = if (baseDir.isBlank()) href else "$baseDir/$href"
                spinePaths += full
            }
        }

        val md = StringBuilder()
        for (chapterPath in spinePaths.take(40)) {
            if (md.length >= MAX_DOC_CHARS) break
            val chapter = zip.getEntry(chapterPath) ?: continue
            val rawHtml = zip.getInputStream(chapter).bufferedReader(Charsets.UTF_8).readText()
            val cleaned = htmlToMarkdown(rawHtml)
            if (cleaned.isNotBlank()) {
                md.append(cleaned).append("\n\n---\n\n")
            }
        }
        val text = md.toString().trim()
        if (text.isBlank()) return null
        val meta = buildList {
            add("Format" to "EPUB")
            if (!author.isNullOrBlank()) add("Author" to author)
        }
        ExtractedRichDocument(title = title, markdown = text, metadata = meta)
    }

    private fun parseRtf(file: File): ExtractedRichDocument? {
        val raw = file.readText(Charsets.UTF_8)
        if (!raw.trimStart().startsWith("{\\rtf")) return null
        val stripped = stripRtf(raw)
        if (stripped.isBlank()) return null
        return ExtractedRichDocument(
            title = file.nameWithoutExtension,
            markdown = stripped,
            metadata = listOf("Format" to "RTF")
        )
    }

    private fun parseEml(file: File): ExtractedRichDocument {
        val raw = file.bufferedReader(Charsets.UTF_8).use { reader ->
            val buf = CharArray(MAX_DOC_CHARS)
            val count = reader.read(buf)
            if (count > 0) String(buf, 0, count) else ""
        }
        val parts = raw.split(Regex("\r?\n\r?\n"), limit = 2)
        val headerBlock = parts.firstOrNull().orEmpty()
        val bodyBlock = parts.getOrNull(1).orEmpty()
        val headers = linkedMapOf<String, String>()
        headerBlock.lines().forEach { line ->
            val colon = line.indexOf(':')
            if (colon > 0) {
                val key = line.substring(0, colon).trim()
                val value = line.substring(colon + 1).trim()
                if (key in setOf("Subject", "From", "To", "Date")) {
                    headers[key] = value
                }
            }
        }
        val cleanBody = if (bodyBlock.contains("<html", ignoreCase = true) ||
            bodyBlock.contains("<p", ignoreCase = true)
        ) {
            htmlToMarkdown(bodyBlock)
        } else {
            bodyBlock.trim()
        }
        return ExtractedRichDocument(
            title = headers["Subject"] ?: file.nameWithoutExtension,
            markdown = cleanBody.ifBlank { raw },
            metadata = headers.entries.map { it.key to it.value }
        )
    }

    private fun parseVcf(file: File): ExtractedRichDocument {
        val text = file.readText(Charsets.UTF_8)
        val cards = mutableListOf<String>()
        var currentName = ""
        val details = mutableListOf<String>()
        text.lines().forEach { line ->
            when {
                line.startsWith("BEGIN:VCARD", ignoreCase = true) -> {
                    currentName = ""
                    details.clear()
                }
                line.startsWith("FN:", ignoreCase = true) -> currentName = line.substringAfter(':').trim()
                line.startsWith("TEL", ignoreCase = true) -> details += "Phone: ${line.substringAfterLast(':').trim()}"
                line.startsWith("EMAIL", ignoreCase = true) -> details += "Email: ${line.substringAfterLast(':').trim()}"
                line.startsWith("ORG:", ignoreCase = true) -> details += "Org: ${line.substringAfter(':').trim()}"
                line.startsWith("END:VCARD", ignoreCase = true) -> {
                    val header = if (currentName.isNotBlank()) "## $currentName" else "## Contact"
                    cards += (listOf(header) + details.map { "- $it" }).joinToString("\n")
                }
            }
        }
        return ExtractedRichDocument(
            title = file.nameWithoutExtension,
            markdown = cards.joinToString("\n\n").ifBlank { text },
            metadata = listOf("Format" to "vCard", "Contacts" to cards.size.coerceAtLeast(1).toString())
        )
    }

    private fun parseIcs(file: File): ExtractedRichDocument {
        val text = file.readText(Charsets.UTF_8)
        val events = mutableListOf<String>()
        var summary = ""
        val details = mutableListOf<String>()
        text.lines().forEach { line ->
            when {
                line.startsWith("BEGIN:VEVENT", ignoreCase = true) -> {
                    summary = ""
                    details.clear()
                }
                line.startsWith("SUMMARY", ignoreCase = true) -> summary = line.substringAfter(':').trim()
                line.startsWith("DTSTART", ignoreCase = true) -> details += "Start: ${line.substringAfter(':').trim()}"
                line.startsWith("DTEND", ignoreCase = true) -> details += "End: ${line.substringAfter(':').trim()}"
                line.startsWith("LOCATION", ignoreCase = true) -> details += "Location: ${line.substringAfter(':').trim()}"
                line.startsWith("END:VEVENT", ignoreCase = true) -> {
                    val header = if (summary.isNotBlank()) "## $summary" else "## Event"
                    events += (listOf(header) + details.map { "- $it" }).joinToString("\n")
                }
            }
        }
        return ExtractedRichDocument(
            title = file.nameWithoutExtension,
            markdown = events.joinToString("\n\n").ifBlank { text },
            metadata = listOf("Format" to "Calendar", "Events" to events.size.coerceAtLeast(1).toString())
        )
    }

    private fun parseHtml(file: File, fileName: String): ExtractedRichDocument {
        val raw = file.readText(Charsets.UTF_8).take(MAX_DOC_CHARS * 2)
        val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(raw)?.groupValues?.getOrNull(1)?.trim()
            ?.let(::unescapeHtml)
            ?.ifBlank { null }
            ?: fileName.substringBeforeLast('.')
        return ExtractedRichDocument(
            title = title,
            markdown = htmlToMarkdown(raw).ifBlank { raw },
            metadata = listOf("Format" to "HTML")
        )
    }

    private fun htmlToMarkdown(html: String): String {
        var s = html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), "")
            .replace(Regex("(?i)<h1[^>]*>"), "\n# ")
            .replace(Regex("(?i)</h1>"), "\n\n")
            .replace(Regex("(?i)<h2[^>]*>"), "\n## ")
            .replace(Regex("(?i)</h2>"), "\n\n")
            .replace(Regex("(?i)<h[3-6][^>]*>"), "\n### ")
            .replace(Regex("(?i)</h[3-6]>"), "\n\n")
            .replace(Regex("(?i)<li[^>]*>"), "\n- ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>|</div>|</tr>"), "\n\n")
            .replace(Regex("<[^>]+>"), "")
        s = unescapeHtml(s)
        return s.lines()
            .map { it.trim() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .take(MAX_DOC_CHARS)
            .trim()
    }

    private fun unescapeHtml(input: String): String = input
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")

    private fun stripRtf(rtf: String): String {
        val out = StringBuilder()
        var depth = 0
        var skipDepth = -1
        var i = 0
        val skipGroups = setOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "object", "*")
        while (i < rtf.length && out.length < MAX_DOC_CHARS) {
            val ch = rtf[i]
            when (ch) {
                '{' -> {
                    depth++
                    i++
                }
                '}' -> {
                    if (depth == skipDepth) skipDepth = -1
                    depth = (depth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    if (i + 1 >= rtf.length) break
                    val next = rtf[i + 1]
                    when {
                        next == '\\' || next == '{' || next == '}' -> {
                            if (skipDepth == -1) out.append(next)
                            i += 2
                        }
                        next == '\'' && i + 3 < rtf.length -> {
                            val code = rtf.substring(i + 2, i + 4).toIntOrNull(16)
                            if (skipDepth == -1 && code != null) out.append(code.toChar())
                            i += 4
                        }
                        next == '\n' || next == '\r' -> {
                            if (skipDepth == -1) out.append('\n')
                            i += 2
                        }
                        next == '*' -> {
                            if (skipDepth == -1) skipDepth = depth
                            i += 2
                        }
                        else -> {
                            var j = i + 1
                            while (j < rtf.length && rtf[j].isLetter()) j++
                            val word = rtf.substring(i + 1, j)
                            while (j < rtf.length && (rtf[j].isDigit() || rtf[j] == '-')) j++
                            if (j < rtf.length && rtf[j] == ' ') j++
                            if (word in skipGroups && skipDepth == -1) {
                                skipDepth = depth
                            } else if (skipDepth == -1) {
                                when (word) {
                                    "par", "line" -> out.append('\n')
                                    "tab" -> out.append('\t')
                                }
                            }
                            i = j
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (skipDepth == -1) out.append(ch)
                    i++
                }
            }
        }
        return out.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private fun extractCorePropertiesMeta(zip: ZipFile): List<Pair<String, String>> {
        val core = zip.getEntry("docProps/core.xml") ?: return emptyList()
        return runCatching {
            val doc = zip.getInputStream(core).use(::parseXml)
            buildList {
                findFirstTagText(doc, "title")?.takeIf(String::isNotBlank)?.let { add("Title" to it) }
                findFirstTagText(doc, "creator")?.takeIf(String::isNotBlank)?.let { add("Author" to it) }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseRelationships(stream: InputStream): Map<String, String> {
        val doc = parseXml(stream)
        val nodes = doc.getElementsByTagName("*")
        val map = mutableMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == "Relationship") {
                val id = el.getAttribute("Id")
                val target = el.getAttribute("Target")
                if (id.isNotBlank() && target.isNotBlank()) map[id] = target
            }
        }
        return map
    }

    private fun colIndexFromRef(ref: String, fallback: Int): Int {
        if (ref.isBlank()) return fallback
        var col = 0
        for (ch in ref) {
            if (!ch.isLetter()) break
            col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun parseXml(stream: InputStream) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    }.newDocumentBuilder().parse(stream)

    private val Node.localNameOrTag: String
        get() = localName ?: nodeName.substringAfter(':')

    private fun collectTextByTag(root: Element, tagName: String): String {
        val nodes = root.getElementsByTagName("*")
        val sb = StringBuilder()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == tagName) sb.append(el.textContent)
        }
        return sb.toString()
    }

    private fun findChildText(root: Element, tagName: String): String? {
        val children = root.childNodes
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            if (el.localNameOrTag == tagName) return el.textContent
        }
        return null
    }

    private fun findFirstTagText(doc: org.w3c.dom.Document, tagName: String): String? {
        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == tagName) return el.textContent?.trim()
        }
        return null
    }

    private fun findDescendantAttr(root: Element, tagName: String, attrName: String): String? {
        val nodes = root.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == tagName) {
                val value = el.getAttribute(attrName)
                if (value.isNotBlank()) return value
            }
        }
        return null
    }

    private fun hasDescendantTag(root: Element, tagName: String): Boolean {
        val nodes = root.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localNameOrTag == tagName) return true
        }
        return false
    }
}
