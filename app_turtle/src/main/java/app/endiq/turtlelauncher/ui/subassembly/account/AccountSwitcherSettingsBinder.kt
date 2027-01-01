package app.endiq.turtlelauncher.ui.subassembly.account

import android.content.Context
import android.view.View
import android.widget.TextView
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.feature.accounts.AccountUtils
import app.endiq.turtlelauncher.feature.accounts.AccountsManager
import app.endiq.turtlelauncher.ui.dialog.AccountSwitcherDialog

/** Wires the compact saved-account switcher card used by launcher settings. */
object AccountSwitcherSettingsBinder {
    @JvmStatic
    fun bind(
        context: Context,
        accountLabel: TextView,
        switchButton: View,
        manageButton: View,
        onManageAccounts: Runnable,
    ) {
        switchButton.setOnClickListener {
            AccountSwitcherDialog.show(context, Runnable { refresh(context, accountLabel) }, onManageAccounts)
        }
        manageButton.setOnClickListener { onManageAccounts.run() }
        refresh(context, accountLabel)
    }

    @JvmStatic
    fun refresh(context: Context, accountLabel: TextView) {
        AccountsManager.reload()
        val account = AccountsManager.currentAccount
        accountLabel.text = if (account == null) {
            context.getString(R.string.account_switcher_empty)
        } else {
            "${account.username}  ·  ${AccountUtils.getAccountTypeName(context, account)}"
        }
    }
}
