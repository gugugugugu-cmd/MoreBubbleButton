package com.floatwindow.morebubblebutton;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import java.lang.reflect.Field;

/**
 * 横屏气泡适配：Android 17 气泡里放横屏应用。
 *
 * <h3>问题</h3>
 * 气泡里 freeform 任务的矩形完全由 {@code BubblePositioner} 的两个数决定：
 * <pre>
 *   BubbleStackView.updateExpandedView()
 *     宽 = BubbleExpandedView.getContentWidth()
 *          → BubblePositioner.getTaskViewContentWidth()   = mScreenRect.width() - padding
 *     高 = min(getExpandedViewHeight(), getMaxExpandedViewHeight())
 *          → getMaxExpandedViewHeight() = mPositionRect.height() - 顶部 / 气泡按钮 / 管理条
 *   TaskView.surfaceChanged() 用 TaskView 的 getBoundsOnScreen() 作为任务矩形
 *      → BubbleController$BubbleTaskViewController.setTaskBounds(controller, rect)
 *      → TaskViewTransitions.setTaskBounds → WCT.setBounds(task, rect)
 * </pre>
 * 手机竖屏时：宽 = 屏幕宽（例如 1080）、高 = 屏幕高（例如 2400）→ 一个竖长条。
 * 横屏应用（{@code screenOrientation=landscape} 的游戏、视频应用）被塞进去后
 * 按横屏排版、按竖屏尺寸裁切，就成了「上半截有内容、下半截黑」。
 *
 * <h3>做法</h3>
 * 当「系统竖屏 + 展开的气泡是横屏应用」时，把气泡的<b>最大展开高度</b>压到
 * {@code 宽度 / 16 * 9}。宽度仍然是系统算的屏幕宽，于是气泡高度体系
 * （updateHeight、getExpandedViewHeight、getExpandedViewY、TaskView 布局）
 * 整体变成 16:9 的横矩形，气泡外壳、底部按钮、收起、展开全屏保持官方逻辑。
 *
 * <p>旧版在 {@code TaskViewTransitions.prepareActivityOptions} 的 launch bounds 上
 * 做宽高互换，但那个矩形同时被 BubbleStackView 用来摆放 TaskView 自身，互换后
 * 气泡窗口也跟着变宽、溢出屏幕，所以没有效果。
 */
final class LandscapeBubble {
    private static final String TAG = MoreBubbleHookModule.class.getSimpleName();

    /** 横屏矩形的宽高比。 */
    static final float RATIO = 16f / 9f;

    private LandscapeBubble() {}

    /**
     * 当前 BubbleStackView 的弱引用。
     *
     * <p>为什么要在 getMaxExpandedViewHeight 里实时判断而不是缓存：应用请求方向是
     * 异步的（例如 GameMaker 应用在 onCreate 之后才 setRequestedOrientation），
     * 气泡刚展开时判断结果可能是 false；等方向确定后系统不会主动再刷一次
     * updateExpandedView。每次调用重新读一次，就没有这个时序问题。
     */
    private static volatile java.lang.ref.WeakReference<Object> sStackViewRef;

    static void rememberStackView(Object stackView) {
        if (stackView == null) return;
        java.lang.ref.WeakReference<Object> ref = sStackViewRef;
        if (ref != null && ref.get() == stackView) return;
        sStackViewRef = new java.lang.ref.WeakReference<>(stackView);
    }

