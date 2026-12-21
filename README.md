# Campus Hub (Smart University Services) — Android App

Kotlin + Jetpack Compose (Material 3) + Navigation Compose + Hilt + Room MVVM mobile application for **Project 1: Campus Hub**, supporting **Student**, **Instructor**, and **Admin** roles in Arabic and English (Light & Dark themes).

## Architecture & Tech Stack
- **UI**: Jetpack Compose (Material 3), Navigation Compose (`NavHost`), responsive Arabic/English RTL/LTR support.
- **State**: MVVM (`ViewModel` + `StateFlow`) with loading, empty, error, and offline states on every screen.
- **Offline Cache**: Room database (`timetable_slots`) so the weekly timetable works seamlessly offline.
- **Networking**: RS256 JWT authentication against `https://ma.ro2ya-tech.com/api/v1`.

## Modules Implemented
- **Member 1 (Auth & Profiles)**: Splash, Login, Register, Direct Profile & Edit Profile with form validation.
- **Member 2 (Announcements & Notifications)**: Announcements Feed (search, course filter, scope chips, pagination), Detail (auto-read), Create/Edit (instructor-scoped), Notifications Center.
- **Member 3 (Timetable & Events)**: Weekly Timetable with day filter & Room offline cache, Events List & Details with instant Going/Not Going RSVP and Admin/Instructor CRUD.
- **Member 4 (Courses & Materials)**: My Courses (search, department filter, 2-column grid), Course Page with Materials search/filter (Files/Links), Instructor Upload (File/Link), Built-in In-App Viewer (PDF/Image/Text/WebView) + External Open + Download.
- **Member 5 (Grades & Admin)**: Student Grades (GPA, Coursework/Final/Total), Instructor Coursework-Only Gradebook (`0–40`) with Publish/Unpublish, Admin Dashboard & CRUD for Users, Courses, and Enrollments.

## Build & Test

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew installDebug
```
