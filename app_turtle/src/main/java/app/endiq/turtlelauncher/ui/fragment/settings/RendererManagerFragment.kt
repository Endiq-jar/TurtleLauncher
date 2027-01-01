package app.endiq.turtlelauncher.ui.fragment.settings

import app.endiq.turtlelauncher.context.TurtleToast
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import com.endiq.anim.AnimPlayer
import com.endiq.anim.animations.Animations
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.databinding.FragmentRendererManagerBinding
import app.endiq.turtlelauncher.feature.download.RendererCardAdapter
import app.endiq.turtlelauncher.feature.pluginupdate.PluginAssetInfo
import app.endiq.turtlelauncher.feature.pluginupdate.PluginKind
import app.endiq.turtlelauncher.feature.pluginupdate.PluginUpdateManager
import app.endiq.turtlelauncher.renderer.RendererCatalog
import app.endiq.turtlelauncher.renderer.Renderers
import app.endiq.turtlelauncher.plugins.PluginLoader
import app.endiq.turtlelauncher.plugins.renderer.RendererPluginManager
import app.endiq.turtlelauncher.renderer.renderers.GL4ESRenderer
import app.endiq.turtlelauncher.setting.AllSettings
import app.endiq.turtlelauncher.ui.fragment.FragmentWithAnim
import app.endiq.turtlelauncher.utils.ZHTools
import app.endiq.turtlelauncher.Tools
import java.io.File

class RendererManagerFragment : FragmentWithAnim(R.layout.fragment_renderer_manager) {
    companion object {
        const val TAG: String = "RendererManagerFragment"
    }

    private lateinit var binding: FragmentRendererManagerBinding

    /** Cached once per screen-open so re-rendering after picking a renderer doesn't
     *  re-hit GitHub every time; refreshed after a successful install. */
    private var downloadableCards: List<RendererCardAdapter.CardEntry> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentRendererManagerBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rendererGrid.layoutManager = GridLayoutManager(requireContext(), 2)
        render()
        fetchAlwaysOfferedRenderers()

        binding.rendererManagerReset.setOnClickListener {
            val defaultUuid = GL4ESRenderer.getUniqueIdentifier()
            AllSettings.renderer.put(defaultUuid).save()
            Renderers.setCurrentRenderer(requireContext(), defaultUuid)
            render()
        }

