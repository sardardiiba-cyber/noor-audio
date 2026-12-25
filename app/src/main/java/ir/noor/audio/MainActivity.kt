package ir.noor.audio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Forest = Color(0xFF102117)
private val ForestLight = Color(0xFF1D3828)
private val Gold = Color(0xFFC9A66B)
private val Cream = Color(0xFFF2E8D4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NoorApp() }
    }
}

@Composable
private fun NoorApp() {
    var selectedTab by remember { mutableStateOf(0) }
    var onlineAvailable by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Gold, onPrimary = Forest, background = Forest, surface = ForestLight,
        onBackground = Cream, onSurface = Cream
    )) {
        Scaffold(containerColor = Forest, bottomBar = {
            NavigationBar(containerColor = Color(0xFF0B1710), contentColor = Cream) {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.GraphicEq, null) }, label = { Text("پلیر گوشی") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Wifi, null) }, label = { Text("دنیای نور") })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.FavoriteBorder, null) }, label = { Text("علاقه‌مندی‌ها") })
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("NOOR", color = Gold, fontSize = 12.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold)
                        Text("نور", color = Cream, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(shape = RoundedCornerShape(50), color = ForestLight) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudDone, null, tint = Gold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (onlineAvailable) "آنلاین" else "آفلاین‌محور", color = Cream, fontSize = 11.sp)
                        }
                    }
                }
                if (selectedTab == 0) {
                    HeroArchitecture()
                    Text("پخش‌کنندهٔ شما", color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
                    Surface(color = ForestLight, shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .25f))) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(176.dp).background(Brush.radialGradient(listOf(Color(0xFF476344), Color(0xFF172D20), Forest)), RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.MusicNote, null, tint = Gold, modifier = Modifier.size(72.dp))
                            }
                            Spacer(Modifier.height(18.dp))
                            Text("هنوز فایلی انتخاب نشده", color = Cream, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("برای شروع، فایل‌های صوتی گوشی را انتخاب کنید.", color = Cream.copy(alpha = .65f), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { /* Local audio picker is the next implementation stage */ }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Forest), shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.FolderOpen, null)
                                Spacer(Modifier.width(8.dp))
                                Text("انتخاب فایل‌های صوتی")
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {}) { Icon(Icons.Rounded.SkipPrevious, null, tint = Cream) }
                                FilledIconButton(onClick = {}, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Gold, contentColor = Forest), modifier = Modifier.size(58.dp)) { Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(32.dp)) }
                                IconButton(onClick = {}) { Icon(Icons.Rounded.SkipNext, null, tint = Cream) }
                            }
                            Text("کنترل‌های پیشرفته، صف پخش و زمان‌سنج خواب در پلیر کامل فعال خواهند شد.", color = Cream.copy(alpha = .5f), fontSize = 10.sp, textAlign = TextAlign.Center)
                        }
                    }
                    Text("کتابخانهٔ آفلاین", color = Cream, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
                    Text("فایل‌های انتخاب‌شده از حافظهٔ گوشی، مستقل از اینترنت در این قسمت در دسترس خواهند بود.", color = Cream.copy(alpha = .65f), fontSize = 12.sp)
                } else if (selectedTab == 1) {
                    HeroArchitecture()
                    Text("محتوای آنلاین نور", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("این بخش محتوای سایت را از راه دور دریافت می‌کند. تغییر محتوا و چیدمان آن از پنل سایت انجام می‌شود و به انتشار نسخهٔ تازهٔ اپ نیاز ندارد.", color = Cream.copy(alpha = .72f), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(18.dp))
                    OutlinedButton(onClick = { onlineAvailable = !onlineAvailable }, border = androidx.compose.foundation.BorderStroke(1.dp, Gold), colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)) { Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(8.dp)); Text("بررسی اتصال سایت") }
                } else {
                    Text("علاقه‌مندی‌ها", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("قطعه‌های محبوب شما در این قسمت جمع‌آوری می‌شوند.", color = Cream.copy(alpha = .7f), modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun HeroArchitecture() {
    Surface(color = Color(0xFF14291D), shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .22f))) {
        Box(Modifier.fillMaxWidth().height(188.dp).background(Brush.horizontalGradient(listOf(Color(0xFF0E1D14), Color(0xFF203A29), Color(0xFF0E1D14)))), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("۞", color = Gold.copy(alpha = .85f), fontSize = 56.sp)
                Text("روایت روشنایی", color = Gold, fontSize = 11.sp, letterSpacing = 3.sp)
                Text("آرام · عمیق · ماندگار", color = Cream.copy(alpha = .65f), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
