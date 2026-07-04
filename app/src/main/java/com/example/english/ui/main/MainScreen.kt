package com.codex.english.ui.main

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardVoice
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codex.english.data.EnglishRepository
import com.codex.english.data.EnglishStore
import com.codex.english.data.StudyGrade
import com.codex.english.data.StudyOrderMode
import com.codex.english.data.StudyStatus
import com.codex.english.data.WordWithStudy
import com.codex.english.theme.EnglishTheme
import java.util.Locale

private val Blue = Color(0xFF1E90FF)
private val Background = Color.Black
private val SurfaceA = Color(0xFF171717)
private val SurfaceB = Color(0xFF222222)
private val Line = Color(0xFF2A2A2A)
private val TextPrimary = Color(0xFFEDEDED)
private val TextSecondary = Color(0xFF8D8D94)

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val viewModel: MainScreenViewModel =
    viewModel(
      factory =
        MainScreenViewModelFactory(
          EnglishRepository(EnglishStore.get(context)),
          remember(context) {
            runCatching {
              context.assets.open("ecdict_core.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrNull()
          },
        ),
    )
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val speechTools = rememberSpeechTools(
    onResult = { text ->
      viewModel.acceptSpeechResult(text)
    },
    onMessage = viewModel::showMessage,
  )
  MainScreenContent(
    state = state,
    actions = MainActions(
      onSelectTab = viewModel::selectTab,
      onDictionaryQuery = viewModel::updateDictionaryQuery,
      onDictionarySubmit = viewModel::submitDictionaryQuery,
      onHomeFeature = viewModel::selectHomeFeature,
      onTranslationMode = viewModel::selectTranslationMode,
      onRunTranslation = viewModel::runTranslationAction,
      onTranslationText = viewModel::updateTranslationText,
      onNotebookFilter = viewModel::updateNotebookFilter,
      onToggleNotebookSort = viewModel::toggleNotebookSort,
      onStudyPanel = viewModel::selectStudyPanel,
      onStudyOrderMode = viewModel::selectStudyOrderMode,
      onStartStudy = viewModel::startStudy,
      onChangeDailyGoal = viewModel::changeDailyGoal,
      onResetDailyGoal = viewModel::resetDailyGoal,
      onOpenWord = viewModel::openWord,
      onUseHistory = viewModel::useHistory,
      onClearHistory = viewModel::clearHistory,
      onAddNotebook = viewModel::addToNotebook,
      onIgnoreWord = viewModel::ignoreWord,
      onGrade = viewModel::grade,
      onImport = viewModel::importWords,
      onImportSample = viewModel::importSampleWords,
      onCameraCaptured = viewModel::noteCameraCaptured,
      onDismissSnackbar = viewModel::dismissSnackbar,
      onSpeak = speechTools.speak,
      onListen = speechTools.listen,
      onCamera = { speechTools.message("OCR 会在后续版本接入；当前先保留拍照入口") },
      onMessage = speechTools.message,
    ),
    modifier = modifier,
  )
}

data class MainActions(
  val onSelectTab: (AppTab) -> Unit,
  val onDictionaryQuery: (String) -> Unit,
  val onDictionarySubmit: () -> Unit,
  val onHomeFeature: (HomeFeature) -> Unit,
  val onTranslationMode: (TranslationMode) -> Unit,
  val onRunTranslation: () -> Unit,
  val onTranslationText: (String) -> Unit,
  val onNotebookFilter: (String) -> Unit,
  val onToggleNotebookSort: () -> Unit,
  val onStudyPanel: (StudyPanel) -> Unit,
  val onStudyOrderMode: (StudyOrderMode) -> Unit,
  val onStartStudy: () -> Unit,
  val onChangeDailyGoal: (Int) -> Unit,
  val onResetDailyGoal: () -> Unit,
  val onOpenWord: (String) -> Unit,
  val onUseHistory: (String) -> Unit,
  val onClearHistory: () -> Unit,
  val onAddNotebook: (String) -> Unit,
  val onIgnoreWord: (String) -> Unit,
  val onGrade: (String, StudyGrade) -> Unit,
  val onImport: (String?, String) -> Unit,
  val onImportSample: () -> Unit,
  val onCameraCaptured: (Boolean) -> Unit,
  val onDismissSnackbar: () -> Unit,
  val onSpeak: (String, Float) -> Unit,
  val onListen: () -> Unit,
  val onCamera: () -> Unit,
  val onMessage: (String) -> Unit,
)

@Composable
fun MainScreenContent(state: MainUiState, actions: MainActions, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        }
          .onSuccess { content -> actions.onImport(uri.lastPathSegment, content) }
          .onFailure { actions.onMessage("导入失败：${it.message ?: "无法读取文件"}") }
      }
    }
  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
      actions.onCameraCaptured(bitmap != null)
    }
  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        runCatching { cameraLauncher.launch(null) }.onFailure { actions.onMessage("当前设备没有可用相机") }
      } else {
        actions.onMessage("需要相机权限才能拍照查词")
      }
    }
  val pageActions =
    actions.copy(
      onCamera = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
          runCatching { cameraLauncher.launch(null) }.onFailure { actions.onMessage("当前设备没有可用相机") }
        } else {
          cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
      },
    )

  LaunchedEffect(state.snackbar) {
    state.snackbar?.let {
      snackbarHostState.showSnackbar(it)
      actions.onDismissSnackbar()
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize().background(Background),
    contentWindowInsets = WindowInsets(0.dp),
    containerColor = Background,
    snackbarHost = {
      androidx.compose.material3.SnackbarHost(snackbarHostState) { data ->
        Snackbar(containerColor = SurfaceB, contentColor = TextPrimary, snackbarData = data)
      }
    },
    bottomBar = { BottomNav(state.selectedTab, actions.onSelectTab) },
  ) { padding ->
    Box(Modifier.fillMaxSize().padding(padding).background(Background).statusBarsPadding().imePadding()) {
      if (!state.initialized) {
        CircularProgressIndicator(Modifier.align(Alignment.Center), color = Blue)
      } else {
        when (state.selectedTab) {
          AppTab.Dictionary ->
            DictionaryPage(
              state = state,
              actions = pageActions,
              onImportClick = { importLauncher.launch(arrayOf("text/*", "application/json", "text/comma-separated-values")) },
            )
          AppTab.Translate -> TranslatePage(state, pageActions, onImportClick = { importLauncher.launch(arrayOf("text/*", "application/json", "text/comma-separated-values")) })
          AppTab.Notebook ->
            NotebookPage(
              state = state,
              actions = pageActions,
              onImportClick = { importLauncher.launch(arrayOf("text/*", "application/json", "text/comma-separated-values")) },
            )
          AppTab.Study -> StudyPage(state, pageActions)
          AppTab.Mine -> MinePage(state, pageActions, onImportClick = { importLauncher.launch(arrayOf("text/*", "application/json", "text/comma-separated-values")) })
        }
      }
    }
  }
}

