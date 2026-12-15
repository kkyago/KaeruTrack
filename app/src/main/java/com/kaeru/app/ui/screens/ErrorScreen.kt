package com.kaeru.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kaeru.app.R
import com.kaeru.app.tracking.TrackingError

@Composable
fun ErrorScreen(
    error: TrackingError,
    code: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val icon: ImageVector
    val title: String
    val description: String
    val primaryLabel: String
    val primaryIcon: ImageVector
    val primaryAction: () -> Unit
    val secondaryLabel: String?
    val secondaryAction: (() -> Unit)?

    when (error) {
        TrackingError.UNSUPPORTED_CODE -> {
            icon = Icons.Outlined.SearchOff
            title = stringResource(R.string.unsupported_code_title)
            description = stringResource(R.string.unsupported_code_desc, code)
            primaryLabel = stringResource(R.string.back)
            primaryIcon = Icons.AutoMirrored.Filled.ArrowBack
            primaryAction = onBack
            secondaryLabel = null
            secondaryAction = null
        }

        TrackingError.NETWORK -> {
            icon = Icons.Outlined.WifiOff
            title = stringResource(R.string.error_network_title)
            description = stringResource(R.string.error_network_desc)
            primaryLabel = stringResource(R.string.retry)
            primaryIcon = Icons.Outlined.Refresh
            primaryAction = onRetry
            secondaryLabel = stringResource(R.string.back)
            secondaryAction = onBack
        }

        TrackingError.NOT_FOUND -> {
            icon = Icons.Outlined.Inventory2
            title = stringResource(R.string.error_not_found_title)
            description = stringResource(R.string.error_not_found_desc, code)
            primaryLabel = stringResource(R.string.retry)
            primaryIcon = Icons.Outlined.Refresh
            primaryAction = onRetry
            secondaryLabel = stringResource(R.string.back)
            secondaryAction = onBack
        }

        TrackingError.INVALID_CPF, TrackingError.UNKNOWN -> {
            icon = Icons.Outlined.ErrorOutline
            title = stringResource(R.string.error)
            description = stringResource(R.string.error_unknown_desc)
            primaryLabel = stringResource(R.string.retry)
            primaryIcon = Icons.Outlined.Refresh
            primaryAction = onRetry
            secondaryLabel = stringResource(R.string.back)
            secondaryAction = onBack
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(primaryColor.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = primaryColor
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = primaryAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = primaryColor,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.fillMaxWidth(0.7f)
        ) {
            Icon(
                imageVector = primaryIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(primaryLabel)
        }

        if (secondaryAction != null && secondaryLabel != null) {
            TextButton(onClick = secondaryAction) {
                Text(secondaryLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
