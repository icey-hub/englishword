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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Language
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.semantics.Role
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
import com.codex.english.data.AppLanguage
import com.codex.english.data.EnglishRepository
import com.codex.english.data.EnglishDates
import com.codex.english.data.EnglishQuotes
import com.codex.english.data.EnglishSettingsStore
import com.codex.english.data.EnglishStore
import com.codex.english.data.StudyGrade
import com.codex.english.data.StudyOrderMode
import com.codex.english.data.StudyStatus
import com.codex.english.data.TranslationLanguage
import com.codex.english.data.WordBook
import com.codex.english.data.WordBookCatalog
import com.codex.english.data.WordWithStudy
import com.codex.english.theme.EnglishTheme
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Blue = Color(0xFF1E90FF)
private val Background = Color.Black
private val SurfaceA = Color(0xFF171717)
private val SurfaceB = Color(0xFF222222)
private val Line = Color(0xFF2A2A2A)
private val TextPrimary = Color(0xFFEDEDED)
private val TextSecondary = Color(0xFF8D8D94)
private val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.SIMPLIFIED_CHINESE }

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val viewModel: MainScreenViewModel =
    viewModel(
      factory =
        MainScreenViewModelFactory(
          EnglishRepository(EnglishStore.get(context)),
          EnglishSettingsStore.get(context),
          remember(context) {
            {
              runCatching {
                context.assets.open("ecdict_core.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
              }.getOrNull()
            }
          },
        ),
    )
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val speechTools = rememberSpeechTools(
    appLanguage = state.appLanguage,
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
      onTranslationSource = viewModel::selectTranslationSource,
      onTranslationTarget = viewModel::selectTranslationTarget,
      onSwapTranslationLanguages = viewModel::swapTranslationLanguages,
      onRunTranslation = viewModel::runTranslationAction,
      onTranslationText = viewModel::updateTranslationText,
      onNotebookFilter = viewModel::updateNotebookFilter,
      onToggleNotebookSort = viewModel::toggleNotebookSort,
      onStudyPanel = viewModel::selectStudyPanel,
      onStudyOrderMode = viewModel::selectStudyOrderMode,
      onWordBook = viewModel::selectWordBook,
      onAppLanguage = { language ->
        viewModel.selectAppLanguage(language)
        (context as? Activity)?.recreate()
      },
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
      onCamera = {
        speechTools.message(
          localized(
            state.appLanguage,
            "OCR 会在后续版本接入；当前先保留拍照入口",
            "OCR is planned for a later iteration; the camera entry is available for now.",
          ),
        )
      },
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
  val onTranslationSource: (TranslationLanguage) -> Unit,
  val onTranslationTarget: (TranslationLanguage) -> Unit,
  val onSwapTranslationLanguages: () -> Unit,
  val onRunTranslation: () -> Unit,
  val onTranslationText: (String) -> Unit,
  val onNotebookFilter: (String) -> Unit,
  val onToggleNotebookSort: () -> Unit,
  val onStudyPanel: (StudyPanel) -> Unit,
  val onStudyOrderMode: (StudyOrderMode) -> Unit,
  val onWordBook: (String) -> Unit,
  val onAppLanguage: (AppLanguage) -> Unit,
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
  val onSpeak: (String, Float, String) -> Unit,
  val onListen: (String) -> Unit,
  val onCamera: () -> Unit,
  val onMessage: (String) -> Unit,
)

@Composable
fun MainScreenContent(state: MainUiState, actions: MainActions, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  var showWordBookPicker by remember { mutableStateOf(false) }
  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        coroutineScope.launch {
          try {
            val content =
              withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
              }
            actions.onImport(uri.lastPathSegment, content)
          } catch (error: Exception) {
            actions.onMessage(
              localized(
                state.appLanguage,
                "导入失败：${error.message ?: "无法读取文件"}",
                "Import failed: ${error.message ?: "unable to read the file"}",
              ),
            )
          }
        }
      }
    }
  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
      actions.onCameraCaptured(bitmap != null)
    }
  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        runCatching { cameraLauncher.launch(null) }
          .onFailure { actions.onMessage(localized(state.appLanguage, "当前设备没有可用相机", "No camera is available on this device")) }
      } else {
        actions.onMessage(localized(state.appLanguage, "需要相机权限才能拍照查词", "Camera permission is required for photo lookup"))
      }
    }
  val pageActions =
    actions.copy(
      onCamera = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
          runCatching { cameraLauncher.launch(null) }
            .onFailure { actions.onMessage(localized(state.appLanguage, "当前设备没有可用相机", "No camera is available on this device")) }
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

  CompositionLocalProvider(LocalAppLanguage provides state.appLanguage) {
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
                onOpenWordBookPicker = { showWordBookPicker = true },
              )
            AppTab.Translate -> TranslatePage(state, pageActions, onImportClick = { importLauncher.launch(arrayOf("text/*", "application/json", "text/comma-separated-values")) })
            AppTab.Notebook ->
              NotebookPage(
                state = state,
                actions = pageActions,
                onImportClick = { importLauncher.launch(arrayOf("text/*", "application/json", "text/comma-separated-values")) },
              )
            AppTab.Study -> StudyPage(state, pageActions, onOpenWordBookPicker = { showWordBookPicker = true })
            AppTab.Mine ->
              MinePage(
                state,
                pageActions,
                onImportClick = { importLauncher.launch(arrayOf("text/*", "application/json", "text/comma-separated-values")) },
                onOpenWordBookPicker = { showWordBookPicker = true },
              )
          }
        }
      }
    }
    if (showWordBookPicker) {
      WordBookPickerDialog(
        state = state,
        actions = pageActions,
        onDismiss = { showWordBookPicker = false },
      )
    }
  }
}

