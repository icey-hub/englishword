package com.codex.english.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object WordImporter {
  private val json = Json { ignoreUnknownKeys = true }

  private data class ParsedWords(
    val words: List<WordEntry>,
    val skipped: Int = 0,
  )

  fun parse(fileName: String?, content: String, source: String = "import"): Pair<List<WordEntry>, Int> {
    val trimmed = content.trim().removePrefix("\uFEFF")
    if (trimmed.isBlank()) return emptyList<WordEntry>() to 0
    val lower = fileName.orEmpty().lowercase()
    val parsed =
      runCatching {
        when {
          lower.endsWith(".json") || trimmed.startsWith("[") || trimmed.startsWith("{") -> parseJson(trimmed)
          lower.endsWith(".txt") -> parseTxt(trimmed)
          else -> parseCsv(trimmed)
        }
      }.getOrElse { return emptyList<WordEntry>() to 1 }
    val unique = linkedMapOf<String, WordEntry>()
    var skipped = parsed.skipped
    parsed.words.forEach { word ->
      val cleaned = word.cleaned()
      val normalized = cleaned.word.trim().lowercase()
      if (normalized.isBlank() || cleaned.translation.isBlank()) {
        skipped += 1
      } else if (unique.containsKey(normalized)) {
        skipped += 1
      } else {
        unique[normalized] = cleaned.copy(word = normalized, source = source)
      }
    }
    return unique.values.toList() to skipped
  }

  private fun parseJson(content: String): ParsedWords {
    val root = json.parseToJsonElement(content)
    val items = if (root is JsonArray) root.jsonArray else JsonArray(listOf(root))
    var skipped = 0
    val words = buildList {
      items.forEach { element ->
        val item = element as? JsonObject
        if (item == null) {
          skipped += 1
          return@forEach
        }
        add(
          WordEntry(
            word = item.first("word", "name", "key"),
            translation = item.first("translation", "trans", "chinese", "cn"),
            phonetic = item.first("phonetic", "phone", "ukphone", "usphone"),
            definition = item.first("definition", "definition_en", "english"),
            pos = item.first("pos", "partOfSpeech"),
            tag = item.first("tag", "tags", "book"),
            example = item.first("example", "sentence"),
          ),
        )
      }
    }
    return ParsedWords(words, skipped)
  }

  private fun parseTxt(content: String): ParsedWords {
    var skipped = 0
    val words =
      content.lineSequence().mapNotNull { raw ->
        val line = raw.trim()
        if (line.isBlank() || line.startsWith("#")) return@mapNotNull null
        val parts =
          when {
            line.contains('\t') -> line.split('\t', limit = 2)
            line.contains(" - ") -> line.split(" - ", limit = 2)
            line.contains(",") -> line.split(",", limit = 2)
            else -> line.split(Regex("\\s+"), limit = 2)
          }
        if (parts.size < 2) {
          skipped += 1
          null
        } else {
          WordEntry(word = parts[0], translation = parts[1])
        }
      }
      .toList()
    return ParsedWords(words, skipped)
  }

  private fun parseCsv(content: String): ParsedWords {
    val rows = readCsvRows(content).filter { row -> row.any { it.isNotBlank() } }
    if (rows.isEmpty()) return ParsedWords(emptyList())
    val header = rows.first().map { it.trim().removePrefix("\uFEFF").lowercase() }
    val hasHeader = header.any { it in setOf("word", "translation", "trans", "definition", "phonetic") }
    val dataRows = if (hasHeader) rows.drop(1) else rows
    fun indexOf(vararg names: String): Int? {
      names.forEach { name ->
        val index = header.indexOf(name)
        if (index >= 0) return index
      }
      return null
    }
    val wordIndex = if (hasHeader) indexOf("word", "name") ?: 0 else 0
    val transIndex = if (hasHeader) indexOf("translation", "trans", "chinese") ?: 3 else 1
    val phoneticIndex = if (hasHeader) indexOf("phonetic", "phone", "ukphone", "usphone") else null
    val definitionIndex = if (hasHeader) indexOf("definition", "definition_en", "english") else null
    val posIndex = if (hasHeader) indexOf("pos", "partofspeech") else null
    val tagIndex = if (hasHeader) indexOf("tag", "tags", "book") else null
    val exampleIndex = if (hasHeader) indexOf("example", "sentence") else null

    return ParsedWords(
      dataRows.map { columns ->
        WordEntry(
          word = columns.valueAt(wordIndex),
          translation = columns.valueAt(transIndex),
          phonetic = columns.valueAt(phoneticIndex),
          definition = columns.valueAt(definitionIndex),
          pos = columns.valueAt(posIndex),
          tag = columns.valueAt(tagIndex),
          example = columns.valueAt(exampleIndex),
        )
      },
    )
  }

  private fun readCsvRows(content: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val fields = mutableListOf<String>()
    val current = StringBuilder()
    var quoted = false
    var index = 0
    while (index < content.length) {
      val char = content[index]
      when {
        char == '"' && quoted && index + 1 < content.length && content[index + 1] == '"' -> {
          current.append('"')
          index += 1
        }
        char == '"' -> quoted = !quoted
        char == ',' && !quoted -> {
          fields += current.toString().trim()
          current.clear()
        }
        (char == '\n' || char == '\r') && !quoted -> {
          fields += current.toString().trim()
          current.clear()
          if (fields.any { it.isNotBlank() }) rows += fields.toList()
          fields.clear()
          if (char == '\r' && index + 1 < content.length && content[index + 1] == '\n') index += 1
        }
        else -> current.append(char)
      }
      index += 1
    }
    fields += current.toString().trim()
    require(!quoted) { "Unclosed quoted CSV field" }
    if (fields.any { it.isNotBlank() }) rows += fields.toList()
    return rows
  }

  private fun splitCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var quoted = false
    var index = 0
    while (index < line.length) {
      val char = line[index]
      when {
        char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
          current.append('"')
          index += 1
        }
        char == '"' -> quoted = !quoted
        char == ',' && !quoted -> {
          result += current.toString().trim()
          current.clear()
        }
        else -> current.append(char)
      }
      index += 1
    }
    result += current.toString().trim()
    return result
  }

  private fun JsonObject.first(vararg names: String): String {
    names.forEach { name ->
      val value = (get(name) as? JsonPrimitive)?.jsonPrimitive?.content.orEmpty()
      if (value.isNotBlank()) return value
    }
    return ""
  }

  private fun List<String>.valueAt(index: Int?): String =
    if (index != null && index in indices) get(index).trim() else ""

  private fun WordEntry.cleaned(): WordEntry =
    copy(
      word = cleanField(word),
      translation = cleanField(translation),
      phonetic = cleanField(phonetic),
      definition = cleanField(definition),
      pos = cleanField(pos),
      tag = tag
        .split(';', ',', '|', ' ', '\t', '\n')
        .map { it.trim().lowercase() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(";"),
      example = cleanField(example),
    )

  private fun cleanField(value: String): String =
    value
      .replace(Regex("<[^>]+>"), "")
      .replace(Regex("\\\\[rnt]"), " ")
      .replace('\uFFFD', ' ')
      .replace(Regex("[\\t\\r\\n ]+"), " ")
      .trim()
}
