package com.floatwindow.morebubblebutton.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.floatwindow.morebubblebutton.ModuleSettings
import com.floatwindow.morebubblebutton.MoreBubbleHookModule

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val scrollState = rememberScrollState()

    var menuEnabled by remember { mutableStateOf(ModuleSettings.isMenuEnabled(ctx)) }
    var actionBarEnabled by remember { mutableStateOf(ModuleSettings.isActionBarEnabled(ctx)) }
    var systemUiBubbleEnabled by remember { mutableStateOf(ModuleSettings.isSystemUiBubbleEnabled(ctx)) }
    var broadcastEnabled by remember { mutableStateOf(ModuleSettings.isBubbleBroadcastEnabled(ctx)) }
    var landscapeBubbleEnabled by remember { mutableStateOf(ModuleSettings.isLandscapeBubbleEnabled(ctx)) }
    var radialEnabled by remember { mutableStateOf(ModuleSettings.isRadialGestureEnabled(ctx)) }
    var radialX by remember { mutableFloatStateOf(ModuleSettings.getRadialAreaX(ctx).toFloat()) }
    var radialY by remember { mutableFloatStateOf(ModuleSettings.getRadialAreaY(ctx).toFloat()) }
    var radialW by remember { mutableFloatStateOf(ModuleSettings.getRadialAreaWidth(ctx).toFloat()) }
    var radialH by remember { mutableFloatStateOf(ModuleSettings.getRadialAreaHeight(ctx).toFloat()) }
    var radialMirror by remember { mutableStateOf(ModuleSettings.getRadialAreaMirror(ctx)) }
    var radialApps by remember { mutableStateOf(ModuleSettings.getRadialAppsRaw(ctx)) }
    var pickerOpen by remember { mutableStateOf(false) }
    var positionMode by remember { mutableIntStateOf(ModuleSettings.getPositionMode(ctx)) }
    var sliderX by remember { mutableFloatStateOf(ModuleSettings.getPosX(ctx).toFloat()) }
    var sliderY by remember { mutableFloatStateOf(ModuleSettings.getPosY(ctx).toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text = "消息气泡设置",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        Text(
            text = "功能开关",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            Column {
                SwitchPreferenceRow(
                    title = "任务卡片菜单",
                    subtitle = "在多任务界面点击 app 图标弹出的菜单中显示「消息气泡」",
                    checked = menuEnabled,
                    onCheckedChange = {
                        menuEnabled = it
                        ModuleSettings.setMenuEnabled(ctx, it)
                    }
                )
                HorizontalDivider()
                SwitchPreferenceRow(
                    title = "底部操作栏",
                    subtitle = "在多任务界面底部显示「消息气泡」按钮",
                    checked = actionBarEnabled,
                    onCheckedChange = {
                        actionBarEnabled = it
                        ModuleSettings.setActionBarEnabled(ctx, it)
                    }
                )
                HorizontalDivider()
                SwitchPreferenceRow(
                    title = "通知横幅气泡",
                    subtitle = "所有应用通知横幅右下角显示气泡图标",
                    checked = systemUiBubbleEnabled,
                    onCheckedChange = {
                        systemUiBubbleEnabled = it
                        ModuleSettings.setSystemUiBubbleEnabled(ctx, it)
                    }
                )
                HorizontalDivider()
                SwitchPreferenceRow(
                    title = "横屏气泡适配",
                    subtitle = "横屏应用放进气泡时，按横屏比例和方向排版（横屏游戏不再被裁成半屏）",
                    checked = landscapeBubbleEnabled,
                    onCheckedChange = {
                        landscapeBubbleEnabled = it
                        ModuleSettings.setLandscapeBubbleEnabled(ctx, it)
                    }
                )
                HorizontalDivider()
                SwitchPreferenceRow(
                    title = "气泡广播",
                    subtitle = "允许手势应用（如 GestureEVO）通过广播把应用直接送进气泡小窗；关闭后不再接收任何外部请求",
                    checked = broadcastEnabled,
                    onCheckedChange = {
                        broadcastEnabled = it
                        ModuleSettings.setBubbleBroadcastEnabled(ctx, it)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "底角上滑轮盘",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            Column {
                SwitchPreferenceRow(
                    title = "上滑轮盘",
                    subtitle = "在屏幕底角向上斜滑，扇形展开轮盘应用，松手把选中的应用送进气泡",
                    checked = radialEnabled,
                    onCheckedChange = {
                        radialEnabled = it
                        ModuleSettings.setRadialGestureEnabled(ctx, it)
                    }
                )
                HorizontalDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "触发区域（屏幕百分比）",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RadialSlider(
                        title = "横向位置（中心）",
                        value = radialX,
                        range = 0f..100f,
                        onValueChange = { radialX = it },
                        onCommit = { ModuleSettings.setRadialAreaX(ctx, radialX.toInt()) }
                    )
                    RadialSlider(
                        title = "纵向位置（中心）",
                        value = radialY,
                        range = 50f..100f,
                        onValueChange = { radialY = it },
                        onCommit = { ModuleSettings.setRadialAreaY(ctx, radialY.toInt()) }
                    )
                    RadialSlider(
                        title = "宽度",
                        value = radialW,
                        range = 6f..60f,
                        onValueChange = { radialW = it },
                        onCommit = { ModuleSettings.setRadialAreaWidth(ctx, radialW.toInt()) }
                    )
                    RadialSlider(
                        title = "高度",
                        value = radialH,
                        range = 4f..40f,
                        onValueChange = { radialH = it },
                        onCommit = { ModuleSettings.setRadialAreaHeight(ctx, radialH.toInt()) }
                    )
                    SwitchPreferenceRow(
                        title = "镜像到另一侧",
                        subtitle = "左右两个底角都可触发",
                        checked = radialMirror,
                        onCheckedChange = {
                            radialMirror = it
                            ModuleSettings.setRadialAreaMirror(ctx, it)
                        }
                    )
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("轮盘应用（${radialApps.split('\n').count { it.isNotBlank() }} / 12）",
                                style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "顺序即轮盘排列顺序，最多 12 个；第 13 格固定是「当前应用 → 气泡」",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { pickerOpen = true }) { Text("编辑") }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "位置微调",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "按钮显示行",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = positionMode == 0,
                        onClick = {
                            positionMode = 0
                            ModuleSettings.setPositionMode(ctx, 0)
                            try { MoreBubbleHookModule.applyPositionFromSettings(ctx) } catch (_: Throwable) {}
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        label = { Text("跟随原按钮") }
                    )
                    SegmentedButton(
                        selected = positionMode == 1,
                        onClick = {
                            positionMode = 1
                            ModuleSettings.setPositionMode(ctx, 1)
                            try { MoreBubbleHookModule.applyPositionFromSettings(ctx) } catch (_: Throwable) {}
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        label = { Text("第二行") }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "改动后回到多任务界面（或在多任务界面重新进入）生效。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))
                FineTuneSlider(
                    title = "X 轴（← 左 | 右 →）",
                    value = sliderX,
                    onValueChange = { sliderX = it },
                    onCommit = {
                        ModuleSettings.setPosX(ctx, sliderX.toInt())
                        try { MoreBubbleHookModule.applyPositionFromSettings(ctx) } catch (_: Throwable) {}
                    },
                    onStep = { delta ->
                        sliderX = (sliderX + delta).coerceIn(0f, 100f)
                        ModuleSettings.setPosX(ctx, sliderX.toInt())
                        try { MoreBubbleHookModule.applyPositionFromSettings(ctx) } catch (_: Throwable) {}
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                FineTuneSlider(
                    title = "Y 轴（↑ 上 | 下 ↓）",
                    value = sliderY,
                    onValueChange = { sliderY = it },
                    onCommit = {
                        ModuleSettings.setPosY(ctx, sliderY.toInt())
                        try { MoreBubbleHookModule.applyPositionFromSettings(ctx) } catch (_: Throwable) {}
                    },
                    onStep = { delta ->
                        sliderY = (sliderY + delta).coerceIn(0f, 100f)
                        ModuleSettings.setPosY(ctx, sliderY.toInt())
                        try { MoreBubbleHookModule.applyPositionFromSettings(ctx) } catch (_: Throwable) {}
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        sliderX = 50f
                        sliderY = 50f
                        ModuleSettings.setPosX(ctx, 50)
                        ModuleSettings.setPosY(ctx, 50)
                        try { MoreBubbleHookModule.applyPositionFromSettings(ctx) } catch (_: Throwable) {}
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("恢复默认 X/Y 位置")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                // 只重启 Launcher 与 SystemUI：模块会在这两个进程里重新加载
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    try {
                        val p = Runtime.getRuntime().exec(
                            arrayOf(
                                "su", "-c",
                                "killall com.google.android.apps.nexuslauncher com.android.launcher3 com.android.systemui 2>/dev/null; sleep 1"
                            )
                        )
                        p.waitFor()
                    } catch (_: Throwable) {}
                }, 300)
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("重启启动器 + 系统界面")
        }


    if (pickerOpen) {
        RadialAppPickerDialog(
            current = radialApps,
            onDismiss = { pickerOpen = false },
            onConfirm = { newRaw ->
                radialApps = newRaw
                ModuleSettings.setRadialAppsRaw(ctx, newRaw)
                pickerOpen = false
            }
        )
    }

        Spacer(modifier = Modifier.height(48.dp))
    }
}

@Composable
private fun FineTuneSlider(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onCommit: () -> Unit,
    onStep: (Float) -> Unit
) {
    Text(
        text = "$title: ${value.toInt()}%",
        style = MaterialTheme.typography.bodyMedium
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalIconButton(onClick = { onStep(-1f) }) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onCommit,
            valueRange = 0f..100f,
            steps = 99,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )
        FilledTonalIconButton(onClick = { onStep(1f) }) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun RadialSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onCommit: () -> Unit,
) {
    Text(
        text = "$title: ${value.toInt()}%",
        style = MaterialTheme.typography.bodyMedium
    )
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onCommit,
        valueRange = range,
        modifier = Modifier.fillMaxWidth()
    )
}


/** 选择器里的一行：包名 + 名称 + 已转成 ImageBitmap 的图标。 */
private data class PickerApp(
    val packageName: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.ImageBitmap?,
)

@Composable
private fun RadialAppPickerDialog(
    current: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val ctx = LocalContext.current
    // 应用清单/图标在后台线程加载：queryIntentActivities + 逐个 loadIcon/解码 在主线程
    // 要 3 秒左右（400 个应用），点开对话框会整屏卡住。这里先出空列表 + loading，
    // 后台填好后通过 State 重组。
    val appListState = remember { AppListLoader.state }
    LaunchedEffect(Unit) { AppListLoader.load(ctx) }
    val allApps = appListState.apps
    val selected = remember(current) {
        mutableStateListOf<String>().apply {
            addAll(current.split('\n').map { it.trim() }.filter { it.isNotEmpty() })
        }
    }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) allApps
        else allApps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }
    // 已勾选的置顶：先按 selected 里的顺序列出，再列其余应用。
    val pinned = remember(selected.toList(), query) {
        if (query.isNotBlank()) return@remember emptyList()
        selected.map { key ->
            val pkg = key.substringBefore('|')
            filtered.firstOrNull { it.packageName == pkg }
                ?: PickerApp(pkg, pkg, null)
        }
    }
    val rest = remember(selected.toList(), filtered) {
        filtered.filter { app -> selected.none { it.substringBefore('|') == app.packageName } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "选择轮盘应用（${selected.size}/12）",
                    modifier = Modifier.weight(1f)
                )
                // 刷新：忽略缓存重新扫描应用清单（装/卸应用后点一下就能看到变化）
                IconButton(
                    onClick = { AppListLoader.load(ctx, force = true) },
                    enabled = !appListState.loading
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新应用列表")
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("搜索应用") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (allApps.isEmpty() && appListState.loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("正在加载应用…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    if (pinned.isNotEmpty()) {
                        item(key = "header-pinned") {
                            PickerSectionHeader("已选（${pinned.size}）")
                        }
                        items(pinned, key = { "pin-${it.packageName}" }) { app ->
                            PickerAppRow(
                                app = app,
                                checked = true,
                                order = selected.indexOfFirst { it.substringBefore('|') == app.packageName } + 1,
                                onToggle = {
                                    selected.removeAll { it.substringBefore('|') == app.packageName }
                                },
                            )
                        }
                        if (rest.isNotEmpty()) {
                            item(key = "header-all") { PickerSectionHeader("全部应用") }
                        }
                    }
                    items(rest, key = { it.packageName }) { app ->
                        PickerAppRow(
                            app = app,
                            checked = false,
                            order = 0,
                            onToggle = {
                                if (selected.size >= 12) return@PickerAppRow
                                selected.add("${app.packageName}|0")
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected.joinToString("\n")) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun PickerSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun PickerAppRow(
    app: PickerApp,
    checked: Boolean,
    order: Int,
    onToggle: () -> Unit,
) {
    val label = app.label
    val icon = app.icon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Spacer(Modifier.width(8.dp))
        if (icon != null) {
            androidx.compose.foundation.Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp)
            )
        } else {
            Spacer(Modifier.size(32.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = if (order > 0) "$order. $label" else label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SwitchPreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * 选择器用的应用清单（进程级缓存）。
 *
 * 列表与图标在后台线程加载，界面只读 [state]：
 * - `apps` 加载完成后才有内容；在那之前界面显示 loading，不会卡住主线程；
 * - 图标是逐张解码的，全部解码完才一次性发布（避免每张都触发一次重组）。
 *
 * 只覆盖 queryIntentActivities(MAIN/LAUNCHER) 能看到的包 —— 目标 SDK 37 下
 * 依赖 Manifest 的 <queries> 声明，没有声明时这里就只能拿到少数几个应用。
 */
private object AppListLoader {
    class State {
        var apps by mutableStateOf<List<PickerApp>>(emptyList())
        var loading by mutableStateOf(false)
        /** 是否是先用缓存出的结果（刷新完成后会变 false）。 */
        var fromCache by mutableStateOf(false)
    }

    val state = State()
    private var loaded = false

    /**
     * 加载应用清单。
     *
     * 先用磁盘缓存立刻出结果（label + 图标位图都以 PNG 存），后台再刷新一次真实清单：
     * 这样第二次打开选择器是瞬时的，而且应用装了/卸了也会在后台被修正。
     *
     * @param force true = 忽略内存缓存、重新扫一遍并重写磁盘缓存（右上角刷新按钮）
     */
    fun load(ctx: android.content.Context, force: Boolean = false) {
        val appCtx = ctx.applicationContext ?: ctx
        if (!force && (loaded || state.loading)) return
        if (state.loading) return
        state.loading = true
        Thread({
            if (!force) {
                val cached = runCatching { AppListCache.read(appCtx) }.getOrNull()
                if (!cached.isNullOrEmpty()) {
                    state.apps = cached
                    state.fromCache = true
                }
            }
            val list = runCatching { scanApps(appCtx) }.getOrDefault(emptyList())
            if (list.isNotEmpty()) {
                state.apps = list
                state.fromCache = false
                runCatching { AppListCache.write(appCtx, list) }
            }
            state.loading = false
            loaded = true
        }, "mbb-app-list").apply { isDaemon = true }.start()
    }

    private fun scanApps(appCtx: android.content.Context): List<PickerApp> {
        val pm = appCtx.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val infos = pm.queryIntentActivities(intent, 0)
        val density = appCtx.resources.displayMetrics.density
        val iconSize = (48 * density).toInt().coerceIn(48, 192)
        return infos.mapNotNull { ri ->
            val ai = ri.activityInfo ?: return@mapNotNull null
            val label = runCatching { ri.loadLabel(pm).toString() }
                .getOrDefault(ai.packageName)
            val icon = runCatching { drawableToImageBitmap(ri.loadIcon(pm), iconSize) }
                .getOrNull()
            PickerApp(ai.packageName, label, icon)
        }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}

/**
 * 选择器的磁盘缓存：label 存 JSON，图标存 PNG 文件。
 *
 * 存在的意义：扫描 ~400 个应用、逐个解码图标要几秒。第一次扫描后把结果落盘，
 * 下次打开对话框直接读回（只读文本 + 文件，几十毫秒）。
 * 缓存目录在 App 自己的 cacheDir 下，不算隐私数据、也不参与备份。
 */
private object AppListCache {
    private const val LABELS_FILE = "radial_app_list.json"
    private const val ICON_DIR = "radial_app_icons"
    private const val MAX_CACHE_AGE_MS = 24 * 60 * 60 * 1000L

    fun read(ctx: android.content.Context): List<PickerApp>? {
        val dir = java.io.File(ctx.cacheDir, ICON_DIR)
        val file = java.io.File(ctx.cacheDir, LABELS_FILE)
        if (!file.exists()) return null
        if (System.currentTimeMillis() - file.lastModified() > MAX_CACHE_AGE_MS) return null
        val arr = runCatching {
            org.json.JSONArray(file.readText())
        }.getOrNull() ?: return null
        val result = ArrayList<PickerApp>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pkg = o.optString("packageName")
            if (pkg.isEmpty()) continue
            val label = o.optString("label", pkg)
            val iconName = o.optString("icon", "")
            val icon = if (iconName.isNotEmpty()) loadIcon(dir, iconName) else null
            result.add(PickerApp(pkg, label, icon))
        }
        return result.ifEmpty { null }
    }

    fun write(ctx: android.content.Context, apps: List<PickerApp>) {
        val dir = java.io.File(ctx.cacheDir, ICON_DIR)
        runCatching {
            if (dir.exists()) dir.listFiles()?.forEach { it.delete() } else dir.mkdirs()
            val arr = org.json.JSONArray()
            for (app in apps) {
                val o = org.json.JSONObject()
                o.put("packageName", app.packageName)
                o.put("label", app.label)
                val icon = app.icon
                if (icon != null) {
                    val name = app.packageName.replace('/', '_') + ".png"
                    val file = java.io.File(dir, name)
                    runCatching {
                        java.io.FileOutputStream(file).use { out ->
                            icon.asAndroidBitmap().compress(
                                android.graphics.Bitmap.CompressFormat.PNG, 100, out
                            )
                        }
                    }
                    o.put("icon", name)
                }
                arr.put(o)
            }
            java.io.File(ctx.cacheDir, LABELS_FILE).writeText(arr.toString())
        }
    }

    private fun loadIcon(dir: java.io.File, name: String): androidx.compose.ui.graphics.ImageBitmap? {
        val file = java.io.File(dir, name)
        if (!file.exists()) return null
        return runCatching {
            android.graphics.BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }
}

/** Drawable → ImageBitmap（Compose 画图标用）。 */
private fun drawableToImageBitmap(
    drawable: android.graphics.drawable.Drawable,
    size: Int = 96,
): androidx.compose.ui.graphics.ImageBitmap {
    val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}
