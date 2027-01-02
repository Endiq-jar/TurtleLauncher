package app.endiq.turtlelauncher;

import static android.content.res.Configuration.ORIENTATION_PORTRAIT;
import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.system.Os;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentContainerView;
import androidx.fragment.app.FragmentManager;

import com.kdt.mcgui.ProgressLayout;

import app.endiq.turtlelauncher.authenticator.accounts.Accounts;
import app.endiq.turtlelauncher.extra.ExtraConstants;
import app.endiq.turtlelauncher.extra.ExtraCore;
import app.endiq.turtlelauncher.extra.ExtraListener;
import app.endiq.turtlelauncher.fragments.MainMenuFragment;
import app.endiq.turtlelauncher.fragments.MicrosoftLoginFragment;
import app.endiq.turtlelauncher.fragments.SelectAuthFragment;
import app.endiq.turtlelauncher.instances.Instance;
import app.endiq.turtlelauncher.instances.InstanceInstaller;
import app.endiq.turtlelauncher.instances.Instances;
import app.endiq.turtlelauncher.utils.lifecycle.ContextAwareDoneListener;
import app.endiq.turtlelauncher.utils.lifecycle.ContextExecutor;
import app.endiq.turtlelauncher.modding.modpacks.imagecache.IconCacheJanitor;
import app.endiq.turtlelauncher.prefs.LauncherPreferences;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceFragment;
import app.endiq.turtlelauncher.progresskeeper.ProgressKeeper;
import app.endiq.turtlelauncher.progresskeeper.TaskCountListener;
import app.endiq.turtlelauncher.services.ProgressServiceKeeper;
import app.endiq.turtlelauncher.tasks.turtlejson.TurtleJsonExtras;
import app.endiq.turtlelauncher.tasks.AsyncVersionList;
import app.endiq.turtlelauncher.tasks.turtlejson.TurtleJsonDownloader;
import app.endiq.turtlelauncher.utils.NotificationUtils;
import android.widget.TextView;
import app.endiq.turtlelauncher.InfoDistributor;
import app.endiq.turtlelauncher.contracts.OpenDocumentWithExtension;
import app.endiq.turtlelauncher.setting.AllSettings;
import app.endiq.turtlelauncher.ui.activity.ErrorActivity;
import app.endiq.turtlelauncher.ui.fragment.AboutFragment;
import app.endiq.turtlelauncher.ui.fragment.ControlButtonFragment;
import app.endiq.turtlelauncher.ui.fragment.DownloadFragment;
import app.endiq.turtlelauncher.ui.fragment.FilesFragment;
import app.endiq.turtlelauncher.ui.fragment.ShareLogsFragment;
import app.endiq.turtlelauncher.ui.fragment.friends.FriendsFragment;
import app.endiq.turtlelauncher.ui.fragment.settings.SettingsFragment;
import app.endiq.turtlelauncher.utils.ZHTools;
import app.endiq.turtlelauncher.utils.path.PathManager;
import app.endiq.turtlelauncher.utils.stringutils.ShiftDirection;
import app.endiq.turtlelauncher.utils.stringutils.StringUtils;

public class LauncherActivity extends BaseActivity {
    /** Extras used by ShareReceiverActivity to open the Assistant with shared content. */
    public static final String EXTRA_OPEN_ASSISTANT = "open_assistant";
    public static final String EXTRA_SHARED_LOG_PATH = "shared_log_path";
    public static final String EXTRA_SHARED_AUDIO_PATH = "shared_audio_path";

    private ActivityResultLauncher<String> mRequestNotificationPermissionLauncher;
    private java.lang.ref.WeakReference<Runnable> mRequestNotificationPermissionRunnable;

    public static final String SETTING_FRAGMENT_TAG = "SETTINGS_FRAGMENT";

    private FragmentContainerView mFragmentView;
    private ImageButton mSettingsButton;
    private ProgressLayout mProgressLayout;
    private ProgressServiceKeeper mProgressServiceKeeper;
    private NotificationManager mNotificationManager;
    private static ActivityResultLauncher<String> mRequestPermissionLauncher;

    /** Jar picker launched by the old home screen's Install JAR action (Tools.installMod). */
    public final ActivityResultLauncher<Object> modInstallerLauncher = registerForActivityResult(
            new OpenDocumentWithExtension(null),
            uris -> {
                if (uris == null || uris.isEmpty()) return;
                Tools.launchModInstaller(this, uris.get(0));
            });

