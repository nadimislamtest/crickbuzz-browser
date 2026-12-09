package com.allinone.browser

import android.app.Application
import android.content.Context
import android.os.Build
import com.lody.virtual.client.core.VirtualCore
import com.lody.virtual.client.stub.VASettings

class AllInOneApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        try {
            if (Build.VERSION.SDK_INT >= 34) base.getFileStreamPath(".disable_xposed").createNewFile()
            VASettings.ENABLE_IO_REDIRECT = true
            VASettings.ENABLE_INNER_SHORTCUT = false
            VirtualCore.get().startup(base)
        } catch (error: Throwable) {
            getSharedPreferences("virtual_runtime", MODE_PRIVATE).edit()
                .putString("startup_error", error.javaClass.simpleName + ": " + (error.message ?: ""))
                .apply()
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            if (VirtualCore.get().isStartup) {
                VirtualCore.get().initialize(object : VirtualCore.VirtualInitializer() {})
                getSharedPreferences("virtual_runtime", MODE_PRIVATE).edit()
                    .putBoolean("ready", true).remove("startup_error").apply()
            }
        } catch (error: Throwable) {
            getSharedPreferences("virtual_runtime", MODE_PRIVATE).edit()
                .putBoolean("ready", false)
                .putString("startup_error", error.javaClass.simpleName + ": " + (error.message ?: ""))
                .apply()
        }
    }
}
