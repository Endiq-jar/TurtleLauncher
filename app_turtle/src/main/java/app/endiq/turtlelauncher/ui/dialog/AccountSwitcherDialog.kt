package app.endiq.turtlelauncher.ui.dialog

import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.context.TurtleToast
import app.endiq.turtlelauncher.feature.accounts.AccountUtils
import app.endiq.turtlelauncher.feature.accounts.AccountsManager
import app.endiq.turtlelauncher.progresskeeper.ProgressKeeper

/**
 * Lets the launcher choose which saved account will be used by the next game launch.
 * A live Minecraft session cannot change identity, so the dialog makes that behavior explicit.
 */
object AccountSwitcherDialog {
    @JvmStatic
    @JvmOverloads
    fun show(
        context: Context,
        onAccountChanged: Runnable? = null,
        onManageAccounts: Runnable? = null,
    ) {
        if (ProgressKeeper.hasOngoingTasks()) {
            TurtleToast.make(context, R.string.tasks_ongoing, Toast.LENGTH_SHORT).show()
            return
        }

        AccountsManager.reload()
        val accounts = AccountsManager.allAccounts
        if (accounts.isEmpty()) {
            val emptyDialog = AlertDialog.Builder(context)
                .setTitle(R.string.account_switcher_title)
                .setMessage(R.string.account_switcher_empty)
                .setPositiveButton(android.R.string.ok, null)
            onManageAccounts?.let { action ->
                emptyDialog.setNeutralButton(R.string.account_manage) { _, _ -> action.run() }
            }
            emptyDialog.show()
            return
        }

        val currentId = AccountsManager.currentAccount?.uniqueUUID
        var selectedIndex = accounts.indexOfFirst { it.uniqueUUID == currentId }.coerceAtLeast(0)
        val labels = accounts.map { account ->
            val name = account.username?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.account_local_account)
            "$name  ·  ${AccountUtils.getAccountTypeName(context, account)}"
        }.toTypedArray()

        val dialog = AlertDialog.Builder(context)
            .setTitle(R.string.account_switcher_title)
            .setMessage(R.string.account_switcher_description)
            .setSingleChoiceItems(labels, selectedIndex) { _, which -> selectedIndex = which }
            .setPositiveButton(R.string.account_switcher_select) { _, _ ->
                val selected = accounts.getOrNull(selectedIndex) ?: return@setPositiveButton
                if (selected.uniqueUUID != currentId) {
                    AccountsManager.currentAccount = selected
                    val selectedName = selected.username?.takeIf { it.isNotBlank() }
                        ?: context.getString(R.string.account_local_account)
                    TurtleToast.make(
                        context,
                        context.getString(R.string.account_switcher_selected, selectedName),
                        Toast.LENGTH_SHORT,
                    ).show()
                    onAccountChanged?.run()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
        onManageAccounts?.let { action ->
            dialog.setNeutralButton(R.string.account_manage) { _, _ -> action.run() }
        }
        dialog.show()
    }
}
