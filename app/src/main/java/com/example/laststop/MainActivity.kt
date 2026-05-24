package com.example.laststop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.laststop.ui.theme.LastStopTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LastStopTheme {
                LastStopApp()
            }
        }
    }
}

@Composable
private fun LastStopApp() {
    var selectedTab by remember { mutableStateOf(AppTab.Track) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LastStopColors.Ink)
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
            Header(selectedTab)

            when (selectedTab) {
                AppTab.Track -> TrackDashboard()
                AppTab.Map -> LiveMapScreen()
                AppTab.Add -> AddPackageScreen()
                AppTab.Alerts -> AlertsScreen()
                AppTab.Account -> AccountScreen()
            }
        }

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
}

@Composable
private fun Header(selectedTab: AppTab) {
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
                text = selectedTab.subtitle,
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
private fun TrackDashboard() {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        HeroPackageCard()
        DelayInsightCard()
        SectionHeader("Next up")
        PackageRow("Nike", "Arrives tomorrow", LastStopColors.Amber)
        PackageRow("Etsy", "Label created", LastStopColors.Muted)
        PackageRow("Apple", "Pickup point ready", LastStopColors.Mint)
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
private fun LiveMapScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        MapPanel(modifier = Modifier.fillMaxWidth().height(310.dp))
        CardSurface {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Aesop is nearby", color = LastStopColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Driver is finishing two stops before yours. We will alert you before arrival.", color = LastStopColors.SecondaryText, fontSize = 14.sp, lineHeight = 20.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile("Distance", "4.2 mi", Modifier.weight(1f))
                    MetricTile("Stops", "2", Modifier.weight(1f))
                    MetricTile("ETA", "2:10 PM", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AddPackageScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LastStopColors.Panel.copy(alpha = 0.9f))
                .border(1.dp, LastStopColors.Border, RoundedCornerShape(12.dp)),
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
                    Text("1Z 98A 33R 04 7860 1815", color = LastStopColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                StatusChip("Paste", LastStopColors.Blue.copy(alpha = 0.16f), LastStopColors.BlueSoft)
            }
        }

        Button(
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LastStopColors.Blue)
        ) {
            Text("Track this package", modifier = Modifier.padding(vertical = 8.dp), fontWeight = FontWeight.Bold)
        }

        SectionHeader("Automatic imports")
        PackageRow("Connect Gmail", "Find orders as they ship", LastStopColors.Red)
        PackageRow("Forward emails", "Send receipts to track@laststop.app", LastStopColors.Mint)
    }
}

@Composable
private fun AlertsScreen() {
    val alerts = listOf(
        AlertItem("Now", "Aesop arrives earlier", "ETA moved up by 28 min after local scan.", LastStopColors.Mint),
        AlertItem("12 min ago", "Nike delayed", "Carrier says customs inspection added 1 day.", LastStopColors.Amber),
        AlertItem("1 hr ago", "Claim window opened", "Etsy package has no movement for 7 days.", LastStopColors.Red),
        AlertItem("Yesterday", "Apple ready for pickup", "Locker code expires tomorrow at 8 PM.", LastStopColors.Blue)
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        alerts.forEach { AlertCard(it) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(LastStopColors.Blue.copy(alpha = 0.16f))
                .border(1.dp, LastStopColors.Blue.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Morning delivery brief", color = LastStopColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Tomorrow at 8:00 AM - a clean summary before anything moves.", color = LastStopColors.BlueSoft, fontSize = 13.sp)
        }
    }
}

@Composable
private fun AccountScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CardSurface {
            Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Text("2026 delivery passport", color = LastStopColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row {
                    StatTile("128", "Orders", Modifier.weight(1f))
                    StatTile("14h", "Saved", Modifier.weight(1f))
                    StatTile("3", "Issues", Modifier.weight(1f))
                }
            }
        }

        SectionHeader("Controls")
        PackageRow("Connected inboxes", "Gmail, Outlook forwarding", LastStopColors.Blue)
        PackageRow("Delivery addresses", "Home, Studio, Mum", LastStopColors.Mint)
        PackageRow("Notification rules", "Quiet hours, signature alerts", LastStopColors.Amber)
        PackageRow("Claims and protection", "Open 1 issue", LastStopColors.Red)
    }
}

