package com.example.recipelibrary

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.recipelibrary.data.menu.MenuViewPref
import com.example.recipelibrary.ui.MenuViewMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Vue du menu retenue (spec 004, T014). Fichier de test séparé : les vrais réglages ne sont pas touchés. */
@RunWith(AndroidJUnit4::class)
class MenuViewPrefTest {

    private val file = "menu_prefs_test"
    private val ctx: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun prefs() = ctx.getSharedPreferences(file, Context.MODE_PRIVATE)

    @Before fun clean() { prefs().edit().clear().commit() }
    @After fun cleanAfter() { prefs().edit().clear().commit(); ctx.deleteSharedPreferences(file) }

    @Test fun defaultIsList() {
        assertEquals(MenuViewMode.LIST, MenuViewPref(prefs()).read())
    }

    @Test fun weekIsKept_readByANewInstance() {
        MenuViewPref(prefs()).write(MenuViewMode.WEEK)
        assertEquals(MenuViewMode.WEEK, MenuViewPref(prefs()).read())
        MenuViewPref(prefs()).write(MenuViewMode.LIST)
        assertEquals(MenuViewMode.LIST, MenuViewPref(prefs()).read())
    }

    @Test fun unknownValue_givesList() {
        prefs().edit().putString(MenuViewPref.KEY, "n'importe quoi").commit()
        assertEquals(MenuViewMode.LIST, MenuViewPref(prefs()).read())
    }

    @Test fun realFileNameAndKeyAreTheOnesOfTheSpec() {
        assertEquals("menu_prefs", MenuViewPref.FILE)
        assertEquals("menu_view", MenuViewPref.KEY)
    }
}
