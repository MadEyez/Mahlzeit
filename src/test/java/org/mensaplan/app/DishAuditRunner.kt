package org.mensaplan.app

import java.io.File
import org.junit.Test

/**
 * Opt-in offline audit runner for local KVP evaluations.
 * Inactive during normal `./gradlew check` and F-Droid builds unless
 * `-DdishAudit.input=<path>` and `-DdishAudit.output=<path>` are set.
 */
class DishAuditRunner {
    @Test fun runAuditIfConfigured() {
        val inputPath = System.getProperty("dishAudit.input") ?: return
        val outputPath = System.getProperty("dishAudit.output") ?: return
        val catalogPath = System.getProperty("dishAudit.catalog")

        val input = File(inputPath)
        require(input.isFile) { "Audit corpus not found: $inputPath" }
        val output = File(outputPath)
        output.parentFile?.mkdirs()

        if (catalogPath != null) {
            val catalogFile = File(catalogPath)
            catalogFile.parentFile?.mkdirs()
            val categoryByIcon = buildMap {
                for ((category, icons) in categories) {
                    for (icon in icons) put(icon, category)
                }
            }
            catalogFile.bufferedWriter(Charsets.UTF_8).use { w ->
                w.appendLine("key\tlabel\tcategory\tdrawable")
                for ((key, pair) in illustrations) {
                    val category = categoryByIcon[key].orEmpty()
                    w.appendLine("$key\t${pair.second}\t$category\tdish_$key.webp")
                }
            }
        }

        output.bufferedWriter(Charsets.UTF_8).use { out ->
            out.appendLine("source\tregion\tlabels\ttitle\ticon\tkind\tconfidence\tlabel_conflict\tcandidates")
            input.useLines(Charsets.UTF_8) { lines ->
                for (raw in lines) {
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) continue
                    val parts = line.split('\t')
                    val (source, region, labelsRaw, titleRaw) = when {
                        parts.size >= 4 -> listOf(parts[0], parts[1], parts[2], parts[3])
                        parts.size == 2 -> listOf("local", "Unbekannt", "", parts[1])
                        else -> listOf("local", "Unbekannt", "", parts[0])
                    }
                    val decoratedTitle = if (labelsRaw.isNotBlank() && !titleRaw.contains("«") && !titleRaw.contains("<<")) {
                        "$titleRaw «$labelsRaw»"
                    } else {
                        titleRaw
                    }
                    val meal = Meal("2026-01-01", "MENU_1", decoratedTitle, false)
                    val match = meal.dishMatch
                    val kind = when {
                        match.icon == "plate" -> "plate"
                        match.icon in illustrations -> "3d"
                        else -> "emoji"
                    }
                    val candidates = match.candidates.joinToString("|") { "${it.icon}:${it.score}(${it.source})" }
                    val cleanTitle = titleRaw.replace('\t', ' ')
                    out.appendLine("$source\t$region\t$labelsRaw\t$cleanTitle\t${match.icon}\t$kind\t${match.confidence}\t${match.labelConflict}\t$candidates")
                }
            }
        }
    }
}
