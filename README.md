# English Word

一个基于 Kotlin 和 Jetpack Compose 的 Android 英语学习应用。界面固定使用简体中文；英文保留在单词、例句、发音与学习内容中，并支持中文释义、中文检索和英中/中英离线查译，适合 CET-6 与考研词汇学习。

## 功能

- 离线词典：内置 40,000 条 `ECDICT` 词条，可按英文、中文释义和英文释义检索。
- 考试词书：内置完整 CET-6、考研词书，并提供两者并集词书，便于按目标集中学习。
- 查词历史：自动记录最近查询，方便回到之前查过的单词。
- 生词本：把单词加入学习列表，支持筛选、排序和移除。
- 学习计划：支持顺序/随机学习队列、每日新词目标、复习统计和掌握状态标记。
- 复习打分：可将单词标记为“不认识”“模糊”“认识”，用于安排后续复习。
- 发音与语音输入：调用系统 TTS 和语音识别能力辅助听说练习。
- 词库导入：支持 CSV、TXT、JSON 格式导入自定义词库。
- 翻译/写作页：支持 English / 简体中文方向切换、交换语言、离线逐词查译、简单批改、同传记录和对话练习入口。
- 拍照入口：已接入相机预览权限流程，OCR 识别能力目前为后续版本预留。

## 技术栈

- Kotlin 2.3
- Android Gradle Plugin 9.0
- Jetpack Compose + Material 3
- AndroidX Lifecycle/ViewModel
- SQLiteOpenHelper 本地存储
- kotlinx.serialization JSON 解析
- JUnit 本地测试

## 项目结构

```text
.
├── app/
│   ├── src/main/assets/
│   │   ├── ecdict_core.csv
│   │   └── ECDICT_LICENSE.txt
│   ├── src/main/java/com/example/english/
│   │   ├── data/          # 词库、学习记录、导入解析和仓储层
│   │   ├── theme/         # Compose 主题
│   │   └── ui/main/       # 主界面和 ViewModel
│   └── src/test/          # 本地单元测试
├── gradle/                # Gradle wrapper 和版本目录
├── tools/                 # 内置词库的可复现生成与校验脚本
├── build.gradle.kts
└── settings.gradle.kts
```

## 运行要求

- Android Studio 或可用的 Android SDK
- JDK 17
- Android SDK 36
- Android 7.0 及以上设备或模拟器

## 构建与测试

Windows:

```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

macOS/Linux:

```bash
./gradlew test
./gradlew assembleDebug
```

Debug APK 生成位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 词库导入格式

CSV 推荐包含表头：

```csv
word,translation,phonetic,definition,pos,tag,example
innovation,创新；革新,/ˌɪnəˈveɪʃn/,a new idea method or device,n.,cet4;cet6,Innovation often begins with a small question.
```

TXT 支持常见的两列格式：

```text
innovation 创新；革新
sustainable - 可持续的
evaluate,评估；评价
```

JSON 支持对象或数组：

```json
[
  {
    "word": "innovation",
    "translation": "创新；革新",
    "phonetic": "/ˌɪnəˈveɪʃn/",
    "definition": "a new idea method or device",
    "pos": "n.",
    "tag": "cet4;cet6",
    "example": "Innovation often begins with a small question."
  }
]
```

## 权限说明

- `RECORD_AUDIO`：用于语音输入和跟读练习。
- `CAMERA`：用于拍照入口；当前版本尚未接入 OCR 识别。

应用设置会保存每日新词目标、学习顺序、词书选择和翻译方向；设置在进程重启后仍会恢复。界面固定使用简体中文，不提供界面语言切换入口。

## 数据来源

项目内置词库基于 ECDICT 数据整理，许可说明见：

- `app/src/main/assets/ECDICT_LICENSE.txt`

从官方 ECDICT `ecdict.csv` 重新生成或校验 40,000 词资产：

```powershell
python tools/build_ecdict_asset.py --source build/tmp/ecdict-source/ecdict.csv
python tools/build_ecdict_asset.py --check
```

生成器会保留当前资产中的既有词条，优先补齐所有受支持的考试标签，再按 Oxford、Collins、BNC/FRQ 高频信息补充同时具备中文释义、英文释义和音标的单词。官方完整 CSV 仅作为本地输入，不提交到仓库或打包进 APK。

## 当前状态

这是一个可运行的离线英语学习 App，当前仍在持续迭代。查词、导入、生词本、学习队列、本地设置、双向词典查译和本地存储已经接入；OCR、在线 AI 翻译、账号同步等能力还没有接入，可以在后续版本继续扩展。
