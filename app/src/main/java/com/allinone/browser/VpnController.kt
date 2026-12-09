package com.allinone.browser
import android.app.Activity
import android.content.Context
import android.net.VpnService
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream

object VpnController {
 private const val PREFS="all_in_one"
 private const val CONFIG_KEY="wireguard_config"
 private const val AUTO_KEY="vpn_auto_connect"
 @Volatile private var engine:GoBackend?=null
 private val tunnel=object:Tunnel {
  override fun getName()="AllInOne"
  override fun onStateChange(newState:Tunnel.State) {}
 }
 private fun backend(context:Context):GoBackend = engine ?: synchronized(this) { engine ?: GoBackend(context.applicationContext).also { engine=it } }
 fun hasConfig(context:Context)=!context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(CONFIG_KEY,null).isNullOrBlank()
 fun autoEnabled(context:Context)=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getBoolean(AUTO_KEY,true)
 fun setAutoEnabled(context:Context,value:Boolean){context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putBoolean(AUTO_KEY,value).apply()}
 fun saveConfig(context:Context,raw:String){
  require(raw.contains("[Interface]",true)&&raw.contains("[Peer]",true)){"Select a valid WireGuard .conf profile."}
  val cleaned=raw.lineSequence().filterNot{it.trim().startsWith("IncludedApplications",true)||it.trim().startsWith("ExcludedApplications",true)}.joinToString("\n")
  val scoped=cleaned.replace(Regex("(?im)^\\s*\\[Interface\\]\\s*$")){it.value+"\nIncludedApplications = com.allinone.browser"}
  val parsed=Config.parse(ByteArrayInputStream(scoped.toByteArray(Charsets.UTF_8)))
  require(parsed.peers.isNotEmpty()){"Profile does not contain a VPN server peer."}
  context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(CONFIG_KEY,scoped).putBoolean(AUTO_KEY,true).apply()
 }
 fun requestConnect(activity:Activity,requestCode:Int){
  if(!hasConfig(activity)){android.widget.Toast.makeText(activity,"আগে WireGuard / WARP .conf profile import করুন।",android.widget.Toast.LENGTH_LONG).show();return}
  val permission=VpnService.prepare(activity)
  if(permission!=null)activity.startActivityForResult(permission,requestCode) else connect(activity){ok,msg->activity.runOnUiThread{android.widget.Toast.makeText(activity,if(ok)"VPN connected" else msg,android.widget.Toast.LENGTH_LONG).show()}}
 }
 fun autoConnectIfConfigured(activity:Activity,requestCode:Int){
  if(!hasConfig(activity)||!autoEnabled(activity))return
  val permission=VpnService.prepare(activity)
  if(permission!=null)activity.startActivityForResult(permission,requestCode) else connect(activity){ok,msg->if(!ok)android.util.Log.e("AllInOneVPN",msg)}
 }
 fun connect(context:Context,callback:(Boolean,String)->Unit){
  val value=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(CONFIG_KEY,null)
  if(value.isNullOrBlank()){callback(false,"No VPN profile imported.");return}
  Thread{try{val config=Config.parse(ByteArrayInputStream(value.toByteArray(Charsets.UTF_8)));backend(context).setState(tunnel,Tunnel.State.UP,config);callback(true,"Connected")}catch(e:Exception){callback(false,"VPN connection failed: "+(e.message?:e.javaClass.simpleName))}}.start()
 }
 fun disconnect(context:Context,callback:(Boolean,String)->Unit={_,_->}){
  Thread{try{backend(context).setState(tunnel,Tunnel.State.DOWN,null);callback(true,"Disconnected")}catch(e:Exception){callback(false,e.message?:"Disconnect failed")}}.start()
 }
 fun isConnected(context:Context)=try{backend(context).getState(tunnel)==Tunnel.State.UP}catch(_:Exception){false}
}