@Composable
private fun DictionaryPage(state: MainUiState, actions: MainActions, onImportClick: () -> Unit) {
  val focusManager = LocalFocusManager.current
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.Sort, contentDescription = "菜单", tint = Blue, modifier = Modifier.size(34.dp))
        SearchField(
          value = state.dictionaryQuery,
          onValueChange = actions.onDictionaryQuery,
          placeholder = "请输入需要查找的内容",
          modifier = Modifier.weight(1f),
          onSearch = actions.onDictionarySubmit,
          trailing = {
            Row {
              IconButton(
                onClick = {
                  actions.onDictionarySubmit()
                  focusManager.clearFocus()
                },
              ) {
                Icon(Icons.Rounded.Search, contentDescription = "查询", tint = Blue)
              }
              IconButton(onClick = actions.onListen) {
                Icon(Icons.Rounded.KeyboardVoice, contentDescription = "语音输入", tint = Blue)
              }
            }
          },
        )
        IconButton(onClick = actions.onCamera) {
          Icon(Icons.Rounded.CameraAlt, contentDescription = "拍照查词", tint = Blue, modifier = Modifier.size(30.dp))
        }
      }
    }
    if (state.dictionaryQuery.isBlank()) {
      item {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          HomeFeature.entries.forEach { feature ->
            TabLabel(feature.label, state.homeFeature == feature) { actions.onHomeFeature(feature) }
          }
        }
      }
      item { HomeFeatureCard(state, actions) }
      item {
        QuickLookupGrid(actions)
      }
    } else {
      item {
        Text("查询结果", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
      }
      if (state.searchResults.isEmpty()) {
        item {
          DarkPanel {
            EmptyHint("离线词库暂未找到「${state.dictionaryQuery.trim()}」。")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              PillButton("导入词库", dark = false, onClick = onImportClick)
              PillButton("导入示例", dark = true, onClick = actions.onImportSample)
            }
          }
        }
      } else {
        items(state.searchResults, key = { it.word }) { word ->
          WordResultCard(word = word, actions = actions)
        }
      }
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          PillButton("提交查询", dark = true, onClick = actions.onDictionarySubmit)
          PillButton("开始学习", dark = false, onClick = actions.onStartStudy)
        }
      }
    }
    item {
      Divider(color = Line)
      Spacer(Modifier.height(12.dp))
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("搜索历史", color = TextSecondary, fontSize = 18.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = actions.onClearHistory) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "清空历史", tint = TextSecondary)
        }
      }
    }
    if (state.history.isEmpty()) {
      item { EmptyHint("查过的单词会显示在这里") }
    } else {
      items(state.history, key = { it }) { item ->
        Row(
          Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { actions.onUseHistory(item) }.padding(vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(12.dp))
          Text(item, color = TextPrimary, fontSize = 17.sp)
        }
      }
    }
    item {
      ImportStrip(onImportClick)
    }
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton("导入示例词库", dark = true, onClick = actions.onImportSample)
        PillButton("开始学习", dark = false, onClick = actions.onStartStudy)
      }
    }
    item {
      Text(
        state.lastImportMessage,
        color = TextSecondary,
        fontSize = 14.sp,
        lineHeight = 21.sp,
      )
    }
  }
}

