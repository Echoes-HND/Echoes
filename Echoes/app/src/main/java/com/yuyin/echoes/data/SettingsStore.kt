package com.yuyin.echoes.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.yuyin.echoes.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "melody_settings")

/** 两套皮肤 + 跟随系统。 */
enum class ThemeMode(val key: String, val label: String, val description: String) {
    LIGHT("light", "明亮", "宣纸米白，日间清爽"),
    DARK("dark", "暗系", "夜墨青底，夜里不刺眼"),
    SYSTEM("system", "跟随系统", "随系统深浅色自动切换");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/**
 * 界面字体三选一：宋体走系统衬线，行楷与颜体随包内置。
 *
 * v1.5 删掉了楷书（ZCOOL XiaoWei）与行书（Long Cang），换成颜真卿《多宝塔碑》；
 * v1.5.1 行楷由 Ma Shan Zheng 换成「芒种至盛夏始两万行楷」，字口更利，21524 字。
 * 老用户存的 "kaishu" / "xingshu" 读不到会回落到宋体，不会崩。
 */
enum class FontStyle(val key: String, val label: String, val description: String) {
    SERIF("serif", "宋体", "系统衬线体，最克制"),
    KAI("kai", "行楷", "芒种行楷，落笔利落有锋"),
    YAN("yan", "颜体", "颜真卿多宝塔碑，丰腴厚重"),
    CUSTOM("custom", "自定义", "从手机里挑一个 ttf / otf 用上");

    companion object {
        fun fromKey(key: String?): FontStyle = entries.firstOrNull { it.key == key } ?: SERIF
    }
}

/**
 * 文字颜色十二选一。每色都给了亮/暗两套取值：
 * 同一个「朱红」在宣纸底上是印泥红，在夜墨底上要提亮才不会糊。
 * 后六色走传统色名（赭石、靛蓝、绛紫、茶褐、胭脂、秋香），凑齐 12 色正好四行三列。
 */
enum class FontColor(val key: String, val label: String, val light: Long, val dark: Long) {
    INK("ink", "墨黑", 0xFF1C1B18, 0xFFE8E3D6),
    SEAL("seal", "朱红", 0xFF95352B, 0xFFD9836C),
    DAI("dai", "黛青", 0xFF2E5663, 0xFF8EB4BE),
    PINE("pine", "松绿", 0xFF3A5340, 0xFF9CBBA5),
    GOLD("gold", "暗金", 0xFF7A5A22, 0xFFD8B46C),
    MOON("moon", "月白", 0xFF6F6B61, 0xFFF2ECDF),
    OCHRE("ochre", "赭石", 0xFF8A4B2A, 0xFFD99A72),
    INDIGO("indigo", "靛蓝", 0xFF2E4A78, 0xFF9BB5DC),
    PURPLE("purple", "绛紫", 0xFF5B3A5E, 0xFFC3A5C8),
    TEA("tea", "茶褐", 0xFF6B4B32, 0xFFC9A882),
    ROUGE("rouge", "胭脂", 0xFF9C3348, 0xFFE68C9B),
    AUTUMN("autumn", "秋香", 0xFF8A7A3A, 0xFFD6C583);

    fun argb(onDark: Boolean): Long = if (onDark) dark else light