@Composable
private fun DictionaryPage(
  state: MainUiState,
  actions: MainActions,
  onImportClick: () -> Unit,
  onOpenWordBookPicker: () -> Unit,
) {
  val focusManager = LocalFocusManager.current
  val selectedBook = state.wordBooks.firstOrNull { it.id == state.wordBookId }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconButton(onClick = onOpenWordBookPicker) {
          Icon(Icons.Rounded.Book, contentDescription = uiText("选择词书", "Choose word book"), tint = Blue, modifier = Modifier.size(31.dp))
        }
        SearchField(
          value = state.dictionaryQuery,
          onValueChange = actions.onDictionaryQuery,
          placeholder = uiText("请输入需要查找的内容", "Enter an English word or Chinese meaning"),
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
                Icon(Icons.Rounded.Search, contentDescription = uiText("查询", "Search"), tint = Blue)
              }
              IconButton(onClick = { actions.onListen(TranslationLanguage.ENGLISH.languageTag) }) {
                Icon(Icons.Rounded.KeyboardVoice, contentDescription = uiText("语音输入", "Voice input"), tint = Blue)
              }
            }
          },
        )
        IconButton(onClick = actions.onCamera) {
          Icon(Icons.Rounded.CameraAlt, contentDescription = uiText("拍照查词", "Photo lookup"), tint = Blue, modifier = Modifier.size(30.dp))
        }
      }
    }
    item {
      Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SurfaceA).clickable(onClick = onOpenWordBookPicker).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(Modifier.weight(1f)) {
          Text(
            selectedBook?.let { wordBookName(it) } ?: uiText("ECDICT 核心词库", "ECDICT core"),
            color = TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            "${wordBookCountLabel(selectedBook?.wordCount ?: 0)} · ${uiText("点击切换", "tap to switch")}",
            color = TextSecondary,
            fontSize = 14.sp,
          )
        }
        Text("›", color = Blue, fontSize = 28.sp)
      }
    }
    if (state.dictionaryQuery.isBlank()) {
      item {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          HomeFeature.entries.forEach { feature ->
            TabLabel(homeFeatureLabel(feature), state.homeFeature == feature) { actions.onHomeFeature(feature) }
          }
        }
      }
      item { HomeFeatureCard(state, actions) }
      item {
        QuickLookupGrid(actions)
      }
    } else {
      item {
        Text(uiText("查询结果", "Search results"), color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
      }
      if (state.searchResults.isEmpty()) {
        item {
          DarkPanel {
            EmptyHint(
              uiText(
                "离线词库暂未找到「${state.dictionaryQuery.trim()}」。",
                "No offline dictionary entry was found for “${state.dictionaryQuery.trim()}”.",
              ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              PillButton(uiText("导入词库", "Import dictionary"), dark = false, onClick = onImportClick)
              PillButton(uiText("导入示例", "Import sample"), dark = true, onClick = actions.onImportSample)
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
          PillButton(uiText("提交查询", "Search"), dark = true, onClick = actions.onDictionarySubmit)
          PillButton(uiText("开始学习", "Start studying"), dark = false, onClick = actions.onStartStudy)
        }
      }
    }
    item {
      Divider(color = Line)
      Spacer(Modifier.height(12.dp))
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(uiText("搜索历史", "Search history"), color = TextSecondary, fontSize = 18.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = actions.onClearHistory) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = uiText("清空历史", "Clear history"), tint = TextSecondary)
        }
      }
    }
    if (state.history.isEmpty()) {
      item { EmptyHint(uiText("查过的单词会显示在这里", "Your recent searches will appear here")) }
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
        PillButton(uiText("导入示例词库", "Import sample dictionary"), dark = true, onClick = actions.onImportSample)
        PillButton(uiText("开始学习", "Start studying"), dark = false, onClick = actions.onStartStudy)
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
private fun WordBookPickerDialog(state: MainUiState, actions: MainActions, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(uiText("选择词书", "Choose word book")) },
    text = {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(state.wordBooks.filter { it.enabled }, key = { it.id }) { book ->
          val selected = book.id == state.wordBookId
          Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).selectable(
              selected = selected,
              role = Role.RadioButton,
              onClick = {
                actions.onWordBook(book.id)
                onDismiss()
              },
            ).padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f)) {
              Text(wordBookName(book), color = TextPrimary, fontSize = 17.sp)
              Text(wordBookCountLabel(book.wordCount), color = TextSecondary, fontSize = 13.sp)
            }
            if (selected) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Blue, modifier = Modifier.size(20.dp))
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(uiText("关闭", "Close")) }
    },
  )
}