@Composable
private fun HomeFeatureCard(state: MainUiState, actions: MainActions) {
  val sentence = "Eventually, all things merge into one, and a river runs through it."
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(state.quoteDate, color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    when (state.homeFeature) {
      HomeFeature.Sentence -> {
        Text(sentence, color = TextPrimary, fontSize = 23.sp, lineHeight = 33.sp)
        Text("最终，所有的事物都将融为一体，而一条河流贯穿而过。", color = TextSecondary, fontSize = 18.sp, lineHeight = 27.sp)
      }
      HomeFeature.Listening -> {
        DarkPanel {
          Text("听力练习", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
          Spacer(Modifier.height(8.dp))
          Text(sentence, color = TextSecondary, fontSize = 17.sp, lineHeight = 25.sp)
          Spacer(Modifier.height(12.dp))
          Text("先听常速，再听慢速，最后点击跟读录入你的发音。", color = TextSecondary, fontSize = 15.sp)
        }
      }
      HomeFeature.Dubbing -> {
        DarkPanel {
          Text("配音练习", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
          Spacer(Modifier.height(8.dp))
          Text("Eventually, all things merge into one...", color = TextSecondary, fontSize = 17.sp)
          Spacer(Modifier.height(12.dp))
          Button(onClick = actions.onListen, colors = ButtonDefaults.buttonColors(containerColor = Blue), shape = RoundedCornerShape(28.dp)) {
            Text("开始配音")
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
      AudioAction("常速", Icons.AutoMirrored.Rounded.VolumeUp) { actions.onSpeak(sentence, 1.0f) }
      VerticalDividerMini()
      AudioAction("慢速", Icons.AutoMirrored.Rounded.VolumeUp) { actions.onSpeak(sentence, 0.62f) }
      VerticalDividerMini()
      AudioAction("跟读", Icons.Rounded.KeyboardVoice, actions.onListen)
    }
  }
}

@Composable
private fun QuickLookupGrid(actions: MainActions) {
  val words = listOf("derive", "eventually", "merge", "practice")
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text("快捷查词", color = TextSecondary, fontSize = 17.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      words.forEach { word ->
        OutlinedButton(
          onClick = {
            actions.onOpenWord(word)
          },
          colors = outlineButtonColors(),
          modifier = Modifier.weight(1f),
        ) {
          Text(word, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
        }
      }
    }
  }
}

@Composable
private fun TranslatePage(state: MainUiState, actions: MainActions, onImportClick: () -> Unit) {
  Column(
    Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 22.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      TranslationMode.entries.forEach { mode ->
        val active = state.translationMode == mode
        Column(
          Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { actions.onTranslationMode(mode) }.padding(vertical = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(mode.label, color = if (active) TextPrimary else TextSecondary, fontSize = 23.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
          if (active) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.size(8.dp).clip(CircleShape).background(TextPrimary))
          }
        }
      }
      IconButton(onClick = onImportClick) {
        Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = TextPrimary)
      }
    }
    Row(
      Modifier.clip(RoundedCornerShape(8.dp)).clickable { actions.onMessage("v1 固定 English → 简体中文；导入词库后匹配会更丰富") }.padding(vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Text("English", color = TextPrimary, fontSize = 22.sp)
      Icon(Icons.Rounded.SwapHoriz, contentDescription = "切换语言", tint = TextPrimary)
      Text("简体中文", color = TextPrimary, fontSize = 22.sp)
    }
    Divider(color = Line)
    TextField(
      value = state.translationText,
      onValueChange = actions.onTranslationText,
      modifier = Modifier.fillMaxWidth().height(210.dp),
      placeholder = { Text("请输入需要查找的内容", color = TextSecondary, fontSize = 21.sp) },
      colors = textFieldColors(),
      textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary, fontSize = 20.sp, lineHeight = 30.sp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      PillButton("发音", dark = true) { actions.onSpeak(state.translationText.ifBlank { "Please enter something to pronounce." }, 1.0f) }
      Spacer(Modifier.width(12.dp))
      PillButton(state.translationMode.label, dark = true) { actions.onRunTranslation() }
    }
    if (state.translationOutput.isNotBlank()) {
      DarkPanel {
        Text("结果", color = Blue, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Text(state.translationOutput, color = TextPrimary, fontSize = 17.sp, lineHeight = 26.sp)
      }
    }
    Divider(color = Line)
    Spacer(Modifier.weight(1f))
    Button(
      onClick = {
        if (state.translationMode == TranslationMode.Simultaneous) {
          actions.onMessage("开始同传：请说英文，识别后会自动生成离线词典结果")
        }
        actions.onListen()
      },
      modifier = Modifier.align(Alignment.CenterHorizontally).width(260.dp).height(64.dp),
      shape = RoundedCornerShape(36.dp),
      colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
    ) {
      Text(if (state.translationMode == TranslationMode.Simultaneous) "开始同传" else "点击录音", fontSize = 22.sp)
    }
  }
}

@Composable
private fun NotebookPage(state: MainUiState, actions: MainActions, onImportClick: () -> Unit) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("所有生词本⌄", color = TextPrimary, fontSize = 27.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onImportClick) { Icon(Icons.Rounded.FileUpload, contentDescription = "导入词库", tint = TextPrimary) }
        IconButton(onClick = actions.onToggleNotebookSort) {
          Icon(Icons.Rounded.MoreVert, contentDescription = "排序", tint = TextPrimary)
        }
      }
    }
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          if (state.notebookNewestFirst) "排序：最近添加" else "排序：A-Z",
          color = TextSecondary,
          fontSize = 15.sp,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = actions.onToggleNotebookSort) {
          Icon(Icons.Rounded.Sort, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("切换排序", color = Blue)
        }
      }
    }
    item {
      SearchField(
        value = state.notebookFilter,
        onValueChange = actions.onNotebookFilter,
        placeholder = "筛选当前列表中的单词",
        leading = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
      )
    }
    if (state.notebook.isEmpty()) {
      item {
        DarkPanel {
          EmptyHint("生词本还没有单词。查词后点加入，或直接导入词库。")
          Spacer(Modifier.height(12.dp))
          PillButton("导入词库", dark = false, onClick = onImportClick)
        }
      }
    } else {
      item { DateHeader("2024-09-29 (${state.notebook.size})") }
      items(state.notebook, key = { it.word }) { word ->
        NotebookRow(word = word, actions = actions)
      }
    }
  }
}

