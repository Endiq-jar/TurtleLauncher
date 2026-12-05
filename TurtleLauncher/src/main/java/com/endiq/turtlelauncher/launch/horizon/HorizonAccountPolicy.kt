package com.endiq.turtlelauncher.launch.horizon

import com.endiq.turtlelauncher.feature.accounts.AccountType
import java.net.URI

/** Account providers the bundled Horizon native engine can authenticate. */
internal object HorizonAccountPolicy {
    const val LOCAL = "local"
    const val MICROSOFT = "msa"
    const val ELY_BY = "ely"

    fun isOtherLogin(baseUrl: String?): Boolean =
        !baseUrl.isNullOrBlank() && baseUrl.trim() != "0"

    fun isElyBy(accountType: String?, baseUrl: String?): Boolean =
        if (isOtherLogin(baseUrl)) isElyByHost(baseUrl) else isElyByHost(accountType)

    private fun isElyByHost(value: String?): Boolean {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val host = runCatching {
            URI(if ("://" in text) text else "https://$text").host
        }.getOrNull()?.lowercase()
        return host == "ely.by" || host?.endsWith(".ely.by") == true
    }

    fun provider(accountType: String?, baseUrl: String?, offline: Boolean): String = when {
        offline -> LOCAL
        accountType == AccountType.MICROSOFT.type -> MICROSOFT
        isOtherLogin(baseUrl) && isElyBy(accountType, baseUrl) -> ELY_BY
        else -> LOCAL
    }
}
