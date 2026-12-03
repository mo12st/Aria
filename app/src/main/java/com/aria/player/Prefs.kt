package com.aria.player

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first

private val Context.ds: DataStore<Preferences> by preferencesDataStore("aria")

const val DEFAULT_EXCLUDED = "Recordings\nCall\nCalls\nNotifications\nRingtones\nAlarms\nWhatsApp Audio\nWhatsApp Voice Notes\nVoice Recorder\nVoice Notes"

data class Settings(
    val themeMode: Int = 2,
    val amoled: Boolean = false,
    val dynamic: Boolean = false,
    val accent: Int = 0,
    val language: String = "",
    val showLyrics: Boolean = true,
    val lyricsSize: Int = 22,
    val lyricsSync: Boolean = true,
    val lyricsAuto: Boolean = true,
    val keepScreenOn: Boolean = false,
    val speed: Float = 1f,
    val skipSilence: Boolean = false,
    val bass: Int = 0,
    val virtualizer: Int = 0,
    val minLenSec: Int = 30,
    val sort: Int = 0,
    val roundArt: Boolean = true,
    val artInLists: Boolean = true,
    val pauseOnUnplug: Boolean = true,
    val lyricsFolder: String = "",
    val gridColumns: Int = 2,
    val translateOn: Boolean = false,
    val translateLang: String = "ar",
    val translateAck: Boolean = false,
    val look: String = "streamline",
    val excluded: String = DEFAULT_EXCLUDED,
    val showHidden: Boolean = false,
    val homeSort: Int = 0,
    val translateProvider: Int = 0,
    val translateOnlineAck: Boolean = false,
    val profileName: String = "",
    val profilePhoto: String = "",
    val pluginsOn: String = "",
    val translateFirst: Boolean = false,
    val eqOn: Boolean = false,
    val eqPreset: Int = -1,
    val eqBands: String = "",
    val normalize: Boolean = false,
    val normGain: Int = 300,
    val ambientOn: Boolean = false,
    val adaptiveOn: Boolean = false,
    val spatialOn: Boolean = false,
    val spatialWidth: Int = 40,
    val fxPreset: Int = 0,
    val npStyle: Int = 3,
    val fxIntensity: Int = 100,
    val eightDMode: Int = 1,
)

object Prefs {
    private lateinit var ctx: Context
    fun init(c: Context) { ctx = c.applicationContext }

    private val THEME = intPreferencesKey("theme"); private val AMOLED = booleanPreferencesKey("amoled")
    private val DYN = booleanPreferencesKey("dyn"); private val ACC = intPreferencesKey("acc")
    private val LANG = stringPreferencesKey("lang"); private val SHOWLY = booleanPreferencesKey("showly")
    private val LYSIZE = intPreferencesKey("lysize"); private val LYSYNC = booleanPreferencesKey("lysync")
    private val LYAUTO = booleanPreferencesKey("lyauto"); private val KEEP = booleanPreferencesKey("keep")
    private val SPEED = floatPreferencesKey("speed"); private val SKIP = booleanPreferencesKey("skip")
    private val BASS = intPreferencesKey("bass"); private val VIRT = intPreferencesKey("virt")
    private val MINLEN = intPreferencesKey("minlen"); private val SORT = intPreferencesKey("sort")
    private val ROUND = booleanPreferencesKey("round"); private val ARTL = booleanPreferencesKey("artl")
    private val UNPLUG = booleanPreferencesKey("unplug"); private val LYFOLD = stringPreferencesKey("lyfolder")
    private val GRID = intPreferencesKey("grid")
    private val TRON = booleanPreferencesKey("tron"); private val TRLANG = stringPreferencesKey("trlang"); private val TRACK = booleanPreferencesKey("track"); private val LOOK = stringPreferencesKey("look"); private val EXCL = stringPreferencesKey("excl"); private val HID = booleanPreferencesKey("hid"); private val HSORT = intPreferencesKey("hsort"); private val TRPROV = intPreferencesKey("trprov"); private val TRONL = booleanPreferencesKey("tronl"); private val PNAME = stringPreferencesKey("pname"); private val PPHOTO = stringPreferencesKey("pphoto"); private val PLON = stringPreferencesKey("plon"); private val TRFIRST = booleanPreferencesKey("trfirst")
    private val EQON = booleanPreferencesKey("eqon"); private val EQPRESET = intPreferencesKey("eqpreset"); private val EQBANDS = stringPreferencesKey("eqbands"); private val NORM = booleanPreferencesKey("norm"); private val NORMGAIN = intPreferencesKey("normgain"); private val AMBIENT = booleanPreferencesKey("ambienton"); private val ADAPTIVE = booleanPreferencesKey("adaptiveon")
    private val SPATON = booleanPreferencesKey("spaton"); private val SPATW = intPreferencesKey("spatw"); private val FXPRE = intPreferencesKey("fxpreset"); private val NPSTYLE = intPreferencesKey("npstyle"); private val FXINT = intPreferencesKey("fxintensity"); private val EIGHTD = intPreferencesKey("eightdmode")

