package com.drawstep.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.drawstep.app.data.AiStepPlanner
import com.drawstep.app.data.LocalStepGenerator
import com.drawstep.app.data.TutorialRepository
import com.drawstep.app.domain.DrawingTutorial
import com.drawstep.app.ui.theme.CyanAccent
import com.drawstep.app.ui.theme.InkBackground
import com.drawstep.app.ui.theme.SurfaceDark
import com.drawstep.app.ui.theme.SurfaceElevated
import com.drawstep.app.ui.theme.TextMuted
import com.drawstep.app.ui.theme.VioletPrimary
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun DrawStepApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var tutorials by remember { mutableStateOf<List<DrawingTutorial>>(emptyList()) }
    var selectedTutorial by remember { mutableStateOf<DrawingTutorial?>(null) }
    var desiredStepCount by remember { mutableIntStateOf(10) }
    var useAiMode by remember { mutableStateOf(true) }
    var serverUrl by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var loadingMessage by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        tutorials = TutorialRepository.loadAll(context)
        serverUrl = TutorialRepository.getServerUrl(context)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            if (useAiMode && serverUrl.isBlank()) {
                errorMessage = "Укажи URL сервера во вкладке «ИИ» или выбери режим «Локальный»"
                return@let
            }
            isGenerating = true
            errorMessage = null
            loadingMessage = if (useAiMode) {
                "ИИ разбирает части рисунка..."
            } else {
                "Создаём этапы локально..."
            }
            scope.launch {
                try {
                    val newTutorial = if (useAiMode) {
                        LocalStepGenerator.generateAiPartTutorial(
                            context = context,
                            imageUri = pickedUri,
                            serverUrl = serverUrl,
                            stepCount = desiredStepCount
                        )
                    } else {
                        LocalStepGenerator.generateLocalTutorial(
                            context = context,
                            imageUri = pickedUri,
                            title = "Урок ${tutorials.size + 1}",
                            stepCount = desiredStepCount
                        )
                    }
                    val updated = listOf(newTutorial) + tutorials
                    TutorialRepository.saveAll(context, updated)
                    tutorials = updated
                    selectedTutorial = newTutorial
                } catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Throwable) {
    errorMessage = e.message ?: "Не удалось обработать фото"
                } finally {
                    isGenerating = false
                }
            }
        }
    }

    if (selectedTutorial != null) {
        TutorialScreen(
            tutorial = selectedTutorial!!,
            onBack = { selectedTutorial = null }
        )
        return
    }

    Scaffold(
        containerColor = InkBackground,
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Главная") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Collections, contentDescription = null) },
                    label = { Text("Библиотека") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    label = { Text("ИИ") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    desiredStepCount = desiredStepCount,
                    onStepCountChange = { desiredStepCount = it },
                    useAiMode = useAiMode,
                    onModeChange = {
                        useAiMode = it
                        errorMessage = null
                    },
                    serverConfigured = serverUrl.isNotBlank(),
                    onOpenAiSettings = { selectedTab = 2 },
                    onCreate = { imagePicker.launch("image/*") },
                    tutorials = tutorials,
                    errorMessage = errorMessage,
                    onOpen = { selectedTutorial = it }
                )
                1 -> LibraryScreen(
                    tutorials = tutorials,
                    onOpen = { selectedTutorial = it },
                    onDelete = { toDelete ->
                        tutorials = TutorialRepository.deleteTutorial(context, toDelete, tutorials)
                    },
                    onCreate = { imagePicker.launch("image/*") }
                )
                else -> AiSettingsScreen(
                    currentUrl = serverUrl,
                    onSaveUrl = { newUrl ->
                        TutorialRepository.saveServerUrl(context, newUrl)
                        serverUrl = TutorialRepository.getServerUrl(context)
                    }
                )
            }

            if (isGenerating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = VioletPrimary)
                            Text(loadingMessage, fontWeight = FontWeight.SemiBold)
                            Text("Подожди пару секунд", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    desiredStepCount: Int,
    onStepCountChange: (Int) -> Unit,
    useAiMode: Boolean,
    onModeChange: (Boolean) -> Unit,
    serverConfigured: Boolean,
    onOpenAiSettings: () -> Unit,
    onCreate: () -> Unit,
    tutorials: List<DrawingTutorial>,
    errorMessage: String?,
    onOpen: (DrawingTutorial) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("DrawStep", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Пошаговые уроки для срисовывания на бумагу", color = TextMuted)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(30.dp))
                        Text("Новый урок по фото", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = useAiMode,
                            onClick = { onModeChange(true) },
                            label = { Text("ИИ по частям") }
                        )
                        FilterChip(
                            selected = !useAiMode,
                            onClick = { onModeChange(false) },
                            label = { Text("Локальный (офлайн)") }
                        )
                    }

                    if (useAiMode && !serverConfigured) {
                        Card(
                            onClick = onOpenAiSettings,
                            colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                "Сервер ИИ ещё не подключён. Нажми сюда, чтобы вставить URL сервера, или переключись на «Локальный».",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanAccent
                            )
                        }
                    }

                    Text(
                        "Детализация: $desiredStepCount этапов",
                        color = CyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )

                    Slider(
                        value = desiredStepCount.toFloat(),
                        onValueChange = { onStepCountChange(it.roundToInt()) },
                        valueRange = 6f..14f,
                        steps = 7
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6 to "Простой", 10 to "Средний", 14 to "Детальный").forEach { (count, label) ->
                            FilterChip(
                                selected = desiredStepCount == count,
                                onClick = { onStepCountChange(count) },
                                label = { Text("$label ($count)") }
                            )
                        }
                    }

                    Button(
                        onClick = onCreate,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Выбрать фото из галереи")
                    }

                    if (errorMessage != null) {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Text("Недавние уроки", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }

        if (tutorials.isEmpty()) {
            item {
                Text("Пока пусто. Выбери любое фото, чтобы разбить его на этапы.", color = TextMuted)
            }
        } else {
            items(tutorials.take(4), key = { it.id }) { tutorial ->
                TutorialCard(tutorial = tutorial, onClick = { onOpen(tutorial) }, onDelete = null)
            }
        }
    }
}

