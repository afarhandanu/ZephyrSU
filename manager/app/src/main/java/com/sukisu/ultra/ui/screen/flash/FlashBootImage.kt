package com.sukisu.ultra.ui.screen.flash

import android.net.Uri
import com.sukisu.ultra.ksuApp
import com.sukisu.ultra.ui.util.FlashResult
import com.sukisu.ultra.ui.util.flashBootImgCmd
import com.sukisu.ultra.ui.util.getRootShell
import com.topjohnwu.superuser.ShellUtils
import java.io.File

// Direct boot image flashing, ported from MidoriSU (midori01/KernelSU, c565a8a).

private fun resolveBootBlockDeviceScript(): String = """
    boot_dev=""
    for candidate in \
        "/dev/block/by-name/§target" \
        "/dev/block/bootdevice/by-name/§target" \
        /dev/block/platform/*/by-name/§target \
        /dev/block/platform/*/*/by-name/§target; do
        if [ -e "§candidate" ]; then
            boot_dev="§candidate"
            break
        fi
    done
    if [ -z "§boot_dev" ]; then
        boot_dev=§(find /dev/block \( -type b -o -type c -o -type l \) -iname "§target" 2>/dev/null | head -n 1)
    fi
    if [ -z "§boot_dev" ]; then
        for uevent in /sys/dev/block/*/uevent; do
            [ -f "§uevent" ] || continue
            devname=§(grep -E '^DEVNAME=' "§uevent" | cut -d= -f2)
            partname=§(grep -E '^PARTNAME=' "§uevent" | cut -d= -f2)
            if [ -n "§partname" ] && [ "§(echo "§target" | tr '[:upper:]' '[:lower:]')" = "§(echo "§partname" | tr '[:upper:]' '[:lower:]')" ]; then
                boot_dev="/dev/block/§devname"
                break
            fi
        done
    fi

    if [ -n "§boot_dev" ]; then
        real_dev=§(readlink -f "§boot_dev" 2>/dev/null || echo "§boot_dev")
        [ -b "§real_dev" ] && boot_dev="§real_dev"
    fi

    if [ -z "§boot_dev" ] || [ ! -b "§boot_dev" ]; then
        echo "Error: Cannot find §target partition block device!" >&2
        exit 1
    fi
""".trimIndent().replace('§', '$')

/** Writes the boot image at [uri] to the boot partition of [slot] (the active slot when empty). */
fun flashBootImage(
    uri: Uri,
    slot: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
): FlashResult {
    val resolvedSlot = slot.ifEmpty {
        val s = ShellUtils.fastCmd(getRootShell(true), "getprop ro.boot.slot_suffix").trim()
        s.ifEmpty {
            val s2 = ShellUtils.fastCmd(getRootShell(true), "getprop ro.boot.slot").trim()
            if (s2.isNotEmpty()) "_$s2" else ""
        }
    }
    val escapedSlot = resolvedSlot.replace("'", "'\\''")
    val cacheFile = File(ksuApp.cacheDir, "boot_flash.img")
    val escapedCachePath = cacheFile.absolutePath.replace("'", "'\\''")
    try {
        try {
            // Never flash a leftover cache file from an earlier run: clear it
            // first, and fail if the selected file cannot be opened.
            cacheFile.delete()
            val input = ksuApp.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open selected file")
            input.use { stream ->
                cacheFile.outputStream().use { output -> stream.copyTo(output) }
            }
        } catch (e: Exception) {
            onStderr("Failed to read selected file: ${e.message}")
            return FlashResult(-1, e.message ?: "Failed to read file", false)
        }
        if (!cacheFile.exists() || cacheFile.length() == 0L) {
            onStderr("Error: The selected file is empty or unreadable!")
            return FlashResult(-1, "File is empty or unreadable", false)
        }

        // Android boot images start with the 8 bytes "ANDROID!".
        val magic = ByteArray(8)
        val bytesRead = try {
            cacheFile.inputStream().use { it.read(magic) }
        } catch (_: Exception) {
            -1
        }
        if (bytesRead < 8 || !magic.contentEquals("ANDROID!".toByteArray(Charsets.US_ASCII))) {
            onStderr("Error: Invalid boot image! The file does not have the required 'ANDROID!' header.")
            return FlashResult(-1, "Invalid boot image header", false)
        }

        val cmd = "target='boot$escapedSlot'\n" + resolveBootBlockDeviceScript() + "\n" + """
            img_path='$escapedCachePath'
            img_size=§(wc -c < "§img_path")
            dev_size=§(blockdev --getsize64 "§boot_dev" 2>/dev/null || true)
            case "§dev_size" in ''|*[!0-9]*) dev_size= ;; esac
            if [ -z "§dev_size" ]; then
                sectors=§(cat "/sys/class/block/§(basename "§boot_dev")/size" 2>/dev/null || true)
                case "§sectors" in ''|*[!0-9]*) ;; *) dev_size=§((sectors * 512)) ;; esac
            fi
            # Never write without knowing the image fits.
            if [ -z "§dev_size" ] || [ "§dev_size" -le 0 ]; then
                echo "Error: Cannot read the size of §boot_dev. Nothing was written." >&2
                exit 1
            fi
            if [ "§img_size" -gt "§dev_size" ]; then
                echo "Error: Image size (§img_size bytes) exceeds partition size (§dev_size bytes)!" >&2
                exit 1
            fi
            echo "Image size: §img_size bytes, Partition size: §dev_size bytes"

            echo "Flashing boot image to §boot_dev..."
            if dd if="§img_path" of="§boot_dev" bs=1M conv=fsync; then
                sync
                echo "Flashing completed successfully!"
            else
                sync
                echo "Error: dd command failed during flashing!" >&2
                exit 1
            fi
        """.trimIndent().replace('§', '$')

        return flashBootImgCmd(cmd, onStdout, onStderr)
    } finally {
        cacheFile.delete()
    }
}
