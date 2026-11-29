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
| `POST` | `/courses/{course}/materials` | — | Upload/attach material to a course |
| `GET` | `/courses/{course}/materials/{material}/download` | — | Download a course material |
| `DELETE` | `/courses/{course}/materials/{material}` | — | Delete a course material |
| `GET` | `/offerings` | — | List course offerings |
| `GET` | `/offerings/{offering}` | — | Show offering details |
| `POST` | `/offerings` | Admin / Dept Head / Registrar | Create a course offering |
| `GET` | `/offerings/{offering}/roster` | — | Get enrolled student roster for an offering |
| `GET` | `/offerings/{course}/materials` | — | List materials via offering route |
| `POST` | `/offerings/{course}/materials` | — | Store material via offering route |
| `GET` | `/course-sections` | — | List course sections |

## Enrollments, Timetable & Exams

| Method | Path | Middleware / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/enrollments` | `jwt.auth` | List enrollments |
| `POST` | `/enrollments` | `jwt.auth`, `idempotency` | Enroll in an offering (`Idempotency-Key` supported) |
| `DELETE` | `/enrollments/{id}` | `jwt.auth` | Drop/delete an enrollment |
| `GET` | `/class-sessions` | `jwt.auth` | List timetable class sessions |
| `POST` | `/class-sessions` | `jwt.auth`, `role:...,instructor` | Create a class session |
| `GET` | `/exam-sessions` | `jwt.auth` | List exam sessions |
| `POST` | `/exam-sessions` | `jwt.auth`, `role:...,instructor` | Create an exam session |

## Gradebook

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/grades` | List grades (filtered by student/offering/term) |
| `POST` | `/grades` | Record a grade |
| `POST` | `/grades/batch` | Batch-record grades |
| `PUT` | `/grades/{grade}` | Update a grade |
| `POST` | `/grades/{grade}/publish` | Publish a grade to students |
| `POST` | `/grades/{grade}/amendments` | Request a grade amendment |

## Assignments

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/assignments` | List assignments |
| `POST` | `/assignments` | Create an assignment |
| `GET` | `/assignments/{assignment}` | Show assignment details |
| `GET` | `/assignments/{assignment}/submissions` | List submissions for an assignment |
| `POST` | `/assignments/{assignment}/submit` | Submit work for an assignment |
| `POST` | `/assignments/{assignment}/submissions/{submission}/grade` | Grade a student submission |

## Attendance

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/attendance` | List attendance records |
| `POST` | `/attendance` | Record individual attendance |
| `POST` | `/attendance/sessions` | Save a full class attendance session |
| `GET` | `/attendance/excuses` | List attendance excuse requests |
| `POST` | `/attendance/excuses` | Submit an attendance excuse |
| `POST` | `/attendance/excuses/{excuse}/approve` | Approve an attendance excuse |
| `POST` | `/attendance/excuses/{excuse}/reject` | Reject an attendance excuse |
