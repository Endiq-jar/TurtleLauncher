package app.endiq.turtlelauncher.tasks;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.endiq.mcgui.ProgressLayout;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.feature.customprofilepath.ProfilePathHome;
import app.endiq.turtlelauncher.feature.log.Logging;
import app.endiq.turtlelauncher.setting.AllSettings;
import app.endiq.turtlelauncher.task.Task;
import app.endiq.turtlelauncher.utils.path.PathManager;

import app.endiq.turtlelauncher.JAssetInfo;
import app.endiq.turtlelauncher.JAssets;
import app.endiq.turtlelauncher.JMinecraftVersionList;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.mirrors.DownloadMirror;
import app.endiq.turtlelauncher.mirrors.MirrorTamperedException;
import app.endiq.turtlelauncher.utils.DownloadUtils;
import app.endiq.turtlelauncher.utils.FileUtils;
import app.endiq.turtlelauncher.value.DependentLibrary;
import app.endiq.turtlelauncher.value.MinecraftClientInfo;
import app.endiq.turtlelauncher.value.LibraryArtifact;
import app.endiq.turtlelauncher.value.MinecraftLibraryArtifact;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

public class MinecraftDownloader {
    private static final double ONE_MEGABYTE = (1024d * 1024d);
    public static final String MINECRAFT_RES = "https://resources.download.minecraft.net/";
    /** Serializes game-file preparation so a Fast Boot background preload and a real launch
     *  never download/extract the same version's files at the same time (which could corrupt
     *  them). The second caller simply waits, then finds everything already in place. */
    private static final ReentrantLock GAME_FILE_LOCK = new ReentrantLock();
    private AtomicReference<Exception> mDownloaderThreadException;
    private ArrayList<DownloaderTask> mScheduledDownloadTasks;
    private ArrayList<File> mDeclaredNatives;
    private AtomicLong mProcessedFileCounter;
    private AtomicLong mProcessedSizeCounter; // Total bytes of processed files (passed SHA1 or downloaded)
    private AtomicLong mInternetUsageCounter; // How many bytes downloaded over Internet
    private long mTotalFileCount;
    private long mTotalSize;
    private File mSourceJarFile; // The source client JAR picked during the inheritance process
    private File mTargetJarFile; // The destination client JAR to which the source will be copied to.
    private boolean mUseFileCounter; // Whether a file counter or a size counter should be used for progress

    private static final ThreadLocal<byte[]> sThreadLocalDownloadBuffer = new ThreadLocal<>();

    /**
     * Start the game version download process on the global executor service.
     * @param version The JMinecraftVersionList.Version from the version list, if available
     * @param realVersion The version ID (necessary)
     * @param listener The download status listener
     */
    public void start(@Nullable JMinecraftVersionList.Version version,
                      @NonNull String realVersion, // this was there for a reason
                      @NonNull AsyncMinecraftDownloader.DoneListener listener) {
        Task.runTask(() -> {
            GAME_FILE_LOCK.lock();
            try {
                downloadGame(version, realVersion);
                listener.onDownloadDone();
            } finally {
                GAME_FILE_LOCK.unlock();
            }
            return null;
        }).onThrowable(listener::onDownloadFailed)
                .finallyTask(() -> ProgressLayout.clearProgress(ProgressLayout.DOWNLOAD_MINECRAFT))
                .execute();
    }