@Composable
private fun StudyPage(state: MainUiState, actions: MainActions) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("学习", color = TextPrimary, fontSize = 28.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = { actions.onStudyPanel(StudyPanel.Settings) }) {
          Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = TextPrimary)
        }
      }
    }
    item { StudyPlanCard(state, actions) }
    item { Text("学习进度", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold) }
    item {
      DarkPanel {
        MenuLine(Icons.Rounded.Article, "单词列表", "查看今日队列 ${state.studyQueue.size} / ${state.dailyNewGoal} 个") { actions.onStudyPanel(StudyPanel.WordList) }
        Divider(color = Line)
        MenuLine(Icons.Rounded.BarChart, "进度统计", "掌握 ${state.stats.mastered} 个，学习中 ${state.stats.learning} 个") { actions.onStudyPanel(StudyPanel.Stats) }
        Divider(color = Line)
        MenuLine(Icons.Rounded.Settings, "学习设置", "每日新词 ${state.dailyNewGoal}，${studyOrderLabel(state.studyOrderMode)}，简单间隔复习") { actions.onStudyPanel(StudyPanel.Settings) }
      }
    }
    item {
      StudyPanelContent(state, actions)
    }
    if (state.studyPanel == StudyPanel.Session) {
      if (state.studyQueue.isEmpty()) {
        item { EmptyHint("当前没有待学单词，导入词库后会自动生成学习队列。") }
      } else {
        items(state.studyQueue, key = { it.word }) { word ->
          StudyWordCard(word, actions)
        }
      }
    }
    item { Text("英语活动", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold) }
  }
}

@Composable
private fun MinePage(state: MainUiState, actions: MainActions, onImportClick: () -> Unit) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item { Text("我的", color = TextPrimary, fontSize = 28.sp) }
    item {
      DarkPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(62.dp).clip(CircleShape).background(Blue.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = Blue, modifier = Modifier.size(34.dp))
          }
          Spacer(Modifier.width(16.dp))
          Column(Modifier.weight(1f)) {
            Text("English Learner", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text("离线词库 · 每日计划 · 生词复习", color = TextSecondary, fontSize = 15.sp)
          }
        }
      }
    }
    item {
      DarkPanel {
        MenuLine(Icons.Rounded.FileUpload, "导入词库", "CSV / TXT / JSON", onImportClick)
        Divider(color = Line)
        MenuLine(Icons.Rounded.Add, "导入示例词库", "无需准备文件，马上验证查词和学习", actions.onImportSample)
        Divider(color = Line)
        MenuLine(Icons.Rounded.Description, "词库来源", "内置种子词兼容 ECDICT 字段") { actions.onSelectTab(AppTab.Dictionary) }
        Divider(color = Line)
        MenuLine(Icons.Rounded.Tune, "学习设置", "每日新词 ${state.dailyNewGoal}，${studyOrderLabel(state.studyOrderMode)}，间隔复习") {
          actions.onSelectTab(AppTab.Study)
          actions.onStudyPanel(StudyPanel.Settings)
        }
        Divider(color = Line)
        MenuLine(Icons.Rounded.CameraAlt, "拍照记录", "已获取预览 ${state.capturedPhotoCount} 次") { actions.onCamera() }
      }
    }
  }
}

