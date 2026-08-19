package com.codex.english.data

object WordBookCatalog {
  const val ALL_ID = "all"
  const val CORE_ID = "ecdict.core"
  const val IMPORT_PREFIX = "user."

  val builtins: List<WordBook> =
    listOf(
      WordBook(ALL_ID, "全部词库", "All words", "内置词库与已导入词条", "Bundled and imported words"),
      WordBook(CORE_ID, "ECDICT 核心词库", "ECDICT core", "随应用内置的 20,000 条词条", "The 20,000 bundled ECDICT entries"),
      WordBook("ecdict.zk", "中考", "Zhongkao", "ECDICT 标签为 zk", "ECDICT tag: zk"),
      WordBook("ecdict.gk", "高考", "Gaokao", "ECDICT 标签为 gk", "ECDICT tag: gk"),
      WordBook("ecdict.cet4", "大学英语四级", "CET-4", "ECDICT 标签为 cet4", "ECDICT tag: cet4"),
      WordBook("ecdict.cet6", "大学英语六级", "CET-6", "ECDICT 标签为 cet6", "ECDICT tag: cet6"),
      WordBook("ecdict.ky", "考研", "Postgraduate entrance exam", "ECDICT 标签为 ky", "ECDICT tag: ky"),
      WordBook("ecdict.toefl", "托福", "TOEFL", "ECDICT 标签为 toefl", "ECDICT tag: toefl"),
      WordBook("ecdict.ielts", "雅思", "IELTS", "ECDICT 标签为 ielts", "ECDICT tag: ielts"),
      WordBook("ecdict.gre", "GRE", "GRE", "ECDICT 标签为 gre", "ECDICT tag: gre"),
    )

  private val tagToBookId =
    mapOf(
      "cet4" to "ecdict.cet4",
      "cet6" to "ecdict.cet6",
      "ielts" to "ecdict.ielts",
      "toefl" to "ecdict.toefl",
      "ky" to "ecdict.ky",
      "gre" to "ecdict.gre",
      "gk" to "ecdict.gk",
      "zk" to "ecdict.zk",
    )

  fun bookIdsFor(entry: WordEntry): Set<String> =
    buildSet {
      add(ALL_ID)
      if (entry.source == "ecdict" || entry.source == "builtin" || entry.source == "curated") {
        add(CORE_ID)
        entry.tag
          .lowercase()
          .split(';', ',', '|', ' ', '\t', '\n')
          .map(String::trim)
          .mapNotNull(tagToBookId::get)
          .forEach(::add)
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
