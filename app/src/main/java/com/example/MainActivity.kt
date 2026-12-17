package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sparkles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF090D1C)
private val Panel = Color(0xFF151C31)
private val PanelLight = Color(0xFF202A43)
private val Gold = Color(0xFFD9B878)
private val SoftText = Color(0xFFABB5C9)
private val White = Color(0xFFF7F4EE)

private data class TabSpec(val label: String, val icon: ImageVector)
private data class RoomPreview(val title: String, val category: String, val listeners: String, val live: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NadiElFanApp() }
    }
}

@Composable
private fun NadiElFanApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        TabSpec("الرئيسية", Icons.Rounded.Home),
        TabSpec("الغرف", Icons.Rounded.Headphones),
        TabSpec("الرسائل", Icons.Rounded.ChatBubbleOutline),
        TabSpec("حسابي", Icons.Rounded.PersonOutline)
    )

    MaterialTheme {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = Gold) {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF18213A), Ink, Ink)))
                    .padding(padding)
            ) {
                when (selectedTab) {
                    0 -> HomeContent(onOpenRooms = { selectedTab = 1 })
                    1 -> RoomsContent()
                    2 -> EmptyState(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "رسائلك",
                        subtitle = "ستظهر محادثاتك هنا بعد تسجيل الدخول وربط خدمة الرسائل."
                    )
                    else -> EmptyState(
                        icon = Icons.Rounded.PersonOutline,
                        title = "ملفي الشخصي",
                        subtitle = "ملفك الشخصي وإعدادات الحساب ستظهر هنا بعد إعداد تسجيل الدخول."
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeContent(onOpenRooms: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("NADI EL FAN", color = Gold, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Text("مساحتك.. صوتك.. مجتمعك", color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Surface(shape = CircleShape, color = PanelLight, modifier = Modifier.size(46.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Sparkles, contentDescription = null, tint = Gold)
                }
            }
        }

        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Panel),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("مرحبًا بك في نادي الفن", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("اكتشف الأصوات\nوالحكايات التي تجمعنا", color = White, fontSize = 25.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                Text("ادخل غرفة مباشرة، تعرّف على أشخاص جدد، وشارك الحوار باحترام.", color = SoftText, fontSize = 14.sp, lineHeight = 23.sp)
                Button(
                    onClick = onOpenRooms,
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("استكشف الغرف", fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("غرف مختارة", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("عرض الكل", color = Gold, fontSize = 12.sp)
        }
        RoomCard(RoomPreview("مساحة الفن والإبداع", "فن وثقافة", "24 مستمعًا", true))
        RoomCard(RoomPreview("حديث المساء", "دردشة عامة", "12 مستمعًا", true))
    }
}

@Composable
private fun RoomsContent() {
    val rooms = listOf(
        RoomPreview("مساحة الفن والإبداع", "فن وثقافة", "24 مستمعًا", true),
        RoomPreview("حديث المساء", "دردشة عامة", "12 مستمعًا", true),
        RoomPreview("أصدقاء الموسيقى", "موسيقى", "8 مستمعين", false)
    )
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("الغرف الصوتية", color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("اكتشف المساحات المفتوحة للنقاش", color = SoftText, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
        OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = Gold)
            Text("  البحث عن غرفة", color = White)
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(rooms) { room -> RoomCard(room) }
        }
    }
}

@Composable
private fun RoomCard(room: RoomPreview) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(shape = RoundedCornerShape(15.dp), color = PanelLight, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = Gold, modifier = Modifier.size(25.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(room.title, color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(room.category, color = SoftText, fontSize = 12.sp)
                Text(room.listeners, color = Gold, fontSize = 11.sp)
            }
            Surface(shape = RoundedCornerShape(9.dp), color = if (room.live) Color(0xFF24483F) else PanelLight) {
                Text(if (room.live) "مباشر" else "قريبًا", color = if (room.live) Color(0xFF9DE0BE) else SoftText, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
    }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(82.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(title, color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = SoftText, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
    }
}