@Composable
private fun HomeFeatureCard(state: MainUiState, actions: MainActions) {
  val quote = EnglishQuotes.today()
  val sentence = quote.english
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(state.quoteDate, color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    when (state.homeFeature) {
      HomeFeature.Sentence -> {
        Text(sentence, color = TextPrimary, fontSize = 23.sp, lineHeight = 33.sp)
        Text(if (state.appLanguage == AppLanguage.ENGLISH) quote.english else quote.chinese, color = TextSecondary, fontSize = 18.sp, lineHeight = 27.sp)
      }
      HomeFeature.Listening -> {
        DarkPanel {
          Text(uiText("听力练习", "Listening practice"), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
          Spacer(Modifier.height(8.dp))
          Text(sentence, color = TextSecondary, fontSize = 17.sp, lineHeight = 25.sp)
          Spacer(Modifier.height(12.dp))
          Text(uiText("先听常速，再听慢速，最后点击跟读录入你的发音。", "Listen at normal speed, then slowly, and finish by recording your reading."), color = TextSecondary, fontSize = 15.sp)
        }
      }
      HomeFeature.Dubbing -> {
        DarkPanel {
          Text(uiText("跟读练习", "Speaking practice"), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
          Spacer(Modifier.height(8.dp))
          Text("Eventually, all things merge into one...", color = TextSecondary, fontSize = 17.sp)
          Spacer(Modifier.height(12.dp))
          Button(onClick = { actions.onListen(TranslationLanguage.ENGLISH.languageTag) }, colors = ButtonDefaults.buttonColors(containerColor = Blue), shape = RoundedCornerShape(28.dp)) {
            Text(uiText("开始跟读", "Start speaking"))
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
      AudioAction(uiText("常速", "Normal"), Icons.AutoMirrored.Rounded.VolumeUp) { actions.onSpeak(sentence, 1.0f, TranslationLanguage.ENGLISH.languageTag) }
      VerticalDividerMini()
      AudioAction(uiText("慢速", "Slow"), Icons.AutoMirrored.Rounded.VolumeUp) { actions.onSpeak(sentence, 0.62f, TranslationLanguage.ENGLISH.languageTag) }
      VerticalDividerMini()
      AudioAction(uiText("跟读", "Repeat"), Icons.Rounded.KeyboardVoice) { actions.onListen(TranslationLanguage.ENGLISH.languageTag) }
    }
  }
}

@Composable
private fun QuickLookupGrid(actions: MainActions) {
  val words = listOf("derive", "eventually", "merge", "practice")
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(uiText("快捷查词", "Quick lookup"), color = TextSecondary, fontSize = 17.sp)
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
  val simultaneousStartMessage =
    uiText(
      "开始同传：识别后会自动生成离线词典结果",
      "Interpretation started. Speech will be matched against the offline dictionary.",
    )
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
          Text(
            translationModeLabel(mode),
            color = if (active) TextPrimary else TextSecondary,
            fontSize = if (state.appLanguage == AppLanguage.ENGLISH) 18.sp else 23.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
          if (active) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.size(8.dp).clip(CircleShape).background(TextPrimary))
          }
        }
      }
      IconButton(onClick = onImportClick) {
        Icon(Icons.Rounded.FileUpload, contentDescription = uiText("导入词库", "Import dictionary"), tint = TextPrimary)
      }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      TranslationLanguageButton(
        language = state.translationSource,
        appLanguage = state.appLanguage,
        onClick = { actions.onTranslationSource(state.translationSource.opposite()) },
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = actions.onSwapTranslationLanguages) {
        Icon(Icons.Rounded.SwapHoriz, contentDescription = uiText("切换语言", "Swap languages"), tint = Blue)
      }
      TranslationLanguageButton(
        language = state.translationTarget,
        appLanguage = state.appLanguage,
        onClick = { actions.onTranslationTarget(state.translationTarget.opposite()) },
        modifier = Modifier.weight(1f),
      )
    }
    Divider(color = Line)
    TextField(
      value = state.translationText,
      onValueChange = actions.onTranslationText,
      modifier = Modifier.fillMaxWidth().height(210.dp),
      placeholder = {
        Text(
          if (state.translationSource == TranslationLanguage.ENGLISH) uiText("请输入英文内容", "Enter English text") else uiText("请输入中文内容", "Enter Chinese text"),
          color = TextSecondary,
          fontSize = 21.sp,
        )
      },
      colors = textFieldColors(),
      textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary, fontSize = 20.sp, lineHeight = 30.sp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      PillButton(uiText("发音", "Speak"), dark = true) {
        actions.onSpeak(
          state.translationText.ifBlank { "Please enter something to pronounce." },
          1.0f,
          state.translationSource.languageTag,
        )
      }
      Spacer(Modifier.width(12.dp))
      PillButton(translationModeLabel(state.translationMode), dark = true) { actions.onRunTranslation() }
    }
    if (state.translationOutput.isNotBlank()) {
      DarkPanel {
        Text(uiText("结果", "Result"), color = Blue, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Text(state.translationOutput, color = TextPrimary, fontSize = 17.sp, lineHeight = 26.sp)
      }
    }
    Divider(color = Line)
    Spacer(Modifier.weight(1f))
    Button(
      onClick = {
        if (state.translationMode == TranslationMode.Simultaneous) {
          actions.onMessage(simultaneousStartMessage)
        }
        actions.onListen(state.translationSource.languageTag)
      },
      modifier = Modifier.align(Alignment.CenterHorizontally).width(260.dp).height(64.dp),
      shape = RoundedCornerShape(36.dp),
      colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
    ) {
      Text(if (state.translationMode == TranslationMode.Simultaneous) uiText("开始同传", "Start interpreting") else uiText("点击录音", "Record"), fontSize = 22.sp)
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
        Text(uiText("生词本", "Notebook"), color = TextPrimary, fontSize = 27.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onImportClick) { Icon(Icons.Rounded.FileUpload, contentDescription = uiText("导入词库", "Import dictionary"), tint = TextPrimary) }
        IconButton(onClick = actions.onToggleNotebookSort) {
          Icon(Icons.Rounded.MoreVert, contentDescription = uiText("排序", "Sort"), tint = TextPrimary)
        }
      }
    }
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          if (state.notebookNewestFirst) uiText("排序：最近添加", "Sort: newest") else uiText("排序：A-Z", "Sort: A–Z"),
          color = TextSecondary,
          fontSize = 15.sp,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = actions.onToggleNotebookSort) {
          Icon(Icons.Rounded.Sort, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(uiText("切换排序", "Change sort"), color = Blue)
        }
      }
    }
    item {
      SearchField(
        value = state.notebookFilter,
        onValueChange = actions.onNotebookFilter,
        placeholder = uiText("筛选当前列表中的单词", "Filter this notebook"),
        leading = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
      )
    }
    if (state.notebook.isEmpty()) {
      item {
        DarkPanel {
          EmptyHint(uiText("生词本还没有单词。查词后点加入，或直接导入词库。", "Your notebook is empty. Add a search result or import a dictionary."))
          Spacer(Modifier.height(12.dp))
          PillButton(uiText("导入词库", "Import dictionary"), dark = false, onClick = onImportClick)
        }
      }
    } else {
      item {
        val timestamp = state.notebook.firstOrNull()?.addedAt ?: System.currentTimeMillis()
        DateHeader("${EnglishDates.dateLabel(timestamp)} (${state.notebook.size})")
      }
      items(state.notebook, key = { it.word }) { word ->
        NotebookRow(word = word, actions = actions)
      }
    }
  }
}

