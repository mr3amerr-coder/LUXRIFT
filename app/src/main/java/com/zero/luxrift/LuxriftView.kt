package com.zero.luxrift

import android.content.Context
import android.graphics.*
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import kotlin.math.*
import kotlin.random.Random

/** LUXRIFT: a self-contained, offline arcade game. */
class LuxriftView(context: Context) : View(context) {
    private enum class Screen { HOME, PLAY, PAUSE, OVER, GARAGE, MISSIONS, SETTINGS, PRIVACY }
    private data class Gate(var lane:Int, var y:Float, val phase:Int, val kind:Int, var resolved:Boolean=false)
    private data class Spark(var x:Float,var y:Float,var vx:Float,var vy:Float,var life:Float,val color:Int)
    private val prefs=context.getSharedPreferences("luxrift_save",Context.MODE_PRIVATE)
    private var screen=Screen.HOME
    private var lane=1; private var phase=0; private var score=0; private var runShards=0
    private var best=prefs.getInt("best",0); private var bank=prefs.getInt("bank",0)
    private var totalRuns=prefs.getInt("runs",0); private var totalGates=prefs.getInt("gates",0)
    private var lifetimeBest=prefs.getInt("lifetime",0); private var streak=prefs.getInt("streak",0)
    private var selectedCore=prefs.getInt("core",0); private var owned=prefs.getStringSet("owned",setOf("0"))!!.toMutableSet(); private var claimed=prefs.getStringSet("claimed",emptySet())!!.toMutableSet()
    private var sound=prefs.getBoolean("sound",true); private var haptics=prefs.getBoolean("haptics",true)
    private var reduced=prefs.getBoolean("reduced",false); private var tutorialSeen=prefs.getBoolean("tutorial",false)
    private var tutorialStep=0; private var dailyRun=false; private var lastFrame=0L; private var elapsed=0f; private var spawn=0f; private var speed=.7f; private var combo=0; private var bestCombo=0
    private var world=0f; private var pulse=0f; private var shake=0f; private var nearMiss=0f; private var dailyBest=prefs.getInt("daily_"+dayKey(),0)
    private val gates= mutableListOf<Gate>(); private val sparks= mutableListOf<Spark>(); private var random=Random(System.currentTimeMillis())
    private val vibrator=context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    private val tone=android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,32)
    private val bg=Paint(Paint.ANTI_ALIAS_FLAG); private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND}
    private val blur=Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.create("sans-serif",Typeface.NORMAL)}
    private val heavy=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.create("sans-serif",Typeface.BOLD)}
    private val white=Color.rgb(239,244,255); private val dim=Color.rgb(126,139,169)
    private val cyan=Color.rgb(69,230,238); private val violet=Color.rgb(174,91,255); private val pink=Color.rgb(255,83,174); private val gold=Color.rgb(255,202,102)
    private val cores=intArrayOf(cyan,violet,pink,gold,Color.rgb(113,255,166),Color.rgb(255,125,80))
    private val coreNames=arrayOf("ION", "VIOLET", "PULSE", "SOLAR", "MINT", "EMBER")
    private val coreCosts=intArrayOf(0,120,240,360,500,700)

    init { isFocusable=true; setLayerType(View.LAYER_TYPE_SOFTWARE,null); refreshDaily() }
    override fun onDraw(c:Canvas){super.onDraw(c);val w=width.toFloat();val h=height.toFloat();if(w<=0||h<=0)return
        c.drawColor(Color.rgb(5,7,16));drawBackground(c,w,h)
        when(screen){Screen.HOME->drawHome(c,w,h);Screen.PLAY->{update(c,w,h);drawHud(c,w,h);if(!tutorialSeen&&tutorialStep<3)drawTutorial(c,w,h)}
            Screen.PAUSE->{drawWorld(c,w,h);drawHud(c,w,h);overlay(c,w,h,"PAUSED","THE SIGNAL IS STILL YOURS","RESUME","END RUN")}
            Screen.OVER->{drawWorld(c,w,h);drawHud(c,w,h);drawOver(c,w,h)}
            Screen.GARAGE->drawGarage(c,w,h);Screen.MISSIONS->drawMissions(c,w,h);Screen.SETTINGS->drawSettings(c,w,h);Screen.PRIVACY->drawPrivacy(c,w,h)}
        postInvalidateOnAnimation()
    }
    private fun dayKey():String { val d=java.util.Calendar.getInstance();return "%04d%03d".format(d.get(java.util.Calendar.YEAR),d.get(java.util.Calendar.DAY_OF_YEAR)) }
    private fun refreshDaily(){ val key=dayKey();val prev=prefs.getString("day","")?:"";if(prev!=key){prefs.edit().putString("day",key).apply();dailyBest=prefs.getInt("daily_$key",0)} }
    private fun save(){prefs.edit().putInt("best",best).putInt("bank",bank).putInt("runs",totalRuns).putInt("gates",totalGates).putInt("lifetime",lifetimeBest).putInt("streak",streak).putInt("core",selectedCore).putStringSet("owned",owned).putStringSet("claimed",claimed).putBoolean("sound",sound).putBoolean("haptics",haptics).putBoolean("reduced",reduced).apply()}
    private fun drawBackground(c:Canvas,w:Float,h:Float){val sh=RadialGradient(w*.5f,h*.36f,w*.8f,intArrayOf(Color.rgb(25,21,58),Color.rgb(10,13,29),Color.rgb(5,7,16)),floatArrayOf(0f,.5f,1f),Shader.TileMode.CLAMP);p.shader=sh;c.drawRect(0f,0f,w,h,p);p.shader=null
        for(i in 0..42){val x=(i*83f+sin(world*.2f+i)*13f)%w;val y=(i*157f+world*(if(reduced)0f else 11f))%h;p.color=Color.argb(65+(i%4)*28,155,184,230);c.drawCircle(x,y,if(i%7==0)2f else 1f,p)}
        val glow=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.argb(20,87,92,255);maskFilter=BlurMaskFilter(w*.24f,BlurMaskFilter.Blur.NORMAL)};c.drawCircle(w*.5f,h*.4f,w*.25f,glow)
    }
    private fun label(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,b:Boolean=false){val a=if(b)heavy else txt;a.color=color;a.textSize=size;c.drawText(s,x,y,a)}
    private fun button(c:Canvas,x:Float,y:Float,w:Float,h:Float,s:String,primary:Boolean=true){p.color=if(primary)Color.rgb(72,220,229)else Color.argb(48,145,158,190);c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,h/2,h/2,p);label(c,s,x,y+h*.13f,w*.052f,if(primary)Color.rgb(4,14,25)else white,true)}
    private fun drawMark(c:Canvas,x:Float,y:Float,r:Float,col:Int){for(i in 0..1){stroke.color=Color.argb(210,Color.red(col),Color.green(col),Color.blue(col));stroke.strokeWidth=r*.095f;c.drawArc(x-r*(.78f+i*.13f),y-r*(.78f+i*.13f),x+r*(.78f+i*.13f),y+r*(.78f+i*.13f),if(i==0)205f else 25f,250f,false,stroke)};blur.color=Color.argb(145,Color.red(col),Color.green(col),Color.blue(col));blur.maskFilter=BlurMaskFilter(r*.42f,BlurMaskFilter.Blur.NORMAL);c.drawCircle(x,y,r*.28f,blur);blur.maskFilter=null;p.color=white;c.drawCircle(x,y,r*.15f,p);p.color=col;c.drawCircle(x,y,r*.09f,p)}
    private fun drawHome(c:Canvas,w:Float,h:Float){val cx=w/2;label(c,"A REFLEX GAME ABOUT TWO WORLDS",cx,h*.09f,w*.027f,dim);label(c,"LUX",cx,h*.205f,w*.16f,white,true);label(c,"RIFT",cx,h*.315f,w*.16f,cyan,true);label(c,"ONE CORE. TWO PHASES. ZERO MERCY.",cx,h*.365f,w*.031f,dim);drawMark(c,cx,h*.51f,w*.19f,cores[selectedCore]);label(c,"BEST  $best",cx,h*.665f,w*.034f,white,true);label(c,"$bank SHARDS  •  $totalRuns RUNS",cx,h*.70f,w*.027f,dim)
        button(c,cx,h*.79f,w*.78f,h*.075f,"PLAY NOW",true);button(c,w*.22f,h*.90f,w*.34f,h*.065f,"CORE LAB",false);button(c,w*.62f,h*.90f,w*.34f,h*.065f,"DAILY RUN",false);label(c,"MISSIONS",w*.30f,h*.965f,w*.026f,dim);label(c,"SETTINGS",w*.70f,h*.965f,w*.026f,dim)
    }
    private fun drawWorld(c:Canvas,w:Float,h:Float){val top=h*.19f;val bot=h*.91f;val cx=w/2;val spread=w*.31f
        for(i in 0..2){val x=cx+(i-1)*spread;stroke.color=Color.argb(if(i==lane)145 else 55,if(i==lane)Color.red(cores[selectedCore])else 110,if(i==lane)Color.green(cores[selectedCore])else 120,if(i==lane)Color.blue(cores[selectedCore])else 170);stroke.strokeWidth=if(i==lane)2.8f else 1.2f;c.drawLine(cx+(i-1)*spread*.18f,top,x,bot,stroke)}
        for(i in 0..12){val t=((i/12f+world*.25f)%1f);val y=top+(bot-top)*t;val half=spread*(.18f+.82f*t);stroke.color=Color.argb((20+55*t).toInt(),100,119,165);stroke.strokeWidth=1f;c.drawLine(cx-half,y,cx+half,y,stroke)}
        gates.forEach{g->val t=((g.y-top)/(bot-top)).coerceIn(0f,1.3f);val x=cx+(g.lane-1)*spread*(.18f+.82f*t);val size=w*(.025f+.03f*t);val col=if(g.phase==0)cyan else violet
            if(g.kind==0){blur.color=Color.argb(145,Color.red(col),Color.green(col),Color.blue(col));blur.maskFilter=BlurMaskFilter(size*1.4f,BlurMaskFilter.Blur.NORMAL);c.drawRoundRect(x-size*1.4f,g.y-size*1.5f,x+size*1.4f,g.y+size*1.5f,size*.4f,size*.4f,blur);blur.maskFilter=null;p.color=col;c.drawRoundRect(x-size,g.y-size,x+size,g.y+size,size*.25f,size*.25f,p)}else{stroke.color=gold;stroke.strokeWidth=3f;c.drawCircle(x,g.y,size*1.15f,stroke);p.color=gold;c.drawCircle(x,g.y,size*.25f,p)}
        }
        val px=cx+(lane-1)*spread;val py=h*.79f;val col=cores[selectedCore];drawMark(c,px,py,w*.045f,col)
        sparks.forEach{s->p.color=s.color;p.alpha=(255*s.life.coerceIn(0f,1f)).toInt();c.drawCircle(s.x,s.y,2.5f,p)};p.alpha=255
    }
    private fun update(c:Canvas,w:Float,h:Float){val now=SystemClock.uptimeMillis();if(lastFrame==0L)lastFrame=now;val dt=((now-lastFrame)/1000f).coerceIn(0f,.04f);lastFrame=now;elapsed+=dt;world+=dt*(if(reduced)0f else 1f);pulse+=dt*(if(reduced)0f else 1f)
        speed=(.72f+score*.0045f).coerceAtMost(1.65f);spawn-=dt
        if(spawn<=0f){val ln=random.nextInt(3);val ph=random.nextInt(2);val kind=if(random.nextFloat()<.19f)1 else 0;gates.add(Gate(ln,h*.19f-25f,ph,kind));spawn=(1.12f/speed).coerceAtLeast(.43f)}
        val it=gates.iterator();while(it.hasNext()){val g=it.next();g.y+=dt*h*.48f*speed
            val playerY=h*.79f
            if(!g.resolved&&g.y>playerY-9f){g.resolved=true;val hit=g.lane==lane&&g.kind==0&&g.phase==phase;val aligned=g.lane==lane&&g.phase==phase
                if(hit){endRun();break}else if(aligned&&g.kind==1){score+=5+min(combo,10);runShards+=3;combo++;bestCombo=max(bestCombo,combo);burst(w/2f+(g.lane-1)*w*.31f,g.y,gold);soundCue(android.media.ToneGenerator.TONE_PROP_ACK,90);haptic(18)}else if(g.lane!=lane||g.phase!=phase||g.kind==0){score+=1;combo=0;nearMiss=.18f}else{score+=2;combo++};totalGates++
            };if(g.y>h*.94f)it.remove()}
        val si=sparks.iterator();while(si.hasNext()){val s=si.next();s.x+=s.vx*dt;s.y+=s.vy*dt;s.life-=dt*1.45f;if(s.life<=0)si.remove()};nearMiss=(nearMiss-dt).coerceAtLeast(0f);drawWorld(c,w,h)
    }
    private fun drawHud(c:Canvas,w:Float,h:Float){label(c,"SCORE",w*.17f,h*.065f,w*.026f,dim);label(c,score.toString(),w*.17f,h*.125f,w*.073f,white,true);label(c,"BEST  $best",w*.78f,h*.075f,w*.027f,dim);label(c,"$runShards ◈",w*.78f,h*.125f,w*.038f,gold,true)
        p.color=Color.argb(100,90,100,140);c.drawRoundRect(w*.43f,h*.145f,w*.57f,h*.185f,20f,20f,p);label(c,if(phase==0)"CYAN" else "VIOLET",w*.5f,h*.168f,w*.025f,if(phase==0)cyan else violet,true);label(c,"Ⅱ",w*.91f,h*.12f,w*.06f,white,true)
        if(combo>1)label(c,"$combo  STREAK",w*.5f,h*.23f,w*.034f,gold,true)
    }
    private fun overlay(c:Canvas,w:Float,h:Float,title:String,sub:String,a:String,b:String){p.color=Color.argb(218,3,5,13);c.drawRect(0f,0f,w,h,p);label(c,title,w/2,h*.40f,w*.09f,white,true);label(c,sub,w/2,h*.45f,w*.03f,dim);button(c,w/2,h*.66f,w*.72f,h*.075f,a,true);button(c,w/2,h*.77f,w*.72f,h*.075f,b,false)}
    private fun drawOver(c:Canvas,w:Float,h:Float){p.color=Color.argb(220,3,5,13);c.drawRect(0f,0f,w,h,p);label(c,"SIGNAL LOST",w/2,h*.34f,w*.075f,white,true);label(c,score.toString(),w/2,h*.49f,w*.17f,cyan,true);label(c,"RUN SCORE",w/2,h*.53f,w*.026f,dim);label(c,"+$runShards SHARDS     BEST $best",w/2,h*.59f,w*.03f,gold);button(c,w/2,h*.70f,w*.74f,h*.075f,"RUN IT BACK",true);button(c,w/2,h*.81f,w*.74f,h*.075f,"MAIN MENU",false);label(c,if(dailyRun)"DAILY SIGNAL COMPLETE" else "BEST COMBO  $bestCombo",w/2,h*.90f,w*.027f,dim)}
    private fun drawTutorial(c:Canvas,w:Float,h:Float){p.color=Color.argb(220,3,5,13);c.drawRoundRect(w*.08f,h*.27f,w*.92f,h*.48f,24f,24f,p);val msg=when(tutorialStep){0->"TAP LEFT OR RIGHT TO SHIFT LANES";1->"TAP THE PHASE CHIP TO FLIP WORLDS";else->"MATCH THE GLOW. DODGE THE REST."};label(c,"HOW TO SURVIVE",w/2,h*.33f,w*.04f,cyan,true);label(c,msg,w/2,h*.395f,w*.032f,white);button(c,w/2,h*.445f,w*.48f,h*.06f,if(tutorialStep==2)"GOT IT" else "NEXT",true)}
    private fun drawGarage(c:Canvas,w:Float,h:Float){label(c,"CORE LAB",w/2,h*.12f,w*.09f,white,true);label(c,"MAKE THE SIGNAL YOURS",w/2,h*.16f,w*.027f,dim);val col=cores[selectedCore];drawMark(c,w/2,h*.34f,w*.16f,col);label(c,coreNames[selectedCore],w/2,h*.48f,w*.06f,col,true);label(c,"${coreCosts[selectedCore]} SHARDS",w/2,h*.52f,w*.03f,gold);button(c,w*.27f,h*.62f,w*.35f,h*.07f,"PREVIOUS",false);button(c,w*.73f,h*.62f,w*.35f,h*.07f,"NEXT",false);val isOwned=owned.contains(selectedCore.toString());button(c,w/2,h*.74f,w*.7f,h*.075f,if(isOwned)"EQUIP CORE" else "UNLOCK CORE",true);label(c,"OWNED ${owned.size}/6     WALLET $bank ◈",w/2,h*.84f,w*.028f,dim);button(c,w/2,h*.93f,w*.55f,h*.06f,"BACK",false)}
    private fun drawMissions(c:Canvas,w:Float,h:Float){label(c,"FIELD ORDERS",w/2,h*.12f,w*.085f,white,true);label(c,"PLAY YOUR WAY. EARN YOUR NEXT CORE.",w/2,h*.16f,w*.026f,dim);val tasks=listOf(Triple("SURVIVE 30 SECONDS",elapsedBest()>=30f,40),Triple("COLLECT 15 SHARDS",prefs.getInt("lifetimeShards",0)>=15,50),Triple("REACH A SCORE OF 50",lifetimeBest>=50,60));tasks.forEachIndexed{i,t->val y=h*(.31f+i*.16f);p.color=Color.argb(48,120,140,190);c.drawRoundRect(w*.09f,y-h*.055f,w*.91f,y+h*.055f,18f,18f,p);label(c,t.first,w*.36f,y,w*.028f,white,true);val key=i.toString();val status=if(claimed.contains(key))"CLAIMED" else if(t.second)"CLAIM +${t.third}" else "LOCKED";label(c,status,w*.75f,y+h*.012f,w*.024f,if(claimed.contains(key))dim else if(t.second)gold else dim,true)};label(c,"DAILY BEST  $dailyBest",w/2,h*.83f,w*.03f,gold);button(c,w/2,h*.93f,w*.55f,h*.06f,"BACK",false)}
    private fun elapsedBest()=prefs.getFloat("bestTime",0f)
    private fun drawSettings(c:Canvas,w:Float,h:Float){label(c,"SETTINGS",w/2,h*.14f,w*.09f,white,true);val rows=listOf("SOUND" to sound,"HAPTICS" to haptics,"REDUCED MOTION" to reduced);rows.forEachIndexed{i,r->val y=h*(.34f+i*.15f);label(c,r.first,w*.34f,y,w*.038f,white,true);label(c,if(r.second)"ON" else "OFF",w*.75f,y,w*.038f,if(r.second) cyan else dim,true);stroke.color=Color.argb(65,150,160,190);stroke.strokeWidth=1f;c.drawLine(w*.13f,y+h*.045f,w*.87f,y+h*.045f,stroke)};label(c,"PRIVACY & DATA",w/2,h*.78f,w*.032f,cyan,true);label(c,"VERSION 1.1",w/2,h*.83f,w*.026f,dim);button(c,w/2,h*.93f,w*.55f,h*.06f,"BACK",false)}
    private fun drawPrivacy(c:Canvas,w:Float,h:Float){label(c,"PRIVACY",w/2,h*.14f,w*.09f,white,true);label(c,"YOUR GAME. YOUR DEVICE.",w/2,h*.20f,w*.03f,cyan,true);val lines=listOf("LUXRIFT works offline.","It does not create an account or collect personal data.","No ads, analytics, tracking or third-party SDKs are included.","Scores, settings and unlocked cores stay on this device.","The app requests vibration only for optional feedback.","No gameplay data is sent to a server.");lines.forEachIndexed{i,s->label(c,s,w/2,h*(.32f+i*.075f),w*.027f,if(i==0) white else dim)};button(c,w/2,h*.88f,w*.55f,h*.06f,"BACK",false)}
    private fun soundCue(kind:Int,duration:Int=65){if(sound)try{tone.startTone(kind,duration)}catch(_:Exception){}}
    override fun onDetachedFromWindow(){try{tone.release()}catch(_:Exception){};super.onDetachedFromWindow()}
    private fun burst(x:Float,y:Float,col:Int){repeat(18){val a=random.nextFloat()*Math.PI*2;val v=35f+random.nextFloat()*180f;sparks.add(Spark(x,y,cos(a).toFloat()*v,sin(a).toFloat()*v,1f,col))}}
    @Suppress("DEPRECATION")
    private fun haptic(ms:Long){if(!haptics)return;try{if(Build.VERSION.SDK_INT>=26)vibrator?.vibrate(VibrationEffect.createOneShot(ms,VibrationEffect.DEFAULT_AMPLITUDE))else vibrator?.vibrate(ms)}catch(_:Exception){}}
    private fun startRun(){random=if(dailyRun)Random(dayKey().hashCode())else Random(System.currentTimeMillis());screen=Screen.PLAY;lane=1;phase=0;score=0;runShards=0;combo=0;bestCombo=0;elapsed=0f;speed=.72f;spawn=.8f;gates.clear();sparks.clear();lastFrame=SystemClock.uptimeMillis();totalRuns++;if(!tutorialSeen)tutorialStep=0;haptic(12);save()}
    private fun endRun(){screen=Screen.OVER;soundCue(android.media.ToneGenerator.TONE_PROP_NACK,180);if(score>best)best=score;if(score>dailyBest){dailyBest=score;prefs.edit().putInt("daily_"+dayKey(),dailyBest).apply()};bank+=runShards;streak++;lifetimeBest=max(lifetimeBest,score);prefs.edit().putInt("lifetimeShards",prefs.getInt("lifetimeShards",0)+runShards).putFloat("bestTime",max(elapsedBest(),elapsed)).apply();save();haptic(70)}
    private fun switchPhase(){phase=1-phase;soundCue(android.media.ToneGenerator.TONE_PROP_BEEP2,55);haptic(9);burst(width/2f,height*.79f,if(phase==0)cyan else violet)}
    fun pauseFromLifecycle(){if(screen==Screen.PLAY)screen=Screen.PAUSE;lastFrame=0L}
    fun handleBack():Boolean{when(screen){Screen.HOME->return false;Screen.PLAY->screen=Screen.PAUSE;Screen.PAUSE,Screen.OVER->screen=Screen.HOME;Screen.PRIVACY->screen=Screen.SETTINGS;else->screen=Screen.HOME};lastFrame=0L;invalidate();return true}
    fun resumeFromLifecycle(){lastFrame=SystemClock.uptimeMillis()}
    override fun onTouchEvent(e:MotionEvent):Boolean{if(e.action!=MotionEvent.ACTION_UP)return true;val x=e.x;val y=e.y;val w=width.toFloat();val h=height.toFloat();when(screen){
        Screen.HOME->{if(y>h*.74f&&y<h*.85f){dailyRun=false;startRun()} else if(y>h*.86f&&y<h*.94f){if(x<w*.43f)screen=Screen.GARAGE else if(x<w*.82f){dailyRun=true;startRun()}}else if(y>h*.94f){if(x<w*.5f)screen=Screen.MISSIONS else screen=Screen.SETTINGS}}
        Screen.PLAY->{if(!tutorialSeen&&tutorialStep<3&&y>h*.27f&&y<h*.49f){tutorialStep++;if(tutorialStep>=3){tutorialSeen=true;prefs.edit().putBoolean("tutorial",true).apply()}}else if(y<h*.19f&&x>w*.82f){screen=Screen.PAUSE;lastFrame=0L}else if(y<h*.20f&&x>w*.36f&&x<w*.64f)switchPhase()else if(x<w*.5f)lane=(lane-1).coerceAtLeast(0)else lane=(lane+1).coerceAtMost(2);haptic(7)}
        Screen.PAUSE->{if(y>h*.60f&&y<h*.72f){screen=Screen.PLAY;lastFrame=SystemClock.uptimeMillis()}else if(y>h*.72f){screen=Screen.HOME;gates.clear()}}
        Screen.OVER->{if(y>h*.64f&&y<h*.76f)startRun()else if(y>h*.76f){screen=Screen.HOME;gates.clear()}}
        Screen.GARAGE->{if(y>h*.57f&&y<h*.68f){selectedCore=if(x<w/2)(selectedCore+5)%6 else(selectedCore+1)%6;save()}else if(y>h*.69f&&y<h*.80f){if(owned.contains(selectedCore.toString())){prefs.edit().putInt("core",selectedCore).apply();save()}else if(bank>=coreCosts[selectedCore]){bank-=coreCosts[selectedCore];owned.add(selectedCore.toString());save()}}else if(y>h*.87f)screen=Screen.HOME}
        Screen.MISSIONS->{if(y>h*.87f)screen=Screen.HOME else {val index=when {y>h*.25f&&y<h*.37f->0;y>h*.41f&&y<h*.53f->1;y>h*.57f&&y<h*.69f->2;else->-1};if(index>=0){val done=when(index){0->elapsedBest()>=30f;1->prefs.getInt("lifetimeShards",0)>=15;else->lifetimeBest>=50};if(done&&!claimed.contains(index.toString())){val reward=listOf(40,50,60)[index];bank+=reward;claimed.add(index.toString());save();soundCue(android.media.ToneGenerator.TONE_PROP_ACK,100);haptic(20)}}}}
        Screen.SETTINGS->{if(y>h*.25f&&y<h*.42f)sound=!sound else if(y<h*.57f&&y>h*.42f)haptics=!haptics else if(y<h*.72f&&y>h*.57f)reduced=!reduced else if(y>h*.72f&&y<h*.86f)screen=Screen.PRIVACY else if(y>h*.87f)screen=Screen.HOME;save()}
        Screen.PRIVACY->{if(y>h*.82f)screen=Screen.SETTINGS}
    };invalidate();return true}
}
