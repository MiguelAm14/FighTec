package com.example.fightec.ui.components

import com.example.fightec.entities.GameCatalog
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/** An ID the app does not know must not crash it (and-003, SCREENS-10). */
fun characterName(id: Int): String = GameCatalog.characterOrNull(id)?.name ?: "Personaje #$id"

/** Seconds as `m:ss`. */
fun formatDuration(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

/** A fraction between 0 and 1 as a percentage without decimals. */
fun formatPercent(fraction: Double): String = "${(fraction * 100).roundToInt()}%"

/**
 * An ISO-8601 date from the server in the phone's time zone. It may end in "Z" or in an
 * offset, with or without a fraction of a second. A text that cannot be read is shown as is.
 */
fun formatLocalDate(isoDate: String, zone: ZoneId = ZoneId.systemDefault()): String = runCatching {
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .format(OffsetDateTime.parse(isoDate).atZoneSameInstant(zone))
}.getOrDefault(isoDate)
