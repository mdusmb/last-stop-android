package com.clapped.laststop

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.clapped.laststop.ui.theme.LastStopTheme
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import net.openid.appauth.TokenRequest
import net.openid.appauth.TokenResponse
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MainActivity : ComponentActivity() {
    private lateinit var gmailImporter: GmailImporter

    private val gmailAuthLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        gmailImporter.onAuthorizationResult(result.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gmailImporter = GmailImporter(this, gmailAuthLauncher)
        enableEdgeToEdge()
        PackageStatusNotifications.ensureChannel(this)
        PackageRefreshWorker.schedule(this)
        setContent {
            LastStopRoot(
                onConnectGmail = {
                    gmailImporter.importPackages()
                }
            )
        }
    }

    override fun onDestroy() {
        gmailImporter.dispose()
        super.onDestroy()
    }
}

@Composable
private fun LastStopRoot(
    onConnectGmail: suspend () -> List<TrackedPackage> = { emptyList() }
) {
    val context = LocalContext.current
    var selectedDisplay by remember { mutableStateOf(AppearanceStore.display(context)) }

    LastStopColors.use(selectedDisplay)
    LastStopTheme(
        darkTheme = selectedDisplay == AppearanceDisplayOption.Dark,
        dynamicColor = false
    ) {
        LastStopApp(
            selectedDisplay = selectedDisplay,
            onDisplayChange = { selectedDisplay = it },
            onConnectGmail = onConnectGmail
        )
    }
}

@Composable
private fun LastStopApp(
    selectedDisplay: AppearanceDisplayOption,
    onDisplayChange: (AppearanceDisplayOption) -> Unit,
    onConnectGmail: suspend () -> List<TrackedPackage> = { emptyList() }
) {
    var selectedTab by remember { mutableStateOf(AppTab.Track) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var trackedPackages by remember { mutableStateOf(PackageStore.load(context)) }
    var selectedPackageId by remember { mutableStateOf<String?>(null) }
    var isShowingAddresses by remember { mutableStateOf(false) }
    var isShowingConnectedAccounts by remember { mutableStateOf(false) }
    var isShowingAppearance by remember { mutableStateOf(false) }
    var isShowingNotifications by remember { mutableStateOf(false) }
    var addressSummary by remember { mutableStateOf(AddressStore.summary(context)) }
    var gmailNotice by remember { mutableStateOf<GmailImportNotice?>(null) }
    var isRefreshingToday by remember { mutableStateOf(false) }
    var isRefreshingPackage by remember { mutableStateOf(false) }

    fun persist(packages: List<TrackedPackage>) {
        trackedPackages = packages
        PackageStore.save(context, packages)
    }

    suspend fun refreshPackageNow(packageId: String) {
        val packageItem = trackedPackages.firstOrNull { it.id == packageId } ?: return
        val refreshed = AfterShipClient.refresh(packageItem)
        persist(trackedPackages.map { if (it.id == packageId) refreshed else it })
    }

    fun refreshPackage(packageId: String) {
        coroutineScope.launch { refreshPackageNow(packageId) }
    }

    fun refreshAllPackages() {
        if (isRefreshingToday) return
        coroutineScope.launch {
            isRefreshingToday = true
            try {
                val currentPackages = trackedPackages
                val refreshedPackages = currentPackages.map { packageItem -> AfterShipClient.refresh(packageItem) }
                persist(refreshedPackages)
            } finally {
                isRefreshingToday = false
            }
        }
    }

    fun addPackage(packageItem: TrackedPackage) {
        persist(listOf(packageItem) + trackedPackages)
        selectedTab = AppTab.Track
        refreshPackage(packageItem.id)
    }

    fun renamePackage(packageId: String, name: String) {
        val trimmed = name.trim().ifBlank { null }
        persist(trackedPackages.map { if (it.id == packageId) it.copy(customName = trimmed) else it })
    }

    fun deletePackage(packageId: String) {
        selectedPackageId = null
        persist(trackedPackages.filterNot { it.id == packageId })
    }

    fun updatePackageCarrier(packageId: String, carrier: CarrierGuess) {
        persist(
            trackedPackages.map { packageItem ->
                if (packageItem.id == packageId) {
                    packageItem.copy(carrier = carrier, trackingError = null)
                } else {
                    packageItem
                }
            }
        )
    }

    fun connectGmail() {
        coroutineScope.launch {
            try {
                val importedPackages = onConnectGmail()
                val existingNumbers = trackedPackages.map { it.trackingNumber }.toSet()
                val newPackages = importedPackages.filterNot { it.trackingNumber in existingNumbers }

                if (newPackages.isEmpty()) {
                    gmailNotice = GmailImportNotice(
                        title = "No new packages found",
                        message = "Gmail connected, but Last Stop did not find any new tracking numbers in recent delivery emails."
                    )
                    return@launch
                }

                persist(newPackages + trackedPackages)
                selectedTab = AppTab.Track
                gmailNotice = GmailImportNotice(
                    title = "Imported from Gmail",
                    message = "Added ${newPackages.size} package${if (newPackages.size == 1) "" else "s"} from recent delivery emails."
                )
                newPackages.forEach { refreshPackage(it.id) }
            } catch (error: Exception) {
                gmailNotice = GmailImportNotice(
                    title = "Gmail connection unavailable",
                    message = error.localizedMessage ?: "Last Stop could not connect to Gmail."
                )
            }
        }
    }

    val selectedPackage = trackedPackages.firstOrNull { it.id == selectedPackageId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LastStopColors.Ink)
    ) {
        if (selectedPackage != null) {
            BackHandler { selectedPackageId = null }
            PackageDetailScreen(
                packageItem = selectedPackage,
                onBack = { selectedPackageId = null },
                onRename = { renamePackage(selectedPackage.id, it) },
                onDelete = { deletePackage(selectedPackage.id) },
                onCarrierChange = { updatePackageCarrier(selectedPackage.id, it) },
                isRefreshing = isRefreshingPackage,
                onRefresh = {
                    if (!isRefreshingPackage) {
                        coroutineScope.launch {
                            isRefreshingPackage = true
                            try {
                                refreshPackageNow(selectedPackage.id)
                            } finally {
                                isRefreshingPackage = false
                            }
                        }
                    }
                }
            )
        } else if (isShowingAddresses) {
            fun closeAddresses() {
                addressSummary = AddressStore.summary(context)
                isShowingAddresses = false
            }
            BackHandler { closeAddresses() }
            AddressBookScreen(onBack = ::closeAddresses)
        } else if (isShowingConnectedAccounts) {
            BackHandler { isShowingConnectedAccounts = false }
            ConnectedAccountsScreen(
                onBack = { isShowingConnectedAccounts = false },
                onConnectGmail = {
                    isShowingConnectedAccounts = false
                    connectGmail()
                }
            )
        } else if (isShowingAppearance) {
            BackHandler { isShowingAppearance = false }
            AppearanceScreen(
                selectedDisplay = selectedDisplay,
                onDisplayChange = onDisplayChange,
                onBack = { isShowingAppearance = false }
            )
        } else if (isShowingNotifications) {
            BackHandler { isShowingNotifications = false }
            NotificationsScreen(onBack = { isShowingNotifications = false })
        } else {
            val mainContent: @Composable () -> Unit = {
                PullToRefreshScaffold(
                    isRefreshing = isRefreshingToday,
                    onRefresh = ::refreshAllPackages,
                    enabled = selectedTab == AppTab.Track && !isRefreshingToday,
                    modifier = Modifier.fillMaxSize()
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Header(selectedTab, trackedPackages)

                    when (selectedTab) {
                        AppTab.Track -> TrackDashboard(
                            trackedPackages = trackedPackages,
                            onAddPackage = { selectedTab = AppTab.Add },
                            onConnectGmail = ::connectGmail,
                            onSelectPackage = { selectedPackageId = it.id }
                        )
                        AppTab.Map -> LiveMapScreen(
                            trackedPackages = trackedPackages,
                            onAddPackage = { selectedTab = AppTab.Add }
                        )
                        AppTab.Add -> AddPackageScreen(
                            onOpenConnectedAccounts = { isShowingConnectedAccounts = true },
                            onTrackPackage = ::addPackage,
                            isAlreadyTracked = { number ->
                                trackedPackages.any { it.fullTrackingNumber == number }
                            }
                        )
                        AppTab.Alerts -> AlertsScreen(
                            trackedPackages = trackedPackages,
                            onAddPackage = { selectedTab = AppTab.Add }
                        )
                        AppTab.Account -> AccountScreen(
                            trackedPackages = trackedPackages,
                            addressSummary = addressSummary,
                            onOpenConnectedAccounts = { isShowingConnectedAccounts = true },
                            onOpenAppearance = { isShowingAppearance = true },
                            onOpenNotifications = { isShowingNotifications = true },
                            onOpenAddresses = { isShowingAddresses = true }
                        )
                    }
                }
                }
            }

            mainContent()

            BottomNavigation(
                selectedTab = selectedTab,
                onSelectedTab = { selectedTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 28.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
            )
        }

        gmailNotice?.let { notice ->
            AlertDialog(
                onDismissRequest = { gmailNotice = null },
                confirmButton = {
                    TextButton(onClick = { gmailNotice = null }) {
                        Text("OK")
                    }
                },
                title = { Text(notice.title) },
                text = { Text(notice.message) }
            )
        }
    }
}

