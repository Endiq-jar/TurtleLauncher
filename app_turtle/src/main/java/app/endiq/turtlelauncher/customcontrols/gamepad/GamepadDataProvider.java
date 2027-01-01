package app.endiq.turtlelauncher.customcontrols.gamepad;

import app.endiq.turtlelauncher.GrabListener;

public interface GamepadDataProvider {
    GamepadMap getMenuMap();
    GamepadMap getGameMap();
    boolean isGrabbing();
    void attachGrabListener(GrabListener grabListener);
}
