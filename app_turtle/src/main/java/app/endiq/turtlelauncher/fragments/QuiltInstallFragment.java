package app.endiq.turtlelauncher.fragments;

import app.endiq.turtlelauncher.modding.fabric.FabriclikeUtils;
import app.endiq.turtlelauncher.modding.ModloaderListenerProxy;

public class QuiltInstallFragment extends FabriclikeInstallFragment {

    public static final String TAG = "QuiltInstallFragment";
    private static ModloaderListenerProxy sTaskProxy;

    public QuiltInstallFragment() {
        super(FabriclikeUtils.QUILT_UTILS, TAG);
    }
}