@Composable
private fun StudyPanelContent(state: MainUiState, actions: MainActions) {
  when (state.studyPanel) {
    StudyPanel.Session -> Text("今日队列", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
    StudyPanel.WordList ->
      DarkPanel {
        Text("单词列表", color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        state.studyQueue.take(8).forEach { word ->
          Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { actions.onOpenWord(word.word) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(word.word, color = TextPrimary, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Text(word.translation, color = TextSecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.2f))
          }
        }
      }
    StudyPanel.Stats ->
      DarkPanel {
        Text("进度统计", color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(14.dp))
        ProgressLine("学习中", state.stats.learning, state.stats.total)
        ProgressLine("已掌握", state.stats.mastered, state.stats.total)
        ProgressLine("未学习", state.stats.unseen, state.stats.total)
        Spacer(Modifier.height(10.dp))
        Text("待复习 ${state.stats.dueReview} 个，今日新词 ${state.stats.todayNew} 个。", color = TextSecondary, fontSize = 16.sp)
      }
    StudyPanel.Settings ->
      DarkPanel {
        Text("学习设置", color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text("每日新词", color = TextPrimary, fontSize = 17.sp, modifier = Modifier.weight(1f))
          IconButton(onClick = { actions.onChangeDailyGoal(-10) }) {
            Icon(Icons.Rounded.Remove, contentDescription = "减少每日新词", tint = Blue)
          }
          Text("${state.dailyNewGoal} 个", color = TextPrimary, fontSize = 18.sp, modifier = Modifier.width(70.dp), textAlign = TextAlign.Center)
          IconButton(onClick = { actions.onChangeDailyGoal(10) }) {
            Icon(Icons.Rounded.Add, contentDescription = "增加每日新词", tint = Blue)
          }
        }
        Text("学习顺序", color = TextPrimary, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          StudyOrderButton(
            label = "顺序",
            active = state.studyOrderMode == StudyOrderMode.SEQUENTIAL,
            onClick = { actions.onStudyOrderMode(StudyOrderMode.SEQUENTIAL) },
            modifier = Modifier.weight(1f),
          )
          StudyOrderButton(
            label = "乱序",
            active = state.studyOrderMode == StudyOrderMode.RANDOM,
            onClick = { actions.onStudyOrderMode(StudyOrderMode.RANDOM) },
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(8.dp))
        SettingRow("复习间隔", "当天 / 1 / 3 / 7 / 15 天")
        SettingRow("词库", "内置 + 可导入 CSV/TXT/JSON")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          PillButton("恢复 90", dark = true, onClick = actions.onResetDailyGoal)
          PillButton("刷新队列", dark = false, onClick = actions.onStartStudy)
        }
      }
  }
}

@Composable
private fun ProgressLine(label: String, value: Int, total: Int) {
  val progress = if (total <= 0) 0f else value.toFloat() / total.toFloat()
  Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
    Row {
      Text(label, color = TextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
      Text("$value / $total", color = TextSecondary, fontSize = 16.sp)
    }
    Spacer(Modifier.height(6.dp))
    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)), color = Blue, trackColor = SurfaceB)
  }
}

@Composable
private fun SettingRow(label: String, value: String) {
  Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, color = TextPrimary, fontSize = 17.sp, modifier = Modifier.weight(1f))
    Text(value, color = TextSecondary, fontSize = 16.sp)
  }
}

@Composable
private fun StudyOrderButton(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier.height(46.dp),
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, if (active) Blue else Line),
    colors =
      ButtonDefaults.outlinedButtonColors(
        contentColor = if (active) Color.White else TextSecondary,
        containerColor = if (active) Blue else SurfaceB,
      ),
  ) {
    Text(label, fontSize = 17.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
  }
}

