package com.dudoziworkshop.dzlog.domain.project

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun shutterDay(time: Long): String =
    SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(time))

// The title is editable and user-created projects may also have date-like names.
internal val CaptureProject.isDaily: Boolean get() = id.startsWith("daily:")

internal fun List<CaptureProject>.openProjects(selectionMode: Boolean) =
    filter { it.isActive && (!selectionMode || !it.isDaily) }

// UUID prevents deleted project records from resurfacing on the same day.
internal fun CaptureProjectRegistry.dailyTarget(day: String, time: Long, nonce: String): CaptureProject {
    val prefix = "daily:$day:"
    return projects.firstOrNull { it.isActive && it.id.startsWith(prefix) }
        ?: CaptureProject(prefix + nonce, day, time, lastTemplateId = generalLastTemplateId)
}

internal data class WorkShot(val uri: String, val name: String, val time: Long, val counter: Int?)
internal data class ProjectWork(
    val title: String, val latest: WorkShot, val count: Int, val ranges: String, val gaps: String,
)

private val suffix = Regex("""_(\d+)(?: \(\d+\))?$""")

private fun WorkShot.token(): MatchResult? = counter?.let { expected ->
    suffix.find(name.substringBeforeLast('.'))?.takeIf { it.groupValues[1].toIntOrNull() == expected }
}

internal fun WorkShot.groupName(): String {
    val stem = name.substringBeforeLast('.')
    return token()?.let { stem.take(it.range.first).ifBlank { stem } } ?: stem
}

internal fun projectWork(shots: List<WorkShot>): List<ProjectWork> =
    shots.groupBy { it.groupName() }.map { (title, rows) ->
        val tokens = rows.mapNotNull { it.token()?.groupValues?.get(1) }
        val width = tokens.maxOfOrNull { it.length } ?: 1
        val numbers = tokens.map { it.toInt() }.toSortedSet()
        val ranges = mutableListOf<String>()
        val gaps = mutableListOf<String>()
        fun segment(start: Int, end: Int): String {
            val first = start.toString().padStart(width, '0')
            return if (start == end) first else first + "–" + end.toString().padStart(width, '0')
        }
        if (numbers.isNotEmpty()) {
            var start = numbers.first()
            var last = start
            for (value in numbers) {
                if (value - last > 1) {
                    ranges += segment(start, last)
                    gaps += segment(last + 1, value - 1)
                    start = value
                }
                last = value
            }
            ranges += segment(start, last)
        }
        ProjectWork(title, rows.maxBy { it.time }, rows.size, ranges.joinToString(), gaps.joinToString())
    }
