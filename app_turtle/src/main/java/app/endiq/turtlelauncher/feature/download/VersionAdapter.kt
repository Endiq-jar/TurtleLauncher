package app.endiq.turtlelauncher.feature.download

import app.endiq.turtlelauncher.context.TurtleToast

import app.endiq.turtlelauncher.context.BrandFont
import android.content.Context
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.google.android.flexbox.FlexboxLayout
import com.endiq.anim.animations.Animations
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.databinding.ItemModVersionBinding
import app.endiq.turtlelauncher.feature.download.enums.VersionType
import app.endiq.turtlelauncher.feature.download.item.InfoItem
import app.endiq.turtlelauncher.feature.download.item.ModLikeVersionItem
import app.endiq.turtlelauncher.feature.download.item.ModVersionItem
import app.endiq.turtlelauncher.feature.download.item.VersionItem
import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper
import app.endiq.turtlelauncher.ui.dialog.ModDependenciesDialog
import app.endiq.turtlelauncher.utils.NumberWithUnits.Companion.formatNumberWithUnit
import app.endiq.turtlelauncher.utils.ZHTools
import app.endiq.turtlelauncher.utils.anim.ViewAnimUtils.Companion.setViewAnim
import app.endiq.turtlelauncher.utils.stringutils.StringUtils
import app.endiq.turtlelauncher.Tools
import app.endiq.turtlelauncher.progresskeeper.ProgressKeeper
import java.util.Locale
import java.util.StringJoiner
import java.util.TimeZone


class VersionAdapter(
    private val infoItem: InfoItem,
    private val platformHelper: AbstractPlatformHelper,
    mData: List<VersionItem>?
) : RecyclerView.Adapter<VersionAdapter.InnerHolder>() {

    // Keep the sorted result: sortedWith/sortedBy return a new list and do not mutate the input.
    // Newest builds should be visible first instead of being buried at the bottom of the list.
    private val mData = mData?.sortedByDescending { it.uploadDate }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): InnerHolder {
        return InnerHolder(ItemModVersionBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: InnerHolder, position: Int) {
        holder.setData(mData?.getOrNull(position) ?: return)
    }

    override fun getItemCount(): Int = mData?.size ?: 0

    inner class InnerHolder(private val binding: ItemModVersionBinding) : RecyclerView.ViewHolder(
        binding.root
    ) {
        private val mContext: Context = itemView.context

        fun setData(versionItem: VersionItem) {
            binding.downloadImageview.setImageResource(getDownloadType(versionItem.versionType))

            binding.titleTextview.text = versionItem.title

            val downloadCountText = formatNumberWithUnit(versionItem.downloadCount, ZHTools.isEnglish(mContext))
            val dateText = StringUtils.formatDate(versionItem.uploadDate, Locale.getDefault(),
                TimeZone.getDefault())

            binding.tagsLayout.removeAllViews()
            binding.tagsLayout.addView(getTagTextView(R.string.download_info_downloads, downloadCountText))
            binding.tagsLayout.addView(getTagTextView(R.string.download_info_date, dateText))

            if (versionItem is ModLikeVersionItem) {
                val sj = StringJoiner(", ")
                for (modloader in versionItem.modloaders) {
                    sj.add(modloader.loaderName)
                }
                val modloaderText = if (sj.length() > 0) sj.toString()
                else mContext.getString(R.string.generic_unknown)
                binding.tagsLayout.addView(getTagTextView(R.string.download_info_modloader, modloaderText))
            }
            binding.tagsLayout.addView(getTagTextView(getDownloadTypeText(versionItem.versionType)))

            binding.downloadLink.setOnClickListener { ZHTools.openLink(mContext, versionItem.fileUrl) }

            itemView.setOnClickListener {
                if (versionItem is ModVersionItem && versionItem.dependencies.isNotEmpty()) {
                    ModDependenciesDialog(mContext, infoItem, versionItem.dependencies) {
                        startInstall(versionItem)
                    }.show()
                } else {
                    startInstall(versionItem)
                }
            }
        }

        private fun startInstall(versionItem: VersionItem) {
            platformHelper.install(mContext, infoItem, versionItem) { key ->
                val containsProgress = ProgressKeeper.containsProgress(key)
                if (containsProgress) {
                    setViewAnim(itemView, Animations.Shake)
                    TurtleToast.make(mContext, mContext.getString(R.string.tasks_ongoing), Toast.LENGTH_SHORT).show()
                }
                containsProgress
            }
        }

        private fun getDownloadType(versionType: VersionType): Int {
            return when (versionType) {
                VersionType.BETA -> R.drawable.ic_download_beta
                VersionType.ALPHA -> R.drawable.ic_download_alpha
                VersionType.RELEASE -> R.drawable.ic_download_release
            }
        }

        private fun getDownloadTypeText(versionType: VersionType): String {
            val text = when (versionType) {
                VersionType.RELEASE -> mContext.getString(R.string.generic_release)
                VersionType.BETA -> mContext.getString(R.string.generic_beta)
                VersionType.ALPHA -> mContext.getString(R.string.generic_alpha)
            }
            return text
        }

        private fun getTagTextView(string: Int, value: String): TextView {
            return getTagTextView(StringUtils.insertSpace(mContext.getString(string), value))
        }

        private fun getTagTextView(value: String): TextView {
            val textView = BrandFont.newTextView(mContext)
            textView.text = value
            val layoutParams = FlexboxLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            layoutParams.setMargins(0, 0, Tools.dpToPx(10f).toInt(), 0)
            textView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Tools.dpToPx(9F))
            textView.layoutParams = layoutParams
            return textView
        }
    }
}
