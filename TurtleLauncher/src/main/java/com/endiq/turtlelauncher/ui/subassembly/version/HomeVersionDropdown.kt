package com.endiq.turtlelauncher.ui.subassembly.version

import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.ItemHomeVersionBinding
import com.endiq.turtlelauncher.databinding.PopupHomeVersionDropdownBinding
import com.endiq.turtlelauncher.feature.version.Version
import com.endiq.turtlelauncher.feature.version.VersionsManager
import com.endiq.turtlelauncher.feature.version.utils.VersionIconUtils
import com.endiq.turtlelauncher.ui.fragment.FragmentWithAnim
import com.endiq.turtlelauncher.ui.fragment.VersionSelectorFragment
import com.endiq.turtlelauncher.utils.ZHTools
import kotlin.math.min

/** Compact home-screen picker for selecting an installed game version or starting an install. */
class HomeVersionDropdown(
    private val parentFragment: FragmentWithAnim,
    private val onVersionSelected: Runnable
) {
    fun show(anchor: View) {
        if (!parentFragment.isAdded || parentFragment.activity == null) return
        val context = parentFragment.requireActivity()
        val versions = VersionsManager.getVersions().filter { it.isValid() }
        val currentName = VersionsManager.getCurrentVersion()?.getVersionName()
        val binding = PopupHomeVersionDropdownBinding.inflate(LayoutInflater.from(context))

        binding.installNewVersion.setOnClickListener {
            popup.dismiss()
            ZHTools.swapFragmentWithAnim(
                parentFragment,
                VersionSelectorFragment::class.java,
                VersionSelectorFragment.TAG,
                null
            )
        }

        if (versions.isEmpty()) {
            binding.emptyVersions.visibility = View.VISIBLE
            binding.installedVersionsLabel.visibility = View.GONE
            binding.installedVersionsScroll.visibility = View.GONE
        } else {
            val itemInflater = LayoutInflater.from(context)
            versions.forEach { version ->
                val item = ItemHomeVersionBinding.inflate(itemInflater, binding.installedVersions, false)
                item.versionName.text = version.getVersionName()
                val info = version.getVersionInfo()?.getInfoString().orEmpty()
                item.versionInfo.text = info
                item.versionInfo.visibility = if (info.isBlank()) View.GONE else View.VISIBLE
                VersionIconUtils(version).start(item.versionIcon)
                item.currentVersionMark.visibility = if (version.getVersionName() == currentName) View.VISIBLE else View.GONE
                item.homeVersionItem.isSelected = version.getVersionName() == currentName
                item.homeVersionItem.setOnClickListener {
                    if (!version.isValid() || !parentFragment.isAdded) return@setOnClickListener
                    VersionsManager.saveCurrentVersion(version.getVersionName())
                    onVersionSelected.run()
                    popup.dismiss()
                }
                binding.installedVersions.addView(item.root)
            }
        }

        popup.contentView = binding.root
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.isFocusable = true
        popup.isOutsideTouchable = true
        popup.animationStyle = R.style.TurtlePopupAnimation

        val density = context.resources.displayMetrics.density
        val visibleFrame = Rect()
        anchor.getWindowVisibleDisplayFrame(visibleFrame)
        val metrics = context.resources.displayMetrics
        val screenWidth = visibleFrame.width().takeIf { it > 0 } ?: metrics.widthPixels
        val availableHeight = visibleFrame.height().takeIf { it > 0 } ?: metrics.heightPixels
        val maxPopupHeight = (availableHeight - 24f * density).toInt().coerceAtLeast((120f * density).toInt())
        if (versions.isNotEmpty()) {
            val desiredListHeight = min(versions.size * (62f * density).toInt(), 300f.times(density).toInt())
                .coerceAtLeast(min(62f.times(density).toInt(), 300f.times(density).toInt()))
            // Reserve room for the title/install row and window insets. A fixed-height
            // ScrollView is required for Android to deliver drag gestures to the list.
            val maxListHeight = (maxPopupHeight - 150f * density).toInt()
                .coerceAtLeast((80f * density).toInt())
                .coerceAtMost((300f * density).toInt())
            binding.installedVersionsScroll.layoutParams = binding.installedVersionsScroll.layoutParams.apply {
                height = min(desiredListHeight, maxListHeight)
            }
            binding.installedVersionsScroll.isNestedScrollingEnabled = false
            binding.installedVersionsScroll.isVerticalScrollBarEnabled = true
            binding.installedVersionsScroll.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }

        binding.root.measure(
            View.MeasureSpec.makeMeasureSpec(screenWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(maxPopupHeight, View.MeasureSpec.AT_MOST),
        )
        val popupWidth = min(binding.root.measuredWidth, screenWidth - (24f * density).toInt())
        popup.width = popupWidth
        popup.height = min(binding.root.measuredHeight, maxPopupHeight)
        popup.setIsClippedToScreen(true)

        val anchorPosition = IntArray(2)
        anchor.getLocationOnScreen(anchorPosition)
        val minLeft = (12f * density).toInt()
        val maxLeft = (screenWidth - popupWidth - minLeft).coerceAtLeast(minLeft)
        val desiredLeft = anchorPosition[0].coerceIn(minLeft, maxLeft)
        popup.showAsDropDown(anchor, desiredLeft - anchorPosition[0], 0)
    }

    private val popup = PopupWindow()
}
