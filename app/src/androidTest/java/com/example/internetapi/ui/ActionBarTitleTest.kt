package com.example.internetapi.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Launches the real activities, which only read from the configured server. */
@RunWith(AndroidJUnit4::class)
class ActionBarTitleTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val activities = listOf(
        AccountDetailsActivity::class.java,
        AccountIncomeDetails::class.java,
        AccountOutcomeDetails::class.java,
        CategoryDetailsActivity::class.java,
        MediaDetailsActivity::class.java
    )

    @Test
    fun name_isTheTitle() {
        activities.forEach { activity ->
            assertTitle(activity, "Wakacje", "Wakacje")
        }
    }

    @Test
    fun withoutAName_theManifestLabelStays() {
        activities.forEach { activity ->
            val label = context.packageManager.getActivityInfo(ComponentName(context, activity), 0)
                .loadLabel(context.packageManager).toString()

            assertTitle(activity, null, label)
        }
    }

    private fun assertTitle(activity: Class<out Activity>, name: String?, expected: String) {
        val intent = Intent(context, activity)
        name?.let { intent.putExtra("name", it) }
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            scenario.onActivity {
                val bar = (it as AppCompatActivity).supportActionBar!!
                assertEquals(activity.simpleName, expected, bar.title.toString())
                assertNull(activity.simpleName, bar.subtitle)
            }
        }
    }
}
