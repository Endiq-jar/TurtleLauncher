package app.endiq.turtlelauncher.modding.modpacks.api.modloader;

import app.endiq.turtlelauncher.instances.InstanceInstaller;

import java.io.IOException;

public interface LoaderInstaller {
    boolean requiresGuiInstallation();
    InstanceInstaller createInstaller() throws IOException;
    String installHeadlessly() throws IOException;
}
