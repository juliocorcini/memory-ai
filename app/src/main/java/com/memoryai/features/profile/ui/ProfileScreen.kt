package com.memoryai.features.profile.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.memoryai.R
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val userName: String = "Memory AI",
    val userEmail: String = "",
    val userPhotoUri: String = "",
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val userPreferences: UserPreferences,
    private val dispatchers: AppDispatchers,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userPreferences.settings.collect { settings ->
                _uiState.update {
                    it.copy(
                        userName = settings.userName,
                        userEmail = settings.userEmail,
                        userPhotoUri = settings.userPhotoUri,
                    )
                }
            }
        }
    }

    fun saveProfile(name: String, email: String) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateUserName(name)
            userPreferences.updateUserEmail(email)
        }
    }

    fun updatePhoto(uri: String) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateUserPhotoUri(uri)
        }
    }
}

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val context = LocalContext.current
    var name by remember { mutableStateOf(uiState.userName) }
    var email by remember { mutableStateOf(uiState.userEmail) }

    LaunchedEffect(uiState.userName, uiState.userEmail) {
        name = uiState.userName
        email = uiState.userEmail
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            viewModel.updatePhoto(uri.toString())
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        StitchBackHeader(
            title = stringResource(R.string.profile_title),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(StitchTheme.spacing.marginPage),
            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackLg)
        ) {
            StitchScreenTitle(
                title = stringResource(R.string.profile_title),
                subtitle = stringResource(R.string.profile_subtitle)
            )

            StitchGlassBox(
                modifier = Modifier.fillMaxWidth(),
                alpha = 0.50f,
                radius = StitchTheme.shapes.card,
                backgroundColor = colors.surfaceContainer.copy(alpha = 0.50f),
                shadowElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier.padding(StitchTheme.spacing.gutterCard),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .border(1.dp, Color.White.copy(alpha = 0.58f), CircleShape)
                            .clickable { photoPicker.launch(arrayOf("image/*")) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.userPhotoUri.isNotBlank()) {
                            AsyncImage(
                                model = uiState.userPhotoUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = colors.primaryContainer,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(StitchTheme.shapes.pill)
                            .background(colors.primaryFixed.copy(alpha = 0.48f))
                            .clickable { photoPicker.launch(arrayOf("image/*")) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.profile_change_photo),
                            style = typography.metadata,
                            color = colors.primary
                        )
                    }
                }
            }

            StitchGlassBox(
                modifier = Modifier.fillMaxWidth(),
                alpha = 0.50f,
                radius = StitchTheme.shapes.card,
                backgroundColor = colors.surfaceContainer.copy(alpha = 0.50f),
                shadowElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier.padding(StitchTheme.spacing.gutterCard),
                    verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
                ) {
                    ProfileTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(R.string.profile_name_label),
                        leadingIcon = Icons.Filled.Person
                    )
                    ProfileTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = stringResource(R.string.profile_email_label),
                        leadingIcon = Icons.Filled.AlternateEmail
                    )
                }
            }

            Button(
                onClick = {
                    viewModel.saveProfile(name, email)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = StitchTheme.shapes.card,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.profile_save),
                    style = typography.h2
                )
            }

            Spacer(modifier = Modifier.height(StitchTheme.spacing.bottomSafeZone))
        }
    }
}

@Composable
private fun ProfileTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    val colors = StitchTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = colors.primaryContainer
            )
        },
        shape = StitchTheme.shapes.card,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primaryContainer,
            unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.65f),
            focusedContainerColor = colors.surfaceContainerLow.copy(alpha = 0.62f),
            unfocusedContainerColor = colors.surfaceContainerLow.copy(alpha = 0.42f),
            focusedTextColor = colors.onSurface,
            unfocusedTextColor = colors.onSurface,
            focusedLabelColor = colors.primaryContainer,
            unfocusedLabelColor = colors.onSurfaceVariant,
        )
    )
}
