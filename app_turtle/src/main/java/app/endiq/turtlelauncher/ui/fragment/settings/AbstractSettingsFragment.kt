package app.endiq.turtlelauncher.ui.fragment.settings

import androidx.annotation.CallSuper
import com.endiq.anim.AnimPlayer
import app.endiq.turtlelauncher.event.single.SettingsChangeEvent
import app.endiq.turtlelauncher.event.value.SettingsPageSwapEvent
import app.endiq.turtlelauncher.ui.fragment.FragmentWithAnim
import app.endiq.turtlelauncher.prefs.LauncherPreferences
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe

abstract class AbstractSettingsFragment(layoutId: Int, private val category: SettingCategory) : FragmentWithAnim(layoutId) {
    @Subscribe
    fun event(event: SettingsChangeEvent) {
        onChange()
    }

    @Subscribe
    fun event(event: SettingsPageSwapEvent) {
        if (event.index == category.ordinal) {
            slideIn()
        }
    }

    open override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    @CallSuper
    protected open fun onChange() {
        LauncherPreferences.loadPreferences(requireContext())
    }

    override fun slideOut(animPlayer: AnimPlayer) {}
}