@Composable
private fun BottomNav(selected: AppTab, onSelect: (AppTab) -> Unit) {
  val focusManager = LocalFocusManager.current
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(Background)
        .border(BorderStroke(1.dp, Line.copy(alpha = 0.8f)))
        .imePadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    val select: (AppTab) -> Unit = { tab ->
      focusManager.clearFocus()
      onSelect(tab)
    }
    NavItem(AppTab.Dictionary, selected, Icons.Rounded.Search, select, Modifier.weight(1f))
    NavItem(AppTab.Translate, selected, Icons.Rounded.Translate, select, Modifier.weight(1f))
    NavItem(AppTab.Notebook, selected, Icons.Rounded.Description, select, Modifier.weight(1f))
    NavItem(AppTab.Study, selected, Icons.AutoMirrored.Rounded.MenuBook, select, Modifier.weight(1f))
    NavItem(AppTab.Mine, selected, Icons.Rounded.Person, select, Modifier.weight(1f))
  }
}

@Composable
private fun NavItem(tab: AppTab, selected: AppTab, icon: ImageVector, onSelect: (AppTab) -> Unit, modifier: Modifier = Modifier) {
  val active = selected == tab
  Column(
    modifier = modifier.height(82.dp).clip(RoundedCornerShape(8.dp)).clickable { onSelect(tab) }.padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(icon, contentDescription = tab.label, tint = if (active) Blue else TextSecondary, modifier = Modifier.size(31.dp))
    Text(tab.label, color = if (active) Blue else TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
  onSearch: (() -> Unit)? = null,
) {
  val focusManager = LocalFocusManager.current
  TextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier.height(60.dp).clip(RoundedCornerShape(8.dp)),
    placeholder = { Text(placeholder, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    leadingIcon = leading,
    trailingIcon = trailing,
    singleLine = true,
    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary, fontSize = 20.sp),
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions =
      KeyboardActions(
        onSearch = {
          onSearch?.invoke()
          focusManager.clearFocus()
        },
      ),
    colors = textFieldColors(),
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun textFieldColors() =
  TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = Blue,
  )

@Composable
private fun TabLabel(text: String, active: Boolean, onClick: () -> Unit = {}) {
  Column(
    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(text, color = if (active) TextPrimary else TextSecondary, fontSize = 20.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
    Spacer(Modifier.height(8.dp))
    Box(Modifier.width(24.dp).height(4.dp).clip(RoundedCornerShape(4.dp)).background(if (active) Blue else Color.Transparent))
  }
}

@Composable
private fun WordResultCard(word: WordWithStudy, actions: MainActions) {
  DarkPanel {
    Row(verticalAlignment = Alignment.Top) {
      IconButton(onClick = { actions.onSpeak(word.word, 1.0f) }) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "发音", tint = Blue)
      }
      Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(word.word, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
          IconButton(onClick = { actions.onAddNotebook(word.word) }) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "加入生词本", tint = Blue)
          }
        }
        if (word.phonetic.isNotBlank()) Text(word.phonetic, color = TextSecondary, fontSize = 16.sp)
        Text(word.translation, color = TextPrimary, fontSize = 18.sp, lineHeight = 26.sp)
        if (word.definition.isNotBlank()) Text(word.definition, color = TextSecondary, fontSize = 15.sp, lineHeight = 22.sp)
        if (word.example.isNotBlank()) Text(word.example, color = TextSecondary.copy(alpha = 0.82f), fontSize = 15.sp, lineHeight = 22.sp)
      }
    }
  }
}

@Composable
private fun NotebookRow(word: WordWithStudy, actions: MainActions) {
  Column {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { actions.onOpenWord(word.word) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = { actions.onSpeak(word.word, 1.0f) }) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "发音", tint = Blue)
      }
      Column(Modifier.weight(1f)) {
        Text(word.word, color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("${word.pos.ifBlank { "word" }} · ${word.translation}", color = TextSecondary, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
      IconButton(onClick = { actions.onIgnoreWord(word.word) }) {
        Icon(Icons.Rounded.Close, contentDescription = "移出", tint = TextSecondary)
      }
    }
    Divider(color = Line)
  }
}