@Composable
private fun StudyPage(state: MainUiState, actions: MainActions, onOpenWordBookPicker: () -> Unit) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(uiText("学习", "Study"), color = TextPrimary, fontSize = 28.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = { actions.onStudyPanel(StudyPanel.Settings) }) {
          Icon(Icons.Rounded.MoreVert, contentDescription = uiText("学习设置", "Study settings"), tint = TextPrimary)
        }
      }
    }
    item { StudyPlanCard(state, actions, onOpenWordBookPicker) }
    item { Text(uiText("学习进度", "Study progress"), color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold) }
    item {
      DarkPanel {
        MenuLine(Icons.Rounded.Article, uiText("单词列表", "Word list"), uiText("查看今日队列 ${state.studyQueue.size} / ${state.dailyNewGoal} 个", "Today's queue: ${state.studyQueue.size} / ${state.dailyNewGoal}")) { actions.onStudyPanel(StudyPanel.WordList) }
        Divider(color = Line)
        MenuLine(Icons.Rounded.BarChart, uiText("进度统计", "Progress"), uiText("掌握 ${state.stats.mastered} 个，学习中 ${state.stats.learning} 个", "${state.stats.mastered} mastered, ${state.stats.learning} learning")) { actions.onStudyPanel(StudyPanel.Stats) }
        Divider(color = Line)
        MenuLine(Icons.Rounded.Settings, uiText("学习设置", "Study settings"), uiText("每日新词 ${state.dailyNewGoal}，${studyOrderLabel(state.studyOrderMode)}，简单间隔复习", "${state.dailyNewGoal} new words, ${studyOrderLabel(state.studyOrderMode)}, spaced review")) { actions.onStudyPanel(StudyPanel.Settings) }
      }
    }
    item {
      StudyPanelContent(state, actions)
    }
    if (state.studyPanel == StudyPanel.Session) {
      if (state.studyQueue.isEmpty()) {
        item { EmptyHint(uiText("当前没有待学单词，导入词库后会自动生成学习队列。", "There are no words to study. Import a dictionary to build a queue.")) }
      } else {
        items(state.studyQueue, key = { it.word }) { word ->
          StudyWordCard(word, actions)
        }
      }
    }
  }
}

