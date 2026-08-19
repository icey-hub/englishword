package com.codex.english.data

import java.util.Calendar

object EnglishQuotes {
  private val quotes =
    listOf(
      DailyQuote("", "Eventually, all things merge into one, and a river runs through it.", "最终，所有的事物都将融为一体，而一条河流贯穿而过。"),
      DailyQuote("", "The secret of getting ahead is getting started.", "取得进步的秘诀，就是开始行动。"),
      DailyQuote("", "A little progress each day adds up to big results.", "每天一点点进步，最终会带来巨大的成果。"),
      DailyQuote("", "Practice is the quiet engine behind confidence.", "练习是自信背后那台安静运转的引擎。"),
      DailyQuote("", "Clear goals turn study time into visible progress.", "清晰的目标会把学习时间变成看得见的进步。"),
      DailyQuote("", "Curiosity makes difficult words worth remembering.", "好奇心会让难记的单词变得值得记住。"),
      DailyQuote("", "Speak the sentence once more, a little more clearly.", "把这句话再说一遍，这次更清晰一些。"),
    )

  fun today(calendar: Calendar = Calendar.getInstance()): DailyQuote =
    quotes[(calendar.get(Calendar.DAY_OF_YEAR) - 1) % quotes.size]
}
