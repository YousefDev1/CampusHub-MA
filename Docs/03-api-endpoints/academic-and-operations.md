# Academic & Operations Endpoints

All paths are relative to `/api/v1` and require `jwt.auth`.

## Organization Structure

Read endpoints are available to all authenticated users; write endpoints (`POST`, `DELETE`) require `role:super_admin,university_admin,campus_admin,faculty_admin,registrar`.

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/faculties` | — | List faculties |
| `GET` | `/faculties/{faculty}` | — | Show faculty details |
| `POST` | `/faculties` | Admin / Registrar | Create a faculty |
| `DELETE` | `/faculties/{faculty}` | Admin / Registrar | Delete a faculty |
| `GET` | `/departments` | — | List departments |
| `GET` | `/departments/contacts` | — | List department contacts |
| `GET` | `/departments/{department}` | — | Show department details |
| `POST` | `/departments` | Admin / Registrar | Create a department |
| `DELETE` | `/departments/{department}` | Admin / Registrar | Delete a department |
| `GET` | `/programs` | — | List academic programs |
| `GET` | `/programs/{program}` | — | Show program details |
| `POST` | `/programs` | Admin / Registrar | Create a program |
| `GET` | `/academic-years` | — | List academic years |
| `GET` | `/academic-years/{academic_year}` | — | Show academic year details |
| `POST` | `/academic-years` | Admin / Registrar | Create an academic year |
| `GET` | `/terms` | — | List academic terms |
| `GET` | `/terms/{term}` | — | Show term details |
| `POST` | `/terms` | Admin / Registrar | Create a term |
| `GET` | `/rooms` | — | List campus rooms |
| `GET` | `/rooms/{room}` | — | Show room details |
| `POST` | `/rooms` | Admin / Registrar | Create a room |

## Courses, Offerings, Sections & Materials

Course/offering creation and course deletion require `role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar`.

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/courses` | — | List courses |
| `GET` | `/courses/{course}` | — | Show course details |
| `POST` | `/courses` | Admin / Dept Head / Registrar | Create a course |
| `DELETE` | `/courses/{course}` | Admin / Dept Head / Registrar | Delete a course |
| `GET` | `/courses/{course}/materials` | — | List materials for a course |
| `POST` | `/courses/{course}/materials` | Admin / Dept Head / Registrar / Instructor / TA | Upload/attach material to a course |
| `GET` | `/courses/{course}/materials/{material}/download` | — | Download a course material |
| `DELETE` | `/courses/{course}/materials/{material}` | Admin / Dept Head / Registrar / Instructor / TA | Delete a course material |
| `GET` | `/offerings` | — | List course offerings |
| `GET` | `/offerings/{offering}` | — | Show offering details |
| `POST` | `/offerings` | Admin / Dept Head / Registrar | Create a course offering |
| `GET` | `/offerings/{offering}/roster` | — | Get enrolled student roster for an offering |
| `GET` | `/offerings/{course}/materials` | — | List materials via offering route |
| `POST` | `/offerings/{course}/materials` | Admin / Dept Head / Registrar / Instructor / TA | Store material via offering route |
| `GET` | `/course-sections` | — | List course sections |

## Enrollments, Timetable & Exams

| Method | Path | Middleware / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/enrollments` | `jwt.auth` | List enrollments |
| `POST` | `/enrollments` | `jwt.auth`, `idempotency` | Enroll in an offering (`Idempotency-Key` supported) |
| `DELETE` | `/enrollments/{id}` | `jwt.auth` | Drop/delete an enrollment (auto-promotes oldest waitlisted student if a seat opens) |
| `GET` | `/class-sessions` | `jwt.auth` | List timetable class sessions |
| `POST` | `/class-sessions` | `jwt.auth`, `role:...,instructor` | Create a class session |
| `GET` | `/exam-sessions` | `jwt.auth` | List exam sessions |
| `POST` | `/exam-sessions` | `jwt.auth`, `role:...,instructor` | Create an exam session |

## Gradebook & Transcripts

- Gradebook write/amendment endpoints require `role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,teaching_assistant`.
- `POST /grades/{grade}/publish` excludes `teaching_assistant` (`role:...,instructor`).
- Publishing or updating/batch-recording published grades automatically recalculates term/cumulative GPA, `completed_credits`, and `AcademicStanding` via `GpaCalculatorService`.

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/grades` | — | List grades (filtered by student/offering/term) |
| `GET` | `/me/transcript` | — | Get official academic transcript for the authenticated student |
| `GET` | `/students/{studentId}/transcript` | Admin / Dept Head / Registrar / Advisor / Student Affairs | Get official academic transcript for a specific student |
| `POST` | `/grades` | Admin / Dept Head / Registrar / Instructor / TA | Record a grade |
| `POST` | `/grades/batch` | Admin / Dept Head / Registrar / Instructor / TA | Batch-record grades |
| `PUT` | `/grades/{grade}` | Admin / Dept Head / Registrar / Instructor / TA | Update a grade |
| `POST` | `/grades/{grade}/publish` | Admin / Dept Head / Registrar / Instructor | Publish a grade to students |
| `POST` | `/grades/{grade}/amendments` | Admin / Dept Head / Registrar / Instructor / TA | Request a grade amendment |

## Assignments

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/assignments` | — | List assignments |
| `POST` | `/assignments` | Admin / Dept Head / Registrar / Instructor / TA | Create an assignment |
| `GET` | `/assignments/{assignment}` | — | Show assignment details |
| `GET` | `/assignments/{assignment}/submissions` | Admin / Dept Head / Registrar / Instructor / TA | List submissions for an assignment |
| `POST` | `/assignments/{assignment}/submit` | — (Student ownership enforced) | Submit work for an assignment |
| `POST` | `/assignments/{assignment}/submissions/{submission}/grade` | Admin / Dept Head / Registrar / Instructor / TA | Grade a student submission |

## Attendance

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/attendance` | — | List attendance records |
| `POST` | `/attendance` | Admin / Dept Head / Registrar / Instructor / TA | Record individual attendance |
| `POST` | `/attendance/sessions` | Admin / Dept Head / Registrar / Instructor / TA | Save a full class attendance session |
| `GET` | `/attendance/excuses` | — | List attendance excuse requests |
| `POST` | `/attendance/excuses` | — (Student ownership enforced) | Submit an attendance excuse |
| `POST` | `/attendance/excuses/{excuse}/approve` | Admin / Dept Head / Registrar / Instructor | Approve an attendance excuse |
| `POST` | `/attendance/excuses/{excuse}/reject` | Admin / Dept Head / Registrar / Instructor | Reject an attendance excuse |