@Composable
private fun MinePage(
  state: MainUiState,
  actions: MainActions,
  onImportClick: () -> Unit,
  onOpenWordBookPicker: () -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item { Text(uiText("我的", "Me"), color = TextPrimary, fontSize = 28.sp) }
    item {
      DarkPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(62.dp).clip(CircleShape).background(Blue.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = Blue, modifier = Modifier.size(34.dp))
          }
          Spacer(Modifier.width(16.dp))
          Column(Modifier.weight(1f)) {
            Text("English Learner", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(uiText("离线词库 · 每日计划 · 生词复习", "Offline dictionary · Daily plan · Review"), color = TextSecondary, fontSize = 15.sp)
          }
        }
      }
    }
    item {
      DarkPanel {
        MenuLine(Icons.Rounded.FileUpload, uiText("导入词库", "Import dictionary"), "CSV / TXT / JSON", onImportClick)
        Divider(color = Line)
        MenuLine(Icons.Rounded.Add, uiText("导入示例词库", "Import sample dictionary"), uiText("无需准备文件，马上验证查词和学习", "Try search and study without preparing a file"), actions.onImportSample)
        Divider(color = Line)
        MenuLine(
          Icons.Rounded.Description,
          uiText("当前词书", "Current word book"),
          state.wordBooks.firstOrNull { it.id == state.wordBookId }?.let { wordBookName(it) }
            ?: uiText("ECDICT 核心词库", "ECDICT core"),
        ) { onOpenWordBookPicker() }
        Divider(color = Line)
        MenuLine(Icons.Rounded.Tune, uiText("学习设置", "Study settings"), uiText("每日新词 ${state.dailyNewGoal}，${studyOrderLabel(state.studyOrderMode)}，间隔复习", "${state.dailyNewGoal} new words, ${studyOrderLabel(state.studyOrderMode)}, spaced review")) {
          actions.onSelectTab(AppTab.Study)
          actions.onStudyPanel(StudyPanel.Settings)
        }
        Divider(color = Line)
        MenuLine(
          Icons.Rounded.Language,
          uiText("界面语言", "Interface language"),
          if (state.appLanguage == AppLanguage.ENGLISH) "English" else "简体中文",
        ) {
          actions.onAppLanguage(
            if (state.appLanguage == AppLanguage.ENGLISH) AppLanguage.SIMPLIFIED_CHINESE else AppLanguage.ENGLISH,
          )
        }
        Divider(color = Line)
        MenuLine(Icons.Rounded.CameraAlt, uiText("拍照记录", "Camera preview"), uiText("已获取预览 ${state.capturedPhotoCount} 次", "${state.capturedPhotoCount} previews captured")) { actions.onCamera() }
      }
    }
  }
}