@Composable
private fun Header(selectedTab: AppTab, trackedPackages: List<TrackedPackage>) {
    val subtitle = when (selectedTab) {
        AppTab.Track -> if (trackedPackages.isEmpty()) "No active packages" else "${trackedPackages.size} active package${if (trackedPackages.size == 1) "" else "s"}"
        AppTab.Map -> if (trackedPackages.isEmpty()) "No deliveries moving now" else "${trackedPackages.size} active delivery${if (trackedPackages.size == 1) "" else "s"}"
        AppTab.Account -> "${trackedPackages.size} total package${if (trackedPackages.size == 1) "" else "s"}"
        else -> selectedTab.subtitle
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = selectedTab.title,
                color = LastStopColors.Text,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 38.sp
            )
            Text(
                text = subtitle,
                color = LastStopColors.Muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(LastStopColors.Panel)
                .border(1.dp, LastStopColors.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("MD", color = LastStopColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TrackDashboard(
    trackedPackages: List<TrackedPackage>,
    onAddPackage: () -> Unit,
    onConnectGmail: () -> Unit,
    onSelectPackage: (TrackedPackage) -> Unit
) {
    val activePackages = trackedPackages.filter { it.stage != PackageStage.Delivered }
    val completedPackages = trackedPackages.filter { it.stage == PackageStage.Delivered }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (activePackages.isEmpty()) {
            EmptyStateCard(
                icon = LastStopIcons.Box,
                title = "No Packages Yet",
                detail = "Paste a tracking number, connect your inbox, or forward order emails to start monitoring deliveries.",
                action = "Add tracking number",
                onAction = onAddPackage
            )

            if (completedPackages.isNotEmpty()) {
                SectionHeader("Completed")
                completedPackages.forEach { packageItem ->
                    PackageRow(
                        name = packageItem.displayName,
                        detail = packageItem.rowDetail("Delivered"),
                        tint = packageItem.tint,
                        carrier = packageItem.carrier.carrier,
                        timingStatus = packageItem.deliveryTimingStatus,
                        onClick = { onSelectPackage(packageItem) }
                    )
                }
            }

            SectionHeader("Ready to track")
            PackageRow("Connect Gmail", "Find orders as they ship", LastStopColors.Red, onClick = onConnectGmail)
            PackageRow("Forward emails", "Send orders to our email to auto-import.", LastStopColors.Mint, badge = "Coming Soon")
        } else {
            SectionHeader("Tracking now")
            activePackages.forEach { packageItem ->
                PackageRow(
                    packageItem.displayName,
                    packageItem.rowDetail(null),
                    packageItem.tint,
                    carrier = packageItem.carrier.carrier,
                    timingStatus = packageItem.deliveryTimingStatus,
                    onClick = { onSelectPackage(packageItem) }
                )
            }

            if (completedPackages.isNotEmpty()) {
                SectionHeader("Completed")
                completedPackages.forEach { packageItem ->
                    PackageRow(
                        packageItem.displayName,
                        packageItem.rowDetail("Delivered"),
                        packageItem.tint,
                        carrier = packageItem.carrier.carrier,
                        timingStatus = packageItem.deliveryTimingStatus,
                        onClick = { onSelectPackage(packageItem) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PackageDetailScreen(
    packageItem: TrackedPackage,
    onBack: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onCarrierChange: (CarrierGuess) -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    var showActions by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showCarrierPicker by remember { mutableStateOf(false) }
    var renameText by remember(packageItem.id) { mutableStateOf(packageItem.displayName) }

    PullToRefreshScaffold(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        enabled = !isRefreshing,
        modifier = Modifier.fillMaxSize()
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 36.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "<",
                color = LastStopColors.Icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .size(34.dp)
                    .noRippleClickable(onClick = onBack)
            )

            Spacer(Modifier.weight(1f))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.width(220.dp)) {
                Icon(packageItem.displayStageIcon, contentDescription = null, tint = LastStopColors.BlueSoft, modifier = Modifier.size(24.dp))
                Text(
                    packageItem.displayStageTitle,
                    color = LastStopColors.Text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    lineHeight = 24.sp
                )
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(LastStopColors.Panel)
                    .border(1.dp, LastStopColors.Border, CircleShape)
                    .noRippleClickable { showActions = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(LastStopIcons.MoreHorizontal, contentDescription = "Package options", tint = LastStopColors.Icon, modifier = Modifier.size(18.dp))
            }
        }

        CardSurface {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            packageItem.summaryTitle,
                            color = LastStopColors.Text,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (packageItem.hasCustomName) {
                            Text(
                                packageItem.fullTrackingNumber,
                                color = LastStopColors.Muted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        "⧉",
                        color = LastStopColors.Icon,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .size(36.dp)
                            .noRippleClickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Tracking number", packageItem.fullTrackingNumber))
                            }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(packageItem.displayStageTitle, color = LastStopColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        packageItem.deliveryTimingStatus?.let { timingStatus ->
                            StatusChip(timingStatus.title, timingStatus.tint.copy(alpha = 0.14f), timingStatus.tint)
                        }
                    }
                    StageStepper(packageItem.displayStageProgress)
                    Text(packageItem.displayStageDetail, color = LastStopColors.SecondaryText, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        CardSurface {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LastStopColors.Panel)
                        .border(1.dp, LastStopColors.Border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(packageItem.tint), contentAlignment = Alignment.Center) {
                        Text(packageItem.carrier.shortName, color = LastStopColors.Ink, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        packageItem.carrier.displayName,
                        color = LastStopColors.Text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.noRippleClickable { showCarrierPicker = true }
                    )
                    Text(packageItem.carrier.regionLabel, color = LastStopColors.Muted, fontSize = 13.sp, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .noRippleClickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Tracking number", packageItem.fullTrackingNumber))
                            context.startActivity(Intent(Intent.ACTION_VIEW, packageItem.carrier.trackingUri(packageItem.fullTrackingNumber)))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        LastStopIcons.ExternalLink,
                        contentDescription = "Track with ${packageItem.carrier.displayName}",
                        tint = LastStopColors.Icon,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        SectionHeader("Tracking history")
        if (packageItem.trackingEvents.isEmpty()) {
            CardSurface {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(packageItem.trackingHistoryTitle, color = LastStopColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(packageItem.trackingHistoryMessage, color = LastStopColors.SecondaryText, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        } else {
            CardSurface {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    packageItem.trackingEvents.forEachIndexed { index, event ->
                        TrackingEventRow(event, isActive = index == 0)
                    }
                }
            }
        }
    }
    }

    if (showActions) {
        AlertDialog(
            onDismissRequest = { showActions = false },
            confirmButton = {
                TextButton(onClick = {
                    showActions = false
                    renameText = packageItem.displayName
                    showRename = true
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showActions = false
                    onDelete()
                }) { Text("Delete package") }
            },
            title = { Text("Package options") },
            text = { Text("Rename or delete this package.") }
        )
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            confirmButton = {
                TextButton(onClick = {
                    onRename(renameText)
                    showRename = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel") } },
            title = { Text("Rename package") },
            text = {
                TextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            }
        )
    }

    if (showCarrierPicker) {
        CarrierPickerDialog(
            title = "Suggested Carrier",
            suggestions = CarrierDetector.suggestions(packageItem.fullTrackingNumber),
            onSelect = {
                onCarrierChange(it)
                showCarrierPicker = false
            },
            onDismiss = { showCarrierPicker = false }
        )
    }

    androidx.compose.runtime.LaunchedEffect(packageItem.id) {
        onRefresh()
    }
}

@Composable
private fun StageStepper(filledStages: Int) {
    val activeColor = if (filledStages >= PackageStage.Delivered.raw) LastStopColors.Mint else LastStopColors.Blue
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        PackageStage.entries.forEach { stage ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (stage.raw <= filledStages) activeColor else LastStopColors.Track)
            )
        }
    }
}

@Composable
private fun TrackingEventRow(event: TrackingEvent, isActive: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(if (isActive) LastStopColors.Blue else LastStopColors.Border)
        )
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(event.title, color = if (isActive) LastStopColors.Text else LastStopColors.SecondaryText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(event.location, color = LastStopColors.SecondaryText, fontSize = 14.sp)
            Text(event.formattedDate, color = LastStopColors.Muted, fontSize = 13.sp)
            event.syncDescription?.let { Text(it, color = LastStopColors.Muted, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun HeroPackageCard() {
    CardSurface {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatusChip("ARRIVES TODAY", LastStopColors.Mint.copy(alpha = 0.18f), LastStopColors.Mint)
                    Text("Aesop", color = LastStopColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("Out for delivery", color = LastStopColors.BlueSoft, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("ETA 2:10-3:40 PM", color = LastStopColors.SecondaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .background(LastStopColors.Blue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(LastStopColors.Blue),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("LS", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            LinearProgressIndicator(
                progress = { 0.78f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = LastStopColors.Blue,
                trackColor = LastStopColors.Track
            )
        }
    }
}

@Composable
private fun DelayInsightCard() {
    CardSurface {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(LastStopColors.Amber.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(LastStopIcons.Bolt, contentDescription = null, tint = LastStopColors.Amber, modifier = Modifier.size(18.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Weather delay risk", color = LastStopColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("UPS flagged storms near Memphis hub. Forecast adds 35 min.", color = LastStopColors.SecondaryText, fontSize = 13.sp, lineHeight = 18.sp)
            }

            StatusChip("WHY", LastStopColors.PanelRaised, LastStopColors.Text)
        }
    }
}

@Composable
private fun LiveMapScreen(
    trackedPackages: List<TrackedPackage>,
    onAddPackage: () -> Unit
) {
    val context = LocalContext.current
    val mapModel = LiveMapModel(trackedPackages, AddressStore.load(context))

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        MapPanel(model = mapModel, modifier = Modifier.fillMaxWidth().height(310.dp))
        CardSurface {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    mapModel.title,
                    color = LastStopColors.Text,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    mapModel.detail,
                    color = LastStopColors.SecondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                if (trackedPackages.isEmpty()) {
                    StatusChip(
                        text = "Add tracking number",
                        background = LastStopColors.Blue.copy(alpha = 0.16f),
                        foreground = LastStopColors.BlueSoft,
                        modifier = Modifier.noRippleClickable(onClick = onAddPackage)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile("Home", mapModel.homeLabel, Modifier.weight(1f))
                    MetricTile("Packages", "${mapModel.packageMarkers.size}", Modifier.weight(1f))
                    MetricTile("Latest", mapModel.latestLocationLabel, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AddPackageScreen(
    onOpenConnectedAccounts: () -> Unit,
    onTrackPackage: (TrackedPackage) -> Unit,
    isAlreadyTracked: (String) -> Boolean
) {
    val context = LocalContext.current
    var trackingNumber by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf(false) }
    val normalizedNumber = TrackingNumberExtractor.normalize(trackingNumber)
    var selectedCarrier by remember { mutableStateOf<CarrierGuess?>(null) }
    var detectedCarrier by remember { mutableStateOf<CarrierGuess?>(null) }
    var detectedSlug by remember { mutableStateOf<String?>(null) }
    var duplicatePrompt by remember { mutableStateOf<TrackedPackage?>(null) }
    val localGuess = CarrierDetector.guess(trackingNumber)
    // When the local detector can't identify the courier, ask AfterShip (debounced) so the
    // suggested carrier still populates for formats like Amazon Shipping UK.
    LaunchedEffect(normalizedNumber) {
        detectedCarrier = null
        detectedSlug = null
        if (localGuess.carrier != Carrier.Unknown || normalizedNumber.length < 8) return@LaunchedEffect
        delay(400)
        val slug = AfterShipClient.detectCourierSlug(normalizedNumber)
        val carrier = Carrier.fromAfterShipSlug(slug)
        if (carrier != Carrier.Unknown) {
            detectedSlug = slug
            detectedCarrier = CarrierGuess(carrier, Confidence.High)
        }
    }
    val carrierGuess = selectedCarrier ?: detectedCarrier ?: localGuess
    val canTrackPackage = normalizedNumber.isNotBlank()

    fun resetInputs() {
        trackingNumber = ""
        selectedCarrier = null
        detectedCarrier = null
        detectedSlug = null
    }

    fun commitTrack(packageItem: TrackedPackage) {
        onTrackPackage(packageItem)
        resetInputs()
    }

    // Add the package, but if this tracking number is already being tracked ask the user
    // whether to add a duplicate or cancel.
    fun requestTrack(packageItem: TrackedPackage) {
        if (isAlreadyTracked(packageItem.fullTrackingNumber)) {
            duplicatePrompt = packageItem
        } else {
            commitTrack(packageItem)
        }
    }

    fun handleScannedText(text: String?) {
        val detectedNumber = text
            ?.let(TrackingNumberExtractor::extract)
            ?.firstOrNull()
        if (detectedNumber == null) {
            scanError = true
            return
        }

        trackingNumber = detectedNumber
        selectedCarrier = null
        val guess = CarrierDetector.guess(detectedNumber)
        if (guess.confidence == Confidence.High) {
            requestTrack(TrackedPackage(trackingNumber = detectedNumber, carrier = guess))
        }
    }
    val labelScanner = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap == null) return@rememberLauncherForActivityResult
        BarcodeScanning.getClient()
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { barcodes ->
                handleScannedText(barcodes.firstOrNull()?.rawValue)
            }
            .addOnFailureListener {
                scanError = true
            }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            labelScanner.launch(null)
        } else {
            scanError = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LastStopColors.Panel.copy(alpha = 0.9f))
                .border(1.dp, LastStopColors.Border, RoundedCornerShape(12.dp))
                .noRippleClickable {
                    if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        labelScanner.launch(null)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Icon(LastStopIcons.Barcode, contentDescription = null, tint = LastStopColors.Blue, modifier = Modifier.size(74.dp))
                Text("Place label inside frame", color = LastStopColors.SecondaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }

        CardSurface {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Tracking number", color = LastStopColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    TextField(
                        value = trackingNumber,
                        onValueChange = {
                            trackingNumber = it
                            selectedCarrier = null
                        },
                        placeholder = { Text("Enter tracking number", color = LastStopColors.Muted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = LastStopColors.BlueSoft,
                            focusedTextColor = LastStopColors.Text,
                            unfocusedTextColor = LastStopColors.Text
                        )
                    )
                }
                StatusChip(
                    "Paste",
                    LastStopColors.Blue.copy(alpha = 0.16f),
                    LastStopColors.BlueSoft,
                    modifier = Modifier.noRippleClickable {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        trackingNumber = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        selectedCarrier = null
                    }
                )
            }
        }

        CarrierGuessView(
            guess = carrierGuess,
            suggestions = CarrierDetector.suggestions(trackingNumber),
            onCarrierSelected = { selectedCarrier = it }
        )

        Button(
            onClick = {
                if (canTrackPackage) {
                    requestTrack(
                        TrackedPackage(
                            trackingNumber = normalizedNumber,
                            carrier = carrierGuess,
                            // Register under the precise courier (e.g. amazon-uk-api) rather
                            // than the display carrier's generic slug.
                            resolvedSlug = selectedCarrier?.afterShipSlug ?: detectedSlug
                        )
                    )
                }
            },
            enabled = canTrackPackage,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LastStopColors.Blue,
                disabledContainerColor = LastStopColors.Track
            )
        ) {
            Text("Track this package", modifier = Modifier.padding(vertical = 8.dp), fontWeight = FontWeight.Bold)
        }

        SectionHeader("Automatic imports")
        PackageRow("Connected Accounts", "Gmail, Outlook, Amazon, Email Forwarding", LastStopColors.Blue, onClick = onOpenConnectedAccounts)
        PackageRow("Forward emails", "Send orders to our email to auto-import.", LastStopColors.Mint, badge = "Coming Soon")
    }

    if (scanError) {
        AlertDialog(
            onDismissRequest = { scanError = false },
            title = { Text("Invalid Tracking Label") },
            text = { Text("We could not detect a valid tracking number from this label.") },
            confirmButton = {
                TextButton(onClick = { scanError = false }) {
                    Text("OK")
                }
            }
        )
    }

    duplicatePrompt?.let { pendingPackage ->
        AlertDialog(
            onDismissRequest = { duplicatePrompt = null },
            title = { Text("Already tracking this number") },
            text = { Text("${pendingPackage.displayTrackingNumber} is already in your packages. Add it again anyway?") },
            confirmButton = {
                TextButton(onClick = {
                    duplicatePrompt = null
                    commitTrack(pendingPackage)
                }) {
                    Text("Add anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicatePrompt = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AlertsScreen(
    trackedPackages: List<TrackedPackage>,
    onAddPackage: () -> Unit
) {
    val carrierUpdates = trackedPackages
        .flatMap { packageItem -> packageItem.trackingEvents.map { event -> CarrierUpdateItem(packageItem, event) } }
        .sortedByDescending { it.event.timestamp }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when {
            trackedPackages.isEmpty() -> EmptyStateCard(
                icon = LastStopIcons.Bell,
                title = "No updates yet",
                detail = "Carrier updates will appear once you add packages.",
                action = "Add tracking number",
                onAction = onAddPackage
            )

            carrierUpdates.isEmpty() -> EmptyStateCard(
                icon = LastStopIcons.Bell,
                title = "No carrier updates yet",
                detail = "We will list package checkpoints here as soon as carriers return tracking activity.",
                action = "Watching carriers",
                onAction = null
            )

            else -> {
                SectionHeader("Carrier Updates")
                carrierUpdates.forEach { update ->
                    AlertCard(update)
                }
            }
        }
    }
}

@Composable
private fun AccountScreen(
    trackedPackages: List<TrackedPackage>,
    addressSummary: String,
    onOpenConnectedAccounts: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAddresses: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CardSurface {
            Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Text("2026 Deliveries Wrapped", color = LastStopColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row {
                    StatTile("${trackedPackages.size}", "Orders", Modifier.weight(1f))
                    StatTile("${trackedPackages.count { it.deliveryTimingStatus == DeliveryTimingStatus.OnTime && !it.hasReturnEvent }}", "On Time", Modifier.weight(1f))
                    StatTile("${trackedPackages.count { it.hasReturnEvent }}", "Returns", Modifier.weight(1f))
                }
            }
        }

        SectionHeader("Settings")
        PackageRow(
            "Connected Accounts",
            "Gmail, Outlook, Amazon, Email Forwarding",
            LastStopColors.Blue,
            onClick = onOpenConnectedAccounts
        )
        PackageRow("Appearance", "Theme, icon, display options", LastStopColors.BlueSoft, icon = PackageRowIcon.Appearance, onClick = onOpenAppearance)
        PackageRow("Addresses", addressSummary, LastStopColors.Mint, onClick = onOpenAddresses)
        PackageRow("Notifications", "Quiet hours, signature alerts", LastStopColors.Amber, onClick = onOpenNotifications)
        PackageRow("Refunds & Claims", "Open 1 issue", LastStopColors.Red)
    }
}

@Composable
private fun NotificationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var notificationsEnabled by remember { mutableStateOf(DeviceSettingsStatus.notificationsEnabled(context)) }
    var batteryEnabled by remember { mutableStateOf(DeviceSettingsStatus.batteryOptimizationEnabled(context)) }

    fun refresh() {
        notificationsEnabled = DeviceSettingsStatus.notificationsEnabled(context)
        batteryEnabled = DeviceSettingsStatus.batteryOptimizationEnabled(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "<",
                color = LastStopColors.Icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .size(34.dp)
                    .noRippleClickable(onClick = onBack)
            )
            Text("Notifications", color = LastStopColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        SectionHeader("Notifications")
        NotificationStatusRow(
            title = "Allow Notifications",
            detail = if (notificationsEnabled) "Enabled" else "Not enabled",
            isEnabled = notificationsEnabled
        ) {
            DeviceSettingsStatus.requestNotifications(context)
            refresh()
        }

        NotificationStatusRow(
            title = "Battery Optimization",
            detail = if (batteryEnabled) "Enabled" else "Not enabled",
            isEnabled = batteryEnabled
        ) {
            DeviceSettingsStatus.requestBatteryOptimizationAccess(context)
            refresh()
        }
    }
}

@Composable
private fun NotificationStatusRow(
    title: String,
    detail: String,
    isEnabled: Boolean,
    onEnable: () -> Unit
) {
    CardSurface(contentPadding = 16.dp, modifier = Modifier.noRippleClickable(enabled = !isEnabled, onClick = onEnable)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (isEnabled) "☑" else "☐", color = if (isEnabled) LastStopColors.Mint else LastStopColors.Border, fontSize = 24.sp, fontWeight = FontWeight.Bold)

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = LastStopColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, color = LastStopColors.Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AppearanceScreen(
    selectedDisplay: AppearanceDisplayOption,
    onDisplayChange: (AppearanceDisplayOption) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedIcon by remember { mutableStateOf(AppearanceStore.icon(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "<",
                color = LastStopColors.Icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .size(34.dp)
                    .noRippleClickable(onClick = onBack)
            )
            Text("Appearance", color = LastStopColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        SectionHeader("Icon")
        AppearanceIconOption.entries.forEach { option ->
            AppearanceOptionRow(
                title = option.title,
                detail = option.detail,
                tint = option.tint,
                icon = option.icon,
                isSelected = selectedIcon == option
            ) {
                selectedIcon = option
                AppearanceStore.saveIcon(context, option)
            }
        }

        SectionHeader("Display")
        AppearanceDisplayOption.entries.forEach { option ->
            AppearanceOptionRow(
                title = option.title,
                detail = option.detail,
                tint = option.tint,
                icon = option.icon,
                isSelected = selectedDisplay == option
            ) {
                onDisplayChange(option)
                AppearanceStore.saveDisplay(context, option)
            }
        }
    }
}

@Composable
private fun AppearanceOptionRow(
    title: String,
    detail: String,
    tint: Color,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    CardSurface(contentPadding = 16.dp, modifier = Modifier.noRippleClickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(tint),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(15.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = LastStopColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, color = LastStopColors.Muted, fontSize = 12.sp)
            }

            Text(if (isSelected) "✓" else "○", color = if (isSelected) LastStopColors.BlueSoft else LastStopColors.Border, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ConnectedAccountsScreen(
    onBack: () -> Unit,
    onConnectGmail: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "<",
                color = LastStopColors.Icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .size(34.dp)
                    .noRippleClickable(onClick = onBack)
            )
            Text("Connected Accounts", color = LastStopColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        SectionHeader("Import from accounts")
        PackageRow("Connect Gmail", "Find tracking numbers in delivery emails", LastStopColors.Red, icon = PackageRowIcon.Gmail, onClick = onConnectGmail)
        PackageRow("Connect Outlook", "Microsoft mail import coming soon", LastStopColors.Blue, icon = PackageRowIcon.Outlook, badge = "Coming Soon")
        PackageRow("Connect Amazon", "Import Amazon orders when available", LastStopColors.Amber, icon = PackageRowIcon.Amazon, badge = "Coming Soon")

        SectionHeader("Forwarding")
        PackageRow("Forward emails", "Send orders to our email to auto-import.", LastStopColors.Mint, icon = PackageRowIcon.Mail, badge = "Coming Soon")
    }
}

@Composable
private fun AmazonConnectionScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "<",
                color = LastStopColors.Icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .size(34.dp)
                    .noRippleClickable(onClick = onBack)
            )
            Text("Connect Amazon", color = LastStopColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        SectionHeader("Amazon Imports")
        CardSurface {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Amazon account login", color = LastStopColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Amazon does not provide a public consumer API that lets Last Stop sign into a personal Amazon account and import order deliveries directly. Use email import or open Amazon orders to copy tracking details.",
                    color = LastStopColors.SecondaryText,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        PackageRow(
            "Open Amazon Orders",
            "Sign in with Amazon and copy tracking details",
            LastStopColors.Amber,
            icon = PackageRowIcon.Amazon,
            onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.amazon.com/gp/css/order-history")))
            }
        )

        PackageRow("Forward Amazon emails", "Send dispatch emails to our import address", LastStopColors.Mint, icon = PackageRowIcon.Mail, badge = "Coming Soon")
    }
}

@Composable
private fun AddressBookScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var addresses by remember { mutableStateOf(AddressStore.load(context)) }
    var isAddingAddress by remember { mutableStateOf(false) }

    fun saveAddress(address: ShippingAddress) {
        addresses = addresses + address
        AddressStore.save(context, addresses)
        isAddingAddress = false
    }

    if (isAddingAddress) {
        AddAddressScreen(
            onBack = { isAddingAddress = false },
            onSave = ::saveAddress
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "<",
                color = LastStopColors.Icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .size(34.dp)
                    .noRippleClickable(onClick = onBack)
            )
            Text("Addresses", color = LastStopColors.Text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }

        if (addresses.isEmpty()) {
            EmptyStateCard(
                icon = LastStopIcons.Home,
                title = "No addresses yet",
                detail = "Add a shipping address so Last Stop can remember where your packages are headed.",
                action = "Add address",
                onAction = { isAddingAddress = true }
            )
        } else {
            SectionHeader("Saved addresses")
            addresses.forEach { address ->
                CardSurface {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(address.name, color = LastStopColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(address.displayLines.joinToString("\n"), color = LastStopColors.SecondaryText, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }

            Button(
                onClick = { isAddingAddress = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LastStopColors.Blue)
            ) {
                Text("Add address", modifier = Modifier.padding(vertical = 8.dp), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AddAddressScreen(
    onBack: () -> Unit,
    onSave: (ShippingAddress) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var line1 by remember { mutableStateOf("") }
    var line2 by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var postcode by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    val canSave = name.isNotBlank() && line1.isNotBlank() && city.isNotBlank() && postcode.isNotBlank() && country.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "<",
                color = LastStopColors.Icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .size(34.dp)
                    .noRippleClickable(onClick = onBack)
            )
            Text("Add address", color = LastStopColors.Text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }

        AddressField("Name", name, "Home, Work, Studio") { name = it }
        AddressField("Address line 1", line1, "Street address") { line1 = it }
        AddressField("Address line 2 (optional)", line2, "Apartment, suite, unit") { line2 = it }
        AddressField("City", city, "City") { city = it }
        AddressField("Postcode", postcode, "Postcode") { postcode = it }
        AddressField("Country", country, "Country") { country = it }

        Button(
            onClick = {
                onSave(
                    ShippingAddress(
                        name = name.trim(),
                        line1 = line1.trim(),
                        line2 = line2.trim(),
                        city = city.trim(),
                        postcode = postcode.trim(),
                        country = country.trim()
                    )
                )
            },
            enabled = canSave,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LastStopColors.Blue,
                disabledContainerColor = LastStopColors.Track
            )
        ) {
            Text("Save address", modifier = Modifier.padding(vertical = 8.dp), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AddressField(label: String, value: String, placeholder: String, onValueChange: (String) -> Unit) {
    CardSurface(contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(label, color = LastStopColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            TextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(placeholder, color = LastStopColors.Muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = LastStopColors.BlueSoft,
                    focusedTextColor = LastStopColors.Text,
                    unfocusedTextColor = LastStopColors.Text
                )
            )
        }
    }
}

private enum class PackageRowIcon {
    Package,
    Gmail,
    Outlook,
    Amazon,
    Mail,
    Appearance
}

@Composable
private fun PackageRowIconView(icon: PackageRowIcon, tint: Color) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                when (icon) {
                    PackageRowIcon.Gmail -> Color.White
                    PackageRowIcon.Amazon -> Color.White
                    else -> tint
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when (icon) {
            PackageRowIcon.Package -> Icon(LastStopIcons.Box, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(15.dp))
            PackageRowIcon.Gmail -> GmailLogoMark(modifier = Modifier.size(width = 19.dp, height = 14.dp))
            PackageRowIcon.Outlook -> Text("O", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
            PackageRowIcon.Amazon -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-2).dp)) {
                Text("a", color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Box(modifier = Modifier.width(16.dp).height(3.dp).clip(CircleShape).background(LastStopColors.Amber))
            }
            PackageRowIcon.Mail -> Icon(LastStopIcons.Mail, contentDescription = null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(16.dp))
            PackageRowIcon.Appearance -> Text("Aa", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun CarrierRowIcon(carrier: Carrier) {
    when (carrier) {
        Carrier.Amazon -> PackageRowIconView(PackageRowIcon.Amazon, carrier.tint)
        Carrier.Unknown -> PackageRowIconView(PackageRowIcon.Package, carrier.tint)
        else -> Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(carrier.tint),
            contentAlignment = Alignment.Center
        ) {
            Text(carrier.shortName, color = LastStopColors.Ink, fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun GmailLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val lineWidth = size.minDimension * 0.18f
        val top = size.height * 0.18f
        val bottom = size.height * 0.82f
        val middleX = size.width * 0.5f
        val middleY = size.height * 0.56f
        val leftX = size.width * 0.08f
        val rightX = size.width * 0.92f

        drawLine(
            color = Color(0xFFEA4335),
            start = Offset(leftX, top),
            end = Offset(leftX, bottom),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFF34A853),
            start = Offset(rightX, top),
            end = Offset(rightX, bottom),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFBBC04),
            start = Offset(leftX, top),
            end = Offset(middleX, middleY),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(rightX, top),
            end = Offset(middleX, middleY),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFEA4335),
            start = Offset(leftX, top),
            end = Offset(middleX, middleY),
            strokeWidth = lineWidth * 0.62f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFEA4335),
            start = Offset(middleX, middleY),
            end = Offset(rightX, top),
            strokeWidth = lineWidth * 0.62f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun PackageRow(
    name: String,
    detail: String,
    tint: Color,
    icon: PackageRowIcon = PackageRowIcon.Package,
    carrier: Carrier? = null,
    badge: String? = null,
    timingStatus: DeliveryTimingStatus? = null,
    onClick: (() -> Unit)? = null
) {
    val rowModifier = if (onClick != null) {
        Modifier.noRippleClickable(onClick = onClick)
    } else {
        Modifier
    }

    CardSurface(contentPadding = 16.dp, modifier = rowModifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (carrier != null) CarrierRowIcon(carrier) else PackageRowIconView(icon, tint)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(name, color = LastStopColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    badge?.let {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LastStopColors.Amber.copy(alpha = 0.15f))
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Text(it, color = LastStopColors.Amber, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                Text(detail, color = LastStopColors.Muted, fontSize = 12.sp)
            }
            timingStatus?.let { status ->
                StatusChip(
                    status.title,
                    status.tint.copy(alpha = 0.15f),
                    status.tint
                )
            }
            Text(">", color = LastStopColors.Border, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AlertCard(update: CarrierUpdateItem) {
    CardSurface {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(update.event.updateTint)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(update.event.formattedDate, color = LastStopColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(update.event.title, color = LastStopColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("${update.packageItem.displayName} · ${update.packageItem.carrier.carrier.displayName}", color = LastStopColors.SecondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(update.event.location, color = LastStopColors.SecondaryText, fontSize = 12.sp)
            }
        }
    }
}

private data class LiveMapModel(
    val homeMarkers: List<MapMarker>,
    val packageMarkers: List<MapMarker>,
    private val bounds: MapBounds
) {
    constructor(packages: List<TrackedPackage>, addresses: List<ShippingAddress>) : this(
        homeMarkers = addresses.mapIndexedNotNull { index, address ->
            LocationResolver.coordinate(address.city, address.country)?.let { coordinate ->
                MapMarker(
                    title = address.name.ifBlank { "Delivery address ${index + 1}" },
                    subtitle = "${address.city}, ${address.country}",
                    coordinate = coordinate,
                    tint = LastStopColors.Amber,
                    icon = LastStopIcons.Home
                )
            }
        }.ifEmpty {
            listOf(
                MapMarker(
                    title = "Delivery point",
                    subtitle = "Add an address",
                    coordinate = LocationResolver.DefaultDeliveryCoordinate,
                    tint = LastStopColors.Amber,
                    icon = LastStopIcons.Home
                )
            )
        },
        packageMarkers = packages.filter { it.displayStage != PackageStage.Delivered }.map { packageItem ->
            val latestEvent = packageItem.trackingEvents.maxByOrNull { it.timestamp }
            val coordinate = latestEvent?.let { LocationResolver.coordinate(it.location) }
                ?: LocationResolver.DefaultDeliveryCoordinate
            MapMarker(
                title = packageItem.displayName,
                subtitle = latestEvent?.location ?: "Awaiting courier location",
                coordinate = coordinate,
                tint = packageItem.mapTint,
                icon = LastStopIcons.Box
            )
        },
        bounds = MapBounds.from(
            addresses.mapNotNull { LocationResolver.coordinate(it.city, it.country) } +
                packages.filter { it.displayStage != PackageStage.Delivered }
                    .mapNotNull { packageItem -> packageItem.trackingEvents.maxByOrNull { it.timestamp }?.let { LocationResolver.coordinate(it.location) } }
        )
    )

    val title: String
        get() = if (packageMarkers.isEmpty()) "No live deliveries yet" else "Map"

    val detail: String
        get() = if (packageMarkers.isEmpty()) {
            "Add a tracking number to see active routes, stops, and arrival windows here."
        } else {
            "Centred on your delivery point with the latest package scan near ${latestLocationLabel}."
        }

    val homeLabel: String
        get() = homeMarkers.firstOrNull()?.subtitle?.substringBefore(",") ?: "Set"

    val latestLocationLabel: String
        get() = packageMarkers.firstOrNull()?.subtitle?.substringBefore(",")?.ifBlank { null }
            ?: "Awaiting courier\nlocation"

    fun xFraction(coordinate: MapCoordinate): Float = bounds.xFraction(coordinate)

    fun yFraction(coordinate: MapCoordinate): Float = bounds.yFraction(coordinate)
}

private data class MapMarker(
    val title: String,
    val subtitle: String,
    val coordinate: MapCoordinate,
    val tint: Color,
    val icon: ImageVector
)

private data class MapCoordinate(val latitude: Double, val longitude: Double)

private data class MapBounds(
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double
) {
    fun xFraction(coordinate: MapCoordinate): Float {
        val range = (maxLongitude - minLongitude).coerceAtLeast(0.25)
        return ((coordinate.longitude - minLongitude) / range).coerceIn(0.08, 0.92).toFloat()
    }

    fun yFraction(coordinate: MapCoordinate): Float {
        val range = (maxLatitude - minLatitude).coerceAtLeast(0.25)
        return (1.0 - ((coordinate.latitude - minLatitude) / range)).coerceIn(0.08, 0.92).toFloat()
    }

    companion object {
        fun from(coordinates: List<MapCoordinate>): MapBounds {
            val values = coordinates.ifEmpty { listOf(LocationResolver.DefaultDeliveryCoordinate) }
            val minLatitude = values.minOf { it.latitude }
            val maxLatitude = values.maxOf { it.latitude }
            val minLongitude = values.minOf { it.longitude }
            val maxLongitude = values.maxOf { it.longitude }
            val latitudePadding = ((maxLatitude - minLatitude) * 0.4).coerceAtLeast(0.2)
            val longitudePadding = ((maxLongitude - minLongitude) * 0.4).coerceAtLeast(0.2)
            return MapBounds(
                minLatitude - latitudePadding,
                maxLatitude + latitudePadding,
                minLongitude - longitudePadding,
                maxLongitude + longitudePadding
            )
        }
    }
}

private object LocationResolver {
    val DefaultDeliveryCoordinate = MapCoordinate(51.5072, -0.1276)

    fun coordinate(location: String): MapCoordinate? {
        val parts = location.split(",").map { it.trim() }.filter { it.isNotBlank() }
        return coordinate(parts.firstOrNull().orEmpty(), parts.lastOrNull().orEmpty())
            ?: knownLocations[normalize(location)]
    }

    fun coordinate(city: String, country: String): MapCoordinate? {
        val cityKey = normalize(city)
        val countryKey = normalize(country)
        return knownLocations["$cityKey,$countryKey"]
            ?: knownLocations[cityKey]
            ?: knownLocations[countryKey]
    }

    private fun normalize(value: String): String =
        value.lowercase().replace(".", "").replace(" ", "")

    private val knownLocations = mapOf(
        "london" to MapCoordinate(51.5072, -0.1276),
        "unitedkingdom" to MapCoordinate(54.5, -3.4),
        "uk" to MapCoordinate(54.5, -3.4),
        "manchester" to MapCoordinate(53.4808, -2.2426),
        "birmingham" to MapCoordinate(52.4862, -1.8904),
        "glasgow" to MapCoordinate(55.8642, -4.2518),
        "newyork" to MapCoordinate(40.7128, -74.0060),
        "secaucus" to MapCoordinate(40.7895, -74.0565),
        "maspeth" to MapCoordinate(40.7294, -73.9068),
        "losangeles" to MapCoordinate(34.0522, -118.2437),
        "chicago" to MapCoordinate(41.8781, -87.6298),
        "unitedstates" to MapCoordinate(39.8283, -98.5795),
        "us" to MapCoordinate(39.8283, -98.5795),
        "usa" to MapCoordinate(39.8283, -98.5795),
        "china" to MapCoordinate(35.8617, 104.1954),
        "shenzhen" to MapCoordinate(22.5431, 114.0579),
        "guangzhou" to MapCoordinate(23.1291, 113.2644),
        "hongkong" to MapCoordinate(22.3193, 114.1694),
        "germany" to MapCoordinate(51.1657, 10.4515),
        "frankfurt" to MapCoordinate(50.1109, 8.6821),
        "netherlands" to MapCoordinate(52.1326, 5.2913),
        "amsterdam" to MapCoordinate(52.3676, 4.9041),
        "france" to MapCoordinate(46.2276, 2.2137),
        "paris" to MapCoordinate(48.8566, 2.3522)
    )
}

@Composable
private fun MapPanel(model: LiveMapModel, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LastStopColors.Map)
            .border(1.dp, LastStopColors.Border, RoundedCornerShape(8.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridPaint = LastStopColors.Border.copy(alpha = 0.6f)
            for (index in 1..5) {
                val y = size.height * index / 6f
                drawLine(gridPaint, Offset(14f, y), Offset(size.width - 14f, y), strokeWidth = 1f)
            }
            for (index in 1..4) {
                val x = size.width * index / 5f
                drawLine(gridPaint, Offset(x, 14f), Offset(x, size.height - 14f), strokeWidth = 1f)
            }

            val home = model.homeMarkers.firstOrNull()
            model.packageMarkers.forEach { marker ->
                if (home != null) {
                    val start = Offset(size.width * model.xFraction(home.coordinate), size.height * model.yFraction(home.coordinate))
                    val end = Offset(size.width * model.xFraction(marker.coordinate), size.height * model.yFraction(marker.coordinate))
                    val mid = Offset(end.x, start.y)
                    drawLine(LastStopColors.Blue, start, mid, strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(LastStopColors.Blue, mid, end, strokeWidth = 5f, cap = StrokeCap.Round)
                }
            }
        }

        (model.homeMarkers + model.packageMarkers).forEach { marker ->
            val x = maxWidth * model.xFraction(marker.coordinate) - 17.dp
            val y = maxHeight * model.yFraction(marker.coordinate) - 17.dp
            Box(
                modifier = Modifier
                    .offset(x = x, y = y)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(marker.tint),
                contentAlignment = Alignment.Center
            ) {
                Icon(marker.icon, contentDescription = marker.title, tint = LastStopColors.Ink, modifier = Modifier.size(17.dp))
            }
        }

        Text(
            model.homeMarkers.firstOrNull()?.subtitle.orEmpty(),
            color = LastStopColors.SecondaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp)
        )
    }
}

@Composable
private fun BottomNavigation(
    selectedTab: AppTab,
    onSelectedTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(CircleShape)
            .background(LastStopColors.Panel.copy(alpha = 0.96f))
            .border(1.dp, LastStopColors.Border, CircleShape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppTab.entries.forEach { tab ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .noRippleClickable { onSelectedTab(tab) },
                contentAlignment = Alignment.Center
            ) {
                if (selectedTab == tab) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(LastStopColors.Blue.copy(alpha = 0.25f))
                    )
                }
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.title,
                    tint = if (selectedTab == tab) LastStopColors.BlueSoft else LastStopColors.Icon,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun CardSurface(
    contentPadding: androidx.compose.ui.unit.Dp = 18.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(LastStopColors.Card)
            .border(1.dp, LastStopColors.Border.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
            .padding(contentPadding)
    ) {
        content()
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, color = LastStopColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun StatusChip(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = foreground,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

private fun Modifier.noRippleClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    clickable(
        enabled = enabled,
        indication = null,
        interactionSource = remember { MutableInteractionSource() },
        onClick = onClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PullToRefreshScaffold(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val state = rememberPullToRefreshState()
    Box(
        modifier = modifier.pullToRefresh(
            isRefreshing = isRefreshing,
            state = state,
            enabled = enabled,
            onRefresh = onRefresh
        )
    ) {
        content()
        PullToRefreshDefaults.Indicator(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
            isRefreshing = isRefreshing,
            state = state,
            containerColor = LastStopColors.Panel,
            color = LastStopColors.Blue
        )
    }
}

@Composable
private fun CarrierGuessView(
    guess: CarrierGuess,
    suggestions: List<CarrierGuess>,
    onCarrierSelected: (CarrierGuess) -> Unit
) {
    var showCarrierPicker by remember { mutableStateOf(false) }

    CardSurface(contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(guess.tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text("⌕", color = guess.tint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Suggested Carrier", color = LastStopColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(
                    guess.displayName,
                    color = LastStopColors.Text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.noRippleClickable { showCarrierPicker = true }
                )
            }
            StatusChip(guess.confidenceLabel, guess.tint.copy(alpha = 0.14f), guess.tint)
        }
    }

    if (showCarrierPicker) {
        CarrierPickerDialog(
            title = "Suggested Carrier",
            suggestions = suggestions,
            onSelect = {
                onCarrierSelected(it)
                showCarrierPicker = false
            },
            onDismiss = { showCarrierPicker = false }
        )
    }
}

@Composable
private fun CarrierPickerDialog(
    title: String,
    suggestions: List<CarrierGuess>,
    onSelect: (CarrierGuess) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                suggestions.forEach { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .noRippleClickable { onSelect(suggestion) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(suggestion.tint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(suggestion.shortName, color = LastStopColors.Ink, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(suggestion.displayName, color = LastStopColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(suggestion.regionLabel, color = LastStopColors.Muted, fontSize = 12.sp)
                        }
                        StatusChip(suggestion.confidenceLabel, suggestion.tint.copy(alpha = 0.14f), suggestion.tint)
                    }
                }
            }
        }
    )
}

@Composable
private fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    detail: String,
    action: String,
    onAction: (() -> Unit)?
) {
    CardSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(LastStopColors.Blue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = LastStopColors.BlueSoft, modifier = Modifier.size(30.dp))
            }
            Text(title, color = LastStopColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = LastStopColors.SecondaryText, fontSize = 14.sp, lineHeight = 20.sp)
            StatusChip(
                action,
                LastStopColors.Blue.copy(alpha = 0.16f),
                LastStopColors.BlueSoft,
                modifier = if (onAction != null) Modifier.noRippleClickable(onClick = onAction) else Modifier
            )
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val valueSize = if (label == "Latest" || value.length > 8) 12.sp else 15.sp

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LastStopColors.Map)
            .height(if (label == "Latest") 116.dp else 92.dp)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            label,
            color = LastStopColors.Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Text(
            value,
            color = LastStopColors.Text,
            fontSize = valueSize,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = if (label == "Latest") 4 else 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(value, color = LastStopColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(label, color = LastStopColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

private data class CarrierUpdateItem(
    val packageItem: TrackedPackage,
    val event: TrackingEvent
)

private data class GmailImportNotice(
    val title: String,
    val message: String
)

private data class ShippingAddress(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val line1: String,
    val line2: String,
    val city: String,
    val postcode: String,
    val country: String
) {
    val displayLines: List<String>
        get() = listOf(line1, line2, "$city, $postcode", country)
            .map { it.trim() }
            .filter { it.isNotBlank() }
}

private data class TrackingEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val location: String,
    val timestamp: Long,
    val syncTimestamp: Long? = null
) {
    val formattedDate: String
        get() = EventDateFormat.format(java.util.Date(timestamp))

    val syncDescription: String?
        get() = syncTimestamp?.let { "Sync time: ${SyncDateFormat.format(java.util.Date(it))}" }

    val updateTint: Color
        get() {
            val normalizedText = "$title $location"
                .lowercase(Locale.US)
                .replace("-", "")
                .replace("_", "")
                .replace(" ", "")

            if (normalizedText.containsAny(
                    "attemptfail",
                    "attemptedbutfailed",
                    "deliveryattemptfailed",
                    "failedattempt",
                    "expire",
                    "expired"
                )
            ) {
                return LastStopColors.Red
            }

            if (normalizedText.containsAny(
                    "delivered",
                    "recipientcollected",
                    "reciepientcollected",
                    "readyforcollection",
                    "readytocollect",
                    "availableforpickup",
                    "availableforcollection",
                    "pickupready",
                    "collectionready"
                )
            ) {
                return LastStopColors.Mint
            }

            if (normalizedText.containsAny(
                    "exception",
                    "delayed",
                    "delay",
                    "customs",
                    "addressproblem",
                    "addressissue",
                    "incorrectaddress",
                    "weather",
                    "held",
                    "hold",
                    "failed",
                    "undeliverable",
                    "returned",
                    "returntosender"
                )
            ) {
                return LastStopColors.Amber
            }

            return LastStopColors.Blue
        }

    companion object {
        private val EventDateFormat = SimpleDateFormat("MMMM d, yyyy HH:mm", Locale.US)
        private val SyncDateFormat = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US)
    }
}

private fun String.containsAny(vararg needles: String): Boolean {
    return needles.any { contains(it) }
}

private enum class PackageStage(val raw: Int, val title: String, val detail: String, val icon: ImageVector) {
    PreparingToShip(
        1,
        "Preparing to Ship",
        "The seller is preparing your item. We'll update this tracking page as soon as the carrier collects your package.",
        LastStopIcons.Box
    ),
    InTransit(
        2,
        "In Transit",
        "Your package has been collected by the carrier and is en route to its destination.",
        LastStopIcons.Plane
    ),
    OutForDelivery(
        3,
        "Out for Delivery",
        "Your package is with a local courier and will be delivered today.",
        LastStopIcons.Truck
    ),
    Delivered(
        4,
        "Delivered",
        "Your package was successfully delivered. Please check your secure drop-off location or mailbox.",
        LastStopIcons.Check
    );

    companion object {
        fun fromTrackingStatus(status: String): PackageStage {
            val normalized = status.lowercase()
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "")
            val futureDelivery = normalized.contains("willbedelivered") ||
                normalized.contains("tobedelivered") ||
                normalized.contains("scheduledfordelivery")

            return when {
                futureDelivery -> OutForDelivery
                normalized.contains("delivered") ||
                    normalized.contains("deliveredtosender") ||
                    normalized.contains("pickup") ||
                    normalized.contains("pickedup") ||
                    normalized.contains("signed") -> Delivered
                normalized.contains("outfordelivery") ||
                    normalized.contains("withdeliverycourier") ||
                    normalized.contains("deliverytoday") -> OutForDelivery
                normalized.contains("pending") ||
                    normalized.contains("inforeceived") ||
                    normalized.contains("notfound") ||
                    normalized.contains("pretransit") ||
                    normalized.contains("labelcreated") ||
                    normalized.contains("awaitingcollection") ||
                    normalized.contains("expired") -> PreparingToShip
                else -> InTransit
            }
        }

        fun bestMatch(statusValues: List<String>): PackageStage? {
            val stages = statusValues.map(::fromTrackingStatus).filter { stage ->
                if (stage != InTransit) true else statusValues.any {
                    val value = it.lowercase()
                    value.contains("transit") || value.contains("depart") || value.contains("arriv") || value.contains("processed")
                }
            }
            return stages.maxByOrNull { it.raw }
        }
    }
}

private data class TrackedPackage(
    val id: String = UUID.randomUUID().toString(),
    val trackingNumber: String,
    val carrier: CarrierGuess,
    val stage: PackageStage = PackageStage.InTransit,
    val customName: String? = null,
    val trackingEvents: List<TrackingEvent> = emptyList(),
    val isRegisteredWith17Track: Boolean = false,
    val trackingError: String? = null,
    val lastTrackingRefresh: Long? = null,
    // The exact AfterShip courier slug this package is registered under. Resolved via
    // AfterShip when the local detector can't identify the courier, then reused so later
    // refreshes don't fall back to a generic/region-wrong slug.
    val resolvedSlug: String? = null
) {
    val displayName: String
        get() = customName?.trim()?.takeIf { it.isNotBlank() } ?: carrier.displayName

    val hasCustomName: Boolean
        get() = !customName?.trim().isNullOrEmpty()

    val summaryTitle: String
        get() = if (hasCustomName) displayName else fullTrackingNumber

    val fullTrackingNumber: String
        get() = TrackingNumberExtractor.normalize(trackingNumber)

    val displayTrackingNumber: String
        get() = TrackingNumberFormatter.display(trackingNumber)

    val displayStage: PackageStage
        get() = stage

    // No carrier checkpoints to show. Once Last Stop has attempted a sync (or hit an error)
    // and there are still no events AND the inferred stage is the lowest (Preparing to Ship),
    // the package has no live updates — so it shows "No Updates" with an empty progress bar.
    // A higher inferred stage (In Transit, Out for Delivery, Delivered) is kept as-is.
    val isAwaitingUpdates: Boolean
        get() = trackingEvents.isEmpty() &&
            stage == PackageStage.PreparingToShip &&
            (lastTrackingRefresh != null || trackingError != null)

    val displayStageTitle: String
        get() = if (isAwaitingUpdates) "No Updates" else displayStage.title

    val displayStageDetail: String
        get() = if (isAwaitingUpdates) {
            "No live carrier updates are being received for this package yet."
        } else {
            displayStage.detail
        }

    val displayStageIcon: ImageVector
        get() = if (isAwaitingUpdates) LastStopIcons.ClockRefresh else displayStage.icon

    val displayStageProgress: Int
        get() = if (isAwaitingUpdates) 0 else displayStage.raw

    val tint: Color
        get() = carrier.tint

    fun rowDetail(prefix: String?): String {
        val status = prefix ?: displayStageTitle
        return listOfNotNull(status, displayTrackingNumber)
            .joinToString(" · ")
    }

    private val isAmazon: Boolean
        get() = carrier.carrier == Carrier.Amazon

    val trackingHistoryTitle: String
        get() = when {
            trackingError != null -> "Last Stop sync unavailable"
            lastTrackingRefresh == null -> "Connecting to Last Stop"
            isAmazon -> "Tracking lives on Amazon"
            else -> "No carrier events yet"
        }

    val trackingHistoryMessage: String
        get() = trackingError
            ?: if (lastTrackingRefresh == null) {
                "Last Stop will fetch live courier checkpoints for $fullTrackingNumber. Add your API key to start syncing."
            } else if (isAmazon) {
                "Amazon doesn't share live tracking checkpoints with Last Stop. Tap the carrier link above to open this package directly on Amazon's website."
            } else {
                "Last Stop has not returned courier checkpoints for $fullTrackingNumber yet. Use the carrier link above for the live courier record while we wait for updates."
            }

    val deliveryTimingStatus: DeliveryTimingStatus?
        get() {
            if (displayStage == PackageStage.Delivered) return DeliveryTimingStatus.OnTime
            if (trackingError != null || lastTrackingRefresh == null || trackingEvents.isEmpty()) return null
            if (displayStage == PackageStage.OutForDelivery) return DeliveryTimingStatus.OnTime

            val latestEventTime = trackingEvents.maxOfOrNull { it.timestamp } ?: lastTrackingRefresh
            val inactiveDays = (System.currentTimeMillis() - latestEventTime) / (24L * 60L * 60L * 1000L)
            return if (inactiveDays >= 7) DeliveryTimingStatus.Delayed else DeliveryTimingStatus.OnTime
        }

    val mapTint: Color
        get() = when (deliveryTimingStatus) {
            DeliveryTimingStatus.OnTime -> LastStopColors.Mint
            DeliveryTimingStatus.Delayed -> LastStopColors.Red
            null -> LastStopColors.Blue
        }

    val hasReturnEvent: Boolean
        get() {
            val eventText = trackingEvents.joinToString(" ") { "${it.title} ${it.location}" }.lowercase()
            return eventText.contains("return") || eventText.contains("returned")
        }
}

private enum class DeliveryTimingStatus(val title: String, val tint: Color) {
    OnTime("On Time", LastStopColors.Mint),
    Delayed("Delayed", LastStopColors.Amber)
}

private data class CarrierGuess(
    val carrier: Carrier,
    val confidence: Confidence
) {
    val displayName: String
        get() = carrier.displayName

    val tint: Color
        get() = carrier.tint

    val shortName: String
        get() = carrier.shortName

    val regionLabel: String
        get() = carrier.regionLabel

    val afterShipSlug: String?
        get() = carrier.afterShipSlug

    val confidenceLabel: String
        get() = when (confidence) {
            Confidence.High -> "High"
            Confidence.Medium -> "Likely"
            Confidence.Low -> "Check"
        }

    fun trackingUri(trackingNumber: String): Uri =
        carrier.trackingUri(trackingNumber)
}

private enum class Confidence {
    High,
    Medium,
    Low;

    val rank: Int
        get() = when (this) {
            High -> 3
            Medium -> 2
            Low -> 1
        }
}

private enum class Carrier(val displayName: String, val tint: Color, val shortName: String, val regionLabel: String) {
    Ups("UPS", LastStopColors.Amber, "UPS", "United States"),
    Usps("USPS", LastStopColors.Blue, "US", "United States"),
    FedEx("FedEx", LastStopColors.Mint, "FX", "United States"),
    Dhl("DHL", LastStopColors.Red, "DHL", "Global"),
    Dpd("DPD", LastStopColors.BlueSoft, "DPD", "Europe"),
    Amazon("Amazon Logistics", LastStopColors.BlueSoft, "AMZ", "Amazon Logistics"),
    RoyalMail("Royal Mail", LastStopColors.Red, "RM", "United Kingdom"),
    Unknown("Unknown carrier", LastStopColors.Muted, "?", "Carrier details unavailable");

    fun trackingUri(trackingNumber: String): Uri {
        val value = TrackingNumberExtractor.normalize(trackingNumber)
        val encodedValue = URLEncoder.encode(value, Charsets.UTF_8.name())
        val url = when (this) {
            Ups -> "https://www.ups.com/track?loc=en_US&tracknum=$encodedValue&requester=ST/trackdetails"
            Usps -> "https://tools.usps.com/go/TrackConfirmAction?tLabels=$encodedValue"
            FedEx -> "https://www.fedex.com/fedextrack/?trknbr=$encodedValue"
            Dhl -> "https://www.dhl.com/global-en/home/tracking.html?tracking-id=$encodedValue"
            Dpd -> "https://www.dpd.com/tracking/$encodedValue"
            Amazon -> "https://track.amazon.com/tracking/$encodedValue"
            RoyalMail -> "https://www.royalmail.com/track-your-item#/tracking-results/$encodedValue"
            Unknown -> "https://www.google.com/search?q=$encodedValue+package+tracking"
        }
        return Uri.parse(url)
    }

    val afterShipSlug: String?
        get() = when (this) {
            Ups -> "ups"
            Usps -> "usps"
            FedEx -> "fedex"
            Dhl -> "dhl"
            Dpd -> "dpd"
            RoyalMail -> "royal-mail"
            Amazon -> "amazon"
            Unknown -> null
        }

    val isAfterShipSupported: Boolean
        get() = afterShipSlug != null

    companion object {
        // Map an AfterShip courier slug back to a known carrier for display. Slugs vary by
        // region (e.g. amazon, amazon-uk-api, amazon-fba-swiship), so match by prefix.
        fun fromAfterShipSlug(slug: String?): Carrier {
            val value = slug?.lowercase() ?: return Unknown
            return when {
                value.startsWith("amazon") -> Amazon
                value == "ups" -> Ups
                value == "usps" -> Usps
                value == "fedex" -> FedEx
                value.startsWith("dhl") -> Dhl
                value.startsWith("dpd") -> Dpd
                value.startsWith("royal-mail") -> RoyalMail
                else -> Unknown
            }
        }
    }
}

private class GmailImporter(
    private val context: Context,
    private val authorizationLauncher: ActivityResultLauncher<Intent>
) {
    private val authService = AuthorizationService(context)
    private var authorizationContinuation: kotlinx.coroutines.CancellableContinuation<Intent?>? = null

    suspend fun importPackages(): List<TrackedPackage> {
        val clientId = BuildConfig.GOOGLE_CLIENT_ID.trim()
        val redirectScheme = BuildConfig.GOOGLE_REDIRECT_SCHEME.trim()
        if (clientId.isEmpty()) {
            throw IllegalStateException("Add google.client.id to local.properties before connecting Gmail.")
        }

        val redirectUri = Uri.parse("$redirectScheme:/oauth2redirect")
        val serviceConfiguration = AuthorizationServiceConfiguration(
            Uri.parse("https://accounts.google.com/o/oauth2/v2/auth"),
            Uri.parse("https://oauth2.googleapis.com/token")
        )
        val request = AuthorizationRequest.Builder(
            serviceConfiguration,
            clientId,
            ResponseTypeValues.CODE,
            redirectUri
        )
            .setScopes("openid", "email", GmailScope)
            .build()

        val authorizationData = launchAuthorization(request)
        val authorizationResponse = authorizationData?.let(AuthorizationResponse::fromIntent)
        val authorizationException = authorizationData?.let(AuthorizationException::fromIntent)
        if (authorizationResponse == null) {
            throw authorizationException ?: IllegalStateException("Google sign-in did not return an authorization code.")
        }

        val tokenResponse = exchangeToken(authorizationResponse.createTokenExchangeRequest())
        val accessToken = tokenResponse.accessToken
            ?: throw IllegalStateException("Google sign-in did not return a Gmail access token.")
        val snippets = GmailApi.fetchDeliverySnippets(accessToken)
        val trackingNumbers = TrackingNumberExtractor.extract(snippets.joinToString(" "))

        return trackingNumbers.map { number ->
            TrackedPackage(
                trackingNumber = number,
                carrier = CarrierDetector.guess(number)
            )
        }
    }

    fun onAuthorizationResult(data: Intent?) {
        val continuation = authorizationContinuation ?: return
        authorizationContinuation = null
        continuation.resume(data)
    }

    fun dispose() {
        authService.dispose()
    }

    private suspend fun launchAuthorization(request: AuthorizationRequest): Intent? =
        suspendCancellableCoroutine { continuation ->
            if (authorizationContinuation != null) {
                continuation.resumeWithException(IllegalStateException("Gmail sign-in is already running."))
                return@suspendCancellableCoroutine
            }

            authorizationContinuation = continuation
            continuation.invokeOnCancellation {
                if (authorizationContinuation === continuation) {
                    authorizationContinuation = null
                }
            }
            authorizationLauncher.launch(authService.getAuthorizationRequestIntent(request))
        }

    private suspend fun exchangeToken(request: TokenRequest): TokenResponse =
        suspendCancellableCoroutine { continuation ->
            authService.performTokenRequest(request) { response, exception ->
                when {
                    response != null -> continuation.resume(response)
                    exception != null -> continuation.resumeWithException(exception)
                    else -> continuation.resumeWithException(IllegalStateException("Google token exchange failed."))
                }
            }
        }

    private companion object {
        const val GmailScope = "https://www.googleapis.com/auth/gmail.readonly"
    }
}

private object GmailApi {
    suspend fun fetchDeliverySnippets(accessToken: String): List<String> = withContext(Dispatchers.IO) {
        val listUrl = URL(
            "https://gmail.googleapis.com/gmail/v1/users/me/messages" +
                "?q=${urlEncode("newer_than:90d (tracking OR shipped OR dispatched OR delivery OR delivered)")}" +
                "&maxResults=20"
        )
        val messages = getJson(listUrl, accessToken).optJSONArray("messages") ?: JSONArray()
        val snippets = mutableListOf<String>()

        for (index in 0 until messages.length()) {
            val id = messages.optJSONObject(index)?.optString("id").orEmpty()
            if (id.isEmpty()) continue

            val detailUrl = URL(
                "https://gmail.googleapis.com/gmail/v1/users/me/messages/$id" +
                    "?format=metadata&metadataHeaders=Subject&metadataHeaders=From"
            )
            val detail = getJson(detailUrl, accessToken)
            snippets += detail.optString("snippet")

            val headers = detail
                .optJSONObject("payload")
                ?.optJSONArray("headers") ?: JSONArray()
            for (headerIndex in 0 until headers.length()) {
                snippets += headers.optJSONObject(headerIndex)?.optString("value").orEmpty()
            }
        }

        snippets.filter { it.isNotBlank() }
    }

    private fun getJson(url: URL, accessToken: String): JSONObject {
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
            connectTimeout = 15_000
            readTimeout = 20_000
        }

        val statusCode: Int
        val body = try {
            statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            connection.disconnect()
        }

        if (statusCode !in 200..299) {
            val message = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message")
            }.getOrNull().takeUnless { it.isNullOrBlank() }
            throw IllegalStateException(message ?: "Gmail returned status $statusCode.")
        }

        return JSONObject(body)
    }

    private fun urlEncode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
}

private object TrackingNumberExtractor {
    private val trackingPattern = Regex(
        pattern = """\b(1Z[0-9A-Z]{16}|TB[AMC][0-9A-Z]{9,}|JD[0-9A-Z]{10,}|[A-Z]{2}[0-9]{9}[A-Z]{2}|[0-9]{12,22})\b""",
        option = RegexOption.IGNORE_CASE
    )

    fun extract(text: String): List<String> =
        trackingPattern
            .findAll(text.uppercase())
            .map { normalize(it.groupValues[1]) }
            .filter { it.isNotBlank() }
            .toSet()
            .sorted()

    fun normalize(value: String): String =
        value.uppercase().filter { it.isLetterOrDigit() }
}

private object CarrierDetector {
    fun guess(trackingNumber: String): CarrierGuess {
        val value = TrackingNumberExtractor.normalize(trackingNumber)
        if (value.isBlank()) return CarrierGuess(Carrier.Unknown, Confidence.Low)

        if (value.startsWith("1Z") && value.length == 18) {
            return CarrierGuess(Carrier.Ups, Confidence.High)
        }

        if (Regex("^TB[AMC][0-9A-Z]{9,}$").matches(value)) {
            return CarrierGuess(Carrier.Amazon, Confidence.High)
        }

        if (value.startsWith("JD") && value.length >= 12) {
            return CarrierGuess(Carrier.Dhl, Confidence.Medium)
        }

        if (value.length == 10 && value.all(Char::isDigit)) {
            return CarrierGuess(Carrier.Dpd, Confidence.Medium)
        }

        if (Regex("^[A-Z]{2}[0-9]{9}GB$").matches(value)) {
            return CarrierGuess(Carrier.RoyalMail, Confidence.High)
        }

        if (Regex("^[A-Z]{2}[0-9]{9}[A-Z]{2}$").matches(value)) {
            return CarrierGuess(Carrier.Usps, Confidence.Medium)
        }

        if (value.all(Char::isDigit)) {
            if (value.length in listOf(20, 22) && listOf("91", "92", "93", "94", "95", "96").contains(value.take(2))) {
                return CarrierGuess(Carrier.Usps, Confidence.High)
            }

            if (value.length in listOf(12, 15)) {
                return CarrierGuess(Carrier.FedEx, Confidence.Medium)
            }
        }

        return CarrierGuess(Carrier.Unknown, Confidence.Low)
    }

    fun suggestions(trackingNumber: String): List<CarrierGuess> {
        val primaryGuess = guess(trackingNumber)
        return Carrier.entries
            .filter { it.isAfterShipSupported }
            .map { carrier ->
                CarrierGuess(
                    carrier = carrier,
                    confidence = if (carrier == primaryGuess.carrier) primaryGuess.confidence else Confidence.Low
                )
            }
            .sortedWith(
                compareByDescending<CarrierGuess> { it.confidence.rank }
                    .thenBy { it.displayName }
            )
    }

}

private object TrackingNumberFormatter {
    fun display(trackingNumber: String): String {
        val value = TrackingNumberExtractor.normalize(trackingNumber)
        if (value.length <= 4) return value

        return value.chunked(4).joinToString(" ")
    }
}

private object AfterShipClient {
    private const val BaseUrl = "https://api.aftership.com/tracking/2026-01"

    suspend fun refresh(packageItem: TrackedPackage): TrackedPackage = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.AFTERSHIP_API_KEY.trim()
        if (apiKey.isEmpty()) {
            return@withContext packageItem.copy(
                trackingError = "Last Stop tracking is not configured. Add a tracking API key to local.properties to fetch live tracking history."
            )
        }

        runCatching {
            val trackingInfo = syncTracking(packageItem, apiKey)
            applyTrackingInfo(trackingInfo, packageItem)
                .copy(
                    isRegisteredWith17Track = true,
                    lastTrackingRefresh = System.currentTimeMillis(),
                    trackingError = null
                )
        }.getOrElse { error ->
            packageItem.copy(trackingError = error.localizedMessage ?: "Last Stop sync failed.")
        }
    }

    private fun syncTracking(packageItem: TrackedPackage, apiKey: String): JSONObject {
        // Use the slug already resolved for this package, then the locally detected courier,
        // otherwise ask AfterShip to identify it so regional couriers (e.g. Amazon Shipping UK)
        // resolve to the correct slug.
        val slug = packageItem.resolvedSlug
            ?: packageItem.carrier.afterShipSlug
            ?: detectSlug(packageItem, apiKey)

        val info = trackWith(packageItem, slug, apiKey)

        // If AfterShip says this courier is wrong (e.g. a number registered under the generic
        // "amazon" slug that's really Amazon Shipping UK), re-detect and retry once so the
        // package self-heals onto the correct courier.
        if (info == null || info.indicatesWrongCarrier()) {
            val detected = detectSlug(packageItem, apiKey)
            if (detected != null && detected != slug) {
                trackWith(packageItem, detected, apiKey)?.let { return it }
            }
        }

        return info ?: throw IllegalStateException("Last Stop returned a response it could not read.")
    }

    private fun trackWith(packageItem: TrackedPackage, slug: String?, apiKey: String): JSONObject? {
        val created = runCatching {
            send("POST", "trackings", trackingPayload(packageItem, slug), apiKey)
        }.getOrElse { error ->
            if (error.message?.isAfterShipDuplicateTracking() == true) {
                null
            } else {
                throw error
            }
        }

        created?.afterShipTrackingPayload()?.let { return it }
        return fetchTracking(packageItem, slug, apiKey)
    }

    private fun detectSlug(packageItem: TrackedPackage, apiKey: String): String? =
        detectSlug(TrackingNumberExtractor.normalize(packageItem.fullTrackingNumber), apiKey)

    private fun detectSlug(trackingNumber: String, apiKey: String): String? {
        if (trackingNumber.isBlank()) return null
        val payload = JSONObject().put("tracking_number", trackingNumber)
        val json = runCatching { send("POST", "couriers/detect", payload, apiKey) }.getOrNull() ?: return null
        val couriers = json.optJSONObject("data")?.optJSONArray("couriers") ?: return null
        for (index in 0 until couriers.length()) {
            couriers.optJSONObject(index)?.optString("slug")?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return null
    }

    // Ask AfterShip which courier a tracking number belongs to. Returns the exact slug
    // (e.g. amazon-uk-api) so the Add screen can both suggest the carrier and register the
    // package under the precise courier rather than a generic regional fallback.
    suspend fun detectCourierSlug(trackingNumber: String): String? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.AFTERSHIP_API_KEY.trim()
        if (apiKey.isEmpty()) return@withContext null
        detectSlug(TrackingNumberExtractor.normalize(trackingNumber), apiKey)
    }

    private fun fetchTracking(packageItem: TrackedPackage, slug: String?, apiKey: String): JSONObject? {
        val trackingNumber = URLEncoder.encode(TrackingNumberExtractor.normalize(packageItem.fullTrackingNumber), Charsets.UTF_8.name())
        val slugQuery = slug?.let { "&slug=$it" }.orEmpty()
        val json = send("GET", "trackings?tracking_numbers=$trackingNumber&limit=1$slugQuery", null, apiKey)
        return json.afterShipTrackingPayload()
    }

    private fun trackingPayload(packageItem: TrackedPackage, slug: String?): JSONObject {
        return JSONObject()
            .put("tracking_number", TrackingNumberExtractor.normalize(packageItem.fullTrackingNumber))
            .apply { slug?.let { put("slug", it) } }
    }

    private fun send(method: String, path: String, body: JSONObject?, apiKey: String): JSONObject {
        val connection = (URL("$BaseUrl/$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("as-api-key", apiKey)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            doOutput = body != null
            connectTimeout = 15_000
            readTimeout = 20_000
        }
        body?.let { payload ->
            connection.outputStream.use { it.write(payload.toString().toByteArray()) }
        }

        val statusCode = connection.responseCode
        val body = (if (statusCode in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()
        connection.disconnect()

        val json = JSONObject(body)
        if (statusCode !in 200..299) {
            throw IllegalStateException(json.afterShipErrorMessage() ?: json.optString("message").ifBlank { "Last Stop returned status $statusCode." })
        }
        return json
    }

    private fun applyTrackingInfo(trackingInfo: JSONObject, packageItem: TrackedPackage): TrackedPackage {
        val eventsJson = trackingInfo.afterShipEvents()
        val events = buildList {
            for (index in 0 until eventsJson.length()) {
                val event = eventsJson.optJSONObject(index) ?: continue
                parseTrackingEvent(event)?.let(::add)
            }
        }.sortedByDescending { it.timestamp }

        val statusValues = trackingInfo.statusStrings() + buildList {
            for (index in 0 until eventsJson.length()) {
                addAll(eventsJson.optJSONObject(index)?.statusStrings().orEmpty())
            }
        }
        val stage = PackageStage.bestMatch(statusValues) ?: packageItem.stage

        // Remember the exact courier AfterShip registered this package under so later
        // refreshes reuse it.
        val responseSlug = trackingInfo.optString("slug").takeIf { it.isNotBlank() } ?: packageItem.resolvedSlug

        // If the courier was unknown locally, adopt the courier AfterShip resolved so the
        // package shows the right carrier (e.g. Amazon) instead of "Unknown carrier".
        val resolvedCarrier = if (packageItem.carrier.carrier == Carrier.Unknown) {
            val detected = Carrier.fromAfterShipSlug(responseSlug)
            if (detected != Carrier.Unknown) CarrierGuess(detected, Confidence.High) else packageItem.carrier
        } else {
            packageItem.carrier
        }

        return packageItem.copy(
            carrier = resolvedCarrier,
            stage = stage,
            trackingEvents = if (events.isNotEmpty()) events else packageItem.trackingEvents,
            resolvedSlug = responseSlug
        )
    }

    private fun parseTrackingEvent(event: JSONObject): TrackingEvent? {
        val dateString = event.firstString("time_utc", "time_iso", "time", "date", "checkpoint_time", "created_at", "event_time")
            ?: return null
        val timestamp = DateParser.parse(dateString) ?: return null
        val syncTimestamp = event.optString("created_at").takeIf { it.isNotBlank() }?.let(DateParser::parse)
        val location = event.optString("location").takeIf { it.isNotBlank() }
            ?: listOf("city", "state", "country_region", "country_name")
                .mapNotNull { event.optString(it).takeIf(String::isNotBlank) }
                .joinToString(", ")
                .ifBlank { "Location unavailable" }
        return TrackingEvent(
            title = event.firstString("description", "message", "checkpoint_message", "stage", "subtag_message", "tag") ?: "Tracking update",
            location = location,
            timestamp = timestamp,
            syncTimestamp = syncTimestamp
        )
    }

}

class PackageRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val packages = PackageStore.load(applicationContext)
        if (packages.isEmpty()) return Result.success()

        val refreshedPackages = packages.map { packageItem -> AfterShipClient.refresh(packageItem) }
        PackageStore.save(applicationContext, refreshedPackages)

        packages.zip(refreshedPackages).forEach { (oldPackage, newPackage) ->
            if (oldPackage.statusFingerprint != newPackage.statusFingerprint) {
                PackageStatusNotifications.notifyStatusChanged(applicationContext, oldPackage, newPackage)
            }
        }

        return Result.success()
    }

    companion object {
        private const val WorkName = "package-status-refresh"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<PackageRefreshWorker>(15, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WorkName,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}

private object PackageStatusNotifications {
    private const val ChannelId = "package_status"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            ChannelId,
            "Package status",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Updates when a tracked package changes status."
        }

        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    fun notifyStatusChanged(context: Context, oldPackage: TrackedPackage, newPackage: TrackedPackage) {
        if (!DeviceSettingsStatus.notificationsEnabled(context)) return

        val title = "${newPackage.displayName} is ${newPackage.displayStageTitle.lowercase()}"
        val body = if (oldPackage.stage != newPackage.stage) {
            "Changed from ${oldPackage.displayStageTitle} to ${newPackage.displayStageTitle}."
        } else {
            newPackage.trackingEvents.firstOrNull()?.let { "${it.title} • ${it.location}" }
                ?: "Your package has a new tracking update."
        }

        val notification = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()

        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(newPackage.id.hashCode(), notification)
    }
}

private val TrackedPackage.statusFingerprint: String
    get() {
        val latest = trackingEvents.firstOrNull()
        return listOf(stage.name, latest?.title, latest?.location, latest?.timestamp).joinToString("|")
    }

private object DateParser {
    private val formats = listOf(
        "yyyy-MM-dd'T'HH:mm:ssX",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd"
    ).map { pattern ->
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    fun parse(value: String): Long? =
        formats.firstNotNullOfOrNull { formatter -> runCatching { formatter.parse(value)?.time }.getOrNull() }
}

private fun JSONObject.afterShipTrackingPayload(): JSONObject? {
    val data = optJSONObject("data")
    if (data != null) {
        data.optJSONObject("tracking")?.let { return it }
        data.optJSONArray("trackings")?.optJSONObject(0)?.let { return it }
        if (data.has("tracking_number") || data.has("checkpoints")) return data
    }
    return optJSONObject("tracking")
}

private fun JSONObject.afterShipEvents(): JSONArray = optJSONArray("checkpoints") ?: JSONArray()

// AfterShip flags a tracking registered under the wrong courier with a "Wrong carrier"
// sub-status. Detecting it lets us re-resolve the courier and retry.
private fun JSONObject.indicatesWrongCarrier(): Boolean {
    val subtag = optString("subtag_message").lowercase()
    return subtag.contains("wrong carrier") || optString("subtag").equals("Exception_011", ignoreCase = true)
}

private fun JSONObject.statusStrings(): List<String> {
    val values = mutableListOf<String>()
    listOf("status", "status_code", "sub_status", "tag", "stage", "subtag", "description", "message", "checkpoint_message", "subtag_message").forEach { key ->
        optString(key).takeIf { it.isNotBlank() }?.let(values::add)
    }
    optJSONObject("latest_status")?.statusStrings()?.let(values::addAll)
    optJSONObject("latest_event")?.statusStrings()?.let(values::addAll)
    return values.distinct()
}

private fun JSONObject.afterShipErrorMessage(): String? =
    optJSONObject("meta")?.optString("message")?.takeIf { it.isNotBlank() }
        ?: optJSONObject("meta")?.optString("code")?.takeIf { it.isNotBlank() }
        ?: optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        ?: optString("message").takeIf { it.isNotBlank() }
        ?: optString("error").takeIf { it.isNotBlank() }

private fun JSONObject.firstString(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { key -> optString(key).takeIf { it.isNotBlank() } }

private fun String.isAfterShipDuplicateTracking(): Boolean {
    val normalized = lowercase()
    return normalized.contains("already exists") ||
        normalized.contains("already been imported") ||
        normalized.contains("duplicate")
}

private object DeviceSettingsStatus {
    fun notificationsEnabled(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun batteryOptimizationEnabled(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }
    }

    fun requestNotifications(context: Context) {
        if (notificationsEnabled(context)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && context is Activity) {
            context.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
            return
        }

        openSettings(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        })
    }

    fun requestBatteryOptimizationAccess(context: Context) {
        if (batteryOptimizationEnabled(context)) return

        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }

        openSettings(context, intent)
    }

    private fun openSettings(context: Context, intent: Intent) {
        runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }
}

private enum class AppearanceIconOption(
    val title: String,
    val detail: String,
    val tint: Color,
    val icon: ImageVector
) {
    Default("Default", "Current Last Stop icon", LastStopColors.Blue, LastStopIcons.Box),
    TealBox("Teal Box", "Bright package mark", LastStopColors.Mint, LastStopIcons.Box),
    DarkParcel("Dark Parcel", "Low-light delivery icon", LastStopColors.Panel, LastStopIcons.Box)
}

private enum class AppearanceDisplayOption(
    val title: String,
    val detail: String,
    val tint: Color,
    val icon: ImageVector
) {
    Light("Light Mode", "Use a brighter interface", LastStopColors.Amber, LastStopIcons.Sun),
    Dark("Dark Mode", "Use the current dark interface", LastStopColors.BlueSoft, LastStopIcons.Moon)
}

private object AppearanceStore {
    private const val PreferencesName = "last_stop_appearance"
    private const val IconKey = "icon"
    private const val DisplayKey = "display"

    fun icon(context: Context): AppearanceIconOption {
        val value = context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getString(IconKey, AppearanceIconOption.Default.name)
        return AppearanceIconOption.entries.firstOrNull { it.name == value } ?: AppearanceIconOption.Default
    }

    fun display(context: Context): AppearanceDisplayOption {
        val value = context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getString(DisplayKey, AppearanceDisplayOption.Dark.name)
        return AppearanceDisplayOption.entries.firstOrNull { it.name == value } ?: AppearanceDisplayOption.Dark
    }

    fun saveIcon(context: Context, icon: AppearanceIconOption) {
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit()
            .putString(IconKey, icon.name)
            .apply()
    }

    fun saveDisplay(context: Context, display: AppearanceDisplayOption) {
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit()
            .putString(DisplayKey, display.name)
            .apply()
    }
}

private object AddressStore {
    private const val PreferencesName = "last_stop_addresses"
    private const val AddressesKey = "addresses"

    fun summary(context: Context): String {
        val addresses = load(context)
        return if (addresses.isEmpty()) {
            "No saved addresses"
        } else {
            "${addresses.size} saved address${if (addresses.size == 1) "" else "es"}"
        }
    }

    fun load(context: Context): List<ShippingAddress> {
        val json = context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getString(AddressesKey, null) ?: return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()

        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val name = item.optString("name")
                val line1 = item.optString("line1")
                val city = item.optString("city")
                val postcode = item.optString("postcode")
                val country = item.optString("country")
                if (name.isNotBlank() && line1.isNotBlank() && city.isNotBlank() && postcode.isNotBlank() && country.isNotBlank()) {
                    add(
                        ShippingAddress(
                            id = item.optString("id", UUID.randomUUID().toString()),
                            name = name,
                            line1 = line1,
                            line2 = item.optString("line2"),
                            city = city,
                            postcode = postcode,
                            country = country
                        )
                    )
                }
            }
        }
    }

    fun save(context: Context, addresses: List<ShippingAddress>) {
        val array = JSONArray()
        addresses.forEach { address ->
            array.put(
                JSONObject()
                    .put("id", address.id)
                    .put("name", address.name)
                    .put("line1", address.line1)
                    .put("line2", address.line2)
                    .put("city", address.city)
                    .put("postcode", address.postcode)
                    .put("country", address.country)
            )
        }
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit()
            .putString(AddressesKey, array.toString())
            .apply()
    }
}

private object PackageStore {
    private const val PreferencesName = "last_stop_packages"
    private const val PackagesKey = "packages"

    fun load(context: Context): List<TrackedPackage> {
        val json = context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getString(PackagesKey, null) ?: return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()

        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val trackingNumber = item.optString("trackingNumber").orEmpty()
                if (trackingNumber.isNotBlank()) {
                    val events = item.optJSONArray("trackingEvents")?.let { eventsJson ->
                        buildList {
                            for (eventIndex in 0 until eventsJson.length()) {
                                val event = eventsJson.optJSONObject(eventIndex) ?: continue
                                add(
                                    TrackingEvent(
                                        id = event.optString("id", UUID.randomUUID().toString()),
                                        title = event.optString("title", "Tracking update"),
                                        location = event.optString("location", "Location unavailable"),
                                        timestamp = event.optLong("timestamp", System.currentTimeMillis()),
                                        syncTimestamp = if (event.has("syncTimestamp") && !event.isNull("syncTimestamp")) event.optLong("syncTimestamp") else null
                                    )
                                )
                            }
                        }
                    }.orEmpty()

                    val resolvedSlug = item.optString("resolvedSlug").takeIf { it.isNotBlank() }
                    // Prefer the courier AfterShip resolved (so regional couriers like Amazon
                    // Shipping UK keep their carrier), falling back to local detection.
                    val carrier = resolvedSlug
                        ?.let { Carrier.fromAfterShipSlug(it) }
                        ?.takeIf { it != Carrier.Unknown }
                        ?.let { CarrierGuess(it, Confidence.High) }
                        ?: CarrierDetector.guess(trackingNumber)

                    add(
                        TrackedPackage(
                            id = item.optString("id", UUID.randomUUID().toString()),
                            trackingNumber = trackingNumber,
                            carrier = carrier,
                            stage = runCatching { PackageStage.valueOf(item.optString("stage")) }.getOrDefault(PackageStage.InTransit),
                            customName = item.optString("customName").takeIf { it.isNotBlank() },
                            trackingEvents = events,
                            isRegisteredWith17Track = item.optBoolean("isRegisteredWith17Track", false),
                            trackingError = item.optString("trackingError").takeIf { it.isNotBlank() },
                            lastTrackingRefresh = if (item.has("lastTrackingRefresh") && !item.isNull("lastTrackingRefresh")) item.optLong("lastTrackingRefresh") else null,
                            resolvedSlug = resolvedSlug
                        )
                    )
                }
            }
        }
    }

    fun save(context: Context, packages: List<TrackedPackage>) {
        val array = JSONArray()
        packages.forEach { packageItem ->
            val events = JSONArray()
            packageItem.trackingEvents.forEach { event ->
                events.put(
                    JSONObject()
                        .put("id", event.id)
                        .put("title", event.title)
                        .put("location", event.location)
                        .put("timestamp", event.timestamp)
                        .put("syncTimestamp", event.syncTimestamp)
                )
            }
            array.put(
                JSONObject()
                    .put("id", packageItem.id)
                    .put("trackingNumber", packageItem.trackingNumber)
                    .put("stage", packageItem.stage.name)
                    .put("customName", packageItem.customName)
                    .put("trackingEvents", events)
                    .put("isRegisteredWith17Track", packageItem.isRegisteredWith17Track)
                    .put("trackingError", packageItem.trackingError)
                    .put("lastTrackingRefresh", packageItem.lastTrackingRefresh)
                    .put("resolvedSlug", packageItem.resolvedSlug)
            )
        }
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit()
            .putString(PackagesKey, array.toString())
            .apply()
    }
}

private enum class AppTab(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    Track("Today", "7 active packages", LastStopIcons.Calendar),
    Map("Map", "3 deliveries moving now", LastStopIcons.Pin),
    Add("Add package", "Scan, paste, or import", LastStopIcons.Plus),
    Alerts("Updates", "Carrier updates by time", LastStopIcons.Bell),
    Account("Account", "Delivery settings", LastStopIcons.Person)
}

private object LastStopColors {
    private var display = AppearanceDisplayOption.Dark

    private val dark = Palette(
        ink = Color(0xFF0B0D12),
        panel = Color(0xFF161922),
        panelRaised = Color(0xFF252C3A),
        card = Color(0xFF121720),
        map = Color(0xFF101722),
        track = Color(0xFF252B36),
        border = Color(0xFF303A4A),
        text = Color(0xFFF7F8FA),
        secondaryText = Color(0xFFA7B0BE),
        muted = Color(0xFF7D8796),
        icon = Color(0xFF9AA3B2),
        blue = Color(0xFF3E8BFF),
        blueSoft = Color(0xFF6EA8FF),
        amber = Color(0xFFFFB000),
        mint = Color(0xFF2DD4BF),
        red = Color(0xFFFF5A66)
    )

    private val light = Palette(
        ink = Color(0xFFF1F4F9),
        panel = Color(0xFFFFFFFF),
        panelRaised = Color(0xFFE6ECF6),
        card = Color(0xFFFFFFFF),
        map = Color(0xFFEAEEF7),
        track = Color(0xFFCCD7E6),
        border = Color(0xFFBDCADA),
        text = Color(0xFF0E1420),
        secondaryText = Color(0xFF344155),
        muted = Color(0xFF5F7088),
        icon = Color(0xFF47566A),
        blue = Color(0xFF1A4ED8),
        blueSoft = Color(0xFF2563EB),
        amber = Color(0xFFB56B00),
        mint = Color(0xFF007F6E),
        red = Color(0xFFCC283C)
    )

    fun use(selectedDisplay: AppearanceDisplayOption) {
        display = selectedDisplay
    }

    private val palette: Palette
        get() = if (display == AppearanceDisplayOption.Light) light else dark

    val Ink: Color get() = palette.ink
    val Panel: Color get() = palette.panel
    val PanelRaised: Color get() = palette.panelRaised
    val Card: Color get() = palette.card
    val Map: Color get() = palette.map
    val Track: Color get() = palette.track
    val Border: Color get() = palette.border
    val Text: Color get() = palette.text
    val SecondaryText: Color get() = palette.secondaryText
    val Muted: Color get() = palette.muted
    val Icon: Color get() = palette.icon
    val Blue: Color get() = palette.blue
    val BlueSoft: Color get() = palette.blueSoft
    val Amber: Color get() = palette.amber
    val Mint: Color get() = palette.mint
    val Red: Color get() = palette.red

    private data class Palette(
        val ink: Color,
        val panel: Color,
        val panelRaised: Color,
        val card: Color,
        val map: Color,
        val track: Color,
        val border: Color,
        val text: Color,
        val secondaryText: Color,
        val muted: Color,
        val icon: Color,
        val blue: Color,
        val blueSoft: Color,
        val amber: Color,
        val mint: Color,
        val red: Color
    )
}

private object LastStopIcons {
    val MoreHorizontal: ImageVector = ImageVector.Builder("MoreHorizontal", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(6f, 12f)
            curveTo(6f, 10.9f, 6.9f, 10f, 8f, 10f)
            curveTo(9.1f, 10f, 10f, 10.9f, 10f, 12f)
            curveTo(10f, 13.1f, 9.1f, 14f, 8f, 14f)
            curveTo(6.9f, 14f, 6f, 13.1f, 6f, 12f)
            close()
            moveTo(10f, 12f)
            curveTo(10f, 10.9f, 10.9f, 10f, 12f, 10f)
            curveTo(13.1f, 10f, 14f, 10.9f, 14f, 12f)
            curveTo(14f, 13.1f, 13.1f, 14f, 12f, 14f)
            curveTo(10.9f, 14f, 10f, 13.1f, 10f, 12f)
            close()
            moveTo(14f, 12f)
            curveTo(14f, 10.9f, 14.9f, 10f, 16f, 10f)
            curveTo(17.1f, 10f, 18f, 10.9f, 18f, 12f)
            curveTo(18f, 13.1f, 17.1f, 14f, 16f, 14f)
            curveTo(14.9f, 14f, 14f, 13.1f, 14f, 12f)
            close()
        }
    }.build()

    val Calendar: ImageVector = ImageVector.Builder("Calendar", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(6f, 4f)
            horizontalLineTo(7f)
            verticalLineTo(3f)
            curveTo(7f, 2.45f, 7.45f, 2f, 8f, 2f)
            curveTo(8.55f, 2f, 9f, 2.45f, 9f, 3f)
            verticalLineTo(4f)
            horizontalLineTo(15f)
            verticalLineTo(3f)
            curveTo(15f, 2.45f, 15.45f, 2f, 16f, 2f)
            curveTo(16.55f, 2f, 17f, 2.45f, 17f, 3f)
            verticalLineTo(4f)
            horizontalLineTo(18f)
            curveTo(19.66f, 4f, 21f, 5.34f, 21f, 7f)
            verticalLineTo(18f)
            curveTo(21f, 19.66f, 19.66f, 21f, 18f, 21f)
            horizontalLineTo(6f)
            curveTo(4.34f, 21f, 3f, 19.66f, 3f, 18f)
            verticalLineTo(7f)
            curveTo(3f, 5.34f, 4.34f, 4f, 6f, 4f)
            close()
            moveTo(5f, 9f)
            verticalLineTo(18f)
            curveTo(5f, 18.55f, 5.45f, 19f, 6f, 19f)
            horizontalLineTo(18f)
            curveTo(18.55f, 19f, 19f, 18.55f, 19f, 18f)
            verticalLineTo(9f)
            close()
        }
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(7f, 12f)
            horizontalLineTo(9f)
            verticalLineTo(14f)
            horizontalLineTo(7f)
            close()
            moveTo(11f, 12f)
            horizontalLineTo(13f)
            verticalLineTo(14f)
            horizontalLineTo(11f)
            close()
            moveTo(15f, 12f)
            horizontalLineTo(17f)
            verticalLineTo(14f)
            horizontalLineTo(15f)
            close()
            moveTo(7f, 16f)
            horizontalLineTo(9f)
            verticalLineTo(18f)
            horizontalLineTo(7f)
            close()
            moveTo(11f, 16f)
            horizontalLineTo(13f)
            verticalLineTo(18f)
            horizontalLineTo(11f)
            close()
        }
    }.build()

    val Pin: ImageVector = ImageVector.Builder("Pin", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 22f)
            curveTo(7.5f, 16.8f, 5f, 12.9f, 5f, 9.5f)
            curveTo(5f, 5.4f, 8.1f, 2f, 12f, 2f)
            curveTo(15.9f, 2f, 19f, 5.4f, 19f, 9.5f)
            curveTo(19f, 12.9f, 16.5f, 16.8f, 12f, 22f)
            close()
            moveTo(12f, 12.1f)
            curveTo(13.5f, 12.1f, 14.7f, 10.9f, 14.7f, 9.4f)
            curveTo(14.7f, 7.9f, 13.5f, 6.7f, 12f, 6.7f)
            curveTo(10.5f, 6.7f, 9.3f, 7.9f, 9.3f, 9.4f)
            curveTo(9.3f, 10.9f, 10.5f, 12.1f, 12f, 12.1f)
            close()
        }
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black), fillAlpha = 0.7f) {
            moveTo(8f, 23f)
            curveTo(8f, 22.4f, 9.8f, 21.9f, 12f, 21.9f)
            curveTo(14.2f, 21.9f, 16f, 22.4f, 16f, 23f)
            curveTo(16f, 23.6f, 14.2f, 24f, 12f, 24f)
            curveTo(9.8f, 24f, 8f, 23.6f, 8f, 23f)
            close()
        }
    }.build()

    val Plus: ImageVector = ImageVector.Builder("Plus", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(10f, 4f)
            horizontalLineTo(14f)
            verticalLineTo(10f)
            horizontalLineTo(20f)
            verticalLineTo(14f)
            horizontalLineTo(14f)
            verticalLineTo(20f)
            horizontalLineTo(10f)
            verticalLineTo(14f)
            horizontalLineTo(4f)
            verticalLineTo(10f)
            horizontalLineTo(10f)
            close()
        }
    }.build()

    val ExternalLink: ImageVector = ImageVector.Builder("ExternalLink", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(8f, 7f)
            horizontalLineTo(6.5f)
            curveTo(4.6f, 7f, 3f, 8.6f, 3f, 10.5f)
            verticalLineTo(17.5f)
            curveTo(3f, 19.4f, 4.6f, 21f, 6.5f, 21f)
            horizontalLineTo(13.5f)
            curveTo(15.4f, 21f, 17f, 19.4f, 17f, 17.5f)
            verticalLineTo(16f)
            moveTo(11f, 13f)
            lineTo(21f, 3f)
            moveTo(14f, 3f)
            horizontalLineTo(21f)
            verticalLineTo(10f)
        }
    }.build()

    val Bell: ImageVector = ImageVector.Builder("Bell", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 3f)
            curveTo(12.8f, 3f, 13.4f, 3.6f, 13.4f, 4.4f)
            verticalLineTo(5.1f)
            curveTo(16.2f, 5.8f, 18f, 8.4f, 18.2f, 12.2f)
            curveTo(18.3f, 14.2f, 20.4f, 15.1f, 20.4f, 17f)
            curveTo(20.4f, 18.1f, 19.6f, 18.8f, 18.5f, 18.8f)
            horizontalLineTo(14.9f)
            curveTo(14.5f, 20.2f, 13.4f, 21.2f, 12f, 21.2f)
            curveTo(10.6f, 21.2f, 9.5f, 20.2f, 9.1f, 18.8f)
            horizontalLineTo(5.5f)
            curveTo(4.4f, 18.8f, 3.6f, 18.1f, 3.6f, 17f)
            curveTo(3.6f, 15.1f, 5.7f, 14.2f, 5.8f, 12.2f)
            curveTo(6f, 8.4f, 7.8f, 5.8f, 10.6f, 5.1f)
            verticalLineTo(4.4f)
            curveTo(10.6f, 3.6f, 11.2f, 3f, 12f, 3f)
            close()
        }
    }.build()

    val Person: ImageVector = ImageVector.Builder("Person", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 12f)
            curveTo(14.2f, 12f, 16f, 10.2f, 16f, 8f)
            curveTo(16f, 5.8f, 14.2f, 4f, 12f, 4f)
            curveTo(9.8f, 4f, 8f, 5.8f, 8f, 8f)
            curveTo(8f, 10.2f, 9.8f, 12f, 12f, 12f)
            close()
            moveTo(5f, 21f)
            curveTo(5.3f, 16.8f, 8.1f, 14.5f, 12f, 14.5f)
            curveTo(15.9f, 14.5f, 18.7f, 16.8f, 19f, 21f)
            close()
        }
    }.build()

    val Box: ImageVector = ImageVector.Builder("Box", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(4f, 7f)
            lineTo(12f, 3f)
            lineTo(20f, 7f)
            verticalLineTo(17f)
            lineTo(12f, 21f)
            lineTo(4f, 17f)
            close()
            moveTo(12f, 5.2f)
            lineTo(7f, 7.7f)
            lineTo(12f, 10.2f)
            lineTo(17f, 7.7f)
            close()
            moveTo(6f, 9.4f)
            verticalLineTo(15.8f)
            lineTo(11f, 18.3f)
            verticalLineTo(11.8f)
            close()
            moveTo(18f, 9.4f)
            lineTo(13f, 11.8f)
            verticalLineTo(18.3f)
            lineTo(18f, 15.8f)
            close()
        }
    }.build()

    val Mail: ImageVector = ImageVector.Builder("Mail", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(4f, 6f)
            horizontalLineTo(20f)
            curveTo(21.1f, 6f, 22f, 6.9f, 22f, 8f)
            verticalLineTo(18f)
            curveTo(22f, 19.1f, 21.1f, 20f, 20f, 20f)
            horizontalLineTo(4f)
            curveTo(2.9f, 20f, 2f, 19.1f, 2f, 18f)
            verticalLineTo(8f)
            curveTo(2f, 6.9f, 2.9f, 6f, 4f, 6f)
            close()
            moveTo(4.7f, 8f)
            lineTo(12f, 12.6f)
            lineTo(19.3f, 8f)
            horizontalLineTo(4.7f)
            close()
            moveTo(4f, 10.3f)
            verticalLineTo(18f)
            horizontalLineTo(20f)
            verticalLineTo(10.3f)
            lineTo(12f, 15.3f)
            close()
        }
    }.build()

    val Sun: ImageVector = ImageVector.Builder("Sun", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 7f)
            curveTo(14.8f, 7f, 17f, 9.2f, 17f, 12f)
            curveTo(17f, 14.8f, 14.8f, 17f, 12f, 17f)
            curveTo(9.2f, 17f, 7f, 14.8f, 7f, 12f)
            curveTo(7f, 9.2f, 9.2f, 7f, 12f, 7f)
            close()
            moveTo(11f, 2f)
            horizontalLineTo(13f)
            verticalLineTo(5f)
            horizontalLineTo(11f)
            close()
            moveTo(11f, 19f)
            horizontalLineTo(13f)
            verticalLineTo(22f)
            horizontalLineTo(11f)
            close()
            moveTo(2f, 11f)
            horizontalLineTo(5f)
            verticalLineTo(13f)
            horizontalLineTo(2f)
            close()
            moveTo(19f, 11f)
            horizontalLineTo(22f)
            verticalLineTo(13f)
            horizontalLineTo(19f)
            close()
            moveTo(4.2f, 5.6f)
            lineTo(5.6f, 4.2f)
            lineTo(7.8f, 6.4f)
            lineTo(6.4f, 7.8f)
            close()
            moveTo(16.2f, 17.6f)
            lineTo(17.6f, 16.2f)
            lineTo(19.8f, 18.4f)
            lineTo(18.4f, 19.8f)
            close()
            moveTo(16.2f, 6.4f)
            lineTo(18.4f, 4.2f)
            lineTo(19.8f, 5.6f)
            lineTo(17.6f, 7.8f)
            close()
            moveTo(4.2f, 18.4f)
            lineTo(6.4f, 16.2f)
            lineTo(7.8f, 17.6f)
            lineTo(5.6f, 19.8f)
            close()
        }
    }.build()

    val Moon: ImageVector = ImageVector.Builder("Moon", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(20.5f, 15.4f)
            curveTo(19.1f, 18.7f, 15.9f, 21f, 12.1f, 21f)
            curveTo(7.1f, 21f, 3f, 16.9f, 3f, 11.9f)
            curveTo(3f, 8.1f, 5.3f, 4.9f, 8.6f, 3.5f)
            curveTo(8.2f, 4.5f, 8f, 5.5f, 8f, 6.6f)
            curveTo(8f, 11.8f, 12.2f, 16f, 17.4f, 16f)
            curveTo(18.5f, 16f, 19.5f, 15.8f, 20.5f, 15.4f)
            close()
        }
    }.build()

    val Home: ImageVector = ImageVector.Builder("Home", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(3f, 11f)
            lineTo(12f, 3f)
            lineTo(21f, 11f)
            verticalLineTo(21f)
            horizontalLineTo(15f)
            verticalLineTo(15f)
            horizontalLineTo(9f)
            verticalLineTo(21f)
            horizontalLineTo(3f)
            close()
        }
    }.build()

    val ClockRefresh: ImageVector = ImageVector.Builder("ClockRefresh", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 3f)
            curveTo(7f, 3f, 3f, 7f, 3f, 12f)
            curveTo(3f, 17f, 7f, 21f, 12f, 21f)
            curveTo(16.2f, 21f, 19.7f, 18.2f, 20.7f, 14.4f)
            horizontalLineTo(18.3f)
            curveTo(17.4f, 17f, 14.9f, 18.9f, 12f, 18.9f)
            curveTo(8.2f, 18.9f, 5.1f, 15.8f, 5.1f, 12f)
            curveTo(5.1f, 8.2f, 8.2f, 5.1f, 12f, 5.1f)
            curveTo(14.1f, 5.1f, 16f, 6.1f, 17.3f, 7.7f)
            horizontalLineTo(14.8f)
            verticalLineTo(9.8f)
            horizontalLineTo(21f)
            verticalLineTo(3.6f)
            horizontalLineTo(18.9f)
            verticalLineTo(6.1f)
            curveTo(17.2f, 4.2f, 14.8f, 3f, 12f, 3f)
            close()
            moveTo(11f, 7f)
            horizontalLineTo(13f)
            verticalLineTo(12.3f)
            lineTo(16.6f, 14.4f)
            lineTo(15.6f, 16.1f)
            lineTo(11f, 13.4f)
            close()
        }
    }.build()

    val Bolt: ImageVector = ImageVector.Builder("Bolt", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(13f, 2f)
            lineTo(5f, 13f)
            horizontalLineTo(11f)
            lineTo(9f, 22f)
            lineTo(19f, 9f)
            horizontalLineTo(13f)
            close()
        }
    }.build()

    val Plane: ImageVector = ImageVector.Builder("Plane", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(21f, 16f)
            lineTo(13f, 12.8f)
            verticalLineTo(20f)
            lineTo(10.8f, 20f)
            lineTo(8f, 12f)
            lineTo(3f, 10f)
            verticalLineTo(7.8f)
            lineTo(8f, 8.8f)
            lineTo(10.8f, 1f)
            horizontalLineTo(13f)
            verticalLineTo(10.1f)
            lineTo(21f, 7f)
            verticalLineTo(10f)
            lineTo(15f, 12f)
            lineTo(21f, 14f)
            close()
        }
    }.build()

    val Truck: ImageVector = ImageVector.Builder("Truck", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(3f, 6f)
            horizontalLineTo(14f)
            verticalLineTo(16f)
            horizontalLineTo(3f)
            close()
            moveTo(15f, 9f)
            horizontalLineTo(18.5f)
            lineTo(21f, 12f)
            verticalLineTo(16f)
            horizontalLineTo(15f)
            close()
            moveTo(7f, 20f)
            curveTo(5.9f, 20f, 5f, 19.1f, 5f, 18f)
            curveTo(5f, 16.9f, 5.9f, 16f, 7f, 16f)
            curveTo(8.1f, 16f, 9f, 16.9f, 9f, 18f)
            curveTo(9f, 19.1f, 8.1f, 20f, 7f, 20f)
            close()
            moveTo(17f, 20f)
            curveTo(15.9f, 20f, 15f, 19.1f, 15f, 18f)
            curveTo(15f, 16.9f, 15.9f, 16f, 17f, 16f)
            curveTo(18.1f, 16f, 19f, 16.9f, 19f, 18f)
            curveTo(19f, 19.1f, 18.1f, 20f, 17f, 20f)
            close()
        }
    }.build()

    val Check: ImageVector = ImageVector.Builder("Check", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(6.5f, 2f, 2f, 6.5f, 2f, 12f)
            curveTo(2f, 17.5f, 6.5f, 22f, 12f, 22f)
            curveTo(17.5f, 22f, 22f, 17.5f, 22f, 12f)
            curveTo(22f, 6.5f, 17.5f, 2f, 12f, 2f)
            close()
            moveTo(10.6f, 15.8f)
            lineTo(6.8f, 12f)
            lineTo(8.2f, 10.6f)
            lineTo(10.6f, 13f)
            lineTo(15.8f, 7.8f)
            lineTo(17.2f, 9.2f)
            close()
        }
    }.build()

    val Barcode: ImageVector = ImageVector.Builder("Barcode", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(4f, 4f)
            horizontalLineTo(9f)
            verticalLineTo(6f)
            horizontalLineTo(6f)
            verticalLineTo(9f)
            horizontalLineTo(4f)
            close()
            moveTo(15f, 4f)
            horizontalLineTo(20f)
            verticalLineTo(9f)
            horizontalLineTo(18f)
            verticalLineTo(6f)
            horizontalLineTo(15f)
            close()
            moveTo(4f, 15f)
            horizontalLineTo(6f)
            verticalLineTo(18f)
            horizontalLineTo(9f)
            verticalLineTo(20f)
            horizontalLineTo(4f)
            close()
            moveTo(18f, 15f)
            horizontalLineTo(20f)
            verticalLineTo(20f)
            horizontalLineTo(15f)
            verticalLineTo(18f)
            horizontalLineTo(18f)
            close()
            moveTo(8f, 8f)
            horizontalLineTo(10f)
            verticalLineTo(16f)
            horizontalLineTo(8f)
            close()
            moveTo(12f, 8f)
            horizontalLineTo(14f)
            verticalLineTo(16f)
            horizontalLineTo(12f)
            close()
            moveTo(16f, 8f)
            horizontalLineTo(17.5f)
            verticalLineTo(16f)
            horizontalLineTo(16f)
            close()
        }
    }.build()
}

@Preview(showBackground = true)
@Composable
private fun LastStopPreview() {
    LastStopRoot()
}
