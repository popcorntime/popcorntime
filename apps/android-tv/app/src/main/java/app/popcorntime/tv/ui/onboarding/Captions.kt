package app.popcorntime.tv.ui.onboarding

/** One timed caption line from a WebVTT file. */
data class Cue(val startMillis: Long, val endMillis: Long, val text: String)

/** Reads the cues from WebVTT text, the format of desktop's `intro.vtt`. Ignores headers and notes. */
fun parseVtt(text: String): List<Cue> {
    val timing = Regex("""^\s*((?:\d+:)?\d{1,2}:\d{2}\.\d{3})\s+-->\s+((?:\d+:)?\d{1,2}:\d{2}\.\d{3})""")
    val cues = mutableListOf<Cue>()
    val blocks = text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
    for (block in blocks) {
        val lines = block.lines().filter { it.isNotBlank() }
        val index = lines.indexOfFirst { timing.containsMatchIn(it) }
        if (index < 0) continue
        val match = timing.find(lines[index]) ?: continue
        val body = lines.drop(index + 1).joinToString(" ").trim()
        if (body.isNotEmpty()) {
            cues += Cue(toMillis(match.groupValues[1]), toMillis(match.groupValues[2]), body)
        }
    }
    return cues
}

/** The cue showing at [positionMillis], or null between cues. */
fun List<Cue>.at(positionMillis: Long): Cue? = firstOrNull { positionMillis >= it.startMillis && positionMillis < it.endMillis }

private fun toMillis(stamp: String): Long {
    val parts = stamp.split(":")
    val seconds = parts.last().toDouble()
    val minutes = parts.dropLast(1).lastOrNull()?.toLong() ?: 0
    val hours = if (parts.size == 3) parts.first().toLong() else 0
    return ((hours * 3600 + minutes * 60) * 1000) + (seconds * 1000).toLong()
}
