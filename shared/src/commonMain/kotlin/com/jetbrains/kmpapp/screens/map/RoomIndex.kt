package com.jetbrains.kmpapp.screens.map

/** Built from the same SVGs as the WebView. A room can have several labels or span floors. */
internal object RoomIndex {
    private val campusSuffix = Regex("""(.+?)\s*\(([^()]+)\)""")
    private val code = Regex("""(?:[А-ЯЁ]{1,3}-\d+|[А-ЯЁ]?\d{2,4})(?:[-./]\d+)*(?:-?[А-ЯЁ])?""")
    private val prefix = Regex("""^([А-ЯЁ])-(?=\d)""")
    private val suffix = Regex("""-(?=[А-ЯЁ]$)""")
    private const val aliases = "ABCEHKMOPTX"
    private const val letters = "АВСЕНКМОРТХ"

    private fun normalize(text: String): String = buildString {
        for (c in text.uppercase()) when {
            c.isWhitespace() -> continue
            c in "‑‐‒–—−" -> append('-')
            c in aliases -> append(letters[aliases.indexOf(c)])
            else -> append(c)
        }
    }

    private fun roomKey(value: String): String? {
        val normalized = normalize(value)
        if (!code.matches(normalized)) return null
        return normalized.replace(prefix, "$1").replace(suffix, "")
    }

    private val index by lazy {
        val entries = mutableMapOf<String, MutableList<RoomDestination>>()
        for (row in FLOOR_LABELS.lineSequence()) {
            val fields = row.split('|')
            val campus = CAMPUSES.first { it.id == fields[0] }
            val floor = fields[1].toInt()
            val positions = mutableMapOf<String, MutableList<Int>>()
            for (field in 2 until fields.size) {
                val label = fields[field]
                if (label.isNotEmpty()) {
                    for (name in label.split(',')) {
                        val key = roomKey(name) ?: continue
                        positions.getOrPut(key) { mutableListOf() }.add(field - 2)
                    }
                }
            }
            positions.forEach { (key, labels) ->
                entries.getOrPut(key) { mutableListOf() }.add(RoomDestination(campus, floor, labels))
            }
        }
        entries
    }

    fun find(room: String): List<RoomDestination> {
        val name = room.trim()
        val match = campusSuffix.matchEntire(name)
        val key = roomKey(match?.groupValues?.get(1) ?: name) ?: return emptyList()
        val options = index[key].orEmpty()
        if (match == null) return options
        val campus = normalize(match.groupValues[2]).replace("-", "")
        return options.filter { it.campus.shortName.replace("-", "") == campus }
    }
}
