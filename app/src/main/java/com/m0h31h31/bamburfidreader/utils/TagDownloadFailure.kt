package com.m0h31h31.bamburfidreader.utils

import androidx.annotation.StringRes
import com.m0h31h31.bamburfidreader.R

/** Legacy responses have a bilingual reason instead of a stable error code.
 * Map the known hints for display only. Permission still depends solely on the server.
 */
@StringRes
internal fun tagDownloadFailure(status: Int, reason: String, checkingAccess: Boolean): Int = when {
    status == 429 -> R.string.cloud_error_too_many
    status in 500..599 -> R.string.cloud_error_service
    reason.contains("install_id", ignoreCase = true) -> R.string.tag_download_device_id_missing
    reason.contains("Auto Share", ignoreCase = true) -> R.string.tag_download_share_first
    reason.lineSequence().any { it.trim().equals("Not allowed", ignoreCase = true) } -> R.string.cloud_error_service
    status == 401 || status == 403 || (checkingAccess && status in 200..299) -> R.string.tag_download_permission_denied
    status == 404 && !checkingAccess -> R.string.tag_download_no_tags
    else -> R.string.download_tag_package_failed
}
