package com.jarvis.phone

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Native cross-app floating Dynamic Island for ANSH.
 *
 * The React DynamicIsland.jsx renders smoothly while ANSH is in front; the moment the
 * user leaves ANSH (Home screen, WhatsApp, YouTube, etc.), this overlay keeps the live
 * Dynamic Island visible at the top notch whenever ANSH is active (listening, thinking,
 * working, speaking) or within 5 s of finishing a reply.
 *
 * Uses TYPE_ACCESSIBILITY_OVERLAY when Accessibility is enabled (zero extra permission),
 * falling back to TYPE_APPLICATION_OVERLAY when "Display over other apps" is granted.
 * Excluded from screenshots via [rect] inside JarvisAccessibilityService.ownOverlayRects.
 */
internal object DynamicIslandOverlay {
    private const val TAG = "AnshIsland"
    private const val AUTO_HIDE_MS = 5_000L

    private val main = Handler(Looper.getMainLooper())

    @Volatile private var wanted = false
    @Volatile private var isActive = false
    @Volatile private var isExpanded = false
    @Volatile private var status = "idle"
    @Volatile private var title = ""
    @Volatile private var body = ""
    @Volatile private var lastRect: Rect? = null

    private var rootView: View? = null
    private var addedWm: WindowManager? = null
    private var addedWithA11y = false
    private var appCtx: Context? = null

    private val autoHideRunnable = Runnable {
        if (!isActive) {
            wanted = false
            isExpanded = false
            status = "idle"
            removeOverlay()
        }
    }

    /** Called by PhonePlugin.islandState from the WebView. Thread-safe. */
    fun update(
        context: Context,
        visible: Boolean,
        active: Boolean,
        expanded: Boolean,
        status: String,
        title: String,
        body: String,
    ) {
        val ctx = context.applicationContext
        val nextWanted = visible || active
        val nextTitle = title.trim().take(200)
        val nextBody = body.trim().take(400)
        val unchanged = this.wanted == nextWanted &&
            this.isActive == active &&
            this.isExpanded == expanded &&
            this.status == status &&
            this.title == nextTitle &&
            this.body == nextBody

        appCtx = ctx
        this.wanted = nextWanted
        this.isActive = active
        this.isExpanded = expanded
        this.status = status
        this.title = nextTitle
        this.body = nextBody

        if (unchanged && (!nextWanted || AppFront.inFront || rootView != null)) {
            return
        }

        main.post {
            main.removeCallbacks(autoHideRunnable)
            if (!this.wanted) {
                removeOverlay()
                return@post
            }
            if (!this.isActive) {
                main.postDelayed(autoHideRunnable, AUTO_HIDE_MS)
            }
            if (AppFront.inFront) {
                // Inside ANSH: React DynamicIsland handles the UI (no double island).
                removeOverlay()
            } else {
                renderOverlay(ctx)
            }
        }
    }

    /** Called on the main thread when MainActivity pauses or resumes. */
    fun onFrontChanged(context: Context, inFront: Boolean) {
        appCtx = context.applicationContext
        main.post {
            if (inFront) {
                removeOverlay()
            } else if (wanted) {
                renderOverlay(context.applicationContext)
            }
        }
    }

    /** Called when JarvisAccessibilityService unbinds or is destroyed. */
    fun onServiceStopped() {
        main.post {
            if (addedWithA11y) {
                removeOverlay()
                val ctx = appCtx
                if (ctx != null && wanted && !AppFront.inFront) {
                    renderOverlay(ctx)
                }
            }
        }
    }

    /** Clean teardown on plugin destroy. */
    fun destroy() {
        main.post {
            main.removeCallbacks(autoHideRunnable)
            wanted = false
            isActive = false
            removeOverlay()
        }
    }

    /** Safe screen rect painted out of Accessibility screenshots. */
    fun rect(): Rect? = lastRect

    private fun dp(ctx: Context, v: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            v.toFloat(),
            ctx.resources.displayMetrics,
        ).toInt()

    private fun topInsetPx(ctx: Context): Int {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val sb = if (id > 0) ctx.resources.getDimensionPixelSize(id) else dp(ctx, 28)
        return (sb + dp(ctx, 6)).coerceAtLeast(dp(ctx, 14))
    }

