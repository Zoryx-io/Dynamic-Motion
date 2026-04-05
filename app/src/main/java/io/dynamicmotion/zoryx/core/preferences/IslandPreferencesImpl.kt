package io.dynamicmotion.zoryx.core.preferences

import android.content.Context
import android.content.SharedPreferences
import io.dynamicmotion.zoryx.core.Constants

/**
 * Implementation of IslandPreferences using SharedPreferences.
 * Provides a clean interface for island configuration storage.
 */
class IslandPreferencesImpl(context: Context) : IslandPreferences {
    
    private val prefs: SharedPreferences = context.getSharedPreferences(
        Constants.Prefs.FILE_NAME,
        Context.MODE_PRIVATE
    )
    
    override var islandX: Int
        get() = prefs.getInt(Constants.Prefs.Keys.ISLAND_X, Constants.Prefs.Defaults.X)
        set(value) = prefs.edit().putInt(Constants.Prefs.Keys.ISLAND_X, value).apply()
    
    override var islandY: Int
        get() = prefs.getInt(Constants.Prefs.Keys.ISLAND_Y, Constants.Prefs.Defaults.Y)
        set(value) = prefs.edit().putInt(Constants.Prefs.Keys.ISLAND_Y, value).apply()
    
    override var islandWidth: Int
        get() = prefs.getInt(Constants.Prefs.Keys.ISLAND_WIDTH, Constants.Prefs.Defaults.WIDTH)
        set(value) = prefs.edit().putInt(Constants.Prefs.Keys.ISLAND_WIDTH, value).apply()
    
    override var islandHeight: Int
        get() = prefs.getInt(Constants.Prefs.Keys.ISLAND_HEIGHT, Constants.Prefs.Defaults.HEIGHT)
        set(value) = prefs.edit().putInt(Constants.Prefs.Keys.ISLAND_HEIGHT, value).apply()
    
    override fun registerChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }
    
    override fun unregisterChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }
}