@Composable
private fun AiSettingsScreen(
    currentUrl: String,
    onSaveUrl: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var text by remember(currentUrl) { mutableStateOf(currentUrl) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Сервер ИИ", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(
            "Вставь URL своего сервера-посредника (например, Cloudflare Worker). Ключ Gemini хранится на сервере, а не в приложении.",
            color = TextMuted
        )

        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("URL сервера (https://...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    onSaveUrl(text)
                    statusText = "URL сохранён"
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Сохранить")
            }

            OutlinedButton(
                onClick = {
                    onSaveUrl(text)
                    isTesting = true
                    statusText = null
                    scope.launch {
                        val res = AiStepPlanner.checkHealth(text)
                        statusText = res.fold(
                            onSuccess = { it },
                            onFailure = { it.message ?: "Нет связи с сервером" }
                        )
                        isTesting = false
                    }
                },
                enabled = !isTesting,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isTesting) "Проверка..." else "Проверить")
            }
        }

        if (statusText != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    statusText!!,
                    modifier = Modifier.padding(14.dp),
                    color = CyanAccent
                )
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    tutorials: List<DrawingTutorial>,
    onOpen: (DrawingTutorial) -> Unit,
    onDelete: (DrawingTutorial) -> Unit,
    onCreate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Text("Библиотека", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        if (tutorials.isEmpty()) {
            Text("Пока нет сохранённых уроков.", color = TextMuted)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onCreate) { Text("Создать первый урок") }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(tutorials, key = { it.id }) { item ->
                    TutorialCard(
                        tutorial = item,
                        onClick = { onOpen(item) },
                        onDelete = { onDelete(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorialCard(
    tutorial: DrawingTutorial,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = File(tutorial.originalImagePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(tutorial.title, fontWeight = FontWeight.SemiBold)
                Text(tutorial.detailLevelLabel, color = TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = TextMuted)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TutorialScreen(tutorial: DrawingTutorial, onBack: () -> Unit) {
    var stepIndex by remember(tutorial.id) { mutableIntStateOf(0) }
    var showGrid by remember { mutableStateOf(true) }
    var originalOverlayAlpha by remember { mutableFloatStateOf(0f) }

    val step = tutorial.steps[stepIndex]

    Scaffold(
        containerColor = InkBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = InkBackground),
                title = {
                    Column {
                        Text(tutorial.title, fontWeight = FontWeight.Bold)
                        Text(
                            "Этап ${stepIndex + 1} из ${tutorial.steps.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VioletPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { showGrid = !showGrid }) {
                        Icon(
                            Icons.Default.GridOn,
                            contentDescription = "Сетка",
                            tint = if (showGrid) CyanAccent else TextMuted
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LinearProgressIndicator(
                progress = { (stepIndex + 1).toFloat() / tutorial.steps.size.toFloat() },
                modifier = Modifier.fillMaxWidth(),
                color = VioletPrimary
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceDark)
            ) {
                AsyncImage(
                    model = File(step.imagePath),
                    contentDescription = step.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if (originalOverlayAlpha > 0.01f) {
                    AsyncImage(
                        model = File(tutorial.originalImagePath),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(originalOverlayAlpha)
                    )
                }

                if (showGrid) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val lineColor = VioletPrimary.copy(alpha = 0.28f)
                        val w = size.width
                        val h = size.height
                        drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.5f)
                        drawLine(lineColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = 1.5f)
                        drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.5f)
                        drawLine(lineColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = 1.5f)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Сверка с фото", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                Slider(
                    value = originalOverlayAlpha,
                    onValueChange = { originalOverlayAlpha = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(tutorial.steps) { index, item ->
                    val selected = index == stepIndex
                    Surface(
                        color = if (selected) VioletPrimary else SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = 1.dp,
                                color = if (selected) CyanAccent else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { stepIndex = index }
                    ) {
                        Text(
                            text = "${item.number}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(step.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(step.instruction, style = MaterialTheme.typography.bodyLarge)
                if (step.detail.isNotBlank()) {
                    Text(step.detail, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { if (stepIndex > 0) stepIndex-- },
                    enabled = stepIndex > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Назад")
                }
                Button(
                    onClick = { if (stepIndex < tutorial.steps.lastIndex) stepIndex++ else onBack() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (stepIndex == tutorial.steps.lastIndex) "Готово" else "Далее")
                }
            }
        }
    }
}
