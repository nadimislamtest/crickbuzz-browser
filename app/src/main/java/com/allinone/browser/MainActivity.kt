package com.allinone.browser

import android.app.*
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import android.text.InputType
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val bg=Color.BLACK; private val muted=0xFFA9B4DC.toInt(); private val white=Color.WHITE
    private val accentPalettes=arrayOf(intArrayOf(0xFF7023F4.toInt(),0xFFB32DFF.toInt()),intArrayOf(0xFF087BFF.toInt(),0xFF36B9FF.toInt()),intArrayOf(0xFF00A86B.toInt(),0xFF41D99A.toInt()),intArrayOf(0xFFFF7A18.toInt(),0xFFFFB347.toInt()),intArrayOf(0xFFE52E8A.toInt(),0xFFFF68B3.toInt()))
    private var accentIndex=0
    private val prefs by lazy { getSharedPreferences("all_in_one", MODE_PRIVATE) }
    private val cats= mutableListOf<Category>()
    private val favorites= mutableSetOf<String>()
    private val hiddenCategories= mutableSetOf<String>()
    private val hiddenSites= mutableSetOf<String>()
    private var mobileSiteMode=true
    private var web:WebView?=null
    private var customView:View?=null
    private var customCallback:WebChromeClient.CustomViewCallback?=null
    private var previousOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private val communityBlockedHosts=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private var browserPage:View?=null
    private val browserTabs= mutableListOf<String>()
    private var activeTabIndex=-1
    private var newTabRequested=false
    private var switchingTab=false
    private var blockerAds=true; private var blockerTrackers=true; private var blockerPopups=true
    data class Site(val name:String,val url:String,val hint:String="")
    data class Category(val title:String,val icon:String,val subtitle:String,val colors:IntArray,val sites:MutableList<Site>)
    private val adHosts=setOf("doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com","adnxs.com","popads.net","popcash.net","taboola.com","outbrain.com","adsterra.com","propellerads.com","exoclick.com","trafficjunky.net","adskeeper.co.uk","zedo.com","criteo.com","amazon-adsystem.com","adsrvr.org","adform.net","pubmatic.com","openx.net","casalemedia.com","moatads.com","scorecardresearch.com","adroll.com","adsafeprotected.com","smartadserver.com","yieldmo.com","lijit.com","sharethrough.com","teads.tv","33across.com","media.net","revcontent.com","mgid.com","sovrn.com","bidswitch.net","rubiconproject.com","thetradedesk.com","advertising.com","serving-sys.com","bluekai.com","rlcdn.com","ads-twitter.com","adlightning.com","adserver.com","adservice.io","popunder.net","hilltopads.net","juicyads.com","exdynsrv.com","onclickalgo.com","pushground.com","monetag.com")
    private val trackerHosts=setOf("google-analytics.com","googletagmanager.com","connect.facebook.net","facebook.com/tr","hotjar.com","segment.io","segment.com","mixpanel.com","amplitude.com","clarity.ms","fullstory.com","newrelic.com","branch.io","adjust.com","appsflyer.com","matomo.cloud","quantserve.com","doubleverify.com","demdex.net")
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=bg;window.navigationBarColor=bg;window.decorView.systemUiVisibility=0
        if(android.os.Build.VERSION.SDK_INT>=28){val a=window.attributes;a.layoutInDisplayCutoutMode=android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;window.attributes=a}
        loadData();loadCommunityBlocklist();showHome()
    }
    private fun loadCommunityBlocklist(){
        Thread({
            try{
                val hostStream=try{java.util.zip.GZIPInputStream(assets.open("stevenblack-hosts.txt.gz"))}catch(_:Exception){assets.open("stevenblack-hosts.txt")};hostStream.bufferedReader().useLines { lines ->
                    lines.forEach { raw ->
                        val line=raw.substringBefore("#").trim()
                        if(line.isNotEmpty()){
                            val parts=line.split(Regex("\\s+"))
                            if(parts.size>=2 && (parts[0]=="0.0.0.0" || parts[0]=="127.0.0.1")){
                                parts.drop(1).forEach { domain ->
                                    val host=domain.lowercase().trimEnd('.')
                                    if(host.contains('.') && host!="localhost" && !host.endsWith(".localhost") && !host.endsWith(".local")) communityBlockedHosts.add(host)
                                }
                            }
                        }
                    }
                }
            }catch(_:Exception){ /* Keep the built-in block lists if the optional community list is unavailable. */ }
        },"community-adblock-list").apply{isDaemon=true;start()}
    }
    private fun isCommunityBlocked(host:String):Boolean{
        if(communityBlockedHosts.contains(host))return true
        var suffix=host
        while(suffix.contains('.')){suffix=suffix.substringAfter('.');if(communityBlockedHosts.contains(suffix))return true}
        return false
    }
    private fun d(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun shape(c:IntArray,r:Int=22,stroke:Int=0)=GradientDrawable(GradientDrawable.Orientation.TL_BR,c).apply{cornerRadius=d(r).toFloat();if(stroke!=0)setStroke(d(1),stroke)}
    private fun txt(s:String,z:Float,col:Int=white,b:Boolean=false)=TextView(this).apply{text=s;textSize=z;setTextColor(col);gravity=Gravity.CENTER_VERTICAL;if(b)setTypeface(typeface,Typeface.BOLD)}
    private fun base(p:Int=16)=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(p),d(p),d(p),d(p));setBackgroundColor(bg);fitsSystemWindows=true}
    private fun action(s:String,f:()->Unit)=txt(s,13f,white,true).apply{gravity=Gravity.CENTER;setPadding(d(14),d(10),d(14),d(10));background=shape(accentPalettes[accentIndex],28);setOnClickListener{f()}}
    private fun heading(s:String,more:String?=null,f:(()->Unit)?=null)=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;addView(txt(s,18f,white,true),LinearLayout.LayoutParams(0,d(46),1f));if(more!=null)addView(txt(more,13f,0xFF4AAEFF.toInt(),true).apply{if(f!=null)setOnClickListener{f()}})}
    private fun defaultData(){
        cats.clear()
        fun cat(n:String,i:String,sub:String,c1:Int,c2:Int,vararg sites:Site)=Category(n,i,sub,intArrayOf(c1,c2),sites.toMutableList())
        cats.add(cat("Sports","🏆","Live Scores & More",0xFF087BFF.toInt(),0xFF102E9A.toInt(),Site("Cricbuzz","https://www.cricbuzz.com/","Live cricket scores"),Site("ESPN","https://www.espn.com/","Sports news"),Site("SofaScore","https://www.sofascore.com/","Live scores"),Site("Flashscore","https://www.flashscore.com/","Fast results"),Site("Goal","https://www.goal.com/","Football news"),Site("FIFA","https://www.fifa.com/","World football"),Site("All Football","https://www.allfootballapp.com/","Scores & news"),Site("ICC","https://www.icc-cricket.com/","Cricket")))
        cats.add(cat("Movies","🎬","Watch Online",0xFFB01BFF.toInt(),0xFF4A087E.toInt(),Site("Plex","https://watch.plex.tv/","Free movies & TV"),Site("Tubi","https://tubitv.com/","Free streaming"),Site("Pluto TV","https://pluto.tv/","Live TV"),Site("YouTube","https://m.youtube.com/","Videos"),Site("Internet Archive","https://archive.org/details/feature_films","Public-domain films")))
        cats.add(cat("Music","🎵","Listen Free",0xFF00C86B.toInt(),0xFF006B58.toInt(),Site("Spotify","https://open.spotify.com/","Music & podcasts"),Site("YouTube Music","https://music.youtube.com/","Discover music"),Site("SoundCloud","https://soundcloud.com/","Independent music"),Site("Audiomack","https://audiomack.com/","Stream music"),Site("Bandcamp","https://bandcamp.com/","Discover artists")))
        cats.add(cat("Games","🎮","Play Now",0xFFFF3D9A.toInt(),0xFF850A74.toInt(),Site("Poki","https://poki.com/","Free games"),Site("CrazyGames","https://www.crazygames.com/","Browser games"),Site("Y8","https://www.y8.com/","Play games"),Site("itch.io","https://itch.io/games/free","Indie games")))
        cats.add(cat("Free Live TV","📺","Live channels & news",0xFF00C8DD.toInt(),0xFF075A9B.toInt(),Site("BTV","https://www.btv.gov.bd/","Bangladesh Television"),Site("DW English","https://www.dw.com/en/live-tv/s-100825","World news"),Site("Al Jazeera","https://www.aljazeera.com/live/","Live news"),Site("NASA TV","https://www.nasa.gov/nasatv/","NASA live"),Site("France 24","https://www.france24.com/en/live","World news")))
        cats.add(cat("Internet & Tools","🌐","Browse Web & More",0xFF00A9D8.toInt(),0xFF075078.toInt(),Site("Google","https://www.google.com/","Search"),Site("Wikipedia","https://www.wikipedia.org/","Encyclopedia"),Site("Reddit","https://www.reddit.com/","Communities"),Site("ChatGPT","https://chatgpt.com/","AI assistant"),Site("Translate","https://translate.google.com/","Translator"),Site("Gmail","https://mail.google.com/","Email")))
    }
    private fun loadData(){
        defaultData()
        try{val a=JSONArray(prefs.getString("custom_categories","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);val ss=mutableListOf<Site>();val sa=o.getJSONArray("sites");for(j in 0 until sa.length()){val s=sa.getJSONObject(j);ss.add(Site(s.getString("name"),s.getString("url"),s.optString("hint",""))) };cats.add(Category(o.getString("title"),o.optString("icon","🌟"),o.optString("subtitle","Custom sites"),intArrayOf(0xFF5726B8.toInt(),0xFF173B80.toInt()),ss))}}catch(_:Exception){}
        try{val a=JSONArray(prefs.getString("favorites","[]"));for(i in 0 until a.length())favorites.add(a.getString(i))}catch(_:Exception){}
        try{val a=JSONArray(prefs.getString("hidden_categories","[]"));for(i in 0 until a.length())hiddenCategories.add(a.getString(i))}catch(_:Exception){}
        try{val a=JSONArray(prefs.getString("hidden_sites","[]"));for(i in 0 until a.length())hiddenSites.add(a.getString(i))}catch(_:Exception){}
        mobileSiteMode=prefs.getBoolean("mobile_site_mode",true)
        browserTabs.clear();activeTabIndex=-1
        blockerAds=prefs.getBoolean("ads",true);blockerTrackers=prefs.getBoolean("trackers",true);blockerPopups=prefs.getBoolean("popups",true);accentIndex=prefs.getInt("accent_index",0).coerceIn(0,accentPalettes.lastIndex)
    }
    private fun saveCustom(){val a=JSONArray();cats.drop(6).forEach{c->val o=JSONObject().put("title",c.title).put("icon",c.icon).put("subtitle",c.subtitle);val ss=JSONArray();c.sites.forEach{s->ss.put(JSONObject().put("name",s.name).put("url",s.url).put("hint",s.hint))};o.put("sites",ss);a.put(o)};prefs.edit().putString("custom_categories",a.toString()).apply()}
    private fun saveFavorites(){val a=JSONArray();favorites.forEach{a.put(it)};prefs.edit().putString("favorites",a.toString()).apply()}
    private fun saveHiddenItems(){val c=JSONArray();hiddenCategories.forEach{c.put(it)};val w=JSONArray();hiddenSites.forEach{w.put(it)};prefs.edit().putString("hidden_categories",c.toString()).putString("hidden_sites",w.toString()).apply()}
    private fun siteKey(category:Category,site:Site)=category.title+"|"+site.url
    private fun isCustomCategory(category:Category)=category.title !in listOf("Sports","Movies","Music","Games","Free Live TV","Internet & Tools")
    private fun saveTabs(){val a=JSONArray();browserTabs.forEach{a.put(it)};prefs.edit().putString("browser_tabs",a.toString()).putInt("active_tab",activeTabIndex).apply()}
    private fun nav(selected:String)=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF09090D.toInt(),0xFF000000.toInt()),24,0xFF24242C.toInt());listOf("⌂" to "Home","🌐" to "Internet & Tools","☆" to "Favorites","☰" to "More").forEach{(ic,n)->val c=if(n==selected)0xFFD04BFF.toInt() else muted;val item=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(0,d(7),0,d(7));addView(txt(ic,if(n=="Internet & Tools")20f else 22f,c,true).apply{gravity=Gravity.CENTER});addView(txt(n,9f,c,true).apply{gravity=Gravity.CENTER});setOnClickListener{when(n){"Home"->showHome();"Internet & Tools"->showCategory(cats.firstOrNull{it.title=="Internet & Tools"}?:cats.first());"Favorites"->showFavorites();else->showMore()}}};addView(item,LinearLayout.LayoutParams(0,d(60),1f))}}
    private fun top(title:String,back:()->Unit)=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;addView(txt("‹",34f).apply{setPadding(0,0,d(15),0);setOnClickListener{back()}});addView(txt(title,20f,white,true),LinearLayout.LayoutParams(0,d(52),1f));addView(txt("⌕",25f).apply{setOnClickListener{showSearch()}})}
    private fun showHome(){destroyWeb();val p=base();val sc=ScrollView(this);val b=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val h=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,d(5),0,d(14))};h.addView(txt("▶",37f,0xFF36B9FF.toInt(),true).apply{setPadding(0,0,d(10),0)})
        val brand=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(txt("ALL IN ONE",25f,white,true));addView(txt("Browse  •  Watch  •  Play  •  Enjoy",12f,muted))};h.addView(brand,LinearLayout.LayoutParams(0,-2,1f));h.addView(txt("⚙",24f).apply{gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF182B55.toInt(),0xFF24154E.toInt()),28);setPadding(d(13),d(9),d(13),d(9));setOnClickListener{showMore()}});b.addView(h)
        val sr=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;background=shape(intArrayOf(0xFF15151B.toInt(),0xFF08080B.toInt()),25,0xFF292933.toInt());setPadding(d(14),0,d(10),0)};sr.addView(txt("⌕",28f,0xFFB7C5FF.toInt()))
        val input=EditText(this).apply{hint="Search anything or enter website address";setHintTextColor(muted);setTextColor(white);textSize=14f;setSingleLine(true);imeOptions=EditorInfo.IME_ACTION_GO;setBackgroundColor(Color.TRANSPARENT);setOnEditorActionListener{_,_,_->openUrl(text.toString());true}};sr.addView(input,LinearLayout.LayoutParams(0,d(54),1f));sr.addView(action("➜"){openUrl(input.text.toString())});b.addView(sr)
        val quickTools=GridLayout(this).apply{columnCount=2}
        listOf(Triple("📄","PDF Tools","Merge, edit and protect PDFs"),Triple("🖼️","Image Tools","Resize, crop and enhance images")).forEach{item->
            val tile=LinearLayout(this).apply{
                orientation=LinearLayout.VERTICAL;setPadding(d(16),d(15),d(12),d(14))
                background=shape(intArrayOf(0xFF17171D.toInt(),0xFF09090C.toInt()),20,0xFF292933.toInt())
                addView(txt(item.first,27f))
                addView(txt(item.second,15f,white,true).apply{setPadding(0,d(7),0,d(3))})
                addView(txt(item.third,10f,muted))
                setOnClickListener{startActivity(android.content.Intent(this@MainActivity,ToolsActivity::class.java).putExtra("tool_category",item.second))}
            }
            quickTools.addView(tile,GridLayout.LayoutParams().apply{width=0;height=d(112);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);setMargins(d(4),d(6),d(4),d(10))})
        }
        b.addView(quickTools)
                 b.addView(heading("Explore Categories"))
         val categoryGrid=GridLayout(this).apply{columnCount=2}
         cats.filterNot{hiddenCategories.contains(it.title)}.forEach{category->
             val tile=LinearLayout(this).apply{
                 orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(d(13),d(13),d(10),d(13))
                 background=shape(intArrayOf(0xFF15151C.toInt(),0xFF08080B.toInt()),19,0xFF282832.toInt())
                 addView(txt(category.icon,27f))
                 val info=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(d(10),0,0,0);addView(txt(category.title,14f,white,true));addView(txt("${category.sites.size} sites",10f,muted))}
                 addView(info,LinearLayout.LayoutParams(0,-2,1f))
                 setOnClickListener{showCategory(category)};setOnLongClickListener{categoryOptions(category);true}
             }
             categoryGrid.addView(tile,GridLayout.LayoutParams().apply{width=0;height=d(78);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);setMargins(d(4),d(5),d(4),d(5))})
         }
         b.addView(categoryGrid)
