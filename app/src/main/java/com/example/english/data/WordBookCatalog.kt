package com.codex.english.data

object WordBookCatalog {
  const val ALL_ID = "all"
  const val CORE_ID = "ecdict.core"
  const val CET6_ID = "ecdict.cet6"
  const val POSTGRADUATE_ID = "ecdict.ky"
  const val CET6_POSTGRADUATE_ID = "ecdict.cet6_ky"
  const val IMPORT_PREFIX = "user."

  val builtins: List<WordBook> =
    listOf(
      WordBook(
        CET6_POSTGRADUATE_ID,
        "六级 + 考研",
        "CET-6 & Postgraduate",
        "CET-6 与考研标签的完整并集",
        "The complete union of CET-6 and postgraduate exam entries",
      ),
      WordBook(CET6_ID, "大学英语六级", "CET-6", "ECDICT 标签为 cet6", "Complete ECDICT cet6 vocabulary"),
      WordBook(POSTGRADUATE_ID, "考研", "Postgraduate Entrance Exam", "ECDICT 标签为 ky", "Complete ECDICT ky vocabulary"),
      WordBook(CORE_ID, "ECDICT 核心词库", "ECDICT core", "随应用内置的 40,000 条词条", "The 40,000 bundled ECDICT entries"),
      WordBook(ALL_ID, "全部词库", "All words", "内置词库与已导入词条", "Bundled and imported words"),
      WordBook("ecdict.cet4", "大学英语四级", "CET-4", "ECDICT 标签为 cet4", "ECDICT tag: cet4"),
      WordBook("ecdict.gk", "高考", "Gaokao", "ECDICT 标签为 gk", "ECDICT tag: gk"),
      WordBook("ecdict.zk", "中考", "Zhongkao", "ECDICT 标签为 zk", "ECDICT tag: zk"),
      WordBook("ecdict.toefl", "托福", "TOEFL", "ECDICT 标签为 toefl", "ECDICT tag: toefl"),
      WordBook("ecdict.ielts", "雅思", "IELTS", "ECDICT 标签为 ielts", "ECDICT tag: ielts"),
      WordBook("ecdict.gre", "GRE", "GRE", "ECDICT 标签为 gre", "ECDICT tag: gre"),
    )

  private val tagToBookId =
    mapOf(
      "cet4" to "ecdict.cet4",
      "cet6" to CET6_ID,
      "ielts" to "ecdict.ielts",
      "toefl" to "ecdict.toefl",
      "ky" to POSTGRADUATE_ID,
      "gre" to "ecdict.gre",
      "gk" to "ecdict.gk",
      "zk" to "ecdict.zk",
    )

  fun bookIdsFor(entry: WordEntry): Set<String> =
    buildSet {
      add(ALL_ID)
      if (entry.source == "ecdict" || entry.source == "builtin" || entry.source == "curated") {
        add(CORE_ID)
        val matchedBookIds =
          entry.tag
          .lowercase()
          .split(';', ',', '|', ' ', '\t', '\n')
          .map(String::trim)
          .mapNotNull(tagToBookId::get)
          .toSet()
        addAll(matchedBookIds)
        if (CET6_ID in matchedBookIds || POSTGRADUATE_ID in matchedBookIds) {
          add(CET6_POSTGRADUATE_ID)
        }
      }
    }

  fun customImportBook(fileName: String?, idOverride: String? = null): WordBook {
    val label = fileName.orEmpty().substringAfterLast('/').substringAfterLast('\\').ifBlank { "imported" }
    val safeId = idOverride?.takeIf { it.startsWith(IMPORT_PREFIX) } ?: "$IMPORT_PREFIX${java.util.UUID.randomUUID()}"
    return WordBook(
      id = safeId,
      nameZh = "导入：$label",
      nameEn = "Imported: $label",
      descriptionZh = "来自本地文件的词条",
      descriptionEn = "Words imported from a local file",
      isBuiltin = false,
    )
  }
}
