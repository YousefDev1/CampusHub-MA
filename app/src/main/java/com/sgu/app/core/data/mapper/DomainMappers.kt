package com.sgu.app.core.data.mapper

import com.sgu.app.core.model.AcademicProgram
import com.sgu.app.core.model.AcademicTerm
import com.sgu.app.core.network.ProgramDto
import com.sgu.app.core.network.TermDto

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