    val settings: Flow<Settings> get() = ctx.ds.data.map { p ->
        val d = Settings()
        Settings(
            p[THEME] ?: d.themeMode, p[AMOLED] ?: d.amoled, p[DYN] ?: d.dynamic, p[ACC] ?: d.accent,
            p[LANG] ?: d.language, p[SHOWLY] ?: d.showLyrics, p[LYSIZE] ?: d.lyricsSize, p[LYSYNC] ?: d.lyricsSync,
            p[LYAUTO] ?: d.lyricsAuto, p[KEEP] ?: d.keepScreenOn, p[SPEED] ?: d.speed, p[SKIP] ?: d.skipSilence,
            p[BASS] ?: d.bass, p[VIRT] ?: d.virtualizer, p[MINLEN] ?: d.minLenSec, p[SORT] ?: d.sort,
            p[ROUND] ?: d.roundArt, p[ARTL] ?: d.artInLists, p[UNPLUG] ?: d.pauseOnUnplug,
            p[LYFOLD] ?: d.lyricsFolder, p[GRID] ?: d.gridColumns,
            p[TRON] ?: d.translateOn, p[TRLANG] ?: d.translateLang, p[TRACK] ?: d.translateAck, p[LOOK] ?: d.look, p[EXCL] ?: d.excluded, p[HID] ?: d.showHidden, p[HSORT] ?: d.homeSort, p[TRPROV] ?: d.translateProvider, p[TRONL] ?: d.translateOnlineAck, p[PNAME] ?: d.profileName, p[PPHOTO] ?: d.profilePhoto, p[PLON] ?: d.pluginsOn, p[TRFIRST] ?: d.translateFirst,
            p[EQON] ?: d.eqOn, p[EQPRESET] ?: d.eqPreset, p[EQBANDS] ?: d.eqBands, p[NORM] ?: d.normalize, p[NORMGAIN] ?: d.normGain, p[AMBIENT] ?: d.ambientOn, p[ADAPTIVE] ?: d.adaptiveOn,
            p[SPATON] ?: d.spatialOn, p[SPATW] ?: d.spatialWidth, p[FXPRE] ?: d.fxPreset, p[NPSTYLE] ?: d.npStyle, p[FXINT] ?: d.fxIntensity, p[EIGHTD] ?: d.eightDMode,
        )
    }

    suspend fun edit(block: (MutablePreferences) -> Unit) { ctx.ds.edit { block(it) } }

