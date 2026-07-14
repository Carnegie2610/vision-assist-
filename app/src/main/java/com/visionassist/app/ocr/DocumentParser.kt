package com.visionassist.app.ocr

/**
 * Lightweight regex-based NLP templates that turn raw OCR text into a
 * conversational summary, per specs/function-2.md §3 ("Bypassing the Wall
 * of Text"). Tries the medicine-bottle template first, then the menu
 * template; falls back to the raw OCR text if neither template matches
 * (see plan step 19).
 */
object DocumentParser {

    private val dosageRegex = Regex("""(\d+)\s*mg""", RegexOption.IGNORE_CASE)
    private val instructionRegex = Regex("""Take\s+(\d+)[^.\n]*""", RegexOption.IGNORE_CASE)
    // First capitalized word/phrase on its own line before a dosage line is
    // treated as the medicine name — a simple heuristic, not true NER.
    private val medicineNameRegex = Regex("""^[A-Z][A-Za-z\- ]{2,30}$""", RegexOption.MULTILINE)

    // Menu lines: "Item Name .... $12" or "Item Name    12" — captures the
    // item name and a trailing price, ignoring dotted/spaced filler.
    private val menuLineRegex = Regex(
        """^(.+?)[\s.]{2,}\$?(\d+(?:\.\d{2})?)\s*$"""
    )

    data class ParseResult(val summary: String, val matchedTemplate: Template)

    enum class Template { MEDICINE, MENU, RAW }

    fun parse(rawText: String): ParseResult {
        parseMedicine(rawText)?.let { return ParseResult(it, Template.MEDICINE) }
        parseMenu(rawText)?.let { return ParseResult(it, Template.MENU) }
        return ParseResult(rawText.trim(), Template.RAW)
    }

    private fun parseMedicine(rawText: String): String? {
        val dosageMatch = dosageRegex.find(rawText) ?: return null
        val instructionMatch = instructionRegex.find(rawText)
        val name = medicineNameRegex.find(rawText)?.value?.trim()

        val namePart = if (name != null) "This is $name, ${dosageMatch.value}." else
            "This medication is ${dosageMatch.value}."
        val instructionPart = if (instructionMatch != null) {
            " Instruction reads: ${instructionMatch.value.trim()}."
        } else ""

        return (namePart + instructionPart).trim()
    }

    private fun parseMenu(rawText: String): String? {
        val lines = rawText.lines()
        val items = lines.mapNotNull { line ->
            menuLineRegex.find(line.trim())?.let { m ->
                val name = m.groupValues[1].trim().trimEnd('.', ' ')
                val price = m.groupValues[2]
                if (name.isNotBlank()) "$name is $price dollars" else null
            }
        }
        if (items.size < 2) return null // require at least 2 matched lines to be confident this is a menu
        return items.joinToString(", ") + "."
    }
}