sc.addView(b);p.addView(sc,LinearLayout.LayoutParams(-1,0,1f));p.addView(nav("Home"));setContentView(p)
    }
    private fun showCategories(){val p=base();p.addView(top("All Categories"){showHome()});val sc=ScrollView(this);val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};cats.filterNot{hiddenCategories.contains(it.title)}.forEach{c->val card=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(d(17),d(16),d(14),d(16));background=shape(c.colors,20);addView(txt(c.icon,29f));val t=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(d(12),0,0,0);addView(txt(c.title,17f,white,true));addView(txt("${c.sites.size} websites • ${c.subtitle}",11f,0xFFE0E6FF.toInt()))};addView(t,LinearLayout.LayoutParams(0,-2,1f));addView(txt("›",25f));setOnClickListener{showCategory(c)};setOnLongClickListener{categoryOptions(c);true}};list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=d(12)})};sc.addView(list);p.addView(sc,LinearLayout.LayoutParams(-1,0,1f));p.addView(action("＋ Add Category"){addCategoryDialog()});p.addView(nav("Categories"));setContentView(p)}
    private fun showCategory(c:Category){val p=base();p.addView(top(c.icon+"  "+c.title){showCategories()});val sc=ScrollView(this);val b=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};val hero=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(20),d(19),d(20),d(19));background=shape(c.colors,23);addView(txt(c.title,23f,white,true));addView(txt(c.subtitle+" • "+c.sites.size+" websites",13f,0xFFE4E8FF.toInt()))};b.addView(hero);b.addView(heading("Explore "+c.title+" Sites"));val grid=GridLayout(this).apply{columnCount=2};c.sites.filterNot{hiddenSites.contains(siteKey(c,it))}.forEach{s->val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(10),d(8),d(9),d(8));background=shape(intArrayOf(0xFF243A78.toInt(),0xFF111B3A.toInt()),16);addView(txt(s.name.take(1).uppercase(),20f,0xFF8CC8FF.toInt(),true));addView(txt(s.name,13f,white,true));addView(txt(s.hint,9f,muted));setOnClickListener{openUrl(s.url)};setOnLongClickListener{siteOptions(c,s);true}};grid.addView(card,GridLayout.LayoutParams().apply{width=0;height=d(84);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);setMargins(d(3),d(4),d(3),d(4))})};b.addView(grid);sc.addView(b);p.addView(sc,LinearLayout.LayoutParams(-1,0,1f));p.addView(action("＋ Add Website"){addSiteDialog(c)});p.addView(nav("Internet & Tools"));setContentView(p)}
    private fun addCategoryDialog(){val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(20),d(8),d(20),0)};val name=EditText(this).apply{hint="Category name"};val icon=EditText(this).apply{hint="Icon / emoji (e.g. 🌟)"};box.addView(name);box.addView(icon);AlertDialog.Builder(this).setTitle("Add Category").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Add"){_,_->val n=name.text.toString().trim();if(n.isNotEmpty()){cats.add(Category(n,icon.text.toString().ifBlank{"🌟"},"Your custom sites",intArrayOf(0xFF5726B8.toInt(),0xFF173B80.toInt()),mutableListOf()));saveCustom();showCategories()}}.show()}
    private fun addSiteDialog(c:Category){val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(20),d(8),d(20),0)};val name=EditText(this).apply{hint="Website name"};val url=EditText(this).apply{hint="Website URL (https://...)"};val note=EditText(this).apply{hint="Short description (optional)"};box.addView(name);box.addView(url);box.addView(note);AlertDialog.Builder(this).setTitle("Add Website to "+c.title).setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->val n=name.text.toString().trim();val u=normalize(url.text.toString());if(n.isNotEmpty()&&u.startsWith("http")){c.sites.add(Site(n,u,note.text.toString()));saveCustom();showCategory(c)}else Toast.makeText(this,"Enter a valid name and URL",Toast.LENGTH_SHORT).show()}.show()}
    private fun siteOptions(c:Category,s:Site){
        val options=mutableListOf(if(favorites.contains(s.url)) "Remove from Favorites" else "Add to Favorites","Open Website")
        if(isCustomCategory(c))options.add("Edit Website")
        options.add("Delete Website Shortcut")
        AlertDialog.Builder(this).setTitle(s.name).setItems(options.toTypedArray()){_,which->
            when(options[which]){
                "Add to Favorites"->{favorites.add(s.url);saveFavorites();Toast.makeText(this,"Added to Favorites",Toast.LENGTH_SHORT).show()}
                "Remove from Favorites"->{favorites.remove(s.url);saveFavorites();Toast.makeText(this,"Removed from Favorites",Toast.LENGTH_SHORT).show()}
                "Open Website"->openUrl(s.url)
                "Edit Website"->editSiteDialog(c,s)
                "Delete Website Shortcut"->AlertDialog.Builder(this).setMessage("Remove ${s.name} from ${c.title}?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->
                    if(isCustomCategory(c)){c.sites.remove(s);saveCustom()}else hiddenSites.add(siteKey(c,s))
                    favorites.remove(s.url);saveFavorites();saveHiddenItems();showCategory(c)
                }.show()
            }
        }.show()
    }
    private fun categoryOptions(c:Category){
        AlertDialog.Builder(this).setTitle(c.title).setItems(arrayOf("Open Category","Delete Category")){_,which->
            if(which==0)showCategory(c) else AlertDialog.Builder(this).setMessage("Remove ${c.title} and its category tile?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->
                if(isCustomCategory(c)){cats.remove(c);saveCustom()}else hiddenCategories.add(c.title)
                saveHiddenItems();showHome()
            }.show()
        }.show()
    }
    private fun editSiteDialog(c:Category,site:Site){
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(20),d(8),d(20),0)}
        val name=EditText(this).apply{hint="Website name";setText(site.name)}
        val url=EditText(this).apply{hint="Website URL";setText(site.url)}
        val note=EditText(this).apply{hint="Description";setText(site.hint)}
        box.addView(name);box.addView(url);box.addView(note)
        AlertDialog.Builder(this).setTitle("Edit Website").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->
            val n=name.text.toString().trim();val u=normalize(url.text.toString())
            if(n.isNotEmpty()&&u.startsWith("http")){
                val oldUrl=site.url
                val index=c.sites.indexOf(site)
                if(index>=0)c.sites[index]=Site(n,u,note.text.toString())
                if(favorites.remove(oldUrl))favorites.add(u)
                saveCustom();saveFavorites();showCategory(c)
            }else Toast.makeText(this,"Enter a valid name and URL",Toast.LENGTH_SHORT).show()
        }.show()
    }
    private fun showFavorites(){val p=base();p.addView(top("Favorites"){showHome()});val sc=ScrollView(this);val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};val sites=cats.flatMap{it.sites}.filter{favorites.contains(it.url)};if(sites.isEmpty()){val empty=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(d(20),d(35),d(20),d(35));addView(txt("☆",48f,0xFFB34BFF.toInt()).apply{gravity=Gravity.CENTER});addView(txt("No favorites yet",18f,white,true).apply{gravity=Gravity.CENTER});addView(txt("Long-press any website tile and choose Add to Favorites.",12f,muted).apply{gravity=Gravity.CENTER})};list.addView(empty)}else sites.forEach{s->val r=txt("☆   "+s.name+"\n      "+s.url,14f,white,true).apply{setPadding(d(14),d(15),d(14),d(15));background=shape(intArrayOf(0xFF1C2853.toInt(),0xFF11182F.toInt()),18);setOnClickListener{openUrl(s.url)};setOnLongClickListener{favorites.remove(s.url);saveFavorites();showFavorites();true}};list.addView(r,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=d(9)})};sc.addView(list);p.addView(sc,LinearLayout.LayoutParams(-1,0,1f));p.addView(nav("Favorites"));setContentView(p)}
    private fun showMore(){val p=base();p.addView(top("More & Settings"){showHome()});val sc=ScrollView(this);val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        fun row(title:String,desc:String,run:()->Unit){val box=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(d(15),d(13),d(15),d(13));background=shape(intArrayOf(0xFF1C2853.toInt(),0xFF11182F.toInt()),18);addView(txt(title,15f,white,true));addView(txt(desc,11f,muted));setOnClickListener{run()}};list.addView(box,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=d(9)})}
