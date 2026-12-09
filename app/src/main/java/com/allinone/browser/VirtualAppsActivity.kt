package com.allinone.browser

import android.app.Activity
import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import com.lody.virtual.client.core.InstallStrategy
import com.lody.virtual.client.core.VirtualCore
import com.lody.virtual.client.ipc.VActivityManager
import com.lody.virtual.remote.InstalledAppInfo
import java.io.File

class VirtualAppsActivity : Activity() {
    private val bg = 0xFF07091B.toInt()
    private val card = 0xFF1C2853.toInt()
    private val muted = 0xFFA9B4DC.toInt()
    private val white = Color.WHITE
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showApps()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun button(value: String, action: () -> Unit) =
        TextView(this).apply {
            text = value
            textSize = 14f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xFF7023F4.toInt())
            }
            setOnClickListener { action() }
        }

    private fun showApps() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(16))
            setBackgroundColor(bg)
        }
        root.addView(text("‹  Virtual Apps", 22f, white, true).apply {
            setPadding(0, 0, 0, dp(14))
            setOnClickListener { finish() }
        })
        root.addView(text("Import APKs into an experimental app space. Imported apps are stored separately from normal Android installs.", 13f, muted).apply {
            setPadding(0, 0, 0, dp(14))
        })
        root.addView(button("＋ Import APK") { chooseApk() })
        root.addView(text("Apps inside virtual space", 17f, white, true).apply {
            setPadding(0, dp(18), 0, dp(10))
        })
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        refreshApps()
    }

    private fun engineReady(showError: Boolean): Boolean {
        val ready = getSharedPreferences("virtual_runtime", MODE_PRIVATE).getBoolean("ready", false)
        val started = try { VirtualCore.get().isStartup } catch (_: Throwable) { false }
        if (!ready || !started) {
            if (showError) {
                val error = getSharedPreferences("virtual_runtime", MODE_PRIVATE).getString("startup_error", null)
                AlertDialog.Builder(this)
                    .setTitle("Virtual runtime unavailable")
                    .setMessage("This phone or Android version could not start the experimental virtualization engine." +
                        (error?.let { "\n\nDetails: $it" } ?: "") +
                        "\n\nYou can still use APK Manager to install an APK normally.")
                    .setPositiveButton("OK", null)
                    .show()
            }
            return false
        }
        return true
    }

    private fun chooseApk() {
        if (!engineReady(true)) return
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/vnd.android.package-archive"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, 7001)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7001 && resultCode == RESULT_OK) data?.data?.let { installVirtualApk(it) }
    }

    private fun installVirtualApk(uri: Uri) {
        val progress = ProgressDialog(this).apply {
            setMessage("Importing APK into virtual space…")
            setCancelable(false)
            show()
        }
        Thread {
            val message = try {
                val apk = File(cacheDir, "virtual_import_" + System.currentTimeMillis() + ".apk")
                contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Could not open selected APK" }
                    apk.outputStream().use { output -> input.copyTo(output) }
                }
                val result = VirtualCore.get().installPackage(apk.absolutePath, InstallStrategy.UPDATE_IF_EXIST)
                apk.delete()
                if (result.isSuccess) "Imported successfully: " + (result.packageName ?: "app")
                else "Import failed: " + (result.error ?: "Unsupported APK or runtime limitation")
            } catch (error: Throwable) {
                "Import failed: " + (error.message ?: error.javaClass.simpleName)
            }
            runOnUiThread {
                progress.dismiss()
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                refreshApps()
            }
        }.start()
    }

    private fun refreshApps() {
        list.removeAllViews()
        if (!engineReady(false)) {
            list.addView(text("Virtual runtime did not initialize on this device.", 13f, muted).apply {
                setPadding(0, dp(18), 0, 0)
            })
            return
        }
        try {
            val apps = VirtualCore.get().getInstalledApps(0)
            if (apps.isNullOrEmpty()) {
                list.addView(text("No virtual apps yet. Tap Import APK to add one.", 13f, muted).apply {
                    setPadding(0, dp(18), 0, 0)
                })
                return
            }
            apps.forEach { addAppRow(it) }
        } catch (error: Throwable) {
            list.addView(text("Could not load virtual apps: " + (error.message ?: ""), 12f, muted))
        }
    }

    private fun addAppRow(app: InstalledAppInfo) {
        val info = try { app.getApplicationInfo(0) } catch (_: Throwable) { null }
        val title = try { info?.loadLabel(VirtualCore.get().getPM())?.toString() } catch (_: Throwable) { null }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setBackgroundColor(card)
            addView(text(title?.takeIf { it.isNotBlank() } ?: app.packageName, 15f, white, true))
            addView(text(app.packageName, 11f, muted))
            addView(button("▶ Run") { launchVirtualApp(app.packageName) }, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(9)
            })
            setOnLongClickListener {
                AlertDialog.Builder(this@VirtualAppsActivity)
                    .setTitle(title ?: app.packageName)
                    .setItems(arrayOf("Run app", "Remove from virtual space")) { _, choice ->
                        if (choice == 0) launchVirtualApp(app.packageName) else removeVirtualApp(app.packageName)
                    }.show()
                true
            }
        }
        list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
    }

    private fun launchVirtualApp(packageName: String) {
        try {
            val intent = VirtualCore.get().getLaunchIntent(packageName, 0)
            if (intent == null) {
                Toast.makeText(this, "This APK has no launchable activity", Toast.LENGTH_LONG).show()
                return
            }
            val result = VActivityManager.get().startActivity(intent, 0)
            if (result < 0) Toast.makeText(this, "Could not start this app in virtual space", Toast.LENGTH_LONG).show()
        } catch (error: Throwable) {
            Toast.makeText(this, "Launch failed: " + (error.message ?: error.javaClass.simpleName), Toast.LENGTH_LONG).show()
        }
    }

    private fun removeVirtualApp(packageName: String) {
        AlertDialog.Builder(this).setMessage("Remove $packageName and its virtual app data?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ ->
                try {
                    VirtualCore.get().uninstallPackage(packageName)
                    refreshApps()
                } catch (error: Throwable) {
                    Toast.makeText(this, "Remove failed: " + (error.message ?: ""), Toast.LENGTH_LONG).show()
                }
            }.show()
    }
}
