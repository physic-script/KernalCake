package com.kernelcake.root

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Bg = Color(0xFF101116)
private val Panel = Color(0xFF1B1E27)
private val Accent = Color(0xFFB88CFF)
private val Mint = Color(0xFF9BE7C4)
private val Muted = Color(0xFFA8ACB8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bridge = AdbBridge(applicationContext)
        setContent { KernelCakeApp(bridge) }
    }
}

private enum class Page(val label: String) { HOME("Home"), TERMINAL("Terminal"), DIAGNOSTICS("Diagnostics"), CAKEBLOCK("CakeBlock") }

@Composable
private fun KernelCakeApp(adb: AdbBridge) {
    var page by remember { mutableStateOf(Page.HOME) }
    var pairingCode by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("ADB not connected") }
    var shellId by remember { mutableStateOf("Not checked") }
    var build by remember { mutableStateOf("Not read") }
    var kernel by remember { mutableStateOf("Not read") }
    var busy by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf("KernelCake 0.4 • CakeShell\nConnect Wireless debugging to use the ADB shell.") }
    var command by remember { mutableStateOf("id") }
    var showRootWarning by remember { mutableStateOf(false) }
    var rootMessage by remember { mutableStateOf("Root has not been attempted.") }
    val scope = rememberCoroutineScope()
    val connected = adb.isConnected
    val supportedBuild = build == AdbBridge.TARGET_BUILD && kernel == AdbBridge.TARGET_KERNEL

    fun launchJob(block: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            val result = try { withContext(Dispatchers.IO) { block() } }
            catch (e: Exception) { "ERROR: ${e.message ?: e.javaClass.simpleName}" }
            output += "\n\n$result"
            busy = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, secondary = Mint, background = Bg, surface = Panel)) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                Page.values().forEach { item ->
                    NavigationBarItem(selected = page == item, onClick = { page = item },
                        icon = { Icon(when(item) { Page.HOME -> Icons.Default.Home; Page.TERMINAL -> Icons.Default.Terminal; Page.DIAGNOSTICS -> Icons.Default.MonitorHeart; Page.CAKEBLOCK -> Icons.Default.Shield }, contentDescription = item.label) },
                        label = { Text(item.label) })
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Bg).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Header(when(page) { Page.HOME -> "Root prototype"; Page.TERMINAL -> "ADB terminal"; Page.DIAGNOSTICS -> "Firmware diagnostics"; Page.CAKEBLOCK -> "Update monitor" })
                when(page) {
                    Page.HOME -> {
                        InfoCard("ADB CONNECTION", status)
                        OutlinedTextField(value = pairingCode, onValueChange = { pairingCode = it.take(6) }, label = { Text("6-digit pairing code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !busy && pairingCode.length >= 6, onClick = { launchJob { val s=adb.pair(pairingCode); status=s; s } }, modifier=Modifier.weight(1f)) { Text("Pair") }
                            OutlinedButton(enabled = !busy, onClick = { launchJob { val s=adb.connect(); status=s; s } }, modifier=Modifier.weight(1f)) { Text("Connect") }
                        }
                        Button(enabled = !busy && connected, onClick = { launchJob { build=adb.shell("getprop ro.build.version.incremental").trim(); kernel=adb.shell("uname -r").trim(); shellId=adb.shell("id").trim(); "Device scan complete." } }, modifier=Modifier.fillMaxWidth()) { Text("Scan headset") }
                        InfoCard("ADB SHELL ID", shellId)
                        InfoCard("ROOT ENGINE TARGET", "Quest 3 • build ${AdbBridge.TARGET_BUILD}\nKernel ${AdbBridge.TARGET_KERNEL}\nThis is a historical, vulnerable research build. The exploit is patched in newer firmware.")
                        InfoCard("DETECTED DEVICE", "Build: $build\nKernel: $kernel\nExact match: ${if(supportedBuild) "YES" else "NO — root button locked"}")
                        Button(enabled = !busy && connected && supportedBuild, onClick = { showRootWarning = true }, modifier=Modifier.fillMaxWidth()) { Text("Start root (ADB shell)") }
                        InfoCard("ROOT RESULT", rootMessage)
                        InfoCard("IMPORTANT", "This first prototype uses FuguQuest's temporary --adb-root mode. It roots new ADB shell sessions, not the APK process, and leaves SELinux permissive until reboot. It does not install Magisk or su.")
                        OutlinedButton(enabled = !busy && connected, onClick = { launchJob { val r=adb.shell("reboot"); rootMessage="Reboot requested. Temporary RAM-only root should clear during reboot."; r } }, modifier=Modifier.fillMaxWidth()) { Text("Reboot / clear temporary root") }
                    }
                    Page.TERMINAL -> {
                        InfoCard("SHELL MODE", if(connected) "Connected through Wireless ADB. Shell identity: $shellId" else "Not connected. Pair Wireless debugging from Home first.")
                        Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF080A0E))) { Text(output, Modifier.fillMaxWidth().padding(12.dp), color=Mint, fontFamily=FontFamily.Monospace, fontSize=12.sp) }
                        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            BasicTextField(value=command, onValueChange={command=it}, modifier=Modifier.weight(1f).background(Panel).padding(12.dp), singleLine=true, textStyle=androidx.compose.ui.text.TextStyle(color=Color.White,fontFamily=FontFamily.Monospace))
                            Button(enabled=!busy && connected && command.isNotBlank(), onClick={ val cmd=command; launchJob { "$ $cmd\n${adb.shell(cmd)}" } }) { Text(if(busy) "..." else "Run") }
                        }
                    }
                    Page.DIAGNOSTICS -> {
                        InfoCard("MODEL", "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                        InfoCard("ANDROID", "${Build.VERSION.RELEASE} • API ${Build.VERSION.SDK_INT}")
                        InfoCard("FIRMWARE BUILD", build)
                        InfoCard("KERNEL", kernel)
                        InfoCard("ADB SHELL ID", shellId)
                        InfoCard("TARGET COMPATIBILITY", if(supportedBuild) "Exact FuguQuest target match." else "Not compatible with the bundled target. The root action remains disabled.")
                        InfoCard("ROOT VS APK", "ADB shell UID 0 does not mean the KernelCake application itself runs as root. The app continues to run under its normal Android UID.")
                    }
                    Page.CAKEBLOCK -> {
                        InfoCard("OTA BLOCKING", "Not implemented. This APK does not disable Meta updates.")
                        InfoCard("SAFETY", "Do not downgrade or block security updates just to reach this historical target. A normal app cannot reliably block every Meta update path.")
                    }
                }
            }
        }
    }

    if(showRootWarning) AlertDialog(onDismissRequest={showRootWarning=false}, title={Text("Temporary root warning")}, text={Text("The bundled research exploit targets only the exact Quest 3 build and kernel shown. It temporarily changes kernel security state and leaves SELinux permissive. A reboot is the recovery path. Continue only on a headset you own and have backed up.")}, confirmButton={ TextButton(onClick={ showRootWarning=false; launchJob { val r=adb.runRootEngine(); rootMessage=r; r } }) { Text("I understand — run") } }, dismissButton={TextButton(onClick={showRootWarning=false}) { Text("Cancel") }})
}

@Composable private fun Header(subtitle:String) { Column(verticalArrangement=Arrangement.spacedBy(4.dp)) { Text("KernelCake",color=Color.White,fontSize=30.sp,fontWeight=FontWeight.Bold); Text("VERSION 0.4 • $subtitle".uppercase(),color=Accent,fontSize=10.sp,letterSpacing=1.5.sp) } }
@Composable private fun InfoCard(title:String,body:String) { Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) { Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) { Text(title,color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.2.sp); Text(body,color=Color.White,lineHeight=19.sp,fontSize=13.sp) } } }
