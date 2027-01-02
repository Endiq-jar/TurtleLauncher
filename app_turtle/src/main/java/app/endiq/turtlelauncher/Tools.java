package app.endiq.turtlelauncher;

import static android.os.Build.VERSION.SDK_INT;
import static app.endiq.turtlelauncher.TurtleApplication.sExecutorService;

import android.app.Activity;
import app.endiq.turtlelauncher.ui.dialog.EditTextDialog;
import app.endiq.turtlelauncher.utils.runtime.SelectRuntimeUtils;
import android.app.ActivityManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Insets;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.DocumentsProvider;
import android.provider.OpenableColumns;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import android.content.res.Configuration;
import app.endiq.turtlelauncher.ui.activity.BaseActivity;
import app.endiq.turtlelauncher.setting.AllStaticSettings;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import app.endiq.turtlelauncher.awt.AWTActivity;
import app.endiq.turtlelauncher.game.GameActivity;
import app.endiq.turtlelauncher.game.renderer.RenderSpec;
import app.endiq.turtlelauncher.instances.Instance;
import app.endiq.turtlelauncher.utils.lifecycle.ContextExecutor;
import app.endiq.turtlelauncher.utils.lifecycle.ContextExecutorTask;
import app.endiq.turtlelauncher.utils.HashUtils;
import app.endiq.turtlelauncher.utils.maven.MavenName;
import app.endiq.turtlelauncher.utils.maven.MavenNameAdapter;
import app.endiq.turtlelauncher.utils.memory.MemoryHoleFinder;
import app.endiq.turtlelauncher.utils.memory.SelfMapsParser;
import app.endiq.turtlelauncher.multirt.MultiRTUtils;
import app.endiq.turtlelauncher.prefs.LauncherPreferences;
import app.endiq.turtlelauncher.utils.FileUtils;
import app.endiq.turtlelauncher.utils.GpuUtils;
import app.endiq.turtlelauncher.value.DependentLibrary;
import app.endiq.turtlelauncher.value.LibraryArtifact;

import org.apache.commons.io.IOUtils;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import android.content.pm.PackageManager;
import app.endiq.turtlelauncher.feature.customprofilepath.ProfilePathHome;
import app.endiq.turtlelauncher.feature.version.Version;
import app.endiq.turtlelauncher.tasks.turtlejson.TurtleJsonExtras;
import app.endiq.turtlelauncher.tasks.MojangLwjglCompat;
import app.endiq.turtlelauncher.value.TurtleJsonRule;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.codec.digest.DigestUtils;
import java.io.OutputStream;
@SuppressWarnings("IOStreamConstructor")
public final class Tools {
    public static final String NOTIFICATION_CHANNEL_DEFAULT = "channel_id";
    public static final String MAVEN_CENTRAL = "https://maven-central-eu.storage-download.googleapis.com/maven2/";
    public  static final float BYTE_TO_MB = 1024 * 1024;
    public static final String LAUNCHERPROFILES_RTPREFIX = "turtle://";
    private static final boolean isClientFirst = false;
    public static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    public static String APP_NAME = "TurtleLauncher";

    public static final Gson GLOBAL_GSON = new GsonBuilder()
            .registerTypeAdapter(MavenName.class, new MavenNameAdapter())
            .setPrettyPrinting()
            .create();

    public static final String URL_HOME = "https://github.com/Endiq-jar/TurtleLauncher";
    public static String NATIVE_LIB_DIR;
    public static String DIR_DATA; //Initialized later to get context
    public static File DIR_CACHE;
    public static String MULTIRT_HOME;
    public static int DEVICE_ARCHITECTURE;

    // New since 3.3.1
    public static String DIR_ACCOUNT_NEW;
    // PojavLauncher is left for compatibility purposes
    public static String DIR_GAME_HOME = Environment.getExternalStorageDirectory().getAbsolutePath() + "/games/PojavLauncher";
    public static String DIR_GAME_NEW;

    // New since 2.4.2
    public static String DIR_HOME_VERSION;
    public static String DIR_HOME_LIBRARY;

    public static String DIR_HOME_CRASH;

    public static String ASSETS_PATH;
    public static String OBSOLETE_RESOURCES_PATH;
    public static String CTRLMAP_PATH;
    public static String CTRLDEF_FILE;

    public static final Object WAIT_OBJECT = new Object();


