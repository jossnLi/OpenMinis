package com.openminis.app.ui.components

/**
 * [T-model-row-context-length] Compact context-window label shared by every
 * list that shows a model: the provider detail's model rows and the model
 * picker's rows both print it, and both printed nothing before.
 *
 * Why a shared helper rather than two private ones: the two lists sit one tap
 * apart (provider detail → picker) and a model must not read "200K" on one and
 * "200,000" on the other. Rounding lives in ONE place so a change is a change
 * everywhere.
 *
 * Why compact instead of the exact token count: the number's job in a row is
 * to rank models at a glance — "this one holds 10× more" — not to be quoted.
 * The exact value is available on the model's own screen. 400_000 → "400K",
 * 1_048_576 → "1.0M" rounded to "1M", 1_500_000 → "1.5M".
 *
 * Sub-thousand windows (rare, mostly tiny local models) fall through to the
 * raw number: "512" is already compact and "0K" would be a lie.
 */
fun contextWindowLabel(tokens: Int): String = when {
    tokens >= 1_000_000 -> {
        val millions = tokens / 1_000_000.0
        if (millions % 1.0 == 0.0) {
            "${millions.toInt()}M"
        } else {
            // Locale.US on purpose: this is a figure, not prose. In a locale
            // that writes "1,5M" the comma would be read as a thousands
            // separator by anyone used to the English form, and the model rows
            // are already mixing Latin ids with localised suffixes.
            String.format(java.util.Locale.US, "%.1fM", millions)
        }
    }
    tokens >= 1_000 -> "${tokens / 1_000}K"
    else -> tokens.toString()
}
