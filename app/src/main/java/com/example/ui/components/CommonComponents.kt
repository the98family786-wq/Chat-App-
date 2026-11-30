package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.ReadReceiptBlue
import com.example.ui.theme.The98DeepTeal
import com.example.ui.theme.The98Emerald
import com.example.ui.theme.The98EmeraldBright
import com.example.util.NetworkQuality
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun The98Avatar(
    name: String,
    photoUrl: String?,
    size: Dp = 48.dp,
    online: Boolean = false,
    isGroup: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size)) {
        val initials = name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "98" }

        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(The98DeepTeal, The98Emerald))
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size).clip(CircleShape)
                )
            } else if (isGroup) {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = "$name group icon",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.55f)
                )
            } else {
                Text(
                    text = initials,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (online) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(OnlineGreen)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun DeliveryTickIcon(
    status: String,
    tintOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val (icon, tint, desc) = when (status) {
        "READ" -> Triple(Icons.Filled.DoneAll, ReadReceiptBlue, "Read")
        "DELIVERED" -> Triple(Icons.Filled.DoneAll, tintOverride ?: MaterialTheme.colorScheme.onSurfaceVariant, "Delivered")
        else -> Triple(Icons.Filled.Check, tintOverride ?: MaterialTheme.colorScheme.onSurfaceVariant, "Sent")
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(16.dp)
    )
}

@Composable
fun The98BrandBadge(size: Dp = 32.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(The98EmeraldBright, The98DeepTeal))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.MarkChatUnread,
            contentDescription = "THE98 CHAT Logo",
            tint = Color.White,
            modifier = Modifier.size(size * 0.62f)
        )
    }
}

@Composable
fun NetworkQualityBanner(quality: NetworkQuality) {
    if (quality == NetworkQuality.OFFLINE || quality == NetworkQuality.POOR) {
        Surface(
            color = if (quality == NetworkQuality.OFFLINE) Color(0xFFB71C1C) else Color(0xFFE65100),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = "Network status",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (quality == NetworkQuality.OFFLINE) {
                        "No internet connection • Messages will sync when back online"
                    } else {
                        "Weak connection • Reconnecting to THE98 CHAT..."
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun The98EmptyState(
    title: String,
    subtitle: String,
    useIllustration: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (useIllustration) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_chats),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(20.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

fun formatChatTimestamp(ts: Timestamp?): String {
    if (ts == null) return ""
    val date = ts.toDate()
    val diffMs = System.currentTimeMillis() - date.time
    return when {
        diffMs < 24 * 3600 * 1000L -> SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
        diffMs < 7 * 24 * 3600 * 1000L -> SimpleDateFormat("EEE", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(date)
    }
}

fun formatMessageTime(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%d:%02d".format(mins, secs)
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> "%.1f MB".format(bytes / (1024f * 1024f))
    }
}