@Composable
private fun PackageRow(name: String, detail: String, tint: Color) {
    CardSurface(contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(tint),
                contentAlignment = Alignment.Center
            ) {
                Icon(LastStopIcons.Box, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(15.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, color = LastStopColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, color = LastStopColors.Muted, fontSize = 12.sp)
            }
            Text(">", color = LastStopColors.Border, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AlertCard(alert: AlertItem) {
    CardSurface {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(alert.color)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(alert.time, color = LastStopColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(alert.title, color = LastStopColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(alert.body, color = LastStopColors.SecondaryText, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun MapPanel(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LastStopColors.Map)
            .border(1.dp, LastStopColors.Border, RoundedCornerShape(8.dp))
    ) {
        val gridPaint = LastStopColors.Border.copy(alpha = 0.6f)
        for (index in 1..5) {
            val y = size.height * index / 6f
            drawLine(gridPaint, Offset(14f, y), Offset(size.width - 14f, y), strokeWidth = 1f)
        }
        for (index in 1..4) {
            val x = size.width * index / 5f
            drawLine(gridPaint, Offset(x, 14f), Offset(x, size.height - 14f), strokeWidth = 1f)
        }

        val path = Path().apply {
            moveTo(46f, size.height - 72f)
            lineTo(size.width / 2f - 18f, size.height - 72f)
            lineTo(size.width / 2f - 18f, size.height / 2f - 50f)
            lineTo(size.width - 82f, size.height / 2f - 50f)
        }
        drawPath(path, LastStopColors.Blue, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(LastStopColors.Mint, radius = 10f, center = Offset(46f, size.height - 72f))
        drawCircle(LastStopColors.Amber, radius = 13f, center = Offset(size.width - 82f, size.height / 2f - 50f))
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
                    .clickable { onSelectedTab(tab) },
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
private fun CardSurface(contentPadding: androidx.compose.ui.unit.Dp = 18.dp, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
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
private fun StatusChip(text: String, background: Color, foreground: Color) {
    Text(
        text = text,
        color = foreground,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LastStopColors.Map)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(label, color = LastStopColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Text(value, color = LastStopColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(value, color = LastStopColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(label, color = LastStopColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

private data class AlertItem(
    val time: String,
    val title: String,
    val body: String,
    val color: Color
)

private enum class AppTab(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    Track("Today", "7 active packages", LastStopIcons.Calendar),
    Map("Live map", "3 deliveries moving now", LastStopIcons.Pin),
    Add("Add package", "Scan, paste, or import", LastStopIcons.Plus),
    Alerts("Alerts", "Only the changes that matter", LastStopIcons.Bell),
    Account("Last Stop", "Delivery memory and controls", LastStopIcons.Person)
}

private object LastStopColors {
    val Ink = Color(0xFF0B0D12)
    val Panel = Color(0xFF161922)
    val PanelRaised = Color(0xFF252C3A)
    val Card = Color(0xFF121720)
    val Map = Color(0xFF101722)
    val Track = Color(0xFF252B36)
    val Border = Color(0xFF303A4A)
    val Text = Color(0xFFF7F8FA)
    val SecondaryText = Color(0xFFA7B0BE)
    val Muted = Color(0xFF7D8796)
    val Icon = Color(0xFF9AA3B2)
    val Blue = Color(0xFF3E8BFF)
    val BlueSoft = Color(0xFF6EA8FF)
    val Amber = Color(0xFFFFB000)
    val Mint = Color(0xFF2DD4BF)
    val Red = Color(0xFFFF5A66)
}

private object LastStopIcons {
    val Calendar: ImageVector = ImageVector.Builder("Calendar", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
            moveTo(7f, 2f)
            verticalLineTo(5f)
            moveTo(17f, 2f)
            verticalLineTo(5f)
            moveTo(4f, 8f)
            horizontalLineTo(20f)
            moveTo(6f, 4f)
            horizontalLineTo(18f)
            curveTo(19.1f, 4f, 20f, 4.9f, 20f, 6f)
            verticalLineTo(19f)
            curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
            horizontalLineTo(6f)
            curveTo(4.9f, 21f, 4f, 20.1f, 4f, 19f)
            verticalLineTo(6f)
            curveTo(4f, 4.9f, 4.9f, 4f, 6f, 4f)
            close()
            moveTo(8f, 13f)
            horizontalLineTo(16f)
            verticalLineTo(15f)
            horizontalLineTo(8f)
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
    LastStopTheme {
        LastStopApp()
    }
}
