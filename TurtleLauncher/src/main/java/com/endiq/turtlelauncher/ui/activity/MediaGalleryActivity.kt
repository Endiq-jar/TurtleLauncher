package com.endiq.turtlelauncher.ui.activity

import com.endiq.turtlelauncher.context.TurtleToast
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.context.BrandFont
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.task.Task
import com.endiq.turtlelauncher.task.TaskExecutors
import com.endiq.turtlelauncher.ui.subassembly.recording.RecordingAdapter
import com.endiq.turtlelauncher.ui.subassembly.recording.RecordingItem
import com.endiq.turtlelauncher.ui.subassembly.recording.RecordingsRepository
import com.endiq.turtlelauncher.ui.subassembly.screenshot.ScreenshotGalleryAdapter
import com.endiq.turtlelauncher.ui.subassembly.screenshot.ScreenshotItem
import com.endiq.turtlelauncher.ui.subassembly.screenshot.ScreenshotsRepository

/**
 * Combined gallery for the in-game "Gallery" quick-access icon: shows screenshots and
 * recordings together behind a 2-tab switcher, rather than opening either of
 * [ScreenshotsGalleryActivity] / [RecordingsGalleryActivity] (both of which remain in place
 * and still used by their own Settings entries - this activity is additive, not a replacement).
 */
class MediaGalleryActivity : BaseActivity() {

    companion object {
        private const val TAG = "MediaGalleryActivity"
        private const val GRID_COLUMNS = 3
    }

    private lateinit var countText: TextView
    private lateinit var tabScreenshots: TextView
    private lateinit var tabRecordings: TextView
    private lateinit var screenshotsPage: View
    private lateinit var recordingsPage: View

    private lateinit var screenshotsRecyclerView: RecyclerView
    private lateinit var screenshotsEmptyView: View
    private lateinit var screenshotsAdapter: ScreenshotGalleryAdapter

    private lateinit var recordingsRecyclerView: RecyclerView
    private lateinit var recordingsEmptyView: View
    private lateinit var recordingsAdapter: RecordingAdapter

