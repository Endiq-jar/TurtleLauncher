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
    enum class Kind { AUTO, RUST, RUNTIME }

    companion object {
        /** Sentinel stored in VersionConfig.javaDir for the native 26.3 engine. */
        const val RUST_RUNTIME_VALUE = "rust"
    }

    /** Corrupt runtimes stay visible, but cannot be selected for a launch. */
    val isSelectable: Boolean get() = kind != Kind.RUNTIME || !versionString.isNullOrBlank()
}

/**
 * Immutable mapping between picker rows and stored runtime values.
 *
 * The picker adds Auto select around the installed JVM list. Callbacks must use [optionAt]
 * instead of indexing the raw runtime list: the two lists have different sizes and the
 * installed list can change while the dialog is open. A missing row is simply ignored.
 */
class RuntimeOptions(
    private val runtimePrefix: String,
    runtimes: List<RuntimeEntry>,
    includeRustRuntime: Boolean = false,
) {
    /** Android-free input for tests and other callers that already have runtime metadata. */
    data class RuntimeEntry(val name: String, val versionString: String?)

    constructor(
        runtimes: List<Runtime>,
        runtimePrefix: String,
        includeRustRuntime: Boolean = false,
    ) : this(
        runtimePrefix,
        runtimes.map { RuntimeEntry(it.name, it.versionString) },
        includeRustRuntime,
    )

    init {
        require(runtimePrefix.isNotEmpty()) { "The runtime prefix must not be empty" }
    }

    val options: List<RuntimeOption> = buildList {
        add(RuntimeOption(RuntimeOption.Kind.AUTO))
        if (includeRustRuntime) {
            add(RuntimeOption(RuntimeOption.Kind.RUST, javaDir = RuntimeOption.RUST_RUNTIME_VALUE))
        }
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
    }

    val autoIndex: Int get() = 0

    fun optionAt(index: Int): RuntimeOption? = options.getOrNull(index)

    /** Resolves a saved value to a row, falling back to Auto select when it no longer exists. */
    fun selectedIndex(javaDir: String): Int {
        val saved = javaDir.trim()
        if (saved == RuntimeOption.RUST_RUNTIME_VALUE) {
            return options.indexOfFirst { it.kind == RuntimeOption.Kind.RUST }.takeIf { it >= 0 } ?: autoIndex
        }
        if (saved.startsWith(runtimePrefix)) {
            val runtimeName = saved.removePrefix(runtimePrefix)
            val index = options.indexOfFirst {
                it.kind == RuntimeOption.Kind.RUNTIME && it.runtimeName == runtimeName
            }
            if (index >= 0 && options[index].isSelectable) return index
        }
        // Old installs may still store the removed native-engine sentinels. Treat those
        // as Auto so existing profiles migrate to the launcher's Java runtime selection.
        return autoIndex
    }
}
