package com.floatwindow.morebubblebutton.radial

import android.content.Context
import android.view.InputEvent
import android.view.MotionEvent
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Launcher 输入流上的轮盘 Hook。
 *
 * 移植自 Z-Flow2 `LauncherSwipeAdapter.installInput` + `InputDispatchCoordinator`
 * 的轮盘部分。只保留轮盘需要的那一条链路：
 *
 * ```
 * TouchInteractionHandler.onInputEvent(InputEvent)   ← 入口（输入监视的副本）
 *   ├─ ACTION_DOWN          → armRadialGesture（判断触发区）
 *   ├─ ACTION_MOVE          → handleRadialMove（展开/更新指针/放弃）
 *   └─ ACTION_UP            → handleRadialUp（提交选中项）
 * ```
 *
 * 三条硬约束（Z-Flow2 踩过坑，照抄）：
 * 1. **不挂 InputEventReceiver 家族** —— 跳过它的方法体会连 finishInputEvent 一起跳过，
 *    事件永远不被 ack，5 秒后 InputDispatcher 报 `recents_animation_input_consumer
 *    is not responding`（ANR 记到 system 进程）。
 * 2. **只挂「单参数 InputEvent/MotionEvent」的实例方法**（onInputEvent / onMotionEvent）。
 * 3. 吞事件必须给出终态：看门狗超时只清理不提交。
 */
internal object RadialInputHook {

    private const val TAG = "MoreBubbleRadial"

    private val INPUT_CLASS_NAMES = listOf(
        "com.android.quickstep.TouchInteractionHandler",
        "com.android.quickstep.TouchInteractionService",
        "com.android.quickstep.TouchInteractionService\$TISBinder",
        "com.android.quickstep.inputconsumers.TouchInteractionInputConsumer",
        "com.android.quickstep.TouchInteractionInputConsumer",
        "com.android.quickstep.InputConsumerController",
    )

    private var installed = false
    private var controller: RadialGestureControllerImpl? = null

    private var appContextRef: java.lang.ref.WeakReference<Context>? = null
    private var lastInputTarget: java.lang.ref.WeakReference<Any>? = null

    /**
     * 取一个可用的 Context：优先从输入事件的对象上找（TouchInteractionHandler 继承 ContextWrapper，
     * 本身就能当 Context 用），找不到退回 ActivityThread.currentApplication()（Launcher 进程的 Application）。
     */
    private fun resolveContext(target: Any?): Context? {
        if (target is Context) return target
        if (target != null) {
            val outer = getFieldValue(target, "this\$0")
            if (outer is Context) return outer
            for (name in arrayOf("mContext", "context", "mService", "mContainer")) {
                val v = getFieldValue(target, name)
                if (v is Context) return v
            }
            runCatching {
                for (f in target.javaClass.declaredFields) {
                    if (!Context::class.java.isAssignableFrom(f.type)) continue
                    f.isAccessible = true
                    val v = f.get(target)
                    if (v is Context) return v
                }
            }
        }
        appContextRef?.get()?.let { return it }
        val resolved = runCatching {
            Class.forName("android.app.ActivityThread")
                .getMethod("currentApplication")
                .invoke(null) as? Context
        }.getOrNull()
        if (resolved != null) appContextRef = java.lang.ref.WeakReference(resolved)
        return resolved
    }

    private fun getFieldValue(obj: Any, name: String): Any? {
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

    /** 安装轮盘输入 Hook。每个 launcher 进程只装一次。 */
    fun install(module: XposedModule, cl: ClassLoader) {
        if (installed) return
        val ctrl = RadialGestureControllerImpl(module) { target ->
            // 优先用事件所在对象（TouchInteractionHandler 继承 ContextWrapper）当 Context，
            // 其次退回 Application。两者都拿不到就返回 null，轮盘本轮不展开。
            resolveContext(target)
        }
        controller = ctrl
        try {
            var count = 0
            val seen = HashSet<java.lang.reflect.Method>()
            for (name in INPUT_CLASS_NAMES) {
                val clazz = runCatching { cl.loadClass(name) }.getOrNull() ?: continue
                var depth = 0
                var current: Class<*>? = clazz
                while (current != null && depth < 4) {
                    val methods = runCatching { current.declaredMethods }.getOrNull().orEmpty()
                    for (m in methods) {
                        if (!isSingleInputEventParam(m)) continue
                        if (!seen.add(m)) continue
                        if (isEventReceiverClass(m.declaringClass)) continue
                        val hooked = runCatching {
                            module.hook(m).intercept { chain ->
                                val ev = chain.getArg(0)
                                if (ev is InputEvent) {
                                    lastInputTarget = java.lang.ref.WeakReference(chain.getThisObject())
                                    val handled = ctrl.onInputEvent(ev, chain.getThisObject())
                                    if (handled) return@intercept null
                                }
                                chain.proceed()
                            }
                            true
                        }.getOrDefault(false)
                        if (hooked) count++
                    }
                    current = runCatching { current.superclass }.getOrNull()
                    depth++
                }
            }
            if (count == 0) {
                android.util.Log.w(TAG, "[radial] no input entry hooked")
                return
            }
            installed = true
            android.util.Log.i(TAG, "[radial] input hooks installed count=$count")
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "[radial] install failed: ${t.message}")
        }
    }

