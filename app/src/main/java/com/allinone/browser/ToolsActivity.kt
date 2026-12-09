package com.allinone.browser

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.FileOutputStream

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        showHome()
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
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        addAction(list, "Merge PDF", "Combine two or more PDF files offline") { pick(pickFirst, "application/pdf") }
        addAction(list, "Split / Extract PDF", "Keep selected page range as a new PDF") { pick(pickSplit, "application/pdf") }
        addAction(list, "Resize & Compress Image", "Resize by pixels and save as JPG, PNG or WebP offline") { pick(pickImage, "image/*") }
        addAction(list, "File Manager", "Browse and select files using Android's secure file picker") { pick(109, "*/*") }
        addAction(list, "APK Manager", "Inspect an APK and optionally open Android's installer") { pick(pickApk, "application/vnd.android.package-archive") }
        addAction(list, "Downloads", "Open the device Downloads folder") {
            try { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, "*/*")) }
            catch (_: Exception) { pick(110, "*/*") }
        }
        addAction(list, "Bookmarks", "Your browser favorites are available from the main navigation") {
            Toast.makeText(this, "Open Favorites from the main screen", Toast.LENGTH_SHORT).show()
        }
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
    }
    private fun pick(code: Int, type: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            this.type = type
            if (type == "*/*") putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(intent, code)
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        when (requestCode) {
            pickFirst -> { firstPdf = uri; pick(pickSecond, "application/pdf") }
            pickSecond -> { mergeToPicker(uri) }
            saveMerged -> mergePdfs(firstPdf!!, pendingSecond!!, uri)
            pickSplit -> splitDialog(uri)
            saveSplit -> splitPdf(pendingSplit!!, uri, splitStart, splitEnd)
            pickImage -> { imageUri = uri; imageDialog(uri) }
            saveImage -> saveResizedImage(pendingBitmap!!, uri, imageFormat, imageQuality)
            pickApk -> inspectApk(uri)
            109 -> showSelectedFile(uri)
            110 -> showSelectedFile(uri)
        }
    }
    private var pendingSecond: Uri? = null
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
        Toast.makeText(this, "Saved: ${uri.lastPathSegment}", Toast.LENGTH_LONG).show()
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
    private var pendingBitmap: Bitmap? = null
    private var imageFormat = "jpg"
    private var imageQuality = 85
    private fun imageDialog(uri: Uri) {
        val source = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
            ?: run { Toast.makeText(this, "Cannot read this image", Toast.LENGTH_SHORT).show(); return }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), 0) }
        val width = EditText(this).apply { hint = "Width (original ${source.width})"; setText(source.width.toString()); inputType = 2 }
        val height = EditText(this).apply { hint = "Height (original ${source.height})"; setText(source.height.toString()); inputType = 2 }
        val quality = EditText(this).apply { hint = "Quality 1–100"; setText("85"); inputType = 2 }
        val format = Spinner(this).apply { adapter = ArrayAdapter(this@ToolsActivity, android.R.layout.simple_spinner_dropdown_item, listOf("JPG", "PNG", "WEBP")) }
        box.addView(width); box.addView(height); box.addView(quality); box.addView(format)
        AlertDialog.Builder(this).setTitle("Resize & Compress").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Save As") { _, _ ->
                val w = (width.text.toString().toIntOrNull() ?: source.width).coerceIn(1, 12000)
                val h = (height.text.toString().toIntOrNull() ?: source.height).coerceIn(1, 12000)
                imageQuality = (quality.text.toString().toIntOrNull() ?: 85).coerceIn(1, 100)
                imageFormat = format.selectedItem.toString().lowercase()
                pendingBitmap = Bitmap.createScaledBitmap(source, w, h, true)
                val mime = when (imageFormat) { "png" -> "image/png"; "webp" -> "image/webp"; else -> "image/jpeg" }
                create(mime, "edited-image.$imageFormat", saveImage)
            }.show()
    }
    private fun saveResizedImage(bitmap: Bitmap, destination: Uri, format: String, quality: Int) {
        runTask("Saving image…") {
            contentResolver.openOutputStream(destination, "w").use { output ->
                val compress = when (format) {
                    "png" -> Bitmap.CompressFormat.PNG
                    "webp" -> if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                    else -> Bitmap.CompressFormat.JPEG
                }
                bitmap.compress(compress, quality, output!!)
            }
            bitmap.recycle()
            runOnUiThread { Toast.makeText(this, "Image saved", Toast.LENGTH_LONG).show() }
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
                    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    try { startActivity(intent) } catch (_: Exception) {
                        Toast.makeText(this, "Unable to open package installer", Toast.LENGTH_LONG).show()
                    }
                }.show()
        } catch (e: Exception) { Toast.makeText(this, e.message ?: "APK inspection failed", Toast.LENGTH_LONG).show() }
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