    private fun canUseAppOverlay(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(ctx)

    private fun openMainApp(ctx: Context) {
        runCatching {
            val intent = Intent().apply {
                setClassName(ctx.packageName, "com.ansh.ai.NativeMainActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            ctx.startActivity(intent)
        }
    }

    private fun dismissAll(ctx: Context) {
        main.removeCallbacks(autoHideRunnable)
        wanted = false
        isActive = false
        isExpanded = false
        status = "idle"
        JarvisAccessibilityService.stopTapSeq.incrementAndGet()
        AutonomySupervisorService.cancelActiveTask(ctx)
        removeOverlay()
    }

    private fun renderOverlay(ctx: Context) {
        val a11y = JarvisAccessibilityService.instance
        val useA11y = a11y != null
        val hostCtx: Context = when {
            useA11y -> a11y!!
            canUseAppOverlay(ctx) -> ctx
            else -> return
        }
        val wm = hostCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val windowType = when {
            useA11y -> WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else -> @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }

        // Rebuild cleanly so compact <-> expanded swaps reliably across OEM WindowManagers.
        removeOverlay()

        val view = if (isExpanded) buildExpandedCard(hostCtx, ctx) else buildCompactPill(hostCtx, ctx)
        val widthPx = if (isExpanded) {
            (hostCtx.resources.displayMetrics.widthPixels - dp(hostCtx, 24)).coerceAtMost(dp(hostCtx, 390))
        } else {
            WindowManager.LayoutParams.WRAP_CONTENT
        }
        val params = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = topInsetPx(hostCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            wm.addView(view, params)
            rootView = view
            addedWm = wm
            addedWithA11y = useA11y
            view.post {
                if (rootView === view && view.width > 0 && view.height > 0) {
                    val loc = IntArray(2).also(view::getLocationOnScreen)
                    lastRect = Rect(loc[0], loc[1], loc[0] + view.width, loc[1] + view.height)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "couldn't show island: ${e.message}")
            rootView = null
            addedWm = null
            addedWithA11y = false
            lastRect = null
        }
    }

    private fun removeOverlay() {
        val v = rootView ?: return
        val wm = addedWm
        rootView = null
        addedWm = null
        addedWithA11y = false
        lastRect = null
        if (wm != null) {
            runCatching { wm.removeView(v) }
        }
    }

    private fun buildCompactPill(hostCtx: Context, appContext: Context): View {
        val amber = Color.parseColor("#F5A623")
        val white = Color.parseColor("#F5F5F7")
        val row = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(hostCtx, 14), dp(hostCtx, 8), dp(hostCtx, 14), dp(hostCtx, 8))
            elevation = dp(hostCtx, 12).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(hostCtx, 999).toFloat()
                setColor(Color.parseColor("#F0060608"))
                setStroke(
                    dp(hostCtx, 1),
                    if (isActive) Color.parseColor("#66F5A623") else Color.parseColor("#29FFFFFF"),
                )
            }
            setOnClickListener {
                isExpanded = true
                renderOverlay(appContext)
            }
        }
        val dot = View(hostCtx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(hostCtx, 7), dp(hostCtx, 7)).apply {
                marginEnd = dp(hostCtx, 8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isActive) amber else white)
            }
        }
        val label = TextView(hostCtx).apply {
            text = if (isActive) "ANSH · ${shortStatus()}" else "ANSH"
            setTextColor(white)
            textSize = 12f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        row.addView(dot)
        row.addView(label)
        return row
    }

    private fun buildExpandedCard(hostCtx: Context, appContext: Context): View {
        val amber = Color.parseColor("#F5A623")
        val white = Color.parseColor("#F5F5F7")
        val muted = Color.parseColor("#99FFFFFF")

        val card = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(hostCtx, 16), dp(hostCtx, 13), dp(hostCtx, 16), dp(hostCtx, 14))
            elevation = dp(hostCtx, 16).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(hostCtx, 26).toFloat()
                setColor(Color.parseColor("#F514161B"))
                setStroke(
                    dp(hostCtx, 1),
                    if (isActive) Color.parseColor("#66F5A623") else Color.parseColor("#2A2E38"),
                )
            }
        }

        // Header row
        val hdr = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(hostCtx, 8) }
        }
        val dot = View(hostCtx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(hostCtx, 7), dp(hostCtx, 7)).apply {
                marginEnd = dp(hostCtx, 8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isActive) amber else white)
            }
        }
        val brand = TextView(hostCtx).apply {
            text = "ANSH"
            setTextColor(white)
            textSize = 11.5f
            letterSpacing = 0.14f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val collapse = TextView(hostCtx).apply {
            text = "⌃"
            setTextColor(white)
            textSize = 15f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(hostCtx, 28), dp(hostCtx, 28))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#14FFFFFF"))
            }
            setOnClickListener {
                isExpanded = false
                renderOverlay(appContext)
            }
        }
        hdr.addView(dot)
        hdr.addView(brand)
        hdr.addView(collapse)
        card.addView(hdr)

        if (title.isNotEmpty()) {
            card.addView(
                TextView(hostCtx).apply {
                    text = title
                    setTextColor(muted)
                    textSize = 12.5f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(hostCtx, 4) }
                },
            )
        }

        card.addView(
            TextView(hostCtx).apply {
                text = body.ifEmpty { shortStatus() }
                setTextColor(white)
                textSize = 14f
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(hostCtx, 12) }
            },
        )

        // Action row
        val actions = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val dismissBtn = TextView(hostCtx).apply {
            text = if (isActive) "Stop" else "Dismiss"
            setTextColor(Color.parseColor("#FF9494"))
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(hostCtx, 16), dp(hostCtx, 8), dp(hostCtx, 16), dp(hostCtx, 8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(hostCtx, 999).toFloat()
                setColor(Color.parseColor("#24FF5252"))
                setStroke(dp(hostCtx, 1), Color.parseColor("#4DFF5252"))
            }
            setOnClickListener { dismissAll(appContext) }
        }
        val spacer = View(hostCtx).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }
        val openBtn = TextView(hostCtx).apply {
            text = "Open ANSH"
            setTextColor(Color.parseColor("#08080A"))
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(hostCtx, 16), dp(hostCtx, 8), dp(hostCtx, 16), dp(hostCtx, 8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(hostCtx, 999).toFloat()
                setColor(white)
            }
            setOnClickListener {
                openMainApp(appContext)
                removeOverlay()
            }
        }
        actions.addView(dismissBtn)
        actions.addView(spacer)
        actions.addView(openBtn)
        card.addView(actions)

        return card
    }

    private fun shortStatus(): String = when (status) {
        "connecting" -> "Connecting…"
        "reconnecting" -> "Reconnecting…"
        "interrupted" -> "Listening…"
        "fallback" -> "Fallback voice"
        "error" -> "Voice error"
        "listening" -> "Listening…"
        "thinking", "processing" -> "Thinking…"
        "working" -> "Working…"
        "speaking" -> "Speaking…"
        else -> "Done."
    }
}
