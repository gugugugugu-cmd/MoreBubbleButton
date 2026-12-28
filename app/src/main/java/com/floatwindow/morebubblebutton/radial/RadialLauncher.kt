package com.floatwindow.morebubblebutton.radial

import android.content.Context
import android.content.Intent

/**
 * 轮盘选中后把应用送进气泡。
 *
 * Z-Flow2 里这一步是发给它自己的启动器服务（`StartFreeformReceiver` → freeform 引擎）；
 * MoreBubbleButton 没有 freeform 引擎，它的「小窗」就是系统气泡，因此这里复用模块
 * 已有的气泡通道：向 `com.android.systemui` 发 [BubbleBroadcastBridge] 的显式广播，
 * 由 SystemUI 进程里的接收器调 `BubbleController.expandStackAndSelectAppBubble`。
 *
 * 这和 `BubbleBroadcastBridge` 的发送方白名单一致（模块自身包名在允许列表里）。
 * 发送失败（广播没投出去 / SystemUI 那边拒绝）时只记日志，不做其它兜底：
 * 兜底启动会把用户没选择的应用拉到前台。
 */
internal object RadialLauncher {

    fun launch(context: Context, packageName: String, userId: Int): Boolean {
        return runCatching {
            val intent = Intent(ACTION_SHOW_APP_BUBBLE).apply {
                setPackage("com.android.systemui")
                putExtra(EXTRA_PACKAGE, packageName)
                putExtra(EXTRA_USER_ID, userId)
                addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            }
            context.sendBroadcast(intent)
            true
        }.onFailure {
            RadialTrace.log("launch failed ${it.javaClass.simpleName}:${it.message}")
        }.getOrDefault(false)
    }

    /**
     * 「当前应用 → 气泡」：把现在屏幕前台的应用送进气泡。
     *
     * 前台应用的取法：`ActivityTaskManager.getTasks(1)` 的第一个任务。
     * 这时轮盘是挂在自己的 overlay 窗口上的，它不在任务栈里、也不会偷走 top；
     * 所以拿到的就是我们按下手势时那个应用（桌面、微信、游戏都行）。
     *
     * @return 是否提交成功（拿到包名 && 广播发出去）
     */
    fun launchForeground(context: Context): Boolean {
        val pkg = currentForegroundPackage(context) ?: run {
            RadialTrace.log("current app: no foreground package")
            return false
        }
        RadialTrace.log("current app -> bubble: $pkg")
        return launch(context, pkg, 0)
    }

    /**
     * 现在屏幕前台的应用包名。
     *
     * 用 `ActivityTaskManager.getTasks(1)` 拿栈顶任务 —— 它是 @hide 类，
     * SDK 里编不到，所以整条走反射（launcher 进程里它是可用的）。
     * 失败时退回 `ActivityManager.getRunningTasks(1)`（老 API，部分 ROM 仍可用）。
     */
    private fun currentForegroundPackage(context: Context): String? {
        val pkg = topTaskPackageViaAtm() ?: topTaskPackageViaAm(context)
        if (pkg.isNullOrEmpty()) return null
        // 桌面自己的任务不算「应用」：这时轮盘是空转，别把桌面送进气泡。
        if (IGNORED.contains(pkg)) return null
        return pkg
    }

    private fun topTaskPackageViaAtm(): String? {
        return runCatching {
            val atmClass = Class.forName("android.app.ActivityTaskManager")
            val service = atmClass.getMethod("getService").invoke(null) ?: return@runCatching null
            val tasks = atmClass.getMethod("getTasks", Int::class.javaPrimitiveType)
                .invoke(service, 1) as? List<*> ?: return@runCatching null
            val top = tasks.firstOrNull() ?: return@runCatching null
            taskTopPackage(top)
        }.getOrNull()
    }

    private fun topTaskPackageViaAm(context: Context): String? {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                ?: return@runCatching null
            @Suppress("DEPRECATION")
            val tasks = am.getRunningTasks(1) ?: return@runCatching null
            val top = tasks.firstOrNull() ?: return@runCatching null
            taskTopPackage(top)
        }.getOrNull()
    }

    /** 从一个 RunningTaskInfo 里取栈顶包名：topActivity 优先，退回 baseIntent。 */
    private fun taskTopPackage(task: Any): String? {
        val cls = task.javaClass
        val top = runCatching { cls.getField("topActivity").get(task) }
            .getOrNull() as? android.content.ComponentName
        val fromTop = top?.packageName
        if (!fromTop.isNullOrEmpty()) return fromTop
        val baseIntent = runCatching { cls.getField("baseIntent").get(task) }
            .getOrNull() as? android.content.Intent
        return baseIntent?.component?.packageName
    }

    /** 不当作「当前应用」的包名：桌面 / 系统 UI / 模块自己。 */
    private val IGNORED = setOf(
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher3",
        "com.android.systemui",
        "com.floatwindow.morebubblebutton",
    )

    const val ACTION_SHOW_APP_BUBBLE =
        "com.floatwindow.morebubblebutton.action.SHOW_APP_BUBBLE"
    const val EXTRA_PACKAGE = "packageName"
    const val EXTRA_USER_ID = "userId"
}
