package com.floatwindow.morebubblebutton.radial

import android.content.Context
import com.floatwindow.morebubblebutton.ModuleSettings
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.WindowManager
import java.lang.ref.WeakReference

/**
 * 轮盘设置读取（从 ModuleSettings 的跨进程镜像拿）。
 *
 * Z-Flow2 里这些是 `RemoteSettings` / `RadialTriggerSettings` 的 SharedPreferences 读写；
 * MoreBubbleButton 的设置全在 [ModuleSettings] 里（App 进程写，launcher 进程通过
 * SettingsProvider 游标读），这里只做一层类型转换 + 3 秒缓存。
 */
internal object RadialSettings {

    private const val CACHE_TTL_MS = 3_000L

    private class Snapshot(
        val enabled: Boolean,
        val config: RadialTriggerArea.Config,
        val apps: List<String>,
        val at: Long,
    )

    @Volatile
    private var snapshot: Snapshot? = null

    fun invalidate() {
        snapshot = null
    }

    private fun read(context: Context): Snapshot {
        val now = android.os.SystemClock.uptimeMillis()
        snapshot?.let { s ->
            if (now - s.at < CACHE_TTL_MS) return s
        }
        val config = runCatching {
            RadialTriggerArea.Config(
                centerXPercent = ModuleSettings.getRadialAreaX(context),
                centerYPercent = ModuleSettings.getRadialAreaY(context),
                widthPercent = ModuleSettings.getRadialAreaWidth(context),
                heightPercent = ModuleSettings.getRadialAreaHeight(context),
                mirror = ModuleSettings.getRadialAreaMirror(context),
            ).sanitized()
        }.getOrDefault(RadialTriggerArea.Config())
        val apps = runCatching {
            ModuleSettings.getRadialAppsRaw(context)
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
        val fresh = Snapshot(
            enabled = runCatching { ModuleSettings.isRadialGestureEnabled(context) }.getOrDefault(true),
            config = config,
            apps = apps,
            at = now,
        )
        snapshot = fresh
        return fresh
    }

    fun enabled(context: Context?): Boolean = context != null && read(context).enabled

    fun triggerConfig(context: Context): RadialTriggerArea.Config = read(context).config

    fun apps(context: Context): List<String> = read(context).apps
}

/**
 * 底角上滑轮盘的手势控制：按下判断触发区、移动决定是否展开、抬手提交选中项。
 *
 * 移植自 Z-Flow2 `RadialGestureController`（结构与判定逻辑保持一致），
 * 差别只在数据源：设置改成读 MoreBubbleButton 的 [ModuleSettings]，
 * 选中应用改成走 MoreBubbleButton 的气泡开启通道（[RadialLauncher]）。
 */
internal class RadialGestureController(private val host: Host) {

    interface Host {
        var radialGate: RadialGestureGate
        var radialOriginInsetX: Float
        var radialOriginInsetY: Float
        var radialPilferedThisGesture: Boolean
        var radialHookTarget: Any?
        var radialRevealAttempted: Boolean
        var radialEmptyToastShown: Boolean
        var radialUsedThisGesture: Boolean
        var radialLaunchedThisGesture: Boolean
        val radialWatchdogHandler: android.os.Handler
        val radialWatchdog: Runnable
        var activeGestureHandler: Any?

        fun debugLog(message: String)
    }

    /** 桌面根视图只用来做高斯模糊的目标；拿不到也不影响轮盘显示。 */
    private var radialParentRef: WeakReference<ViewGroup>? = null

