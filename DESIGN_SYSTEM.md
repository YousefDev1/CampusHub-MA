# SGU — Design System Specification

> Grounded in **Apple Human Interface Guidelines** (`design-principles.md`, `accessibility.md`, `color.md`, `typography.md`, `layout.md`, `dark-mode.md`, `right-to-left.md`, `buttons.md`, `alerts.md`, `sheets.md`, `loading.md`, `feedback.md`) translated to **Material Design 3** on Jetpack Compose.

---

## 1. Visual Identity & Signature Element

- **Brand Personality:** Institutional clarity, academic authority, and calm precision.
- **Signature Element — "Academic Pulse":** A live temporal strip (`AcademicPulseCard`) paired with crisp editorial institutional cards. It surfaces the user's immediate academic heartbeat (next class, active deadline, or pending approval) with a subtle live indicator dot, countdown/time-window badge, and direct action, without visual clutter.

---

## 2. Color Tokens & WCAG Contrast Ratios

### Light Theme (`LightColorScheme`)
| Token | Hex | Usage | Contrast vs Background/Container |
| --- | --- | --- | --- |
| `primary` (Deep Navy) | `#0F294A` | Primary actions, active indicators, key headers | **14.3:1** on `#FFFFFF` / **13.7:1** on `#F8FAFC` (AAA) |
| `onPrimary` | `#FFFFFF` | Text/icons on Primary | **14.3:1** on `#0F294A` (AAA) |
| `primaryContainer` | `#D6E3F5` | Tonal highlights, active chips | — |
| `onPrimaryContainer` | `#08192E` | Text on Primary Container | **12.8:1** on `#D6E3F5` (AAA) |
| `secondary` (Royal Blue) | `#1E56A0` | Secondary actions, links, course tags | **7.1:1** on `#FFFFFF` (AAA) |
| `tertiary` (Cyan / Sky) | `#0369A1` | Accent highlights, links | **5.9:1** on `#FFFFFF` (AA+) |
| `background` | `#F8FAFC` | App canvas (clean neutral off-white) | — |
| `surface` | `#FFFFFF` | Cards, sheets, dialogs | — |
| `surfaceVariant` | `#F1F5F9` | Subtle containers, skeleton placeholders | — |
| `onSurface` | `#0F172A` | Primary body & title text | **17.8:1** on `#FFFFFF` (AAA) |
| `onSurfaceVariant` | `#475569` | Secondary labels, timestamps | **7.3:1** on `#FFFFFF` (AAA) |
| `outline` | `#64748B` | Input borders, dividers | — |
| `error` | `#B91C1C` | Destructive actions, validation errors | **6.4:1** on `#FFFFFF` (AA+) |

### Dark Theme (`DarkColorScheme`)
| Token | Hex | Usage | Contrast vs Background/Container |
| --- | --- | --- | --- |
| `primary` | `#93C5FD` | Primary actions, active indicators | **10.6:1** on `#0B1120` (AAA) |
| `onPrimary` | `#071B36` | Text/icons on Primary | **9.8:1** on `#93C5FD` (AAA) |
| `secondary` | `#60A5FA` | Secondary actions, links | **7.4:1** on `#0B1120` (AAA) |
| `tertiary` | `#38BDF8` | Accent highlights, live pulse | **9.5:1** on `#0B1120` (AAA) |
| `background` | `#0B1120` | Deep slate app canvas | — |
| `surface` | `#111827` | Elevated cards, sheets, dialogs | — |
| `surfaceVariant` | `#1E293B` | Subtle containers, skeleton placeholders | — |
| `onSurface` | `#F1F5F9` | Primary text | **15.8:1** on `#111827` (AAA) |
| `onSurfaceVariant` | `#94A3B8` | Secondary labels, timestamps | **6.4:1** on `#111827` (AA+) |
| `outline` | `#64748B` | Input borders, dividers | — |
| `error` | `#F87171` | Destructive actions, validation errors | **6.8:1** on `#111827` (AA+) |

### Semantic Status Tokens (Light / Dark)
- **Success:** `#15803D` on `#DCFCE7` (Light) / `#4ADE80` on `#14532D` (Dark)
- **Warning:** `#A14807` on `#FEF3C7` (Light) / `#FBBF24` on `#662C0C` (Dark)
- **Info:** `#0369A1` on `#E0F2FE` (Light) / `#38BDF8` on `#093D5C` (Dark)
- **Neutral:** `#475569` on `#F1F5F9` (Light) / `#94A3B8` on `#1E293B` (Dark)

> **Rule (`accessibility.md` › Vision):** Never convey status by color alone. Every `StatusBadge` pairs its semantic container/content color with a distinct icon or dot indicator and clear text label (e.g., `GradeStatus`: Draft, Submitted, Approved, Published).

---

## 3. Typography Scale (Material 3)

All text uses `FontFamily.SansSerif` with dynamic scaling support (no fixed-height text containers that clip at 200% font scale, per `accessibility.md`).