    private fun isSingleInputEventParam(m: java.lang.reflect.Method): Boolean {
        if (m.returnType != Void.TYPE) return false
        if (java.lang.reflect.Modifier.isStatic(m.modifiers)) return false
        if (java.lang.reflect.Modifier.isAbstract(m.modifiers)) return false
        if (m.parameterTypes.size != 1) return false
        val p = m.parameterTypes[0]
        if (!InputEvent::class.java.isAssignableFrom(p)) return false
        return m.name == "onInputEvent" || m.name == "onMotionEvent"
    }

    private fun isEventReceiverClass(c: Class<*>): Boolean {
        var cur: Class<*>? = c
        while (cur != null && cur != Any::class.java) {
            val n = cur.name
            if (n.endsWith("InputEventReceiver") || n.contains("InputEventReceiver\$")) return true
            cur = runCatching { cur.superclass }.getOrNull()
        }
        return false
    }
}

/**
 * [RadialGestureController] 的宿主实现：持有运行态，把输入事件转成轮盘动作。
 */
internal class RadialGestureControllerImpl(
    private val module: XposedModule,
    private val contextProvider: (Any?) -> Context?,
) : RadialGestureController.Host {

    override var radialGate: RadialGestureGate = RadialGestureGate(24f)
    override var radialOriginInsetX: Float = 0f
    override var radialOriginInsetY: Float = 0f
    override var radialPilferedThisGesture: Boolean = false
    override var radialHookTarget: Any? = null
    override var radialRevealAttempted: Boolean = false
    override var radialEmptyToastShown: Boolean = false
    override var radialUsedThisGesture: Boolean = false
    override var radialLaunchedThisGesture: Boolean = false
    override var activeGestureHandler: Any? = null

    override val radialWatchdogHandler = android.os.Handler(android.os.Looper.getMainLooper())
    override val radialWatchdog = Runnable {
        RadialTrace.log("watchdog: gesture never finished state=${radialGate.state}")
        radialController.clearRadialState()
    }

    private val radialController = RadialGestureController(this)

    /** 被处理过的事件指纹，防同一事件被两个入口各跑一遍（父类/子类各挂了一次）。 */
    private var lastEventKey: Long = 0

    /** 处理一条输入事件；返回 true 表示事件被轮盘消费（调用方要跳过原方法体）。 */
    fun onInputEvent(event: InputEvent, thisObject: Any): Boolean {
        val motion = event as? MotionEvent ?: return false
        val key = eventKey(motion)
        if (key == lastEventKey) return false
        lastEventKey = key
        val ctx = contextProvider(thisObject)
        return when (motion.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (radialGate.isActive || RadialMenuController.isShowing) {
                    RadialTrace.log(
                        "down: reap stale gesture state=${radialGate.state} " +
                            "showing=${RadialMenuController.isShowing}"
                    )
                    radialController.clearRadialState()
                }
                radialController.armRadialGesture(ctx, motion, thisObject)
                radialGate.isActive
            }
            MotionEvent.ACTION_MOVE -> {
                if (radialController.handleRadialMove(ctx, motion)) return true
                if (radialGate.isActive) {
                    if (radialGate.shouldAbandon(motion.rawX, motion.rawY)) {
                        RadialTrace.log(
                            "abandon: direction rejected " +
                                "xy=(${motion.rawX.toInt()},${motion.rawY.toInt()}) " +
                                "down=(${radialGate.downX.toInt()},${radialGate.downY.toInt()})"
                        )
                        radialController.clearRadialState()
                        return false
                    }
                    radialController.armRadialWatchdog()
                    return true
                }
                false
            }
            MotionEvent.ACTION_UP -> {
                val wasHandled = radialGate.isActive || RadialMenuController.isShowing
                if (radialController.handleRadialUp(ctx)) return true
                wasHandled
            }
            MotionEvent.ACTION_CANCEL -> {
                if (radialGate.isActive || RadialMenuController.isShowing) {
                    radialController.cancelRadialGesture(immediate = true)
                }
                false
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                if (radialGate.isActive || RadialMenuController.isShowing) {
                    radialController.cancelRadialGesture(immediate = true)
                }
                false
            }
            else -> false
        }
    }

    private fun eventKey(e: MotionEvent): Long {
        return (e.eventTime shl 32) xor (e.downTime shl 16) xor e.actionMasked.toLong()
    }

    override fun debugLog(message: String) {
        RadialTrace.log(message)
    }
}