    /**
     * Download the game version.
     * @param verInfo The JMinecraftVersionList.Version from the version list, if available
     * @param versionName The version ID (necessary)
     * @throws Exception when an exception occurs in the function body or in any of the downloading threads.
     */
    private void downloadGame(JMinecraftVersionList.Version verInfo, String versionName) throws Exception {
        // Put up a dummy progress line, for the activity to start the service and do all the other necessary
        // work to keep the launcher alive. We will replace this line when we will start downloading stuff.
        ProgressLayout.setProgress(ProgressLayout.DOWNLOAD_MINECRAFT, 0, R.string.newdl_starting);
        SpeedCalculator speedCalculator = new SpeedCalculator();

        mTargetJarFile = createGameJarPath(versionName);
        mScheduledDownloadTasks = new ArrayList<>();
        mDeclaredNatives = new ArrayList<>();
        mProcessedFileCounter = new AtomicLong(0);
        mProcessedSizeCounter = new AtomicLong(0);
        mInternetUsageCounter = new AtomicLong(0);
        mDownloaderThreadException = new AtomicReference<>(null);
        mUseFileCounter = false;

        downloadAndProcessMetadata(verInfo, versionName);

        ThreadPoolExecutor downloaderPool = createThreadPoolExecutor();

        // I have tried pre-filling the queue directly instead of doing this, but it didn't work.
        // What a shame.
        for(DownloaderTask scheduledTask : mScheduledDownloadTasks) downloaderPool.execute(scheduledTask);
        downloaderPool.shutdown();

        try {
            while (mDownloaderThreadException.get() == null &&
                    !downloaderPool.awaitTermination(33, TimeUnit.MILLISECONDS)) {
                double speed = speedCalculator.feed(mInternetUsageCounter.get()) / ONE_MEGABYTE;
                if(mUseFileCounter) reportProgressFileCounter(speed);
                else reportProgressSizeCounter(speed);

            }
            Exception thrownException = mDownloaderThreadException.get();
            if(thrownException != null) {
                // The first failed task used to break the wait loop while sibling workers kept
                // writing library files. Stop and join them before returning the error; native
                // extraction must never race an unfinished dependency download.
                stopDownloadsAndWait(downloaderPool);
                throw thrownException;
            }
            ensureJarFileCopy();
            extractNatives(versionName);
        } catch (InterruptedException e) {
            // Cancellation must fail the install instead of reporting success to its listener.
            stopDownloadsAndWait(downloaderPool);
            Thread.currentThread().interrupt();
            throw new IOException("Minecraft dependency download was cancelled", e);
        }
    }

