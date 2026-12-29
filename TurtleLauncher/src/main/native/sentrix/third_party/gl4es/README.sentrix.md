# GL4ES in Sentrix

Upstream: `ptitSeb/gl4es` (MIT), pinned to commit
`afa2a3466a91b6e84c284e95e7586107c4cbd869`.

Sentrix vendors only the upstream `src/`, `include/`, `version.h`, and `LICENSE`
needed to build the legacy fixed-function backend. The upstream license is in
`LICENSE`.

Local change: `src/gl/loader.h` uses non-thread-local function-resolution flags
for the Android build (`SENTRIX_LEGACY`). GL4ES already keeps global renderer
state, and this avoids an unresolved Zig emulated-TLS runtime symbol on Android
API 26. The backend is built with `NO_LOADER`, `NO_INIT_CONSTRUCTOR`, `NOEGL`,
`NOX11`, and `NO_GBM`; Sentrix supplies the host GLES function resolver.
