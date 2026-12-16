package com.nexora.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.ProfileStore
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Service(val name: String, val url: String, val mark: String, val tint: Color)
data class UserProfile(val id: String, val label: String)

private val services = listOf(
    Service("دیجی‌کالا", "https://www.digikala.com", "D", Color(0xFFE53935)),
    Service("اسنپ‌شاپ", "https://snappshop.ir", "S", Color(0xFF00A86B)),
    Service("باسلام", "https://basalam.com", "ب", Color(0xFFE28A18)),
    Service("تکنولایف", "https://www.technolife.ir", "T", Color(0xFF3867D6)),
    Service("اسنپ‌فود", "https://snappfood.ir", "F", Color(0xFFFF8A00)),
    Service("اسنپ‌مارکت", "https://snapp.market", "M", Color(0xFF00A86B)),
    Service("اُکالا", "https://okala.com", "O", Color(0xFF7B61A8)),
    Service("تپسی‌فود", "https://tapsi.food", "TF", Color(0xFFEF5B5B)),
    Service("اسنپ‌باکس", "https://snapp-box.com", "B", Color(0xFF00A86B)),
    Service("دیجی‌پی", "https://www.mydigipay.com", "P", Color(0xFF3C5CCF)),
    Service("دیوار", "https://divar.ir", "د", Color(0xFFE85D4A))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexoraApp() }
    }
}

@Composable
private fun NexoraApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nexora_local", 0) }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
    var profiles by remember { mutableStateOf(loadProfiles(prefs)) }
    var selectedProfile by remember { mutableStateOf(profiles.firstOrNull()?.id ?: "") }
    var activeService by remember { mutableStateOf<Service?>(null) }
    var showProfiles by remember { mutableStateOf(false) }
    var addDialog by remember { mutableStateOf(false) }
    var newLabel by remember { mutableStateOf("") }
    var webError by remember { mutableStateOf<String?>(null) }

    val supported = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    }
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF8B9CFF),
        secondary = Color(0xFF58D6C4),
        background = Color(0xFF0B1020),
        surface = Color(0xFF151D32)
    ) else lightColorScheme(
        primary = Color(0xFF4256C5),
        secondary = Color(0xFF008C7A),
        background = Color(0xFFF4F6FB),
        surface = Color.White
    )

    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                activeService != null -> {
                    BrowserScreen(
                        service = activeService!!,
                        profileId = selectedProfile,
                        supported = supported,
                        onBack = { activeService = null },
                        onUnsupported = { webError = it }
                    )
                }
                showProfiles -> {
                    ProfilesScreen(
                        profiles = profiles,
                        selected = selectedProfile,
                        onBack = { showProfiles = false },
                        onSelect = { selectedProfile = it; showProfiles = false },
                        onAdd = { addDialog = true },
                        onDelete = { profile ->
                            if (profiles.size > 1) {
                                runCatching {
                                    if (supported) ProfileStore.getInstance().deleteProfile(profile.id)
                                }
                                profiles = profiles.filterNot { it.id == profile.id }
                                saveProfiles(prefs, profiles)
                                if (selectedProfile == profile.id) selectedProfile = profiles.first().id
                            }
                        }
                    )
                }
                else -> HomeScreen(
                    profiles = profiles,
                    selectedProfile = profiles.firstOrNull { it.id == selectedProfile },
                    dark = dark,
                    onTheme = {
                        dark = !dark
                        prefs.edit().putBoolean("dark", dark).apply()
                    },
                    onProfiles = { showProfiles = true },
                    onService = { activeService = it }
                )
            }
        }
    }

    if (addDialog) {
        AlertDialog(
            onDismissRequest = { addDialog = false; newLabel = "" },
            title = { Text("پروفایل جدید") },
            text = {
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { newLabel = it },
                    label = { Text("نام یا شماره پروفایل") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val label = newLabel.trim()
                    if (label.isNotEmpty()) {
                        val p = UserProfile(UUID.randomUUID().toString().replace("-", ""), label)
                        profiles = profiles + p
                        saveProfiles(prefs, profiles)
                        selectedProfile = p.id
                        addDialog = false
                        newLabel = ""
                    }
                }) { Text("ایجاد") }
            },
            dismissButton = { TextButton(onClick = { addDialog = false }) { Text("انصراف") } }
        )
    }
    webError?.let {
        AlertDialog(
            onDismissRequest = { webError = null },
            title = { Text("پشتیبانی لازم نیست؟") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { webError = null }) { Text("متوجه شدم") } }
        )
    }
}