    /* Allows to switch from one button "type" to another */
    private final FragmentManager.FragmentLifecycleCallbacks mFragmentCallbackListener = new FragmentManager.FragmentLifecycleCallbacks() {
        @Override
        public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
            mSettingsButton.setImageDrawable(ContextCompat.getDrawable(getBaseContext(), f instanceof MainMenuFragment
                    ? R.drawable.ic_px_sliders : R.drawable.ic_px_home));
        }
    };

    /* Listener for the back button in settings */
    private final ExtraListener<String> mBackPreferenceListener = (key, value) -> {
        if(value.equals("true")) onBackPressed();
        return false;
    };

    /* Listener for the auth method selection screen */
    private final ExtraListener<Boolean> mSelectAuthMethod = (key, value) -> {
        // The "false" value is used to stop auth method selection
        FragmentManager manager = getSupportFragmentManager();
        if(!value || manager.isStateSaved()) return false;
        Fragment fragment = manager.findFragmentById(mFragmentView.getId());
        // Allow starting the add account only from the main menu, should it be moved to fragment itself ?
        if(!(fragment instanceof MainMenuFragment)) return false;

        Tools.swapFragment(this, SelectAuthFragment.class, SelectAuthFragment.TAG, null);
        return false;
    };

    /* Listener for the settings fragment */
    private final View.OnClickListener mSettingButtonListener = v -> {
        FragmentManager manager = getSupportFragmentManager();
        if(manager.isStateSaved()) return;
        Fragment fragment = manager.findFragmentById(mFragmentView.getId());
        if(fragment instanceof MainMenuFragment){
            Tools.swapFragment(this, SettingsFragment.class,
                    SettingsFragment.TAG, null);
        } else{
            // The setting button doubles as a home button now
            Tools.backToMainMenu(this);
        }
    };

    private final ExtraListener<Boolean> mLaunchGameListener = (key, value) -> {
        if(!ProgressLayout.ensureNoOngoingTasks(this)) return false;

        Instance selectedInstance = Instances.loadSelectedInstance();

        if(selectedInstance == null) {
            Toast.makeText(this, R.string.no_instance, Toast.LENGTH_LONG).show();
            return false;
        }

        if(selectedInstance.installer != null) {
            selectedInstance.installer.start();
            return false;
        }

        if (!Tools.isValidString(selectedInstance.versionId)){
            Toast.makeText(this, R.string.error_no_version, Toast.LENGTH_LONG).show();
            return false;
        }

        if(Accounts.getCurrent() == null){
            Toast.makeText(this, R.string.no_saved_accounts, Toast.LENGTH_LONG).show();
            ExtraCore.setValue(ExtraConstants.SELECT_AUTH_METHOD, true);
            return false;
        }
        String normalizedVersionId = TurtleJsonExtras.normalizeVersionId(selectedInstance.versionId);
        JVersionList.Version mcVersion = TurtleJsonExtras.getListedVersion(normalizedVersionId);
        new TurtleJsonDownloader().start(
                this.getAssets(),
                mcVersion,
                normalizedVersionId,
                new ContextAwareDoneListener(this, normalizedVersionId)
        );
        return false;
    };

    private final TaskCountListener mDoubleLaunchPreventionListener = taskCount -> {
        // Hide the notification that starts the game if there are tasks executing.
        // Prevents the user from trying to launch the game with tasks ongoing.
        if(taskCount > 0) {
            Tools.runOnUiThread(() ->
                    mNotificationManager.cancel(NotificationUtils.NOTIFICATION_ID_GAME_START)
            );
        }
        return false;
    };
    @Override
    protected boolean shouldIgnoreNotch() {
        return getResources().getConfiguration().orientation == ORIENTATION_PORTRAIT;
    }

    @Override
    public boolean setFullscreen() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        mRequestNotificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isAllowed -> {
                    if (isAllowed) {
                        Runnable runnable = Tools.getWeakReference(mRequestNotificationPermissionRunnable);
                        if (runnable != null) runnable.run();
                    }
                }
        );
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_launcher);
        TurtleJsonDownloader.prepareSubstitutionMap(getAssets());

        try {
            Os.setenv("TMPDIR", Tools.DIR_CACHE.getAbsolutePath(), true);
         }
        catch (Exception e) {
            throw new RuntimeException(e);
        }

        IconCacheJanitor.runJanitor();

        getWindow().setBackgroundDrawable(null);
        bindViews();

        // Migrated source theme system: palette + theme/custom wallpaper behind
        // every destination (fragment roots stay transparent).
        app.endiq.turtlelauncher.context.LauncherThemeManager.applyToView(getWindow().getDecorView());
        app.endiq.turtlelauncher.ui.fragment.AppearanceSettingsFragment.applyCustomBackground(this);
        mRequestPermissionLauncher = this.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isAllowed -> {
                    if(!isAllowed) Tools.runOnUiThread(() -> Toast.makeText(this, R.string.notification_permission_toast, Toast.LENGTH_LONG).show());
                }
        );
        checkNotificationPermission();
        if(LauncherPreferences.PREF_MIGRATION_NOTICE)
            TurtleApplication.sExecutorService.submit(this::checkPreviousInstalls);

        mNotificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        ProgressKeeper.addTaskCountListener(mDoubleLaunchPreventionListener);
        ProgressKeeper.addTaskCountListener((mProgressServiceKeeper = new ProgressServiceKeeper(this)));

        mSettingsButton.setOnClickListener(mSettingButtonListener);
        setupShellChrome();

        if (getSupportFragmentManager().findFragmentById(R.id.container_fragment) == null) {
            getSupportFragmentManager().beginTransaction()
                    .setReorderingAllowed(true)
                    .add(R.id.container_fragment, MainMenuFragment.class, null, MainMenuFragment.TAG)
                    .commit();
        }
        ProgressKeeper.addTaskCountListener(mProgressLayout);
        ExtraCore.addExtraListener(ExtraConstants.BACK_PREFERENCE, mBackPreferenceListener);
        ExtraCore.addExtraListener(ExtraConstants.SELECT_AUTH_METHOD, mSelectAuthMethod);

        ExtraCore.addExtraListener(ExtraConstants.LAUNCH_GAME, mLaunchGameListener);

        new AsyncVersionList().getVersionList(versions -> ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, versions));

        mProgressLayout.observe(ProgressLayout.DOWNLOAD_GAME);
        mProgressLayout.observe(ProgressLayout.UNPACK_RUNTIME);
        mProgressLayout.observe(ProgressLayout.INSTALL_MODPACK);
        mProgressLayout.observe(ProgressLayout.AUTHENTICATE);
        mProgressLayout.observe(ProgressLayout.DOWNLOAD_VERSION_LIST);
        mProgressLayout.observe(ProgressLayout.INSTANCE_INSTALL);
        mProgressLayout.observe(ProgressLayout.DATA_MIGRATION);
    }

    @Override
    protected void onResume() {
        super.onResume();
        app.endiq.turtlelauncher.utils.anim.TurtleTransitions.onResume();
        ContextExecutor.setActivity(this);
        InstanceInstaller.postInstallCheck(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ContextExecutor.clearActivity();
    }

    @Override
    protected void onStart() {
        super.onStart();
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(mFragmentCallbackListener, true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mProgressLayout.cleanUpObservers();
        ProgressKeeper.removeTaskCountListener(mProgressLayout);
        ProgressKeeper.removeTaskCountListener(mProgressServiceKeeper);
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.BACK_PREFERENCE, mBackPreferenceListener);
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.SELECT_AUTH_METHOD, mSelectAuthMethod);
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.LAUNCH_GAME, mLaunchGameListener);

        getSupportFragmentManager().unregisterFragmentLifecycleCallbacks(mFragmentCallbackListener);
    }

    /** Custom implementation to feel more natural when a backstack isn't present */
    @Override
    public void onBackPressed() {
        MicrosoftLoginFragment fragment = (MicrosoftLoginFragment) getVisibleFragment(MicrosoftLoginFragment.TAG);
        if(fragment != null){
            if(fragment.canGoBack()){
                fragment.goBack();
                return;
            }
        }

        super.onBackPressed();
    }

    @SuppressWarnings("SameParameterValue")
    private Fragment getVisibleFragment(String tag){
        Fragment fragment = getSupportFragmentManager().findFragmentByTag(tag);
        if(fragment != null && fragment.isVisible()) {
            return fragment;
        }
        return null;
    }

    @SuppressWarnings("unused")
    private Fragment getVisibleFragment(int id){
        Fragment fragment = getSupportFragmentManager().findFragmentById(id);
        if(fragment != null && fragment.isVisible()) {
            return fragment;
        }
        return null;
    }

    public void askForPermission(int minApi, final String permission) {
        if(Build.VERSION.SDK_INT < minApi) return;
        mRequestPermissionLauncher.launch(permission);
    }
    public boolean checkForPermission(int minApi, final String permission) {
        return Build.VERSION.SDK_INT < minApi ||
                ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_DENIED;
    }
    public boolean checkForPermissionRationale(int minApi, final String permission) {
        return checkForPermission(minApi, permission) || ActivityCompat.shouldShowRequestPermissionRationale(this, permission);
    }

    private void checkNotificationPermission() {
        if(LauncherPreferences.PREF_SKIP_NOTIFICATION_PERMISSION_CHECK ||
            this.checkForPermission(33, Manifest.permission.POST_NOTIFICATIONS)) {
            return;
        }
        showNotificationPermissionReasoning();
    }

    // Call async
    private void checkPreviousInstalls(){
        final String[] packages = {"app.endiq.turtlelauncher", "app.endiq.turtlelauncher.debug", "app.endiq.turtlelauncher.pub"};
        for(String s : packages){
            if(s.equals(getPackageName())) continue;
            Intent i = getPackageManager().getLaunchIntentForPackage(s);
            if(i == null) continue;
            Tools.runOnUiThread(() ->
                    new AlertDialog.Builder(this)
                        .setTitle(R.string.migration_progress_warning_title)
                        .setMessage(R.string.migration_notice)
                        .setPositiveButton(android.R.string.ok, (d, button) -> LauncherPreferences.DEFAULT_PREF.edit().putBoolean("migrationNotice", false).apply())
                        .setOnDismissListener(d -> LauncherPreferences.PREF_MIGRATION_NOTICE = false)
                        .show());
            break;
        }
    }

    private void showNotificationPermissionReasoning() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.notification_permission_dialog_title)
                .setMessage(R.string.notification_permission_dialog_text)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        askForPermission(33, Manifest.permission.POST_NOTIFICATIONS))
                .setNegativeButton(android.R.string.cancel, (d, w)-> handleNoNotificationPermission())
                .show();
    }

    private void handleNoNotificationPermission() {
        LauncherPreferences.PREF_SKIP_NOTIFICATION_PERMISSION_CHECK = true;
        LauncherPreferences.DEFAULT_PREF.edit()
                .putBoolean(LauncherPreferences.PREF_KEY_SKIP_NOTIFICATION_CHECK, true)
                .apply();
    }

    /** Stuff all the view boilerplate here */
    private void bindViews(){
        mFragmentView = findViewById(R.id.container_fragment);
        mSettingsButton = findViewById(R.id.setting_button);
        mProgressLayout = findViewById(R.id.progress_layout);
    }

    private Fragment getCurrentFragment() {
        return getSupportFragmentManager().findFragmentById(R.id.container_fragment);
    }

    /** Old-launcher shell: btn_group buttons, persistent sidebar, notice card, title easter egg. */
    private void setupShellChrome() {
        View homeButton = findViewById(R.id.home_button);
        if (homeButton != null) {
            homeButton.setOnClickListener(v -> Tools.backToMainMenu(this));
        }
        View storageButton = findViewById(R.id.storage_button);
        if (storageButton != null) {
            storageButton.setOnClickListener(v -> {
                Fragment fragment = getCurrentFragment();
                if (fragment != null) {
                    Bundle bundle = new Bundle();
                    bundle.putString(FilesFragment.BUNDLE_LIST_PATH, PathManager.DIR_GAME_HOME);
                    ZHTools.swapFragmentWithAnim(fragment, FilesFragment.class, FilesFragment.TAG, bundle);
                }
            });
        }
        View downloadButton = findViewById(R.id.download_button);
        if (downloadButton != null) {
            downloadButton.setOnClickListener(v -> {
                Fragment fragment = getCurrentFragment();
                if (fragment != null && !(fragment instanceof DownloadFragment)) {
                    ZHTools.swapFragmentWithAnim(fragment, DownloadFragment.class, DownloadFragment.TAG, null);
                }
            });
        }
        setupSidebarNav();
        setupNoticeAndTitle();
    }

    /**
     * Persistent left sidebar (Home/Downloads/Library/Friends/Tools/Settings/About/Help),
     * mirroring the old launcher: each row swaps the content fragment, and
     * {@link #syncSidebarSelection()} keeps the highlighted row in sync.
     */
    private void setupSidebarNav() {
        View home = findViewById(R.id.sidebar_home_button);
        if (home != null) home.setOnClickListener(v -> Tools.backToMainMenu(this));

        View downloads = findViewById(R.id.sidebar_downloads_button);
        if (downloads != null) downloads.setOnClickListener(v -> {
            Fragment fragment = getCurrentFragment();
            if (fragment != null && !(fragment instanceof DownloadFragment)) {
                ZHTools.swapFragmentWithAnim(fragment, DownloadFragment.class, DownloadFragment.TAG, null);
            }
        });

        View library = findViewById(R.id.sidebar_library_button);
        if (library != null) library.setOnClickListener(v -> {
            Fragment fragment = getCurrentFragment();
            if (fragment != null) {
                Bundle bundle = new Bundle();
                bundle.putString(FilesFragment.BUNDLE_LIST_PATH, PathManager.DIR_GAME_HOME);
                ZHTools.swapFragmentWithAnim(fragment, FilesFragment.class, FilesFragment.TAG, bundle);
            }
        });

        View friends = findViewById(R.id.sidebar_friends_button);
        if (friends != null) friends.setOnClickListener(v -> {
            Fragment fragment = getCurrentFragment();
            if (fragment != null) {
                ZHTools.swapFragmentWithAnim(fragment, FriendsFragment.class, FriendsFragment.TAG, null);
            }
        });

        View tools = findViewById(R.id.sidebar_tools_button);
        if (tools != null) tools.setOnClickListener(v -> {
            Fragment fragment = getCurrentFragment();
            if (fragment != null) {
                ZHTools.swapFragmentWithAnim(fragment, ControlButtonFragment.class, ControlButtonFragment.TAG, null);
            }
        });

        View runJar = findViewById(R.id.sidebar_run_jar_button);
        if (runJar != null) runJar.setOnClickListener(v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof MainMenuFragment) {
                ((MainMenuFragment) current).triggerInstallJar();
            } else {
                Tools.backToMainMenu(this);
                getWindow().getDecorView().post(() -> {
                    Fragment f = getCurrentFragment();
                    if (f instanceof MainMenuFragment) ((MainMenuFragment) f).triggerInstallJar();
                });
            }
        });

        View importModpack = findViewById(R.id.sidebar_import_modpack_button);
        if (importModpack != null) importModpack.setOnClickListener(v -> {
            Fragment current = getCurrentFragment();
            if (current instanceof MainMenuFragment) {
                ((MainMenuFragment) current).triggerModpackImport();
            } else {
                Tools.backToMainMenu(this);
                getWindow().getDecorView().post(() -> {
                    Fragment f = getCurrentFragment();
                    if (f instanceof MainMenuFragment) ((MainMenuFragment) f).triggerModpackImport();
                });
            }
        });

        View shareLogs = findViewById(R.id.sidebar_share_logs_button);
        if (shareLogs != null) shareLogs.setOnClickListener(v -> {
            Fragment fragment = getCurrentFragment();
            if (fragment != null) {
                ZHTools.swapFragmentWithAnim(fragment, ShareLogsFragment.class, ShareLogsFragment.TAG, null);
            }
        });

        View settings = findViewById(R.id.sidebar_settings_button);
        if (settings != null) settings.setOnClickListener(v -> {
            Fragment fragment = getCurrentFragment();
            if (fragment != null && !(fragment instanceof SettingsFragment)) {
                ZHTools.swapFragmentWithAnim(fragment, SettingsFragment.class, SettingsFragment.TAG, null);
            }
        });

        View about = findViewById(R.id.sidebar_about_button);
        if (about != null) about.setOnClickListener(v -> {
            Fragment fragment = getCurrentFragment();
            if (fragment != null && !(fragment instanceof AboutFragment)) {
                ZHTools.swapFragmentWithAnim(fragment, AboutFragment.class, AboutFragment.TAG, null);
            }
        });

        View help = findViewById(R.id.sidebar_help_button);
        if (help != null) help.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://discord.gg/8TfuMhM8tD")));
            } catch (Throwable ignored) {
            }
        });

        getSupportFragmentManager().addOnBackStackChangedListener(this::syncSidebarSelection);
        View root = findViewById(android.R.id.content);
        if (root != null) root.post(this::syncSidebarSelection);
    }

    private void syncSidebarSelection() {
        View home = findViewById(R.id.sidebar_home_button);
        View downloads = findViewById(R.id.sidebar_downloads_button);
        View library = findViewById(R.id.sidebar_library_button);
        View friends = findViewById(R.id.sidebar_friends_button);
        View tools = findViewById(R.id.sidebar_tools_button);
        View settings = findViewById(R.id.sidebar_settings_button);
        View about = findViewById(R.id.sidebar_about_button);
        View help = findViewById(R.id.sidebar_help_button);
        View[] rows = {home, downloads, library, friends, tools, settings, about, help};
        for (View row : rows) if (row != null) row.setSelected(false);

        Fragment current = getCurrentFragment();
        View selected = null;
        if (current instanceof MainMenuFragment) selected = home;
        else if (current instanceof DownloadFragment) selected = downloads;
        else if (current instanceof FilesFragment) selected = library;
        else if (current instanceof FriendsFragment) selected = friends;
        else if (current instanceof ControlButtonFragment) selected = tools;
        else if (current instanceof SettingsFragment) selected = settings;
        else if (current instanceof AboutFragment) selected = about;
        if (selected != null) selected.setSelected(true);
    }

    private void setupNoticeAndTitle() {
        final View noticeLayout = findViewById(R.id.notice_layout);
        final View noticeGot = findViewById(R.id.notice_got_button);
        if (noticeLayout != null && noticeGot != null) {
            noticeGot.setOnClickListener(v -> {
                noticeLayout.setVisibility(View.GONE);
                try {
                    AllSettings.getNoticeDefault().put(false).save();
                } catch (Throwable ignored) {
                }
            });
            new app.endiq.turtlelauncher.ui.subassembly.view.DraggableViewWrapper(noticeLayout,
                    new app.endiq.turtlelauncher.ui.subassembly.view.DraggableViewWrapper.AttributesFetcher() {
                        @NonNull
                        @Override
                        public app.endiq.turtlelauncher.ui.subassembly.view.DraggableViewWrapper.ScreenPixels getScreenPixels() {
                            android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
                            return new app.endiq.turtlelauncher.ui.subassembly.view.DraggableViewWrapper.ScreenPixels(0, 0,
                                    metrics.widthPixels - noticeLayout.getWidth(),
                                    metrics.heightPixels - noticeLayout.getHeight());
                        }

                        @NonNull
                        @Override
                        public int[] get() {
                            return new int[]{(int) noticeLayout.getX(), (int) noticeLayout.getY()};
                        }

                        @Override
                        public void set(int x, int y) {
                            noticeLayout.setX(x);
                            noticeLayout.setY(y);
                        }
                    }).init();
        }

        final View hair = findViewById(R.id.hair);
        if (hair != null) {
            hair.setVisibility(ZHTools.checkDate(4, 1) ? View.VISIBLE : View.GONE);
        }

        final TextView title = findViewById(R.id.app_title_text);
        if (title != null) {
            title.setText(InfoDistributor.APP_NAME);
            title.setOnClickListener(v -> {
                String shifted = StringUtils.shiftString(title.getText().toString(),
                        ShiftDirection.RIGHT, 1);
                if (new java.util.Random().nextInt(100) < 20 && shifted.equals(InfoDistributor.APP_NAME)) {
                    ErrorActivity.showEasterEgg(this);
                    return;
                }
                title.setText(shifted);
            });
        }
    }

    public void askForNotificationPermission(Runnable onSuccessRunnable) {
        if (Build.VERSION.SDK_INT < 33) return;
        if (onSuccessRunnable != null) {
            mRequestNotificationPermissionRunnable = new java.lang.ref.WeakReference<>(onSuccessRunnable);
        }
        if (mRequestNotificationPermissionLauncher == null) {
            mRequestNotificationPermissionLauncher = registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    isAllowed -> {
                        if (isAllowed) {
                            Runnable runnable = Tools.getWeakReference(mRequestNotificationPermissionRunnable);
                            if (runnable != null) runnable.run();
                        }
                    }
            );
        }
        mRequestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
    }
}
