package com.example.internetapi.config

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.internetapi.BaseApplication
import com.example.internetapi.constant.Constant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The addresses end with .invalid and no request is made. */
@RunWith(AndroidJUnit4::class)
class HostAddressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences: SharedPreferences =
        context.getSharedPreferences("accountSharedPreferences", Context.MODE_PRIVATE)
    private var storedAddress: String? = null
    private lateinit var baseUrl: String

    @Before
    fun remember() {
        storedAddress = preferences.getString(KEY, null)
        baseUrl = Constant.BASE_URL
        Constant.BASE_URL = UNCHANGED
    }

    @After
    fun restore() {
        store(storedAddress)
        Constant.BASE_URL = baseUrl
    }

    @Test
    fun storedAddress_isNormalizedAndSet() {
        store("  stored.invalid:8080/api ")

        assertTrue(applyStoredHostAddress(context))

        assertEquals("http://stored.invalid:8080/api/", Constant.BASE_URL)
    }

    @Test
    fun missingAddress_leavesBaseUrlAlone() {
        store(null)

        assertFalse(applyStoredHostAddress(context))

        assertEquals(UNCHANGED, Constant.BASE_URL)
    }

    @Test
    fun blankAddress_leavesBaseUrlAlone() {
        store("   ")

        assertFalse(applyStoredHostAddress(context))

        assertEquals(UNCHANGED, Constant.BASE_URL)
    }

    /** A restarted process runs this before it restores any screen. */
    @Test
    fun applicationStart_setsTheStoredAddress() {
        store("https://restarted.invalid/api/")

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            (context.applicationContext as BaseApplication).onCreate()
        }

        assertEquals("https://restarted.invalid/api/", Constant.BASE_URL)
    }

    private fun store(address: String?) {
        val editor = preferences.edit()
        if (address == null) editor.remove(KEY) else editor.putString(KEY, address)
        assertTrue(editor.commit())
    }

    private companion object {
        const val KEY = "hostAddress"
        const val UNCHANGED = "http://unchanged.invalid/api/"
    }
}
