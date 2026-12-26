package ir.noor.audio.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.noor.audio.BuildConfig
import ir.noor.audio.core.Format
import ir.noor.audio.data.ThemeChoice
import ir.noor.audio.ui.theme.Noor

@Composable
fun SettingsScreen(viewModel: NoorViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = Noor.colors
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("تنظیمات", onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle("ظاهر برنامه")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("تیره", settings.theme == ThemeChoice.DARK) { viewModel.setTheme(ThemeChoice.DARK) }
                Chip("روشن", settings.theme == ThemeChoice.LIGHT) { viewModel.setTheme(ThemeChoice.LIGHT) }
                Chip("مانند گوشی", settings.theme == ThemeChoice.SYSTEM) { viewModel.setTheme(ThemeChoice.SYSTEM) }
            }

            SectionTitle("پخش در پس‌زمینه")
            NoorCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "اگر گوشی شما پخش را در پس‌زمینه قطع می‌کند، در تنظیمات برنامه، محدودیت باتری را برای «نور» بردارید.",
                        style = MaterialTheme.typography.bodyMedium, color = c.textMuted
                    )
                    LineButton("تنظیمات برنامه در گوشی", {
                        context.startActivity(
                            Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        )
                    }, Modifier.padding(top = 10.dp), Icons.Rounded.BatterySaver)
                }
            }

            SectionTitle("درباره")
            NoorCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("نور | NOOR", style = MaterialTheme.typography.headlineSmall, color = c.gold)
                    Text(
                        "نسخهٔ ${Format.digits(BuildConfig.VERSION_NAME)} — ساخت ${Format.number(BuildConfig.VERSION_CODE)}",
                        style = MaterialTheme.typography.bodySmall, color = c.textMuted
                    )
                    Text(
                        "پلیر گوشی بدون اینترنت کار می‌کند و فایل‌های شما از گوشی خارج نمی‌شوند.",
                        style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}
