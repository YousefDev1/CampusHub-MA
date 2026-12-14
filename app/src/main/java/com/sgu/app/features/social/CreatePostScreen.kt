package com.sgu.app.features.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.state.SguAppState

@Composable
fun CreatePostScreen(
    appState: SguAppState,
    onBack: () -> Unit,
    onPostCreated: () -> Unit,
    modifier: Modifier = Modifier,
    communityViewModel: CommunityViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val currentUser = uiState.currentUser
    val surfaceColors = SguSurfaceTheme.colors

    var contentText by rememberSaveable { mutableStateOf("") }
    var hasTouchedContent by rememberSaveable { mutableStateOf(false) }

    val maxChars = 500
    val trimmedLength = contentText.trim().length
    val isContentValid = trimmedLength >= 10 && contentText.length <= maxChars
    val contentError = when {
        !hasTouchedContent -> null
        trimmedLength < 10 -> bi(
            "Write at least 10 characters so peers have enough context.",
            "اكتب ١٠ أحرف على الأقل ليحصل زملاؤك على سياق واضح."
        )
        contentText.length > maxChars -> bi(
            "Keep your post within $maxChars characters.",
            "يرجى ألا يتجاوز المنشور $maxChars حرفاً."
        )
        else -> null
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Create post", "إنشاء منشور"),
                subtitle = bi(
                    "Share insights with SGU scholars",
                    "شارك أفكارك مع مجتمع جامعة SGU"
                ),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                SguSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                    shape = SguSurfaceShapes.card,
                    elevation = SguSurfaceElevation.floating
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                    ) {
                        SguActionButton(
                            text = bi("Cancel", "إلغاء"),
                            onClick = onBack,
                            prominent = false,
                            modifier = Modifier.weight(1f)
                        )
                        SguActionButton(
                            text = bi("Publish post", "نشر المنشور"),
                            prominent = true,
                            enabled = isContentValid && !uiState.isLoading,
                            onClick = {
                                hasTouchedContent = true
                                if (isContentValid) {
                                    communityViewModel.createSocialPost(content = contentText.trim()) { ok ->
                                        if (ok) onPostCreated()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(SguSpacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            SguCard(
                modifier = Modifier.fillMaxWidth(),
                tone = SguSurfaceTone.Regular
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SguAvatar(
                        initials = currentUser.avatarInitials,
                        size = 44.dp,
                        isOnline = false,
                        avatarRes = currentUser.avatarRes,
                        avatarPath = currentUser.avatarLocalPath,
                        avatarUrl = currentUser.avatarUrl
                    )
                    Column {
                        Text(
                            text = currentUser.displayName(isArabic),
                            style = MaterialTheme.typography.titleMedium,
                            color = surfaceColors.textPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SguTagChip(text = currentUser.role.displayName(isArabic))
                            Text(
                                text = currentUser.displayDepartment(isArabic),
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceColors.textSecondary
                            )
                        }
                    }
                }
            }

            SguCard(
                modifier = Modifier.fillMaxWidth(),
                tone = SguSurfaceTone.Regular
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
                    SguTextField(
                        value = contentText,
                        onValueChange = {
                            if (it.length <= maxChars + 20) {
                                contentText = it
                                hasTouchedContent = true
                            }
                        },
                        label = bi("Post content", "محتوى المنشور"),
                        placeholder = bi(
                            "Share a study resource, project milestone, or academic question...",
                            "شارك ملخصاً دراسياً أو إنجازاً في مشروعك أو سؤالاً أكاديمياً..."
                        ),
                        singleLine = false,
                        maxLines = 8,
                        errorText = contentError,
                        supportingText = bi(
                            "$trimmedLength / $maxChars characters",
                            "$trimmedLength / $maxChars حرف"
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(SguSpacing.lg))
        }
    }
}
