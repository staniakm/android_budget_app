package com.example.internetapi.config

import android.app.Activity
import android.app.Application
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Android 15 and newer draw windows edge to edge, so every screen of the app is kept clear of
 * the status bar, action bar, navigation bar and keyboard here. Older versions do it themselves.
 */
fun keepScreensClearOfSystemBars(application: Application) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    application.registerActivityLifecycleCallbacks(SystemBarsCallbacks)
}

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private object SystemBarsCallbacks : Application.ActivityLifecycleCallbacks {
    override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (activity.javaClass.name.startsWith(activity.packageName)) applyInsets(activity)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun applyInsets(activity: Activity) {
    val window = activity.window
    // Without it the window may be panned under the keyboard instead of getting its insets.
    window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

    val night = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    // The system scrim of the 3-button bar may be light in the dark theme (seen on HyperOS),
    // which hides the buttons. The app background behind the bar is enough contrast.
    window.isNavigationBarContrastEnforced = false
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = !night
    }

    val content = activity.findViewById<ViewGroup>(android.R.id.content)
    // The theme's status bar colour is ignored, so it is painted behind the padded content.
    val statusBarStrip = ColorDrawable(
        activity.themeColor(com.google.android.material.R.attr.colorPrimaryVariant)
    )
    val background = LayerDrawable(
        arrayOf(ColorDrawable(activity.themeColor(android.R.attr.colorBackground)), statusBarStrip)
    )
    background.setLayerGravity(1, Gravity.TOP or Gravity.FILL_HORIZONTAL)
    content.background = background

    ViewCompat.setOnApplyWindowInsetsListener(content) { view: View, insets ->
        val root = ViewCompat.getRootWindowInsets(view) ?: insets
        val bars = root.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val keyboard = root.getInsets(WindowInsetsCompat.Type.ime())
        background.setLayerHeight(1, bars.top)
        view.setPadding(
            bars.left,
            bars.top + activity.actionBarHeight(),
            bars.right,
            maxOf(bars.bottom, keyboard.bottom)
        )
        WindowInsetsCompat.CONSUMED
    }
    ViewCompat.requestApplyInsets(content)
}

private fun Activity.actionBarHeight(): Int {
    val bar = (this as? AppCompatActivity)?.supportActionBar
    if (bar == null || !bar.isShowing) return 0
    val value = TypedValue()
    theme.resolveAttribute(androidx.appcompat.R.attr.actionBarSize, value, true)
    return TypedValue.complexToDimensionPixelSize(value.data, resources.displayMetrics)
}

private fun Activity.themeColor(attribute: Int): Int {
    val value = TypedValue()
    theme.resolveAttribute(attribute, value, true)
    return value.data
}