@Composable
private fun StudyPanelContent(state: MainUiState, actions: MainActions) {
  when (state.studyPanel) {
    StudyPanel.Session -> Text(uiText("今日队列", "Today's queue"), color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
    StudyPanel.WordList ->
      DarkPanel {
        Text(uiText("单词列表", "Word list"), color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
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
        Text(uiText("进度统计", "Progress"), color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(14.dp))
        ProgressLine(uiText("学习中", "Learning"), state.stats.learning, state.stats.total)
        ProgressLine(uiText("已掌握", "Mastered"), state.stats.mastered, state.stats.total)
        ProgressLine(uiText("未学习", "Unseen"), state.stats.unseen, state.stats.total)
        Spacer(Modifier.height(10.dp))
        Text(uiText("待复习 ${state.stats.dueReview} 个，今日新词 ${state.stats.todayNew} 个。", "${state.stats.dueReview} due for review and ${state.stats.todayNew} new words today."), color = TextSecondary, fontSize = 16.sp)
      }
    StudyPanel.Settings ->
      DarkPanel {
        Text(uiText("学习设置", "Study settings"), color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(uiText("每日新词", "Daily new words"), color = TextPrimary, fontSize = 17.sp, modifier = Modifier.weight(1f))
          IconButton(onClick = { actions.onChangeDailyGoal(-10) }) {
            Icon(Icons.Rounded.Remove, contentDescription = uiText("减少每日新词", "Decrease daily new words"), tint = Blue)
          }
          Text(uiText("${state.dailyNewGoal} 个", "${state.dailyNewGoal}"), color = TextPrimary, fontSize = 18.sp, modifier = Modifier.width(70.dp), textAlign = TextAlign.Center)
          IconButton(onClick = { actions.onChangeDailyGoal(10) }) {
            Icon(Icons.Rounded.Add, contentDescription = uiText("增加每日新词", "Increase daily new words"), tint = Blue)
          }
        }
        Text(uiText("学习顺序", "Study order"), color = TextPrimary, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          StudyOrderButton(
            label = uiText("顺序", "Sequential"),
            active = state.studyOrderMode == StudyOrderMode.SEQUENTIAL,
            onClick = { actions.onStudyOrderMode(StudyOrderMode.SEQUENTIAL) },
            modifier = Modifier.weight(1f),
          )
          StudyOrderButton(
            label = uiText("乱序", "Random"),
            active = state.studyOrderMode == StudyOrderMode.RANDOM,
            onClick = { actions.onStudyOrderMode(StudyOrderMode.RANDOM) },
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(8.dp))
        SettingRow(uiText("复习间隔", "Review intervals"), uiText("当天 / 1 / 3 / 7 / 15 天", "Today / 1 / 3 / 7 / 15 days"))
        SettingRow(uiText("词库", "Dictionary"), uiText("内置 + 可导入 CSV/TXT/JSON", "Bundled + CSV/TXT/JSON imports"))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          PillButton(uiText("恢复 90", "Reset to 90"), dark = true, onClick = actions.onResetDailyGoal)
          PillButton(uiText("刷新队列", "Refresh queue"), dark = false, onClick = actions.onStartStudy)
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
private fun TranslationLanguageButton(
  language: TranslationLanguage,
  appLanguage: AppLanguage,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier.height(50.dp),
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, Line),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary, containerColor = SurfaceA),
  ) {
    Text(translationLanguageLabel(language, appLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Icon(icon, contentDescription = appTabLabel(tab), tint = if (active) Blue else TextSecondary, modifier = Modifier.size(31.dp))
    Text(appTabLabel(tab), color = if (active) Blue else TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
      IconButton(onClick = { actions.onSpeak(word.word, 1.0f, TranslationLanguage.ENGLISH.languageTag) }) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = uiText("发音", "Pronounce"), tint = Blue)
      }
      Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(word.word, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
          IconButton(onClick = { actions.onAddNotebook(word.word) }) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = uiText("加入生词本", "Add to notebook"), tint = Blue)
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
      IconButton(onClick = { actions.onSpeak(word.word, 1.0f, TranslationLanguage.ENGLISH.languageTag) }) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = uiText("发音", "Pronounce"), tint = Blue)
      }
      Column(Modifier.weight(1f)) {
        Text(word.word, color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("${word.pos.ifBlank { "word" }} · ${word.translation}", color = TextSecondary, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
      IconButton(onClick = { actions.onIgnoreWord(word.word) }) {
        Icon(Icons.Rounded.Close, contentDescription = uiText("移出", "Remove"), tint = TextSecondary)
      }
    }
    Divider(color = Line)
  }
}

@Composable
private fun StudyPlanCard(state: MainUiState, actions: MainActions, onOpenWordBookPicker: () -> Unit) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SurfaceA),
    shape = RoundedCornerShape(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (state.studyPanel == StudyPanel.Session) uiText("当前尚未打卡", "Not checked in yet") else studyPanelLabel(state.studyPanel), color = TextSecondary, fontSize = 19.sp)
        Spacer(Modifier.width(12.dp))
        Text(uiText("去打卡", "Check in"), color = Blue, fontSize = 17.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { actions.onStartStudy() }.padding(4.dp))
        Spacer(Modifier.weight(1f))
      }
      Divider(color = Line)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          Modifier.width(120.dp).height(66.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF101010)),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            state.wordBooks.firstOrNull { it.id == state.wordBookId }?.let { wordBookName(it) }
              ?: uiText("ECDICT 核心", "ECDICT core"),
            color = TextPrimary,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              state.wordBooks.firstOrNull { it.id == state.wordBookId }?.let { wordBookName(it) }
                ?: uiText("ECDICT 核心词库", "ECDICT core"),
              color = TextPrimary,
              fontSize = 23.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.weight(1f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onOpenWordBookPicker) {
              Text(uiText("切换词书", "Change"), color = Blue, fontSize = 16.sp)
            }
          }
          Spacer(Modifier.height(16.dp))
          LinearProgressIndicator(
            progress = { progressOf(state) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
            color = Blue.copy(alpha = 0.65f),
            trackColor = SurfaceB,
          )
          Spacer(Modifier.height(14.dp))
          Text(uiText("学习中 ${state.stats.learning}    已掌握 ${state.stats.mastered}    未学 ${state.stats.unseen} / ${state.stats.total}", "Learning ${state.stats.learning}    Mastered ${state.stats.mastered}    Unseen ${state.stats.unseen} / ${state.stats.total}"), color = TextSecondary, fontSize = 16.sp)
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StudyOrderButton(
          label = uiText("顺序", "Sequential"),
          active = state.studyOrderMode == StudyOrderMode.SEQUENTIAL,
          onClick = { actions.onStudyOrderMode(StudyOrderMode.SEQUENTIAL) },
          modifier = Modifier.weight(1f),
        )
        StudyOrderButton(
          label = uiText("乱序", "Random"),
          active = state.studyOrderMode == StudyOrderMode.RANDOM,
          onClick = { actions.onStudyOrderMode(StudyOrderMode.RANDOM) },
          modifier = Modifier.weight(1f),
        )
      }
      Row(verticalAlignment = Alignment.Bottom) {
        StatNumber(state.stats.todayNew.toString(), uiText("待学新词", "New words"))
        Spacer(Modifier.width(34.dp))
        StatNumber(state.stats.dueReview.toString(), uiText("待复习", "Due review"))
        Spacer(Modifier.weight(1f))
        Button(
          onClick = actions.onStartStudy,
          modifier = Modifier.width(185.dp).height(58.dp),
          shape = RoundedCornerShape(34.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
        ) {
          Text(uiText("开始学习", "Start studying"), fontSize = 21.sp)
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
      IconButton(onClick = { actions.onSpeak(word.word, 0.9f, TranslationLanguage.ENGLISH.languageTag) }) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = uiText("发音", "Pronounce"), tint = Blue)
      }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      TextButton(onClick = { actions.onAddNotebook(word.word) }, modifier = Modifier.weight(1f)) {
        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(uiText("加入生词", "Add to notebook"), color = Blue)
      }
      TextButton(onClick = { actions.onIgnoreWord(word.word) }, modifier = Modifier.weight(1f)) {
        Icon(Icons.Rounded.Close, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(uiText("忽略", "Ignore"), color = TextSecondary)
      }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { actions.onGrade(word.word, StudyGrade.FORGOT) }, colors = outlineButtonColors(), modifier = Modifier.weight(1f)) { Text(uiText("不认识", "Forgot")) }
      OutlinedButton(onClick = { actions.onGrade(word.word, StudyGrade.FAMILIAR) }, colors = outlineButtonColors(), modifier = Modifier.weight(1f)) { Text(uiText("模糊", "Familiar")) }
      Button(onClick = { actions.onGrade(word.word, StudyGrade.KNOWN) }, colors = ButtonDefaults.buttonColors(containerColor = Blue), modifier = Modifier.weight(1f)) { Text(uiText("认识", "Known")) }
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
    Text(uiText("导入 CSV / TXT / JSON 词库", "Import a CSV / TXT / JSON dictionary"), color = TextPrimary, fontSize = 17.sp, modifier = Modifier.weight(1f))
    Text(uiText("选择文件", "Choose file"), color = Blue, fontSize = 16.sp)
  }
}

