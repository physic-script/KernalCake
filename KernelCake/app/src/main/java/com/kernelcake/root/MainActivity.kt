package com.kernelcake.root

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private val Bg = Color(0xFF101116)
private val Panel = Color(0xFF1B1E27)
private val Accent = Color(0xFFB88CFF)
private val Mint = Color(0xFF9BE7C4)
private val Muted = Color(0xFFA8ACB8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KernelCakeApp() }
    }
}

private enum class Page(val label: String) {
    HOME("Home"), TERMINAL("Terminal"), DIAGNOSTICS("Diagnostics"), CAKEBLOCK("CakeBlock")
}

@Composable
private fun KernelCakeApp() {
    var page by remember { mutableStateOf(Page.HOME) }
    var rootStatus by remember { mutableStateOf("Not checked") }
    var suStatus by remember { mutableStateOf("Not checked") }
    var checking by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, secondary = Mint, background = Bg, surface = Panel
    )) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    Page.values().forEach { item ->
                        NavigationBarItem(
                            selected = page == item, onClick = { page = item },
                            icon = {
                                Icon(when (item) {
                                    Page.HOME -> Icons.Default.Home
                                    Page.TERMINAL -> Icons.Default.Terminal
                                    Page.DIAGNOSTICS -> Icons.Default.MonitorHeart
                                    Page.CAKEBLOCK -> Icons.Default.Shield
                                }, contentDescription = item.label)
                            },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (page) {
                    Page.HOME -> HomeScreen(rootStatus, suStatus, { checking = true }, checking)
                    Page.TERMINAL -> TerminalScreen()
                    Page.DIAGNOSTICS -> DiagnosticsScreen(rootStatus, suStatus)
                    Page.CAKEBLOCK -> CakeBlockScreen()
                }
            }
        }
    }

    LaunchedEffect(checking) {
        if (checking) {
            val result = withContext(Dispatchers.IO) { RootProbe.check() }
            rootStatus = result.first
            suStatus = result.second
            checking = false
        }
    }
}

@Composable
private fun Header(subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("KernelCake", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(subtitle.uppercase(), color = Accent, fontSize = 11.sp, letterSpacing = 2.sp)
    }
}

@Composable
private fun HomeScreen(rootStatus: String, suStatus: String, onCheck: () -> Unit, checking: Boolean) {
    Column(Modifier.fillMaxSize().background(Bg).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("Quest root manager • v0.1")
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ROOT STATUS", color = Muted, fontSize = 12.sp, letterSpacing = 2.sp)
                Text(rootStatus, color = if (rootStatus == "ROOT AVAILABLE") Mint else Color.White,
                    fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("SU check: $suStatus", color = Muted)
                Button(onClick = onCheck, enabled = !checking) {
                    if (checking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Check root")
                }
            }
        }
        InfoCard("DEVICE", "Model: ${Build.MODEL}\nManufacturer: ${Build.MANUFACTURER}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        InfoCard("V0.1", "Device information, app-shell terminal, root/SU probe and update-monitor information.")
        Text("This APK does not install root or block system updates.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(body, color = Color.White, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun TerminalScreen() {
    var command by remember { mutableStateOf("id") }
    var output by remember { mutableStateOf("CakeShell ready. Commands run as the app's Android UID, not as root.") }
    var busy by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<String>() }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header("CakeShell")
        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF080A0E))) {
            LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
                item {
                    Text(output, color = Mint, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("HISTORY", color = Muted, fontSize = 10.sp)
                }
                items(history.asReversed()) { old ->
                    Text(old, color = Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicTextField(
                value = command, onValueChange = { command = it },
                modifier = Modifier.weight(1f).background(Panel, RoundedCornerShape(10.dp)).padding(12.dp),
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontFamily = FontFamily.Monospace)
            )
            Button(enabled = !busy && command.isNotBlank(), onClick = {
                history.add("$ $command")
                busy = true
            }) { Text(if (busy) "..." else "Run") }
        }
        LaunchedEffect(busy) {
            if (busy) {
                output = withContext(Dispatchers.IO) { ShellRunner.run(command) }
                busy = false
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(rootStatus: String, suStatus: String) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Header("Root diagnostics")
        InfoCard("ROOT EXECUTION", rootStatus)
        InfoCard("SU BINARY", suStatus)
        InfoCard("DEVICE", "Model: ${Build.MODEL}\nDevice: ${Build.DEVICE}\nProduct: ${Build.PRODUCT}\nBuild: ${Build.DISPLAY}\nAndroid: ${Build.VERSION.RELEASE}\nAPI: ${Build.VERSION.SDK_INT}")
        InfoCard("NOTE", "A visible su file does not prove root works. KernelCake tests whether a privileged command can run.")
    }
}

@Composable
private fun CakeBlockScreen() {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Header("CakeBlock • update monitor")
        InfoCard("UPDATE CONTROL", "NOT ACTIVE — this APK does not have permission to disable or block Meta system updates.")
        InfoCard("WHY", "A normal third-party app cannot reliably control Quest OTA updates. Enforcement generally requires supported privileged system access, and Meta can change update mechanisms between firmware versions.")
        InfoCard("SAFE FUNCTIONALITY", "This screen reports that update blocking is not implemented. A later version can monitor firmware/build changes and compare known compatibility records.")
        InfoCard("WARNING", "Blocking security updates can leave the headset exposed to known vulnerabilities.")
    }
}

private object RootProbe {
    fun check(): Pair<String, String> {
        val suPath = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su")
            .firstOrNull { java.io.File(it).exists() }
        val result = ShellRunner.run("su -c id", timeoutSeconds = 5)
        val isRoot = result.contains("uid=0") && !result.contains("not found") && !result.contains("denied")
        val su = when {
            isRoot -> "SU EXECUTION WORKS"
            suPath != null -> "Found at $suPath, execution not confirmed"
            result.contains("not found") -> "Not found"
            else -> "No working SU access detected"
        }
        return (if (isRoot) "ROOT AVAILABLE" else "NOT ROOTED / ROOT NOT ACCESSIBLE") to su
    }
}

private object ShellRunner {
    fun run(command: String, timeoutSeconds: Long = 10): String {
        if (command.isBlank()) return "Enter a command."
        return try {
            val process = ProcessBuilder("/system/bin/sh", "-c", command).redirectErrorStream(true).start()
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                "Command timed out after $timeoutSeconds seconds."
            } else {
                val text = process.inputStream.bufferedReader().use { it.readText() }
                "exit=${process.exitValue()}\n$text".ifBlank { "Command finished with no output." }
            }
        } catch (e: Exception) {
            "Command error: ${e.message ?: e.javaClass.simpleName}"
        }
    }
}