        binding.rendererManagerReturn.setOnClickListener { ZHTools.onBackPressed(requireActivity()) }
    }

    override fun onResume() {
        super.onResume()
        if (!::binding.isInitialized) return

        // The Android package installer returns control to this screen after the user
        // accepts/rejects an APK. Refresh discovery here; download completion itself is
        // reported before the package installation prompt has finished.
        PluginLoader.rescanIfPluginsChanged(requireContext())
        val installedNames = Renderers.getCompatibleRenderers(requireContext()).second
            .map { it.getRendererName().lowercase() }
        downloadableCards = downloadableCards.filterNot { card ->
            val assetToken = card.downloadAsset?.assetName
                ?.substringBeforeLast('.')
                ?.substringBefore('-')
                ?.filter(Char::isLetterOrDigit)
                ?.lowercase()
                ?: return@filterNot false
            installedNames.any { name ->
                val normalizedName = name.filter(Char::isLetterOrDigit)
                assetToken.isNotEmpty() &&
                    (assetToken in normalizedName || normalizedName in assetToken)
            }
        }
        render()
    }

    private fun fetchAlwaysOfferedRenderers() {
        val context = requireContext()
        PluginUpdateManager.checkForUpdates(context, force = true) { updates, _ ->
            if (!isAdded) return@checkForUpdates

            val alreadyLoadedNames = Renderers.getCompatibleRenderers(context).second
                .map { it.getRendererName().lowercase() }

            val ltw = updates.firstOrNull {
                it.kind == PluginKind.RENDERER && it.assetName.contains("ltw", ignoreCase = true)
            }
            val mobileGlues = updates.firstOrNull {
                it.kind == PluginKind.RENDERER && it.assetName.contains("mobileglues", ignoreCase = true)
            }
            val emesis = updates.firstOrNull {
                it.kind == PluginKind.RENDERER && it.assetName.contains("emesis", ignoreCase = true)
            }
            downloadableCards = listOfNotNull(
                ltw?.takeIf { alreadyLoadedNames.none { name -> "ltw" in name } }?.let { toDownloadCard(it, "LTW") },
                mobileGlues?.takeIf { alreadyLoadedNames.none { name -> "mobileglues" in name } }
                    ?.let { toDownloadCard(it, "MobileGlues") },
                emesis?.takeIf { alreadyLoadedNames.none { name -> "emesis" in name } }
                    ?.let { toDownloadCard(it, "Emesis Renderer") }
            )
            if (downloadableCards.isNotEmpty()) render()
        }
    }

    private fun toDownloadCard(asset: PluginAssetInfo, displayName: String) = RendererCardAdapter.CardEntry(
        uniqueIdentifier = "download:${asset.assetName}",
        name = displayName,
        badge = RendererCatalog.Badge.EXPERIMENTAL,
        compatNote = if (asset.assetName.contains("sentrix", ignoreCase = true)) {
            getString(R.string.renderer_sentrix_compatibility)
        } else {
            getString(R.string.renderer_tap_to_download)
        },
        isSelected = false,
        downloadAsset = asset
    )

    private fun installRendererAsset(asset: PluginAssetInfo) {
        val context = requireContext()
        TurtleToast.make(context, getString(R.string.renderer_get_more_installing, asset.assetName), Toast.LENGTH_SHORT).show()
        PluginUpdateManager.downloadAndInstall(context, asset) { success, message ->
            if (!isAdded) return@downloadAndInstall
            TurtleToast.make(context, message, Toast.LENGTH_LONG).show()
            if (success) {
                // APK completion precedes the user's package-installer decision. Keep its
                // card until onResume confirms the companion app was actually installed.
                if (!asset.isApk) {
                    downloadableCards = downloadableCards.filterNot { it.downloadAsset == asset }
                }
                render()
            }
        }
    }

    private fun render() {
        val context = requireContext()
        val compatibleRenderers = Renderers.getCompatibleRenderers(context).second
        val currentUuid = AllSettings.renderer.getValue()
        val hasVulkan = Tools.checkVulkanSupport(context.packageManager)

        val installedCards = compatibleRenderers.map { renderer ->
            val catalogEntry = RendererCatalog.get(renderer.getRendererId())
            val plugin = app.endiq.turtlelauncher.plugins.renderer.RendererPluginManager.getRendererList()
                .find { it.uniqueIdentifier == renderer.getUniqueIdentifier() }
            val compatNote = buildCompatNote(renderer, catalogEntry, plugin, hasVulkan)
            RendererCardAdapter.CardEntry(
                uniqueIdentifier = renderer.getUniqueIdentifier(),
                name = renderer.getRendererName(),
                badge = catalogEntry?.badge ?: RendererCatalog.Badge.EXPERIMENTAL,
                compatNote = compatNote,
                isSelected = renderer.getUniqueIdentifier() == currentUuid
            )
        }

        binding.rendererGrid.adapter = RendererCardAdapter(installedCards + downloadableCards) { card ->
            if (card.downloadAsset != null) {
                installRendererAsset(card.downloadAsset)
            } else {
                AllSettings.renderer.put(card.uniqueIdentifier).save()
                Renderers.setCurrentRenderer(context, card.uniqueIdentifier)
                render()
            }
        }
    }

    /** Missing-library warning takes priority over version-range notes - a renderer that
     *  will crash on load is more urgent to know about than its recommended version range. */
    private fun buildCompatNote(
        renderer: app.endiq.turtlelauncher.renderer.RendererInterface,
        catalogEntry: RendererCatalog.Entry?,
        plugin: app.endiq.turtlelauncher.plugins.renderer.RendererPlugin?,
        hasVulkan: Boolean
    ): String? {
        // Same existence rule as Renderers.hasRequiredLibrary: built-in renderers name a
        // bare library inside the launcher's own jniLibs folder, plugin renderers bring
        // their own library and reference it by absolute path inside the plugin.
        val library = renderer.getRendererLibrary()
        val libMissing = if (library.startsWith("/")) !File(library).exists()
        else !File(app.endiq.turtlelauncher.utils.path.PathManager.DIR_NATIVE_LIB, library).exists()
        if (libMissing) return getString(R.string.renderer_compat_missing_library)

        if (plugin?.uniqueIdentifier == RendererPluginManager.SENTRIX_PACKAGE_NAME) {
            return getString(R.string.renderer_sentrix_compatibility)
        }

        if (renderer.getRendererId() == app.endiq.turtlelauncher.renderer.renderers.KopperZinkRenderer.getRendererId() && !hasVulkan) {
            return getString(R.string.renderer_compat_requires_vulkan)
        }

        // Plugin renderer IDs can intentionally match built-in IDs (Sentrix and the
        // Krypton wrapper both use opengles3). Never apply the built-in's catalog bounds
        // to a companion app; its own declared/documented bounds take precedence.
        val maxVersion = if (plugin != null) plugin.maxMinecraftVersion else catalogEntry?.maxMinecraftVersion
        val minVersion = if (plugin != null) plugin.minMinecraftVersion else catalogEntry?.minMinecraftVersion
        maxVersion?.let { return getString(R.string.renderer_compat_max_version, it) }
        minVersion?.let { return getString(R.string.renderer_compat_min_version, it) }
        return null
    }

    override fun slideIn(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, TurtleTransitions.enter()))
    }

    override fun slideOut(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, TurtleTransitions.exit()))
    }
}
