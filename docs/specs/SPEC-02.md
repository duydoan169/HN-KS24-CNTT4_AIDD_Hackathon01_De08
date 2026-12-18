# SPEC-02: Session Extensions, Extension Fees, and Extension History

**Assignment Reference:** Section 4.2 (`ASSIGNMENT.md`)  
**Status:** Draft for Review  

---

## 1. Objective & Scope

### In Scope
1. Add `SessionExtension` JPA entity and `SessionExtensionRepository` backed by MySQL table `session_extensions` (auto-created via Hibernate `ddl-auto=update`).
2. Add `POST /api/sessions/{id}/extend` to extend `PENDING` or `CONFIRMED` sessions by `1` or `2` hours with time-banded pricing (`100%` before `18:00`, `150%` from `18:00` onwards), validation guards, and atomic history persistence.
3. Add `GET /api/sessions/{id}/extensions` to fetch a session's extension history without changing `GET /api/sessions`.
4. Update the React frontend (`sessionsApi.js` and `App.jsx`) with an inline **Thêm giờ** flow (`1` or `2` hours) on `PENDING`/`CONFIRMED` rows and a **Lịch sử** viewer on every row.

### Out of Scope (Do Not Implement in SPEC-02)
- Modifying `tutorhub-sessions/database/init.sql`, `sample-agent.diff`, or `.env`.
- Session completion, reward points, tutor-shortened session `actualHours` input/column, and reporting (`SPEC-03` / Section 4.3).
- Changing `SPEC-01` sorting, `studentId` filtering, or confirmation rules.

---

## 2. Affected Files

- **New:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/model/SessionExtension.java`
- **New:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/repository/SessionExtensionRepository.java`
- **New:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/dto/ExtendSessionRequest.java`
- **Modified:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/service/SessionService.java`
- **Modified:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/controller/SessionController.java`
- **Modified:** `tutorhub-sessions/frontend/src/api/sessionsApi.js`
- **Modified:** `tutorhub-sessions/frontend/src/App.jsx`

---

## 3. Data Model & Database (`session_extensions`)

- Entity `SessionExtension` mapped to `@Table(name = "session_extensions")`:
  - `id`: `Long` (`@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`)
  - `sessionId`: `Long` (`session_id`, `NOT NULL`)
  - `oldEndTime`: `LocalTime` (`old_end_time`, `NOT NULL`, `@JsonFormat(pattern = "HH:mm")`)
  - `newEndTime`: `LocalTime` (`new_end_time`, `NOT NULL`, `@JsonFormat(pattern = "HH:mm")`)
  - `extraHours`: `int` (`extra_hours`, `NOT NULL`)
  - `fee`: `int` (`fee`, `NOT NULL`)
  - `createdDate`: `LocalDate` (`created_date`, `NOT NULL`)
- `database/init.sql` remains untouched; `spring.jpa.hibernate.ddl-auto=update` creates `session_extensions` automatically.
- `SessionExtensionRepository` provides `findBySessionIdOrderByIdAsc(Long sessionId)`.
- Pre-seeded sessions with `extension_count > 0` (`#7`, `#13`) have no rows in `session_extensions` and return `[]`.

---

## 4. Backend Specification

### 4.1 Extend Session (`POST /api/sessions/{id}/extend`)

- **Request Body (`ExtendSessionRequest`):**
  ```json
  { "extraHours": 1 }
  ```
  `extraHours` is deserialized as `JsonNode` so type checking is strict.
- **Validation & Business Rules (in exact order):**
  1. **Strict `extraHours` (`400`):** If request body is null, `extraHours` is missing/null, not a JSON integral number (`!node.isIntegralNumber()` — rejecting floats like `1.5`, strings like `"1"`, booleans, etc.), cannot convert to `int`, or value is not `1` or `2` → `400 { "error": "extraHours must be 1 or 2" }`.
  2. **Session exists (`404`):** Path `{id}` not found (non-numeric `{id}` handled globally → `400`) → `404 { "error": "Session not found" }`.
  3. **Status (`409`):** Only `PENDING` or `CONFIRMED` sessions can be extended (`COMPLETED` or `CANCELLED` → `409 { "error": "..." }`).
  4. **Date (`409`):** If `sessionDate.isBefore(getToday())` (`sessionDate < TODAY`) → `409 { "error": "..." }`. (`sessionDate == TODAY` is allowed.)
  5. **Extension count (`409`):** If `extensionCount >= 2` → `409 { "error": "..." }`.
  6. **Closing time (`409`):** `oldEndTime = session.getEndTime()`, `newEndTime = oldEndTime.plusHours(extraHours)`. If `newEndTime.isAfter(CLOSING_TIME)` (`> 21:00`) → `409 { "error": "..." }`. Ending at `21:00` is allowed. Total session duration may exceed `3` hours after extension.
  7. **Weekly hour limit (`409`):** Compute student's other active hours in the Monday–Sunday week of `sessionDate` (`bookedHoursInWeek` excluding `session.getId()` and `CANCELLED` sessions). If `otherWeekHours + session.getHours() + extraHours > student.getWeeklyHourLimit()` → `409 { "error": "..." }`. Equal to limit is allowed.
     - *SPEC-03 compatibility:* `bookedHoursInWeek` uses a dedicated helper `sessionHoursForQuota(session)` (`PENDING`/`CONFIRMED` count `hours`; `COMPLETED` count `actualHours ?? hours` once `SPEC-03` adds `actualHours`; `CANCELLED` excluded).