row("＋ Add Category","Create your own category"){addCategoryDialog()};row("＋ Add Website","Add a website to an existing category"){chooseCategoryDialog()};row("🎨 Accent Color","Change the app action-button color"){chooseAccentDialog()}
row("🛡 Ad Blocker: ${if(blockerAds)"ON" else "OFF"}","Block common advertising domains"){blockerAds=!blockerAds;prefs.edit().putBoolean("ads",blockerAds).apply();showMore()};row("◈ Tracker Blocker: ${if(blockerTrackers)"ON" else "OFF"}","Block common analytics and tracking domains"){blockerTrackers=!blockerTrackers;prefs.edit().putBoolean("trackers",blockerTrackers).apply();showMore()};row("▣ Popup Blocker: ${if(blockerPopups)"ON" else "OFF"}","Prevent pop-up windows and new-window scripts"){blockerPopups=!blockerPopups;prefs.edit().putBoolean("popups",blockerPopups).apply();showMore()};row("🕶 Incognito Browser","Every browser session is private and is cleared when you leave"){openUrl("https://www.google.com")};row("Clear browsing data","Clear cookies, cache and website storage now"){clearData();Toast.makeText(this,"Browsing data cleared",Toast.LENGTH_SHORT).show()};row("About All in One","Lightweight entertainment browser"){AlertDialog.Builder(this).setMessage("All in One • Browse, Watch, Play and Enjoy. Ad filtering uses built-in rules plus StevenBlack Unified Hosts (MIT): github.com/StevenBlack/hosts").setPositiveButton("OK",null).show()}
        sc.addView(list);p.addView(sc,LinearLayout.LayoutParams(-1,0,1f));p.addView(nav("More"));setContentView(p)}
    private fun chooseAccentDialog(){
        val names=arrayOf("Purple Dream","Ocean Blue","Emerald Green","Sunset Orange","Rose Pink")
        AlertDialog.Builder(this).setTitle("Choose Accent Color").setSingleChoiceItems(names,accentIndex){dialog,index->
            accentIndex=index;prefs.edit().putInt("accent_index",index).apply();dialog.dismiss();showMore()
        }.setNegativeButton("Cancel",null).show()
    }
    private fun chooseCategoryDialog(){AlertDialog.Builder(this).setTitle("Choose Category").setItems(cats.map{it.title}.toTypedArray()){_,i->addSiteDialog(cats[i])}.show()}
    private fun normalize(v:String):String{val x=v.trim();return if(x.startsWith("https://")||x.startsWith("http://"))x else if(x.contains(".")&&!x.contains(" "))"https://"+x else "https://www.google.com/search?q="+android.net.Uri.encode(x)}
    private fun showSearch(){newTabRequested=true;val p=base();p.addView(top("Search the Web"){showHome()});val i=EditText(this).apply{hint="Search Google or enter URL";setHintTextColor(muted);setTextColor(white);setSingleLine(true);imeOptions=EditorInfo.IME_ACTION_GO;setBackground(shape(intArrayOf(0xFF1D254A.toInt(),0xFF121A35.toInt()),20));setPadding(d(15),d(12),d(15),d(12));setOnEditorActionListener{_,_,_->openUrl(text.toString());true}};p.addView(i);p.addView(action("Search Google  ›"){openUrl(i.text.toString())});setContentView(p)}
    private fun openUrl(raw:String){val url=normalize(raw);if(url=="https://www.google.com/search?q=")return
        browserTabs.clear();browserTabs.add(url);activeTabIndex=0;newTabRequested=false
        web?.apply{stopLoading();loadUrl("about:blank");clearHistory();removeAllViews();destroy()};web=null
        val p=base(9);val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL};listOf("‹","⌂","↻","☆","×").forEachIndexed{idx,ic->val v=txt(ic,22f,white,true).apply{gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF1D2853.toInt(),0xFF151A35.toInt()),14);setPadding(d(12),d(8),d(12),d(8));setOnClickListener{when(idx){0->if(web?.canGoBack()==true)web?.goBack()else showHome();1->showHome();2->web?.reload();3->bookmarkCurrentPage();4->showHome()}}};bar.addView(v,LinearLayout.LayoutParams(0,d(42),1f).apply{setMargins(d(2),0,d(2),0)}) };p.addView(bar)
        val address=EditText(this).apply{setText(url);setTextColor(white);textSize=13f;setSingleLine(true);imeOptions=EditorInfo.IME_ACTION_GO;setBackground(shape(intArrayOf(0xFF1D254A.toInt(),0xFF121A35.toInt()),18));setPadding(d(13),d(7),d(13),d(7));setOnEditorActionListener{_,_,_->web?.loadUrl(normalize(text.toString()));true}};val mobileToggle=txt(if(mobileSiteMode)"📱 Mobile" else "🖥 Desktop",11f,white,true).apply{gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF26335D.toInt(),0xFF18213F.toInt()),14);setPadding(d(9),d(7),d(9),d(7));setOnClickListener{mobileSiteMode=!mobileSiteMode;prefs.edit().putBoolean("mobile_site_mode",mobileSiteMode).apply();val current=web?.url?:url;openUrl(current)}}
        val addressRow=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;addView(address,LinearLayout.LayoutParams(0,d(46),1f));addView(mobileToggle,LinearLayout.LayoutParams(-2,d(46)).apply{leftMargin=d(6)})}
        p.addView(addressRow,LinearLayout.LayoutParams(-1,d(46)).apply{topMargin=d(7)})
        var zoomPercent=prefs.getInt("website_zoom",100).coerceIn(50,200)
        lateinit var zoomLabel:TextView
        val zoomRow=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL
            val minus=action("−"){val next=(zoomPercent*0.9f).toInt().coerceAtLeast(50);if(next<zoomPercent){web?.zoomBy(next.toFloat()/zoomPercent);zoomPercent=next};zoomLabel.text="$zoomPercent%";prefs.edit().putInt("website_zoom",zoomPercent).apply()}
            zoomLabel=txt("$zoomPercent%",12f,white,true).apply{gravity=Gravity.CENTER}
            val plus=action("+"){val next=(zoomPercent*1.1f).toInt().coerceAtMost(200);if(next>zoomPercent){web?.zoomBy(next.toFloat()/zoomPercent);zoomPercent=next};zoomLabel.text="$zoomPercent%";prefs.edit().putInt("website_zoom",zoomPercent).apply()}
            val reset=txt("Reset",11f,0xFFB7C5FF.toInt(),true).apply{gravity=Gravity.CENTER;setPadding(d(12),d(8),d(12),d(8));setOnClickListener{web?.zoomBy(if(zoomPercent>0)100f/zoomPercent else 1f);zoomPercent=100;zoomLabel.text="100%";prefs.edit().putInt("website_zoom",100).apply()}}
            addView(minus,LinearLayout.LayoutParams(d(48),d(34)))
            addView(zoomLabel,LinearLayout.LayoutParams(0,d(34),1f))
            addView(plus,LinearLayout.LayoutParams(d(48),d(34)))
            addView(reset,LinearLayout.LayoutParams(d(62),d(34)))
        }
        p.addView(zoomRow,LinearLayout.LayoutParams(-1,d(38)).apply{topMargin=d(4)})
        web=WebView(this).apply{setInitialScale(zoomPercent);setBackgroundColor(bg);setDownloadListener{downloadUrl,userAgent,contentDisposition,mimeType,_->try{val request=DownloadManager.Request(android.net.Uri.parse(downloadUrl));request.setTitle(android.webkit.URLUtil.guessFileName(downloadUrl,contentDisposition,mimeType));request.setDescription("Downloading with All in One");request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);request.setDestinationInExternalFilesDir(this@MainActivity,android.os.Environment.DIRECTORY_DOWNLOADS,android.webkit.URLUtil.guessFileName(downloadUrl,contentDisposition,mimeType));if(!userAgent.isNullOrBlank())request.addRequestHeader("User-Agent",userAgent);val manager=getSystemService(DOWNLOAD_SERVICE) as DownloadManager;manager.enqueue(request);Toast.makeText(this@MainActivity,"Download started",Toast.LENGTH_SHORT).show()}catch(e:Exception){Toast.makeText(this@MainActivity,"Download failed: ${e.message}",Toast.LENGTH_LONG).show()}};settings.javaScriptEnabled=true;settings.domStorageEnabled=true;settings.useWideViewPort=true;settings.loadWithOverviewMode=!mobileSiteMode;settings.setSupportZoom(true);settings.builtInZoomControls=true;settings.displayZoomControls=false;settings.userAgentString=if(mobileSiteMode) WebSettings.getDefaultUserAgent(this@MainActivity) else WebSettings.getDefaultUserAgent(this@MainActivity).replace(Regex("\\s\\(Linux; Android[^)]*\\)"), " (X11; Linux x86_64)").replace(" Mobile", "").replace("; wv", "");settings.databaseEnabled=false;settings.cacheMode=WebSettings.LOAD_DEFAULT;settings.loadsImagesAutomatically=true;settings.blockNetworkImage=false;settings.javaScriptCanOpenWindowsAutomatically=false;settings.setSupportMultipleWindows(!blockerPopups);settings.javaScriptCanOpenWindowsAutomatically=!blockerPopups;settings.saveFormData=false;settings.mediaPlaybackRequiresUserGesture=true;settings.allowFileAccess=false;settings.allowContentAccess=false;settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptThirdPartyCookies(this,false)
            webViewClient=object:WebViewClient(){override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest):Boolean{address.setText(r.url.toString());return false};override fun onPageFinished(v:WebView,u:String){address.setText(u)}
                override fun shouldInterceptRequest(v:WebView,request:WebResourceRequest):WebResourceResponse?{val host=request.url.host?.lowercase()?.trimEnd('.')?:return null;val communityBlocked=blockerAds&&isCommunityBlocked(host);val blockedAd=blockerAds&&(communityBlocked||adHosts.any{host==it||host.endsWith("."+it)}||host.startsWith("ads.")||host.startsWith("adserver."));val blockedTracker=blockerTrackers&&trackerHosts.any{host==it||host.endsWith("."+it)};if(blockedAd||blockedTracker)return WebResourceResponse("text/plain","utf-8",java.io.ByteArrayInputStream(ByteArray(0)));return null}}
            webChromeClient=object:WebChromeClient(){override fun onShowCustomView(view:View,callback:CustomViewCallback){if(customView!=null){callback.onCustomViewHidden();return};previousOrientation=requestedOrientation;customView=view;customCallback=callback;this@MainActivity.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;this@MainActivity.window.decorView.systemUiVisibility=(View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE);this@MainActivity.setContentView(view)}
                override fun onHideCustomView(){exitVideoFullscreen()}
                override fun onCreateWindow(view:WebView?,isDialog:Boolean,isUserGesture:Boolean,resultMsg:android.os.Message?):Boolean{if(blockerPopups)return false;return false}}
            loadUrl(url)}
        p.addView(web,LinearLayout.LayoutParams(-1,0,1f));p.addView(txt("🕶 INCOGNITO • No browsing history saved • Site data cleared on exit",10f,0xFFB7A0FF.toInt(),true).apply{gravity=Gravity.CENTER});browserPage=p;setContentView(p)
    }

    private fun recordHistory(url:String,title:String){
        if(!url.startsWith("http://")&&!url.startsWith("https://"))return
        try{
            val old=JSONArray(prefs.getString("history","[]"))
            val next=JSONArray()
            next.put(JSONObject().put("url",url).put("title",title).put("time",System.currentTimeMillis()))
            for(i in 0 until old.length()){
                val item=old.optJSONObject(i)?:continue
                if(item.optString("url")!=url&&next.length()<300)next.put(item)
            }
            prefs.edit().putString("history",next.toString()).apply()
        }catch(_:Exception){}
    }
    private fun bookmarkCurrentPage(){
        val url=web?.url?:return
        if(!url.startsWith("http"))return
        favorites.add(url);saveFavorites()
        Toast.makeText(this,"Added to Favorites",Toast.LENGTH_SHORT).show()
    }
    private fun showHistory(){
        val page=base();page.addView(top("Browsing History"){showMore()})
        val sc=ScrollView(this);val items=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val history=try{JSONArray(prefs.getString("history","[]"))}catch(_:Exception){JSONArray()}
        if(history.length()==0)items.addView(txt("No browsing history yet",13f,muted))
        for(i in 0 until history.length()){
            val item=history.optJSONObject(i)?:continue
            val url=item.optString("url");val title=item.optString("title").ifBlank{url}
            val row=LinearLayout(this).apply{
                orientation=LinearLayout.VERTICAL;setPadding(d(13),d(12),d(13),d(12))
                background=shape(intArrayOf(0xFF1C2853.toInt(),0xFF11182F.toInt()),16)
                addView(txt(title,14f,white,true));addView(txt(url,10f,muted))
                setOnClickListener{openUrl(url)}
                setOnLongClickListener{AlertDialog.Builder(this@MainActivity).setItems(arrayOf("Open","Add to Favorites","Remove from history")){_,choice->when(choice){0->openUrl(url);1->{favorites.add(url);saveFavorites()};2->{removeHistory(url);showHistory()}}}.show();true}
            }
            items.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=d(8)})
        }
        sc.addView(items);page.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
        page.addView(action("Clear History"){prefs.edit().remove("history").apply();showHistory()})
        setContentView(page)
    }
    private fun removeHistory(url:String){
        try{val old=JSONArray(prefs.getString("history","[]"));val next=JSONArray();for(i in 0 until old.length()){val item=old.optJSONObject(i)?:continue;if(item.optString("url")!=url)next.put(item)};prefs.edit().putString("history",next.toString()).apply()}catch(_:Exception){}
    }
    private fun showTabManager(){
        if(browserTabs.isEmpty())return
        val labels=browserTabs.mapIndexed{index,url->(index+1).toString()+". "+url.take(52)}
        AlertDialog.Builder(this).setTitle("Open Tab ("+browserTabs.size+")")
            .setItems(labels.toTypedArray()){_,index->if(index in browserTabs.indices){activeTabIndex=index;saveTabs();switchingTab=true;openUrl(browserTabs[index]);switchingTab=false}}
            .setNegativeButton("Close",null).show()
    }
    private fun closeCurrentTab(){
        if(activeTabIndex !in browserTabs.indices){showHome();return}
        browserTabs.removeAt(activeTabIndex)
        activeTabIndex=activeTabIndex.coerceAtMost(browserTabs.lastIndex)
        saveTabs()
        if(browserTabs.isEmpty()){activeTabIndex=-1;newTabRequested=false;showHome()}
        else{activeTabIndex=activeTabIndex.coerceAtMost(browserTabs.lastIndex);switchingTab=true;openUrl(browserTabs[activeTabIndex]);switchingTab=false}
    }
    private fun clearSiteData(){web?.apply{stopLoading();clearHistory();clearCache(true)};CookieManager.getInstance().removeAllCookies(null);CookieManager.getInstance().flush();WebStorage.getInstance().deleteAllData()}
    private fun clearData(){clearSiteData();prefs.edit().remove("history").apply()}
    private fun destroyWeb(){if(customView!=null){customCallback?.onCustomViewHidden();customView=null;customCallback=null};web?.apply{stopLoading();loadUrl("about:blank");clearHistory();clearCache(true);removeAllViews();destroy()};web=null;clearSiteData()}
        override fun onResume(){super.onResume()}
    override fun onStop(){super.onStop();destroyWeb()}
    override fun onDestroy(){destroyWeb();super.onDestroy()}
    private fun exitVideoFullscreen(){window.decorView.systemUiVisibility=0;customView=null;customCallback?.onCustomViewHidden();customCallback=null;requestedOrientation=previousOrientation;browserPage?.let{setContentView(it)}}
    @Deprecated("Deprecated in Java") override fun onBackPressed(){if(customView!=null)exitVideoFullscreen()else if(web?.canGoBack()==true)web?.goBack()else showHome()}
}