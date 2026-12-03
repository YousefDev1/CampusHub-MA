package com.sgu.app.data.mapper

import com.sgu.app.model.AcademicProgram
import com.sgu.app.model.AcademicTerm
import com.sgu.app.model.FinanceAssessment
import com.sgu.app.network.FinanceAssessmentDto
import com.sgu.app.network.ProgramDto
import com.sgu.app.network.TermDto

fun FinanceAssessmentDto.toDomain(): FinanceAssessment = FinanceAssessment(
    id = effectiveId,
    studentId = student_id,
    termId = term_id,
    title = title.orEmpty(),
    totalAmount = effectiveTotalAmount,
    paidAmount = effectivePaidAmount,
    currency = currency ?: "EGP",
    status = status.orEmpty(),
    dueAt = due_at,
    createdAt = created_at,
)

fun ProgramDto.toDomain(): AcademicProgram = AcademicProgram(
    id = id,
    institutionId = institution_id,
    departmentId = department_id,
    name = name,
    code = code,
    degreeType = degree_type,
    totalCredits = total_credits,
    isActive = is_active,
)

fun TermDto.toDomain(): AcademicTerm = AcademicTerm(
    id = id,
    institutionId = institution_id,
    name = name,
    code = code,
    startsOn = starts_on,
    endsOn = ends_on,
    isCurrent = is_current,
)