    companion object {
        fun fromKey(key: String?): FontColor = entries.firstOrNull { it.key == key } ?: INK
    }
}

/**
 * 音效预设，按市面上播放器最常见的几档分类。
 *
 * [curve] 是五个锚点上的目标增益（单位毫贝 mB，正为提升、负为衰减），
 * 锚点频率依次是 60 / 230 / 910 / 3600 / 14000 Hz，
 * 实际设备频段数各不相同，播放时按频率在这些锚点之间线性插值。
 * [bassMoment] 是 BassBoost 的强度（0–1000）。
 */
enum class SoundEffect(
    val key: String,
    val label: String,
    val description: String,
    val curve: FloatArray,
    val bassMoment: Int
) {
    OFF("off", "原声", "关闭全部音效，听见文件本来的样子", floatArrayOf(0f, 0f, 0f, 0f, 0f), 0),
    BASS("bass", "低音增强", "低频抬 8dB，鼓点更沉", floatArrayOf(800f, 300f, 0f, -100f, 0f), 550),
    POP("pop", "流行", "人声靠前，主流流行适用", floatArrayOf(200f, 100f, 150f, 300f, 100f), 150),
    ROCK("rock", "摇滚", "两头翘，吉他与鼓更冲", floatArrayOf(520f, 300f, -120f, 360f, 420f), 300),
    JAZZ("jazz", "爵士", "暖中低频，贝斯与铜管柔和", floatArrayOf(350f, 150f, 0f, 150f, 250f), 200),
    CLASSICAL("classical", "古典", "几乎不动，只把弦乐尾音垫亮", floatArrayOf(100f, 100f, 0f, 100f, 200f), 60),
    VOCAL("vocal", "人声", "抬起 1–4kHz，认词最清楚", floatArrayOf(-300f, -150f, 420f, 460f, 0f), 0),
    NIGHT("night", "夜间", "压低高频，小音量也耐听", floatArrayOf(200f, 100f, 0f, -350f, -520f), 100),
    CUSTOM("custom", "自定义", "自己拧低频与清晰度两档", floatArrayOf(0f, 0f, 0f, 0f, 0f), 0);

    companion object {
        fun fromKey(key: String?): SoundEffect = entries.firstOrNull { it.key == key } ?: OFF
    }
}

/**
 * 桌面图标三选一。
 *
 * Android 没有「运行时换图标」这种 API，业界通用做法是 manifest 里放多个
 * activity-alias，各自带一套 icon，再用 PackageManager 启停其中一个。
 * 三个 alias 都不能同时关闭，否则应用会从桌面彻底消失，因此切换时
 * 先开目标、再关其余。
 */
enum class AppIcon(
    val key: String,
    val label: String,
    val description: String,
    val alias: String,
    val backgroundColorRes: Int,
    val foregroundRes: Int
) {
    INK(
        "ink", "墨底·音", "黑底行楷「音」，朱红绕梁印",
        "com.yuyin.echoes.IconInk", R.color.icon_ink_bg, R.mipmap.ic_icon_ink_fg
    ),
    ARC(
        "arc", "米白·弧", "宣纸上一道弧，留白最多",
        "com.yuyin.echoes.IconArc", R.color.icon_arc_bg, R.mipmap.ic_icon_arc_fg
    ),
    YUYIN(
        "yuyin", "米白·余音", "宋体「余音」两字，最直白",
        "com.yuyin.echoes.IconYuyin", R.color.icon_yuyin_bg, R.mipmap.ic_icon_yuyin_fg
    );

    companion object {
        fun fromKey(key: String?): AppIcon = entries.firstOrNull { it.key == key } ?: INK

        /** 真正去改桌面图标：目标 alias 打开，其余关闭。 */
        fun apply(context: Context, icon: AppIcon) {
            val manager = context.packageManager
            val packageName = context.packageName
            AppIcon.entries.forEach { entry ->
                val state = if (entry == icon) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                runCatching {
                    manager.setComponentEnabledSetting(
                        ComponentName(packageName, entry.alias),
                        state,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}

/** 界面上的一切可调项。所有字段都有默认值，读不到就按默认走。 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontStyle: FontStyle = FontStyle.SERIF,
    val fontColor: FontColor = FontColor.INK,
    val soundEffect: SoundEffect = SoundEffect.OFF,
    /** 自定义音效的低频量 0–8 */
    val customBass: Int = 4,
    /** 自定义音效的清晰度 0–8 */
    val customClarity: Int = 4,
    /** 桌面图标 */
    val appIcon: AppIcon = AppIcon.INK,
    /** 自定义背景图在应用私有目录里的绝对路径，空串表示没设 */
    val backgroundPath: String = "",
    /** 自定义字体（ttf/otf）在应用私有目录里的绝对路径，空串表示没选 */
    val customFontPath: String = "",
    /** 自定义字体的原始文件名，只用于在设置页显示 */
    val customFontName: String = "",
    /** 歌手页用九宫格（true）还是列表（false），歌手页右上角那个键切换 */
    val artistGrid: Boolean = true
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val theme = stringPreferencesKey("theme_mode")
        val font = stringPreferencesKey("font_style")
        val fontColor = stringPreferencesKey("font_color")
        val sound = stringPreferencesKey("sound_effect")
        val customBass = intPreferencesKey("custom_bass")
        val customClarity = intPreferencesKey("custom_clarity")
        val icon = stringPreferencesKey("app_icon")
        val background = stringPreferencesKey("custom_background")
        val fontPath = stringPreferencesKey("custom_font_path")
        val fontName = stringPreferencesKey("custom_font_name")
        val albumGrid = booleanPreferencesKey("artist_grid")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.fromKey(prefs[Keys.theme]),
            fontStyle = FontStyle.fromKey(prefs[Keys.font]),
            fontColor = FontColor.fromKey(prefs[Keys.fontColor]),
            soundEffect = SoundEffect.fromKey(prefs[Keys.sound]),
            customBass = prefs[Keys.customBass] ?: 4,
            customClarity = prefs[Keys.customClarity] ?: 4,
            appIcon = AppIcon.fromKey(prefs[Keys.icon]),
            backgroundPath = prefs[Keys.background].orEmpty(),
            customFontPath = prefs[Keys.fontPath].orEmpty(),
            customFontName = prefs[Keys.fontName].orEmpty(),
            artistGrid = prefs[Keys.albumGrid] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.theme] = mode.key }
    }

    suspend fun setFontStyle(style: FontStyle) {
        context.settingsDataStore.edit { it[Keys.font] = style.key }
    }

    suspend fun setFontColor(color: FontColor) {
        context.settingsDataStore.edit { it[Keys.fontColor] = color.key }
    }

    suspend fun setSoundEffect(effect: SoundEffect) {
        context.settingsDataStore.edit { it[Keys.sound] = effect.key }
    }

    suspend fun setCustomBass(value: Int) {
        context.settingsDataStore.edit { it[Keys.customBass] = value.coerceIn(0, 8) }
    }

    suspend fun setCustomClarity(value: Int) {
        context.settingsDataStore.edit { it[Keys.customClarity] = value.coerceIn(0, 8) }
    }

    suspend fun setAppIcon(icon: AppIcon) {
        context.settingsDataStore.edit { it[Keys.icon] = icon.key }
    }

    /** 传空串即恢复默认氛围背景。 */
    suspend fun setBackgroundPath(path: String) {
        context.settingsDataStore.edit { it[Keys.background] = path }
    }

    /** 选好自定义字体后一并写入路径与名字，同时把字体样式切到「自定义」。 */
    suspend fun setCustomFont(path: String, name: String) {
        context.settingsDataStore.edit {
            it[Keys.fontPath] = path
            it[Keys.fontName] = name
            it[Keys.font] = FontStyle.CUSTOM.key
        }
    }

    /** 清掉自定义字体，回落到宋体。 */
    suspend fun clearCustomFont() {
        context.settingsDataStore.edit {
            it[Keys.fontPath] = ""
            it[Keys.fontName] = ""
            it[Keys.font] = FontStyle.SERIF.key
        }
    }

    /** 歌手页的排布：九宫格 / 列表，记在本地，下次打开还是上次那种。 */
    suspend fun setArtistGrid(grid: Boolean) {
        context.settingsDataStore.edit { it[Keys.albumGrid] = grid }
    }
}
