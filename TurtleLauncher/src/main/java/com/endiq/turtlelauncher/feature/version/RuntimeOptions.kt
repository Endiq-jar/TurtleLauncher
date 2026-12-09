package com.endiq.turtlelauncher.feature.version

import net.endiq.launcher.multirt.Runtime

/** One row in the version editor's Java runtime picker. */
data class RuntimeOption(
    val kind: Kind,
    val runtimeName: String? = null,
    val versionString: String? = null,
    /** The exact value stored in VersionConfig.javaDir for this row. */
    val javaDir: String = "",
) {
    enum class Kind { AUTO, RUNTIME, STARLING }

    /** Corrupt runtimes stay visible, but cannot be selected for a launch. */
    val isSelectable: Boolean get() = kind != Kind.RUNTIME || !versionString.isNullOrBlank()

    companion object {
        /** Sentinel for the bundled Starling (Rust) engine — the canonical runtime value. */
        const val STARLING_RUNTIME = "starling"

        /** Legacy sentinel from when the engine was branded Horizon; recognised for saved configs. */
        const val HORIZON_RUNTIME = "horizon"
    }
}

/**
 * Immutable mapping between picker rows and stored runtime values.
 *
 * The picker adds Auto select and Starling (the bundled Rust engine, formerly branded Horizon)
 * around the installed JVM list. Callbacks must use [optionAt] instead of indexing the raw
 * runtime list: the two lists have different sizes and the installed list can change while the
 * dialog is open. A missing row is simply ignored.
 */
class RuntimeOptions(
    private val runtimePrefix: String,
    runtimes: List<RuntimeEntry>,
) {
    /** Android-free input for tests and other callers that already have runtime metadata. */
    data class RuntimeEntry(val name: String, val versionString: String?)

    constructor(runtimes: List<Runtime>, runtimePrefix: String) : this(
        runtimePrefix,
        runtimes.map { RuntimeEntry(it.name, it.versionString) },
    )

    init {
        require(runtimePrefix.isNotEmpty()) { "The runtime prefix must not be empty" }
    }

    val options: List<RuntimeOption> = buildList {
        add(RuntimeOption(RuntimeOption.Kind.AUTO))
        runtimes.forEach { runtime ->
            add(
                RuntimeOption(
                    kind = RuntimeOption.Kind.RUNTIME,
                    runtimeName = runtime.name,
                    versionString = runtime.versionString,
                    javaDir = if (runtime.versionString.isNullOrBlank()) "" else runtimePrefix + runtime.name,
                )
            )
        }
        add(RuntimeOption(RuntimeOption.Kind.STARLING, javaDir = RuntimeOption.STARLING_RUNTIME))
    }

    val autoIndex: Int get() = 0

    fun optionAt(index: Int): RuntimeOption? = options.getOrNull(index)

    /** Resolves a saved value to a row, falling back to Auto select when it no longer exists. */
    fun selectedIndex(javaDir: String): Int {
        val saved = javaDir.trim()
        if (saved.startsWith(runtimePrefix)) {
            val runtimeName = saved.removePrefix(runtimePrefix)
            val index = options.indexOfFirst {
                it.kind == RuntimeOption.Kind.RUNTIME && it.runtimeName == runtimeName
            }
            if (index >= 0 && options[index].isSelectable) return index
        }
        // Recognise both the canonical Starling sentinel and the legacy Horizon sentinel so
        // saved configs from before the rebrand keep resolving to the engine row.
        if (saved.equals(RuntimeOption.STARLING_RUNTIME, ignoreCase = true) ||
            saved.equals(RuntimeOption.HORIZON_RUNTIME, ignoreCase = true)
        ) {
            val index = options.indexOfFirst { it.kind == RuntimeOption.Kind.STARLING }
            if (index >= 0) return index
        }
        return autoIndex
    }
}
