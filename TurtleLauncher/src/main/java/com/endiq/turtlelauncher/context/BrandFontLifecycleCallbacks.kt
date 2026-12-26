package com.endiq.turtlelauncher.context

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager

/** Final safety net for launcher activity and fragment view trees. */
class BrandFontLifecycleCallbacks : Application.ActivityLifecycleCallbacks {
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        val fragmentActivity = activity as? FragmentActivity ?: return
        fragmentActivity.supportFragmentManager.registerFragmentLifecycleCallbacks(
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentViewCreated(
                    fragmentManager: FragmentManager,
                    fragment: Fragment,
                    view: android.view.View,
                    savedInstanceState: Bundle?
                ) {
                    BrandFont.applyTo(fragment.requireContext(), view)
                    if (fragment !is androidx.fragment.app.DialogFragment) {
                        val revealHostWallpaper = fragment.requireActivity()
                            .findViewById<android.view.View>(com.endiq.turtlelauncher.R.id.background_view) != null
                        LauncherThemeManager.applyToView(view, revealHostWallpaper)
                    }
                }
            },
            true
        )
    }

    override fun onActivityResumed(activity: Activity) {
        activity.window?.decorView?.let { BrandFont.applyTo(activity, it) }
        activity.findViewById<android.view.View>(android.R.id.content)?.let {
            LauncherThemeManager.applyToView(it)
        }
    }

    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
