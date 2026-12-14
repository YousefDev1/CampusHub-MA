package com.sgu.app.features.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorBanner
import com.sgu.app.core.designsystem.components.feedback.SguDetailSkeleton
import com.sgu.app.core.designsystem.components.feedback.SuccessBanner
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.state.SguAppState

@Composable
fun EventFeedbackScreen(
    eventId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    eventsViewModel: EventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val eventsUiState by eventsViewModel.uiState.collectAsState()
    val event = remember(uiState.data.events, eventId) {
        uiState.data.events.firstOrNull { it.id == eventId }
    }
    val existingReviews = remember(uiState.data.eventFeedbacks, eventId) {
        uiState.data.eventFeedbacks.filter { it.eventId == eventId }
    }

    var rating by rememberSaveable(eventId) { mutableIntStateOf(5) }
    var comment by rememberSaveable(eventId) { mutableStateOf("") }
    var attemptedSubmit by rememberSaveable(eventId) { mutableStateOf(false) }
    var submittedNow by rememberSaveable(eventId) { mutableStateOf(false) }

    val commentError = if (attemptedSubmit && comment.trim().length < 5) {
        bi(
            "Share a brief note (at least 5 characters) about your experience.",
            "شاركنا ملاحظة موجزة (٥ أحرف على الأقل) حول تجربتك."
        )
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Event feedback", "تقييم الفعالية"),
                subtitle = event?.let { bi(it.titleEn, it.titleAr) },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (event == null && uiState.isInitialOrRouteLoading) {
            SguDetailSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (event == null) {
            EmptyStateView(
                icon = Icons.Filled.Event,
                title = bi("Event not found", "الفعالية غير موجودة"),
                description = bi("Unable to load feedback for this event.", "تعذر تحميل التقييم لهذه الفعالية."),
                actionLabel = bi("Back", "رجوع"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val ratingDescriptor = when (rating) {
                1 -> bi("1 of 5 · Needs improvement", "١ من ٥ · يحتاج لتحسين")
                2 -> bi("2 of 5 · Fair", "٢ من ٥ · مقبول")
                3 -> bi("3 of 5 · Good", "٣ من ٥ · جيد")
                4 -> bi("4 of 5 · Very good", "٤ من ٥ · جيد جداً")
                else -> bi("5 of 5 · Excellent", "٥ من ٥ · ممتاز")
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                val feedbackBanner = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
                if (uiState.isBannerError && !feedbackBanner.isNullOrBlank()) {
                    ErrorBanner(message = feedbackBanner)
                } else if (submittedNow) {
                    SuccessBanner(
                        message = bi(
                            "Thank you! Your review has been submitted.",
                            "شكراً لك! تم إرسال تقييمك للخادم."
                        )
                    )
                }

                SguSectionContainer(
                    title = bi("Rate your experience", "قيّم تجربتك في الفعالية"),
                    subtitle = bi(
                        "Your feedback helps organizers improve future campus programs",
                        "يساعد تقييمك المنظمين على تطوير الفعاليات الجامعية القادمة"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (star in 1..5) {
                                val selected = star <= rating
                                IconButton(
                                    onClick = { rating = star },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (selected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = bi(
                                            "Rate $star out of 5 stars",
                                            "تقييم $star من ٥ نجوم"
                                        ),
                                        tint = if (selected) SguTheme.extendedColors.warning else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = ratingDescriptor,
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        SguTextField(
                            value = comment,
                            onValueChange = { comment = it },
                            label = bi("Comments & suggestions", "ملاحظاتك ومقترحاتك"),
                            placeholder = bi(
                                "What worked well, and what could be better next time?",
                                "ما الذي أعجبك، وما الذي يمكن تحسينه في المرة القادمة؟"
                            ),
                            singleLine = false,
                            maxLines = 5,
                            errorText = commentError
                        )

                        SguPrimaryButton(
                            text = bi("Submit feedback", "إرسال التقييم"),
                            loading = eventsUiState.isMutating,
                            enabled = !eventsUiState.isMutating,
                            onClick = {
                                attemptedSubmit = true
                                if (comment.trim().length >= 5) {
                                    submittedNow = false
                                    eventsViewModel.submitEventFeedback(
                                        eventId = event.id,
                                        rating = rating,
                                        commentEn = comment.trim(),
                                        commentAr = comment.trim()
                                    ) { ok ->
                                        if (ok) {
                                            comment = ""
                                            attemptedSubmit = false
                                            submittedNow = true
                                        }
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                SguSectionContainer(
                    title = bi("Attendee reviews (${existingReviews.size})", "تقييمات الحضور (${existingReviews.size})")
                ) {
                    if (existingReviews.isEmpty()) {
                        Text(
                            text = bi(
                                "Be the first attendee to review this event.",
                                "كن أول من يشارك تقييمه لهذه الفعالية."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            existingReviews.forEach { review ->
                                SguSurfaceCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    variant = SguCardVariant.Tonal
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bi(review.authorNameEn, review.authorNameAr),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                tint = SguTheme.extendedColors.warning,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${review.rating}/5",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = bi(review.commentEn, review.commentAr),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = review.timestamp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }
}
