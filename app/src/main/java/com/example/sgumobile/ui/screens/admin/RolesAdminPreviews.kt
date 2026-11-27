package com.example.sgumobile.ui.screens.admin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.example.sgumobile.data.SampleData
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.screens.instructor.GradeManagementScreen
import com.example.sgumobile.ui.screens.staff.DeptHeadDashboardScreen
import com.example.sgumobile.ui.screens.staff.SupportAgentDashboardScreen
import com.example.sgumobile.ui.theme.CampusTheme

@Preview(
    name = "Instructor Grade Management – Light EN LTR",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewInstructorGradeManagementLightLtr() {
    val appState = remember {
        CampusAppState().apply { loginAsRole(UserRole.TEACHING_ASSISTANT) }
    }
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
    val appState = remember {
        CampusAppState().apply {
            loginAsRole(UserRole.ADMIN)
            setDarkTheme(true)
            setArabic(true)
        }
    }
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
    val appState = remember {
        CampusAppState().apply { loginAsRole(UserRole.STAFF_DEPT_HEAD) }
    }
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
    val appState = remember {
        CampusAppState().apply {
            loginAsRole(UserRole.STAFF_SUPPORT)
            setDarkTheme(true)
            setArabic(true)
        }
    }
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
