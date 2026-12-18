package kg.plantdoc

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import android.graphics.Bitmap
import kg.plantdoc.data.AppDatabase
import kg.plantdoc.data.Diagnosis
import kg.plantdoc.data.Settings
import kg.plantdoc.ml.DiseaseClassifier
import kg.plantdoc.ml.ImageLoader
import kg.plantdoc.ml.Prediction
import kg.plantdoc.ui.Texts
import kg.plantdoc.work.ReportWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** The screens of the app. */
sealed interface Screen {
    data object Home : Screen
    data object Analyzing : Screen
    data class Result(val photo: Bitmap, val prediction: Prediction) : Screen
    data class Uncertain(val photo: Bitmap, val prediction: Prediction) : Screen
    data object History : Screen
    data object Settings : Screen
}

class MainActivity : ComponentActivity() {

    private val classifier by lazy { DiseaseClassifier(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = Settings(applicationContext)
        val dao = AppDatabase.get(applicationContext).diagnoses()

        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF2E7D32), secondary = Color(0xFF558B2F))) {
                var screen by remember { mutableStateOf<Screen>(Screen.Home) }
                var lang by remember { mutableStateOf(settings.language) }
                val tx = Texts(lang)
                val scope = rememberCoroutineScope()
                val context = LocalContext.current
                var error by remember { mutableStateOf<String?>(null) }

                fun analyze(uri: Uri) {
                    screen = Screen.Analyzing
                    error = null
                    scope.launch {
                        val photo = withContext(Dispatchers.IO) { ImageLoader.load(context, uri) }
                        if (photo == null) {
                            error = tx.openError; screen = Screen.Home; return@launch
                        }
                        val p = withContext(Dispatchers.Default) { classifier.classify(photo) }
                        if (p.confidence < DiseaseClassifier.CONFIDENCE_THRESHOLD) {
                            screen = Screen.Uncertain(photo, p)       // FR3: no diagnosis below the threshold
                        } else {
                            screen = Screen.Result(photo, p)
                            dao.insert(Diagnosis(createdAt = System.currentTimeMillis(), crop = "potato",
                                diseaseClass = p.label, confidence = p.confidence,
                                region = settings.region, shareReport = settings.shareReports))
                            if (settings.shareReports) ReportWorker.schedule(context)
                        }
                    }
                }

                var cameraUri by remember { mutableStateOf<Uri?>(null) }
                val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
                    val u = cameraUri
                    if (ok && u != null) analyze(u)
                }
                val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) analyze(uri)
                }
                fun openCamera() {
                    val dir = File(context.cacheDir, "photos").apply { mkdirs() }
                    val file = File(dir, "leaf.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    cameraUri = uri
                    takePicture.launch(uri)
                }
                fun openGallery() = pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

                BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

                AppScaffold(tx, screen, onBack = { screen = Screen.Home }) {
                    when (val s = screen) {
                        Screen.Home -> HomeScreen(tx, error, ::openCamera, ::openGallery,
                            onHistory = { screen = Screen.History }, onSettings = { screen = Screen.Settings })
                        Screen.Analyzing -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                            CircularProgressIndicator(); Spacer(Modifier.height(12.dp)); Text(tx.analyzing)
                        }
                        is Screen.Result -> ResultScreen(tx, s.photo, s.prediction, ::openCamera)
                        is Screen.Uncertain -> UncertainScreen(tx, s.photo, s.prediction, ::openCamera)
                        Screen.History -> {
                            val items by dao.all().collectAsState(initial = emptyList())
                            HistoryScreen(tx, items)
                        }
                        Screen.Settings -> SettingsScreen(tx, settings, onLanguage = { settings.language = it; lang = it })
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) runCatching { classifier.close() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppScaffold(tx: Texts, screen: Screen, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(tx.appTitle) }, actions = {
            if (screen != Screen.Home && screen != Screen.Analyzing) TextButton(onClick = onBack) { Text(tx.back) }
        })
    }) { pad -> Column(Modifier.padding(pad).fillMaxSize()) { content() } }
}

