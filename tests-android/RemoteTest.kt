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
   val all=listOf("package_name","watch_next_type","duration_millis","last_playback_position_millis","intent_uri")
   return android.database.MatrixCursor(p!!).apply{rows.forEach{r->addRow(p.map{r[all.indexOf(it)]}.toTypedArray())}}}
  override fun getType(u:android.net.Uri)=null;override fun insert(u:android.net.Uri,v:ContentValues?)=null
  override fun delete(u:android.net.Uri,s:String?,a:Array<String>?)=0;override fun update(u:android.net.Uri,v:ContentValues?,s:String?,a:Array<String>?)=0}
 @Test fun watchNext(){go();val tv=Robolectric.buildContentProvider(Tv::class.java).create("android.media.tv").get()
  // Без разрешения сначала вопрос, а не чтение
  vm.checkWatchNext();idle(300);assertNull(vm.watchReport.value);shadowOf(app).grantPermissions("android.permission.READ_TV_LISTINGS")
  vm.checkWatchNext();idle(600);assertEquals(0,vm.watchReport.value!!.rows.size);assertFalse(vm.watchReport.value!!.useful)
  tv.rows=listOf(arrayOf("app.n1",0,6000000,1500000,"intent:x"),arrayOf("app.n2",1,null,null,null),arrayOf(app.packageName,0,5,1,"x"),arrayOf(null,0,5,1,"x"))
  vm.checkWatchNext();idle(600);val r=vm.watchReport.value!!;assertTrue(r.allowed);assertEquals(listOf("app.n1","app.n2"),r.apps);assertTrue(r.useful)
  key(D);repeat(5){key(R)};idle(300);key(OK);idle(600);val w=dialogs()[0].window!!.decorView;tap(w,600f,270f);shot("apps",w);tap(w,600f,275f);shot("watch",w);home()
  tv.old=true;vm.checkWatchNext();idle(600);assertEquals(2,vm.watchReport.value!!.rows.size);assertNull(vm.watchReport.value!!.problem)}
}
