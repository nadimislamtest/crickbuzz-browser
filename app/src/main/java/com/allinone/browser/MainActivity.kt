package com.allinone.browser

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private var web: WebView? = null
    private lateinit var root: LinearLayout
    private val bg = 0xFF07091B.toInt()
    private val muted = 0xFFA9B4DC.toInt()
    private val white = Color.WHITE
    data class Site(val name:String,val url:String,val hint:String="")
    data class Category(val title:String,val icon:String,val subtitle:String,val colors:IntArray,val sites:List<Site>)
    private val cats = listOf(
        Category("Sports","🏆","Live Scores & More",intArrayOf(0xFF087BFF.toInt(),0xFF102E9A.toInt()),listOf(
            Site("Cricbuzz","https://www.cricbuzz.com/","Live cricket scores"),Site("ESPN","https://www.espn.com/","Sports news"),Site("SofaScore","https://www.sofascore.com/","Live scores"),Site("Flashscore","https://www.flashscore.com/","Fast results"),Site("Goal","https://www.goal.com/","Football news"),Site("FIFA","https://www.fifa.com/","World football"),Site("All Football","https://www.allfootballapp.com/","Scores & news"),Site("ICC","https://www.icc-cricket.com/","Cricket")
        )),
        Category("Movies","🎬","Watch Online",intArrayOf(0xFFB01BFF.toInt(),0xFF4A087E.toInt()),listOf(
            Site("Plex","https://watch.plex.tv/","Free movies & TV"),Site("Tubi","https://tubitv.com/","Free streaming"),Site("Pluto TV","https://pluto.tv/","Live TV"),Site("YouTube","https://m.youtube.com/","Videos"),Site("Internet Archive","https://archive.org/details/feature_films","Public-domain films")
        )),
        Category("Music","🎵","Listen Free",intArrayOf(0xFF00C86B.toInt(),0xFF006B58.toInt()),listOf(
            Site("Spotify","https://open.spotify.com/","Music & podcasts"),Site("YouTube Music","https://music.youtube.com/","Discover music"),Site("SoundCloud","https://soundcloud.com/","Independent music"),Site("Audiomack","https://audiomack.com/","Stream music"),Site("Bandcamp","https://bandcamp.com/","Discover artists")
        )),
        Category("Games","🎮","Play Now",intArrayOf(0xFFFF3D9A.toInt(),0xFF850A74.toInt()),listOf(
            Site("Poki","https://poki.com/","Free games"),Site("CrazyGames","https://www.crazygames.com/","Browser games"),Site("Y8","https://www.y8.com/","Play games"),Site("itch.io","https://itch.io/games/free","Indie games")
        )),
        Category("Free Live TV","📺","Live channels & news",intArrayOf(0xFF00C8DD.toInt(),0xFF075A9B.toInt()),listOf(
            Site("BTV","https://www.btv.gov.bd/","Bangladesh Television"),Site("DW English","https://www.dw.com/en/live-tv/s-100825","World news"),Site("Al Jazeera","https://www.aljazeera.com/live/","Live news"),Site("NASA TV","https://www.nasa.gov/nasatv/","NASA live"),Site("France 24","https://www.france24.com/en/live","World news")
        )),
        Category("Internet & Tools","🌐","Browse Web & More",intArrayOf(0xFF00A9D8.toInt(),0xFF075078.toInt()),listOf(
            Site("Google","https://www.google.com/","Search"),Site("Wikipedia","https://www.wikipedia.org/","Encyclopedia"),Site("Reddit","https://www.reddit.com/","Communities"),Site("ChatGPT","https://chatgpt.com/","AI assistant"),Site("Translate","https://translate.google.com/","Translator"),Site("Gmail","https://mail.google.com/","Email")
        ))
    )
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=bg;window.navigationBarColor=bg;showHome()}
    private fun d(v:Int)= (v*resources.displayMetrics.density).toInt()
    private fun shape(colors:IntArray,r:Int=22,stroke:Int=0)=GradientDrawable(GradientDrawable.Orientation.TL_BR,colors).apply{cornerRadius=d(r).toFloat();if(stroke!=0)setStroke(d(1),stroke)}
    private fun txt(s:String,size:Float,color:Int=white,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);gravity=Gravity.CENTER_VERTICAL;if(bold)setTypeface(typeface,Typeface.BOLD)}
    private fun base(p:Int=16)=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(p),d(p),d(p),d(p));setBackgroundColor(bg)}
    private fun action(s:String,run:()->Unit)=txt(s,14f,white,true).apply{gravity=Gravity.CENTER;setPadding(d(17),d(10),d(17),d(10));background=shape(intArrayOf(0xFF7023F4.toInt(),0xFFB32DFF.toInt()),30);setOnClickListener{run()}}
    private fun heading(s:String,more:String?=null,run:(()->Unit)?=null)=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;addView(txt(s,19f,white,true),LinearLayout.LayoutParams(0,d(48),1f));if(more!=null)addView(txt(more,13f,0xFF4AAEFF.toInt(),true).apply{if(run!=null)setOnClickListener{run()}})}
    private fun showHome(){
        destroyWeb()
        val page=base(16);val scroll=ScrollView(this);val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val header=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,d(5),0,d(14))}
        header.addView(txt("▶",37f,0xFF36B9FF.toInt(),true).apply{setPadding(0,0,d(10),0)})
        val brand=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(txt("ALL IN ONE",25f,white,true));addView(txt("Browse  •  Watch  •  Play  •  Enjoy",12f,muted))}
        header.addView(brand,LinearLayout.LayoutParams(0,-2,1f))
        header.addView(txt("⚙",24f).apply{gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF182B55.toInt(),0xFF24154E.toInt()),28,0xFF354F91.toInt());setPadding(d(13),d(9),d(13),d(9));setOnClickListener{showMore()}})
        body.addView(header)
        val sr=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;background=shape(intArrayOf(0xFF1C254A.toInt(),0xFF151A36.toInt()),25,0xFF343C79.toInt());setPadding(d(14),0,d(10),0)}
        sr.addView(txt("⌕",28f,0xFFB7C5FF.toInt()))
        val input=EditText(this).apply{hint="Search anything or enter website address";setHintTextColor(muted);setTextColor(white);textSize=14f;setSingleLine(true);imeOptions=EditorInfo.IME_ACTION_GO;inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI;setBackgroundColor(Color.TRANSPARENT);setOnEditorActionListener{_,_,_->openUrl(text.toString());true}}
        sr.addView(input,LinearLayout.LayoutParams(0,d(54),1f));sr.addView(action("➜"){openUrl(input.text.toString())});body.addView(sr)
        val hero=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(21),d(18),d(18),d(18));background=shape(intArrayOf(0xFF24105A.toInt(),0xFF111D50.toInt(),0xFF062B54.toInt()),26,0xFF692DFF.toInt())}
        hero.addView(txt("YOUR ULTIMATE",20f,white,true));hero.addView(txt("ENTERTAINMENT HUB",22f,0xFF58C7FF.toInt(),true));hero.addView(txt("All your favorite sites in one place",13f,0xFFD3D9FF.toInt()))
        val ex=LinearLayout.LayoutParams(-2,-2);ex.topMargin=d(12);hero.addView(action("Explore Now   ›"){showCategory(cats[0])},ex)
        val hp=LinearLayout.LayoutParams(-1,-2);hp.topMargin=d(18);body.addView(hero,hp)
        body.addView(heading("Explore Categories"))
        val grid=GridLayout(this).apply{columnCount=2}
        cats.forEach{c->
            val tile=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(d(12),d(12),d(8),d(12));background=shape(c.colors,21,0x665D7DFF)
                addView(txt(c.icon,29f),LinearLayout.LayoutParams(d(40),-2))
                val labels=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;addView(txt(c.title,14f,white,true));addView(txt(c.subtitle,10f,0xFFE0E6FF.toInt()))}
                addView(labels,LinearLayout.LayoutParams(0,-2,1f));addView(txt("›",23f,white,true));setOnClickListener{showCategory(c)}
            }
            val lp=GridLayout.LayoutParams().apply{width=0;height=d(88);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);setMargins(d(4),d(5),d(4),d(5))};grid.addView(tile,lp)
        };body.addView(grid)
        body.addView(heading("🔥  Popular Sites","See All ›"){showCategories()})
        val popular=listOf(cats[0].sites[0],cats[0].sites[1],cats[1].sites[0],cats[2].sites[0],cats[5].sites[0])
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        popular.forEach{site->val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF1C2853.toInt(),0xFF101831.toInt()),18,0x333E69C8);addView(txt(site.name.take(1).uppercase(),22f,0xFF7C8EFF.toInt(),true));addView(txt(site.name,10f,white,true));setOnClickListener{openUrl(site.url)}}
            val lp=LinearLayout.LayoutParams(0,d(76),1f);lp.setMargins(d(3),0,d(3),0);row.addView(card,lp)}
        body.addView(row)
        val privateBox=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(d(13),d(13),d(12),d(13));background=shape(intArrayOf(0xFF37117A.toInt(),0xFF112A65.toInt()),23,0xFF5538D6.toInt())
            addView(txt("🔒",27f));val t=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(d(9),0,0,0);addView(txt("Browse Privately",14f,white,true));addView(txt("Incognito Mode  •  No History",10f,0xFFD0D8FF.toInt()))};addView(t,LinearLayout.LayoutParams(0,-2,1f));addView(action("Open Browser ›"){openUrl("https://www.google.com/")})}
        val bp=LinearLayout.LayoutParams(-1,-2);bp.topMargin=d(17);bp.bottomMargin=d(12);body.addView(privateBox,bp)
        scroll.addView(body);page.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));page.addView(nav("Home"));setContentView(page);root=page
    }
    private fun nav(selected:String)=LinearLayout(this).apply{
        orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF11142D.toInt(),0xFF080B1D.toInt()),24,0xFF352080.toInt())
        listOf("⌂" to "Home","▦" to "Categories","☆" to "Favorites","☰" to "More").forEach{(ic,n)->
            val color=if(n==selected)0xFFD04BFF.toInt() else muted
            val item=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(0,d(7),0,d(7));addView(txt(ic,22f,color,true).apply{gravity=Gravity.CENTER});addView(txt(n,10f,color,true).apply{gravity=Gravity.CENTER});setOnClickListener{when(n){"Home"->showHome();"Categories"->showCategories();"Favorites"->showFavorites();else->showMore()}}}
            addView(item,LinearLayout.LayoutParams(0,d(60),1f))
        }
    }
    private fun top(title:String,back:()->Unit)=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;addView(txt("‹",34f).apply{setPadding(0,0,d(15),0);setOnClickListener{back()}});addView(txt(title,20f,white,true),LinearLayout.LayoutParams(0,d(52),1f));addView(txt("⌕",25f).apply{setOnClickListener{showSearch()}})}
    private fun showCategories(){
        val p=base();p.addView(top("All Categories"){showHome()});val scroll=ScrollView(this);val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        cats.forEach{c->val card=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(d(17),d(16),d(14),d(16));background=shape(c.colors,20);addView(txt(c.icon,29f));val t=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(d(12),0,0,0);addView(txt(c.title,17f,white,true));addView(txt(c.sites.size.toString()+" websites  •  "+c.subtitle,11f,0xFFE0E6FF.toInt()))};addView(t,LinearLayout.LayoutParams(0,-2,1f));addView(txt("›",25f));setOnClickListener{showCategory(c)}}
            val lp=LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=d(12);list.addView(card,lp)}
        scroll.addView(list);p.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));p.addView(nav("Categories"));setContentView(p);root=p
    }
    private fun showCategory(c:Category){
        val p=base();p.addView(top(c.icon+"  "+c.title){showHome()});val scroll=ScrollView(this);val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val hero=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(20),d(19),d(20),d(19));background=shape(c.colors,23,0x665F80FF);addView(txt(c.title,23f,white,true));addView(txt(c.subtitle+"  •  "+c.sites.size+" websites",13f,0xFFE4E8FF.toInt()))};body.addView(hero);body.addView(heading("Explore "+c.title+" Sites"))
        val grid=GridLayout(this).apply{columnCount=2};c.sites.forEach{s->val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(14),d(13),d(12),d(12));background=shape(intArrayOf(0xFF1C2855.toInt(),0xFF10172F.toInt()),20,0x334D6FE0);addView(txt(s.name.take(1).uppercase(),26f,0xFF7DBBFF.toInt(),true));addView(txt(s.name,15f,white,true));addView(txt(s.hint,10f,muted));setOnClickListener{openUrl(s.url)}}
            val lp=GridLayout.LayoutParams().apply{width=0;height=d(110);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);setMargins(d(4),d(5),d(4),d(5))};grid.addView(card,lp)}
        body.addView(grid);scroll.addView(body);p.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));p.addView(nav("Categories"));setContentView(p);root=p
    }
    private fun showSearch(){val p=base();p.addView(top("Search the Web"){showHome()});val i=EditText(this).apply{hint="Search Google or enter URL";setHintTextColor(muted);setTextColor(white);setSingleLine(true);imeOptions=EditorInfo.IME_ACTION_GO;setBackground(shape(intArrayOf(0xFF1D254A.toInt(),0xFF121A35.toInt()),20));setPadding(d(15),d(12),d(15),d(12));setOnEditorActionListener{_,_,_->openUrl(text.toString());true}};p.addView(i);p.addView(action("Search Google  ›"){openUrl(i.text.toString())});setContentView(p);root=p}
    private fun showFavorites(){val p=base();p.addView(top("Favorites"){showHome()});p.addView(txt("Your favorite websites will appear here.",14f,muted));p.addView(nav("Favorites"));setContentView(p);root=p}
    private fun showMore(){val p=base();p.addView(top("More"){showHome()});listOf("Open Incognito Browser","All Categories","Clear browsing data","About All in One").forEach{item->val r=txt("  "+item+"      ›",16f,white,true).apply{setPadding(d(14),d(16),d(14),d(16));background=shape(intArrayOf(0xFF1C2853.toInt(),0xFF11182F.toInt()),18);setOnClickListener{when(item){"Open Incognito Browser"->openUrl("https://www.google.com/");"All Categories"->showCategories();"Clear browsing data"->{clearData();Toast.makeText(this@MainActivity,"Browsing data cleared",Toast.LENGTH_SHORT).show()};else->Toast.makeText(this@MainActivity,"All in One • Entertainment hub",Toast.LENGTH_SHORT).show()}}};val lp=LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=d(10);p.addView(r,lp)};p.addView(nav("More"));setContentView(p);root=p}
    private fun openUrl(raw:String){
        val value=raw.trim();if(value.isEmpty())return
        val url=normalize(value);val p=base(9);val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        listOf("‹","⌂","↻","×").forEachIndexed{index,ic->val b=txt(ic,23f,white,true).apply{gravity=Gravity.CENTER;background=shape(intArrayOf(0xFF1D2853.toInt(),0xFF151A35.toInt()),14);setPadding(d(12),d(8),d(12),d(8));setOnClickListener{when(index){0->if(web?.canGoBack()==true)web?.goBack()else showHome();1->showHome();2->web?.reload();3->showHome()}}};val lp=LinearLayout.LayoutParams(0,d(43),1f);lp.setMargins(d(2),0,d(2),0);bar.addView(b,lp)}
        p.addView(bar);val address=EditText(this).apply{setText(url);setTextColor(white);textSize=13f;setSingleLine(true);imeOptions=EditorInfo.IME_ACTION_GO;setBackground(shape(intArrayOf(0xFF1D254A.toInt(),0xFF121A35.toInt()),18));setPadding(d(13),d(7),d(13),d(7));setOnEditorActionListener{_,_,_->web?.loadUrl(normalize(text.toString()));true}}
        val al=LinearLayout.LayoutParams(-1,d(47));al.topMargin=d(7);p.addView(address,al)
        web=WebView(this).apply{setBackgroundColor(bg);settings.javaScriptEnabled=true;settings.domStorageEnabled=true;settings.databaseEnabled=false;settings.cacheMode=WebSettings.LOAD_NO_CACHE;settings.setSupportMultipleWindows(false);settings.javaScriptCanOpenWindowsAutomatically=false;settings.saveFormData=false;settings.allowFileAccess=false;settings.allowContentAccess=false;settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient=object:WebViewClient(){override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest):Boolean{v.loadUrl(r.url.toString());address.setText(r.url.toString());return true};override fun onPageFinished(v:WebView,u:String){address.setText(u)}};webChromeClient=WebChromeClient();loadUrl(url)}
        p.addView(web,LinearLayout.LayoutParams(-1,0,1f));p.addView(txt("Private browsing • Data cleared when you leave",10f,muted).apply{gravity=Gravity.CENTER});setContentView(p);root=p
    }
    private fun normalize(v:String):String=if(v.startsWith("https://")||v.startsWith("http://"))v else if(v.contains(".")&&!v.contains(" "))"https://"+v else "https://www.google.com/search?q="+android.net.Uri.encode(v)
    private fun clearData(){web?.apply{stopLoading();clearHistory();clearCache(true)};CookieManager.getInstance().removeAllCookies(null);CookieManager.getInstance().flush();WebStorage.getInstance().deleteAllData()}
    private fun destroyWeb(){web?.apply{stopLoading();loadUrl("about:blank");clearHistory();clearCache(true);removeAllViews();destroy()};web=null;clearData()}
    override fun onStop(){super.onStop();destroyWeb()}
    override fun onDestroy(){destroyWeb();super.onDestroy()}
    @Deprecated("Deprecated in Java") override fun onBackPressed(){if(web?.canGoBack()==true)web?.goBack()else showHome()}
}