    /** Stop sibling downloads and do not release the per-version lock while they still write. */
    private void stopDownloadsAndWait(ThreadPoolExecutor pool) {
        pool.shutdownNow();
        boolean interrupted = false;
        while (true) {
            try {
                if (pool.awaitTermination(30, TimeUnit.SECONDS)) break;
                Logging.w("MinecraftDownloader", "Waiting for cancelled dependency downloads to stop");
            } catch (InterruptedException e) {
                // Keep joining the workers even if another cancellation arrives. Restore the
                // interrupt after no task can still mutate this version's library files.
                interrupted = true;
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
    }

    @NonNull
    private ThreadPoolExecutor createThreadPoolExecutor() {
        int maxThreads = AllSettings.MAX_DOWNLOAD_THREADS;
        if (mScheduledDownloadTasks.size() <= maxThreads) {
            maxThreads = mScheduledDownloadTasks.size();
        }
        // Core == max, with an unbounded queue: ThreadPoolExecutor only grows past the core
        // size when the queue is full, so a bounded queue sized to the task count kept the pool
        // at maxThreads / 2 threads and silently halved download concurrency.
        int threads = Math.max(1, maxThreads);
        return new ThreadPoolExecutor(
                threads,
                threads,
                0,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>()
        );
    }

    private void reportProgressFileCounter(double speed) {
        long dlFileCounter = mProcessedFileCounter.get();
        int progress = (int)((dlFileCounter * 100L) / mTotalFileCount);
        ProgressLayout.setProgress(ProgressLayout.DOWNLOAD_MINECRAFT, progress,
                R.string.newdl_downloading_game_files, dlFileCounter,
                mTotalFileCount, speed);
    }
    private void reportProgressSizeCounter(double speed) {
        long dlFileSize = mProcessedSizeCounter.get();
        double dlSizeMegabytes = (double) dlFileSize / ONE_MEGABYTE;
        double dlTotalMegabytes = (double) mTotalSize / ONE_MEGABYTE;
        int progress = (int)((dlFileSize * 100L) / mTotalSize);
        ProgressLayout.setProgress(ProgressLayout.DOWNLOAD_MINECRAFT, progress,
                R.string.newdl_downloading_game_files_size, dlSizeMegabytes, dlTotalMegabytes, speed);
    }

    private File createGameJsonPath(String versionId) {
        return new File(ProfilePathHome.getVersionsHome(), versionId + File.separator + versionId + ".json");
    }

    private File createGameJarPath(String versionId) {
        return new File(ProfilePathHome.getVersionsHome(), versionId + File.separator + versionId + ".jar");
    }

    /**
     * Ensure that there is a copy of the client JAR file in the version folder, if a copy is
     * needed.
     * @throws IOException if the copy fails
     */
    private void ensureJarFileCopy() throws IOException {
        if(mSourceJarFile == null) return;
        if(mSourceJarFile.equals(mTargetJarFile)) return;
        if(mTargetJarFile.exists()) return;
        FileUtils.ensureParentDirectory(mTargetJarFile);
        Logging.i("NewMCDownloader", "Copying " + mSourceJarFile.getName() + " to "+mTargetJarFile.getAbsolutePath());
        org.apache.commons.io.FileUtils.copyFile(mSourceJarFile, mTargetJarFile, false);
    }

    private void extractNatives(String versionName) throws IOException {
        if(mDeclaredNatives.isEmpty()) return;
        int totalCount = mDeclaredNatives.size();

        File targetDirectory = new File(PathManager.DIR_CACHE, "natives/"+versionName);
        FileUtils.ensureDirectory(targetDirectory);

        // TurtleLauncher Fast Boot: skip re-extraction entirely if a marker proves the
        // exact same set of source AARs (path + size + mtime) was already extracted here.
        File marker = new File(targetDirectory, ".tl_natives_marker");
        String signature = buildNativesSignature();
        if (AllSettings.getFastBoot().getValue() && marker.isFile()) {
            try {
                String existing = Tools.read(marker);
                if (signature.equals(existing)) {
                    Logging.i("NewMCDownloader", "Fast Boot: skipping natives re-extraction (marker matches)");
                    return;
                }
            } catch (IOException ignored) {
                // fall through and re-extract normally
            }
        }

        ProgressLayout.setProgress(ProgressLayout.DOWNLOAD_MINECRAFT, 0,
                R.string.newdl_extracting_native_libraries, 0, totalCount);

        NativesExtractor nativesExtractor = new NativesExtractor(targetDirectory);
        int extractedCount = 0;
        for(File source : mDeclaredNatives) {
            nativesExtractor.extractFromAar(source);
            extractedCount++;
            ProgressLayout.setProgress(ProgressLayout.DOWNLOAD_MINECRAFT, extractedCount * 100 / totalCount,
                    R.string.newdl_extracting_native_libraries, extractedCount, totalCount);
        }

        try {
            Tools.write(marker.getAbsolutePath(), signature);
        } catch (IOException e) {
            Logging.i("NewMCDownloader", "Failed to write natives extraction marker", e);
        }
    }

    private String buildNativesSignature() {
        StringBuilder sb = new StringBuilder();
        for (File source : mDeclaredNatives) {
            sb.append(source.getAbsolutePath()).append(':')
              .append(source.length()).append(':')
              .append(source.lastModified()).append(';');
        }
        return sb.toString();
    }

    private File downloadGameJson(JMinecraftVersionList.Version verInfo) throws IOException, MirrorTamperedException {
        File targetFile = createGameJsonPath(verInfo.id);
        if(verInfo.sha1 == null && targetFile.canRead() && targetFile.isFile())
            return targetFile;
        FileUtils.ensureParentDirectory(targetFile);
        try {
            DownloadUtils.ensureSha1(targetFile, (AllSettings.getVerifyManifest().getValue() && !AllSettings.getFastBoot().getValue()) ? verInfo.sha1 : null, () -> {
                ProgressLayout.setProgress(ProgressLayout.DOWNLOAD_MINECRAFT, 0,
                        R.string.newdl_downloading_metadata, targetFile.getName());
                DownloadMirror.downloadFileMirrored(DownloadMirror.DOWNLOAD_CLASS_METADATA, verInfo.url, targetFile);
                return null;
            });
        }catch (DownloadUtils.SHA1VerificationException e) {
            if(DownloadMirror.isMirrored()) throw new MirrorTamperedException();
            else throw e;
        }
        return targetFile;
    }

    private JAssets downloadAssetsIndex(JMinecraftVersionList.Version verInfo) throws IOException{
        JMinecraftVersionList.AssetIndex assetIndex = verInfo.assetIndex;
        if(assetIndex == null || verInfo.assets == null) return null;
        File targetFile = new File(ProfilePathHome.getAssetsHome(), "indexes"+ File.separator + verInfo.assets + ".json");
        FileUtils.ensureParentDirectory(targetFile);
        DownloadUtils.ensureSha1(targetFile, AllSettings.getFastBoot().getValue() ? null : assetIndex.sha1, ()-> {
            ProgressLayout.setProgress(ProgressLayout.DOWNLOAD_MINECRAFT, 0,
                    R.string.newdl_downloading_metadata, targetFile.getName());
            DownloadMirror.downloadFileMirrored(DownloadMirror.DOWNLOAD_CLASS_METADATA, assetIndex.url, targetFile);
            return null;
        });
        return Tools.GLOBAL_GSON.fromJson(Tools.read(targetFile), JAssets.class);
    }
    
    private MinecraftClientInfo getClientInfo(JMinecraftVersionList.Version verInfo) {
        Map<String, MinecraftClientInfo> downloads = verInfo.downloads;
        if(downloads == null) return null;
        return downloads.get("client");
    }

    /**
     * Download (if necessary) and process a version's metadata, scheduling all downloads that this
     * version needs.
     * @param verInfo The JMinecraftVersionList.Version from the version list, if available
     * @param versionName The version ID (necessary)
     * @throws IOException if the download of any of the metadata files fails
     */
    private void downloadAndProcessMetadata(JMinecraftVersionList.Version verInfo, String versionName) throws IOException, MirrorTamperedException {
        File versionJsonFile;
        if(verInfo != null) versionJsonFile = downloadGameJson(verInfo);
        else versionJsonFile = createGameJsonPath(versionName);
        if(versionJsonFile.canRead())  {
            verInfo = Tools.GLOBAL_GSON.fromJson(Tools.read(versionJsonFile), JMinecraftVersionList.Version.class);
        } else {
            throw new IOException("Unable to read Version JSON for version " + versionName);
        }

        JAssets assets = downloadAssetsIndex(verInfo);
        if(assets != null) scheduleAssetDownloads(assets);


        MinecraftClientInfo minecraftClientInfo = getClientInfo(verInfo);
        if(minecraftClientInfo != null) scheduleGameJarDownload(minecraftClientInfo, versionName);

        if(verInfo.libraries != null) scheduleLibraryDownloads(verInfo.libraries);

        if(Tools.isValidString(verInfo.inheritsFrom)) {
            JMinecraftVersionList.Version inheritedVersion = AsyncMinecraftDownloader.getListedVersion(verInfo.inheritsFrom);
            // Infinite inheritance !?! :noway:
            downloadAndProcessMetadata(inheritedVersion, verInfo.inheritsFrom);
        }
    }

    private void growDownloadList(int addedElementCount) {
        mScheduledDownloadTasks.ensureCapacity(mScheduledDownloadTasks.size() + addedElementCount);
    }

    private void scheduleDownload(File targetFile, int downloadClass, String url, String sha1,
                                  long size, boolean skipIfFailed) throws IOException {
        FileUtils.ensureParentDirectory(targetFile);
        mTotalFileCount++;
        // Only attempt to check size if we still use the size counter and didn't switch to file counter.
        if(size <= 0 && !mUseFileCounter) {
            try {
                size = DownloadMirror.getContentLengthMirrored(downloadClass, url);
            } catch (Exception e) {
                size = -1;
            }
        }
        if(size < 0) {
            // If we were unable to get the content length ourselves, we automatically fall back
            // to tracking the progress using the file counter.
            size = 0;
            mUseFileCounter = true;
            Logging.i("MinecraftDownloader", "Failed to determine size of "+targetFile.getName()+", switching to file counter");
        }else {
            mTotalSize += size;
        }
        mScheduledDownloadTasks.add(
                new DownloaderTask(targetFile, downloadClass, url, sha1, size, skipIfFailed)
        );
    }

    /**
     * Schedule the download of an AAR library containing the required natives, for later extraction
     * and adding to the library path.
     * @param baseRepository the source Maven repository to download from.
     * @param dependentLibrary the DependentLibrary to get the path from
     * @throws IOException in case if download scheduling fails.
     */
    private void scheduleNativeLibraryDownload(DependentLibrary dependentLibrary) throws IOException {
        String libArtifactPath = Tools.artifactToPath(dependentLibrary);
        if (libArtifactPath == null) {
            throw new IOException("JNA library metadata has no downloadable artifact path: " + dependentLibrary.name);
        }
        LibraryArtifact artifact = dependentLibrary.downloads != null
                ? dependentLibrary.downloads.artifact : null;
        final NativeArchiveResolver.Artifact nativeArchive;
        try {
            nativeArchive = NativeArchiveResolver.resolve(
                    libArtifactPath,
                    artifact != null ? artifact.url : null,
                    dependentLibrary.url
            );
        } catch (IllegalArgumentException e) {
            throw new IOException("Cannot resolve Android JNA native archive for " + dependentLibrary.name, e);
        }
        File targetPath = new File(ProfilePathHome.getLibrariesHome(), nativeArchive.getPath());
        mDeclaredNatives.add(targetPath);
        // This is a required dependency, not an optional classifier. Fail installation on any
        // download/integrity/archive error rather than continue into NativesExtractor with ENOENT.
        scheduleDownload(targetPath, DownloadMirror.DOWNLOAD_CLASS_LIBRARIES,
                nativeArchive.getUrl(), null, 0, false);
    }

    /** Mojang only publishes the Java JAR for JNA 5.17+/-mojang; Android's native is bundled. */
    private static boolean usesBundledJnaNative(String libraryName) {
        final String prefix = "net.java.dev.jna:jna:";
        if (libraryName == null || !libraryName.startsWith(prefix)) return false;
        String version = libraryName.substring(prefix.length());
        if (version.toLowerCase(java.util.Locale.ROOT).contains("-mojang")) return true;
        String[] components = version.split("[.-]");
        try {
            int major = Integer.parseInt(components[0]);
            int minor = Integer.parseInt(components[1]);
            return major > 5 || (major == 5 && minor >= 17);
        } catch (RuntimeException malformedVersion) {
            return false;
        }
    }

    private void scheduleLibraryDownloads(DependentLibrary[] dependentLibraries) throws IOException {
        Tools.preProcessLibraries(dependentLibraries);
        growDownloadList(dependentLibraries.length);
        for(DependentLibrary dependentLibrary : dependentLibraries) {
            if(dependentLibrary.name == null) continue;
            if(dependentLibrary.name.toString().startsWith("org.lwjgl:lwjgl-glfw")) continue;
            if(dependentLibrary.name.toString().startsWith("org.lwjgl:") && dependentLibrary.name.toString().contains(":natives-")) continue;
            // Special handling for JNA Android natives
            boolean skipIfFailed = true;
            if(dependentLibrary.name.toString().startsWith("net.java.dev.jna:jna:")) {
                skipIfFailed = false;
                if (usesBundledJnaNative(dependentLibrary.name.toString())) {
                    // JNA 5.17+ and Mojang's -mojang builds publish the Java JAR but not a
                    // companion Android AAR on libraries.minecraft.net. The app bundles
                    // libjnidispatch.so for every ABI and JREUtils points JNA at that folder.
                    // Avoid deriving a nonexistent .aar URL (HTTP 404); keep downloading the
                    // metadata-declared JNA JAR below.
                    Logging.i("NewMCDownloader", "Using bundled Android JNA native for " + dependentLibrary.name);
                } else {
                    scheduleNativeLibraryDownload(dependentLibrary);
                }
            }

            String libArtifactPath = Tools.artifactToPath(dependentLibrary);
            if (libArtifactPath == null) continue;

            String sha1 = null, url = null;
            long size = 0;
            if(dependentLibrary.downloads != null) {
                if(dependentLibrary.downloads.artifact != null) {
                    LibraryArtifact artifact = dependentLibrary.downloads.artifact;
                    sha1 = artifact.sha1;
                    url = artifact.url;
                    size = artifact.size;
                } else {
                    // If the library has a downloads section but doesn't have an artifact in
                    // it, it is likely natives-only, which means it can be skipped.
                    Logging.i("NewMCDownloader", "Skipped library " + dependentLibrary.name + " due to lack of artifact");
                    continue;
                }
            }
            if(url == null) {
                String repository = dependentLibrary.url == null
                        ? "https://libraries.minecraft.net/"
                        : dependentLibrary.url.trim().replace("http://", "https://");
                if (!repository.endsWith("/")) repository += "/";
                url = repository + libArtifactPath;
            }
            if(!AllSettings.getCheckLibraries().getValue() || AllSettings.getFastBoot().getValue()) sha1 = null;
            scheduleDownload(new File(ProfilePathHome.getLibrariesHome(), libArtifactPath),
                    DownloadMirror.DOWNLOAD_CLASS_LIBRARIES,
                    url, sha1, size, skipIfFailed
            );
        }
    }
    
    private void scheduleAssetDownloads(JAssets assets) throws IOException {
        Map<String, JAssetInfo> assetObjects = assets.objects;
        if(assetObjects == null) return;
        Set<String> assetNames = assetObjects.keySet();
        growDownloadList(assetNames.size());
        for(String asset : assetNames) {
            JAssetInfo assetInfo = assetObjects.get(asset);
            if(assetInfo == null) continue;
            // A corrupt asset index (missing/short hash) used to NPE or throw
            // StringIndexOutOfBounds here and abort the whole install - skip the
            // broken entry instead.
            if(assetInfo.hash == null || assetInfo.hash.length() < 2) {
                Logging.w("NewMCDownloader", "Skipping asset with invalid hash: " + asset);
                continue;
            }
            File targetFile;
            String hashedPath = assetInfo.hash.substring(0, 2) + File.separator + assetInfo.hash;
            String basePath = assets.mapToResources ? ProfilePathHome.getResourcesHome() : ProfilePathHome.getAssetsHome();
            if(assets.virtual || assets.mapToResources) {
                targetFile = new File(basePath, asset);
            } else {
                targetFile = new File(basePath, "objects" + File.separator + hashedPath);
            }
            String sha1 = (AllSettings.getCheckLibraries().getValue() && !AllSettings.getFastBoot().getValue()) ? assetInfo.hash : null;
            scheduleDownload(targetFile,
                    DownloadMirror.DOWNLOAD_CLASS_ASSETS,
                    MINECRAFT_RES + hashedPath,
                    sha1,
                    assetInfo.size,
                    true);
        }
    }

    private void scheduleGameJarDownload(MinecraftClientInfo minecraftClientInfo, String versionName) throws IOException {
        File clientJar = createGameJarPath(versionName);
        String clientSha1 = (AllSettings.getCheckLibraries().getValue() && !AllSettings.getFastBoot().getValue()) ?
                minecraftClientInfo.sha1 : null;
        growDownloadList(1);
        scheduleDownload(clientJar,
                DownloadMirror.DOWNLOAD_CLASS_LIBRARIES,
                minecraftClientInfo.url,
                clientSha1,
                minecraftClientInfo.size,
                false
        );
        // Store the path of the JAR to copy it into our new version folder later.
        mSourceJarFile = clientJar;
    }

    private static byte[] getLocalBuffer() {
        byte[] tlb = sThreadLocalDownloadBuffer.get();
        if(tlb != null) return tlb;
        tlb = new byte[32768];
        sThreadLocalDownloadBuffer.set(tlb);
        return tlb;
    }

    private final class DownloaderTask implements Runnable, Tools.DownloaderFeedback {
        private final File mTargetPath;
        private final String mTargetUrl;
        private String mTargetSha1;
        private final int mDownloadClass;
        private final boolean mSkipIfFailed;
        private long mLastCurr;
        private final long mDownloadSize;

        DownloaderTask(File targetPath, int downloadClass, String targetUrl, String targetSha1,
                       long downloadSize, boolean skipIfFailed) {
            this.mTargetPath = targetPath;
            this.mTargetUrl = targetUrl;
            this.mTargetSha1 = targetSha1;
            this.mDownloadClass = downloadClass;
            this.mDownloadSize = downloadSize;
            this.mSkipIfFailed = skipIfFailed;
        }

        private String downloadSha1() throws IOException {
            String downloadedHash = DownloadMirror.downloadStringMirrored(
                    mDownloadClass, mTargetUrl + ".sha1"
            );
            if(!Tools.isValidString(downloadedHash)) return null;
            // Ensure that we don't have leading/trailing whitespaces before checking hash length
            downloadedHash = downloadedHash.trim();
            // SHA1 is made up of 20 bytes, which means 40 hexadecimal digits, which means 40 chars
            if(downloadedHash.length() != 40) return null;
            return downloadedHash;
        }

        /*
         * Maven repositories usually have the hash of a library near it, like:
         * .../libraryName-1.0.jar
         * .../libraryName.1.0.jar.sha1
         * Since Minecraft libraries are stored in maven repositories, try to use
         * this when downloading libraries without hashes in the json.
         */
        private void tryGetLibrarySha1() {
            String resultHash = null;
            try {
                resultHash = downloadSha1();
                // The hash is a 40-byte download.
                mInternetUsageCounter.getAndAdd(40);
            }catch (IOException e) {
                Logging.i("MinecraftDownloader", "Failed to download hash", e);
            }
            if(resultHash != null) {
                Logging.i("MinecraftDownloader", "Got hash: "+resultHash+ " for "+FileUtils.getFileName(mTargetUrl));
                mTargetSha1 = resultHash;
            }
        }

        @Override
        public void run() {
            try {
                runCatching();
            }catch (Exception e) {
                mDownloaderThreadException.set(e);
            }
        }

        private boolean hasUsableExistingFile() {
            if (!mTargetPath.isFile() || !mTargetPath.canRead()) return false;
            return !mTargetPath.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".aar")
                    || NativesExtractor.isValidAarForDevice(mTargetPath);
        }

        private void runCatching() throws Exception {
            boolean hashCheckingWanted = AllSettings.getCheckLibraries().getValue() && !AllSettings.getFastBoot().getValue();
            if(mDownloadClass == DownloadMirror.DOWNLOAD_CLASS_LIBRARIES && !Tools.isValidString(mTargetSha1) && hashCheckingWanted) {
                // Use repository metadata's checksum where present; the AAR URL is derived from
                // the corresponding version metadata JAR URL, so its .sha1 is repository-local.
                tryGetLibrarySha1();
            }
            if(Tools.isValidString(mTargetSha1)) {
                verifyFileSha1();
            }else {
                mTargetSha1 = null; // ensureSha1 treats null as "no checksum known".
                if(hasUsableExistingFile()) finishWithoutDownloading();
                else {
                    if (mTargetPath.exists() && !mTargetPath.delete()) {
                        throw new IOException("Cannot remove incomplete dependency file: " + mTargetPath);
                    }
                    downloadFile();
                }
            }
        }
        
        private void verifyFileSha1() throws Exception {
            if(hasUsableExistingFile() && Tools.compareSHA1(mTargetPath, mTargetSha1)) {
                finishWithoutDownloading();
            } else {
                downloadFile();
            }
        }
        
        private void downloadFile() throws Exception {
            File parent = mTargetPath.getParentFile();
            if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
                throw new IOException("Cannot create dependency directory for " + mTargetPath);
            }
            // ensureSha1 performs its own 5 attempts when a trusted hash exists. For libraries
            // whose repository omits .sha1 (some AARs), retry the whole isolated temp-file
            // transaction so interrupted/truncated responses cannot become the cached file.
            int attempts = Tools.isValidString(mTargetSha1) ? 1 : 3;
            Exception lastError = null;
            for (int attempt = 1; attempt <= attempts; attempt++) {
                File temporary = new File(parent, mTargetPath.getName() + ".part-" + UUID.randomUUID());
                try {
                    DownloadUtils.ensureSha1(temporary, mTargetSha1, () -> {
                        DownloadMirror.downloadFileMirrored(mDownloadClass, mTargetUrl, temporary,
                                getLocalBuffer(), this);
                        return null;
                    });
                    if (!temporary.isFile() || temporary.length() == 0L) {
                        throw new IOException("Download produced an empty dependency: " + mTargetUrl);
                    }
                    if (mDownloadSize > 0 && temporary.length() != mDownloadSize) {
                        throw new IOException("Downloaded dependency size mismatch for " + mTargetUrl +
                                " (expected " + mDownloadSize + ", got " + temporary.length() + ")");
                    }
                    if (temporary.getName().toLowerCase(java.util.Locale.ROOT).contains(".aar.part-")
                            && !NativesExtractor.isValidAarForDevice(temporary)) {
                        throw new IOException("Downloaded Android native archive is invalid or has no libraries for this device ABI: " + mTargetUrl);
                    }
                    try {
                        Files.move(temporary.toPath(), mTargetPath.toPath(),
                                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                    } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                        Files.move(temporary.toPath(), mTargetPath.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    }
                    lastError = null;
                    break;
                } catch (Exception e) {
                    lastError = e;
                    Logging.w("MinecraftDownloader", "Dependency download attempt " + attempt + "/" + attempts +
                            " failed for " + mTargetUrl, e);
                    if (e instanceof DownloadUtils.HttpStatusException &&
                            ((DownloadUtils.HttpStatusException) e).getStatusCode() == 404) break;
                } finally {
                    if (temporary.exists() && !temporary.delete()) {
                        Logging.w("MinecraftDownloader", "Could not remove incomplete download " + temporary);
                    }
                }
            }
            if (lastError != null) {
                if(!mSkipIfFailed) {
                    throw new IOException("Required dependency download failed: " + mTargetPath.getName() + " from " + mTargetUrl, lastError);
                }
                Logging.w("MinecraftDownloader", "Optional dependency download failed: " + mTargetUrl, lastError);
            }
            mProcessedFileCounter.incrementAndGet();
        }

        private void finishWithoutDownloading() {
            mProcessedFileCounter.incrementAndGet();
            mProcessedSizeCounter.addAndGet(mDownloadSize);
        }

        @Override
        public void updateProgress(long curr, long max) {
            long delta = curr - mLastCurr;
            mProcessedSizeCounter.addAndGet(delta);
            mInternetUsageCounter.addAndGet(delta);
            mLastCurr = curr;
        }
    }
}
