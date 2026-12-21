# Campus Hub — User Manual

## Demo Accounts (Production: `https://ma.ro2ya-tech.com/api/v1`)
All demo accounts use password: `Password123!`

| Role | Email | University Code | Scope |
| --- | --- | --- | --- |
| **Admin** | `admin@sgu.edu.eg` | `100001` | Full system management |
| **Instructor 1** | `instructor@sgu.edu.eg` | `200001` | `CS101`, `CS201`, `SE310` |
| **Instructor 2** | `instructor2@sgu.edu.eg` | `200002` | `AI101`, `BIS210` |
| **Student 1** | `student@sgu.edu.eg` | `260001` | Enrolled student |
| **Student 2** | `student2@sgu.edu.eg` | `260002` | Enrolled student |
| **Student 3** | `student3@sgu.edu.eg` | `260003` | Enrolled student |

---

## 1. Student Workflow
- **Home**: View today's schedule, quick shortcuts (Timetable, Courses, Grades, Announcements, Events), and unread notifications badge.
- **Academics Tab**:
  - **My Courses**: Browse/search enrolled courses, open any course to view/search/download lecture files or open external links.
  - **Timetable**: Weekly class schedule cached offline in Room database (works without internet).
  - **Grades**: View cumulative GPA, **Coursework / Year Work (`/40`)**, **Final Exam (`/60`)**, and **Total (`/100`)** per course.
- **Announcements & Events**: Filter announcements by course/faculty, search, read notices (auto-marked as read), and RSVP (`Going` / `Not Going`) on campus events.
- **Profile**: Edit name, phone, bio, avatar, switch Arabic/English language, and toggle Dark/Light theme.

## 2. Instructor Workflow
- **Bottom Navigation**: `Home` • `Courses` • `Grades` • `Notices` • `Profile`.
- **Courses**: Displays **only** the courses assigned to the logged-in instructor. Tap any course to upload PDF/document files or add external links as course materials.
- **Grades (Gradebook)**: Select an assigned course chip → view enrolled students → tap any student → enter **Coursework (`0–40`)** and **Final Exam (`0–60`)** → preview auto-calculated Total, Letter Grade & GPA → tap **Save & Publish** or **Save as Draft** (drafts can be published later with 1 tap).
- **Notices & Events**: Create, edit, and delete announcements or campus events.

## 3. Admin Workflow
- **Bottom Navigation**: `Home` • `Users` • `Courses` • `Enrollments` • `Profile`.
- **Home**: Live KPI statistics (Users, Courses, Enrollments, Announcements) — tapping any KPI opens its dedicated screen directly.
- **Users**: Search and filter by role (All / Students / Instructors / Admins), create/edit/suspend/delete users.
- **Courses**: Search, create, edit, and delete courses with department & credit validation.
- **Enrollments**: Filter by course chip to see enrolled count vs. capacity, search enrollments, and tap **Enroll Student** to search students inside the sheet and enroll with 1 tap (already-enrolled students are marked clearly).