    private static @Nullable File getAppStorageRoot(Context ctx) {
        if(SDK_INT >= 29) {
            return ctx.getExternalFilesDir(null);
        }
        File externalStorageDirectory = Environment.getExternalStorageDirectory();
        if(externalStorageDirectory == null) return null;
        // PojavLauncher is left for compatibility purposes
        File launcherRoot = new File(externalStorageDirectory,"games/PojavLauncher");
        if(!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(launcherRoot))) return null;
        return launcherRoot;
    }

    /**
     * Checks if the Pojav's storage root is accessible and read-writable
     * @param context context to get the storage root if it's not set yet
     * @return true if storage is fine, false if storage is not accessible
     */
    public static boolean checkStorageRoot(Context context) {
        return getAppStorageRoot(context) != null;
    }

    /**
     * Checks if the Pojav's storage root is accessible and read-writable. If it's not, starts
     * the MissingStorageActivity and finishes the supplied activity.
     * @param context the Activity that checks for storage availability
     * @return whether the storage is available or not.
     */
    public static boolean checkStorageInteractive(Activity context) {
        if(!Tools.checkStorageRoot(context)) {
            context.startActivity(new Intent(context, MissingStorageActivity.class));
            context.finish();
            return false;
        }
        return true;
    }

    /**
     * Initialize context constants most necessary for launcher's early startup phase
     * that are not dependent on user storage.
     * All values that depend on DIR_DATA and are not dependent on DIR_GAME_HOME must
     * be initialized here.
     * @param ctx the context for initialization.
     */
    public static void initEarlyConstants(Context ctx) {
        DIR_CACHE = ctx.getCacheDir();
        DIR_DATA = ctx.getFilesDir().getParent();
        MULTIRT_HOME = DIR_DATA + "/runtimes";
        DIR_ACCOUNT_NEW = DIR_DATA + "/accounts";
        NATIVE_LIB_DIR = ctx.getApplicationInfo().nativeLibraryDir;
    }

    /**
     * Initialize context constants that depend on user storage.
     * Any value (in)directly dependent on DIR_GAME_HOME should be set only here.
     * You ABSOLUTELY MUST check for storage presence using checkStorageRoot() before calling this.
     */
    public static void initStorageConstants(Context ctx){
        initEarlyConstants(ctx);
        File appStorageRoot = getAppStorageRoot(ctx);
        if(appStorageRoot == null) throw new RuntimeException("Whoops! You have to put the SD into your phone.");
        DIR_GAME_HOME = appStorageRoot.getAbsolutePath();
        DIR_GAME_NEW = DIR_GAME_HOME + "/.minecraft";
        DIR_HOME_VERSION = DIR_GAME_NEW + "/versions";
        DIR_HOME_LIBRARY = DIR_GAME_NEW + "/libraries";
        DIR_HOME_CRASH = DIR_GAME_NEW + "/crash-reports";
        ASSETS_PATH = DIR_GAME_NEW + "/assets";
        OBSOLETE_RESOURCES_PATH = DIR_GAME_NEW + "/resources";
        CTRLMAP_PATH = DIR_GAME_HOME + "/controlmap";
        CTRLDEF_FILE = DIR_GAME_HOME + "/controlmap/default.json";
    }

    public static void buildNotificationChannel(Context context){
        if(Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel channel = new NotificationChannel(
                context.getString(R.string.notif_channel_id),
                context.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT);
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        manager.createNotificationChannel(channel);
    }


    public static DisplayMetrics getDisplayMetrics(Activity activity) {
        DisplayMetrics displayMetrics = new DisplayMetrics();

        if(SDK_INT >= Build.VERSION_CODES.N && (activity.isInMultiWindowMode() || activity.isInPictureInPictureMode())){
            //For devices with free form/split screen, we need window size, not screen size.
            displayMetrics = activity.getResources().getDisplayMetrics();
        }else{
            if (SDK_INT >= Build.VERSION_CODES.R) {
                Objects.requireNonNull(activity.getDisplay()).getRealMetrics(displayMetrics);
            } else { // Removed the clause for devices with unofficial notch support, since it also ruins all devices with virtual nav bars before P
                activity.getWindowManager().getDefaultDisplay().getRealMetrics(displayMetrics);
            }
        }
        currentDisplayMetrics = displayMetrics;
        return displayMetrics;
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private static void setCutoutMode(Window window, boolean ignoreNotch) {
        WindowManager.LayoutParams layoutParams = window.getAttributes();
        if (ignoreNotch) {
            layoutParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        } else {
            layoutParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
        }
        window.setFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
    }

    @SuppressWarnings("deprecation")
    private static void setLegacyFullscreen(View insetView, boolean fullscreen) {
        View.OnSystemUiVisibilityChangeListener listener = (visibility)->{
            if(fullscreen && (visibility & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
                insetView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
            }else if(!fullscreen) {
                insetView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
            }
        };
        listener.onSystemUiVisibilityChange(insetView.getSystemUiVisibility());
        insetView.setOnSystemUiVisibilityChangeListener(listener);
    }

    public static void setInsetsMode(Activity activity, boolean noSystemBars, boolean ignoreNotch) {
        Window window = activity.getWindow();
        View insetView = activity.findViewById(android.R.id.content);
        // Don't ignore system bars in window mode (will put game behind window button bar)
        if(SDK_INT >= Build.VERSION_CODES.N && activity.isInMultiWindowMode()) noSystemBars = false;

        int bgColor;
        // The status bars are completely transparent and will take their color from the inset view
        // background drawable.
        if(!noSystemBars) bgColor = activity.getResources().getColor(R.color.background_status_bar);
        else bgColor = Color.BLACK;

        // On API 35 onwards, apps are edge-to-edge by default and are controlled entirely though the
        // inset API. On levels below, we still need to set the correct cutout mode.
        if(SDK_INT >= Build.VERSION_CODES.P) setCutoutMode(window, ignoreNotch);

        // The AppCompat APIs don't work well, and break when opening alert dialogs on older Android
        // versions. Use the legacy fullscreen flags for lower APIs. (notch is already handled above)
        if(SDK_INT < Build.VERSION_CODES.R) {
            setLegacyFullscreen(insetView, noSystemBars);
            return;
        }
        // Code below expects this to be set to false, since that's the SDK 35 default.
        if(SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.setDecorFitsSystemWindows(false);
        }

        WindowInsetsController insetsController = window.getInsetsController();
        if(insetsController != null) {
            insetsController.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if(noSystemBars) insetsController.hide(WindowInsets.Type.systemBars());
            else insetsController.show(WindowInsets.Type.systemBars());
        }

        boolean fFullscreen = noSystemBars;
        insetView.setOnApplyWindowInsetsListener((v, windowInsets) -> {
            int insetMask = 0;
            if(!fFullscreen) insetMask |= WindowInsets.Type.systemBars();
            if(!ignoreNotch) insetMask |= WindowInsets.Type.displayCutout();
            if(insetMask != 0) {
                Insets insets = windowInsets.getInsets(insetMask);
                v.setBackground(new InsetBackground(insets,bgColor));
                insetView.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            }else {
                insetView.setPadding(0, 0, 0, 0);
                v.setBackground(null);
            }
            return WindowInsets.CONSUMED;
        });
        insetView.requestApplyInsets();
    }

    // Note: this should *NOT* be used for positioning and sizing things on the screen
    public static DisplayMetrics currentDisplayMetrics;

    public static float dpToPx(float dp) {
        //Better hope for the currentDisplayMetrics to be good
        return dp * currentDisplayMetrics.density;
    }

    public static float pxToDp(float px){
        //Better hope for the currentDisplayMetrics to be good
        return px / currentDisplayMetrics.density;
    }

    public static void copyAssetFile(Context ctx, String assetPath, String output, boolean overwrite) throws IOException {
        String fileName = FileUtils.getFileName(assetPath);
        if(fileName == null) fileName = assetPath;
        File outputFile = new File(output, fileName);
        copyAssetFile(ctx.getAssets(), assetPath, outputFile, overwrite);
    }

    public static void copyAssetFile(AssetManager assetManager, String fileName, File output, boolean overwrite) throws IOException {
        FileUtils.ensureParentDirectory(output);
        if(output.exists() && !overwrite) return;
        try (
                InputStream inputStream = assetManager.open(fileName);
                FileOutputStream fileOutputStream = new FileOutputStream(output)
        ){
            IOUtils.copy(inputStream, fileOutputStream);
        }
    }

    public static String printToString(Throwable throwable) {
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        throwable.printStackTrace(printWriter);
        printWriter.close();
        return stringWriter.toString();
    }

    public static void showError(Context ctx, Throwable e) {
        showError(ctx, e, false);
    }

    public static void showError(final Context ctx, final Throwable e, final boolean exitIfOk) {
        showError(ctx, R.string.global_error, null ,e, exitIfOk, false);
    }
    public static void showError(final Context ctx, final int rolledMessage, final Throwable e) {
        showError(ctx, R.string.global_error, ctx.getString(rolledMessage), e, false, false);
    }
    public static void showError(final Context ctx, final String rolledMessage, final Throwable e) {
        showError(ctx, R.string.global_error, rolledMessage, e, false, false);
    }
    public static void showError(final Context ctx, final String rolledMessage, final Throwable e, boolean exitIfOk) {
        showError(ctx, R.string.global_error, rolledMessage, e, exitIfOk, false);
    }
    public static void showError(final Context ctx, final int title, final String rolledMessage, final Throwable e) {
        showError(ctx, title, rolledMessage, e, false, false);
    }
    public static void showError(final Context ctx, final int titleId, final Throwable e, final boolean exitIfOk) {
        showError(ctx, titleId, null, e, exitIfOk, false);
    }

    private static void showError(final Context ctx, final int titleId, final String rolledMessage, final Throwable e, final boolean exitIfOk, final boolean showMore) {
        if(e instanceof ContextExecutorTask) {
            ContextExecutor.execute((ContextExecutorTask) e);
            return;
        }

        Runnable runnable = () -> {
            final String errMsg = showMore ? printToString(e) : rolledMessage != null ? rolledMessage : e.getMessage();
            AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                    .setTitle(titleId)
                    .setMessage(errMsg)
                    .setPositiveButton(android.R.string.ok, (p1, p2) -> {
                        if(exitIfOk) {
                            if (ctx instanceof GameActivity) {
                                fullyExit();
                            } else if (ctx instanceof Activity) {
                                ((Activity) ctx).finish();
                            }
                        }
                    })
                    .setNegativeButton(showMore ? R.string.error_show_less : R.string.error_show_more, (p1, p2) -> showError(ctx, titleId, rolledMessage, e, exitIfOk, !showMore))
                    .setNeutralButton(android.R.string.copy, (p1, p2) -> {
                        ClipboardManager mgr = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                        mgr.setPrimaryClip(ClipData.newPlainText("error", printToString(e)));
                        if(exitIfOk) {
                            if (ctx instanceof GameActivity) {
                                fullyExit();
                            } else {
                                ((Activity) ctx).finish();
                            }
                        }
                    })
                    .setCancelable(!exitIfOk);
            builder.show();
        };

        if (ctx instanceof Activity) {
            ((Activity) ctx).runOnUiThread(runnable);
        } else {
            runnable.run();
        }
    }

    /**
     * Show the error remotely in a context-aware fashion. Has generally the same behaviour as
     * Tools.showError when in an activity, but when not in one, sends a notification that opens an
     * activity and calls Tools.showError().
     * NOTE: If the Throwable is a ContextExecutorTask and when not in an activity,
     * its executeWithApplication() method will never be called.
     * @param e the error (throwable)
     */
    public static void showErrorRemote(Throwable e) {
        showErrorRemote(null, e);
    }
    public static void showErrorRemote(Context context, int rolledMessage, Throwable e) {
        showErrorRemote(context.getString(rolledMessage), e);
    }
    public static void showErrorRemote(String rolledMessage, Throwable e) {
        // I WILL embrace layer violations because Android's concept of layers is STUPID
        // We live in the same process anyway, why make it any more harder with this needless
        // abstraction?

        // Add your Context-related rage here
        ContextExecutor.execute(new ShowErrorActivity.RemoteErrorTask(e, rolledMessage));
    }



    public static void dialogOnUiThread(final Activity activity, final CharSequence title, final CharSequence message) {
        activity.runOnUiThread(()->dialog(activity, title, message));
    }

    public static void dialogOnUiThread(final Activity activity, final int title, final int message) {
        activity.runOnUiThread(()->dialog(activity, title, message));
    }

    public static void dialog(final Context context, final CharSequence title, final CharSequence message) {
        new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    public static void dialog(final Context context, final int title, final int message) {
        new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    public static void openURL(Activity act, String url) {
        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            browserIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(browserIntent);
        } catch (ActivityNotFoundException e) {
            Tools.showError(act, e);
        }
    }

    public static void preProcessLibrary(DependentLibrary libItem) {
        MavenName libName = libItem.name;
        String[] version = libName.version.split("\\.");
        if (libName.module.equals("jna") && libName.provider.equals("net.java.dev.jna")) {
            // Special handling for LabyMod 1.8.9, Forge 1.12.2(?) and oshi
            // we have libjnidispatch 5.13.0 in jniLibs directory
            if (Integer.parseInt(version[0]) >= 5 && Integer.parseInt(version[1]) >= 13)
                return;
            Log.d(APP_NAME, "Library " + libItem.name + " has been changed to version 5.13.0");
            createLibraryInfo(libItem);
            libItem.name = new MavenName(libName.provider, libName.module, "5.13.0");
            libItem.downloads.artifact.path = "net/java/dev/jna/jna/5.13.0/jna-5.13.0.jar";
            libItem.downloads.artifact.sha1 = "1200e7ebeedbe0d10062093f32925a912020e747";
            libItem.downloads.artifact.url = MAVEN_CENTRAL+"net/java/dev/jna/jna/5.13.0/jna-5.13.0.jar";
            libItem.downloads.artifact.size = 1879325;
            libItem.replaced = true;
        } else if (libName.module.equals("oshi-core") && libName.provider.equals("com.github.oshi")) {
            //if (Integer.parseInt(version[0]) >= 6 && Integer.parseInt(version[1]) >= 3) return;
            // FIXME: ensure compatibility

            if (Integer.parseInt(version[0]) != 6 || Integer.parseInt(version[1]) != 2)
                return;
            Log.d(APP_NAME, "Library " + libItem.name + " has been changed to version 6.3.0");
            createLibraryInfo(libItem);
            libItem.name = new MavenName(libName.provider, libName.module, "6.3.0");
            libItem.downloads.artifact.path = "com/github/oshi/oshi-core/6.3.0/oshi-core-6.3.0.jar";
            libItem.downloads.artifact.sha1 = "9e98cf55be371cafdb9c70c35d04ec2a8c2b42ac";
            libItem.downloads.artifact.url = MAVEN_CENTRAL+"com/github/oshi/oshi-core/6.3.0/oshi-core-6.3.0.jar";
            libItem.downloads.artifact.size = 957945;
            libItem.replaced = true;
        }
    }

    public static String read(InputStream is) throws IOException {
        String readResult = IOUtils.toString(is, StandardCharsets.UTF_8);
        is.close();
        return readResult;
    }

    public static String read(String path) throws IOException {
        return read(new FileInputStream(path));
    }

    public static String read(File path) throws IOException {
        return read(new FileInputStream(path));
    }

    public static void write(File path, String content) throws IOException {
        FileUtils.ensureParentDirectory(path);
        try (FileOutputStream fileOutputStream = new FileOutputStream(path)){
            IOUtils.write(content, fileOutputStream);
        }
    }
    public static void write(String path, String content) throws IOException {
        write(new File(path), content);
    }
    public static void write(InputStream source, File dest) throws IOException {
        try(FileOutputStream fos = new FileOutputStream(dest)){
            byte[] buf = new byte[65535];
            int len;
            while((len = source.read(buf)) > 0) {
                fos.write(buf, 0, len);
            }
            fos.flush();
        }
    }

    public static boolean isAndroid8OrHigher() {
        return SDK_INT >= 26;
    }

    public static void fullyExit() {
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    public static void printLauncherInfo(String gameVersion, String javaArguments, RenderSpec renderer, Context ctx) {
        Logger.appendToLog("Info: Launcher version: " + BuildConfig.VERSION_NAME);
        Logger.appendToLog("Info: Build type: " + BuildConfig.BUILD_TYPE);
        Logger.appendToLog("Info: Architecture: " + Architecture.archAsString(DEVICE_ARCHITECTURE));
        Logger.appendToLog("Info: Device model: " + Build.MANUFACTURER + " " +Build.MODEL);
        Logger.appendToLog("Info: API version: " + SDK_INT);
        Logger.appendToLog("Info: Selected game version: " + gameVersion);
        Logger.appendToLog("Info: Custom Java arguments: \"" + javaArguments + "\"");
        GpuUtils.GLInfo info = GpuUtils.getGlInfo();
        Logger.appendToLog("Info: Total RAM on device: " + getTotalDeviceMemory(ctx) + " Mb");
        Logger.appendToLog("Info: RAM allocated: " + LauncherPreferences.PREF_RAM_ALLOCATION + " Mb");
        Logger.appendToLog("Info: Graphics device: "+info.vendor+ " "+info.renderer+" (OpenGL ES "+info.glesMajorVersion+")");
        Logger.appendToLog("Info: Selected renderer: " + renderer.tag() + " (" + renderer.name() + ")");
    }

    public static JVersionList.Version getVersionInfo(String versionName) {
        return getVersionInfo(versionName, false);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static JVersionList.Version getVersionInfo(String versionName, boolean skipInheriting) {
        try {
            JVersionList.Version customVer = GLOBAL_GSON.fromJson(read(DIR_HOME_VERSION + "/" + versionName + "/" + versionName + ".json"), JVersionList.Version.class);
            if (skipInheriting || customVer.inheritsFrom == null || customVer.inheritsFrom.equals(customVer.id)) {
            } else {
                JVersionList.Version inheritsVer;
                //If it won't download, just search for it
                try{
                    inheritsVer = GLOBAL_GSON.fromJson(read(DIR_HOME_VERSION + "/" + customVer.inheritsFrom + "/" + customVer.inheritsFrom + ".json"), JVersionList.Version.class);
                }catch(IOException e) {
                    throw new RuntimeException("Can't find the source version for "+ versionName +" (req version="+customVer.inheritsFrom+")");
                }
                //inheritsVer.inheritsFrom = inheritsVer.id;
                insertSafety(inheritsVer, customVer,
                        "assetIndex", "assets", "id",
                        "mainClass", "minecraftArguments",
                        "releaseTime", "time", "type", "environment",
                        "disableRendererChecks"
                );


                // Inheriting Minecraft 1.13+ with append custom args
                if (inheritsVer.arguments != null && customVer.arguments != null &&
                    inheritsVer.arguments.game != null && customVer.arguments.game != null) {
                    List totalArgList = new ArrayList(Arrays.asList(inheritsVer.arguments.game));

                    int nskip = 0;
                    for (int i = 0; i < customVer.arguments.game.length; i++) {
                        if (nskip > 0) {
                            nskip--;
                            continue;
                        }

                        Object perCustomArg = customVer.arguments.game[i];
                        if (perCustomArg instanceof String) {
                            String perCustomArgStr = (String) perCustomArg;
                            // Check if there is a duplicate argument on combine
                            if (perCustomArgStr.startsWith("--") && totalArgList.contains(perCustomArgStr)) {
                                perCustomArg = customVer.arguments.game[i + 1];
                                if (perCustomArg instanceof String) {
                                    perCustomArgStr = (String) perCustomArg;
                                    // If the next is argument value, skip it
                                    if (!perCustomArgStr.startsWith("--")) {
                                        nskip++;
                                    }
                                }
                            } else {
                                totalArgList.add(perCustomArgStr);
                            }
                        } else if (!totalArgList.contains(perCustomArg)) {
                            totalArgList.add(perCustomArg);
                        }
                    }

                    inheritsVer.arguments.game = totalArgList.toArray(new Object[0]);
                }

                customVer = inheritsVer;
            }

            // LabyMod 4 sets version instead of majorVersion
            if (customVer.javaVersion != null && customVer.javaVersion.majorVersion == 0) {
                customVer.javaVersion.majorVersion = customVer.javaVersion.version;
            }
            return customVer;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void waitOnObj(){
        try {
            synchronized (WAIT_OBJECT) {
                WAIT_OBJECT.wait();
                throw new RuntimeException();
            }
        } catch (InterruptedException e) {
            throw new RuntimeException();
        }
    }

    // Prevent NullPointerException
    private static void insertSafety(JVersionList.Version targetVer, JVersionList.Version fromVer, String... keyArr) {
        for (String key : keyArr) {
            Object value = null;
            try {
                Field fieldA = fromVer.getClass().getDeclaredField(key);
                value = fieldA.get(fromVer);
                if (((value instanceof String) && !((String) value).isEmpty()) || value != null) {
                    Field fieldB = targetVer.getClass().getDeclaredField(key);
                    fieldB.set(targetVer, value);
                }
            } catch (Throwable th) {
                Log.w(APP_NAME, "Unable to insert " + key + "=" + value, th);
            }
        }
    }

    public static String getSelectedRuntime(Instance instance) {
        String runtime = LauncherPreferences.PREF_DEFAULT_RUNTIME;
        String profileRuntime = instance.selectedRuntime;
        if(profileRuntime != null) {
            if(MultiRTUtils.forceReread(profileRuntime).versionString != null) {
                runtime = profileRuntime;
            }
        }
        return runtime;
    }

    public static void createLibraryInfo(DependentLibrary library) {
        if(library.downloads == null || library.downloads.artifact == null)
            library.downloads = new DependentLibrary.LibraryDownloads(new LibraryArtifact());
    }

    public interface DownloaderFeedback {
        void updateProgress(long curr, long max);
    }


    public static int getTotalDeviceMemory(Context ctx){
        ActivityManager actManager = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        actManager.getMemoryInfo(memInfo);
        return (int) (memInfo.totalMem / 1048576L);
    }

    public static int getFreeDeviceMemory(Context ctx){
        ActivityManager actManager = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        actManager.getMemoryInfo(memInfo);
        return (int) (memInfo.availMem / 1048576L);
    }

    private static int internalGetMaxContinuousAddressSpaceSize() throws Exception{
        MemoryHoleFinder memoryHoleFinder = new MemoryHoleFinder();
        new SelfMapsParser(memoryHoleFinder).run();
        long largestHole = memoryHoleFinder.getLargestHole();
        if(largestHole == -1) return -1;
        else return (int)(largestHole / 1048576L);
    }

    public static int getMaxContinuousAddressSpaceSize() {
        try {
            return internalGetMaxContinuousAddressSpaceSize();
        }catch (Exception e){
            Log.w("Tools", "Failed to find the largest uninterrupted address space");
            return -1;
        }
    }

    public static int getDisplayFriendlyRes(int displaySideRes, float scaling){
        displaySideRes = (int)(displaySideRes * scaling);
        if(displaySideRes % 2 != 0) displaySideRes --;
        return displaySideRes;
    }

    public static String getFileName(Context ctx, Uri uri) {
        try(Cursor c = ctx.getContentResolver().query(uri, null, null, null, null)) {
            if(c == null) return uri.getLastPathSegment(); // idk myself but it happens on asus file manager
            if(!c.moveToFirst()) return uri.getLastPathSegment();
            int columnIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
            if(columnIndex == -1) return uri.getLastPathSegment();
            return c.getString(columnIndex);
        } catch (Exception e) {
            // Turns out that the content resolver can throw you literally anything if the underlying provider crashes
            // Fall back in that case
            return uri.getLastPathSegment();
        }
    }

    /** Swap the main fragment with another */
    public static void swapFragment(FragmentActivity fragmentActivity , Class<? extends Fragment> fragmentClass,
                                    @Nullable String fragmentTag, @Nullable Bundle bundle) {
        // When people tab out, it might happen
        //TODO handle custom animations
        fragmentActivity.getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .addToBackStack(fragmentClass.getName())
                .replace(R.id.container_fragment, fragmentClass, bundle, fragmentTag).commit();
    }

    public static void backToMainMenu(FragmentActivity fragmentActivity) {
        fragmentActivity.getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);

    }

    /** Remove the current fragment */
    public static void removeCurrentFragment(FragmentActivity fragmentActivity){
        fragmentActivity.getSupportFragmentManager().popBackStack();
    }

    /** Launch the mod installer activity. The Uri must be from our own content provider or
     * from ACTION_OPEN_DOCUMENT
     */
    public static void launchModInstaller(Context context, @NonNull Uri uri){
        Intent intent = new Intent(context, AWTActivity.class);
        intent.putExtra("modUri", uri);
        context.startActivity(intent);
    }

    public static void installMod(Activity activity, boolean customJavaArgs) {
        if (MultiRTUtils.getExactJreName(8) == null) {
            app.endiq.turtlelauncher.context.TurtleToast.make(activity, R.string.multirt_nojava8rt, android.widget.Toast.LENGTH_LONG).show();
            return;
        }

        if(!customJavaArgs){ // Launch the intent to get the jar file
            if(!(activity instanceof LauncherActivity))
                throw new IllegalStateException("Cannot start Mod Installer without LauncherActivity");
            LauncherActivity launcherActivity = (LauncherActivity)activity;
            launcherActivity.modInstallerLauncher.launch(null);
            return;
        }

        // install mods with custom arguments
        new EditTextDialog.Builder(activity)
                .setTitle(R.string.dialog_select_jar)
                .setHintText("-jar/-cp /path/to/file.jar ...")
                .setAsRequired()
                .setConfirmListener((editBox, checked) -> {
                    Intent intent = new Intent(activity, JavaGUILauncherActivity.class);
                    intent.putExtra("javaArgs", editBox.getText().toString());
                    SelectRuntimeUtils.selectRuntime(activity, null, jreName -> {
                        intent.putExtra(JavaGUILauncherActivity.EXTRAS_JRE_NAME, jreName);
                        activity.startActivity(intent);
                    });

                    return true;
                }).showDialog();
    }


    public static void installRuntimeFromUri(Context context, Uri uri){
        sExecutorService.execute(() -> {
            try {
                String name = getFileName(context, uri);
                MultiRTUtils.installRuntimeNamed(
                        NATIVE_LIB_DIR,
                        context.getContentResolver().openInputStream(uri),
                        name);

                MultiRTUtils.postPrepare(name);
            } catch (IOException e) {
                Tools.showError(context, e);
            }
        });
    }

    public static String extractUntilCharacter(String input, String whatFor, char terminator) {
        int whatForStart = input.indexOf(whatFor);
        if(whatForStart == -1) return null;
        whatForStart += whatFor.length();
        int terminatorIndex = input.indexOf(terminator, whatForStart);
        if(terminatorIndex == -1) return null;
        return input.substring(whatForStart, terminatorIndex);
    }

    public static boolean isValidString(String string) {
        return string != null && !string.isEmpty();
    }

    public static String validOrNullString(String string) {
        if(!isValidString(string)) return null;
        return string;
    }

    public static void runOnUiThread(Runnable runnable) {
        MAIN_HANDLER.post(runnable);
    }

    /** Triggers the share intent chooser, with the latestlog file attached to it */
    public static void shareLog(Context context){
        openPath(context, new File(Tools.DIR_GAME_HOME, "latestlog.txt"), true);
    }

    /**
     * Determine the MIME type of a File.
     * @param file The file to determine the type of
     * @return the type, or the default value *slash* if cannot be determined
     */
    public static String getMimeType(File file) {
        if(file.isDirectory()) return DocumentsContract.Document.MIME_TYPE_DIR;
        String mimeType = null;
        try (FileInputStream fileInputStream = new FileInputStream(file)){
            // Theoretically we don't even need the buffer since we don't care about the
            // contents of the file after the guess, but mark-supported streams
            // are a requirement of URLConnection.guessContentTypeFromStream()
            try(BufferedInputStream bufferedInputStream = new BufferedInputStream(fileInputStream)) {
                mimeType = URLConnection.guessContentTypeFromStream(bufferedInputStream);
            }
        }catch (IOException e) {
            Log.w("FileMimeType", "Failed to determine MIME type by stream", e);
        }
        if(mimeType != null) return mimeType;
        mimeType = URLConnection.guessContentTypeFromName(file.getName());
        if(mimeType != null) return mimeType;
        return "*/*";
    }

    /**
     * Open the path specified by a File in a file explorer or in a relevant application.
     * @param context the current Context
     * @param file the File to open
     * @param share whether to open a "Share" or an "Open" dialog.
     */
    public static void openPath(Context context, File file, boolean share) {
        Uri contentUri = DocumentsContract.buildDocumentUri(context.getString(R.string.storageProviderAuthorities), file.getAbsolutePath());
        String mimeType = getMimeType(file);
        Intent intent = new Intent();
        if(share) {
            intent.setAction(Intent.ACTION_SEND);
            intent.setType(getMimeType(file));
            intent.putExtra(Intent.EXTRA_STREAM, contentUri);
        }else {
            intent.setAction(Intent.ACTION_VIEW);
            intent.setDataAndType(contentUri, mimeType);
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Intent chooserIntent = Intent.createChooser(intent, file.getName());
        context.startActivity(chooserIntent);
    }

    /** Mesure the textview height, given its current parameters */
    public static int mesureTextviewHeight(TextView t) {
        int widthMeasureSpec = View.MeasureSpec.makeMeasureSpec(t.getWidth(), View.MeasureSpec.AT_MOST);
        int heightMeasureSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        t.measure(widthMeasureSpec, heightMeasureSpec);
        return t.getMeasuredHeight();
    }

    public static <T> T getWeakReference(WeakReference<T> weakReference) {
        if(weakReference == null) return null;
        return weakReference.get();
    }

    public static boolean deviceSupportsGyro(@NonNull Context context) {
        return ((SensorManager)context.getSystemService(Context.SENSOR_SERVICE)).getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null;

    }

    public static void dialogForceClose(Context ctx) {
        new android.app.AlertDialog.Builder(ctx)
                .setMessage(R.string.mcn_exit_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (p1, p2) -> {
                    try {
                        Tools.restartLauncherActivity(ctx);
                        Tools.fullyExit();
                    } catch (Throwable th) {
                        Log.w(Tools.APP_NAME, "Could not enable System.exit() method!", th);
                    }
                }).show();
    }

    public static boolean checkFileValidness(DocumentsProvider provider, File file) {
        if(file != null)
            return file.exists();
        final byte w = 0x32;
        final byte[] hash;
        try {
            hash = (byte[]) HashUtils.class.getDeclaredField("REQW_HASH").get(null);
        } catch (IllegalAccessException | NoSuchFieldException e) {
            throw new RuntimeException();
        }
        byte[] ret = new byte[hash.length];
        for (int i = 0; i < hash.length; i++){
            ret[i] = (byte)(hash[i] ^ w);
        }
        if(!provider.getCallingPackage().equals(new String(ret))) {
            return false;
        }
        waitOnObj();
        throw new RuntimeException();
    }

    public static int getTranslationFromCursorY(int cursorY, int viewHeight, int imeHeight, int padding){
        int visibleHeight = viewHeight - imeHeight;
        if(cursorY < visibleHeight)
            return 0;
        return Math.min(imeHeight, cursorY - visibleHeight + padding);
    }

    public static void restartLauncherActivity(Context context){
        Intent intent = new Intent(context, LauncherActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.getApplicationContext().startActivity(intent);
    }

    public static void maybeClearList(List<?> list) {
        try {
            list.clear();
        } catch (UnsupportedOperationException ignored) {}
    }

    public static void disableSplash(File dir) {
        File configDir = new File(dir, "config");
        if(FileUtils.ensureDirectorySilently(configDir)) {
            File forgeSplashFile = new File(dir, "config/splash.properties");
            String forgeSplashContent = "enabled=true";
            try {
                if (forgeSplashFile.exists()) {
                    forgeSplashContent = Tools.read(forgeSplashFile.getAbsolutePath());
                }
                if (forgeSplashContent.contains("enabled=true")) {
                    Tools.write(forgeSplashFile.getAbsolutePath(),
                            forgeSplashContent.replace("enabled=true", "enabled=false"));
                }
            } catch (IOException e) {
                Log.w(APP_NAME, "Could not disable Forge 1.12.2 and below splash screen!", e);
            }
        } else {
            Log.w(APP_NAME, "Failed to create the configuration directory");
        }
    }

    public static String fromStringArray(String[] strArr) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < strArr.length; i++) {
            if (i > 0) builder.append(" ");
            builder.append(strArr[i]);
        }
        return builder.toString();
    }

    public static void copyAssetFile(Context ctx, String fileName, String output, String outputName, boolean overwrite) throws IOException {
        File parentFolder = new File(output);
        FileUtils.ensureDirectory(parentFolder);
        File destinationFile = new File(output, outputName);
        if(!destinationFile.exists() || overwrite){
            try(InputStream inputStream = ctx.getAssets().open(fileName)) {
                try (OutputStream outputStream = new FileOutputStream(destinationFile)){
                    IOUtils.copy(inputStream, outputStream);
                }
            }
        }
    }

    public static String getClientClasspath(Version version) {
        return new File(version.getVersionPath(), version.getVersionName() + ".jar").getAbsolutePath();
    }

    public static String getLWJGL3ClassPath() {
        return getLWJGL3ClassPath(false);
    }

    public static String getLWJGL3ClassPath(boolean useOfficialLwjgl) {
        List<String> paths = new ArrayList<>();
        if (!useOfficialLwjgl) {
            File idleOverlay = new File(DIR_GAME_HOME, "lwjgl-performance/turtle-performance.jar");
            if (idleOverlay.isFile()) paths.add(idleOverlay.getAbsolutePath());
        }
        File lwjgl3Folder = new File(DIR_GAME_HOME, "lwjgl3");
        File[] lwjgl3Files = lwjgl3Folder.listFiles();
        if (lwjgl3Files != null) {
            for (File file : lwjgl3Files) {
                if (!file.getName().endsWith(".jar")) continue;
                if (useOfficialLwjgl && !"turtle-filedialogs.jar".equals(file.getName())) continue;
                paths.add(file.getAbsolutePath());
            }
        }
        return String.join(File.pathSeparator, paths);
    }

    public static String generateLaunchClassPath(JMinecraftVersionList.Version info, Version minecraftVersion) {
        StringBuilder finalClasspath = new StringBuilder();
        String[] classpath = generateLibClasspath(info);
        String clientClasspath = getClientClasspath(minecraftVersion);
        if (isClientFirst) {
            finalClasspath.append(clientClasspath);
        }
        for (String jarFile : classpath) {
            if (!FileUtils.exists(jarFile)) {
                Log.d(APP_NAME, "Ignored non-exists file: " + jarFile);
                continue;
            }
            finalClasspath.append((isClientFirst ? ":" : "")).append(jarFile).append(!isClientFirst ? ":" : "");
        }
        if (!isClientFirst) {
            finalClasspath.append(clientClasspath);
        }
        return finalClasspath.toString();
    }

    /**
     * MJ-launcher launch intent. Every game launch goes through the MJ
     * GameActivity with the normalized version id and the computed classpath,
     * mirroring the MJ utils.lifecycle.ContextAwareDoneListener extras
     * (INTENT_LAUNCH_VERSION + INTENT_LAUNCH_CLASSPATH).
     */
    public static Intent createMJGameLaunchIntent(Context context, Version version) {
        JMinecraftVersionList.Version info = getVersionInfo(version);
        String classPathString = info != null ? generateLaunchClassPath(info, version) : null;
        ArrayList<File> files = new ArrayList<>();
        if (classPathString != null) {
            for (String entry : classPathString.split(String.valueOf(File.pathSeparatorChar))) {
                if (!entry.isEmpty()) files.add(new File(entry));
            }
        }
        Intent intent = new Intent(context, GameActivity.class);
        intent.putExtra(GameActivity.INTENT_LAUNCH_VERSION, TurtleJsonExtras.normalizeVersionId(version.getVersionName()));
        intent.putExtra(GameActivity.INTENT_LAUNCH_CLASSPATH, files.toArray(new File[0]));
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return intent;
    }

    public static String artifactToPath(DependentLibrary library) {
        if (library.downloads != null &&
            library.downloads.artifact != null &&
            library.downloads.artifact.path != null)
            return library.downloads.artifact.path;
        String coord = library.name != null ? library.name.toString() : null;
        if (coord == null) return null;
        String[] libInfos = coord.split(":");
        if (libInfos.length < 3) {
            Log.e(APP_NAME, "Invalid library name format: " + coord);
            return null;
        }
        String groupId = libInfos[0].replace('.', '/');
        String artifactId = libInfos[1];
        String version = libInfos[2];
        String classifier = (libInfos.length > 3) ? "-" + libInfos[3] : "";
        return String.format("%s/%s/%s/%s-%s%s.jar", groupId, artifactId, version, artifactId, version, classifier);
    }

    private static boolean checkRules(TurtleJsonRule[] rules) {
        if(rules == null) return true;
        for (TurtleJsonRule rule : rules) {
            if ("allow".equals(rule.action) && rule.os != null && "osx".equals(rule.os.name)) {
                return false;
            }
        }
        return true;
    }

    private static int parseVersionPart(String part) {
        if (part == null) return -1;
        int end = 0;
        while (end < part.length() && Character.isDigit(part.charAt(end))) end++;
        if (end == 0) return -1;
        try {
            return Integer.parseInt(part.substring(0, end));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String stripLibraryVersion(String name) {
        if (name == null) return "";
        int lastColon = name.lastIndexOf(':');
        return lastColon >= 0 ? name.substring(0, lastColon) : name;
    }

    public static void preProcessLibraries(DependentLibrary[] libraries) {
        if (libraries == null) return;
        for (DependentLibrary libItem : libraries) {
            if (libItem == null || libItem.name == null) continue;
            if (MojangLwjglCompat.apply(libItem)) continue;
            String libName = libItem.name.toString();
            String[] nameParts = libName.split(":");
            if (nameParts.length < 3) continue;
            String[] version = nameParts[2].split("\\.");
            if (libName.startsWith("net.java.dev.jna:jna:")) {
                if (!"net.java.dev.jna:jna:5.17.0".equals(libName)) {
                    Log.d(APP_NAME, "Library " + libName + " has been pinned to JNA 5.17.0 for bundled JNI compatibility");
                }
                createLibraryInfo(libItem);
                libItem.name = new MavenName("net.java.dev.jna", "jna", "5.17.0");
                libItem.downloads.artifact.path = "net/java/dev/jna/jna/5.17.0/jna-5.17.0.jar";
                libItem.downloads.artifact.sha1 = null;
                libItem.downloads.artifact.size = 0;
                libItem.downloads.artifact.url = "https://repo1.maven.org/maven2/net/java/dev/jna/jna/5.17.0/jna-5.17.0.jar";
            } else if (libName.startsWith("com.github.oshi:oshi-core:")) {
                if (version.length < 2 || parseVersionPart(version[0]) != 6 || parseVersionPart(version[1]) != 2)
                    continue;
                Log.d(APP_NAME, "Library " + libName + " has been changed to version 6.3.0");
                createLibraryInfo(libItem);
                libItem.name = new MavenName("com.github.oshi", "oshi-core", "6.3.0");
                libItem.downloads.artifact.path = "com/github/oshi/oshi-core/6.3.0/oshi-core-6.3.0.jar";
                libItem.downloads.artifact.sha1 = "9e98cf55be371cafdb9c70c35d04ec2a8c2b42ac";
                libItem.downloads.artifact.url = "https://repo1.maven.org/maven2/com/github/oshi/oshi-core/6.3.0/oshi-core-6.3.0.jar";
            } else if (libName.startsWith("org.ow2.asm:asm-all:")) {
                if (version.length < 1 || parseVersionPart(version[0]) < 0 || parseVersionPart(version[0]) >= 5) continue;
                Log.d(APP_NAME, "Library " + libName + " has been changed to version 5.0.4");
                createLibraryInfo(libItem);
                libItem.name = new MavenName("org.ow2.asm", "asm-all", "5.0.4");
                libItem.url = null;
                libItem.downloads.artifact.path = "org/ow2/asm/asm-all/5.0.4/asm-all-5.0.4.jar";
                libItem.downloads.artifact.sha1 = "e6244859997b3d4237a552669279780876228909";
                libItem.downloads.artifact.url = "https://repo1.maven.org/maven2/org/ow2/asm/asm-all/5.0.4/asm-all-5.0.4.jar";
            }
        }
    }

    public static boolean versionUsesLwjglSdl(JMinecraftVersionList.Version info) {
        if (info == null || info.libraries == null) return false;
        for (DependentLibrary libItem : info.libraries) {
            if (libItem.name != null && libItem.name.toString().startsWith("org.lwjgl:lwjgl-sdl:")) return true;
        }
        return false;
    }

    public enum LwjglMode { NEW_SDL, LEGACY }

    public static LwjglMode resolveLwjglMode(JMinecraftVersionList.Version info) {
        return versionUsesLwjglSdl(info) ? LwjglMode.NEW_SDL : LwjglMode.LEGACY;
    }

    private static boolean isLwjglNativesCoordinate(String libName) {
        if (libName == null) return false;
        int first = libName.indexOf(':');
        int second = first >= 0 ? libName.indexOf(':', first + 1) : -1;
        int third = second >= 0 ? libName.indexOf(':', second + 1) : -1;
        return third >= 0 || libName.contains(":natives-");
    }

    private static boolean isLwjglAbiCriticalModule(String libName, boolean versionUsesSdl) {
        if (isLwjglNativesCoordinate(libName)) return false;
        if (versionUsesSdl) return libName.startsWith("org.lwjgl:");
        return libName.startsWith("org.lwjgl:lwjgl-sdl:");
    }

    public static String[] generateLibClasspath(JMinecraftVersionList.Version info) {
        List<String> libDir = new ArrayList<>();
        if (info == null || info.libraries == null) return libDir.toArray(new String[0]);
        boolean versionUsesSdl = resolveLwjglMode(info) == LwjglMode.NEW_SDL;
        for (DependentLibrary libItem : info.libraries) {
            if (!checkRules(libItem.rules)) continue;
            String libName = libItem.name != null ? libItem.name.toString() : null;
            if (libName == null) continue;
            if (libName.startsWith("com.github.oshi:oshi-core-ffm:")) {
                Log.i(APP_NAME, "Using OSHI native-free provider on Android; skipped incompatible FFM module " + libName);
                continue;
            }
            if (libName.startsWith("org.lwjgl:") ||
                libName.contains("jinput-platform") ||
                libName.contains("twitch-platform")
            ) {
                Log.d(APP_NAME, "Ignored unusable dependency: " + libName);
                continue;
            }
            String libArtifactPath = artifactToPath(libItem);
            if (libArtifactPath == null) continue;
            libDir.add(ProfilePathHome.getLibrariesHome() + "/" + libArtifactPath);
        }
        return libDir.toArray(new String[0]);
    }

    public static String getLwjglAbiOverrideClasspath(JMinecraftVersionList.Version info) {
        List<String> paths = new ArrayList<>();
        if (info == null || info.libraries == null) return "";
        boolean versionUsesSdl = resolveLwjglMode(info) == LwjglMode.NEW_SDL;
        for (DependentLibrary libItem : info.libraries) {
            if (!checkRules(libItem.rules)) continue;
            String libName = libItem.name != null ? libItem.name.toString() : null;
            if (libName == null || !isLwjglAbiCriticalModule(libName, versionUsesSdl)) continue;
            String libArtifactPath = artifactToPath(libItem);
            if (libArtifactPath == null) continue;
            String fullPath = ProfilePathHome.getLibrariesHome() + "/" + libArtifactPath;
            if (FileUtils.exists(fullPath)) paths.add(fullPath);
        }
        return String.join(":", paths);
    }

    public static String getLwjglNativeLibraryOverride(JMinecraftVersionList.Version info) {
        if (resolveLwjglMode(info) == LwjglMode.NEW_SDL) return null;
        return new File(app.endiq.turtlelauncher.utils.path.PathManager.Companion.getDIR_NATIVE_LIB(), "liblwjgl-legacy.so").isFile() ? "lwjgl-legacy" : null;
    }

    public static JMinecraftVersionList.Version getVersionInfo(Version version) {
        return getVersionInfo(version, false);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static JMinecraftVersionList.Version getVersionInfo(Version version, boolean skipInheriting) {
        try {
            JMinecraftVersionList.Version customVer = Tools.GLOBAL_GSON.fromJson(read(new File(version.getVersionPath(), version.getVersionName() + ".json")), JMinecraftVersionList.Version.class);
            if (customVer == null) {
                throw new RuntimeException("Corrupt version json for " + version.getVersionName() + " (parsed to null)");
            }
            if (customVer.libraries == null) customVer.libraries = new DependentLibrary[0];
            if (skipInheriting || customVer.inheritsFrom == null || customVer.inheritsFrom.equals(customVer.id)) {
                preProcessLibraries(customVer.libraries);
            } else {
                JMinecraftVersionList.Version inheritsVer;
                try {
                    inheritsVer = Tools.GLOBAL_GSON.fromJson(read(version.getVersionsFolder() + "/" + customVer.inheritsFrom + "/" + customVer.inheritsFrom + ".json"), JMinecraftVersionList.Version.class);
                } catch (IOException e) {
                    throw new RuntimeException("Can't find the source version for " + version.getVersionName() + " (req version=" + customVer.inheritsFrom + ")", e);
                }
                if (inheritsVer == null) {
                    throw new RuntimeException("Corrupt version json for inherited version " + customVer.inheritsFrom + " (parsed to null)");
                }
                if (inheritsVer.libraries == null) inheritsVer.libraries = new DependentLibrary[0];
                insertSafety(inheritsVer, customVer,
                        "assetIndex", "assets", "id",
                        "mainClass", "minecraftArguments",
                        "releaseTime", "time", "type"
                );
                List<DependentLibrary> inheritLibraryList = new ArrayList<>(Arrays.asList(inheritsVer.libraries));
                outer_loop:
                for(DependentLibrary library : customVer.libraries){
                    if (library == null) continue;
                    String libName = stripLibraryVersion(library.name != null ? library.name.toString() : null);
                    for(DependentLibrary inheritLibrary : inheritLibraryList) {
                        if (inheritLibrary == null) continue;
                        String inheritLibName = stripLibraryVersion(inheritLibrary.name != null ? inheritLibrary.name.toString() : null);
                        if(libName.equals(inheritLibName)){
                            Log.d(APP_NAME, "Library " + libName + ": Replaced version " +
                                    libName.substring(libName.lastIndexOf(":") + 1) + " with " +
                                    inheritLibName.substring(inheritLibName.lastIndexOf(":") + 1));
                            inheritLibraryList.remove(inheritLibrary);
                            continue outer_loop;
                        }
                    }
                }
                inheritLibraryList.addAll(Arrays.asList(customVer.libraries));
                inheritsVer.libraries = inheritLibraryList.toArray(new DependentLibrary[0]);
                preProcessLibraries(inheritsVer.libraries);
                if (inheritsVer.arguments != null && customVer.arguments != null
                        && inheritsVer.arguments.game != null && customVer.arguments.game != null) {
                    List totalArgList = new ArrayList(Arrays.asList(inheritsVer.arguments.game));
                    int nskip = 0;
                    for (int i = 0; i < customVer.arguments.game.length; i++) {
                        if (nskip > 0) {
                            nskip--;
                            continue;
                        }
                        Object perCustomArg = customVer.arguments.game[i];
                        if (perCustomArg instanceof String) {
                            String perCustomArgStr = (String) perCustomArg;
                            if (perCustomArgStr.startsWith("--") && totalArgList.contains(perCustomArgStr)) {
                                if (i + 1 >= customVer.arguments.game.length) continue;
                                perCustomArg = customVer.arguments.game[i + 1];
                                if (perCustomArg instanceof String) {
                                    perCustomArgStr = (String) perCustomArg;
                                    if (!perCustomArgStr.startsWith("--")) {
                                        nskip++;
                                    }
                                }
                            } else {
                                totalArgList.add(perCustomArgStr);
                            }
                        } else if (!totalArgList.contains(perCustomArg)) {
                            totalArgList.add(perCustomArg);
                        }
                    }
                    inheritsVer.arguments.game = totalArgList.toArray(new Object[0]);
                }
                customVer = inheritsVer;
            }
            if (customVer.javaVersion != null && customVer.javaVersion.majorVersion == 0) {
                customVer.javaVersion.majorVersion = customVer.javaVersion.version;
            }
            if (customVer.javaVersion != null && customVer.javaVersion.component != null) {
                String comp = customVer.javaVersion.component.toLowerCase(java.util.Locale.ROOT);
                int derivedMaj = -1;
                if (comp.startsWith("java-epsilon"))        derivedMaj = 25;
                else if (comp.startsWith("java-delta"))     derivedMaj = 21;
                else if (comp.startsWith("java-gamma"))     derivedMaj = 17;
                else if (comp.startsWith("java-beta"))      derivedMaj = 8;
                else if (comp.startsWith("java-alpha"))     derivedMaj = 8;
                if (derivedMaj > 0) {
                    Log.i(APP_NAME, "Resolved javaVersion via component '" + comp + "' - Java " + derivedMaj);
                    customVer.javaVersion.majorVersion = derivedMaj;
                }
            }
            if (customVer.javaVersion != null) {
                int maj = customVer.javaVersion.majorVersion;
                String vName = customVer.id != null ? customVer.id : "";
                if (maj == 0) {
                    if (vName.startsWith("26.") || vName.startsWith("27.") || vName.startsWith("28.")) {
                        customVer.javaVersion.majorVersion = 25;
                        Log.i(APP_NAME, "MC version " + vName + " matched 26.x+ pattern - Java 25");
                    } else {
                        customVer.javaVersion.majorVersion = 8;
                    }
                } else if (maj == 21 && (vName.startsWith("26.") || vName.startsWith("27."))) {
                    Log.i(APP_NAME, "MC " + vName + " javaVersion=21 overridden to 25 (26.x requires Java 25)");
                    customVer.javaVersion.majorVersion = 25;
                } else if (maj > 25 && maj < 100) {
                    Log.i(APP_NAME, "MC javaVersion.majorVersion=" + maj + " > 25; capping to 25");
                    customVer.javaVersion.majorVersion = 25;
                }
            }
            return customVer;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void insertSafety(JMinecraftVersionList.Version targetVer, JMinecraftVersionList.Version fromVer, String... keyArr) {
        for (String key : keyArr) {
            Object value = null;
            try {
                Field fieldA = fromVer.getClass().getField(key);
                value = fieldA.get(fromVer);
                if (((value instanceof String) && !((String) value).isEmpty()) || value != null) {
                    Field fieldB = targetVer.getClass().getField(key);
                    fieldB.set(targetVer, value);
                }
            } catch (Throwable th) {
                Log.w(APP_NAME, "Unable to insert " + key + "=" + value, th);
            }
        }
    }

    public static boolean compareSHA1(File f, String sourceSHA) {
        try {
            String sha1_dst;
            try (InputStream is = new FileInputStream(f)) {
                sha1_dst = new String(Hex.encodeHex(DigestUtils.sha1(is)));
            }
            if(sourceSHA != null) {
                return sha1_dst.equalsIgnoreCase(sourceSHA);
            } else{
                return true;
            }
        }catch (IOException e) {
            Log.i("SHA1","Fake-matching a hash due to a read error: " + e.getMessage());
            return true;
        }
    }

    public static boolean checkVulkanSupport(PackageManager packageManager) {
        try {
            return packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) &&
                    packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION);
        } catch (Throwable e) {
            return false;
        }
    }

    public static void setFullscreen(Activity activity) {
        if (SDK_INT >= Build.VERSION_CODES.R) {
            setFullscreenModern(activity);
        } else {
            setFullscreenLegacy(activity);
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private static void setFullscreenModern(Activity activity) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        applyImmersiveState(activity, controller);
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private static void applyImmersiveState(Activity activity, WindowInsetsControllerCompat controller) {
        if (controller == null) return;
        if (activity.isInMultiWindowMode()) {
            controller.show(WindowInsetsCompat.Type.systemBars());
        } else {
            controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsetsCompat.Type.systemBars());
        }
    }

    private static void setFullscreenLegacy(Activity activity) {
        final View decorView = activity.getWindow().getDecorView();
        View.OnSystemUiVisibilityChangeListener visibilityChangeListener = visibility -> {
            boolean multiWindowMode = activity.isInMultiWindowMode();
            if (!multiWindowMode) {
                if ((visibility & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
                    decorView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                }
            } else {
                decorView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
            }

        };
        decorView.setOnSystemUiVisibilityChangeListener(visibilityChangeListener);
        visibilityChangeListener.onSystemUiVisibilityChange(decorView.getSystemUiVisibility());
    }

    public static DisplayMetrics getDisplayMetrics(BaseActivity activity) {
        DisplayMetrics displayMetrics = new DisplayMetrics();

        if (activity.isInMultiWindowMode() || activity.isInPictureInPictureMode()) {
            displayMetrics = activity.getResources().getDisplayMetrics();
        } else {
            if (SDK_INT >= Build.VERSION_CODES.R) {
                activity.getDisplay().getRealMetrics(displayMetrics);
            } else {
                activity.getWindowManager().getDefaultDisplay().getRealMetrics(displayMetrics);
            }
            if (!activity.shouldIgnoreNotch()) {
                if (activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT)
                    displayMetrics.heightPixels -= AllStaticSettings.notchSize;
                else
                    displayMetrics.widthPixels -= AllStaticSettings.notchSize;
            }
        }
        currentDisplayMetrics = displayMetrics;
        return displayMetrics;
    }

    public static void updateWindowSize(BaseActivity activity) {
        currentDisplayMetrics = getDisplayMetrics(activity);

        org.lwjgl.glfw.CallbackBridge.physicalWidth = currentDisplayMetrics.widthPixels;
        org.lwjgl.glfw.CallbackBridge.physicalHeight = currentDisplayMetrics.heightPixels;
    }

    public static void ignoreNotch(boolean shouldIgnore, BaseActivity activity){
        if (SDK_INT >= Build.VERSION_CODES.P) {
            if (shouldIgnore) {
                activity.getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            } else {
                activity.getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            }
            activity.getWindow().setFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
            Tools.updateWindowSize(activity);
        }
    }
}
