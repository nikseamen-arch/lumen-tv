package dev.lumen.tv
import android.content.*
import android.content.pm.*
import android.graphics.*
import android.os.*
import android.view.*
import androidx.lifecycle.ViewModelProvider
import dev.lumen.tv.ui.HomeViewModel
import dev.lumen.tv.ui.components.ClockView
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.*
import java.util.concurrent.TimeUnit
@RunWith(RobolectricTestRunner::class) @Config(sdk=[34],qualifiers="w960dp-h540dp-land-television-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
class RemoteTest {
 lateinit var c:ActivityController<MainActivity>; lateinit var vm:HomeViewModel
 val app get()=RuntimeEnvironment.getApplication()
 fun idle(ms:Long){var t=0L;while(t<ms){Thread.sleep(4);shadowOf(Looper.getMainLooper()).idleFor(20,TimeUnit.MILLISECONDS);t+=20}}
 @Before fun up(){
  runCatching{val k=androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory::class.java;k.declaredFields.forEach{f->if(f.type==k){f.isAccessible=true;f.set(null,null)}}}.onFailure{}
  val pm=shadowOf(app.packageManager)
  for(i in 0 until 20){val n=ComponentName("app.n$i","app.n$i.Main")
   pm.addActivityIfNotPresent(n);pm.addIntentFilterForActivity(n,IntentFilter(Intent.ACTION_MAIN).apply{addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);addCategory(Intent.CATEGORY_DEFAULT)})}
 }
 fun go(){c=Robolectric.buildActivity(MainActivity::class.java).setup();vm=ViewModelProvider(c.get())[HomeViewModel::class.java]
  for(i in 0..200){idle(40);if(!vm.state.value.loading&&vm.state.value.hero?.image!=null)break};idle(1200);assertFalse("загрузка",vm.state.value.loading);assertTrue("приложения",vm.state.value.apps.size>=20)}
 fun key(code:Int,up:Boolean=true,hold:Int=0){val t=SystemClock.uptimeMillis();c.get().dispatchKeyEvent(KeyEvent(t,t,0,code,0));for(i in 1..hold){idle(60);c.get().dispatchKeyEvent(KeyEvent(t,SystemClock.uptimeMillis(),0,code,i))};if(up)release(code,t);idle(60)}
 fun release(code:Int,t:Long){c.get().dispatchKeyEvent(KeyEvent(t,SystemClock.uptimeMillis(),1,code,0))}
 val OK=KeyEvent.KEYCODE_DPAD_CENTER;val D=KeyEvent.KEYCODE_DPAD_DOWN;val U=KeyEvent.KEYCODE_DPAD_UP;val R=KeyEvent.KEYCODE_DPAD_RIGHT;val B=KeyEvent.KEYCODE_BACK
 fun started():String?{idle(100);return shadowOf(app).nextStartedActivity?.component?.packageName}
 fun home(){c.newIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));idle(400)}
 val first get()=vm.state.value.dockOrder[0]
 fun shot(n:String,v:View=c.get().window.decorView){val b=Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888);v.draw(Canvas(b));java.io.File("build/shots").mkdirs();java.io.FileOutputStream("build/shots/$n.png").use{b.compress(Bitmap.CompressFormat.PNG,100,it)}}
 fun atStart(w:String){key(OK);assertEquals(w,first,started())}

 @Test fun homeFromAnywhere(){go();atStart("сразу")
  key(D);key(R);key(R);idle(300);home();atStart("из второго ряда")
  repeat(9){key(D)};key(R);home();shot("home");atStart("после кругов")
  // меню
  key(R);idle(200);key(OK,hold=12);assertNotNull(vm.state.value.menuPackage);home();assertNull(vm.state.value.menuPackage);assertNull(started());atStart("из меню")
  // перестановка отменяется
  val order=vm.state.value.dockOrder;vm.beginMove(order[1]);idle(100);vm.nudge(1);idle(100);assertNotEquals(order,vm.state.value.dockOrder);home();assertEquals(order,vm.state.value.dockOrder);assertNull(vm.state.value.reorderPackage);atStart("из перестановки")
  vm.openHidden();idle(200);home();assertFalse(vm.state.value.showHidden);vm.expandHero();idle(200);home();assertFalse(vm.state.value.heroExpanded);atStart("из обоев")
  // обычное возвращение место не меняет
  key(R);idle(200);c.pause().stop();idle(100);c.restart().start().resume();idle(400);key(OK);assertEquals(vm.state.value.dockOrder[1],started())
  // LEANBACK-запуск не «Домой»
  c.newIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER));idle(300);key(OK);assertEquals(vm.state.value.dockOrder[1],started())}
 @Test fun holdBeforeHomeDoesNothing(){go();val t=SystemClock.uptimeMillis();c.get().dispatchKeyEvent(KeyEvent(t,t,0,OK,0));idle(200);home();idle(700);release(OK,t);idle(300);assertNull(started());assertNull(vm.state.value.menuPackage);atStart("после")}
 fun dialogs()=org.robolectric.shadows.ShadowDialog.getShownDialogs().filter{it.isShowing}
 fun tap(w:View,x:Float,y:Float){val t=SystemClock.uptimeMillis();w.dispatchTouchEvent(MotionEvent.obtain(t,t,0,x*2,y*2,0));idle(60);w.dispatchTouchEvent(MotionEvent.obtain(t,SystemClock.uptimeMillis(),1,x*2,y*2,0));idle(700)}
 @Test fun settingsCloseOnHome(){go()
  for((n,y) in listOf("look" to 82f,"remote" to 223f,"wall" to 364f,"system" to 458f)) {
   key(D);repeat(5){key(R)};idle(300);key(OK);idle(600);assertEquals("настройки открыты",1,dialogs().size)
   val w=dialogs()[0].window!!.decorView;tap(w,600f,y);if(n=="system")idle(1500);shot(n,w)
   if(n=="remote"){val was=vm.clockOnBack.value;tap(w,500f,330f);shot("remote2",w)}
   home();assertEquals("домой закрыл настройки",0,dialogs().size);atStart("из настроек "+n)}}
 @Test fun back(){go();key(R);key(D);idle(300);key(B);idle(400);assertFalse(vm.clock.value);atStart("назад к началу")
  key(B);idle(200);assertFalse("по умолчанию ничего",vm.clock.value)
  vm.changeBack(true);key(R);key(B);idle(300);assertFalse("сначала к началу",vm.clock.value);key(B);idle(200);assertTrue(vm.clock.value);shot("clock")
  key(OK,hold=12);assertFalse(vm.clock.value);assertNull("кнопка только закрыла часы",started());assertNull(vm.state.value.menuPackage);atStart("новое нажатие")
  key(B);idle(200);assertTrue(vm.clock.value);key(B,hold=8);idle(300);assertFalse("не открываются снова",vm.clock.value)
  key(B);idle(200);assertTrue(vm.clock.value);key(D);idle(300);assertFalse(vm.clock.value);atStart("стрелка не сдвинула")
  key(B);idle(200);assertTrue(vm.clock.value);home();assertFalse(vm.clock.value);atStart("домой из часов")
  key(B);idle(200);assertTrue(vm.clock.value);c.pause().stop();assertFalse(vm.clock.value);c.restart().start().resume();idle(200)
  vm.changeBack(false);val again=HomeViewModel(vm.getApplication());assertFalse(again.clockOnBack.value);vm.changeBack(true);assertTrue(HomeViewModel(vm.getApplication()).clockOnBack.value)}
 @Test fun wallpapers(){go();val a=vm.state.value.hero!!;assertNotNull(a.image);assertTrue(vm.state.value.heroes.all{it.image==null})
  vm.stepHero(1);vm.stepHero(1);idle(1500);assertEquals(vm.state.value.heroes[vm.state.value.heroIndex].id,vm.state.value.hero!!.id);assertNotEquals(a.id,vm.state.value.hero!!.id);assertNotNull(vm.state.value.hero!!.image);shot("hero")
  vm.setCustomHero("content://nowhere/x");idle(800);assertEquals(4,vm.state.value.heroes.size)}
 @Test fun brokenLookAndFrames(){app.getSharedPreferences("appearance",0).edit().putInt("speed",9).putBoolean("lite",false).putInt("preview",33).putInt("frame",7).putString("theme","frost").commit();go();key(R);idle(900);shot("frame_frost")}
 @Test fun frameMiddle(){app.getSharedPreferences("appearance",0).edit().putInt("frame",1).commit();go();key(R);idle(900);shot("frame_mid")}
 @Test fun frameThin(){go();key(R);idle(900);shot("frame_thin")}
 @Test fun clockStops(){go();val v=ClockView(app);v.measure(View.MeasureSpec.makeMeasureSpec(1920,1073741824),View.MeasureSpec.makeMeasureSpec(1080,1073741824));v.layout(0,0,1920,1080);v.start();v.start();shot("dream",v);v.stop();v.stop();v.start();v.stop()
  val d=Robolectric.buildService(ClockDream::class.java).create().get();assertNotNull(d)}
 /** Поддельный системный список: как настоящий, отклоняет условие и сортировку. */
 class Tv:android.content.ContentProvider(){
  var rows=listOf<Array<Any?>>();var old=false
  override fun onCreate()=true
  override fun query(u:android.net.Uri,p:Array<String>?,s:String?,a:Array<String>?,o:String?):android.database.Cursor{
   if(s!=null||o!=null)throw SecurityException("Selection not allowed")
   if(old&&p!!.size>2)throw IllegalArgumentException("Invalid column")
   val all=listOf("package_name","watch_next_type","duration_millis","last_playback_position_millis","intent_uri","_id","title","episode_display_number","last_engagement_time_utc_millis","episode_title","short_description")
   return android.database.MatrixCursor(p!!).apply{rows.forEach{r->addRow(p.map{r.getOrNull(all.indexOf(it))}.toTypedArray())}}}
  override fun getType(u:android.net.Uri)=null;override fun insert(u:android.net.Uri,v:ContentValues?)=null
  override fun delete(u:android.net.Uri,s:String?,a:Array<String>?)=0;override fun update(u:android.net.Uri,v:ContentValues?,s:String?,a:Array<String>?)=0}
 fun row(pkg:String?,type:Int,dur:Long?,pos:Long?,uri:String?,id:Long,title:String?,time:Long,ep:String?=null)=arrayOf<Any?>(pkg,type,dur,pos,uri,id,title,ep,time)
 /** VLC: сначала само приложение, ссылка — только когда оно закрыло собой Lumen. */
 @Test fun openInside(){val pm=shadowOf(app.packageManager);val v="org.videolan.vlc"
  val n=ComponentName(v,"$v.Start");pm.addOrUpdateActivity(ActivityInfo().apply{packageName=v;name=n.className;exported=true;applicationInfo=ApplicationInfo().apply{packageName=v}})
  pm.addIntentFilterForActivity(n,IntentFilter(Intent.ACTION_MAIN).apply{addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);addCategory(Intent.CATEGORY_DEFAULT)});pm.addIntentFilterForActivity(n,IntentFilter(Intent.ACTION_VIEW).apply{addCategory(Intent.CATEGORY_DEFAULT);addDataScheme("vlclauncher")})
  shadowOf(app).grantPermissions("android.permission.READ_TV_LISTINGS");go();val tv=Robolectric.buildContentProvider(Tv::class.java).create("android.media.tv").get()
  tv.rows=listOf(row(v,0,6000000,1500000,"vlclauncher://$v/video?contentId=7",1,null,10));vm.toggleWatch();idle(600);assertEquals("без названия — имя приложения",vm.appLabel(v),vm.cards.value.single().title)
  fun uri():String?{val i=shadowOf(app).nextStartedActivity?:return null;return i.dataString?:"app"}
  key(U);key(OK);idle(900);assertEquals("app",uri());assertNull("рано",uri());c.pause();idle(900);assertNull("ещё не закрыт",uri());c.stop();idle(600);assertEquals("vlclauncher://$v/video?contentId=7",uri());assertNull(uri())
  c.restart().start().resume();idle(300);key(OK);idle(300);assertEquals("app",uri());c.pause().stop();home();idle(900);assertNull("«Домой» отменяет",uri())
  c.restart().start().resume();idle(300);vm.dropCard(vm.cards.value[0]);idle(200);assertEquals(0,vm.cards.value.size);vm.toggleWatchApp(v);vm.toggleWatchApp(v);idle(500);assertEquals("вернулась",1,vm.cards.value.size)}
 @Test fun watchNext(){val pm=shadowOf(app.packageManager)
  fun screen(pkg:String,name:String,exported:Boolean,f:IntentFilter?){val n=ComponentName(pkg,name);pm.addOrUpdateActivity(ActivityInfo().apply{packageName=pkg;this.name=name;this.exported=exported;applicationInfo=ApplicationInfo().apply{packageName=pkg}});if(f!=null)pm.addIntentFilterForActivity(n,f)}
  screen("app.n2","app.n2.Play",true,IntentFilter(Intent.ACTION_VIEW).apply{addCategory(Intent.CATEGORY_DEFAULT);addDataScheme("player")});val view=IntentFilter(Intent.ACTION_VIEW).apply{addCategory(Intent.CATEGORY_DEFAULT)};screen("app.n3","app.n3.Secret",false,view);screen("app.n3","app.n3.Play",true,view)
  go();val tv=Robolectric.buildContentProvider(Tv::class.java).create("android.media.tv").get()
  tv.rows=listOf(row("app.n1",0,6000000,1500000,"intent:#Intent;component=app.n3/.Play;end",1,"Чужая ссылка",10),row("app.n2",0,6000000,4920000,"player://x/1",2,"Северный маяк",40,"4"),
   row("app.n3",0,6000000,1500000,"intent:#Intent;component=app.n3/.Secret;end",3,"Закрытый экран",30),row("app.n3",1,null,null,"intent:#Intent;component=app.n3/.Play;launchFlags=0x3;S.id=7;end",4,"Следующая",20),
   row(app.packageName,0,5,1,"x",5,"Своё",99),row("app.none",0,5,1,"x",6,"Нет такого",98),row("app.n1",3,5,1,"x",7,"Список желаний",97))
  // Выключено: ничего не читаем и не показываем
  c.pause().resume();idle(900);assertEquals(0,vm.cards.value.size);vm.toggleWatch();idle(300);assertFalse("без разрешения не включается",vm.watchSettings.value.on)
  shadowOf(app).grantPermissions("android.permission.READ_TV_LISTINGS");vm.onWatchPermission();idle(600);assertTrue(vm.watchSettings.value.on)
  while(shadowOf(app).nextStartedActivity!=null){}
  assertEquals(listOf("Северный маяк","Закрытый экран","Следующая","Чужая ссылка"),vm.cards.value.map{it.title});assertEquals(listOf("Episode 4 · 18 min left","1 h 15 min left","Next episode","1 h 15 min left"),vm.cards.value.map{it.note})
  fun intent():Intent?{idle(150);return shadowOf(app).nextStartedActivity}
  shot("row_hint");key(U);idle(300);shot("row_card");key(OK);var i=intent()!!;assertEquals("app.n2.Play",i.component!!.className);assertEquals("player://x/1",i.dataString)
  key(R);key(OK);i=intent()!!;assertEquals("закрытый экран не открываем","app.n3.Main",i.component!!.className)
  key(R);key(OK);i=intent()!!;assertEquals("app.n3.Play",i.component!!.className);assertEquals("7",i.getStringExtra("id"));assertEquals("чужие права не передаём",Intent.FLAG_ACTIVITY_NEW_TASK,i.flags)
  key(R);key(OK);i=intent()!!;assertEquals("чужой компонент не открываем","app.n1",i.component!!.packageName)
  // Вниз — те же приложения, вверх дважды — последний ряд, «Домой» и «Назад» — первая плитка
  key(D);key(OK);assertEquals(first,intent()!!.component!!.packageName);key(R);key(U);key(B);idle(300);atStart("назад из карточек");key(U);home();atStart("домой из карточек")
  key(U);key(U);idle(300);key(D);idle(300);key(OK);assertEquals("круг замкнулся",first,intent()!!.component!!.packageName)
  // Удержание «Вверх» из третьего ряда останавливается на карточках
  key(D);key(D);key(U,hold=14);idle(300);key(OK);assertEquals("app.n2",intent()!!.component!!.packageName);key(B);idle(300)
  // Меню карточки
  key(U);key(OK,hold=12);idle(300);assertEquals("Северный маяк",vm.state.value.cardMenu?.title);shot("row_menu",dialogs()[0].window!!.decorView);assertNull(intent())
  vm.dropCard(vm.state.value.cardMenu!!);idle(200);assertNull(vm.state.value.cardMenu);assertEquals(3,vm.cards.value.size)
  tv.rows=tv.rows.map{if(it[5]==2L)row("app.n2",0,6000000,5000000,"player://x/1",2,"Северный маяк",60) else it};c.pause().resume();idle(1200);assertEquals("снова смотрели — вернулась","Северный маяк",vm.cards.value[0].title)
  vm.muteApp("app.n3");idle(300);assertEquals(listOf("Северный маяк","Чужая ссылка"),vm.cards.value.map{it.title});home();atStart("после меню")
  vm.hide("app.n2");idle(400);assertEquals("скрытое с рабочего стола остаётся в ряду",listOf("Северный маяк","Чужая ссылка"),vm.cards.value.map{it.title});vm.unhide("app.n2");idle(400)
  key(U);idle(200);tv.rows=emptyList();vm.loadWatch();idle(400);atStart("карточки исчезли под рукой")
  tv.rows=listOf(row("app.n1",0,6000000,1500000,"x",1,"Последний рейс",10),row("app.n2",0,6000000,4920000,"x",2,"Северный маяк",40,"4"));vm.changeWatch(vm.watchSettings.value.copy(always=true,off=emptySet()));idle(600);home();shot("row_always")
  assertTrue(app.getSharedPreferences("watch",0).getBoolean("on",false))
  key(D);repeat(5){key(R)};idle(300);key(OK);idle(600);val w=dialogs()[0].window!!.decorView;tap(w,600f,270f);tap(w,600f,275f);shot("watch",w);home()
  // Плеер без права писать в список назван прямо, плеер с правом — нет
  for((pkg,perms) in listOf("app.n1" to arrayOf<String>(),"app.n2" to arrayOf("com.android.providers.tv.permission.WRITE_EPG_DATA"))){pm.getInternalMutablePackageInfo(pkg).requestedPermissions=perms
   pm.addIntentFilterForActivity(ComponentName(pkg,"$pkg.Main"),IntentFilter(Intent.ACTION_VIEW).apply{addCategory(Intent.CATEGORY_DEFAULT);addDataScheme("http");addDataType("video/*")})}
  vm.checkWatchNext();idle(600);assertTrue(vm.watchReport.value!!.useful)
  assertEquals(listOf(vm.appLabel("app.n1")),vm.silentPlayers.value)
  tv.old=true;vm.checkWatchNext();idle(600);assertEquals(2,vm.watchReport.value!!.rows.size);assertNull(vm.watchReport.value!!.problem)
  vm.toggleWatch();idle(300);assertEquals(0,vm.cards.value.size)}
}
