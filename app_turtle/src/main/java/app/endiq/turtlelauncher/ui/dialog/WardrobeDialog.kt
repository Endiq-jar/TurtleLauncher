package app.endiq.turtlelauncher.ui.dialog

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.context.TurtleToast
import app.endiq.turtlelauncher.databinding.DialogWardrobeBinding
import app.endiq.turtlelauncher.feature.log.Logging
import app.endiq.turtlelauncher.feature.rewards.EquippedBadgeStore
import app.endiq.turtlelauncher.feature.rewards.RedeemApi
import app.endiq.turtlelauncher.ui.dialog.DraggableDialog.DialogInitializationListener
import app.endiq.turtlelauncher.utils.skin.SkinLoader
import dev.storeforminecraft.skinviewandroid.library.threedimension.ui.SkinView3DSurfaceView
import app.endiq.turtlelauncher.value.MinecraftAccount

/** Wardrobe entry point for skin, cape, and redeemed badge customization. */
class WardrobeDialog(
    private val activity: AppCompatActivity,
    private val account: MinecraftAccount,
    private val onBadgeEquipped: (() -> Unit)? = null,
) : FullScreenDialog(activity), DialogInitializationListener {

    private val binding = DialogWardrobeBinding.inflate(LayoutInflater.from(activity))
    private var previewView: SkinView3DSurfaceView? = null
    private var ownedBadges = emptyList<RedeemApi.Reward>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        loadPreview()
        loadOwnedBadges()

        binding.wardrobeChangeSkin.setOnClickListener {
            dismiss()
            SkinCapeDialog(activity, account, "skin").show()
        }
        binding.wardrobeChangeCape.setOnClickListener {
            dismiss()
            SkinCapeDialog(activity, account, "cape").show()
        }
        binding.wardrobeBadges.setOnClickListener { showBadgePicker() }
        binding.wardrobeClose.setOnClickListener { dismiss() }

        checkHeight(binding.root, binding.contentView, binding.scrollView)
        DraggableDialog.initDialog(this)
    }

    private fun loadOwnedBadges() {
        ownedBadges = runCatching {
            RedeemApi.collection(activity).filter { it.type.equals("badge", ignoreCase = true) }
        }.onFailure { error ->
            Logging.e("WardrobeDialog", "Could not load redeemed badges.", error)
        }.getOrDefault(emptyList())
        refreshEquippedBadge()
    }

    private fun refreshEquippedBadge() {
        val equippedId = EquippedBadgeStore.get(activity, account)
        val equipped = ownedBadges.firstOrNull { it.id == equippedId }
        binding.wardrobeBadges.text = if (equipped == null) {
            activity.getString(R.string.wardrobe_badges)
        } else {
            activity.getString(R.string.wardrobe_badges_equipped, equipped.name)
        }
    }

    private fun showBadgePicker() {
        val dialogContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val scrollView = ScrollView(activity).apply {
            isFillViewport = true
            addView(dialogContent)
        }

        if (ownedBadges.isEmpty()) {
            dialogContent.addView(TextView(activity).apply {
                text = activity.getString(R.string.wardrobe_badge_empty)
                setTextColor(Color.WHITE)
                textSize = 15f
                setPadding(dp(12), dp(16), dp(12), dp(16))
            })
        }

        var picker: AlertDialog? = null
        fun addChoice(label: String, artId: String?, rewardId: String?) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(60)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(27, 39, 59))
                    cornerRadius = dp(14).toFloat()
                }
                isClickable = true
                isFocusable = true
            }
            val icon = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) }
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = label
            }
            if (artId != null) {
                runCatching {
                    app.endiq.turtlelauncher.feature.unpack.BundledCosmeticAssets.open(activity, "badges/$artId.png").use { stream ->
                        icon.setImageBitmap(BitmapFactory.decodeStream(stream))
                    }
                }.onFailure { error -> Logging.e("WardrobeDialog", "Could not read badge artwork $artId.", error) }
            }
            val currentBadgeId = EquippedBadgeStore.get(activity, account)
            val selected = if (rewardId == null) currentBadgeId.isNullOrBlank() else currentBadgeId == rewardId
            val text = TextView(activity).apply {
                text = if (selected) "$label  ✓" else label
                setTextColor(Color.WHITE)
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(icon)
            row.addView(text)
            row.setOnClickListener {
                try {
                    EquippedBadgeStore.set(activity, account, rewardId)
                    refreshEquippedBadge()
                    onBadgeEquipped?.invoke()
                    if (rewardId != null) {
                        val badgeName = ownedBadges.firstOrNull { it.id == rewardId }?.name.orEmpty()
                        TurtleToast.make(activity, activity.getString(R.string.wardrobe_badge_equipped, badgeName), Toast.LENGTH_SHORT).show()
                    }
                    picker?.dismiss()
                } catch (error: Throwable) {
                    Logging.e("WardrobeDialog", "Could not equip badge.", error)
                    TurtleToast.make(activity, R.string.wardrobe_badge_equip_failed, Toast.LENGTH_SHORT).show()
                }
            }
            dialogContent.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            })
        }

        addChoice(activity.getString(R.string.wardrobe_badge_none), null, null)
        ownedBadges.forEach { badge -> addChoice(badge.name, badge.artId, badge.id) }

        picker = AlertDialog.Builder(activity)
            .setTitle(R.string.wardrobe_badges)
            .setView(scrollView)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        picker?.show()
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density + 0.5f).toInt()

    private fun loadPreview() {
        runCatching {
            val bitmap = SkinLoader.getSkinBitmap(activity, account)
            val current = binding.wardrobeSkinPreview
            val container = current.parent as android.view.ViewGroup
            val index = container.indexOfChild(current)
            val fresh = SkinView3DSurfaceView(activity).apply {
                id = current.id
                layoutParams = current.layoutParams
            }
            container.removeView(current)
            container.addView(fresh, index)
            fresh.render(bitmap)
            fresh.onResume()
            previewView = fresh
            binding.wardrobeLoading.visibility = View.GONE
        }.onFailure { e ->
            Logging.e("WardrobeDialog", "Failed to load 3D skin preview.", e)
            binding.wardrobeLoading.visibility = View.GONE
        }
    }

    override fun onStop() {
        super.onStop()
        previewView?.onPause()
    }

    override fun onInit(): Window? = window
}