@Composable
private fun StudyPlanCard(state: MainUiState, actions: MainActions) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SurfaceA),
    shape = RoundedCornerShape(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (state.studyPanel == StudyPanel.Session) "当前尚未打卡" else state.studyPanel.label, color = TextSecondary, fontSize = 19.sp)
        Spacer(Modifier.width(12.dp))
        Text("去打卡", color = Blue, fontSize = 17.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { actions.onStartStudy() }.padding(4.dp))
        Spacer(Modifier.weight(1f))
        AvatarDots()
        Spacer(Modifier.width(14.dp))
        Text("找同桌", color = Blue, fontSize = 17.sp)
      }
      Divider(color = Line)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          Modifier.width(120.dp).height(66.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF101010)),
          contentAlignment = Alignment.Center,
        ) {
          Text("四级词汇${studyOrderLabel(state.studyOrderMode)}\n版", color = TextPrimary, fontSize = 15.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("四级词汇${studyOrderLabel(state.studyOrderMode)}版", color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("更换", color = Blue, fontSize = 16.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { actions.onImportSample() }.padding(4.dp))
          }
          Spacer(Modifier.height(16.dp))
          LinearProgressIndicator(
            progress = { progressOf(state) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
            color = Blue.copy(alpha = 0.65f),
            trackColor = SurfaceB,
          )
          Spacer(Modifier.height(14.dp))
          Text("学习中 ${state.stats.learning}    已掌握 ${state.stats.mastered}    未学 ${state.stats.unseen} / ${state.stats.total}", color = TextSecondary, fontSize = 16.sp)
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StudyOrderButton(
          label = "顺序",
          active = state.studyOrderMode == StudyOrderMode.SEQUENTIAL,
          onClick = { actions.onStudyOrderMode(StudyOrderMode.SEQUENTIAL) },
          modifier = Modifier.weight(1f),
        )
        StudyOrderButton(
          label = "乱序",
          active = state.studyOrderMode == StudyOrderMode.RANDOM,
          onClick = { actions.onStudyOrderMode(StudyOrderMode.RANDOM) },
          modifier = Modifier.weight(1f),
        )
      }
      Row(verticalAlignment = Alignment.Bottom) {
        StatNumber(state.stats.todayNew.toString(), "待学新词 ›")
        Spacer(Modifier.width(34.dp))
        StatNumber(state.stats.dueReview.toString(), "待复习 ›")
        Spacer(Modifier.weight(1f))
        Button(
          onClick = actions.onStartStudy,
          modifier = Modifier.width(185.dp).height(58.dp),
          shape = RoundedCornerShape(34.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
        ) {
          Text("开始学习", fontSize = 21.sp)
        }
      }
    }
  }
}

@Composable
private fun StudyWordCard(word: WordWithStudy, actions: MainActions) {
  DarkPanel {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).clickable { actions.onOpenWord(word.word) }.padding(vertical = 4.dp)) {
        Text(word.word, color = TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text(word.phonetic, color = TextSecondary, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text(word.translation, color = TextPrimary, fontSize = 17.sp)
      }
      IconButton(onClick = { actions.onSpeak(word.word, 0.9f) }) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "发音", tint = Blue)
      }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      TextButton(onClick = { actions.onAddNotebook(word.word) }, modifier = Modifier.weight(1f)) {
        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("加入生词", color = Blue)
      }
      TextButton(onClick = { actions.onIgnoreWord(word.word) }, modifier = Modifier.weight(1f)) {
        Icon(Icons.Rounded.Close, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("忽略", color = TextSecondary)
      }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { actions.onGrade(word.word, StudyGrade.FORGOT) }, colors = outlineButtonColors(), modifier = Modifier.weight(1f)) { Text("不认识") }
      OutlinedButton(onClick = { actions.onGrade(word.word, StudyGrade.FAMILIAR) }, colors = outlineButtonColors(), modifier = Modifier.weight(1f)) { Text("模糊") }
      Button(onClick = { actions.onGrade(word.word, StudyGrade.KNOWN) }, colors = ButtonDefaults.buttonColors(containerColor = Blue), modifier = Modifier.weight(1f)) { Text("认识") }
    }
  }
}

@Composable
private fun DarkPanel(content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SurfaceA).padding(18.dp),
    content = content,
  )
}

@Composable
private fun MenuLine(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)? = null) {
  Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(31.dp))
    Spacer(Modifier.width(20.dp))
    Column(Modifier.weight(1f)) {
      Text(title, color = TextPrimary, fontSize = 22.sp)
      Text(subtitle, color = TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text("›", color = TextSecondary, fontSize = 34.sp)
  }
}

@Composable
private fun ImportStrip(onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SurfaceA).clickable(onClick = onClick).padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Blue)
    Spacer(Modifier.width(12.dp))
    Text("导入 CSV / TXT / JSON 词库", color = TextPrimary, fontSize = 17.sp, modifier = Modifier.weight(1f))
    Text("选择文件", color = Blue, fontSize = 16.sp)
  }
}

@Composable
private fun DateHeader(text: String) {
  Row(Modifier.fillMaxWidth().background(SurfaceA).padding(vertical = 16.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("⌄", color = TextSecondary, fontSize = 26.sp)
    Spacer(Modifier.width(10.dp))
    Text(text, color = TextPrimary, fontSize = 23.sp)
  }
}

@Composable
private fun StatNumber(value: String, label: String) {
  Column {
    Text(value, color = TextPrimary, fontSize = 38.sp, fontWeight = FontWeight.Light)
    Text(label, color = TextSecondary, fontSize = 16.sp)
  }
}

@Composable
private fun AudioAction(label: String, icon: ImageVector, onClick: () -> Unit) {
  Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, contentDescription = label, tint = TextSecondary, modifier = Modifier.size(25.dp))
    Spacer(Modifier.width(8.dp))
    Text(label, color = TextSecondary, fontSize = 18.sp)
  }
}

