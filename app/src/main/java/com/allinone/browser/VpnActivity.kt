package com.allinone.browser
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import java.io.BufferedReader
import java.io.InputStreamReader

class VpnActivity:Activity(){
 private val pick=7410
 private val permission=7411
 private lateinit var status:TextView
 private lateinit var auto:Switch
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun label(s:String,size:Float,color:Int,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)setTypeface(typeface,android.graphics.Typeface.BOLD)}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);render()}
 private fun render(){
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(18),dp(18),dp(18));setBackgroundColor(android.graphics.Color.BLACK)}
  root.addView(label("‹  All in One VPN",23f,-1,true).apply{setPadding(0,0,0,dp(20));setOnClickListener{finish()}})
  root.addView(label("Embedded WireGuard tunnel • app-only routing",14f,0xFFB7C5FF.toInt(),true))
  root.addView(label("Only All in One traffic uses this VPN. Other phone apps remain on their normal network.",12f,0xFFA9B4DC.toInt()).apply{setPadding(0,dp(8),0,dp(16))})
  status=label(currentStatus(),15f,0xFFFFC46B.toInt(),true).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(dp(14),dp(16),dp(14),dp(16));setBackgroundColor(0xFF15151D.toInt())};root.addView(status)
  auto=Switch(this).apply{text="Auto-connect when All in One opens";setTextColor(-1);isChecked=VpnController.autoEnabled(this@VpnActivity);setOnCheckedChangeListener{_,checked->VpnController.setAutoEnabled(this@VpnActivity,checked)}};root.addView(auto)
  root.addView(button("Import WireGuard / WARP profile (.conf)"){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="*/*"},pick)})
  root.addView(button("Connect VPN"){VpnController.requestConnect(this,permission)})
  root.addView(button("Disconnect VPN"){VpnController.disconnect(this){_,msg->runOnUiThread{refresh(msg)}}})
  root.addView(label("A real VPN server profile is required. Import a valid WireGuard .conf file (including a Cloudflare WARP profile). The profile is kept in this app's private storage. Android will show its VPN permission prompt the first time. This app does not include shared/private server credentials.",11f,0xFFA9B4DC.toInt()).apply{setPadding(0,dp(18),0,0)})
  setContentView(ScrollView(this).apply{addView(root)});refresh()
 }
 private fun button(s:String,run:()->Unit)=TextView(this).apply{text=s;textSize=14f;setTextColor(-1);gravity=Gravity.CENTER;setPadding(dp(12),dp(15),dp(12),dp(15));background=android.graphics.drawable.GradientDrawable().apply{setColor(0xFF1B2852.toInt());cornerRadius=dp(16).toFloat()};setOnClickListener{run()};layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)}}
 private fun currentStatus()=when{VpnController.isConnected(this)->"● VPN CONNECTED";VpnController.hasConfig(this)->"● Profile ready • Not connected";else->"● No VPN profile imported"}
 private fun refresh(message:String?=null){if(::status.isInitialized){status.text=message?:currentStatus();status.setTextColor(if(VpnController.isConnected(this))0xFF63E6A5.toInt() else 0xFFFFC46B.toInt())}}
 @Deprecated("Deprecated in Java") override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==pick&&resultCode==RESULT_OK){try{val uri=data?.data?:return;val text=contentResolver.openInputStream(uri)?.use{BufferedReader(InputStreamReader(it)).readText()}?:error("Cannot read selected profile");VpnController.saveConfig(this,text);refresh("Profile imported. Approve Android VPN permission to connect.");VpnController.requestConnect(this,permission)}catch(e:Exception){AlertDialog.Builder(this).setTitle("Import failed").setMessage(e.message?: "Invalid profile").setPositiveButton("OK",null).show()}}
  else if(requestCode==permission&&resultCode==RESULT_OK){VpnController.connect(this){ok,msg->runOnUiThread{refresh(if(ok)"● VPN CONNECTED" else msg)}}}
  else if(requestCode==permission)refresh("Android VPN permission was not granted.")
 }
 override fun onResume(){super.onResume();if(::status.isInitialized)refresh()}
}