    /**
     * 实时判断「当前展开的气泡是否需要横屏适配」。
     *
     * <p>每次调用都重新读一遍（设置开关 → 系统是否竖屏 → 气泡包名 → 方向判断），
     * 不做缓存：应用的方向可能在气泡展开后才确定，缓存会漏。
     */
    static boolean isLandscapeBubbleNeeded(Context ctx) {
        try {
            if (ctx == null) return false;
            if (!ModuleSettings.isLandscapeBubbleEnabled(ctx)) return false;
            if (!isSystemPortrait(ctx)) return false;
            java.lang.ref.WeakReference<Object> ref = sStackViewRef;
            Object stackView = ref != null ? ref.get() : null;
            if (stackView == null) return false;
            Object expanded = expandedBubbleOf(stackView);
            if (expanded == null) return false;
            String pkg = packageOfBubble(expanded);
            return pkg != null && isLandscapeApp(ctx, pkg);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 这个包是否把启动 Activity 固定在横屏。 */
    static boolean isLandscapeApp(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return false;
        try {
            PackageManager pm = ctx.getPackageManager();
            ActivityInfo info = null;
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch != null && launch.getComponent() != null) {
                try { info = pm.getActivityInfo(launch.getComponent(), 0); } catch (Throwable ignored) {}
            }
            if (info == null) {
                // 有些应用用 launcher alias，getLaunchIntentForPackage 拿不到 ActivityInfo
                try {
                    ActivityInfo[] all = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES).activities;
                    if (all != null) {
                        for (ActivityInfo a : all) {
                            if (a != null && a.exported && isLandscapeOrientation(a.screenOrientation)) {
                                info = a;
                                break;
                            }
                        }
                    }
                } catch (Throwable ignored) {}
            }
            if (info != null && isLandscapeOrientation(info.screenOrientation)) return true;
            // Manifest 里没写方向（常见于 GameMaker 引擎的应用，例如 Crashlands）：
            // 方向由引擎运行时读 assets/options.ini 决定。
            return isGameMakerLandscapeApp(ctx, pkg);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * GameMaker（YY) 引擎应用：方向不写在 Manifest，而在 assets/options.ini 里：
     * <pre>
     * OrientLandscape=-1      // 允许横屏
     * OrientPortrait=0        // 不允许竖屏
     * OrientLandscapeFlipped=-1
     * OrientPortraitFlipped=0
     * </pre>
     * RunnerActivity.RestrictOrientation() 运行时读这四项，再调
     * {@code setRequestedOrientation(SENSOR_LANDSCAPE)}。
     *
     * <p>Crashlands 就是这样：Manifest screenOrientation=0，但游戏是横屏的。
     * 这里只要「允许横屏 && 不允许竖屏」就判为横屏应用。
     */
    static boolean isGameMakerLandscapeApp(Context ctx, String pkg) {
        try {
            if (ctx == null || pkg == null || pkg.isEmpty()) return false;
            android.content.res.Resources res =
                    ctx.getPackageManager().getResourcesForApplication(pkg);
            if (res == null) return false;
            java.io.InputStream in;
            try {
                in = res.getAssets().open("options.ini");
            } catch (Throwable t1) {
                in = res.getAssets().open("assets/options.ini");
            }
            try {
                java.util.Properties props = new java.util.Properties();
                props.load(in);
                String ls = props.getProperty("OrientLandscape");
                String pt = props.getProperty("OrientPortrait");
                boolean allowLandscape = ls != null && !ls.trim().equals("0")
                        && !ls.trim().isEmpty();
                boolean allowPortrait = pt != null && !pt.trim().equals("0")
                        && !pt.trim().isEmpty();
                return allowLandscape && !allowPortrait;
            } finally {
                try { in.close(); } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean isLandscapeOrientation(int o) {
        return o == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                || o == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                || o == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                || o == ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE;
    }

    /** 系统当前是否竖屏。 */
    static boolean isSystemPortrait(Context ctx) {
        try {
            if (ctx == null) return true;
            return ctx.getResources().getConfiguration().orientation
                    != android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        } catch (Throwable t) {
            return true;
        }
    }

    /** 取某个 Bubble 的包名。Bubble.mPackageName 是 public 字段。 */
    static String packageOfBubble(Object bubble) {
        if (bubble == null) return null;
        Object pkg = getField(bubble, "mPackageName");
        return pkg instanceof String ? (String) pkg : null;
    }

    /**
     * 正在展开的气泡对象。
     * BubbleStackView.mExpandedBubble 的类型是 BubbleViewProvider：
     * 正常气泡是 Bubble（有 mPackageName），溢出抽屉是 BubbleOverflow（没有，返回 null 即不处理）。
     */
    static Object expandedBubbleOf(Object stackView) {
        return getField(stackView, "mExpandedBubble");
    }

    /**
     * 横屏应用被放进竖屏气泡时，给气泡的「最大展开高度」一个 16:9 上限。
     *
     * <p>系统给的高度上限是竖屏的屏幕高（例如 2400），宽度却是屏幕宽（例如 1080），
     * 于是任务矩形是个竖长条。横屏应用需要的是一个 16:9 的横矩形：
     * 高度 = 宽度 / 16 * 9（1080 → 608）。这个值整体压低气泡的展开高度，
     * getExpandedViewHeight / getMaxExpandedViewHeight / updateHeight 都跟着变。
     *
     * @param originalHeight 系统算出来的最大高度
     * @param contentWidth   同一 positioner 算出的任务宽度
     */
    static int capHeightForLandscapeBubble(Context ctx, int originalHeight, int contentWidth) {
        try {
            if (ctx == null) return originalHeight;
            if (!isLandscapeBubbleNeeded(ctx)) return originalHeight;
            if (contentWidth <= 0 || originalHeight <= 0) return originalHeight;
            int capped = Math.round(contentWidth / RATIO);
            if (capped <= 0) return originalHeight;
            return Math.min(originalHeight, capped);
        } catch (Throwable t) {
            return originalHeight;
        }
    }

    private static Object getField(Object obj, String name) {
        if (obj == null) return null;
        Class<?> c = obj.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(obj);
            } catch (Throwable ignored) {
                c = c.getSuperclass();
            }
        }
        return null;
    }
}
