package app.endiq.turtlelauncher.ui.subassembly.account

import app.endiq.turtlelauncher.value.MinecraftAccount

interface SelectAccountListener {
    fun onSelect(account: MinecraftAccount)
}
