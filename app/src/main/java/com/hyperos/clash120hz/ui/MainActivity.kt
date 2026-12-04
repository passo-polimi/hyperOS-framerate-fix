package com.hyperos.clash120hz.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hyperos.clash120hz.core.FixManager
import com.hyperos.clash120hz.core.FixStatus
import com.hyperos.clash120hz.core.LogEntry
import com.hyperos.clash120hz.service.ClashDetectionService
import com.hyperos.clash120hz.shizuku.ShizukuHelper
import com.hyperos.clash120hz.shizuku.ShizukuStatus
import com.hyperos.clash120hz.ui.theme.AccentCyan
import com.hyperos.clash120hz.ui.theme.BgDark
import com.hyperos.clash120hz.ui.theme.BorderDark
import com.hyperos.clash120hz.ui.theme.ErrorRed
import com.hyperos.clash120hz.ui.theme.HyperOS120HzTheme
import com.hyperos.clash120hz.ui.theme.PrimaryBlue
import com.hyperos.clash120hz.ui.theme.SuccessGreen
import com.hyperos.clash120hz.ui.theme.SurfaceDark
import com.hyperos.clash120hz.ui.theme.SurfaceElevatedDark
import com.hyperos.clash120hz.ui.theme.TextMuted
import com.hyperos.clash120hz.ui.theme.TextPrimary
import com.hyperos.clash120hz.ui.theme.TextSecondary
import com.hyperos.clash120hz.ui.theme.WarningAmber
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperOS120HzTheme {
                MainScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ShizukuHelper.refreshStatus()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val shizukuStatus by ShizukuHelper.status.collectAsState()
    val isAutoFixEnabled by FixManager.isAutoFixEnabled.collectAsState()
    val isFixing by FixManager.isFixing.collectAsState()
    val logEntries by FixManager.logEntries.collectAsState()

    var isAccessibilityEnabled by remember {
        mutableStateOf(checkAccessibilityEnabled(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ShizukuHelper.refreshStatus()
                isAccessibilityEnabled = checkAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BgDark,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(PrimaryBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlashOn,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "HyperOS 120Hz Fixer",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "HyperOS LTPO • 120Hz Optimizer",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        ShizukuHelper.refreshStatus()
                        isAccessibilityEnabled = checkAccessibilityEnabled(context)
                    }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Aggiorna stato",
                            tint = TextSecondary
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
            // Status Cards
            item {
                ShizukuStatusCard(
                    status = shizukuStatus,
                    onRequestPermission = { ShizukuHelper.requestPermission() },
                    onOpenShizuku = { openShizukuApp(context) }
                )
            }

            item {
                AccessibilityStatusCard(
                    isEnabled = isAccessibilityEnabled,
                    onOpenSettings = { openAccessibilitySettings(context) }
                )
            }

            // Controls & Trigger
            item {
                ActionCard(
                    isFixing = isFixing,
                    isShizukuReady = shizukuStatus == ShizukuStatus.AUTHORIZED,
                    isAutoFixEnabled = isAutoFixEnabled,
                    onToggleAutoFix = { FixManager.setAutoFixEnabled(it) },
                    onApplyFixNow = {
                        scope.launch {
                            FixManager.triggerFix(force = true, source = "Manuale")
                        }
                    }
                )
            }

            // Logs Header & List
            item {
                LogHeader(
                    logCount = logEntries.size,
                    onClearLogs = { FixManager.clearLogs() }
                )
            }

            if (logEntries.isEmpty()) {
                item {
                    EmptyLogCard()
                }
            } else {
                items(logEntries, key = { it.id }) { entry ->
                    LogItemCard(entry)
                }
            }
        }
    }
}

@Composable
fun ShizukuStatusCard(
    status: ShizukuStatus,
    onRequestPermission: () -> Unit,
    onOpenShizuku: () -> Unit
) {
    val (badgeText, badgeColor, icon, title, desc) = when (status) {
        ShizukuStatus.AUTHORIZED -> StatusCardInfo(
            "ATTIVO",
            SuccessGreen,
            Icons.Default.CheckCircle,
            "Shizuku Connesso",
            "Privilegi Shell (UID 2000) operativi."
        )
        ShizukuStatus.PERMISSION_REQUIRED -> StatusCardInfo(
            "AUTORIZZAZIONE",
            WarningAmber,
            Icons.Default.Warning,
            "Permesso Mancante",
            "Shizuku è attivo ma richiede il consenso dell'utente."
        )
        ShizukuStatus.UNAVAILABLE -> StatusCardInfo(
            "NON AVVIATO",
            ErrorRed,
            Icons.Default.Error,
            "Shizuku Disconnesso",
            "Avvia il servizio Shizuku tramite Wireless Debugging."
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = icon, contentDescription = null, tint = badgeColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = title, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                }
                StatusBadge(text = badgeText, color = badgeColor)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(text = desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

            if (status == ShizukuStatus.PERMISSION_REQUIRED) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Concedi Permesso Shizuku", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            } else if (status == ShizukuStatus.UNAVAILABLE) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenShizuku,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Apri App Shizuku", color = AccentCyan)
                }
            }
        }
    }
}