private fun loadProfiles(prefs: android.content.SharedPreferences): List<UserProfile> {
    val raw = prefs.getString("profiles", null)
    if (raw.isNullOrBlank()) {
        val first = UserProfile(UUID.randomUUID().toString().replace("-", ""), "پروفایل اصلی")
        saveProfiles(prefs, listOf(first))
        return listOf(first)
    }
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map {
            val obj = arr.getJSONObject(it)
            UserProfile(obj.getString("id"), obj.getString("label"))
        }.ifEmpty { listOf(UserProfile(UUID.randomUUID().toString().replace("-", ""), "پروفایل اصلی")) }
    }.getOrElse { listOf(UserProfile(UUID.randomUUID().toString().replace("-", ""), "پروفایل اصلی")) }
}

private fun saveProfiles(prefs: android.content.SharedPreferences, profiles: List<UserProfile>) {
    val arr = JSONArray()
    profiles.forEach {
        arr.put(JSONObject().put("id", it.id).put("label", it.label))
    }
    prefs.edit().putString("profiles", arr.toString()).apply()
}

@Composable
private fun HomeScreen(
    profiles: List<UserProfile>,
    selectedProfile: UserProfile?,
    dark: Boolean,
    onTheme: () -> Unit,
    onProfiles: () -> Unit,
    onService: (Service) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NEXORA", fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("ALL ACCOUNTS. ONE PLACE.", fontSize = 10.sp, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = onTheme) {
                Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "Theme")
            }
        }
        Spacer(Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onProfiles() },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .15f)) {
                    Text("N", Modifier.padding(12.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("پروفایل فعال", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(selectedProfile?.label ?: "انتخاب پروفایل", fontWeight = FontWeight.Bold)
                }
                Text("مدیریت ←", color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("سرویس‌ها", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("برای ورود، سرویس موردنظر را انتخاب کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(services) { service ->
                Card(
                    modifier = Modifier.fillMaxWidth().height(112.dp).clickable { onService(service) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Surface(color = service.tint.copy(alpha = .14f), shape = RoundedCornerShape(12.dp)) {
                            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                                Text(service.mark, color = service.tint, fontWeight = FontWeight.Black, fontSize = 17.sp)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(service.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Default.Language, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilesScreen(
    profiles: List<UserProfile>,
    selected: String,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onDelete: (UserProfile) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("مدیریت پروفایل‌ها", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text("هر پروفایل نشست مرورگر مستقل خودش را دارد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        profiles.forEach { p ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { onSelect(p.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.label, fontWeight = FontWeight.Bold)
                        Text(if (p.id == selected) "پروفایل فعال" else "برای انتخاب لمس کن", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    if (profiles.size > 1) {
                        IconButton(onClick = { onDelete(p) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete") }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("افزودن پروفایل")
        }
        Spacer(Modifier.height(14.dp))
        Text("نکته: نام پروفایل فقط برای تشخیص آن است؛ ورود و کد تأیید را فقط در صفحه رسمی همان سرویس انجام بده.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserScreen(
    service: Service,
    profileId: String,
    supported: Boolean,
    onBack: () -> Unit,
    onUnsupported: (String) -> Unit
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageTitle by remember { mutableStateOf(service.name) }
    var progress by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) {
        if (webView?.canGoBack() == true) webView?.goBack() else onBack()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text(pageTitle, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(service.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        if (!supported) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("جداسازی پروفایل در این WebView پشتیبانی نمی‌شود.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("برای جلوگیری از قاطی‌شدن حساب‌ها، NEXORA ورود را در این نسخه متوقف می‌کند. WebView گوشی را از فروشگاه Play به‌روز کن و دوباره امتحان کن.")
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack) { Text("بازگشت") }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        // Must be the first WebView operation before settings/navigation.
                        WebViewCompat.setProfile(this, "nexora_$profileId")
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                pageTitle = view?.title?.takeIf { it.isNotBlank() } ?: service.name
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                pageTitle = title?.takeIf { it.isNotBlank() } ?: service.name
                            }
                        }
                        loadUrl(service.url)
                        webView = this
                    }
                },
                update = { }
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }
}
