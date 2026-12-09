package com.allinone.browser

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File
import java.io.FileOutputStream
import org.json.JSONArray
import org.json.JSONObject
import androidx.documentfile.provider.DocumentFile

class ToolsActivity : Activity() {
    private val bg = 0xFF07091B.toInt()
    private val card = 0xFF1C2853.toInt()
    private var firstPdf: Uri? = null
    private var imageUri: Uri? = null
    private val pickFirst = 101
    private val pickSecond = 102
    private val saveMerged = 103
    private val pickSplit = 104
    private val saveSplit = 105
    private val pickImage = 106
    private val saveImage = 107
    private val pickApk = 108
    private val pickFolderTree = 121
    private var currentFolder: DocumentFile? = null
    private var pendingFileOperation: DocumentFile? = null
    private var pendingFileMove = false
    private var pendingInstallUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        val category = intent.getStringExtra("tool_category")
        if (category == "PDF Tools" || category == "Image Tools") showToolCategory(category) else showHome()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun label(value: String, size: Float = 15f, color: Int = -1, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
    private fun button(title: String, action: () -> Unit) = TextView(this).apply {
        text = title
        textSize = 15f
        setTextColor(-1)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        setBackgroundColor(card)
        setOnClickListener { action() }
    }
    private fun root(title: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(12), dp(16), dp(16))
        setBackgroundColor(bg)
        addView(label("‹   $title", 21f, -1, true).apply {
            setPadding(0, 0, 0, dp(15))
            setOnClickListener { finish() }
        })
    }
    private fun addAction(parent: LinearLayout, title: String, description: String, action: () -> Unit) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(12), dp(15), dp(12))
            setBackgroundColor(card)
            addView(label(title, 16f, -1, true))
            addView(label(description, 12f, 0xFFA9B4DC.toInt()))
            setOnClickListener { action() }
        }
        parent.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }
    private fun showHome() {
        val page = root("Tools & Files")
        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(14))
            addView(label("Everything you need, neatly organised", 15f, 0xFFA9B4DC.toInt()))
            addView(label("Choose a tool category to get started", 12f, 0xFF7F8DB8.toInt()))
        }
        page.addView(intro)
        val grid = GridLayout(this).apply { columnCount = 2 }
        data class Group(val title: String, val icon: String, val subtitle: String, val count: String)
        val groups = listOf(
            Group("PDF Tools", "📄", "Edit, convert, protect and organise PDFs", "12 tools"),
            Group("Image Tools", "🖼️", "Resize, crop, adjust and compress images", "9 tools"),
            Group("APK Manager", "📦", "Inspect APK details and install apps", "1 tool"),
            Group("Downloads & Backup", "⬇️", "Manage downloads and bookmark backups", "4 tools")
        )
        groups.forEach { group ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(15), dp(15), dp(13), dp(15))
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF25366B.toInt(), 0xFF151D3D.toInt())
                ).apply { cornerRadius = dp(20).toFloat(); setStroke(dp(1), 0x443F66D8) }
                addView(label(group.icon, 28f, -1, true))
                addView(label(group.title, 16f, -1, true).apply { setPadding(0, dp(9), 0, dp(3)) })
                addView(label(group.subtitle, 11f, 0xFFB7C4E8.toInt()))
                addView(label(group.count, 10f, 0xFF9B83FF.toInt(), true).apply { setPadding(0, dp(9), 0, 0) })
                setOnClickListener { showToolCategory(group.title) }
            }
            grid.addView(tile, GridLayout.LayoutParams().apply {
                width = 0; height = dp(154)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(7))
            })
        }
        page.addView(grid)
        setContentView(page)
    }

    private fun showToolCategory(category: String) {
        val page = root(category)
        page.addView(button("‹  All Tool Categories") { showHome() })
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        when (category) {
            "PDF Tools" -> {
                val tiles = GridLayout(this).apply { columnCount = 2 }
                fun pdfTile(icon: String, title: String, description: String, action: () -> Unit) {
                    val tile = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(9), dp(7), dp(8), dp(7))
                        background = android.graphics.drawable.GradientDrawable(
                            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                            intArrayOf(0xFF25366B.toInt(), 0xFF141B38.toInt())
                        ).apply { cornerRadius = dp(18).toFloat(); setStroke(dp(1), 0x554F69C8) }
                        addView(label(icon, 19f, 0xFFB7C5FF.toInt(), true))
                        addView(label(title, 12f, -1, true).apply { setPadding(0, dp(3), 0, dp(1)) })
                        addView(label(description, 9f, 0xFFA9B4DC.toInt()))
                        setOnClickListener { action() }
                    }
                    tiles.addView(tile, GridLayout.LayoutParams().apply {
                        width = 0; height = dp(82)
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(5), dp(4), dp(5))
                    })
                }
                pdfTile("⇄", "Merge PDF", "Combine two files") { pick(pickFirst, "application/pdf") }
                pdfTile("＋", "Merge Multiple", "Combine several PDFs") { pick(130, "application/pdf") }
                pdfTile("▧", "Image to PDF", "Create PDF from image") { pick(115, "image/*") }
                pdfTile("▤", "PDF to Image", "Export page as PNG") { pick(116, "application/pdf") }
                pdfTile("✂", "Split / Extract", "Keep selected pages") { pick(pickSplit, "application/pdf") }
                pdfTile("☷", "Reorder Pages", "Move or duplicate pages") { pick(122, "application/pdf") }
                pdfTile("T", "Text & Watermark", "Add text and page numbers") { pick(124, "application/pdf") }
                pdfTile("✎", "Markup & Shapes", "Highlight, arrows and shapes") { pick(142, "application/pdf") }
                pdfTile("🔒", "Password", "Protect or unlock PDF") { pick(132, "application/pdf") }
                pdfTile("◈", "Metadata Cleaner", "Remove PDF metadata") { pick(134, "application/pdf") }
                pdfTile("▣", "Crop Pages", "Trim page margins") { pick(136, "application/pdf") }
                pdfTile("✍", "Signature / Image", "Place signature or image") { pick(138, "image/*") }
                list.addView(tiles)
            }
            "Image Tools" -> {
                val tiles = GridLayout(this).apply { columnCount = 2 }
                fun imageTile(icon: String, title: String, description: String, action: () -> Unit) {
                    val tile = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(11), dp(10), dp(9), dp(9))
                        background = android.graphics.drawable.GradientDrawable(
                            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                            intArrayOf(0xFF25366B.toInt(), 0xFF141B38.toInt())
                        ).apply { cornerRadius = dp(17).toFloat(); setStroke(dp(1), 0x554F69C8) }
                        addView(label(icon, 21f, 0xFFB7C5FF.toInt(), true))
                        addView(label(title, 12f, -1, true).apply { setPadding(0, dp(4), 0, dp(2)) })
                        addView(label(description, 9f, 0xFFA9B4DC.toInt()))
                        setOnClickListener { action() }
                    }
                    tiles.addView(tile, GridLayout.LayoutParams().apply {
                        width = 0; height = dp(92)
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(4), dp(4), dp(4))
                    })
                }
                imageTile("↔", "Resize & Compress", "JPG, PNG, WebP") { pick(pickImage, "image/*") }
                imageTile("◐", "Image Filters", "Vintage, warm, cool") { pick(126, "image/*") }
                imageTile("☼", "Adjustments", "Brightness, contrast") { pick(144, "image/*") }
                imageTile("◈", "Remove Metadata", "Strip EXIF data") { pick(145, "image/*") }
                imageTile("▣", "Border / Background", "Solid or transparent") { pick(146, "image/*") }
                imageTile("✂", "Custom Crop", "Crop by pixel area") { pick(129, "image/*") }
                imageTile("▧", "Batch Resize", "Process multiple images") { pick(127, "image/*") }
                list.addView(tiles)
            }
            "APK Manager" -> addAction(list, "Inspect / Install APK", "View package details and open Android installer") { pick(pickApk, "application/vnd.android.package-archive") }
            "Downloads & Backup" -> {
                addAction(list, "Downloads", "View download queue and status") { showDownloads() }
                addAction(list, "Export Bookmarks", "Save Favorites as a JSON backup") { create("application/json", "all-in-one-bookmarks.json", 119) }
                addAction(list, "Import Bookmarks", "Restore an All in One JSON backup") { pick(120, "application/json") }
            }
        }
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
    }

    private fun openFolderManager() {
        val saved = getSharedPreferences("all_in_one", MODE_PRIVATE).getString("file_manager_tree", null)
        if (saved != null) {
            val rootFolder = DocumentFile.fromTreeUri(this, Uri.parse(saved))
            if (rootFolder != null && rootFolder.exists()) {
                currentFolder = rootFolder
                showFolderManager(rootFolder)
                return
            }
        }
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }, pickFolderTree)
    }

    private fun showFolderManager(folder: DocumentFile) {
        currentFolder = folder
        val page = root("File Manager")
        page.addView(label(folder.name ?: "Selected folder", 13f, 0xFFA9B4DC.toInt()))
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        if (folder.uri.toString() != getSharedPreferences("all_in_one", MODE_PRIVATE).getString("file_manager_tree", null)) {
            controls.addView(button("‹ Parent") { folder.parentFile?.let { showFolderManager(it) } }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        controls.addView(button("＋ New folder") { createFolder(folder) }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(controls)
        val search = EditText(this).apply {
            hint = "Search files and folders"
            setSingleLine(true)
            setTextColor(-1)
            setHintTextColor(0xFFA9B4DC.toInt())
        }
        page.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val entries = folder.listFiles().sortedWith(compareByDescending<DocumentFile> { it.isDirectory }.thenBy { it.name?.lowercase() ?: "" })
        fun renderEntries(query: String) {
            list.removeAllViews()
            val visible = entries.filter { (it.name ?: "").contains(query, ignoreCase = true) }
            if (visible.isEmpty()) {
                list.addView(label(if (query.isBlank()) "This folder is empty" else "No matching files", 14f, 0xFFA9B4DC.toInt()).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(30), 0, dp(30))
                })
            }
            visible.forEach { item ->
                val title = (if (item.isDirectory) "📁  " else "📄  ") + (item.name ?: "Unnamed")
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    setBackgroundColor(card)
                    addView(label(title, 14f, -1, true))
                    addView(label(if (item.isDirectory) "Folder" else item.type ?: "File", 11f, 0xFFA9B4DC.toInt()))
                    setOnClickListener { if (item.isDirectory) showFolderManager(item) else openDocumentFile(item) }
                    setOnLongClickListener { documentFileMenu(item); true }
                }
                list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderEntries(s?.toString() ?: "") }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        renderEntries("")
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
    }

    private fun createFolder(parent: DocumentFile) {
        val input = EditText(this).apply { hint = "Folder name" }
        AlertDialog.Builder(this).setTitle("Create folder").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    val created = parent.createDirectory(name)
                    Toast.makeText(this, if (created != null) "Folder created" else "Could not create folder", Toast.LENGTH_SHORT).show()
                    showFolderManager(parent)
                }
            }.show()
    }

    private fun documentFileMenu(file: DocumentFile) {
        val options = if (file.isDirectory) arrayOf("Open folder", "Rename", "Copy to folder", "Move to folder", "Delete") else arrayOf("Open", "Share", "Rename", "Copy to folder", "Move to folder", "Delete")
        AlertDialog.Builder(this).setTitle(file.name ?: "File").setItems(options) { _, which ->
            when (options[which]) {
                "Open folder" -> showFolderManager(file)
                "Open" -> openDocumentFile(file)
                "Share" -> shareDocumentFile(file)
                "Rename" -> renameDocumentFile(file)
                "Copy to folder" -> chooseFileDestination(file, false)
                "Move to folder" -> chooseFileDestination(file, true)
                "Delete" -> AlertDialog.Builder(this).setMessage("Delete " + (file.name ?: "this item") + "?")
                    .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                        val parent = file.parentFile
                        val deleted = file.delete()
                        Toast.makeText(this, if (deleted) "Deleted" else "Delete failed", Toast.LENGTH_SHORT).show()
                        parent?.let { showFolderManager(it) }
                    }.show()
            }
        }.show()
    }


    private fun chooseFileDestination(file: DocumentFile, move: Boolean) {
        pendingFileOperation = file
        pendingFileMove = move
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }, 141)
    }

    private fun copyOrMoveDocumentFile(source: DocumentFile, destination: DocumentFile, move: Boolean) {
        if (isDestinationInside(source, destination)) {
            Toast.makeText(this, "Choose a destination outside the source folder", Toast.LENGTH_LONG).show()
            return
        }
        runTask(if (move) "Moving item…" else "Copying item…") {
            val originalName = source.name ?: "copied_item"
            val base = originalName.substringBeforeLast('.', originalName)
            val extension = originalName.substringAfterLast('.', "")
            var outputName = originalName
            var suffix = 1
            while (destination.findFile(outputName)?.exists() == true) {
                outputName = if (extension.isBlank() || source.isDirectory) "$base ($suffix)" else "$base ($suffix).$extension"
                suffix++
            }
            val created = copyDocumentTree(source, destination, outputName)
            if (move && !source.delete()) {
                created.delete()
                throw IllegalStateException("Copied successfully, but the original item could not be removed")
            }
            runOnUiThread {
                Toast.makeText(this, if (move) "File moved" else "File copied", Toast.LENGTH_SHORT).show()
                currentFolder?.let { showFolderManager(it) }
            }
        }
    }


    private fun isDestinationInside(source: DocumentFile, destination: DocumentFile): Boolean {
        if (!source.isDirectory) return false
        var current: DocumentFile? = destination
        while (current != null) {
            if (current.uri == source.uri) return true
            current = current.parentFile
        }
        return false
    }

    private fun copyDocumentTree(source: DocumentFile, destination: DocumentFile, name: String): DocumentFile {
        val created = (if (source.isDirectory) destination.createDirectory(name)
            else destination.createFile(source.type ?: "application/octet-stream", name))
            ?: throw IllegalStateException("Could not create destination item")
        if (source.isDirectory) {
            source.listFiles().filterNotNull().forEach { child ->
                copyDocumentTree(child, created, child.name ?: "copied_item")
            }
        } else {
            val input = requireNotNull(contentResolver.openInputStream(source.uri)) { "Could not read source file" }
            input.use { sourceStream ->
                val output = requireNotNull(contentResolver.openOutputStream(created.uri, "w")) { "Could not write destination file" }
                output.use { destinationStream -> sourceStream.copyTo(destinationStream) }
            }
        }
        return created
    }

    private fun renameDocumentFile(file: DocumentFile) {
        val input = EditText(this).apply { setText(file.name ?: "") }
        AlertDialog.Builder(this).setTitle("Rename").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    val parent = file.parentFile
                    val renamed = file.renameTo(name)
                    Toast.makeText(this, if (renamed) "Renamed" else "Rename failed", Toast.LENGTH_SHORT).show()
                    parent?.let { showFolderManager(it) }
                }
            }.show()
    }

    private fun openDocumentFile(file: DocumentFile) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, file.type ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) {
            Toast.makeText(this, "No app can open this file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareDocumentFile(file: DocumentFile) {
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = file.type ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, file.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "Share file"))
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to share this file", Toast.LENGTH_SHORT).show()
        }
    }


    private var batchImageUris: List<Uri> = emptyList()
    private var batchMaxWidth = 1280
    private var batchMaxHeight = 1280
    private var batchQuality = 85

    private fun batchResizeDialog(uris: List<Uri>) {
        batchImageUris = uris
        val width = EditText(this).apply { hint = "Maximum width (px)"; setText("1280"); inputType = 2 }
        val height = EditText(this).apply { hint = "Maximum height (px)"; setText("1280"); inputType = 2 }
        val quality = EditText(this).apply { hint = "JPG quality (1–100)"; setText("85"); inputType = 2 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(label(uris.size.toString() + " image(s) selected. Aspect ratio will be preserved.", 13f, 0xFFA9B4DC.toInt()))
            addView(width); addView(height); addView(quality)
        }
        AlertDialog.Builder(this).setTitle("Batch resize & compress").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Choose output folder") { _, _ ->
                batchMaxWidth = (width.text.toString().toIntOrNull() ?: 1280).coerceIn(1, 12000)
                batchMaxHeight = (height.text.toString().toIntOrNull() ?: 1280).coerceIn(1, 12000)
                batchQuality = (quality.text.toString().toIntOrNull() ?: 85).coerceIn(1, 100)
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }, 128)
            }.show()
    }

    private fun batchResizeToFolder(folderUri: Uri) {
        val folder = DocumentFile.fromTreeUri(this, folderUri) ?: return
        runTask("Batch processing images…") {
            var saved = 0
            batchImageUris.forEachIndexed { index, uri ->
                try {
                    val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) } ?: return@forEachIndexed
                    val scale = minOf(
                        batchMaxWidth.toFloat() / source.width,
                        batchMaxHeight.toFloat() / source.height,
                        1f
                    )
                    val width = (source.width * scale).toInt().coerceAtLeast(1)
                    val height = (source.height * scale).toInt().coerceAtLeast(1)
                    val resized = Bitmap.createScaledBitmap(source, width, height, true)
                    val cursor = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    val originalName = cursor?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "image_" + (index + 1)
                    val baseName = originalName.substringBeforeLast('.', originalName)
                    val outputFile = folder.createFile("image/jpeg", baseName + "_resized.jpg")
                    if (outputFile != null) {
                        contentResolver.openOutputStream(outputFile.uri, "w").use { stream ->
                            if (stream != null) resized.compress(Bitmap.CompressFormat.JPEG, batchQuality, stream)
                        }
                        saved++
                    }
                    if (resized !== source) resized.recycle()
                    source.recycle()
                } catch (_: Exception) { }
            }
            runOnUiThread {
                Toast.makeText(this, "Saved " + saved + " of " + batchImageUris.size + " images", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun exportBookmarks(uri: Uri) {
        try {
            val favorites = getSharedPreferences("all_in_one", MODE_PRIVATE)
                .getString("favorites", "[]") ?: "[]"
            val payload = JSONObject().put("format", "all-in-one-bookmarks")
                .put("version", 1).put("favorites", JSONArray(favorites)).toString(2)
            contentResolver.openOutputStream(uri, "w").use { stream ->
                stream?.write(payload.toByteArray(Charsets.UTF_8))
                    ?: throw IllegalStateException("Cannot create backup file")
            }
            Toast.makeText(this, "Bookmarks exported", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "Export failed", Toast.LENGTH_LONG).show()
        }
    }

    private fun importBookmarks(uri: Uri) {
        try {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: throw IllegalStateException("Cannot read bookmark backup")
            val root = JSONObject(raw)
            require(root.optString("format") == "all-in-one-bookmarks") { "Unsupported bookmark backup file" }
            val incoming = root.getJSONArray("favorites")
            val prefs = getSharedPreferences("all_in_one", MODE_PRIVATE)
            val merged = JSONArray(prefs.getString("favorites", "[]") ?: "[]")
            val urls = linkedSetOf<String>()
            for (i in 0 until merged.length()) urls.add(merged.optString(i))
            var added = 0
            for (i in 0 until incoming.length()) {
                val url = incoming.optString(i).trim()
                if ((url.startsWith("https://") || url.startsWith("http://")) && urls.add(url)) {
                    merged.put(url)
                    added++
                }
            }
            prefs.edit().putString("favorites", merged.toString()).apply()
            Toast.makeText(this, "Imported $added new bookmark(s)", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "Import failed", Toast.LENGTH_LONG).show()
        }
    }

    private fun pick(code: Int, type: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            this.type = type
            if (type == "*/*" || code == 127 || code == 130) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(intent, code)
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == 130) {
            val selected = mutableListOf<Uri>()
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) selected.add(clip.getItemAt(i).uri) }
            if (selected.isEmpty()) data.data?.let { selected.add(it) }
            if (selected.size < 2) {
                Toast.makeText(this, "Select at least two PDF files", Toast.LENGTH_SHORT).show()
            } else {
                pendingMergeUris = selected
                create("application/pdf", "merged-documents.pdf", 131)
            }
            return
        }
        if (requestCode == 127) {
            val selected = mutableListOf<Uri>()
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) selected.add(clip.getItemAt(i).uri) }
            if (selected.isEmpty()) data.data?.let { selected.add(it) }
            if (selected.isNotEmpty()) batchResizeDialog(selected)
            return
        }
        if (requestCode == 128) {
            val folderUri = data.data ?: return
            try { contentResolver.takePersistableUriPermission(folderUri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (_: Exception) { }
            batchResizeToFolder(folderUri)
            return
        }
        if (requestCode == 141) {
            val folderUri = data.data ?: return
            try { contentResolver.takePersistableUriPermission(folderUri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (_: Exception) { }
            val source = pendingFileOperation ?: return
            val destination = DocumentFile.fromTreeUri(this, folderUri) ?: return
            copyOrMoveDocumentFile(source, destination, pendingFileMove)
            return
        }
        val uri = data.data ?: return
        when (requestCode) {
            pickFirst -> { firstPdf = uri; pick(pickSecond, "application/pdf") }
            131 -> mergeMultiplePdfs(pendingMergeUris, uri)
            pickSecond -> { mergeToPicker(uri) }
            saveMerged -> mergePdfs(firstPdf!!, pendingSecond!!, uri)
            pickSplit -> splitDialog(uri)
            122 -> reorderDialog(uri)
            123 -> reorderPdf(uri)
            124 -> pdfMarkDialog(uri)
            132 -> pdfPasswordDialog(uri)
            133 -> processPdfPassword(uri)
            134 -> metadataDialog(uri)
            135 -> cleanPdfMetadata(uri)
            136 -> pdfCropDialog(uri)
            137 -> cropPdfPages(uri)
            138 -> { pendingSignatureImage = uri; pick(139, "application/pdf") }
            139 -> signaturePlacementDialog(uri)
            140 -> applySignatureImage(uri)
            142 -> pdfMarkupDialog(uri)
            143 -> applyPdfMarkup(uri)
            144 -> imageAdjustDialog(uri)
            145 -> stripImageMetadata(uri)
            146 -> imageBorderDialog(uri)
            125 -> applyPdfMark(uri)
            saveSplit -> splitPdf(pendingSplit!!, uri, splitStart, splitEnd)
            111 -> pdfPageOperation(uri, false)
            112 -> pdfPageOperation(uri, true)
            113 -> imageTransformDialog(uri)
            114 -> performPdfPageOperation(uri)
            115 -> create("application/pdf", "image-document.pdf", 117).also { pendingImageForPdf = uri }
            116 -> pdfToImageDialog(uri)
            117 -> imageToPdf(uri)
            118 -> exportPdfPageImage(pendingPdfForImage!!, pendingPdfPage, uri)
            126 -> imageFilterDialog(uri)
            129 -> customCropDialog(uri)
            pickImage -> { imageUri = uri; imageDialog(uri) }
            saveImage -> saveResizedImage(pendingBitmap!!, uri, imageFormat, imageQuality)
            pickApk -> inspectApk(uri)
            109 -> showSelectedFile(uri)
            110 -> showSelectedFile(uri)
            119 -> exportBookmarks(uri)
            120 -> importBookmarks(uri)
            pickFolderTree -> {
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (_: Exception) { }
                getSharedPreferences("all_in_one", MODE_PRIVATE).edit().putString("file_manager_tree", uri.toString()).apply()
                currentFolder = DocumentFile.fromTreeUri(this, uri)
                currentFolder?.let { showFolderManager(it) }
            }
        }
    }
    private var pendingSecond: Uri? = null







    private var pendingMarkupPdf: Uri? = null
    private var pendingMarkupMode = 0
    private var pendingMarkupPage = 1
    private var pendingMarkupX = 40f
    private var pendingMarkupY = 40f
    private var pendingMarkupWidth = 180f
    private var pendingMarkupHeight = 28f

    private fun pdfMarkupDialog(uri: Uri) {
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@ToolsActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Highlight area", "Underline", "Strikethrough", "Rectangle outline", "Arrow"))
        }
        val page = EditText(this).apply { hint = "Page number"; setText("1"); inputType = 2 }
        val x = EditText(this).apply { hint = "X position (pt)"; setText("40"); inputType = 8194 }
        val y = EditText(this).apply { hint = "Y position (pt)"; setText("40"); inputType = 8194 }
        val width = EditText(this).apply { hint = "Width (pt)"; setText("180"); inputType = 8194 }
        val height = EditText(this).apply { hint = "Height (pt)"; setText("28"); inputType = 8194 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(mode); addView(page); addView(x); addView(y); addView(width); addView(height)
            addView(label("Coordinates use PDF points from the bottom-left corner of the page.", 12f, 0xFFA9B4DC.toInt()))
        }
        AlertDialog.Builder(this).setTitle("PDF Markup & Shapes").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Apply") { _, _ ->
                pendingMarkupPdf = uri
                pendingMarkupMode = mode.selectedItemPosition
                pendingMarkupPage = (page.text.toString().toIntOrNull() ?: 1).coerceAtLeast(1)
                pendingMarkupX = (x.text.toString().toFloatOrNull() ?: 40f).coerceAtLeast(0f)
                pendingMarkupY = (y.text.toString().toFloatOrNull() ?: 40f).coerceAtLeast(0f)
                pendingMarkupWidth = (width.text.toString().toFloatOrNull() ?: 180f).coerceAtLeast(1f)
                pendingMarkupHeight = (height.text.toString().toFloatOrNull() ?: 28f).coerceAtLeast(1f)
                create("application/pdf", "annotated-document.pdf", 143)
            }.show()
    }

    private fun applyPdfMarkup(destination: Uri) {
        val sourceUri = pendingMarkupPdf ?: return
        runTask("Applying PDF markup…") {
            val input = cacheCopy(sourceUri, "pdf")
            PDDocument.load(input).use { document ->
                require(pendingMarkupPage in 1..document.numberOfPages) {
                    "Page number must be between 1 and " + document.numberOfPages
                }
                val page = document.getPage(pendingMarkupPage - 1)
                val bounds = page.mediaBox
                require(pendingMarkupX + pendingMarkupWidth <= bounds.width &&
                    pendingMarkupY + pendingMarkupHeight <= bounds.height) {
                    "Markup area is outside the selected page"
                }
                PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                    when (pendingMarkupMode) {
                        0 -> {
                            val state = PDExtendedGraphicsState()
                            state.setNonStrokingAlphaConstant(0.28f)
                            stream.setGraphicsStateParameters(state)
                            stream.setNonStrokingColor(255, 235, 70)
                            stream.addRect(pendingMarkupX, pendingMarkupY, pendingMarkupWidth, pendingMarkupHeight)
                            stream.fill()
                        }
                        1, 2 -> {
                            stream.setStrokingColor(30, 105, 235)
                            stream.setLineWidth(2.2f)
                            val lineY = if (pendingMarkupMode == 1) pendingMarkupY else pendingMarkupY + pendingMarkupHeight / 2f
                            stream.moveTo(pendingMarkupX, lineY)
                            stream.lineTo(pendingMarkupX + pendingMarkupWidth, lineY)
                            stream.stroke()
                        }
                        3 -> {
                            stream.setStrokingColor(220, 70, 80)
                            stream.setLineWidth(2f)
                            stream.addRect(pendingMarkupX, pendingMarkupY, pendingMarkupWidth, pendingMarkupHeight)
                            stream.stroke()
                        }
                        else -> {
                            stream.setStrokingColor(30, 145, 220)
                            stream.setLineWidth(2f)
                            val x1 = pendingMarkupX
                            val y1 = pendingMarkupY
                            val x2 = x1 + pendingMarkupWidth
                            val y2 = y1 + pendingMarkupHeight
                            stream.moveTo(x1, y1); stream.lineTo(x2, y2); stream.stroke()
                            val angle = kotlin.math.atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                            val head = 11f
                            val a1 = angle + Math.PI * 0.82
                            val a2 = angle - Math.PI * 0.82
                            stream.moveTo(x2, y2)
                            stream.lineTo((x2 - head * kotlin.math.cos(a1)).toFloat(), (y2 - head * kotlin.math.sin(a1)).toFloat())
                            stream.moveTo(x2, y2)
                            stream.lineTo((x2 - head * kotlin.math.cos(a2)).toFloat(), (y2 - head * kotlin.math.sin(a2)).toFloat())
                            stream.stroke()
                        }
                    }
                }
                val output = File(cacheDir, "markup_pdf_" + System.currentTimeMillis() + ".pdf")
                document.save(output)
                writeOutput(output, destination)
            }
        }
    }

    private var pendingSignatureImage: Uri? = null
    private var pendingSignaturePdf: Uri? = null
    private var signaturePage = 1
    private var signatureX = 40f
    private var signatureY = 40f
    private var signatureWidth = 140f
    private var signatureHeight = 55f

    private fun signaturePlacementDialog(uri: Uri) {
        val page = EditText(this).apply { hint = "PDF page number"; setText("1"); inputType = 2 }
        val x = EditText(this).apply { hint = "X position (pt)"; setText("40"); inputType = 8194 }
        val y = EditText(this).apply { hint = "Y position (pt)"; setText("40"); inputType = 8194 }
        val width = EditText(this).apply { hint = "Width (pt)"; setText("140"); inputType = 8194 }
        val height = EditText(this).apply { hint = "Height (pt)"; setText("55"); inputType = 8194 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(page); addView(x); addView(y); addView(width); addView(height)
        }
        AlertDialog.Builder(this).setTitle("Place signature / image").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                signaturePage = (page.text.toString().toIntOrNull() ?: 1).coerceAtLeast(1)
                signatureX = (x.text.toString().toFloatOrNull() ?: 40f).coerceAtLeast(0f)
                signatureY = (y.text.toString().toFloatOrNull() ?: 40f).coerceAtLeast(0f)
                signatureWidth = (width.text.toString().toFloatOrNull() ?: 140f).coerceAtLeast(1f)
                signatureHeight = (height.text.toString().toFloatOrNull() ?: 55f).coerceAtLeast(1f)
                pendingSignaturePdf = uri
                create("application/pdf", "signed-document.pdf", 140)
            }.show()
    }

    private fun applySignatureImage(destination: Uri) {
        val pdfUri = pendingSignaturePdf ?: return
        val imageUri = pendingSignatureImage ?: return
        runTask("Adding image to PDF…") {
            val input = cacheCopy(pdfUri, "pdf")
            val bitmap = contentResolver.openInputStream(imageUri).use { BitmapFactory.decodeStream(it) }
                ?: throw IllegalArgumentException("Cannot read signature image")
            PDDocument.load(input).use { document ->
                require(signaturePage in 1..document.numberOfPages) { "Page number must be between 1 and " + document.numberOfPages }
                val page = document.getPage(signaturePage - 1)
                require(signatureX + signatureWidth <= page.mediaBox.width && signatureY + signatureHeight <= page.mediaBox.height) {
                    "Image placement is outside the selected PDF page"
                }
                val image = LosslessFactory.createFromImage(document, bitmap)
                PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                    stream.drawImage(image, signatureX, signatureY, signatureWidth, signatureHeight)
                }
                val output = File(cacheDir, "signed_pdf_" + System.currentTimeMillis() + ".pdf")
                document.save(output)
                writeOutput(output, destination)
            }
            bitmap.recycle()
        }
    }

    private var pendingCropPdf: Uri? = null
    private var cropMargins = listOf(0f, 0f, 0f, 0f)
    private var cropStartPage = 1
    private var cropEndPage = 1

    private fun pdfCropDialog(uri: Uri) {
        val left = EditText(this).apply { hint = "Left margin (pt)"; setText("20"); inputType = 8194 }
        val top = EditText(this).apply { hint = "Top margin (pt)"; setText("20"); inputType = 8194 }
        val right = EditText(this).apply { hint = "Right margin (pt)"; setText("20"); inputType = 8194 }
        val bottom = EditText(this).apply { hint = "Bottom margin (pt)"; setText("20"); inputType = 8194 }
        val first = EditText(this).apply { hint = "First page"; setText("1"); inputType = 2 }
        val last = EditText(this).apply { hint = "Last page"; setText("9999"); inputType = 2 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(label("Margins are measured in PDF points (72 pt = 1 inch).", 12f, 0xFFA9B4DC.toInt()))
            addView(left); addView(top); addView(right); addView(bottom); addView(first); addView(last)
        }
        AlertDialog.Builder(this).setTitle("Crop PDF page margins").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                cropMargins = listOf(left, top, right, bottom).map { (it.text.toString().toFloatOrNull() ?: 0f).coerceAtLeast(0f) }
                cropStartPage = first.text.toString().toIntOrNull() ?: 1
                cropEndPage = last.text.toString().toIntOrNull() ?: cropStartPage
                pendingCropPdf = uri
                create("application/pdf", "cropped-pages.pdf", 137)
            }.show()
    }

    private fun cropPdfPages(destination: Uri) {
        val sourceUri = pendingCropPdf ?: return
        runTask("Cropping PDF pages…") {
            val input = cacheCopy(sourceUri, "pdf")
            PDDocument.load(input).use { document ->
                require(cropStartPage >= 1 && cropEndPage >= cropStartPage && cropEndPage <= document.numberOfPages) {
                    "Page range must be 1–" + document.numberOfPages
                }
                for (index in cropStartPage - 1 until cropEndPage) {
                    val page = document.getPage(index)
                    val media = page.mediaBox
                    val left = cropMargins[0]; val top = cropMargins[1]
                    val right = cropMargins[2]; val bottom = cropMargins[3]
                    require(left + right < media.width && top + bottom < media.height) { "Crop margins are too large" }
                    page.cropBox = com.tom_roush.pdfbox.pdmodel.common.PDRectangle(
                        left, bottom, media.width - left - right, media.height - top - bottom
                    )
                }
                val output = File(cacheDir, "cropped_pdf_" + System.currentTimeMillis() + ".pdf")
                document.save(output)
                writeOutput(output, destination)
            }
        }
    }

    private fun cleanPdfMetadata(destination: Uri) {
        val sourceUri = pendingMetadataPdf ?: return
        runTask("Removing PDF metadata…") {
            val input = cacheCopy(sourceUri, "pdf")
            PDDocument.load(input).use { document ->
                val info = document.documentInformation
                info.title = ""
                info.author = ""
                info.subject = ""
                info.keywords = ""
                info.creator = ""
                info.producer = ""
                info.trapped = null
                val output = File(cacheDir, "clean_pdf_" + System.currentTimeMillis() + ".pdf")
                document.save(output)
                writeOutput(output, destination)
            }
        }
    }

    private var pendingMetadataPdf: Uri? = null
    private fun metadataDialog(uri: Uri) {
        pendingMetadataPdf = uri
        create("application/pdf", "metadata-cleaned.pdf", 135)
    }

    private var pendingPasswordPdf: Uri? = null
    private var pendingPasswordMode = 0
    private var pendingUserPassword = ""
    private var pendingOwnerPassword = ""

    private fun pdfPasswordDialog(uri: Uri) {
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@ToolsActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Protect PDF with password", "Unlock PDF (password required)"))
        }
        val password = EditText(this).apply { hint = "User / document password"; inputType = 129 }
        val owner = EditText(this).apply { hint = "Owner password"; inputType = 129 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(mode); addView(password); addView(owner)
        }
        mode.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                owner.visibility = if (position == 0) android.view.View.VISIBLE else android.view.View.GONE
            }
        }
        AlertDialog.Builder(this).setTitle("PDF password tools").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                pendingPasswordPdf = uri
                pendingPasswordMode = mode.selectedItemPosition
                pendingUserPassword = password.text.toString()
                pendingOwnerPassword = owner.text.toString()
                if (pendingUserPassword.isBlank() || (pendingPasswordMode == 0 && pendingOwnerPassword.isBlank())) {
                    Toast.makeText(this, "Enter the required password fields", Toast.LENGTH_SHORT).show()
                } else create("application/pdf", if (pendingPasswordMode == 0) "protected.pdf" else "unlocked.pdf", 133)
            }.show()
    }

    private fun processPdfPassword(destination: Uri) {
        val sourceUri = pendingPasswordPdf ?: return
        runTask(if (pendingPasswordMode == 0) "Protecting PDF…" else "Unlocking PDF…") {
            val input = cacheCopy(sourceUri, "pdf")
            val output = File(cacheDir, "password_pdf_" + System.currentTimeMillis() + ".pdf")
            if (pendingPasswordMode == 0) {
                PDDocument.load(input).use { document ->
                    val permission = AccessPermission()
                    val policy = StandardProtectionPolicy(pendingOwnerPassword, pendingUserPassword, permission)
                    policy.encryptionKeyLength = 128
                    policy.permissions = permission
                    document.protect(policy)
                    document.save(output)
                }
            } else {
                PDDocument.load(input, pendingUserPassword).use { document -> document.save(output) }
            }
            writeOutput(output, destination)
        }
    }

    private var pendingMarkPdf: Uri? = null
    private var pendingMarkMode = 0
    private var pendingMarkText = ""
    private var pendingMarkStart = 1
    private var pendingMarkEnd = 1

    private fun pdfMarkDialog(uri: Uri) {
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@ToolsActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Add text overlay", "Add watermark", "Add page numbers"))
        }
        val textInput = EditText(this).apply { hint = "Text to add" }
        val start = EditText(this).apply { hint = "First page"; setText("1"); inputType = 2 }
        val end = EditText(this).apply { hint = "Last page"; setText("9999"); inputType = 2 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(mode); addView(textInput); addView(start); addView(end)
        }
        mode.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                textInput.isEnabled = position != 2
                textInput.alpha = if (position == 2) 0.45f else 1f
            }
        }
        AlertDialog.Builder(this).setTitle("PDF text / watermark / page numbers").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                pendingMarkPdf = uri
                pendingMarkMode = mode.selectedItemPosition
                pendingMarkText = textInput.text.toString().trim()
                pendingMarkStart = start.text.toString().toIntOrNull() ?: 1
                pendingMarkEnd = end.text.toString().toIntOrNull() ?: pendingMarkStart
                if (pendingMarkMode != 2 && pendingMarkText.isBlank()) {
                    Toast.makeText(this, "Enter text to add", Toast.LENGTH_SHORT).show()
                } else create("application/pdf", "marked-document.pdf", 125)
            }.show()
    }

    private fun applyPdfMark(destination: Uri) {
        val sourceUri = pendingMarkPdf ?: return
        runTask("Updating PDF…") {
            val input = cacheCopy(sourceUri, "pdf")
            PDDocument.load(input).use { document ->
                require(pendingMarkStart >= 1 && pendingMarkEnd >= pendingMarkStart &&
                    pendingMarkEnd <= document.numberOfPages) {
                    "Page range must be 1–" + document.numberOfPages
                }
                val safeText = pendingMarkText.map { if (it.code in 32..126) it else '?' }.joinToString("")
                for (index in pendingMarkStart - 1 until pendingMarkEnd) {
                    val page = document.getPage(index)
                    val width = page.mediaBox.width
                    val height = page.mediaBox.height
                    val content = when (pendingMarkMode) {
                        2 -> "Page " + (index + 1) + " of " + document.numberOfPages
                        else -> safeText
                    }
                    PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                        stream.setNonStrokingColor(145, 145, 160)
                        stream.setFont(PDType1Font.HELVETICA_BOLD, if (pendingMarkMode == 1) 24f else 12f)
                        stream.beginText()
                        val x = when (pendingMarkMode) { 1 -> 50f; 2 -> width / 2f - 35f; else -> 42f }
                        val y = when (pendingMarkMode) { 1 -> height / 2f; 2 -> 24f; else -> height - 42f }
                        stream.newLineAtOffset(x, y)
                        stream.showText(content)
                        stream.endText()
                    }
                }
                val output = File(cacheDir, "marked_" + System.currentTimeMillis() + ".pdf")
                document.save(output)
                writeOutput(output, destination)
            }
        }
    }

    private var pendingReorderPdf: Uri? = null
    private var pendingPageOrder: List<Int> = emptyList()

    private fun reorderDialog(uri: Uri) {
        val orderInput = EditText(this).apply {
            hint = "Example: 3,1,2,2"
            setText("1,2,3")
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(label("Enter page numbers in the new order. Repeat a number to duplicate that page.", 13f, 0xFFA9B4DC.toInt()))
            addView(orderInput)
        }
        AlertDialog.Builder(this).setTitle("Reorder / Duplicate PDF pages").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                val pages = orderInput.text.toString().split(",", " ", ";").mapNotNull { it.trim().toIntOrNull() }
                if (pages.isEmpty()) Toast.makeText(this, "Enter at least one page number", Toast.LENGTH_SHORT).show()
                else {
                    pendingReorderPdf = uri
                    pendingPageOrder = pages
                    create("application/pdf", "reordered-pages.pdf", 123)
                }
            }.show()
    }

    private fun reorderPdf(destination: Uri) {
        val sourceUri = pendingReorderPdf ?: return
        val order = pendingPageOrder
        runTask("Reordering PDF pages…") {
            val input = cacheCopy(sourceUri, "pdf")
            PDDocument.load(input).use { source ->
                require(order.all { it in 1..source.numberOfPages }) {
                    "Page numbers must be between 1 and " + source.numberOfPages
                }
                val outputDoc = PDDocument()
                try {
                    order.forEach { pageNumber -> outputDoc.importPage(source.getPage(pageNumber - 1)) }
                    val output = File(cacheDir, "reordered_" + System.currentTimeMillis() + ".pdf")
                    outputDoc.save(output)
                    writeOutput(output, destination)
                } finally {
                    outputDoc.close()
                }
            }
        }
    }


    private var pendingMergeUris: List<Uri> = emptyList()

    private fun mergeMultiplePdfs(uris: List<Uri>, destination: Uri) {
        runTask("Merging " + uris.size + " PDFs…") {
            val output = File(cacheDir, "merged_many_" + System.currentTimeMillis() + ".pdf")
            val merger = PDFMergerUtility()
            uris.forEachIndexed { index, uri -> merger.addSource(cacheCopy(uri, "pdf")) }
            merger.destinationFileName = output.absolutePath
            merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly())
            writeOutput(output, destination)
        }
    }

    private fun mergeToPicker(second: Uri) {
        pendingSecond = second
        create("application/pdf", "merged.pdf", saveMerged)
    }
    private fun cacheCopy(uri: Uri, suffix: String): File {
        val file = File(cacheDir, "input_${System.currentTimeMillis()}.$suffix")
        contentResolver.openInputStream(uri).use { input ->
            FileOutputStream(file).use { output -> input!!.copyTo(output) }
        }
        return file
    }
    private fun writeOutput(file: File, uri: Uri) {
        contentResolver.openOutputStream(uri, "w").use { output ->
            file.inputStream().use { input -> input.copyTo(output!!) }
        }
        runOnUiThread { Toast.makeText(this, "Saved: ${uri.lastPathSegment}", Toast.LENGTH_LONG).show() }
    }
    private fun create(mime: String, name: String, code: Int) {
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, name)
        }, code)
    }
    private fun mergePdfs(one: Uri, two: Uri, destination: Uri) {
        runTask("Merging PDF…") {
            val a = cacheCopy(one, "pdf")
            val b = cacheCopy(two, "pdf")
            val out = File(cacheDir, "merged_${System.currentTimeMillis()}.pdf")
            val merger = PDFMergerUtility()
            merger.addSource(a)
            merger.addSource(b)
            merger.destinationFileName = out.absolutePath
            merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly())
            writeOutput(out, destination)
        }
    }
    private var pendingSplit: Uri? = null
    private var splitStart = 1
    private var splitEnd = 1
    private fun splitDialog(uri: Uri) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), 0) }
        val start = EditText(this).apply { hint = "Start page (1)"; inputType = 2 }
        val end = EditText(this).apply { hint = "End page"; inputType = 2 }
        box.addView(start); box.addView(end)
        AlertDialog.Builder(this).setTitle("Extract page range").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                splitStart = start.text.toString().toIntOrNull() ?: 1
                splitEnd = end.text.toString().toIntOrNull() ?: splitStart
                pendingSplit = uri
                create("application/pdf", "extracted-pages.pdf", saveSplit)
            }.show()
    }
    private fun splitPdf(source: Uri, destination: Uri, from: Int, to: Int) {
        runTask("Extracting pages…") {
            val input = cacheCopy(source, "pdf")
            val document = PDDocument.load(input)
            val count = document.numberOfPages
            require(from >= 1 && to >= from && to <= count) { "Page range must be 1–$count" }
            for (index in count - 1 downTo 0) if (index + 1 !in from..to) document.removePage(index)
            val output = File(cacheDir, "extracted_${System.currentTimeMillis()}.pdf")
            document.save(output); document.close()
            writeOutput(output, destination)
        }
    }
    private var pendingPdfOperation: Triple<Uri, Int, Int>? = null
    private var pendingPdfDelete = false
    private var pendingPdfRotation = 90

    private fun pdfPageOperation(uri: Uri, delete: Boolean) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), 0) }
        val from = EditText(this).apply { hint = "First page"; inputType = 2; setText("1") }
        val to = EditText(this).apply { hint = "Last page"; inputType = 2; setText("1") }
        val degrees = Spinner(this).apply { adapter = ArrayAdapter(this@ToolsActivity, android.R.layout.simple_spinner_dropdown_item, listOf("90° clockwise", "180°", "270° clockwise")) }
        box.addView(from); box.addView(to)
        if (!delete) box.addView(degrees)
        AlertDialog.Builder(this).setTitle(if (delete) "Delete PDF pages" else "Rotate PDF pages").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                val start = from.text.toString().toIntOrNull() ?: 1
                val end = to.text.toString().toIntOrNull() ?: start
                pendingPdfOperation = Triple(uri, start, end)
                pendingPdfDelete = delete
                pendingPdfRotation = when (degrees.selectedItemPosition) { 1 -> 180; 2 -> 270; else -> 90 }
                create("application/pdf", if (delete) "pages-deleted.pdf" else "rotated.pdf", 114)
            }.show()
    }

    private fun performPdfPageOperation(destination: Uri) {
        val op = pendingPdfOperation ?: return
        runTask(if (pendingPdfDelete) "Deleting pages…" else "Rotating pages…") {
            val input = cacheCopy(op.first, "pdf")
            PDDocument.load(input).use { doc ->
                require(op.second >= 1 && op.third >= op.second && op.third <= doc.numberOfPages) { "Page range must be 1–${doc.numberOfPages}" }
                for (index in doc.numberOfPages - 1 downTo 0) {
                    val pageNumber = index + 1
                    if (pageNumber in op.second..op.third) {
                        if (pendingPdfDelete) doc.removePage(index)
                        else {
                            val page = doc.getPage(index)
                            page.rotation = (page.rotation + pendingPdfRotation) % 360
                        }
                    }
                }
                require(doc.numberOfPages > 0) { "A PDF must contain at least one page" }
                val output = File(cacheDir, "edited_${System.currentTimeMillis()}.pdf")
                doc.save(output)
                writeOutput(output, destination)
            }
        }
    }

    private fun imageTransformDialog(uri: Uri) {
        val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        val options = arrayOf("Rotate 90° clockwise", "Rotate 180°", "Rotate 270° clockwise", "Flip horizontally", "Flip vertically", "Crop center (square)")
        AlertDialog.Builder(this).setTitle("Image tools").setItems(options) { _, choice ->
            val matrix = android.graphics.Matrix()
            val result = when (choice) {
                0 -> { matrix.postRotate(90f); Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true) }
                1 -> { matrix.postRotate(180f); Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true) }
                2 -> { matrix.postRotate(270f); Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true) }
                3 -> { matrix.preScale(-1f, 1f); Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true) }
                4 -> { matrix.preScale(1f, -1f); Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true) }
                else -> { val side = minOf(source.width, source.height); Bitmap.createBitmap(source, (source.width-side)/2, (source.height-side)/2, side, side) }
            }
            pendingBitmap = result
            imageFormat = "jpg"
            imageQuality = 90
            create("image/jpeg", "edited-image.jpg", saveImage)
        }.show()
    }

    private fun showDownloads() {
        val manager = getSystemService(DOWNLOAD_SERVICE) as android.app.DownloadManager
        val cursor = manager.query(android.app.DownloadManager.Query())
        val ids = mutableListOf<Long>()
        val completedIds = mutableListOf<Long>()
        val items = mutableListOf<String>()
        cursor?.use {
            val idCol = it.getColumnIndex(android.app.DownloadManager.COLUMN_ID)
            val titleCol = it.getColumnIndex(android.app.DownloadManager.COLUMN_TITLE)
            val statusCol = it.getColumnIndex(android.app.DownloadManager.COLUMN_STATUS)
            val downloadedCol = it.getColumnIndex(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = it.getColumnIndex(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            while (it.moveToNext()) {
                val id = if (idCol >= 0) it.getLong(idCol) else -1L
                val name = if (titleCol >= 0) it.getString(titleCol) else "Download"
                val state = if (statusCol >= 0) when (it.getInt(statusCol)) {
                    android.app.DownloadManager.STATUS_SUCCESSFUL -> "Completed"
                    android.app.DownloadManager.STATUS_FAILED -> "Failed"
                    android.app.DownloadManager.STATUS_PAUSED -> "Paused"
                    else -> "In progress"
                } else "Unknown"
                val downloaded = if (downloadedCol >= 0) it.getLong(downloadedCol) else -1L
                val total = if (totalCol >= 0) it.getLong(totalCol) else -1L
                val progress = if (total > 0L && downloaded >= 0L) " (" + (downloaded * 100L / total).coerceIn(0L, 100L) + "%)" else ""
                if (state == "Completed") completedIds.add(id)
                ids.add(id)
                items.add("$name — $state$progress")
            }
        }
        if (items.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Downloads").setMessage("No downloads recorded yet.")
                .setPositiveButton("OK", null).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Downloads").setItems(items.toTypedArray()) { _, index ->
            val id = ids[index]
            val uri = manager.getUriForDownloadedFile(id)
            if (uri != null) {
                val mime = contentResolver.getType(uri) ?: "*/*"
                try { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                catch (_: Exception) { Toast.makeText(this, "No app can open this file", Toast.LENGTH_SHORT).show() }
            } else {
                AlertDialog.Builder(this).setMessage(items[index]).setPositiveButton("OK", null)
                    .setNeutralButton("Remove record") { _, _ -> manager.remove(id); showDownloads() }.show()
            }
        }.setNeutralButton("Delete completed") { _, _ ->
            if (completedIds.isNotEmpty()) manager.remove(*completedIds.toLongArray())
            showDownloads()
        }.setPositiveButton("Close", null).show()
    }

    private var pendingImageForPdf: Uri? = null
    private var pendingPdfForImage: Uri? = null
    private var pendingPdfPage = 1

    private fun imageToPdf(destination: Uri) {
        val sourceUri = pendingImageForPdf ?: return
        runTask("Creating PDF…") {
            val bitmap = contentResolver.openInputStream(sourceUri).use { BitmapFactory.decodeStream(it) }
                ?: throw IllegalArgumentException("Unable to decode image")
            val document = PDDocument()
            val page = PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle(bitmap.width.toFloat(), bitmap.height.toFloat()))
            document.addPage(page)
            val image = LosslessFactory.createFromImage(document, bitmap)
            PDPageContentStream(document, page).use { stream -> stream.drawImage(image, 0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()) }
            val output = File(cacheDir, "image_pdf_${System.currentTimeMillis()}.pdf")
            document.save(output); document.close(); bitmap.recycle()
            writeOutput(output, destination)
        }
    }

    private fun pdfToImageDialog(uri: Uri) {
        val pageInput = EditText(this).apply { hint = "Page number (1)"; inputType = 2; setText("1") }
        AlertDialog.Builder(this).setTitle("Export PDF page as PNG").setMessage("Enter page number")
            .setView(pageInput).setNegativeButton("Cancel", null).setPositiveButton("Continue") { _, _ ->
                pendingPdfForImage = uri
                pendingPdfPage = pageInput.text.toString().toIntOrNull() ?: 1
                create("image/png", "pdf-page.png", 118)
            }.show()
    }

    private fun exportPdfPageImage(source: Uri, pageNumber: Int, destination: Uri) {
        runTask("Rendering PDF page…") {
            val input = cacheCopy(source, "pdf")
            PDDocument.load(input).use { doc ->
                require(pageNumber in 1..doc.numberOfPages) { "Page number must be 1–${doc.numberOfPages}" }
                val bitmap = PDFRenderer(doc).renderImageWithDPI(pageNumber - 1, 120f)
                contentResolver.openOutputStream(destination, "w").use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out!!)
                }
                bitmap.recycle()
                runOnUiThread { Toast.makeText(this, "PNG page exported", Toast.LENGTH_LONG).show() }
            }
        }
    }



    private fun customCropDialog(uri: Uri) {
        val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        val x = EditText(this).apply { hint = "Left (X)"; setText("0"); inputType = 2 }
        val y = EditText(this).apply { hint = "Top (Y)"; setText("0"); inputType = 2 }
        val width = EditText(this).apply { hint = "Crop width (max " + source.width + ")"; setText(source.width.toString()); inputType = 2 }
        val height = EditText(this).apply { hint = "Crop height (max " + source.height + ")"; setText(source.height.toString()); inputType = 2 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(label("Image size: " + source.width + " × " + source.height + " px", 12f, 0xFFA9B4DC.toInt()))
            addView(x); addView(y); addView(width); addView(height)
        }
        AlertDialog.Builder(this).setTitle("Custom crop area").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Crop") { _, _ ->
                val left = x.text.toString().toIntOrNull() ?: 0
                val top = y.text.toString().toIntOrNull() ?: 0
                val w = width.text.toString().toIntOrNull() ?: source.width
                val h = height.text.toString().toIntOrNull() ?: source.height
                if (left < 0 || top < 0 || w <= 0 || h <= 0 || left + w > source.width || top + h > source.height) {
                    Toast.makeText(this, "Crop area is outside the image", Toast.LENGTH_LONG).show()
                } else {
                    pendingBitmap = Bitmap.createBitmap(source, left, top, w, h)
                    imageFormat = "jpg"
                    imageQuality = 90
                    create("image/jpeg", "cropped-image.jpg", saveImage)
                }
            }.show()
    }

    private fun imageFilterDialog(uri: Uri) {
        val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        val filters = arrayOf("Grayscale", "Sepia", "Vintage", "Warm", "Cool", "Invert", "High contrast")
        AlertDialog.Builder(this).setTitle("Choose image filter").setItems(filters) { _, choice ->
            val matrix = android.graphics.ColorMatrix()
            when (choice) {
                0 -> matrix.setSaturation(0f)
                1 -> matrix.set(floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                ))
                2 -> matrix.set(floatArrayOf(
                    1.1f, 0f, 0f, 0f, 8f, 0f, 1.0f, 0f, 0f, 3f,
                    0f, 0f, 0.85f, 0f, 0f, 0f, 0f, 0f, 1f, 0f
                ))
                3 -> matrix.set(floatArrayOf(
                    1.08f, 0f, 0f, 0f, 12f, 0f, 1.0f, 0f, 0f, 2f,
                    0f, 0f, 0.88f, 0f, 0f, 0f, 0f, 0f, 1f, 0f
                ))
                4 -> matrix.set(floatArrayOf(
                    0.92f, 0f, 0f, 0f, 0f, 0f, 1.0f, 0f, 0f, 0f,
                    0f, 0f, 1.12f, 0f, 8f, 0f, 0f, 0f, 1f, 0f
                ))
                5 -> matrix.set(floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f
                ))
                else -> matrix.set(floatArrayOf(
                    1.35f, 0f, 0f, 0f, -35f, 0f, 1.35f, 0f, 0f, -35f,
                    0f, 0f, 1.35f, 0f, -35f, 0f, 0f, 0f, 1f, 0f
                ))
            }
            val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(output)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
            }
            canvas.drawBitmap(source, 0f, 0f, paint)
            pendingBitmap?.takeIf { it !== source }?.recycle()
            pendingBitmap = output
            imageFormat = "jpg"
            imageQuality = 90
            create("image/jpeg", "filtered-image.jpg", saveImage)
        }.show()
    }


    private fun imageAdjustDialog(uri: Uri) {
        val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        val brightness = EditText(this).apply { hint = "Brightness (-100 to 100)"; setText("0"); inputType = 8194 }
        val contrast = EditText(this).apply { hint = "Contrast (0 to 200)"; setText("100"); inputType = 8194 }
        val saturation = EditText(this).apply { hint = "Saturation (0 to 200)"; setText("100"); inputType = 8194 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(label("100 contrast and 100 saturation keep the original level.", 12f, 0xFFA9B4DC.toInt()))
            addView(brightness); addView(contrast); addView(saturation)
        }
        val dialog = AlertDialog.Builder(this).setTitle("Image Adjustments").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Apply") { _, _ ->
                val b = (brightness.text.toString().toIntOrNull() ?: 0).coerceIn(-100, 100).toFloat()
                val c = (contrast.text.toString().toIntOrNull() ?: 100).coerceIn(0, 200) / 100f
                val sat = (saturation.text.toString().toIntOrNull() ?: 100).coerceIn(0, 200) / 100f
                val saturated = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
                val saturationPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(sat) })
                }
                android.graphics.Canvas(saturated).drawBitmap(source, 0f, 0f, saturationPaint)
                val offset = b + 128f * (1f - c)
                val contrastMatrix = android.graphics.ColorMatrix(floatArrayOf(
                    c, 0f, 0f, 0f, offset,
                    0f, c, 0f, 0f, offset,
                    0f, 0f, c, 0f, offset,
                    0f, 0f, 0f, 1f, 0f
                ))
                val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
                val contrastPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    colorFilter = android.graphics.ColorMatrixColorFilter(contrastMatrix)
                }
                android.graphics.Canvas(output).drawBitmap(saturated, 0f, 0f, contrastPaint)
                saturated.recycle()
                pendingBitmap?.takeIf { it !== source }?.recycle()
                pendingBitmap = output
                imageFormat = "jpg"
                imageQuality = 90
                targetSizeKb = 0
                create("image/jpeg", "adjusted-image.jpg", saveImage)
            }.create()
        dialog.setOnDismissListener { if (pendingBitmap !== source) source.recycle() }
        dialog.show()
    }


    private fun stripImageMetadata(uri: Uri) {
        val bitmap = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        pendingBitmap?.recycle()
        pendingBitmap = bitmap
        imageFormat = "jpg"
        imageQuality = 92
        targetSizeKb = 0
        create("image/jpeg", "metadata-free-image.jpg", saveImage)
    }

    private fun imageBorderDialog(uri: Uri) {
        val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        val width = EditText(this).apply { hint = "Border width (px)"; setText("24"); inputType = 2 }
        val color = Spinner(this).apply {
            adapter = ArrayAdapter(this@ToolsActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("White", "Black", "Purple", "Transparent"))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            addView(width); addView(color)
        }
        val dialog = AlertDialog.Builder(this).setTitle("Image Border / Background").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Create") { _, _ ->
                val border = (width.text.toString().toIntOrNull() ?: 24).coerceIn(0, 2000)
                val background = when (color.selectedItemPosition) {
                    0 -> Color.WHITE
                    1 -> Color.BLACK
                    2 -> 0xFF7023F4.toInt()
                    else -> Color.TRANSPARENT
                }
                val output = Bitmap.createBitmap(source.width + border * 2, source.height + border * 2, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(output)
                canvas.drawColor(background)
                canvas.drawBitmap(source, border.toFloat(), border.toFloat(),
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG))
                pendingBitmap?.takeIf { it !== source }?.recycle()
                pendingBitmap = output
                imageFormat = if (background == Color.TRANSPARENT) "png" else "jpg"
                imageQuality = 92
                targetSizeKb = 0
                create(if (imageFormat == "png") "image/png" else "image/jpeg",
                    "bordered-image.$imageFormat", saveImage)
            }.create()
        dialog.setOnDismissListener { source.recycle() }
        dialog.show()
    }

    private var pendingBitmap: Bitmap? = null
    private var imageFormat = "jpg"
    private var imageQuality = 85
    private var targetSizeKb = 0
    private fun imageDialog(uri: Uri) {
        val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), 0) }
        val width = EditText(this).apply { hint = "Width (original ${source.width})"; setText(source.width.toString()); inputType = 2 }
        val height = EditText(this).apply { hint = "Height (original ${source.height})"; setText(source.height.toString()); inputType = 2 }
        val quality = EditText(this).apply { hint = "Quality 1–100"; setText("85"); inputType = 2 }
        val target = EditText(this).apply { hint = "Target size KB (optional)"; inputType = 2 }
        val format = Spinner(this).apply { adapter = ArrayAdapter(this@ToolsActivity, android.R.layout.simple_spinner_dropdown_item, listOf("JPG", "PNG", "WEBP")) }
        box.addView(width); box.addView(height); box.addView(quality); box.addView(target); box.addView(format)
        AlertDialog.Builder(this).setTitle("Resize & Compress").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Save As") { _, _ ->
                val w = (width.text.toString().toIntOrNull() ?: source.width).coerceIn(1, 12000)
                val h = (height.text.toString().toIntOrNull() ?: source.height).coerceIn(1, 12000)
                imageQuality = (quality.text.toString().toIntOrNull() ?: 85).coerceIn(1, 100)
                targetSizeKb = (target.text.toString().toIntOrNull() ?: 0).coerceIn(0, 50000)
                imageFormat = format.selectedItem.toString().lowercase()
                pendingBitmap = Bitmap.createScaledBitmap(source, w, h, true)
                val mime = when (imageFormat) { "png" -> "image/png"; "webp" -> "image/webp"; else -> "image/jpeg" }
                create(mime, "edited-image.$imageFormat", saveImage)
            }.show()
    }
    private fun saveResizedImage(bitmap: Bitmap, destination: Uri, format: String, quality: Int) {
        runTask("Saving image…") {
            val compress = when (format) {
                "png" -> Bitmap.CompressFormat.PNG
                "webp" -> if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            val bytes = java.io.ByteArrayOutputStream()
            var currentQuality = quality
            bitmap.compress(compress, currentQuality, bytes)
            if (targetSizeKb > 0 && format != "png") {
                val targetBytes = targetSizeKb * 1024
                while (bytes.size() > targetBytes && currentQuality > 10) {
                    currentQuality = (currentQuality - 5).coerceAtLeast(10)
                    bytes.reset()
                    bitmap.compress(compress, currentQuality, bytes)
                }
            }
            contentResolver.openOutputStream(destination, "w").use { output ->
                output?.write(bytes.toByteArray()) ?: throw IllegalStateException("Cannot write image")
            }
            val actualKb = bytes.size() / 1024
            bitmap.recycle()
            runOnUiThread {
                Toast.makeText(this, "Image saved • " + actualKb + " KB", Toast.LENGTH_LONG).show()
            }
        }
    }
    private fun inspectApk(uri: Uri) {
        try {
            val temp = cacheCopy(uri, "apk")
            val info = packageManager.getPackageArchiveInfo(temp.absolutePath, 0)
            if (info == null) { Toast.makeText(this, "Invalid or unreadable APK", Toast.LENGTH_LONG).show(); return }
            val detail = "Package: ${info.packageName}\nVersion: ${info.versionName ?: "unknown"}\n\nAndroid will install this as a normal app. It will not run inside this browser."
            AlertDialog.Builder(this).setTitle("APK information").setMessage(detail)
                .setNegativeButton("Cancel", null).setPositiveButton("Install") { _, _ ->
                    installSelectedApk(uri)
                }.show()
        } catch (e: Exception) { Toast.makeText(this, e.message ?: "APK inspection failed", Toast.LENGTH_LONG).show() }
    }
    private fun installSelectedApk(uri: Uri) {
        if (android.os.Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            pendingInstallUri = uri
            AlertDialog.Builder(this)
                .setTitle("Allow APK installation")
                .setMessage("Android requires permission to install APK files selected by you. Enable Allow from this source, then return here.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open settings") { _, _ ->
                    try { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
                    catch (_: Exception) { Toast.makeText(this, "Open Settings and allow installs for All in One", Toast.LENGTH_LONG).show() }
                }.show()
            return
        }
        try {
            val install = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            }
            startActivity(install)
        } catch (error: Exception) {
            Toast.makeText(this, "Android installer could not open this APK: " + (error.message ?: ""), Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val uri = pendingInstallUri ?: return
        if (android.os.Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()) {
            pendingInstallUri = null
            installSelectedApk(uri)
        }
    }

    private fun showSelectedFile(uri: Uri) {
        val name = uri.lastPathSegment ?: "Selected file"
        AlertDialog.Builder(this).setTitle("File selected").setMessage(name + "\n" + uri)
            .setPositiveButton("OK", null).show()
    }
    private fun runTask(message: String, work: () -> Unit) {
        val progress = ProgressBar(this)
        val dialog = AlertDialog.Builder(this).setTitle(message).setView(progress).setCancelable(false).create()
        dialog.show()
        Thread {
            try { work() }
            catch (e: Exception) { runOnUiThread { Toast.makeText(this, e.message ?: "Operation failed", Toast.LENGTH_LONG).show() } }
            finally { runOnUiThread { dialog.dismiss() } }
        }.start()
    }
}
