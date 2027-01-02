package app.endiq.turtlelauncher.utils;

import android.content.*;
import android.system.*;
import android.util.*;

import androidx.appcompat.app.AppCompatActivity;

import java.io.*;
import java.util.*;

import app.endiq.turtlelauncher.Logger;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.multirt.Runtime;
import app.endiq.turtlelauncher.prefs.LauncherPreferences;
import app.endiq.turtlelauncher.utils.plugins.LibraryPlugin;
import app.endiq.turtlelauncher.utils.jre.JavaRunner;
import app.endiq.turtlelauncher.prefs.*;

public class JREUtils {
    public static void redirectAndPrintJRELog() {
        Log.v("jrelog","Log starts here");
        new Thread(new Runnable(){
            int failTime = 0;
            ProcessBuilder logcatPb;
            @Override
            public void run() {
                try {
                    if (logcatPb == null) {
                        // No filtering by tag anymore as that relied on incorrect log levels set in log.h
                        logcatPb = new ProcessBuilder().command("logcat", /* "-G", "1mb", */ "-v", "brief", "-s", "jrelog", "LIBGL", "NativeInput").redirectErrorStream(true);
                    }

                    Log.i("jrelog-logcat","Clearing logcat");
                    new ProcessBuilder().command("logcat", "-c").redirectErrorStream(true).start();
                    Log.i("jrelog-logcat","Starting logcat");
                    java.lang.Process p = logcatPb.start();

                    byte[] buf = new byte[1024];
                    int len;
                    while ((len = p.getInputStream().read(buf)) != -1) {
                        String currStr = new String(buf, 0, len);
                        Logger.appendToLog(currStr);
                    }

                    if (p.waitFor() != 0) {
                        Log.e("jrelog-logcat", "Logcat exited with code " + p.exitValue());
                        failTime++;
                        Log.i("jrelog-logcat", (failTime <= 10 ? "Restarting logcat" : "Too many restart fails") + " (attempt " + failTime + "/10");
                        if (failTime <= 10) {
                            run();
                        } else {
                            Logger.appendToLog("ERROR: Unable to get more log.");
                        }
                    }
                } catch (Throwable e) {
                    Log.e("jrelog-logcat", "Exception on logging thread", e);
                    Logger.appendToLog("Exception on logging thread:\n" + Log.getStackTraceString(e));
                }
            }
        }).start();
        Log.i("jrelog-logcat","Logcat thread started");

    }

    private static void overrideEnvVars(Map<String, String> envMap) throws IOException {
        File customEnvFile = new File(Tools.DIR_GAME_HOME, "custom_env.txt");
        if(!customEnvFile.exists() || !customEnvFile.isFile()) return;
        BufferedReader reader = new BufferedReader(new FileReader(customEnvFile));
        String line;
        while ((line = reader.readLine()) != null) {
            // Not use split() as only split first one
            int index = line.indexOf("=");
            envMap.put(line.substring(0, index), line.substring(index + 1));
        }
        reader.close();
    }

    public static void setupFfmpegEnv(Context ctx, Map<String, String> envMap) {
        LibraryPlugin ffmpeg = LibraryPlugin.discoverPlugin(ctx, LibraryPlugin.ID_FFMPEG_PLUGIN);
        if(ffmpeg == null) return;
        envMap.put("POJAV_FFMPEG_PATH", ffmpeg.resolveAbsolutePath("libffmpeg.so"));
    }
    public static void setGameEnvironment(Context context, Map<String, String> versionSpecificEnv) throws Throwable {
        Map<String, String> envMap = new ArrayMap<>();
        if(versionSpecificEnv != null) envMap.putAll(versionSpecificEnv);
		// This is currently required for YSM mod to function
		File modRuntimeDir = new File(Tools.DIR_CACHE, "app_runtime_mod");
		envMap.put("MOD_ANDROID_RUNTIME", modRuntimeDir.getAbsolutePath());

        setupFfmpegEnv(context, envMap);

        if(LauncherPreferences.PREF_BIG_CORE_AFFINITY) envMap.put("POJAV_BIG_CORE_AFFINITY", "1");
        if(LauncherPreferences.PREF_ALSOFT_FORCE_OPENSL) envMap.put("ALSOFT_DRIVERS", "opensl");

        overrideEnvVars(envMap);

        for (Map.Entry<String, String> env : envMap.entrySet()) {
            Logger.appendToLog("Added custom env: " + env.getKey() + "=" + env.getValue());
            try {
                Os.setenv(env.getKey(), env.getValue(), true);
            }catch (NullPointerException exception){
                Log.e("JREUtils", exception.toString());
            }
        }
    }

