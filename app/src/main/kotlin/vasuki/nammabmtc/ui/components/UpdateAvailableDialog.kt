package vasuki.nammabmtc.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import vasuki.nammabmtc.data.updater.AppUpdateInfo
import vasuki.nammabmtc.ui.theme.NammaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAvailableDialog(
    updateInfo: AppUpdateInfo,
    onDismissRequest: () -> Unit,
    caption: String = "A new version of Namma BMTC is ready to download.",
    onDownloadClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val versionLabel = updateInfo.versionName.trim().let { raw ->
        when {
            raw.isEmpty() -> ""
            raw.startsWith("v", ignoreCase = true) -> raw
            else -> "v$raw"
        }
    }
    val titleText = if (versionLabel.isNotEmpty()) {
        "Update available: $versionLabel"
    } else {
        "Update available"
    }

    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = NammaTheme.colors.surface,
            border = BorderStroke(1.dp, NammaTheme.colors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = NammaTheme.colors.accent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            tint = NammaTheme.colors.onAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = titleText,
                    style = NammaTheme.typography.title,
                    color = NammaTheme.colors.text
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = caption,
                    style = NammaTheme.typography.caption,
                    color = NammaTheme.colors.muted
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SecondaryButton(
                        text = "Later",
                        onClick = onDismissRequest,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = "Download",
                        onClick = {
                            if (onDownloadClick != null) {
                                onDownloadClick()
                            } else {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(updateInfo.downloadUrl)
                                )
                                runCatching { context.startActivity(intent) }
                            }
                            onDismissRequest()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
