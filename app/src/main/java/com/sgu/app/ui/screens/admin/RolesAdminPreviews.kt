package com.sgu.app.ui.screens.admin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.sgu.app.data.SampleData
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.screens.instructor.GradeManagementScreen
import com.sgu.app.ui.screens.staff.DeptHeadDashboardScreen
import com.sgu.app.ui.screens.staff.SupportAgentDashboardScreen
import com.sgu.app.ui.theme.CampusTheme

@Preview(
    name = "Instructor Grade Management – Light EN LTR",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewInstructorGradeManagementLightLtr() {
    val appState = remember { CampusAppState() }
    val uiState = remember {
        CampusUiState(
            isAuthenticated = true,
            currentUser = SampleData.userForRole(UserRole.TEACHING_ASSISTANT),
            currentRoute = CampusRoute.GradeManagement,
            backStack = listOf(CampusRoute.InstructorHome, CampusRoute.GradeManagement),
            isDarkTheme = false,
            isArabic = false
        )
    }
    CampusTheme(darkTheme = false, isArabic = false) {
        GradeManagementScreen(appState = appState, uiState = uiState)
    }
}

@Preview(
    name = "Admin Dashboard – Dark AR RTL",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewAdminDashboardDarkRtl() {
    val appState = remember { CampusAppState() }
    val uiState = remember {
        CampusUiState(
            isAuthenticated = true,
            currentUser = SampleData.userForRole(UserRole.ADMIN),
            currentRoute = CampusRoute.AdminDashboard,
            backStack = listOf(CampusRoute.AdminDashboard),
            isDarkTheme = true,
            isArabic = true
        )
    }
    CampusTheme(darkTheme = true, isArabic = true) {
        AdminDashboardScreen(appState = appState, uiState = uiState)
    }
}

@Preview(
    name = "Department Head Desk – Light EN LTR",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewDeptHeadDashboardLightLtr() {
    val appState = remember { CampusAppState() }
    val uiState = remember {
        CampusUiState(
            isAuthenticated = true,
            currentUser = SampleData.userForRole(UserRole.STAFF_DEPT_HEAD),
            currentRoute = CampusRoute.DeptHeadDashboard,
            backStack = listOf(CampusRoute.DeptHeadDashboard),
            isDarkTheme = false,
            isArabic = false
        )
    }
    CampusTheme(darkTheme = false, isArabic = false) {
        DeptHeadDashboardScreen(appState = appState, uiState = uiState)
    }
}

@Preview(
    name = "Support Agent Desk – Dark AR RTL",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewSupportAgentDashboardDarkRtl() {
    val appState = remember { CampusAppState() }
    val uiState = remember {
        CampusUiState(
            isAuthenticated = true,
            currentUser = SampleData.userForRole(UserRole.STAFF_SUPPORT),
            currentRoute = CampusRoute.SupportAgentDashboard,
            backStack = listOf(CampusRoute.SupportAgentDashboard),
            isDarkTheme = true,
            isArabic = true
        )
    }
    CampusTheme(darkTheme = true, isArabic = true) {
        SupportAgentDashboardScreen(appState = appState, uiState = uiState)
    }
}
