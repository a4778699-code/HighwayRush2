package com.abhishek.highwayrush

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import android.opengl.GLES20
import android.opengl.Matrix
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class MainActivity : Activity() {
    private lateinit var game: RaceView
    private lateinit var hud: TextView
    private val hudHandler = Handler(Looper.getMainLooper())
    private val hudUpdate = object : Runnable { override fun run() { if (::game.isInitialized) { hud.text = "HIGHWAY RUSH 3D     SPEED ${game.rendererGame.speed.toInt()} km/h     DISTANCE ${game.rendererGame.distance.toInt()} m"; hudHandler.postDelayed(this, 250) } } }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        game = RaceView(this)
        root.addView(game)
        hud = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 17f; typeface = Typeface.DEFAULT_BOLD
            text = "HIGHWAY RUSH 3D     SPEED 0 km/h     DISTANCE 0 m"
            setShadowLayer(5f, 2f, 2f, Color.BLACK)
            setPadding(18, 12, 18, 12)
        }
        root.addView(hud, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM; setPadding(18, 0, 18, 18) }
        fun control(label: String, weight: Float, action: (Boolean) -> Unit): Button {
            return Button(this).apply {
                text = label; textSize = 13f; alpha = .82f
                setOnTouchListener { _, e ->
                    when (e.action) { MotionEvent.ACTION_DOWN -> action(true); MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> action(false) }
                    true
                }
                layoutParams = LinearLayout.LayoutParams(0, 64, weight).apply { marginEnd = 8 }
            }
        }
        controls.addView(control("◀ LEFT", 1f) { game.left = it })
        controls.addView(control("DRIFT", 1f) { game.drift = it })
        controls.addView(control("NITRO", 1f) { game.nitro = it })
        controls.addView(control("BRAKE", 1f) { game.brake = it })
        controls.addView(control("RIGHT ▶", 1f) { game.right = it })
        root.addView(controls, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        hudHandler.post(hudUpdate)
    }
    override fun onResume() { super.onResume(); if (::game.isInitialized) game.onResume() }
    override fun onPause() { if (::game.isInitialized) game.onPause(); super.onPause() }
}

class RaceView(activity: Activity) : GLSurfaceView(activity) {
    val rendererGame = RaceRenderer()
    var left:Boolean=false; set(value) { field=value; rendererGame.left=value }
    var right:Boolean=false; set(value) { field=value; rendererGame.right=value }
    var nitro:Boolean=false; set(value) { field=value; rendererGame.nitro=value }
    var brake:Boolean=false; set(value) { field=value; rendererGame.brake=value }
    var drift:Boolean=false; set(value) { field=value; rendererGame.drift=value }
    init { setEGLContextClientVersion(2); setRenderer(rendererGame); renderMode = RENDERMODE_CONTINUOUSLY }
}