@Composable
private fun HomeScreen(tx: Texts, error: String?, onCamera: () -> Unit, onGallery: () -> Unit,
                       onHistory: () -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(tx.homeHint, style = MaterialTheme.typography.bodyLarge)
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
        Button(onClick = onCamera, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(tx.takePhoto) }
        OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) { Text(tx.fromGallery) }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onHistory) { Text(tx.history) }
            TextButton(onClick = onSettings) { Text(tx.settings) }
        }
    }
}

@Composable
private fun PhotoPreview(photo: Bitmap) {
    Image(photo.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(220.dp))
}

@Composable
private fun ResultScreen(tx: Texts, photo: Bitmap, p: Prediction, onNewPhoto: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PhotoPreview(photo)
        val sick = p.label != "healthy"
        Text(tx.diseaseName(p.label), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            color = if (sick) Color(0xFFB71C1C) else Color(0xFF2E7D32))
        Text("${tx.confidence}: ${(p.confidence * 100).roundToInt()}%   ·   ${tx.analysisTime}: ${p.inferenceMs} ms",
            style = MaterialTheme.typography.bodySmall)
        Card { Column(Modifier.padding(12.dp)) {
            Text(tx.symptoms, fontWeight = FontWeight.Bold)
            Text(tx.symptomsOf(p.label))
        } }
        Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tx.whatToDo, fontWeight = FontWeight.Bold)
            tx.actionsOf(p.label).forEachIndexed { i, a -> Text("${i + 1}. $a") }
        } }
        Text(tx.disclaimer, style = MaterialTheme.typography.bodySmall)
        Button(onClick = onNewPhoto, modifier = Modifier.fillMaxWidth()) { Text(tx.newPhoto) }
    }
}

@Composable
private fun UncertainScreen(tx: Texts, photo: Bitmap, p: Prediction, onNewPhoto: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PhotoPreview(photo)
        Text(tx.uncertainTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(tx.uncertainTips)
        Text("${tx.confidence}: ${(p.confidence * 100).roundToInt()}%   ·   ${tx.analysisTime}: ${p.inferenceMs} ms",
            style = MaterialTheme.typography.bodySmall)
        Button(onClick = onNewPhoto, modifier = Modifier.fillMaxWidth()) { Text(tx.newPhoto) }
    }
}

@Composable
private fun HistoryScreen(tx: Texts, items: List<Diagnosis>) {
    if (items.isEmpty()) {
        Text(tx.historyEmpty, Modifier.padding(24.dp)); return
    }
    val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        items(items, key = { it.id }) { d ->
            Column(Modifier.padding(vertical = 10.dp)) {
                Text(tx.diseaseName(d.diseaseClass), fontWeight = FontWeight.Bold)
                val status = when { !d.shareReport -> tx.notShared; d.reportSent -> tx.sent; else -> tx.waiting }
                Text("${fmt.format(Date(d.createdAt))} · ${(d.confidence * 100).roundToInt()}% · $status",
                    style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun SettingsScreen(tx: Texts, settings: Settings, onLanguage: (String) -> Unit) {
    var region by remember { mutableStateOf(settings.region) }
    var share by remember { mutableStateOf(settings.shareReports) }
    var lang by remember { mutableStateOf(settings.language) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tx.language, fontWeight = FontWeight.Bold)
        listOf("ky" to "Кыргызча", "ru" to "Русский").forEach { (code, name) ->
            Row(Modifier.fillMaxWidth().clickable { lang = code; onLanguage(code) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = lang == code, onClick = { lang = code; onLanguage(code) }); Text(name)
            }
        }
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tx.shareTitle, fontWeight = FontWeight.Bold)
                Text(tx.shareExplain, style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = share, onCheckedChange = { share = it; settings.shareReports = it })
        }
        HorizontalDivider()
        Text(tx.region, fontWeight = FontWeight.Bold)
        Settings.REGIONS.forEach { (key, names) ->
            Row(Modifier.fillMaxWidth().clickable { region = key; settings.region = key }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = region == key, onClick = { region = key; settings.region = key })
                Text(tx.regionName(names))
            }
        }
        Spacer(Modifier.size(24.dp))
    }
}