    private fun displayBounds(context: Context): Pair<Int, Int> {
        return runCatching {
            val metrics = context.getSystemService(WindowManager::class.java)
                ?.currentWindowMetrics?.bounds
            if (metrics != null && metrics.width() > 0 && metrics.height() > 0) {
                metrics.width() to metrics.height()
            } else {
                val dm = context.resources.displayMetrics
                dm.widthPixels to dm.heightPixels
            }
        }.getOrElse {
            val dm = context.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    /**
     * ACTION_DOWN：判断这次按下是否落在触发区域里。
     *
     * 命中只说明「这次手势可能属于轮盘」；真正展开还要等「明显上滑」这个条件，
     * 所以单纯点一下不会弹轮盘。命中后只记两件事：命中所在的一侧（决定扇形朝哪开），
     * 以及圆心位置（触发区中心）。抢输入（[InputPilfer]）不在这里做。
     */
    fun armRadialGesture(
        context: Context?,
        event: MotionEvent,
        hookTarget: Any? = null,
    ) {
        host.radialUsedThisGesture = false
        host.radialLaunchedThisGesture = false
        host.radialRevealAttempted = false
        host.radialPilferedThisGesture = false
        host.radialHookTarget = hookTarget
        host.radialGate.reset()

        // DOWN 本应只有一根手指；多指事件不 arm，避免拿 index 0 的坐标猜触发区。
        if (event.pointerCount > 1) return

        if (context == null) {
            RadialTrace.log("down: no context raw=(${event.rawX.toInt()},${event.rawY.toInt()})")
            return
        }
        val (width, height) = displayBounds(context)
        val trigger = RadialSettings.triggerConfig(context)
        val hit = trigger.hit(
            x = event.rawX,
            y = event.rawY,
            widthPx = width.toFloat(),
            heightPx = height.toFloat(),
        )
        val corner = when {
            hit == null -> null
            hit.leftSide -> RadialCorner.BOTTOM_LEFT
            else -> RadialCorner.BOTTOM_RIGHT
        }
        val enabled = RadialSettings.enabled(context)

        if (hit != null) {
            RadialTrace.log(
                "down raw=(${event.rawX.toInt()},${event.rawY.toInt()}) " +
                    "screen=${width}x$height " +
                    "area=${
                        trigger.area(width.toFloat(), height.toFloat()).let {
                            "(${it.left.toInt()},${it.top.toInt()})-(${it.right.toInt()},${it.bottom.toInt()})"
                        }
                    } mirror=${trigger.mirror} " +
                    "enabled=$enabled corner=$corner " +
                    "thread=${Thread.currentThread().name} ctx=${context.javaClass.name}"
            )
        }

        if (!enabled) {
            if (hit != null) RadialTrace.log("skip: switch off")
            return
        }

        if (hit == null || corner == null) return

        val slop = runCatching {
            ViewConfiguration.get(context).scaledTouchSlop.toFloat() * 2f
        }.getOrDefault(24f).coerceAtLeast(12f)

        val gate = RadialGestureGate(revealSlopPx = slop)
        gate.arm(corner, event.rawX, event.rawY)
        host.radialGate = gate
        host.radialOriginInsetX = hit.originInsetX
        host.radialOriginInsetY = hit.originInsetY
        RadialTrace.log(
            "armed corner=$corner xy=(${event.rawX.toInt()},${event.rawY.toInt()}) " +
                "screen=${width}x$height slop=${slop.toInt()} " +
                "origin=(${hit.originInsetX.toInt()},${hit.originInsetY.toInt()})"
        )
        armRadialWatchdog()
        RadialMenuController.prewarm(context)
    }

    /**
     * 取桌面根视图，只作为高斯模糊的目标。
     */
    private fun resolveRadialParent(): ViewGroup? {
        radialParentRef?.get()?.takeIf { it.isAttachedToWindow }?.let { return it }
        resolveLauncherDecorView()?.let {
            radialParentRef = WeakReference(it)
            return it
        }
        return null
    }

    private fun resolveLauncherDecorView(): ViewGroup? {
        return runCatching {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val thread = activityThreadClass.getMethod("currentActivityThread").invoke(null)
                ?: return@runCatching null
            val records = getField(thread, "mActivities") as? Map<*, *>
                ?: return@runCatching null

            var fallback: ViewGroup? = null
            for (record in records.values) {
                if (record == null) continue
                val activity = getField(record, "activity") as? android.app.Activity ?: continue
                if (activity.isFinishing || activity.isDestroyed) continue
                val decor = activity.window?.decorView as? ViewGroup ?: continue
                if (!decor.isAttachedToWindow) continue
                val paused = runCatching { getField(record, "paused") as? Boolean ?: false }
                    .getOrDefault(false)
                if (paused) continue
                if (decor.hasWindowFocus()) return@runCatching decor
                if (fallback == null) fallback = decor
            }
            fallback
        }.getOrNull()
    }

    private fun getField(obj: Any, name: String): Any? {
        var c: Class<*>? = obj.javaClass
        while (c != null) {
            try {
                val f = c.getDeclaredField(name)
                f.isAccessible = true
                return f.get(obj)
            } catch (_: Throwable) {
                c = c.superclass
            }
        }
        return null
    }

    /** @return true 表示事件已被轮盘消费，调用方应立即返回。 */
    fun handleRadialMove(context: Context?, event: MotionEvent): Boolean {
        if (event.pointerCount > 1) {
            if (host.radialGate.isActive || RadialMenuController.isShowing) {
                RadialTrace.log("move: multi-pointer pointers=${event.pointerCount}, cancel radial")
                cancelRadialGesture(immediate = true)
            }
            return false
        }
        if (RadialMenuController.isShowing) {
            if (!host.radialGate.isActive) {
                RadialTrace.log("move: menu showing without gate, dismiss stale menu")
                RadialMenuController.dismiss(immediate = true)
                return false
            }
            armRadialWatchdog()
            RadialMenuController.updatePointer(event.rawX, event.rawY)
            return true
        }
        if (!host.radialGate.isActive) return false
        if (!host.radialGate.shouldReveal(event.rawX, event.rawY)) return false

        val ctx = context ?: return false
        if (!host.radialRevealAttempted) {
            host.radialRevealAttempted = true
            RadialTrace.log(
                "reveal try xy=(${event.rawX.toInt()},${event.rawY.toInt()}) " +
                    "down=(${host.radialGate.downX.toInt()},${host.radialGate.downY.toInt()})"
            )
        }

        val backdropRoot = resolveRadialParent()
        val (width, height) = displayBounds(ctx)
        val corner = host.radialGate.corner ?: return false

        val revealStartedAt = android.os.SystemClock.uptimeMillis()
        val shown = runCatching {
            RadialMenuController.reveal(
                ctx,
                backdropRoot,
                corner,
                width,
                height,
                host.radialOriginInsetX,
                host.radialOriginInsetY,
            )
        }.onFailure {
            RadialTrace.log("reveal threw ${it.javaClass.simpleName}:${it.message}")
        }.getOrDefault(false)
        val revealCost = android.os.SystemClock.uptimeMillis() - revealStartedAt
        if (revealCost >= 32L) {
            RadialTrace.log("reveal slow: ${revealCost}ms shown=$shown")
        }

        if (!shown) {
            val reason = RadialMenuController.lastFailureReason
            RadialTrace.log("reveal abort: $reason")
            maybeExplainRadialFailure(ctx, reason)
            if (RadialMenuController.isShowing) {
                RadialMenuController.dismiss(immediate = true)
            }
            host.radialGate.reset()
            host.radialPilferedThisGesture = false
            disarmRadialWatchdog()
            return false
        }

        if (!host.radialPilferedThisGesture) {
            host.radialPilferedThisGesture = true
            val displayId = runCatching { ctx.display?.displayId }
                .getOrNull() ?: android.view.Display.DEFAULT_DISPLAY
            val pilfered = runCatching { InputPilfer.pilfer(host.radialHookTarget, displayId) }
                .getOrDefault(false)
            RadialTrace.log("pilfer=${if (pilfered) "ok" else "unavailable"} display=$displayId")
        }

        host.radialGate.markRevealed()
        host.radialUsedThisGesture = true
        armRadialWatchdog()
        RadialMenuController.updatePointer(event.rawX, event.rawY)
        return true
    }

    /** @return true 表示这次手势由轮盘接管，原本的启动流程都应跳过。 */
    fun handleRadialUp(context: Context?): Boolean {
        if (!host.radialGate.isActive && !RadialMenuController.isShowing) return false
        val revealed = host.radialGate.isRevealed || RadialMenuController.isShowing
        if (host.radialGate.isActive && !revealed) {
            RadialTrace.log(
                "up: armed but never revealed " +
                    "down=(${host.radialGate.downX.toInt()},${host.radialGate.downY.toInt()})"
            )
        }
        commitRadialSelection(context)
        return revealed
    }

    private fun maybeExplainRadialFailure(context: Context, reason: String?) {
        if (reason == null) return
        val message = when {
            reason.startsWith("empty_favorites") ->
                "轮盘里还没有应用：请先在 MoreBubbleButton 里添加「轮盘应用」"
            else -> return
        }
        if (host.radialEmptyToastShown) return
        host.radialEmptyToastShown = true
        runCatching {
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }.onFailure {
            RadialTrace.log("toast failed ${it.javaClass.simpleName}")
        }
    }

    /** 提交当前选中项。必须幂等。 */
    fun commitRadialSelection(context: Context?) {
        val item = RadialMenuController.currentItem()
        val wasShowing = RadialMenuController.isShowing
        RadialMenuController.dismiss()
        disarmRadialWatchdog()
        if (!host.radialGate.finish()) return
        if (item == null) {
            if (wasShowing) RadialTrace.log("commit: no selection (cancelled)")
            return
        }
        val ctx = context ?: return
        RadialTrace.log("commit: pkg=${item.packageName} user=${item.userId}")
        if (item.isCurrentApp) {
            // 第 13 格「当前应用」：把现在前台的应用送进气泡。
            RadialLauncher.launchForeground(ctx)
        } else {
            RadialLauncher.launch(ctx, item.packageName, item.userId)
        }
        host.radialLaunchedThisGesture = true
    }

    fun cancelRadialGesture(immediate: Boolean = true) {
        RadialMenuController.dismiss(immediate = immediate)
        host.radialGate.finish()
        host.radialPilferedThisGesture = false
        disarmRadialWatchdog()
    }

    fun clearRadialState() {
        host.radialUsedThisGesture = false
        host.radialLaunchedThisGesture = false
        host.radialRevealAttempted = false
        host.radialPilferedThisGesture = false
        host.radialHookTarget = null
        host.radialGate.reset()
        disarmRadialWatchdog()
        RadialMenuController.dismiss(immediate = true)
    }

    fun armRadialWatchdog() {
        val timeout = if (host.radialGate.isRevealed) {
            RADIAL_REVEALED_TIMEOUT_MS
        } else {
            RADIAL_ARMED_TIMEOUT_MS
        }
        runCatching {
            host.radialWatchdogHandler.removeCallbacks(host.radialWatchdog)
            host.radialWatchdogHandler.postDelayed(host.radialWatchdog, timeout)
        }
    }

    fun disarmRadialWatchdog() {
        runCatching { host.radialWatchdogHandler.removeCallbacks(host.radialWatchdog) }
    }

    companion object {
        const val RADIAL_ARMED_TIMEOUT_MS = 2_000L
        const val RADIAL_REVEALED_TIMEOUT_MS = 6_000L
    }
}
