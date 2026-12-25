package com.spoolbook.app.backup

import java.io.Reader

internal fun Reader.readBackupText(limit: Int = MAX_BACKUP_CHARACTERS): String? {
    val builder = StringBuilder()
    val buffer = CharArray(16_384)
    var total = 0
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        total += count
        if (total > limit) return null
        builder.append(buffer, 0, count)
    }
    return builder.toString()
}
