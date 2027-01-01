package app.endiq.turtlelauncher.authenticator;

import androidx.annotation.NonNull;

import app.endiq.turtlelauncher.authenticator.listener.LoginListener;
import app.endiq.turtlelauncher.authenticator.accounts.Account;

public interface BackgroundLogin {
    void createAccount(@NonNull LoginListener loginListener, String code);
    void refreshAccount(@NonNull LoginListener loginListener, Account account);
    interface Creator {
        BackgroundLogin create();
    }
}
