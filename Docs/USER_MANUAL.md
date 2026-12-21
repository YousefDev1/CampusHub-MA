# Campus Hub — User Manual

## Demo Accounts (Production: `https://ma.ro2ya-tech.com/api/v1`)
All demo accounts use password: `Password123!`  
Seeded university data: **5 Faculties**, **8 Departments**, **52 Users** (2 Admins, 25 Instructors, 25 Students), **12 Courses**, **60 Enrollments**, **6 Announcements**, **5 Events**.

| Role | Email | University Code | Scope |
| --- | --- | --- | --- |
| **Admin** | `admin@sgu.edu.eg` | `100001` | Full system management |
| **Instructor** | `instructor@sgu.edu.eg` | `200001` | Faculty of Computers & AI (`CS101`, `CS201`) |
| **Student** | `student@sgu.edu.eg` | `260001` | Enrolled student |

---

## 1. Student Guide
- **Home**: Today's classes, quick shortcuts (Timetable, Courses, Grades, Announcements, Events), and unread notifications badge.
- **My Courses**: Search courses and filter by department; tap any course to open **Materials** (search + filter by All/Files/Links). Tap a material to **Open in App** (built-in PDF/Image/Text/WebView viewer), **Open Externally**, or **Download to Device**.
- **Timetable**: Weekly schedule with day filter chips (`All` + days of week). Automatically cached in **Room** so it works offline with an offline indicator badge.
- **Grades**: View cumulative GPA, completed credits, and per-course **Coursework (`/40`)**, **Final (`/60`)**, and **Total (`/100`)**.
- **Announcements & Events**: Filter announcements by course/scope, read notices (auto-marked read), and RSVP (`Going` / `Not Going`) on campus events in 1 tap.
- **Profile**: Edit profile fields directly, switch Arabic/English language, and toggle Dark/Light theme.

## 2. Instructor Guide
- **Bottom Navigation**: `Home` • `Courses` • `Grades` • `Notices` • `Profile`.
- **Courses & Materials**: Shows only assigned courses. Tap any course → tap `+` to upload a file or add an external link.
- **Grades (Coursework Entry)**: Select an assigned course → tap any student → enter **Coursework (`0–40`)** only (Final exam is read-only/admin-managed) → **Save & Publish**, **Save as Draft**, or **Unpublish** to hide a published grade from the student.
- **Announcements**: Tap `+` to publish announcements strictly within your own **Courses**, **Department**, or **Faculty**.

## 3. Admin Guide
- **Bottom Navigation**: `Home` • `Users` • `Courses` • `Enrollments` • `Profile`.
- **Home**: Live KPI statistics (Users, Courses, Enrollments, Announcements).
- **Users**: Search, filter by role, paginate (10/page), create/edit users, and **Suspend/Activate** accounts via `+` FAB and row actions.
- **Courses**: 2-column course cards with search, pagination (6/page), `+` FAB to add, edit, and archive courses.
- **Enrollments**: Select a course card to view enrolled students (10/page), tap `+` to enroll students, or remove ungraded enrollments.
