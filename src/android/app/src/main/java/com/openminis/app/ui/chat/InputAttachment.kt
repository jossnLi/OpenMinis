package com.openminis.app.ui.chat

import android.net.Uri
import java.util.UUID

data class InputAttachment(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val uri: Uri,
    val mimeType: String,
    val kind: Kind,
    // [T-android-edit-resend-dedup] True when this attachment was restored
    // from an already-sent message by editMessage(): its uri already points
    // at the persisted MediaStore file + uploads copy, so re-sending must
    // reuse them instead of saving a second media file / uploads copy.
    val reuseStored: Boolean = false,
) {
    enum class Kind { IMAGE, DOCUMENT }

    val isImage: Boolean get() = kind == Kind.IMAGE
}