- **Fee Calculation:**
  - Computed per added hour `i = 0 .. extraHours - 1`, where `hourStart = oldEndTime.plusHours(i)`:
    - If `hourStart.isBefore(LocalTime.of(18, 0))` → `hourlyRate` (`100%`).
    - Otherwise (`>= 18:00`) → `(hourlyRate * 150) / 100` (`150%`).
- **Atomic Persistence (`@Transactional`):**
  - Update `session`: `hours += extraHours`, `extensionCount += 1`, `extensionFee += fee` (`price` remains unchanged).
  - Save `SessionExtension` with `sessionId`, `oldEndTime`, `newEndTime`, `extraHours`, `fee`, `createdDate = getToday()`.
- **Response (`200 OK`):**
  ```json
  {
    "session": { ... },
    "fee": 450000,
    "history": [ ... ]
  }
  ```

### 4.2 Get Extension History (`GET /api/sessions/{id}/extensions`)

- Verify session exists (`404 { "error": "Session not found" }` if missing).
- Return `200 OK`:
  ```json
  {
    "history": [ ... ]
  }
  ```
- `GET /api/sessions` response structure remains unchanged.

---

## 5. Frontend Specification (`sessionsApi.js` & `App.jsx`)

- **`sessionsApi.js`:**
  - Add `extendSession(sessionId, extraHours)` → `POST /api/sessions/${sessionId}/extend` with JSON `{ extraHours }`.
  - Add `fetchSessionExtensions(sessionId)` → `GET /api/sessions/${sessionId}/extensions`.
- **`App.jsx`:**
  - **Row buttons (`Hành động` column):**
    - Show **Thêm giờ** on `PENDING` and `CONFIRMED` rows (including rows that will fail backend `409` checks); hide on `COMPLETED` and `CANCELLED` rows.
    - Show **Lịch sử** on every row.
  - **Compact inline extend panel:** Clicking **Thêm giờ** opens an inline panel to choose `1 giờ` or `2 giờ` and submit/cancel (disabling submit while in flight). On success: show `.banner.ok` with session ID and fee, update the open history panel if viewing the same session, and call `refreshList(filters)` preserving both `status` and `studentId`. On error: show `.banner.err`.
  - **History panel:** Clicking **Lịch sử** calls `fetchSessionExtensions(session.id)` and renders the list (`Lần`, `Giờ cũ → mới`, `Số giờ thêm`, `Phí`, `Ngày thêm`) or an empty-history message when `history` is `[]` (e.g., seeded `#7`/`#13` or unextended sessions).

---

## 6. Key Verification Criteria

| Case | Input / Condition | Expected Result |
|---|---|---|
| Extend straddling `18:00` | `#8` (`15:00–17:00`, `180.000/h`), `extraHours: 2` | `200`, `hours=4`, `fee=450000` (`180k + 270k`), `history` length `1` |
| Extend ending at `21:00` | `19:00–20:00`, `extraHours: 1` on `TODAY` | `200`, `newEndTime="21:00"`, `fee = 150%` |
| Invalid `extraHours` | Missing body, `0`, `3`, `"1"`, `1.5`, `null` | `400 { "error": "..." }` |
| Missing session | `POST /api/sessions/999/extend` or `GET .../extensions` | `404 { "error": "..." }` |
| Closed / past / max count / after `21:00` / weekly limit | `#11` (`COMPLETED`), `#19` (past), `#7` (`count=2`), `#20` (`20:00–21:00`), `#5` (at 6/6 weekly limit) | `409 { "error": "..." }` |
| History persistence | `GET /api/sessions/{id}/extensions` after reload | Returns saved extension rows; `[]` for `#7`/`#13` |
