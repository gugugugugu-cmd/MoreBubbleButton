package com.floatwindow.morebubblebutton;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

import java.util.HashMap;
import java.util.Map;

public class ModuleSettings {
    public static final String PREFS_NAME = "morebubblebutton_settings";
    public static final String KEY_MENU_ENABLED = "menu_enabled";
    public static final String KEY_ACTION_BAR_ENABLED = "action_bar_enabled";
    public static final String KEY_SYSTEMUI_BUBBLE_ENABLED = "systemui_bubble_enabled";
    /** 气泡广播开关：允许手势应用（如 GestureEVO）通过广播把应用送进气泡小窗 */
    public static final String KEY_BUBBLE_BROADCAST_ENABLED = "bubble_broadcast_enabled";
    /** 操作栏按钮位置：0=跟随原按钮，1=第二行（可用 X/Y 微调） */
    public static final String KEY_POSITION_MODE = "position_mode";
    public static final String KEY_POS_X = "pos_x"; // 0-100，50=居中
    public static final String KEY_POS_Y = "pos_y"; // 0-100，50=居中
    /** 允许手势应用（GestureEVO）通过广播把应用送进气泡小窗 */
    public static final String KEY_EXTERNAL_TRIGGER_ENABLED = "external_trigger_enabled";
    /** 横屏适配：气泡内是横屏应用时，把气泡窗口比例和方向判断按横屏排版 */
    public static final String KEY_LANDSCAPE_BUBBLE_ENABLED = "landscape_bubble_enabled";
    private static final Uri SETTINGS_URI = SettingsProvider.CONTENT_URI;
    private static final long REMOTE_CACHE_MS = 250L;
    private static volatile long sRemoteCacheAt;
    private static volatile Map<String, String> sRemoteCache;

    private static SharedPreferences getPrefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static boolean isModuleContext(Context ctx) {
        return "com.floatwindow.morebubblebutton".equals(ctx.getApplicationContext().getPackageName());
    }

    private static Map<String, String> getRemoteSettings(Context ctx) {
        if (isModuleContext(ctx)) return null;
        long now = android.os.SystemClock.uptimeMillis();
        Map<String, String> cached = sRemoteCache;
        if (cached != null && now - sRemoteCacheAt < REMOTE_CACHE_MS) return cached;
        Cursor cursor = null;
        try {
            cursor = ctx.getContentResolver().query(SETTINGS_URI, null, null, null, null);
            if (cursor == null) return cached;
            Map<String, String> map = new HashMap<>();
            int keyIndex = cursor.getColumnIndex("key");
            int valueIndex = cursor.getColumnIndex("value");
            while (cursor.moveToNext()) {
                map.put(cursor.getString(keyIndex), cursor.getString(valueIndex));
            }
            sRemoteCache = map;
            sRemoteCacheAt = now;
            return map;
        } catch (Throwable ignored) {
            return cached;
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    public static void invalidateRemoteCache() {
        sRemoteCacheAt = 0;
        sRemoteCache = null;
    }

    private static boolean getBoolean(Context ctx, String key, boolean defValue) {
        Map<String, String> remote = getRemoteSettings(ctx);
        if (remote != null && remote.containsKey(key)) return "1".equals(remote.get(key));
        return getPrefs(ctx).getBoolean(key, defValue);
    }

    private static int getInt(Context ctx, String key, int defValue) {
        Map<String, String> remote = getRemoteSettings(ctx);
        if (remote != null && remote.containsKey(key)) {
            try { return Integer.parseInt(remote.get(key)); } catch (Throwable ignored) {}
        }
        return getPrefs(ctx).getInt(key, defValue);
    }

    public static boolean isMenuEnabled(Context ctx) {
        return getBoolean(ctx, KEY_MENU_ENABLED, true);
    }
    public static void setMenuEnabled(Context ctx, boolean v) {
        getPrefs(ctx).edit().putBoolean(KEY_MENU_ENABLED, v).apply();
    }

    public static boolean isActionBarEnabled(Context ctx) {
        return getBoolean(ctx, KEY_ACTION_BAR_ENABLED, true);
    }
    public static void setActionBarEnabled(Context ctx, boolean v) {
        getPrefs(ctx).edit().putBoolean(KEY_ACTION_BAR_ENABLED, v).apply();
    }

    /** 通知横幅气泡按钮开关 */
    public static boolean isSystemUiBubbleEnabled(Context ctx) {
        return getBoolean(ctx, KEY_SYSTEMUI_BUBBLE_ENABLED, true);
    }
    public static void setSystemUiBubbleEnabled(Context ctx, boolean v) {
        getPrefs(ctx).edit().putBoolean(KEY_SYSTEMUI_BUBBLE_ENABLED, v).apply();
    }

    /** 气泡广播开关（后台接收器是否注册 + 每次请求是否放行） */
    public static boolean isBubbleBroadcastEnabled(Context ctx) {
        return getBoolean(ctx, KEY_BUBBLE_BROADCAST_ENABLED, true);
    }
    public static void setBubbleBroadcastEnabled(Context ctx, boolean v) {
        getPrefs(ctx).edit().putBoolean(KEY_BUBBLE_BROADCAST_ENABLED, v).apply();
    }

    /** 0=跟随原按钮  1=第二行 */
    public static int getPositionMode(Context ctx) {
        return getInt(ctx, KEY_POSITION_MODE, 0);
    }
    public static void setPositionMode(Context ctx, int v) {
        getPrefs(ctx).edit().putInt(KEY_POSITION_MODE, v).apply();
    }

    /** X 轴 0-100，50=居中（含图标偏移补偿） */
    public static int getPosX(Context ctx) {
        return getInt(ctx, KEY_POS_X, 50);
    }
    public static void setPosX(Context ctx, int v) {
        getPrefs(ctx).edit().putInt(KEY_POS_X, clampPercent(v)).apply();
    }

    /** Y 轴 0-100，50=居中；数值越大越靠上 */
    public static int getPosY(Context ctx) {
        return getInt(ctx, KEY_POS_Y, 50);
    }
    public static void setPosY(Context ctx, int v) {
        getPrefs(ctx).edit().putInt(KEY_POS_Y, clampPercent(v)).apply();
    }

    private static int clampPercent(int v) {
        return Math.max(0, Math.min(100, v));
    }

    /** 手势外部触发（广播）开关 */
    public static boolean isExternalTriggerEnabled(Context ctx) {
        return getBoolean(ctx, KEY_EXTERNAL_TRIGGER_ENABLED, true);
    }
    public static void setExternalTriggerEnabled(Context ctx, boolean v) {
        getPrefs(ctx).edit().putBoolean(KEY_EXTERNAL_TRIGGER_ENABLED, v).apply();
    }

    /** 横屏气泡适配开关（默认开） */
    public static boolean isLandscapeBubbleEnabled(Context ctx) {
        return getBoolean(ctx, KEY_LANDSCAPE_BUBBLE_ENABLED, true);
    }
    public static void setLandscapeBubbleEnabled(Context ctx, boolean v) {
        getPrefs(ctx).edit().putBoolean(KEY_LANDSCAPE_BUBBLE_ENABLED, v).apply();
    }

}
