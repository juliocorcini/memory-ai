package com.memoryai.features.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.core.billing.ProStatusManager
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ProViewModel @Inject constructor(
    private val proStatusManager: ProStatusManager
) : ViewModel() {
    val isPro = proStatusManager.isPro

    fun togglePro() {
        proStatusManager.setProStatus(!proStatusManager.isPro.value)
    }
}

@Composable
fun ProScreen(
    viewModel: ProViewModel = hiltViewModel(),
    onBack: () -> Unit
) {
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        StitchBackHeader(
            title = "Memory AI Pro",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(StitchTheme.spacing.marginPage),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StitchScreenTitle(
                title = "Memory AI Pro",
                subtitle = "Unlock cloud sync, semantic search, reports, and priority support."
            )

            if (isPro) {
                StitchGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    alpha = 0.72f,
                    backgroundColor = colors.primaryFixed.copy(alpha = 0.62f)
                ) {
                    Text(
                        "You are a Pro user!",
                        style = typography.bodyMain,
                        color = colors.primary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Text("Unlock Premium Features", style = typography.h2, color = colors.onSurface)

            StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.64f) {
                Column(modifier = Modifier.padding(horizontal = StitchTheme.spacing.gutterCard)) {
                    ProFeatureRow(Icons.Filled.Cloud, "Cloud Sync", "Sync memories across devices")
                    ProFeatureRow(Icons.Filled.AutoAwesome, "AI Reports", "AI-generated insights and reports")
                    ProFeatureRow(Icons.Filled.Search, "Semantic Search", "Find memories by meaning")
                    ProFeatureRow(Icons.Filled.SupportAgent, "Priority Support", "Get help when you need it")
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = { viewModel.togglePro() },
                modifier = Modifier.fillMaxWidth(),
                shape = StitchTheme.shapes.card,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(
                    if (isPro) "Downgrade to Free" else "Upgrade to Pro",
                    style = typography.h2
                )
            }

            OutlinedButton(
                onClick = { /* TODO: restore purchases via billing */ },
                modifier = Modifier.fillMaxWidth(),
                shape = StitchTheme.shapes.card
            ) {
                Text("Restore Purchase", style = typography.bodyMain)
            }

            Spacer(modifier = Modifier.height(StitchTheme.spacing.bottomSafeZone))
        }
    }
}

@Composable
private fun ProFeatureRow(icon: ImageVector, title: String, description: String) {
    val colors = StitchTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.primaryContainer, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(title, style = StitchTheme.typography.bodyMain, color = colors.onSurface)
            Text(description, style = StitchTheme.typography.metadata, color = colors.onSurfaceVariant)
        }
    }
}
