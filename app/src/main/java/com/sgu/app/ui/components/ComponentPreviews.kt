package com.sgu.app.ui.components

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.cards.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.feedback.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sgu.app.model.GradeStatus
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.bi

@Composable
private fun DesignSystemShowcase(isArabic: Boolean) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AcademicPulseCard(
                badgeText = bi("Live · Next class", "مباشر · المحاضرة القادمة", isArabic),
                title = bi("CS 301 — Algorithms", "CS 301 — الخوارزميات", isArabic),
                subtitle = bi("Hall B-204 · Dr. Sara Hassan", "قاعة B-204 · د. سارة حسن", isArabic),
                timeWindow = bi("In 15 min", "بعد 15 دقيقة", isArabic),
                actionLabel = bi("Open course", "فتح المقرر", isArabic),
                onAction = {}
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradeStatusBadge(status = GradeStatus.DRAFT, isArabic = isArabic)
                GradeStatusBadge(status = GradeStatus.PUBLISHED, isArabic = isArabic)
            }
            CampusPrimaryButton(
                text = bi("Submit request", "إرسال الطلب", isArabic),
                onClick = {},
                modifier = Modifier.fillMaxWidth()
            )
            ChatBubble(
                message = bi("Lecture slides are uploaded.", "تم رفع شرائح المحاضرة.", isArabic),
                timestamp = "10:15 AM",
                isFromMe = false,
                senderName = bi("Dr. Sara", "د. سارة", isArabic)
            )
        }
    }
}

@Preview(name = "Light EN-LTR", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun PreviewLightLtr() {
    CampusTheme(darkTheme = false, layoutDirection = LayoutDirection.Ltr) {
        DesignSystemShowcase(isArabic = false)
    }
}

@Preview(name = "Dark EN-LTR", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun PreviewDarkLtr() {
    CampusTheme(darkTheme = true, layoutDirection = LayoutDirection.Ltr) {
        DesignSystemShowcase(isArabic = false)
    }
}

@Preview(name = "Light AR-RTL", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun PreviewLightRtl() {
    CampusTheme(darkTheme = false, isArabic = true, layoutDirection = LayoutDirection.Rtl) {
        DesignSystemShowcase(isArabic = true)
    }
}

@Preview(name = "Dark AR-RTL", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun PreviewDarkRtl() {
    CampusTheme(darkTheme = true, isArabic = true, layoutDirection = LayoutDirection.Rtl) {
        DesignSystemShowcase(isArabic = true)
    }
}
