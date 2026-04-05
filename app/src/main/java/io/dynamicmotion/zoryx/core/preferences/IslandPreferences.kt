package io.dynamicmotion.zoryx.core.preferences

/**
 * Interface for island preferences storage.
 * Provides an abstraction layer over SharedPreferences for island configuration.
 */
interface IslandPreferences {
    
    /**
     * Horizontal offset of the island from center.
     */
    var islandX: Int
    
    /**
     * Vertical offset of the island from top.
     */
    var islandY: Int
    
    /**
     * Width of the island in density-independent pixels.
     */
    var islandWidth: Int
    
    /**
     * Height of the island in density-independent pixels.
     */
    var islandHeight: Int
    
    /**
     * Registers a listener for preference changes.
     * 
     * @param listener The listener to register
     */
    fun registerChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener)
    
    /**
     * Unregisters a preference change listener.
     * 
     * @param listener The listener to unregister
     */
    fun unregisterChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener)
}