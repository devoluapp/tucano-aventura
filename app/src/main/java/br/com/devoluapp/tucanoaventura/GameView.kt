package br.com.devoluapp.tucanoaventura

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.util.ArrayList

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), Runnable {

    interface GameListener {
        fun onGameOver()
        fun onMilestone()
    }

    private var listener: GameListener? = null
    private var gameThread: Thread? = null
    @Volatile
    private var isPlaying = false
    private val holderSurface: SurfaceHolder = holder

    private var screenWidth = 0
    private var screenHeight = 0

    private var birdX = 0f
    private var birdY = 0f
    private var birdVelocity = 0f
    private var gravity = 0.6f
    private var flapStrength = -15f
    private val birdRadius = 35f

    private val obstacles = ArrayList<RectF>()
    private var obstacleSpeed = 6f
    private val obstacleWidth = 140f
    private var obstacleGap = 650f

    private var score = 0
    private var highScore = 0
    private var lives = 3
    private var isGameOver = false
    private var isWaitingToStart = true
    private var isLifeLost = false
    private var ticks = 0
    private var bonusLifeTicks = 0
    private var milestoneTriggerCount = 0
    private var currentPhase = 1

    private var backgroundBitmap: Bitmap? = null

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 80f
        textAlign = Paint.Align.CENTER
        setShadowLayer(8f, 2f, 2f, Color.BLACK)
    }

    private val obstaclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1C1C1C")
    }

    private val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
    }

    private val orangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF8C00")
    }

    private val yellowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFD700")
    }

    private val eyeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#333333")
    }

    init {
        highScore = context.getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
            .getInt("HighScore", 0)
    }

    fun setGameListener(listener: GameListener) {
        this.listener = listener
    }

    fun pause() {
        isPlaying = false
        try {
            gameThread?.join()
        } catch (_: InterruptedException) {}
    }

    fun resume() {
        if (!isPlaying) {
            isPlaying = true
            gameThread = Thread(this).apply { start() }
        }
    }

    fun resetGame() {
        birdY = screenHeight / 2f
        birdVelocity = 0f
        score = 0
        lives = 3
        ticks = 0
        isLifeLost = false
        bonusLifeTicks = 0
        obstacleSpeed = 6f
        gravity = 0.6f
        flapStrength = -15f
        obstacleGap = 650f
        obstacles.clear()
        spawnObstacle(screenWidth + 200f)
        isGameOver = false
        isWaitingToStart = true
        updateTheme()
    }

    private fun spawnObstacle(x: Float) {
        val minHeight = 150f
        val maxHeight = (screenHeight - obstacleGap) - minHeight
        val topHeight = (Math.random() * (maxHeight - minHeight)).toFloat() + minHeight
        val right = x + obstacleWidth
        obstacles.add(RectF(x, 0f, right, topHeight))
        obstacles.add(RectF(x, topHeight + obstacleGap, right, screenHeight.toFloat()))
    }

    private fun handleCrash() {
        milestoneTriggerCount++
        lives--
        if (lives <= 0) {
            isGameOver = true
            if (score > highScore) {
                highScore = score
                context.getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
                    .edit()
                    .putInt("HighScore", highScore)
                    .apply()
            }
            listener?.onGameOver()
            return
        }

        if (milestoneTriggerCount > 0 && milestoneTriggerCount % 10 == 0) {
            listener?.onMilestone()
        }

        isLifeLost = true
        isWaitingToStart = true
        obstacles.clear()
        spawnObstacle(screenWidth + 200f)
        birdY = screenHeight / 2f
        birdVelocity = 0f
    }

    private fun updateTheme() {
        val themeIndex = (score / 10) % 4
        currentPhase = (score / 10) + 1
        val resId = when (themeIndex) {
            0 -> R.drawable.bg_forest
            1 -> R.drawable.bg_sunset
            2 -> R.drawable.bg_night
            else -> R.drawable.bg_cyber
        }

        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        backgroundBitmap = BitmapFactory.decodeResource(context.resources, resId, options)

        when (themeIndex) {
            0 -> {
                obstaclePaint.color = Color.parseColor("#228B22")
                obstaclePaint.clearShadowLayer()
            }
            1 -> {
                obstaclePaint.color = Color.parseColor("#8B4513")
                obstaclePaint.clearShadowLayer()
            }
            2 -> {
                obstaclePaint.color = Color.parseColor("#FFD700")
                obstaclePaint.clearShadowLayer()
            }
            3 -> {
                obstaclePaint.color = Color.parseColor("#FF00FF")
                obstaclePaint.setShadowLayer(20f, 0f, 0f, obstaclePaint.color)
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        screenWidth = w
        screenHeight = h
        birdX = w / 3f
        resetGame()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return true
        if (isGameOver) return true

        if (isWaitingToStart) {
            isWaitingToStart = false
            isLifeLost = false
            birdVelocity = flapStrength
            return true
        }

        birdVelocity = flapStrength
        return true
    }

    override fun run() {
        while (isPlaying) {
            if (!isGameOver && !isWaitingToStart) {
                ticks++
                birdVelocity += gravity
                birdY += birdVelocity

                for (obs in obstacles) {
                    obs.left -= obstacleSpeed
                    obs.right -= obstacleSpeed
                }

                if (obstacles.isNotEmpty() && obstacles[0].right < 0f) {
                    obstacles.removeAt(0)
                    obstacles.removeAt(0)
                    score++

                    if (score > 0 && score % 10 == 0) {
                        if (lives < 10) {
                            lives++
                        }
                        bonusLifeTicks = 40
                    }

                    if (obstacleSpeed < 18f) {
                        obstacleSpeed += 0.3f
                    }
                    if (obstacleGap > 350f) {
                        obstacleGap -= 10f
                    }
                    if (gravity < 1.4f) {
                        gravity += 0.03f
                        flapStrength -= 0.15f
                    }
                    updateTheme()
                }

                val lastRight = if (obstacles.isEmpty()) screenWidth.toFloat() else obstacles[obstacles.size - 1].right + 550f
                if (obstacles.isEmpty() || obstacles[obstacles.size - 1].right < (screenWidth - 600f)) {
                    spawnObstacle(lastRight)
                }

                val birdBounds = RectF(
                    birdX - birdRadius + 10f,
                    birdY - birdRadius + 10f,
                    birdX + birdRadius - 10f,
                    birdY + birdRadius - 10f
                )

                if (birdY + birdRadius >= screenHeight || birdY - birdRadius <= 0f) {
                    handleCrash()
                } else {
                    for (obs in obstacles) {
                        if (RectF.intersects(birdBounds, obs)) {
                            handleCrash()
                            break
                        }
                    }
                }
            }

            if (holderSurface.surface.isValid) {
                val canvas = holderSurface.lockCanvas()
                if (canvas != null) {
                    val bg = backgroundBitmap
                    if (bg != null) {
                        canvas.drawBitmap(
                            bg,
                            Rect(0, 0, bg.width, bg.height),
                            Rect(0, 0, screenWidth, screenHeight),
                            null
                        )
                    } else {
                        canvas.drawColor(Color.parseColor("#111111"))
                    }

                    for (obs in obstacles) {
                        canvas.drawRect(obs, obstaclePaint)
                    }

                    // Draw Toucan
                    canvas.save()
                    var rotation = birdVelocity * 1.5f
                    if (rotation < -25f) rotation = -25f
                    else if (rotation > 45f) rotation = 45f
                    canvas.rotate(rotation, birdX, birdY)

                    canvas.drawOval(birdX - 25f, birdY - 10f, birdX + 15f, birdY + 25f, whitePaint)

                    val bodyPath = Path()
                    bodyPath.addOval(RectF(birdX - 35f, birdY - 25f, birdX + 25f, birdY + 20f), Path.Direction.CW)
                    canvas.drawPath(bodyPath, darkPaint)

                    canvas.drawCircle(birdX, birdY - 10f, 20f, darkPaint)
                    canvas.drawCircle(birdX - 5f, birdY + 5f, 18f, whitePaint)
                    canvas.drawCircle(birdX + 10f, birdY - 12f, 7f, whitePaint)
                    canvas.drawCircle(birdX + 13f, birdY - 12f, 3f, darkPaint)

                    // Upper Beak
                    val upperBeak = Path().apply {
                        moveTo(birdX + 22f, birdY - 15f)
                        lineTo(birdX + 70f, birdY - 5f)
                        lineTo(birdX + 75f, birdY + 5f)
                        lineTo(birdX + 25f, birdY + 5f)
                        close()
                    }
                    canvas.drawPath(upperBeak, orangePaint)

                    // Beak Tip
                    val beakTip = Path().apply {
                        moveTo(birdX + 60f, birdY - 8f)
                        lineTo(birdX + 75f, birdY - 5f)
                        lineTo(birdX + 75f, birdY + 5f)
                        lineTo(birdX + 65f, birdY + 5f)
                        close()
                    }
                    canvas.drawPath(beakTip, eyeDarkPaint)

                    // Lower Beak
                    val lowerBeak = Path().apply {
                        moveTo(birdX + 22f, birdY + 5f)
                        lineTo(birdX + 65f, birdY + 5f)
                        lineTo(birdX + 20f, birdY + 15f)
                        close()
                    }
                    canvas.drawPath(lowerBeak, yellowPaint)

                    // Wing Flap
                    val wingOffset = if (!isWaitingToStart) {
                        (Math.sin(ticks * (if (birdVelocity < 0f) 1.5 else 0.5)) * 20.0).toFloat()
                    } else 0f

                    val wingPath = Path().apply {
                        addOval(
                            RectF(birdX - 30f, (birdY - 5f) + wingOffset, birdX + 5f, (birdY + 20f) + wingOffset),
                            Path.Direction.CW
                        )
                    }
                    canvas.drawPath(wingPath, eyeDarkPaint)
                    canvas.restore()

                    // HUD Texts
                    val themeIndex = (score / 10) % 4
                    textPaint.textSize = 80f
                    if (themeIndex == 3) {
                        textPaint.color = Color.parseColor("#00FFFF")
                        textPaint.setShadowLayer(15f, 0f, 0f, textPaint.color)
                    } else {
                        textPaint.color = Color.WHITE
                        textPaint.setShadowLayer(8f, 2f, 2f, Color.BLACK)
                    }
                    canvas.drawText(context.getString(R.string.score, score), screenWidth / 2f, 150f, textPaint)

                    textPaint.textSize = 50f
                    canvas.drawText(context.getString(R.string.high_score, highScore), screenWidth / 2f, 220f, textPaint)
                    canvas.drawText(context.getString(R.string.lives, lives), screenWidth / 2f, 290f, textPaint)

                    textPaint.textSize = 45f
                    canvas.drawText(context.getString(R.string.phase, currentPhase), screenWidth / 2f, 80f, textPaint)

                    if (bonusLifeTicks > 0) {
                        bonusLifeTicks--
                        textPaint.textSize = 60f
                        textPaint.color = Color.parseColor("#39FF14")
                        textPaint.setShadowLayer(10f, 2f, 2f, Color.BLACK)
                        canvas.drawText(context.getString(R.string.extra_life_gained), screenWidth / 2f, 380f, textPaint)
                    }

                    if (isGameOver) {
                        textPaint.textSize = 90f
                        textPaint.color = Color.WHITE
                        textPaint.setShadowLayer(12f, 3f, 3f, Color.BLACK)
                        canvas.drawText(context.getString(R.string.game_over), screenWidth / 2f, screenHeight / 2f, textPaint)
                    } else if (isLifeLost && isWaitingToStart) {
                        textPaint.textSize = 60f
                        textPaint.color = Color.WHITE
                        textPaint.setShadowLayer(10f, 2f, 2f, Color.BLACK)
                        canvas.drawText(context.getString(R.string.life_lost), screenWidth / 2f, screenHeight / 2f, textPaint)
                    } else if (isWaitingToStart) {
                        textPaint.textSize = 80f
                        textPaint.color = Color.WHITE
                        textPaint.setShadowLayer(12f, 3f, 3f, Color.BLACK)
                        canvas.drawText(context.getString(R.string.tap_to_start), screenWidth / 2f, screenHeight / 2f, textPaint)
                    }

                    holderSurface.unlockCanvasAndPost(canvas)
                }
            }

            try {
                Thread.sleep(16L)
            } catch (_: InterruptedException) {}
        }
    }
}