@Composable
fun AccessibilityStatusCard(
    isEnabled: Boolean,
    onOpenSettings: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isEnabled) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isEnabled) SuccessGreen else WarningAmber
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Rilevamento Clash Royale",
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                }
                StatusBadge(
                    text = if (isEnabled) "ATTIVO" else "DISATTIVATO",
                    color = if (isEnabled) SuccessGreen else WarningAmber
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isEnabled) {
                    "AccessibilityService in ascolto degli eventi per com.supercell.clashroyale."
                } else {
                    "Abilita il servizio nelle impostazioni per consentire il fix automatico ad ogni avvio."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            if (!isEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Apri Impostazioni Accessibilità", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun ActionCard(
    isFixing: Boolean,
    isShizukuReady: Boolean,
    isAutoFixEnabled: Boolean,
    onToggleAutoFix: (Boolean) -> Unit,
    onApplyFixNow: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Pannello di Controllo",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Manual Apply Button
            Button(
                onClick = onApplyFixNow,
                enabled = !isFixing && isShizukuReady,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    disabledContainerColor = SurfaceElevatedDark
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isFixing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Esecuzione comandi in corso...")
                } else {
                    Icon(imageVector = Icons.Default.FlashOn, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Applica Fix Adesso (120Hz)", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Auto-Fix Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevatedDark)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fix Automatico al Lancio",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Azzera Powerkeeper quando Clash Royale va in primo piano",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isAutoFixEnabled,
                    onCheckedChange = onToggleAutoFix,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PrimaryBlue
                    )
                )
            }
        }
    }
}

@Composable
fun LogHeader(logCount: Int, onClearLogs: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Cronologia Interventi",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            if (logCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SurfaceElevatedDark)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$logCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentCyan
                    )
                }
            }
        }
        if (logCount > 0) {
            IconButton(onClick = onClearLogs) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Pulisci log",
                    tint = TextMuted
                )
            }
        }
    }
}

@Composable
fun EmptyLogCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderDark, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = TextMuted)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Nessun intervento eseguito finora. Tocca 'Applica Fix Adesso' o avvia Clash Royale.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
    }
}

@Composable
fun LogItemCard(entry: LogEntry) {
    var isExpanded by remember { mutableStateOf(false) }

    val statusColor = when (entry.status) {
        FixStatus.SUCCESS -> SuccessGreen
        FixStatus.FAILURE -> ErrorRed
        FixStatus.SKIPPED -> WarningAmber
        FixStatus.RUNNING -> AccentCyan
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
            .clickable { isExpanded = !isExpanded },
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = entry.formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SurfaceElevatedDark)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = entry.source,
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCyan
                        )
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )

            AnimatedVisibility(visible = isExpanded && entry.details.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(BgDark)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.details.forEach { detail ->
                        Column {
                            Text(
                                text = "$ ${detail.command}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = if (detail.isSuccess) AccentCyan else ErrorRed,
                                fontWeight = FontWeight.Bold
                            )
                            if (detail.output.isNotEmpty()) {
                                Text(
                                    text = detail.output,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

data class StatusCardInfo(
    val badgeText: String,
    val badgeColor: Color,
    val icon: ImageVector,
    val title: String,
    val desc: String
)

private fun checkAccessibilityEnabled(context: Context): Boolean {
    if (ClashDetectionService.isServiceRunning) return true
    val expected = ComponentName(context, ClashDetectionService::class.java)
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
        val next = splitter.next()
        val component = ComponentName.unflattenFromString(next)
        if (component != null && component == expected) {
            return true
        }
    }
    return false
}

private fun openAccessibilitySettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

private fun openShizukuApp(context: Context) {
    try {
        val intent = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            ?: context.packageManager.getLaunchIntentForPackage("moe.shizuku.manager")
        if (intent != null) {
            context.startActivity(intent)
        }
    } catch (_: Exception) {}
}
