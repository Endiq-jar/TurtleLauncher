/* Expose the legacy hook entry point still used by TurtleLauncher's Vulkan loader. */
extern void app__pojav_linkerhook_pass_handles(void *driver_handle,
                                               void *android_dlopen_ext,
                                               void *android_get_exported_namespace);

__attribute__((visibility("default"), used))
void linker_hook_set_handles(void *driver_handle, void *android_dlopen_ext,
                             void *android_get_exported_namespace) {
    app__pojav_linkerhook_pass_handles(driver_handle, android_dlopen_ext,
                                       android_get_exported_namespace);
}
