# English Word

一个基于 Kotlin 和 Jetpack Compose 的 Android 英语学习应用。项目内置离线词库，支持查词、生词本、学习队列、发音、语音输入和本地词库导入，适合做移动端英语词汇学习原型或继续扩展成完整学习工具。

## 功能

- 离线词典：内置 `ECDICT` 核心词库，可按英文、中文释义和英文释义检索。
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

应用设置会保存界面语言（简体中文 / English）、每日新词目标、学习顺序和翻译方向；设置在进程重启后仍会恢复。

## 数据来源

项目内置词库基于 ECDICT 数据整理，许可说明见：

- `app/src/main/assets/ECDICT_LICENSE.txt`

## 当前状态

这是一个可运行的离线英语学习 App，当前仍在持续迭代。查词、导入、生词本、学习队列、本地设置、双向词典查译和本地存储已经接入；OCR、在线 AI 翻译、账号同步等能力还没有接入，可以在后续版本继续扩展。