    private var showingRecordings = false
    private var screenshotsCount = 0
    private var recordingsCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_media_gallery)

        findViewById<View>(R.id.media_gallery_back_button).setOnClickListener { finish() }
        countText = findViewById(R.id.media_gallery_count)
        tabScreenshots = findViewById(R.id.media_gallery_tab_screenshots)
        tabRecordings = findViewById(R.id.media_gallery_tab_recordings)
        screenshotsPage = findViewById(R.id.media_gallery_screenshots_page)
        recordingsPage = findViewById(R.id.media_gallery_recordings_page)

        screenshotsRecyclerView = findViewById(R.id.screenshots_grid)
        screenshotsEmptyView = findViewById(R.id.screenshots_empty)
        val thumbnailSizePx = resources.displayMetrics.widthPixels / GRID_COLUMNS
        screenshotsAdapter = ScreenshotGalleryAdapter(
            items = mutableListOf(),
            thumbnailSizePx = thumbnailSizePx,
            onOpen = ::openFullscreenScreenshot,
            onDelete = ::confirmDeleteScreenshot
        )
        screenshotsRecyclerView.layoutManager = GridLayoutManager(this, GRID_COLUMNS)
        screenshotsRecyclerView.adapter = screenshotsAdapter

        recordingsRecyclerView = findViewById(R.id.recordings_list)
        recordingsEmptyView = findViewById(R.id.recordings_empty)
        recordingsAdapter = RecordingAdapter(
            items = mutableListOf(),
            onPlay = ::playRecording,
            onShare = ::shareRecording,
            onDelete = ::confirmDeleteRecording
        )
        recordingsRecyclerView.layoutManager = LinearLayoutManager(this)
        recordingsRecyclerView.adapter = recordingsAdapter

        tabScreenshots.setOnClickListener { selectTab(recordings = false) }
        tabRecordings.setOnClickListener { selectTab(recordings = true) }
        selectTab(recordings = false)

        reloadScreenshots()
        reloadRecordings()
    }

    override fun onResume() {
        super.onResume()
        // Catches a screenshot/recording taken or deleted elsewhere while this screen was backgrounded.
        reloadScreenshots()
        reloadRecordings()
    }

    private fun selectTab(recordings: Boolean) {
        showingRecordings = recordings
        tabScreenshots.setTypeface(BrandFont.typeface(this, if (recordings) Typeface.NORMAL else Typeface.BOLD))
        tabRecordings.setTypeface(BrandFont.typeface(this, if (recordings) Typeface.BOLD else Typeface.NORMAL))
        screenshotsPage.visibility = if (recordings) View.GONE else View.VISIBLE
        recordingsPage.visibility = if (recordings) View.VISIBLE else View.GONE
        updateCountText()
    }

    private fun updateCountText() {
        countText.text = if (showingRecordings) {
            resources.getQuantityString(R.plurals.recordings_gallery_count, recordingsCount, recordingsCount)
        } else {
            resources.getQuantityString(R.plurals.screenshots_gallery_count, screenshotsCount, screenshotsCount)
        }
    }

    // --- Screenshots ---

    private fun reloadScreenshots() {
        val context = applicationContext
        Task.runTask {
            runCatching { ScreenshotsRepository.listScreenshots(context) }
                .onFailure { e -> Logging.e(TAG, "Failed to list screenshots", e) }
                .getOrDefault(emptyList())
        }.ended(TaskExecutors.getAndroidUI()) { items: List<ScreenshotItem>? ->
            val screenshots = items ?: emptyList()
            screenshotsAdapter.replaceAll(screenshots)
            screenshotsCount = screenshots.size
            screenshotsEmptyView.visibility = if (screenshots.isEmpty()) View.VISIBLE else View.GONE
            screenshotsRecyclerView.visibility = if (screenshots.isEmpty()) View.GONE else View.VISIBLE
            if (!showingRecordings) updateCountText()
        }.onThrowable {
            Logging.e(TAG, "Screenshots list task threw")
        }.execute()
    }

    private fun uriForScreenshot(item: ScreenshotItem): Uri =
        FileProvider.getUriForFile(this, "$packageName.provider", item.file)

    private fun openFullscreenScreenshot(item: ScreenshotItem) {
        try {
            val uri = uriForScreenshot(item)
            val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            val container = android.widget.FrameLayout(this)

            val imageView = ImageView(this).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageURI(uri)
                setOnClickListener { dialog.dismiss() }
            }
            container.addView(imageView)

            val shareButton = ImageButton(this).apply {
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.END; topMargin = 32; rightMargin = 32 }
                setImageResource(R.drawable.ic_share)
                background = null
                setColorFilter(Color.WHITE)
                contentDescription = getString(R.string.generic_share)
                setOnClickListener { shareScreenshot(item) }
            }
            container.addView(shareButton)

            dialog.setContentView(container)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.BLACK))
            dialog.show()
        } catch (t: Throwable) {
            Logging.e(TAG, "Could not open screenshot ${item.file.name}", t)
            TurtleToast.make(this, R.string.screenshots_gallery_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareScreenshot(item: ScreenshotItem) {
        try {
            val uri = uriForScreenshot(item)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.generic_share)))
        } catch (t: Throwable) {
            Logging.e(TAG, "Could not share screenshot ${item.file.name}", t)
            TurtleToast.make(this, R.string.screenshots_gallery_share_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDeleteScreenshot(item: ScreenshotItem) {
        AlertDialog.Builder(this)
            .setTitle(R.string.generic_delete)
            .setMessage(getString(R.string.recordings_gallery_delete_confirm, item.file.name))
            .setPositiveButton(R.string.generic_delete) { _, _ -> deleteScreenshot(item) }
            .setNegativeButton(R.string.recordings_gallery_cancel, null)
            .show()
    }

    private fun deleteScreenshot(item: ScreenshotItem) {
        Task.runTask {
            ScreenshotsRepository.delete(item)
        }.ended(TaskExecutors.getAndroidUI()) { deleted: Boolean? ->
            if (deleted == true) {
                screenshotsAdapter.removeItem(item)
                screenshotsCount = screenshotsAdapter.itemCount
                screenshotsEmptyView.visibility = if (screenshotsCount == 0) View.VISIBLE else View.GONE
                screenshotsRecyclerView.visibility = if (screenshotsCount == 0) View.GONE else View.VISIBLE
                if (!showingRecordings) updateCountText()
            } else {
                TurtleToast.make(this, R.string.screenshots_gallery_delete_failed, Toast.LENGTH_SHORT).show()
            }
        }.onThrowable {
            Logging.e(TAG, "Delete task threw")
        }.execute()
    }

    // --- Recordings ---

    private fun reloadRecordings() {
        val context = applicationContext
        Task.runTask {
            runCatching { RecordingsRepository.listRecordings(context) }
                .onFailure { e -> Logging.e(TAG, "Failed to list recordings", e) }
                .getOrDefault(emptyList())
        }.ended(TaskExecutors.getAndroidUI()) { listed ->
            val items = listed ?: emptyList()
            recordingsAdapter.replaceAll(items)
            recordingsCount = items.size
            recordingsEmptyView.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            recordingsRecyclerView.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
            if (showingRecordings) updateCountText()
        }.onThrowable {
            Logging.e(TAG, "Recordings list task threw")
        }.execute()
    }

    private fun uriForRecording(item: RecordingItem): Uri =
        FileProvider.getUriForFile(this, "$packageName.provider", item.file)

    private fun playRecording(item: RecordingItem) {
        try {
            val uri = uriForRecording(item)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (t: Throwable) {
            Logging.e(TAG, "Could not open recording ${item.file.name}", t)
            TurtleToast.make(this, R.string.recordings_gallery_play_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareRecording(item: RecordingItem) {
        try {
            val uri = uriForRecording(item)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.generic_share)))
        } catch (t: Throwable) {
            Logging.e(TAG, "Could not share recording ${item.file.name}", t)
            TurtleToast.make(this, R.string.recordings_gallery_share_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDeleteRecording(item: RecordingItem) {
        AlertDialog.Builder(this)
            .setTitle(R.string.generic_delete)
            .setMessage(getString(R.string.recordings_gallery_delete_confirm, item.file.name))
            .setPositiveButton(R.string.generic_delete) { _, _ -> deleteRecording(item) }
            .setNegativeButton(R.string.recordings_gallery_cancel, null)
            .show()
    }

    private fun deleteRecording(item: RecordingItem) {
        Task.runTask {
            RecordingsRepository.delete(item)
        }.ended(TaskExecutors.getAndroidUI()) { deleted ->
            if (deleted == true) {
                recordingsAdapter.removeItem(item)
                recordingsCount = recordingsAdapter.itemCount
                recordingsEmptyView.visibility = if (recordingsCount == 0) View.VISIBLE else View.GONE
                recordingsRecyclerView.visibility = if (recordingsCount == 0) View.GONE else View.VISIBLE
                if (showingRecordings) updateCountText()
            } else {
                TurtleToast.make(this, R.string.recordings_gallery_delete_failed, Toast.LENGTH_SHORT).show()
            }
        }.onThrowable {
            Logging.e(TAG, "Delete task threw")
        }.execute()
    }
}
