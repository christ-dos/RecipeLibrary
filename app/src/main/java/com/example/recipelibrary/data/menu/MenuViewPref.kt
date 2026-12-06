package com.example.recipelibrary.data.menu

import android.content.SharedPreferences
import com.example.recipelibrary.ui.MenuViewMode

/**
 * Vue du menu retenue (spec 004) : « list » (défaut) ou « week ».
 * Préférence locale (fichier `menu_prefs`, clé `menu_view`), pas de table Room. Toute valeur inconnue donne la liste.
 */
class MenuViewPref(private val prefs: SharedPreferences) {

    fun read(): MenuViewMode = if (prefs.getString(KEY, null) == WEEK) MenuViewMode.WEEK else MenuViewMode.LIST

    fun write(mode: MenuViewMode) {
        prefs.edit().putString(KEY, if (mode == MenuViewMode.WEEK) WEEK else LIST).apply()
    }

    companion object {
        const val FILE = "menu_prefs"
        const val KEY = "menu_view"
        const val LIST = "list"
        const val WEEK = "week"
    }
}
