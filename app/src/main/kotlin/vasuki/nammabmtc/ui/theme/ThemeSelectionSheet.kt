package vasuki.nammabmtc.ui.theme

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vasuki.nammabmtc.ui.components.CircleIconButton
import vasuki.nammabmtc.ui.components.NammaBottomSheet
import vasuki.nammabmtc.ui.components.NammaCard
import vasuki.nammabmtc.ui.components.SegmentedControl
import vasuki.nammabmtc.ui.components.ToggleRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectionSheet(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    checkUpdates: Boolean = true,
    onCheckUpdatesChange: (Boolean) -> Unit = {},
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current

    NammaBottomSheet(onDismissRequest = onDismissRequest) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Settings",
                style = NammaTheme.typography.title,
                color = NammaTheme.colors.text
            )
            CircleIconButton(
                icon = Icons.Default.Close,
                contentDescription = "Close",
                onClick = onDismissRequest
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "THEME",
            style = NammaTheme.typography.overline,
            color = NammaTheme.colors.muted
        )

        Spacer(modifier = Modifier.height(10.dp))

        SegmentedControl(
            options = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark),
            selectedOption = themeMode,
            onOptionSelected = onThemeModeChange,
            optionLabel = { it.name }
        )

        Spacer(modifier = Modifier.height(16.dp))

        ToggleRow(
            label = "Update alerts",
            subtitle = "Tell me when a new version is out",
            checked = checkUpdates,
            onCheckedChange = onCheckUpdatesChange
        )

        Spacer(modifier = Modifier.height(10.dp))

        NammaCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = NammaTheme.colors.surface,
            borderColor = NammaTheme.colors.border,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            onClick = {
                val upiId = "ramakanthacharya@axl"
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", upiId))
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                    Toast.makeText(context, "UPI ID copied: $upiId", Toast.LENGTH_SHORT).show()
                }
                val upiIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("upi://pay?pa=$upiId&pn=Ramakanth&cu=INR")
                )
                try {
                    context.startActivity(upiIntent)
                } catch (_: Exception) {
                    if (Build.VERSION.SDK_INT > Build.VERSION_CODES.S_V2) {
                        Toast.makeText(context, "UPI ID copied: $upiId", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Buy me a chai",
                        style = NammaTheme.typography.body,
                        color = NammaTheme.colors.text
                    )
                    Text(
                        text = "Tap to pay via UPI",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy UPI ID",
                    tint = NammaTheme.colors.accentText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Dev by Ramakanth",
            style = NammaTheme.typography.caption,
            color = NammaTheme.colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "UI redesigned by shrivatsav-0",
            style = NammaTheme.typography.caption,
            color = NammaTheme.colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
