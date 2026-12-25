package com.endiq.turtlelauncher.ui.activity

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.endiq.turtlelauncher.context.LauncherThemeManager
import com.endiq.turtlelauncher.InfoCenter
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.ActivitySplashBinding
import com.endiq.turtlelauncher.feature.unpack.Components
import com.endiq.turtlelauncher.feature.unpack.Jre
import com.endiq.turtlelauncher.feature.unpack.UnpackComponentsTask
import com.endiq.turtlelauncher.feature.unpack.UnpackJreTask
import com.endiq.turtlelauncher.feature.unpack.UnpackSingleFilesTask
import com.endiq.turtlelauncher.task.Task
import com.endiq.turtlelauncher.ui.dialog.TipDialog
import com.endiq.turtlelauncher.utils.StoragePermissionsUtils
import com.endiq.turtlelauncher.utils.anim.TurtleTransitions
import net.endiq.launcher.LauncherActivity
import net.endiq.launcher.MissingStorageActivity
import net.endiq.launcher.Tools

@SuppressLint("CustomSplashScreen")
class SplashActivity : BaseActivity() {
    private var isStarted: Boolean = false
    private var singleFilesTaskStarted = false
    private var singleFilesReady = false
    private var componentTasksReady = false
    private lateinit var binding: ActivitySplashBinding
    private lateinit var installableAdapter: InstallableAdapter
    private val items: MutableList<InstallableItem> = ArrayList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        initItems()

        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.titleText.setText(R.string.splash_onboarding_title)
        binding.splashText.setText(R.string.splash_onboarding_subtitle)
        binding.extractionStatus.setText(R.string.splash_onboarding_status_idle)
        LauncherThemeManager.applyToView(binding.root)
        binding.extractionProgress.max = 100
        binding.extractionProgress.progress = 0
        binding.extractionOrbit.setProgress(0f)
        binding.root.post {
            TurtleTransitions.stagger(
                listOf(binding.splashLogo, binding.titleText, binding.splashText, binding.onboardingArtCard,
                    binding.onboardingStatusCard, binding.recyclerView, binding.startButton),
                45L
            )
        }
        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@SplashActivity)
            adapter = installableAdapter
        }
        installableAdapter.setProgressListener { completed, total, activeItem ->
            val safeTotal = total.coerceAtLeast(1)
            val percent = ((completed.coerceIn(0, safeTotal) * 100f) / safeTotal).toInt()
            binding.extractionProgress.progress = percent
            binding.setupPercent.text = getString(R.string.splash_onboarding_progress_percent, percent)
            binding.setupProgressCount.text = getString(R.string.splash_onboarding_progress_count, completed.coerceAtMost(total), total)
            binding.extractionOrbit.setProgress(percent / 100f)
            if (isStarted) {
                binding.extractionStatus.text = activeItem?.let {
                    getString(R.string.splash_onboarding_status_working, it)
                } ?: getString(R.string.splash_onboarding_status_finishing)
            }
        }

        binding.startButton.apply {
            setOnClickListener {
                if (isStarted) return@setOnClickListener
                isStarted = true
                isEnabled = false
                alpha = 0.86f
                text = getString(R.string.splash_onboarding_starting)
                binding.setupProgress.visibility = android.view.View.VISIBLE
                binding.extractionStatus.setText(R.string.splash_onboarding_status_finishing)
                binding.splashText.setText(R.string.splash_onboarding_status_finishing)
                installableAdapter.startAllTasks()
            }
            isClickable = false
        }

        if (!Tools.checkStorageRoot()) {
            startActivity(Intent(this, MissingStorageActivity::class.java))
            finish()
            return
        }

        // On Android 9 and below check the storage permission (not all-files access); with it,
        // files and folders are created reliably.
        // The permission is not enforced though: if the user declines, later problems are theirs.
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P && !StoragePermissionsUtils.hasStoragePermissions(this)) {
            TipDialog.Builder(this)
                .setTitle(R.string.generic_warning)
                .setMessage(InfoCenter.replaceName(this, R.string.permissions_write_external_storage))
                .setWarning()
                .setConfirmClickListener { requestStoragePermissions() }
                .setCancelClickListener { checkEnd() } // the user cancelled, respect that
                .showDialog()
        } else {
            checkEnd()
        }
    }

    private fun requestStoragePermissions() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
            STORAGE_PERMISSION_REQUEST_CODE
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) {
            // The check always completes whether or not the permission was granted, since the
            // launcher does not require it.
            // but if storage permissions cause trouble afterwards, that is on the user.
            checkEnd()
        }
    }

    private fun initItems() {
        Components.entries.forEach {
            val unpackComponentsTask = UnpackComponentsTask(this, it)
            if (!unpackComponentsTask.isCheckFailed()) {
                items.add(
                    InstallableItem(
                        it.displayName,
                        it.summary?.let { it1 -> getString(it1) },
                        unpackComponentsTask
                    )
                )
            }
        }
        Jre.entries.forEach {
            val unpackJreTask = UnpackJreTask(this, it)
            if (!unpackJreTask.isCheckFailed()) {
                items.add(
                    InstallableItem(
                        it.jreName,
                        getString(it.summary),
                        unpackJreTask
                    )
                )
            }
        }
        items.sort()
        installableAdapter = InstallableAdapter(items) {
            onComponentTasksCompleted()
        }
    }
    
    private fun checkEnd() {
        if (singleFilesTaskStarted) return
        singleFilesTaskStarted = true
        binding.setupProgress.visibility = android.view.View.VISIBLE
        binding.extractionStatus.setText(R.string.splash_onboarding_files_status)
        if (items.isEmpty()) {
            componentTasksReady = true
        } else {
            installableAdapter.checkAllTask()
        }
        Task.runTask {
            UnpackSingleFilesTask(this).run()
            runOnUiThread { onSingleFilesReady() }
        }.execute()
    }

    private fun onSingleFilesReady() {
        singleFilesReady = true
        binding.setupProgress.visibility = android.view.View.GONE
        if (componentTasksReady) {
            toMain()
        } else {
            binding.extractionStatus.setText(R.string.splash_onboarding_status_idle)
            binding.startButton.isClickable = true
        }
    }

    private fun onComponentTasksCompleted() {
        componentTasksReady = true
        if (singleFilesReady) toMain()
    }

    private fun toMain() {
        if (::binding.isInitialized) {
            binding.extractionStatus.setText(R.string.splash_onboarding_status_complete)
            binding.splashText.setText(R.string.splash_onboarding_status_complete)
            binding.setupProgress.visibility = android.view.View.GONE
            binding.extractionProgress.progress = 100
            binding.setupPercent.text = getString(R.string.splash_onboarding_progress_percent, 100)
            binding.extractionOrbit.setProgress(1f)
            binding.root.animate().alpha(0f).setDuration(260).withEndAction {
                startActivity(Intent(this, LauncherActivity::class.java))
                finish()
            }.start()
        } else {
            startActivity(Intent(this, LauncherActivity::class.java))
            finish()
        }
    }

    companion object {
        private const val STORAGE_PERMISSION_REQUEST_CODE: Int = 100
    }
}