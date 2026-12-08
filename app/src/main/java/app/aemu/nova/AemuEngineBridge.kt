package app.aemu.nova

import android.content.Context
import app.aemu.core.GuestVm
import app.aemu.core.ImageStore
import app.aemu.core.Keeper
import app.aemu.core.VmPaths
import java.io.File

/** Plain, host-independent view of an installed guest image. */
data class AemuImageInfo(val id: String, val name: String, val api: Int)

/**
 * Facade consumed by NovaVM.
 *
 * Everything below this line stays in the `app.aemu` package: NovaVM only sees
 * image ids, a framebuffer path, log lines and frame notifications. Keeping the
 * engine behind a facade means the thousands of lines of guest services can be
 * carried over unchanged while NovaVM keeps its own UI and navigation.
 */
class AemuEngineBridge(private val ctx: Context) {

    private var vm: GuestVm? = null

    init {
        // AemuApp used to do this in onCreate(); the library has no Application.
        Keeper.ensureChannel(ctx)
    }

    fun listImages(): List<AemuImageInfo> =
        ImageStore.list(ctx).map { AemuImageInfo(it.id, it.name, it.api) }

    fun findImage(id: String): AemuImageInfo? =
        ImageStore.get(ctx, id)?.let { AemuImageInfo(it.id, it.name, it.api) }

    /** Path to the guest framebuffer (`dev/graphics/fb0`) for [imageId]. */
    fun framebufferFile(imageId: String): File = VmPaths(ctx, imageId).fb

    /**
     * Boots an already-imported guest image.
     *
     * @return false when the image does not exist or a guest is already running.
     */
    @Synchronized
    fun start(imageId: String, onLog: (String) -> Unit, onFrame: () -> Unit): Boolean {
        if (vm != null) return false
        val image = ImageStore.get(ctx, imageId) ?: return false
        val guest = GuestVm(ctx, image)
        guest.onLog(onLog)
        guest.onFrame = onFrame
        guest.boot()
        vm = guest
        return true
    }

    @Synchronized
    fun stop() {
        vm?.stop()
        vm = null
    }

    /** True while this bridge owns a guest session. */
    @Synchronized
    fun isActive(): Boolean = vm != null
}
