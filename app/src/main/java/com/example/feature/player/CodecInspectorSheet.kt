package com.example.feature.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.Formatters
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.VideoCodecInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodecInspectorSheet(
    video: MediaItemModel?,
    codecInfo: VideoCodecInfo,
    onDismiss: () -> Unit
) {
    val colors = SonoraTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Codec Inspector", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.elevated,
                border = BorderStroke(0.75.dp, colors.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodecRow("File", video?.displayName ?: "—")
                    CodecRow("Container MIME", codecInfo.containerMime.ifBlank { video?.mimeType ?: "—" })
                    CodecRow("Video Codec", codecInfo.videoCodec)
                    CodecRow(
                        "Resolution",
                        when {
                            codecInfo.width > 0 -> "${codecInfo.width} × ${codecInfo.height}"
                            (video?.width ?: 0) > 0 -> "${video?.width} × ${video?.height}"
                            else -> "Auto"
                        }
                    )
                    CodecRow(
                        "Frame Rate",
                        if (codecInfo.frameRate > 0f) String.format(java.util.Locale.US, "%.2f fps", codecInfo.frameRate) else "—"
                    )
                    CodecRow(
                        "Video Bitrate",
                        if (codecInfo.videoBitrateBps > 0) "${codecInfo.videoBitrateBps / 1000} kbps" else "—"
                    )
                    CodecRow("Audio Codec", codecInfo.audioCodec)
                    CodecRow(
                        "Audio Stream",
                        if (codecInfo.audioSampleRateHz > 0) "${codecInfo.audioSampleRateHz} Hz · ${codecInfo.audioChannelCount} ch" else "—"
                    )
                    CodecRow("Language", codecInfo.language)
                    CodecRow("File Size", Formatters.formatFileSize(video?.sizeBytes ?: 0L))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun CodecRow(label: String, value: String) {
    val colors = SonoraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary, fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