| Style | Size / Line Height | Weight | Usage |
| --- | --- | --- | --- |
| `displayLarge` | 36sp / 44sp | Bold | Hero GPA / SGU welcome |
| `headlineLarge` | 24sp / 32sp | Bold | Screen titles |
| `headlineMedium` | 20sp / 28sp | SemiBold | Section headers, metric values |
| `titleLarge` | 18sp / 24sp | SemiBold | Dialog titles, top app bar |
| `titleMedium` | 16sp / 22sp | SemiBold | Card titles, list item headers |
| `titleSmall` | 14sp / 20sp | Medium | Timeline step titles, subheaders |
| `bodyLarge` | 16sp / 24sp | Normal | Primary reading content |
| `bodyMedium` | 14sp / 20sp | Normal | Descriptions, chat messages |
| `bodySmall` | 12sp / 16sp | Normal | Helper text, subtitles |
| `labelLarge` | 14sp / 20sp | SemiBold | Button labels (sentence case) |
| `labelMedium` | 12sp / 16sp | Medium | Status badges, filter chips |
| `labelSmall` | 11sp / 14sp | Medium | Timestamps, tag chips |

---

## 4. Spacing & Shape Tokens

- **Spacing (`CampusSpacing`):** `xxs = 2.dp`, `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 20.dp`, `xxl = 24.dp`, `xxxl = 32.dp`.
- **Touch Targets (`accessibility.md` / `buttons.md`):** Minimum `48.dp × 48.dp` on all interactive buttons, icon buttons, and list rows.
- **Shapes (`CampusShapes`):**
  - `extraSmall = 6.dp` (inline tags)
  - `small = 8.dp` (chips, skeleton boxes)
  - `medium = 12.dp` (buttons, text fields)
  - `large = 16.dp` (cards, dialogs)
  - `extraLarge = 24.dp` (search bars, pills, modal bottom sheets)

---

## 5. Role Navigation Map

| Role | Primary Bottom/Rail Destinations |
| --- | --- |
| **Student** | **Home**, **Academics**, **Community**, **Notifications**, **Profile** (additional services like Library, Events, Services, Support, Chat accessible via the dedicated Services screen / navigation drawer) |
| **Teaching Assistant** | Home (Pulse), Courses & Grading, Timetable, Messages, Profile |
| **Admin** | Overview, Requests & Approvals, Users & Roles, Audit Log, Profile |
| **Staff (Student / Academic Affairs / Dept Head / Support)** | Queue/Inbox, Requests/Tickets, Directory/Courses, Announcements, Profile |

---

## 6. RTL & Localization Rules (`right-to-left.md`)

1. **Directional Padding & Alignment:** Always use `padding(start = ..., end = ...)` and `Arrangement.spacedBy(...)`—never `left`/`right`.
2. **Directional Icons:** Use `Icons.AutoMirrored.Filled.*` (e.g., `ArrowBack`, `ArrowForward`, `Send`, `KeyboardArrowRight`) so navigation and send icons mirror automatically in Arabic (`LayoutDirection.Rtl`).
3. **Paragraph Alignment:** Short 1–2 line labels follow `LocalLayoutDirection`; multi-line paragraphs align to their script direction.
4. **Numerals:** Never reverse digit order in IDs, phone numbers, or grades (e.g., `3.85`, `2026`).

---

## 7. Component Inventory (`ui/components/`)

- **`UiStates.kt`:** `LoadingStateView`, `SkeletonBox`, `SkeletonCardList`, `EmptyStateView` (with Canvas illustration), `ErrorStateView`, `OfflineStateView` / `OfflineBanner`, `SuccessStateView` / `SuccessBanner`, `PermissionDeniedView`, `CampusConfirmationDialog` (Cancel + specific verb), `CampusPullToRefreshBox`, `SearchNoResultsView`.
- **`CampusButtons.kt`:** `CampusPrimaryButton`, `CampusSecondaryButton`, `CampusOutlinedButton`, `CampusDestructiveButton`, `CampusTextButton`, `CampusIconButton` (all `>= 48.dp` touch target, sentence case).
- **`CampusInputs.kt`:** `CampusTextField` (with dynamic validation), `CampusPasswordField`, `CampusSearchBar`, `CampusFilterChipRow`, `CampusDropdownField`.
- **`CampusCards.kt`:** `CampusCard` (Elevated/Outlined/Tonal), `CampusSectionCard`, `CampusMetricCard`, `AcademicPulseCard` (signature component), `CampusAvatar` (with online dot), `CourseCard`, `AnnouncementCard`, `EventCard`, `TimetableCard`, `NotificationItemCard`, `CampusDataTable`.
- **`StatusBadges.kt`:** `CampusStatus`, `StatusBadge` (with icon/dot + label, never color-alone), `GradeStatusBadge` (distinctly styling `Draft`, `Submitted`, `Approved`, `Published`), `CampusTagChip`.
- **`NavigationComponents.kt`:** `CampusNavigationBar`, `CampusTabBar`, `CampusModalBottomSheet` (with grabber handle).
- **`ChatComponents.kt`:** `ChatBubble` (with reply preview, reaction chips, read receipt, attachment preview), `TypingIndicator`.
- **`TimelineComponents.kt`:** `CampusTimeline`, `CampusTimelineItem`.