    /**
     * Parse and separate java arguments in a user friendly fashion
     * It supports multi line and absence of spaces between arguments
     * The function also supports auto-removal of improper arguments, although it may miss some.
     *
     * @param args The un-parsed argument list.
     * @return Parsed args as an ArrayList
     */
    public static ArrayList<String> parseJavaArguments(String args){
        ArrayList<String> parsedArguments = new ArrayList<>(0);
        args = args.trim().replace(" ", "");
        //For each prefixes, we separate args.
        String[] separators = new String[]{"-XX:-","-XX:+", "-XX:","--", "-D", "-X", "-javaagent:", "-verbose"};
        for(String prefix : separators){
            while (true){
                int start = args.indexOf(prefix);
                if(start == -1) break;
                //Get the end of the current argument by checking the nearest separator
                int end = -1;
                for(String separator: separators){
                    int tempEnd = args.indexOf(separator, start + prefix.length());
                    if(tempEnd == -1) continue;
                    if(end == -1){
                        end = tempEnd;
                        continue;
                    }
                    end = Math.min(end, tempEnd);
                }
                //Fallback
                if(end == -1) end = args.length();

                //Extract it
                String parsedSubString = args.substring(start, end);
                args = args.replace(parsedSubString, "");

                //Check if two args aren't bundled together by mistake
                if(parsedSubString.indexOf('=') == parsedSubString.lastIndexOf('=')) {
                    int arraySize = parsedArguments.size();
                    if(arraySize > 0){
                        String lastString = parsedArguments.get(arraySize - 1);
                        // Looking for list elements
                        if(lastString.charAt(lastString.length() - 1) == ',' ||
                                parsedSubString.contains(",")){
                            parsedArguments.set(arraySize - 1, lastString + parsedSubString);
                            continue;
                        }
                    }
                    parsedArguments.add(parsedSubString);
                }
                // --a-b= handling (with multiple signs so we don't accidentally remove mandatory args)
                else if(parsedSubString.startsWith("--") && parsedSubString.indexOf('=') != -1) {
                    parsedArguments.add(parsedSubString);
                }
                else Log.w("JAVA ARGS PARSER", "Removed improper arguments: " + parsedSubString);
            }
        }
        return parsedArguments;
    }

    public static int getDetectedVersion() {
        return GpuUtils.getGlInfo().glesMajorVersion;
    }
    public static native int chdir(String path);

    public static native void setLdLibraryPath(String ldLibraryPath);
    // See the redirect hook on the JNI side
    public static native void setLibraryOverrides(String basePath, String overridelibs);

    /**
     * Source launch entry used by LaunchGame: run the guest JVM with the flat
     * argument list built by LaunchArgs. The dest runtime loader
     * (JavaRunner.startJvm) takes VM args / classpath / main class / app args
     * separately, so the flat list is split at its "-cp" entry: everything
     * before it is a VM arg, and the first non-dash token after the classpath
     * value is the main class (LaunchArgs puts only -D VM args in between).
     */
    public static void launchWithUtils(
            final AppCompatActivity activity,
            final Runtime runtime,
            app.endiq.turtlelauncher.feature.version.Version gameVersion,
            final List<String> JVMArgs,
            final String userArgsString
    ) throws Throwable {
        setGameEnvironment(activity, null);
        if (gameVersion != null) {
            chdir(gameVersion.getGameDir().getAbsolutePath());
        }
        List<String> vmArgs = new ArrayList<>(parseJavaArguments(userArgsString == null ? "" : userArgsString));
        List<String> classpathEntries = new ArrayList<>();
        List<String> applicationArgs = new ArrayList<>();
        String mainClass = null;
        List<String> flat = new ArrayList<>(JVMArgs);
        int cpIndex = flat.indexOf("-cp");
        if (cpIndex >= 0 && cpIndex + 1 < flat.size()) {
            vmArgs.addAll(flat.subList(0, cpIndex));
            String cpValue = flat.get(cpIndex + 1);
            if (cpValue != null && !cpValue.isEmpty()) {
                for (String entry : cpValue.split(String.valueOf(File.pathSeparatorChar))) classpathEntries.add(entry);
            }
            int idx = cpIndex + 2;
            while (idx < flat.size()) {
                String token = flat.get(idx);
                idx++;
                if (!token.startsWith("-")) {
                    mainClass = token;
                    break;
                }
                vmArgs.add(token);
            }
            while (idx < flat.size()) applicationArgs.add(flat.get(idx++));
        } else {
            vmArgs.addAll(flat);
        }
        JavaRunner.nativeSetupExit(activity);
        JavaRunner.startJvm(runtime, vmArgs, classpathEntries, mainClass, applicationArgs);
    }

    private static android.view.Surface sBridgeSurface;

    // Parity stubs for the source (net.endiq) JREUtils bridge-window natives.
    // The dest JNI libraries (turtlert/turtleawt) do not export these symbols;
    // holding the surface is enough for the copied call sites.
    public static void setupBridgeWindow(android.view.Surface surface) {
        sBridgeSurface = surface;
    }

    public static void releaseBridgeWindow() {
        sBridgeSurface = null;
    }

    public static int[] renderAWTScreenFrame() {
        return null;
    }

    static {
        System.loadLibrary("turtlert");
        System.loadLibrary("turtleawt");
    }
}