class RaceRenderer : GLSurfaceView.Renderer {
    private lateinit var shader: ShapeShader
    private val proj = FloatArray(16); private val view = FloatArray(16); private val vp = FloatArray(16); private val model = FloatArray(16); private val mvp = FloatArray(16)
    @Volatile var left=false; @Volatile var right=false; @Volatile var nitro=false; @Volatile var brake=false; @Volatile var drift=false
    @Volatile var steering = 0f
    @Volatile var speed = 0f
    @Volatile var distance = 0f
    @Volatile var crash = false
    private var last = 0L
    private var roadOffset = 0f
    private var lane = 0f
    private var scoreTime = 0f
    private val obstacles = Array(5) { floatArrayOf(Random.nextFloat()*3f-1.5f, -Random.nextFloat()*75f-12f) }
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(.43f,.72f,.91f,1f); GLES20.glEnable(GLES20.GL_DEPTH_TEST); shader=ShapeShader()
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { GLES20.glViewport(0,0,width,height); Matrix.perspectiveM(proj,0,58f,width.toFloat()/max(1,height),.1f,180f) }
    override fun onDrawFrame(gl: GL10?) {
        val now=SystemClock.elapsedRealtime(); val dt=if(last==0L) .016f else min(.05f,(now-last)/1000f); last=now
        val throttle = if (brake) .25f else if (nitro) 1.7f else 1f
        speed = (speed + (if(brake) -42f else 24f*throttle)*dt).coerceIn(0f,220f)
        distance += speed*dt/3.6f; roadOffset += speed*dt*.035f; scoreTime += dt
        val steerInput=(if(left) -1f else 0f)+(if(right) 1f else 0f)
        lane=(lane+steerInput*dt*2.6f).coerceIn(-2.35f,2.35f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        Matrix.setLookAtM(view,0,0f,5.1f,9.5f,0f,0f,-17f,0f,1f,0f); Matrix.multiplyMM(vp,0,proj,0,view,0)
        drawWorld(); drawCar()
        obstacles.forEach { o ->
            o[1]+=speed*dt*.12f
            if(o[1]>4f) { o[1]=-85f-Random.nextFloat()*25f; o[0]=Random.nextFloat()*4f-2f }
            if(o[1]>-1f && o[1]<2f && kotlin.math.abs(o[0]-lane)<.9f) speed=(speed-55f*dt).coerceAtLeast(0f)
            drawBox(o[0],.55f,o[1],.65f,1.05f,.8f, .9f,.28f,.08f)
        }
    }
    private fun drawWorld() {
        drawBox(0f,-.24f,-42f,90f,.3f,100f,.16f,.48f,.20f)
        drawBox(0f,-.02f,-42f,7.4f,.12f,100f,.18f,.18f,.20f)
        drawBox(-3.78f,.02f,-42f,.16f,.16f,100f,1f,.83f,.22f); drawBox(3.78f,.02f,-42f,.16f,.16f,100f,1f,.83f,.22f)
        for(i in 0..13) {
            val z=-5f-i*7.5f+(roadOffset%7.5f)
            drawBox(0f,.035f,z, .12f,.035f,2.1f, .95f,.93f,.78f)
            val side=if(i%2==0) -1f else 1f
            drawTree(side*6.3f,z-1f)
            drawTree(-side*8.5f,z-3f)
        }
        // distant low-poly mountain silhouettes
        for(i in 0..6) {
            val x=-28f+i*9f
            drawPyramid(x,2.8f,-65f,8f,7f,8f,.30f,.39f,.43f)
        }
    }
    private fun drawTree(x:Float,z:Float) {
        drawBox(x,.7f,z,.22f,1.4f,.22f,.28f,.16f,.08f)
        drawPyramid(x,2.2f,z,1.7f,2.8f,1.7f,.07f,.34f,.16f)
    }
    private fun drawCar() {
        val x=lane
        drawBox(x,.42f,1.0f,1.55f,.48f,2.6f,.05f,.30f,.86f)
        drawBox(x,.78f,.92f,1.08f,.5f,1.25f,.10f,.54f,.98f)
        drawBox(x-.82f,.25f,.25f,.18f,.45f,.48f,.035f,.035f,.04f)
        drawBox(x+.82f,.25f,.25f,.18f,.45f,.48f,.035f,.035f,.04f)
        drawBox(x-.82f,.25f,1.75f,.18f,.45f,.48f,.035f,.035f,.04f)
        drawBox(x+.82f,.25f,1.75f,.18f,.45f,.48f,.035f,.035f,.04f)
        drawBox(x-.48f,.48f,2.32f,.24f,.12f,.08f,1f,.9f,.55f)
        drawBox(x+.48f,.48f,2.32f,.24f,.12f,.08f,1f,.9f,.55f)
    }
    private fun drawBox(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,r:Float,g:Float,b:Float) {
        val v=floatArrayOf(-w/2,-h/2,-d/2, w/2,-h/2,-d/2, w/2,h/2,-d/2, -w/2,h/2,-d/2, -w/2,-h/2,d/2, w/2,-h/2,d/2, w/2,h/2,d/2, -w/2,h/2,d/2)
        val idx=intArrayOf(0,1,2,0,2,3,4,6,5,4,7,6,0,4,5,0,5,1,3,2,6,3,6,7,1,5,6,1,6,2,0,3,7,0,7,4)
        val verts=FloatArray(idx.size*3); for(i in idx.indices) { val k=idx[i]*3; verts[i*3]=v[k]+x; verts[i*3+1]=v[k+1]+y; verts[i*3+2]=v[k+2]+z }
        drawTriangles(verts,r,g,b)
    }
    private fun drawPyramid(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,r:Float,g:Float,b:Float) {
        val a=floatArrayOf(x-w/2,y,z-d/2, x+w/2,y,z-d/2, x+w/2,y,z+d/2, x-w/2,y,z+d/2, x,y+h,z)
        val ids=intArrayOf(0,1,4,1,2,4,2,3,4,3,0,4,0,2,1,0,3,2); val v=FloatArray(ids.size*3)
        for(i in ids.indices) { val k=ids[i]*3; v[i*3]=a[k];v[i*3+1]=a[k+1];v[i*3+2]=a[k+2] }; drawTriangles(v,r,g,b)
    }
    private fun drawTriangles(v:FloatArray,r:Float,g:Float,b:Float) {
        Matrix.setIdentityM(model,0); Matrix.multiplyMM(mvp,0,vp,0,model,0); shader.draw(v,mvp,r,g,b)
    }
}

private class ShapeShader {
    private val program:Int
    private val pos:Int; private val mvpLoc:Int; private val colorLoc:Int
    init {
        val vs="attribute vec4 aPosition; uniform mat4 uMVP; void main(){ gl_Position=uMVP*aPosition; }"
        val fs="precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }"
        val v=compile(GLES20.GL_VERTEX_SHADER,vs); val f=compile(GLES20.GL_FRAGMENT_SHADER,fs)
        program=GLES20.glCreateProgram(); GLES20.glAttachShader(program,v); GLES20.glAttachShader(program,f); GLES20.glLinkProgram(program)
        pos=GLES20.glGetAttribLocation(program,"aPosition"); mvpLoc=GLES20.glGetUniformLocation(program,"uMVP"); colorLoc=GLES20.glGetUniformLocation(program,"uColor")
    }
    private fun compile(type:Int,src:String):Int { val s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,src); GLES20.glCompileShader(s); return s }
    fun draw(vertices:FloatArray,mvp:FloatArray,r:Float,g:Float,b:Float) {
        val buf=ByteBuffer.allocateDirect(vertices.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer(); buf.put(vertices).position(0)
        GLES20.glUseProgram(program); GLES20.glEnableVertexAttribArray(pos); GLES20.glVertexAttribPointer(pos,3,GLES20.GL_FLOAT,false,12,buf)
        GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0); GLES20.glUniform4f(colorLoc,r,g,b,1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,vertices.size/3); GLES20.glDisableVertexAttribArray(pos)
    }
}
