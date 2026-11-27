package com.example.sgumobile.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.Course
import com.example.sgumobile.model.DepartmentItem
import com.example.sgumobile.model.EnrollmentRecord
import com.example.sgumobile.model.FacultyItem
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.SearchNoResultsView
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

/**
 * Module N / P – Faculty Management Screen (browse, search, create, delete faculties).
 */
@Composable
fun FacultyManagementScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCreateSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<FacultyItem?>(null) }

    val faculties = uiState.data.faculties
    val filtered = remember(faculties, searchQuery) {
        faculties.filter { fac ->
            searchQuery.isBlank() ||
                fac.code.contains(searchQuery, ignoreCase = true) ||
                fac.nameEn.contains(searchQuery, ignoreCase = true) ||
                fac.nameAr.contains(searchQuery, ignoreCase = true) ||
                fac.deanEn.contains(searchQuery, ignoreCase = true)
        }
    }

    AdminRoleGuard(
        title = bi("Faculty management", "إدارة الكليات"),
        subtitle = bi("${faculties.size} university faculties", "${faculties.size} كليات جامعية"),
        appState = appState,
        uiState = uiState,
        showBack = uiState.backStack.size > 1,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = bi("Add faculty", "إضافة كلية")
                )
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = 84.dp + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                item {
                    CampusSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search faculties or deans...", "ابحث باسم الكلية أو العميد...")
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        if (faculties.isEmpty()) {
                            EmptyStateView(
                                title = bi("No faculties configured", "لا توجد كليات مضافة"),
                                description = bi("Add the first faculty to organize academic departments.", "أضف أول كلية لتنظيم الأقسام الأكاديمية."),
                                icon = Icons.Filled.AccountBalance,
                                actionLabel = bi("Add faculty", "إضافة كلية"),
                                onAction = { showCreateSheet = true }
                            )
                        } else {
                            SearchNoResultsView(
                                query = searchQuery,
                                onClearSearch = { searchQuery = "" }
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { faculty ->
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CampusTagChip(text = faculty.code)
                                IconButton(
                                    onClick = { deleteTarget = faculty },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = bi("Delete ${faculty.nameEn}", "حذف ${faculty.nameAr}"),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Text(
                                text = bi(faculty.nameEn, faculty.nameAr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bi("Dean: ${faculty.deanEn}", "العميد: ${faculty.deanAr}"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                GovernanceStatPair(bi("Departments", "الأقسام"), faculty.departmentsCount.toString())
                                GovernanceStatPair(bi("Students", "الطلاب"), "%,d".format(faculty.studentsCount))
                                GovernanceStatPair(bi("Courses", "المقررات"), faculty.activeCoursesCount.toString())
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            CampusOutlinedButton(
                                text = bi("Manage departments", "إدارة الأقسام"),
                                onClick = { appState.navigateTo(CampusRoute.DepartmentManagement) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateSheet) {
        CreateFacultyModalSheet(
            isArabic = uiState.isArabic,
            onDismiss = { showCreateSheet = false },
            onCreate = { code, nameEn, nameAr, deanEn, deanAr ->
                appState.adminCreateFaculty(code, nameEn, nameAr, deanEn, deanAr)
                showCreateSheet = false
            }
        )
    }

    deleteTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Delete faculty?", "حذف الكلية؟"),
            message = bi(
                "Deleting ${target.nameEn} (${target.code}) also removes its linked departments. This action cannot be undone.",
                "حذف ${target.nameAr} (${target.code}) يؤدي أيضاً إلى حذف الأقسام المرتبطة بها ولا يمكن التراجع عنه."
            ),
            confirmLabel = bi("Delete faculty", "حذف الكلية"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.adminDeleteFaculty(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

/**
 * Module N / P – Department Management Screen (browse, search, filter by faculty, create, delete).
 */
@Composable
fun DepartmentManagementScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var facultyFilterIndex by remember { mutableIntStateOf(0) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<DepartmentItem?>(null) }

    val facultyOptions = remember(uiState.data.faculties, uiState.isArabic) {
        listOf(bi("All faculties", "جميع الكليات", uiState.isArabic)) +
            uiState.data.faculties.map { it.code }
    }
    val selectedFacultyId = if (facultyFilterIndex == 0) {
        null
    } else {
        uiState.data.faculties.getOrNull(facultyFilterIndex - 1)?.id
    }

    val departments = uiState.data.departments
    val filtered = remember(departments, searchQuery, selectedFacultyId) {
        departments.filter { dept ->
            val matchesQuery = searchQuery.isBlank() ||
                dept.code.contains(searchQuery, ignoreCase = true) ||
                dept.nameEn.contains(searchQuery, ignoreCase = true) ||
                dept.nameAr.contains(searchQuery, ignoreCase = true) ||
                dept.headNameEn.contains(searchQuery, ignoreCase = true)
            val matchesFaculty = selectedFacultyId == null || dept.facultyId == selectedFacultyId
            matchesQuery && matchesFaculty
        }
    }

    AdminRoleGuard(
        title = bi("Department management", "إدارة الأقسام الأكاديمية"),
        subtitle = bi("${departments.size} active departments", "${departments.size} أقسام نشطة"),
        appState = appState,
        uiState = uiState,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = bi("Add department", "إضافة قسم")
                )
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = 84.dp + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                item {
                    CampusSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search departments or heads...", "ابحث باسم القسم أو رئيس القسم...")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CampusFilterChipRow(
                        options = facultyOptions,
                        selectedIndex = facultyFilterIndex.coerceIn(0, facultyOptions.lastIndex),
                        onSelected = { facultyFilterIndex = it }
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        if (departments.isEmpty()) {
                            EmptyStateView(
                                title = bi("No departments available", "لا توجد أقسام متاحة"),
                                description = bi("Create a department under an active faculty.", "أضف قسماً جديداً تحت إحدى الكليات."),
                                icon = Icons.Filled.Apartment,
                                actionLabel = bi("Add department", "إضافة قسم"),
                                onAction = { showCreateSheet = true }
                            )
                        } else {
                            SearchNoResultsView(
                                query = searchQuery.ifBlank { facultyOptions[facultyFilterIndex] },
                                onClearSearch = {
                                    searchQuery = ""
                                    facultyFilterIndex = 0
                                }
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { dept ->
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CampusTagChip(text = dept.code)
                                IconButton(
                                    onClick = { deleteTarget = dept },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = bi("Delete ${dept.nameEn}", "حذف ${dept.nameAr}"),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Text(
                                text = bi(dept.nameEn, dept.nameAr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bi(dept.facultyNameEn, dept.facultyNameAr),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = bi("Head: ${dept.headNameEn}", "رئيس القسم: ${dept.headNameAr}"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                GovernanceStatPair(bi("Students", "الطلاب"), "%,d".format(dept.studentsCount))
                                GovernanceStatPair(bi("Courses", "المقررات"), dept.coursesCount.toString())
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateSheet) {
        CreateDepartmentModalSheet(
            uiState = uiState,
            onDismiss = { showCreateSheet = false },
            onCreate = { facultyId, code, nameEn, nameAr, headEn, headAr ->
                appState.adminCreateDepartment(facultyId, code, nameEn, nameAr, headEn, headAr)
                showCreateSheet = false
            }
        )
    }

    deleteTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Delete department?", "حذف القسم الأكاديمي؟"),
            message = bi(
                "Remove ${target.nameEn} (${target.code}) from ${target.facultyNameEn}. This action is recorded in Audit Logs.",
                "حذف قسم ${target.nameAr} (${target.code}) من ${target.facultyNameAr}. يتم توثيق الإجراء في سجل التدقيق."
            ),
            confirmLabel = bi("Delete department", "حذف القسم"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.adminDeleteDepartment(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

/**
 * Module N / P – Course Management Admin Screen (create, delete, inspect Course Details).
 */
@Composable
fun CourseManagementAdminScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCreateSheet by remember { mutableStateOf(false) }
    var inspectCourse by remember { mutableStateOf<Course?>(null) }
    var deleteCourseTarget by remember { mutableStateOf<Course?>(null) }

    val courses = uiState.data.courses
    val filtered = remember(courses, searchQuery) {
        courses.filter { course ->
            searchQuery.isBlank() ||
                course.code.contains(searchQuery, ignoreCase = true) ||
                course.nameEn.contains(searchQuery, ignoreCase = true) ||
                course.nameAr.contains(searchQuery, ignoreCase = true) ||
                course.instructorEn.contains(searchQuery, ignoreCase = true) ||
                course.departmentEn.contains(searchQuery, ignoreCase = true)
        }
    }

    AdminRoleGuard(
        title = bi("Course catalog admin", "إدارة المقررات الدراسية"),
        subtitle = bi("${courses.size} courses in catalog", "${courses.size} مقرر في الدليل"),
        appState = appState,
        uiState = uiState,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = bi("Create course", "إنشاء مقرر")
                )
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = 84.dp + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                item {
                    CampusSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search code, title, instructor, or dept...", "ابحث بالكود أو الاسم أو المحاضر...")
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        SearchNoResultsView(
                            query = searchQuery,
                            onClearSearch = { searchQuery = "" }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { course ->
                        val ratio = (course.enrolledCount.toFloat() / course.capacity.coerceAtLeast(1)).coerceIn(0f, 1f)
                        CampusCard(
                            variant = CampusCardVariant.Outlined,
                            onClick = { inspectCourse = course }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CampusTagChip(text = course.code)
                                    Text(
                                        text = bi("${course.credits} credits", "${course.credits} ساعات"),
                                        style = CampusTextStyles.tabularLabel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { inspectCourse = course },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = bi("Inspect ${course.code}", "فحص مقرر ${course.code}"),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteCourseTarget = course },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = bi("Delete ${course.code}", "حذف مقرر ${course.code}"),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            Text(
                                text = bi(course.nameEn, course.nameAr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${bi(course.instructorEn, course.instructorAr)} · ${bi(course.departmentEn, course.departmentAr)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = bi("Capacity", "السعة الاستيعابية"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${course.enrolledCount} / ${course.capacity}",
                                    style = CampusTextStyles.tabularLabel,
                                    color = if (ratio > 0.9f) CampusTheme.extendedColors.warning else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateSheet) {
        CreateCourseModalSheet(
            uiState = uiState,
            onDismiss = { showCreateSheet = false },
            onCreate = { code, nameEn, nameAr, credits, instrEn, instrAr, depEn, depAr, cap ->
                appState.adminCreateCourse(code, nameEn, nameAr, credits, instrEn, instrAr, depEn, depAr, cap)
                showCreateSheet = false
            }
        )
    }

    inspectCourse?.let { course ->
        val courseEnrollments = uiState.data.enrollmentRecords.filter { it.courseId == course.id }
        CampusModalBottomSheet(
            onDismissRequest = { inspectCourse = null },
            title = "${course.code} · ${bi(course.nameEn, course.nameAr)}"
        ) {
            Text(
                text = bi(
                    course.descriptionEn.ifBlank { "Core academic course in ${course.departmentEn}." },
                    course.descriptionAr.ifBlank { "مقرر أكاديمي أساسي في قسم ${course.departmentAr}." }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = bi("Instructor: ${course.instructorEn} · TA: ${course.taNameEn}", "المحاضر: ${course.instructorAr} · المعيد: ${course.taNameAr}"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = bi("Room: ${course.room} · ${course.semesterEn}", "القاعة: ${course.room} · ${course.semesterAr}"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = bi("Tracked enrollment records: ${courseEnrollments.size}", "سجلات التسجيل المسجلة: ${courseEnrollments.size}"),
                style = CampusTextStyles.tabularBody,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampusOutlinedButton(
                    text = bi("Enrollments", "التسجيلات"),
                    onClick = {
                        inspectCourse = null
                        appState.navigateTo(CampusRoute.EnrollmentManagement)
                    },
                    modifier = Modifier.weight(1f)
                )
                CampusPrimaryButton(
                    text = bi("Open course", "فتح المقرر"),
                    onClick = {
                        inspectCourse = null
                        appState.navigateTo(CampusRoute.CourseDetail(course.id))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    deleteCourseTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Delete course ${target.code}?", "حذف مقرر ${target.code}؟"),
            message = bi(
                "Remove ${target.nameEn} from the Fall 2026 catalog. Existing grade history remains archived in audit logs.",
                "سيتم حذف مقرر ${target.nameAr} من دليل خريف ٢٠٢٦ مع بقاء السجلات المؤرشفة في سجل التدقيق."
            ),
            confirmLabel = bi("Delete course", "حذف المقرر"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.adminDeleteCourse(target.id)
                deleteCourseTarget = null
            },
            onDismiss = { deleteCourseTarget = null }
        )
    }
}

/**
 * Module N / P – Enrollment Management Screen (create & remove student enrollment records).
 */
@Composable
fun EnrollmentManagementScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var courseFilterIndex by remember { mutableIntStateOf(0) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<EnrollmentRecord?>(null) }

    val courseOptions = remember(uiState.data.courses, uiState.isArabic) {
        listOf(bi("All courses", "جميع المقررات", uiState.isArabic)) +
            uiState.data.courses.map { it.code }
    }
    val selectedCourseId = if (courseFilterIndex == 0) {
        null
    } else {
        uiState.data.courses.getOrNull(courseFilterIndex - 1)?.id
    }

    val records = uiState.data.enrollmentRecords
    val filtered = remember(records, searchQuery, selectedCourseId) {
        records.filter { rec ->
            val matchesQuery = searchQuery.isBlank() ||
                rec.studentNameEn.contains(searchQuery, ignoreCase = true) ||
                rec.studentNameAr.contains(searchQuery, ignoreCase = true) ||
                rec.studentId.contains(searchQuery, ignoreCase = true) ||
                rec.courseCode.contains(searchQuery, ignoreCase = true)
            val matchesCourse = selectedCourseId == null || rec.courseId == selectedCourseId
            matchesQuery && matchesCourse
        }
    }

    AdminRoleGuard(
        title = bi("Enrollment management", "إدارة تسجيل المقررات"),
        subtitle = bi("${records.size} active enrollment records", "${records.size} سجل تسجيل نشط"),
        appState = appState,
        uiState = uiState,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = bi("Enroll student", "تسجيل طالب")
                )
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = 84.dp + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                item {
                    GlassCard(
                        intensity = GlassIntensity.Hero,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            GovernanceStatPair(bi("Records", "السجلات"), records.size.toString())
                            GovernanceStatPair(
                                bi("Students", "الطلاب"),
                                records.map { it.studentId }.distinct().size.toString()
                            )
                            GovernanceStatPair(
                                bi("Credit hours", "الساعات"),
                                records.sumOf { it.credits }.toString()
                            )
                        }
                    }
                }

                item {
                    CampusSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search student name, ID, or course...", "ابحث باسم الطالب أو الرقم أو المقرر...")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CampusFilterChipRow(
                        options = courseOptions,
                        selectedIndex = courseFilterIndex.coerceIn(0, courseOptions.lastIndex),
                        onSelected = { courseFilterIndex = it }
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        if (records.isEmpty()) {
                            EmptyStateView(
                                title = bi("No enrollment records", "لا توجد سجلات تسجيل"),
                                description = bi("Enroll students into active courses.", "سجّل الطلاب في المقررات النشطة."),
                                icon = Icons.Filled.HowToReg,
                                actionLabel = bi("Enroll student", "تسجيل طالب"),
                                onAction = { showCreateSheet = true }
                            )
                        } else {
                            SearchNoResultsView(
                                query = searchQuery.ifBlank { courseOptions[courseFilterIndex] },
                                onClearSearch = {
                                    searchQuery = ""
                                    courseFilterIndex = 0
                                }
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { rec ->
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CampusTagChip(text = rec.courseCode)
                                    CampusTagChip(
                                        text = bi(rec.statusEn, rec.statusAr),
                                        containerColor = CampusTheme.extendedColors.successContainer,
                                        contentColor = CampusTheme.extendedColors.onSuccessContainer
                                    )
                                }
                                IconButton(
                                    onClick = { removeTarget = rec },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = bi("Remove enrollment", "حذف التسجيل"),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Text(
                                text = "${bi(rec.studentNameEn, rec.studentNameAr)} · ${rec.studentId}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${bi(rec.courseNameEn, rec.courseNameAr)} · ${bi("${rec.credits} cr", "${rec.credits} س")} · ${rec.enrolledAt}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateSheet) {
        CreateEnrollmentModalSheet(
            uiState = uiState,
            onDismiss = { showCreateSheet = false },
            onEnroll = { courseId, studentId ->
                appState.adminCreateEnrollment(courseId, studentId)
                showCreateSheet = false
            }
        )
    }

    removeTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Remove enrollment record?", "حذف سجل التسجيل؟"),
            message = bi(
                "Drop ${target.studentNameEn} (${target.studentId}) from ${target.courseCode}.",
                "إزالة تسجيل ${target.studentNameAr} (${target.studentId}) من مقرر ${target.courseCode}."
            ),
            confirmLabel = bi("Remove enrollment", "حذف التسجيل"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.adminRemoveEnrollment(target.id)
                removeTarget = null
            },
            onDismiss = { removeTarget = null }
        )
    }
}

@Composable
private fun GovernanceStatPair(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = CampusTextStyles.tabularMetric,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun CreateFacultyModalSheet(
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onCreate: (code: String, nameEn: String, nameAr: String, deanEn: String, deanAr: String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var deanEn by remember { mutableStateOf("") }
    var deanAr by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Add new faculty", "إضافة كلية جديدة")
    ) {
        CampusTextField(
            value = code,
            onValueChange = { code = it.take(8); error = null },
            label = bi("Faculty code", "كود الكلية"),
            placeholder = "MED"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = nameEn,
            onValueChange = { nameEn = it; error = null },
            label = bi("Faculty name (English)", "اسم الكلية (بالإنجليزية)"),
            placeholder = "Faculty of Biotechnology"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = nameAr,
            onValueChange = { nameAr = it },
            label = bi("Faculty name (Arabic)", "اسم الكلية (بالعربية)"),
            placeholder = "كلية التكنولوجيا الحيوية"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = deanEn,
            onValueChange = { deanEn = it; error = null },
            label = bi("Dean name (English)", "اسم العميد (بالإنجليزية)"),
            placeholder = "Prof. Samira El-Masry"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = deanAr,
            onValueChange = { deanAr = it },
            label = bi("Dean name (Arabic)", "اسم العميد (بالعربية)"),
            placeholder = "أ.د. سميرة المصري"
        )
        if (error != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(text = bi("Cancel", "إلغاء"), onClick = onDismiss, modifier = Modifier.weight(1f))
            CampusPrimaryButton(
                text = bi("Add faculty", "إضافة الكلية"),
                onClick = {
                    if (code.isBlank() || nameEn.isBlank() || deanEn.isBlank()) {
                        error = bi("Complete code, faculty name, and dean.", "أكمل كود الكلية واسمها واسم العميد.", isArabic)
                    } else {
                        onCreate(code.trim(), nameEn.trim(), nameAr.trim(), deanEn.trim(), deanAr.trim())
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CreateDepartmentModalSheet(
    uiState: CampusUiState,
    onDismiss: () -> Unit,
    onCreate: (facultyId: String, code: String, nameEn: String, nameAr: String, headEn: String, headAr: String) -> Unit
) {
    var selectedFaculty by remember { mutableStateOf(uiState.data.faculties.firstOrNull()) }
    var code by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var headEn by remember { mutableStateOf("") }
    var headAr by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Add academic department", "إضافة قسم أكاديمي")
    ) {
        CampusDropdownField(
            label = bi("Parent faculty", "الكلية التابعة"),
            options = uiState.data.faculties,
            selectedOption = selectedFaculty,
            onOptionSelected = { selectedFaculty = it },
            optionLabel = { bi(it.nameEn, it.nameAr, uiState.isArabic) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = code,
            onValueChange = { code = it.take(8); error = null },
            label = bi("Department code", "كود القسم"),
            placeholder = "DS"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = nameEn,
            onValueChange = { nameEn = it; error = null },
            label = bi("Department name (English)", "اسم القسم (بالإنجليزية)"),
            placeholder = "Data Science"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = nameAr,
            onValueChange = { nameAr = it },
            label = bi("Department name (Arabic)", "اسم القسم (بالعربية)"),
            placeholder = "علوم البيانات"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = headEn,
            onValueChange = { headEn = it; error = null },
            label = bi("Department head (English)", "رئيس القسم (بالإنجليزية)"),
            placeholder = "Dr. Tamer El-Kholy"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = headAr,
            onValueChange = { headAr = it },
            label = bi("Department head (Arabic)", "رئيس القسم (بالعربية)"),
            placeholder = "د. تامر الخولي"
        )
        if (error != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(text = bi("Cancel", "إلغاء"), onClick = onDismiss, modifier = Modifier.weight(1f))
            CampusPrimaryButton(
                text = bi("Add department", "إضافة القسم"),
                onClick = {
                    val fac = selectedFaculty
                    if (fac == null || code.isBlank() || nameEn.isBlank() || headEn.isBlank()) {
                        error = bi("Complete faculty, code, name, and department head.", "أكمل الكلية والكود واسم القسم ورئيس القسم.", uiState.isArabic)
                    } else {
                        onCreate(fac.id, code.trim(), nameEn.trim(), nameAr.trim(), headEn.trim(), headAr.trim())
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CreateCourseModalSheet(
    uiState: CampusUiState,
    onDismiss: () -> Unit,
    onCreate: (
        code: String,
        nameEn: String,
        nameAr: String,
        credits: Int,
        instructorEn: String,
        instructorAr: String,
        departmentEn: String,
        departmentAr: String,
        capacity: Int
    ) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var credits by remember { mutableStateOf("3") }
    var capacity by remember { mutableStateOf("60") }
    var instructorEn by remember { mutableStateOf("") }
    var instructorAr by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf(uiState.data.departments.firstOrNull()) }
    var error by remember { mutableStateOf<String?>(null) }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Create university course", "إنشاء مقرر جامعي")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CampusTextField(
                value = code,
                onValueChange = { code = it.take(10); error = null },
                label = bi("Code", "الكود"),
                placeholder = "CS420",
                modifier = Modifier.weight(1f)
            )
            CampusTextField(
                value = credits,
                onValueChange = { credits = it.filter(Char::isDigit).take(1) },
                label = bi("Credits", "الساعات"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.7f)
            )
            CampusTextField(
                value = capacity,
                onValueChange = { capacity = it.filter(Char::isDigit).take(3) },
                label = bi("Capacity", "السعة"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.8f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = nameEn,
            onValueChange = { nameEn = it; error = null },
            label = bi("Course title (English)", "اسم المقرر (بالإنجليزية)"),
            placeholder = "Cloud Security & Cryptography"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = nameAr,
            onValueChange = { nameAr = it },
            label = bi("Course title (Arabic)", "اسم المقرر (بالعربية)"),
            placeholder = "أمن الحوسبة السحابية والتشفير"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = instructorEn,
            onValueChange = { instructorEn = it; error = null },
            label = bi("Instructor (English)", "المحاضر (بالإنجليزية)"),
            placeholder = "Dr. Ahmed El-Sayed"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusDropdownField(
            label = bi("Department", "القسم"),
            options = uiState.data.departments,
            selectedOption = selectedDept,
            onOptionSelected = { selectedDept = it },
            optionLabel = { bi(it.nameEn, it.nameAr, uiState.isArabic) }
        )
        if (error != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(text = bi("Cancel", "إلغاء"), onClick = onDismiss, modifier = Modifier.weight(1f))
            CampusPrimaryButton(
                text = bi("Create course", "إنشاء المقرر"),
                onClick = {
                    if (code.isBlank() || nameEn.isBlank() || instructorEn.isBlank()) {
                        error = bi("Enter course code, title, and instructor.", "أدخل كود المقرر واسمه والمحاضر.", uiState.isArabic)
                    } else {
                        onCreate(
                            code.trim(),
                            nameEn.trim(),
                            nameAr.trim().ifBlank { nameEn.trim() },
                            credits.toIntOrNull() ?: 3,
                            instructorEn.trim(),
                            instructorAr.trim().ifBlank { instructorEn.trim() },
                            selectedDept?.nameEn ?: "Computer Science & AI",
                            selectedDept?.nameAr ?: "علوم الحاسب والذكاء الاصطناعي",
                            capacity.toIntOrNull() ?: 60
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CreateEnrollmentModalSheet(
    uiState: CampusUiState,
    onDismiss: () -> Unit,
    onEnroll: (courseId: String, studentId: String) -> Unit
) {
    val students = remember(uiState.data.users) {
        uiState.data.users.filter { it.role == UserRole.STUDENT }
    }
    var selectedStudent by remember { mutableStateOf(students.firstOrNull()) }
    var selectedCourse by remember { mutableStateOf(uiState.data.courses.firstOrNull()) }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Enroll student in course", "تسجيل طالب في مقرر")
    ) {
        CampusDropdownField(
            label = bi("Student", "الطالب"),
            options = students,
            selectedOption = selectedStudent,
            onOptionSelected = { selectedStudent = it },
            optionLabel = { "${bi(it.nameEn, it.nameAr, uiState.isArabic)} (${it.universityId})" }
        )
        Spacer(modifier = Modifier.height(10.dp))
        CampusDropdownField(
            label = bi("Course", "المقرر"),
            options = uiState.data.courses,
            selectedOption = selectedCourse,
            onOptionSelected = { selectedCourse = it },
            optionLabel = { "${it.code} · ${bi(it.nameEn, it.nameAr, uiState.isArabic)}" }
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(text = bi("Cancel", "إلغاء"), onClick = onDismiss, modifier = Modifier.weight(1f))
            CampusPrimaryButton(
                text = bi("Enroll student", "تأكيد التسجيل"),
                onClick = {
                    val s = selectedStudent
                    val c = selectedCourse
                    if (s != null && c != null) {
                        onEnroll(c.id, s.id)
                    }
                },
                enabled = selectedStudent != null && selectedCourse != null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