@Composable
private fun DateHeader(text: String) {
  Row(Modifier.fillMaxWidth().background(SurfaceA).padding(vertical = 16.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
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

@Composable
private fun studyOrderLabel(mode: StudyOrderMode): String =
  when (mode) {
    StudyOrderMode.SEQUENTIAL -> uiText("顺序", "Sequential")
    StudyOrderMode.RANDOM -> uiText("乱序", "Random")
  }

private fun translationLanguageLabel(language: TranslationLanguage, appLanguage: AppLanguage): String =
  when (language) {
    TranslationLanguage.ENGLISH -> "English"
    TranslationLanguage.SIMPLIFIED_CHINESE -> if (appLanguage == AppLanguage.ENGLISH) "Chinese" else "简体中文"
  }

@Composable
private fun appTabLabel(tab: AppTab): String =
  when (tab) {
    AppTab.Dictionary -> uiText("词典", "Dictionary")
    AppTab.Translate -> uiText("翻译写作", "Translate")
    AppTab.Notebook -> uiText("生词笔记", "Notebook")
    AppTab.Study -> uiText("学习", "Study")
    AppTab.Mine -> uiText("我的", "Me")
  }

@Composable
private fun homeFeatureLabel(feature: HomeFeature): String =
  when (feature) {
    HomeFeature.Sentence -> uiText("每日一句", "Daily sentence")
    HomeFeature.Listening -> uiText("每日听力", "Daily listening")
    HomeFeature.Dubbing -> uiText("跟读练习", "Speaking practice")
  }

@Composable
private fun translationModeLabel(mode: TranslationMode): String =
  when (mode) {
    TranslationMode.Translate -> uiText("翻译", "Translate")
    TranslationMode.Proofread -> uiText("批改", "Proofread")
    TranslationMode.Simultaneous -> uiText("同传", "Interpret")
    TranslationMode.Dialogue -> uiText("对话", "Dialogue")
  }

@Composable
private fun studyPanelLabel(panel: StudyPanel): String =
  when (panel) {
    StudyPanel.Session -> uiText("开始学习", "Start studying")
    StudyPanel.WordList -> uiText("单词列表", "Word list")
    StudyPanel.Stats -> uiText("进度统计", "Progress")
    StudyPanel.Settings -> uiText("学习设置", "Study settings")
  }

@Composable
private fun wordBookName(book: WordBook): String =
  if (LocalAppLanguage.current == AppLanguage.ENGLISH) book.nameEn else book.nameZh

@Composable
private fun wordBookCountLabel(count: Int): String =
  if (LocalAppLanguage.current == AppLanguage.ENGLISH) {
    "$count ${if (count == 1) "entry" else "entries"}"
  } else {
    "$count 个词条"
  }

@Composable
private fun uiText(chinese: String, english: String): String =
  localized(LocalAppLanguage.current, chinese, english)

private fun localized(language: AppLanguage, chinese: String, english: String): String =
  if (language == AppLanguage.ENGLISH) english else chinese

private class SpeechTools(
  val speak: (String, Float, String) -> Unit,
  val listen: (String) -> Unit,
  val message: (String) -> Unit,
)

@Composable
private fun rememberSpeechTools(
  appLanguage: AppLanguage,
  onResult: (String) -> Unit,
  onMessage: (String) -> Unit,
): SpeechTools {
  val context = LocalContext.current
  val currentAppLanguage by rememberUpdatedState(appLanguage)
  val currentOnResult by rememberUpdatedState(onResult)
  val currentOnMessage by rememberUpdatedState(onMessage)
  var tts by remember { mutableStateOf<TextToSpeech?>(null) }
  var pendingLanguageTag by remember { mutableStateOf<String?>(null) }
  val speechLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (text.isNotBlank()) currentOnResult(text)
      }
    }
  fun launchSpeech(languageTag: String) {
    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, if (languageTag.startsWith("zh")) "请说中文" else "Speak English")
    runCatching { speechLauncher.launch(intent) }
      .onFailure { currentOnMessage(localized(currentAppLanguage, "当前设备没有可用的语音识别服务", "No speech recognition service is available")) }
  }
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        pendingLanguageTag?.let { languageTag ->
          pendingLanguageTag = null
          launchSpeech(languageTag)
        }
      } else {
        pendingLanguageTag = null
        currentOnMessage(localized(currentAppLanguage, "需要录音权限才能语音输入", "Microphone permission is required for voice input"))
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
      speak = { text, rate, languageTag ->
        val cleaned = text.trim()
        if (cleaned.isBlank()) {
          currentOnMessage(localized(currentAppLanguage, "没有可发音的内容", "There is no text to pronounce"))
        } else {
          val engine =
            tts
              ?: TextToSpeech(context) { status ->
                if (status != TextToSpeech.SUCCESS) currentOnMessage(localized(currentAppLanguage, "系统发音初始化失败", "Text-to-speech failed to initialize"))
              }.also {
                tts = it
              }
          engine.language = Locale.forLanguageTag(languageTag)
          engine.setSpeechRate(rate)
          engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "english-${System.currentTimeMillis()}")
        }
      },
      listen = { languageTag ->
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
          pendingLanguageTag = languageTag
          permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
          launchSpeech(languageTag)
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
    onTranslationSource = {},
    onTranslationTarget = {},
    onSwapTranslationLanguages = {},
    onRunTranslation = {},
    onTranslationText = {},
    onNotebookFilter = {},
    onToggleNotebookSort = {},
    onStudyPanel = {},
    onStudyOrderMode = {},
    onWordBook = {},
    onAppLanguage = {},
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
    onSpeak = { _, _, _ -> },
    onListen = {},
    onCamera = {},
    onMessage = {},
  )