@Composable
private fun PillButton(label: String, dark: Boolean, onClick: () -> Unit) {
  Button(
    onClick = onClick,
    shape = RoundedCornerShape(28.dp),
    colors = ButtonDefaults.buttonColors(containerColor = if (dark) Color(0xFF052548) else Blue, contentColor = if (dark) Blue else Color.White),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp, vertical = 8.dp),
  ) {
    Text(label, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
private fun EmptyHint(text: String) {
  Text(text, color = TextSecondary, fontSize = 17.sp, lineHeight = 25.sp, modifier = Modifier.padding(vertical = 18.dp))
}

@Composable
private fun VerticalDividerMini() {
  Box(Modifier.width(1.dp).height(26.dp).background(Line))
}

@Composable
private fun AvatarDots() {
  Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFE0E0E0)))
    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFD0D0D0)))
  }
}

@Composable
private fun outlineButtonColors() =
  ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary, containerColor = Color.Transparent)

private fun progressOf(state: MainUiState): Float {
  if (state.stats.total == 0) return 0f
  return (state.stats.mastered + state.stats.learning).toFloat() / state.stats.total.toFloat()
}

private fun studyOrderLabel(mode: StudyOrderMode): String =
  when (mode) {
    StudyOrderMode.SEQUENTIAL -> "顺序"
    StudyOrderMode.RANDOM -> "乱序"
  }

private class SpeechTools(
  val speak: (String, Float) -> Unit,
  val listen: () -> Unit,
  val message: (String) -> Unit,
)

@Composable
private fun rememberSpeechTools(onResult: (String) -> Unit, onMessage: (String) -> Unit): SpeechTools {
  val context = LocalContext.current
  val currentOnResult by rememberUpdatedState(onResult)
  val currentOnMessage by rememberUpdatedState(onMessage)
  var tts by remember { mutableStateOf<TextToSpeech?>(null) }
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (!granted) currentOnMessage("需要录音权限才能语音输入")
    }
  val speechLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (text.isNotBlank()) currentOnResult(text)
      }
    }

  DisposableEffect(Unit) {
    onDispose {
      tts?.stop()
      tts?.shutdown()
      tts = null
    }
  }

  return remember {
    SpeechTools(
      speak = { text, rate ->
        val cleaned = text.trim()
        if (cleaned.isBlank()) {
          currentOnMessage("没有可发音的内容")
        } else {
          val engine =
            tts
              ?: TextToSpeech(context) { status ->
                if (status != TextToSpeech.SUCCESS) currentOnMessage("系统发音初始化失败")
              }.also {
                it.language = Locale.US
                tts = it
              }
          engine.setSpeechRate(rate)
          engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "english-${System.currentTimeMillis()}")
        }
      },
      listen = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
          permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
          val intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
              .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
              .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
              .putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak English")
          runCatching { speechLauncher.launch(intent) }
            .onFailure { currentOnMessage("当前设备没有可用的语音识别服务") }
        }
      },
      message = { currentOnMessage(it) },
    )
  }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun DictionaryPreview() {
  EnglishTheme {
    MainScreenContent(
      state =
        MainUiState(
          initialized = true,
          dictionaryQuery = "derive",
          searchResults =
            listOf(
              WordWithStudy(
                word = "derive",
                translation = "得到；源于",
                phonetic = "/dɪˈraɪv/",
                definition = "to get something from a source",
                pos = "vt. & vi.",
                tag = "cet6",
                example = "We derive comfort from music.",
                source = "builtin",
                status = StudyStatus.LEARNING,
                stage = 1,
                reviewDate = null,
                addedAt = null,
              ),
            ),
        ),
      actions = previewActions(),
    )
  }
}

private fun previewActions() =
  MainActions(
    onSelectTab = {},
    onDictionaryQuery = {},
    onDictionarySubmit = {},
    onHomeFeature = {},
    onTranslationMode = {},
    onRunTranslation = {},
    onTranslationText = {},
    onNotebookFilter = {},
    onToggleNotebookSort = {},
    onStudyPanel = {},
    onStudyOrderMode = {},
    onStartStudy = {},
    onChangeDailyGoal = {},
    onResetDailyGoal = {},
    onOpenWord = {},
    onUseHistory = {},
    onClearHistory = {},
    onAddNotebook = {},
    onIgnoreWord = {},
    onGrade = { _, _ -> },
    onImport = { _, _ -> },
    onImportSample = {},
    onCameraCaptured = {},
    onDismissSnackbar = {},
    onSpeak = { _, _ -> },
    onListen = {},
    onCamera = {},
    onMessage = {},
  )
