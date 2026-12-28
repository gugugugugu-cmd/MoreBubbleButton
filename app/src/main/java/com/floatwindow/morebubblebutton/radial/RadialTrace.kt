package com.floatwindow.morebubblebutton.radial

import android.util.Log

/**
 * 轮盘诊断日志。
 *
 * 默认打开：移植初期需要能看 logcat 定位问题。稳定之后可以改成 false
 * （[log] 是 inline + [ENABLED] 是 const，关掉时编译器会把整段调用连
 * 实参字符串拼接一起当死代码消除，热路径零开销）。
 *
 * 过滤：`adb logcat -s MoreBubbleRadial`
 */
internal object RadialTrace {

    const val TAG = "MoreBubbleRadial"

    /** 轮盘日志总开关。 */
    @PublishedApi
    internal const val ENABLED = true

    @Suppress("NOTHING_TO_INLINE")
    inline fun log(message: String) {
        if (!ENABLED) return
        runCatching { Log.i(TAG, "[radial] $message") }
    }
}
