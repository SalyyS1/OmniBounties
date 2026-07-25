package com.salyvn.omnibounties.util

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer

/**
 * Color and text helper supporting legacy (&c, &l), hex (&#RRGGBB), and MiniMessage tags.
 */
object TextUtil {

    private val mini = MiniMessage.miniMessage()
    private val legacyAmp = LegacyComponentSerializer.builder()
        .character('&')
        .hexColors()
        .useUnusualXRepeatedCharacterHexFormat()
        .build()
    private val plain = PlainTextComponentSerializer.plainText()
    private val hexAmp = Regex("&#([0-9a-fA-F]{6})")

    fun colorize(raw: String): Component {
        if (raw.isEmpty()) return Component.empty()
        val looksMini = raw.contains('<') && raw.contains('>')
        return if (looksMini) {
            try {
                mini.deserialize(raw)
            } catch (_: Exception) {
                legacyAmp.deserialize(preConvertHex(raw))
            }
        } else {
            legacyAmp.deserialize(preConvertHex(raw))
        }
    }

    /** Renders a non-italic Adventure Component suitable for GUI item titles and lore. */
    fun guiComponent(raw: String): Component =
        colorize(raw).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)

    private fun preConvertHex(raw: String): String =
        hexAmp.replace(raw) { m -> "&#" + m.groupValues[1] }

    fun strip(raw: String): String = plain.serialize(colorize(raw))

    fun colorizeAll(lines: List<String>): List<Component> = lines.map { colorize(it) }

    fun component(raw: String): Component = colorize(raw)

    /** Builds a clean ASCII progress bar, e.g. "&a[#####&7-----&a] &f50%". */
    fun progressBar(current: Int, target: Int, width: Int = 10): String {
        val safeTarget = target.coerceAtLeast(1)
        val clamped = current.coerceIn(0, safeTarget)
        val safeWidth = width.coerceIn(4, 24)
        val filled = ((clamped.toDouble() / safeTarget.toDouble()) * safeWidth).toInt().coerceIn(0, safeWidth)
        val empty = safeWidth - filled
        val pct = ((clamped.toDouble() / safeTarget.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        return "&a[" + "#".repeat(filled) + "&7" + "-".repeat(empty) + "&a] &f$pct%"
    }

    /** Formats remaining milliseconds into a readable ASCII timer (e.g. "1d 4h 12m" or "3h 20m"). */
    fun formatDuration(remainingMs: Long): String {
        if (remainingMs <= 0L) return "Ready to rotate"
        val totalMinutes = remainingMs / 60_000L
        val days = totalMinutes / (60L * 24L)
        val hours = (totalMinutes % (60L * 24L)) / 60L
        val minutes = totalMinutes % 60L
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0 || days > 0) append("${hours}h ")
            append("${minutes}m")
        }.trim()
    }
}