    suspend fun setTheme(v: Int) = edit { it[THEME] = v }
    /** One-time upgrade to the v2 look: old looks, dynamic color and old accent indexes would hide it. */
    suspend fun migrateV2() = edit {
        val k = booleanPreferencesKey("v2migrated")
        if (it[k] != true) { it[k] = true; it[LOOK] = "streamline"; it[ACC] = 0; it[DYN] = false; it[AMOLED] = false; it[THEME] = 2 }
    }
    suspend fun setAmoled(v: Boolean) = edit { it[AMOLED] = v }
    suspend fun setDynamic(v: Boolean) = edit { it[DYN] = v }
    suspend fun setAccent(v: Int) = edit { it[ACC] = v }
    suspend fun setLanguage(v: String) = edit { it[LANG] = v }
    suspend fun setShowLyrics(v: Boolean) = edit { it[SHOWLY] = v }
    suspend fun setLyricsSize(v: Int) = edit { it[LYSIZE] = v }
    suspend fun setLyricsSync(v: Boolean) = edit { it[LYSYNC] = v }
    suspend fun setLyricsAuto(v: Boolean) = edit { it[LYAUTO] = v }
    suspend fun setKeepScreenOn(v: Boolean) = edit { it[KEEP] = v }
    suspend fun setSpeed(v: Float) = edit { it[SPEED] = v }
    suspend fun setSkipSilence(v: Boolean) = edit { it[SKIP] = v }
    suspend fun setBass(v: Int) = edit { it[BASS] = v }
    suspend fun setVirtualizer(v: Int) = edit { it[VIRT] = v }
    suspend fun setMinLen(v: Int) = edit { it[MINLEN] = v }
    suspend fun setSort(v: Int) = edit { it[SORT] = v }
    suspend fun setRoundArt(v: Boolean) = edit { it[ROUND] = v }
    suspend fun setArtInLists(v: Boolean) = edit { it[ARTL] = v }
    suspend fun setPauseOnUnplug(v: Boolean) = edit { it[UNPLUG] = v }
    suspend fun setLyricsFolder(v: String) = edit { it[LYFOLD] = v }
    suspend fun setGrid(v: Int) = edit { it[GRID] = v }
    suspend fun setTranslateOn(v: Boolean) = edit { it[TRON] = v }
    suspend fun setTranslateLang(v: String) = edit { it[TRLANG] = v }
    suspend fun setTranslateAck(v: Boolean) = edit { it[TRACK] = v }
    suspend fun setLook(v: String) = edit { it[LOOK] = v }
    suspend fun setExcluded(v: String) = edit { it[EXCL] = v }
    suspend fun setShowHidden(v: Boolean) = edit { it[HID] = v }
    suspend fun setHomeSort(v: Int) = edit { it[HSORT] = v }
    suspend fun setTranslateProvider(v: Int) = edit { it[TRPROV] = v }
    suspend fun setTranslateFirst(v: Boolean) = edit { it[TRFIRST] = v }
    suspend fun setPluginsOn(v: String) = edit { it[PLON] = v }
    suspend fun setProfileName(v: String) = edit { it[PNAME] = v }
    suspend fun setProfilePhoto(v: String) = edit { it[PPHOTO] = v }
    suspend fun setTranslateOnlineAck(v: Boolean) = edit { it[TRONL] = v }
    suspend fun setEqOn(v: Boolean) = edit { it[EQON] = v }
    suspend fun setEqPreset(v: Int) = edit { it[EQPRESET] = v }
    suspend fun setEqBands(v: String) = edit { it[EQBANDS] = v }
    suspend fun setNormalize(v: Boolean) = edit { it[NORM] = v }
    suspend fun setNormGain(v: Int) = edit { it[NORMGAIN] = v }
    suspend fun setAmbientOn(v: Boolean) = edit { it[AMBIENT] = v }
    suspend fun setAdaptiveOn(v: Boolean) = edit { it[ADAPTIVE] = v }
    suspend fun setSpatialOn(v: Boolean) = edit { it[SPATON] = v }
    suspend fun setSpatialWidth(v: Int) = edit { it[SPATW] = v }
    suspend fun setFxPreset(v: Int) = edit { it[FXPRE] = v }
    suspend fun setNpStyle(v: Int) = edit { it[NPSTYLE] = v }
    suspend fun setEightDMode(v: Int) = edit { it[EIGHTD] = v.coerceIn(0, 4) }
    suspend fun setFxIntensity(v: Int) = edit { it[FXINT] = v.coerceIn(0, 100) }

    private val SKIP_BACKUP = setOf("pphoto", "plon")

    /** All settings as JSON (type-tagged), without the photo path and installed-plugin list. */
    suspend fun dump(): org.json.JSONObject {
        val o = org.json.JSONObject()
        ctx.ds.data.first().asMap().forEach { (k, v) ->
            if (k.name in SKIP_BACKUP) return@forEach
            val type = when (v) { is Boolean -> "b"; is Int -> "i"; is Float -> "f"; is String -> "s"; else -> return@forEach }
            o.put(k.name, org.json.JSONObject().put("t", type).put("v", v))
        }
        return o
    }

    suspend fun restore(o: org.json.JSONObject): Int {
        var n = 0
        ctx.ds.edit { p ->
            o.keys().forEach { name ->
                if (name in SKIP_BACKUP) return@forEach
                val e = o.optJSONObject(name) ?: return@forEach
                when (e.optString("t")) {
                    "b" -> p[booleanPreferencesKey(name)] = e.getBoolean("v")
                    "i" -> p[intPreferencesKey(name)] = e.getInt("v")
                    "f" -> p[floatPreferencesKey(name)] = e.getDouble("v").toFloat()
                    "s" -> p[stringPreferencesKey(name)] = e.getString("v")
                    else -> return@forEach
                }
                n++
            }
        }
        return n
    }
}
