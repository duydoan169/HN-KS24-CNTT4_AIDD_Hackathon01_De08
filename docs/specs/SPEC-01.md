# SPEC-01: Session List Ordering, Student Filtering, and Session Confirmation

**Assignment Reference:** Section 4.1 (`ASSIGNMENT.md`)  
**Status:** Draft for Review  

---

## 1. Objective & Scope

### In Scope
1. Fix the default and filtered sort order of `GET /api/sessions` to `sessionDate DESC`, `startTime ASC`, `id ASC`.
2. Add optional `studentId` filtering to `GET /api/sessions`, combinable with `status`.
3. Add `POST /api/sessions/{id}/confirm` to transition a `PENDING` session to `CONFIRMED`.
4. Handle malformed path/query type mismatches (`MethodArgumentTypeMismatchException`) globally so all API errors consistently return `{ "error": "..." }`.
5. Update the React frontend (`sessionsApi.js` and `App.jsx`) with a student filter dropdown, an Actions column with a **Xác nhận** button on `PENDING` rows, and filter-preserving list refreshes.

### Out of Scope (Do Not Implement in SPEC-01)
- Session extensions, extension pricing, and extension history (`SPEC-02` / Section 4.2).
- Session completion, reward points, tutor-shortened session rules, and session reporting (`SPEC-03` / Section 4.3).
- Modifying `tutorhub-sessions/database/init.sql`, `sample-agent.diff`, `.env`, or `POST /api/sessions` booking rules.

---

## 2. Affected Files

- `tutorhub-sessions/backend/src/main/java/com/tutorhub/repository/TutoringSessionRepository.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/service/SessionService.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/controller/SessionController.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/exception/GlobalExceptionHandler.java`
- `tutorhub-sessions/frontend/src/api/sessionsApi.js`
- `tutorhub-sessions/frontend/src/App.jsx`

---

## 3. Backend Specification

### 3.1 Session List Ordering & Filtering (`GET /api/sessions`)

- **Endpoint:** `GET /api/sessions`
- **Query Parameters:**
  - `status` (`String`, optional): must match `SessionStatus` (`PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED`) when non-empty.
  - `studentId` (`String`, optional): positive whole integer ID of an existing student when non-empty.
- **Validation Rules (executed before querying sessions):**
  1. `status`:
     - If omitted or empty (`""`), no status filter is applied.
     - Otherwise, matching is strict and case-sensitive via `SessionStatus.valueOf(status)` (e.g., `"pending"` is rejected); invalid values throw `ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter")` → `400 { "error": "Invalid status filter" }`.
  2. `studentId`:
     - If omitted or empty (`""`), no student filter is applied.
     - If non-empty, it must match `^[1-9]\d*$` and parse into `Long`. Whitespace-only values (e.g. `" "`), `"0"`, negatives (`"-1"`), decimals (`"1.5"`), non-digits (`"abc"`), or integers exceeding `Long.MAX_VALUE` all return exactly `400 { "error": "studentId must be a positive whole number" }`.
     - If the parsed `studentId` does not exist in `students` (`!studentRepository.existsById(studentId)`), return `404 { "error": "Student not found" }`.
- **Sorting & Filtering Behavior:**
  - Only after validating both `status` and `studentId` (including student existence), query via `TutoringSessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc()` (replacing `findAllByOrderBySessionDateDescStartTimeDescIdDesc()`).
  - Apply `status` filter (if present) and `studentId` filter (if present) together, preserving the exact sort order (`sessionDate DESC`, `startTime ASC`, `id ASC`).
- **Response (`200 OK`):**
  ```json
  {
    "sessions": [ ... ]
  }
  ```

### 3.2 Session Confirmation (`POST /api/sessions/{id}/confirm`)

- **Endpoint:** `POST /api/sessions/{id}/confirm`
- **Request:** Path variable `id` (`Long`), no request body required.
- **Validation, Transaction & Business Rules (in order):**
  - Execute lookup, status/date validation, and save inside a `@Transactional` service method.
  - `getToday()` parses `TUTORHUB_TODAY` (`2026-12-23` by default) as a `LocalDate`, and all date comparisons operate consistently in the `Asia/Ho_Chi_Minh` timezone context (never using unconfigured server-local wall-clock time).
  1. Path `id` must be a valid integer (`MethodArgumentTypeMismatchException` → `400 { "error": "..." }`).
  2. Look up session via `sessionRepository.findById(id)`. If not found → `404 { "error": "Session not found" }`.
  3. Status check: only `PENDING` sessions can be confirmed. If `status != SessionStatus.PENDING` (`CONFIRMED`, `COMPLETED`, or `CANCELLED`) → `409 { "error": "Only PENDING sessions can be confirmed" }`.
  4. Date check: if `sessionDate.isBefore(getToday())` (`sessionDate < TODAY`) → `409 { "error": "Cannot confirm a session in the past" }`. Sessions scheduled on `TODAY` (`sessionDate == TODAY`) or in the future are allowed.
  5. Transition `status` to `SessionStatus.CONFIRMED` and persist via `sessionRepository.save(session)`.
- **Response (`200 OK`):**
  ```json
  {
    "session": { ... }
  }
  ```
- **CORS Compatibility:** Uses `POST`, which is already permitted in `CorsConfig.java` (`GET, POST, PUT, DELETE, OPTIONS`).

### 3.3 Global Exception Handling (`GlobalExceptionHandler`)

- Retain existing handlers for `ApiException` and `HttpMessageNotReadableException`.
- Add `@ExceptionHandler(MethodArgumentTypeMismatchException.class)` returning `HttpStatus.BAD_REQUEST` (`400`) with the standard `ApiErrorResponse` format (`{ "error": "Invalid value for parameter '<name>'" }`), without exposing stack traces or internal exception details.

---

## 4. Frontend Specification

### 4.1 API Client (`frontend/src/api/sessionsApi.js`)
- Update `fetchSessions({ status = "", studentId = "" } = {})`:
  - Append `status` to `URLSearchParams` when truthy/non-empty.
  - Append `studentId` to `URLSearchParams` when truthy/non-empty.
- Add `confirmSession(sessionId)`:
  - Sends `POST /api/sessions/${sessionId}/confirm` and processes response with `parseResponse(...)`.

### 4.2 UI Controls & State (`frontend/src/App.jsx`)
- **Filter state, fallback & controls:**
  - Extend `filters` state to `{ status: "", studentId: "" }`.
  - Add a student `<select>` inside `.filter-row` with default option `<option value="">Tất cả học viên</option>` followed by `<option value={student.id}>{student.name}</option>` from `students`.
  - If the initial `fetchStudents()` request fails, `students` remains `[]`, the dropdown still renders `<option value="">Tất cả học viên</option>` cleanly, and `.banner.err` displays the fetch error message.
  - Updating either filter updates `filters` and immediately calls `refreshList(next)` with both parameters.
- **Sessions table & Confirm button:**
  - Add `confirmingId` state (`null` when idle) and an `Hành động` column header to the sessions table.
  - Render a **Xác nhận** button on every row where `session.status === "PENDING"` (including past-date `PENDING` rows so clicking it exercises backend validation and surfaces `409` in the error banner).
  - Disable the button on the row while its confirmation request is in flight (`disabled={confirmingId === session.id}`).
  - Do not render **Xác nhận** on `CONFIRMED`, `COMPLETED`, or `CANCELLED` rows.
- **Action handler (`handleConfirm(sessionId)`):**
  - Sets `confirmingId` to `sessionId`, calls `confirmSession(sessionId)`, and resets `confirmingId` to `null` in `finally`.
  - On success: sets `banner` to `{ type: "ok", text: `Đã xác nhận buổi #${data.session.id}` }` and calls `refreshList(filters)` explicitly with current `filters` (avoiding stale closures) so both `status` and `studentId` remain active.
  - On failure: sets `banner` to `{ type: "err", text: err.message }`.

---

## 5. Edge Cases & Verification Criteria

**Test Isolation Note:** Verification cases referencing seeded IDs and dates (`#1`, `#2`, `#3`, `#19`, `2026-12-23`) require a clean/reset database fixture (`database/init.sql`) or an isolated test dataset before running.

| Case | Input / Condition | Expected Result |
|---|---|---|
| Same-day ordering | `GET /api/sessions` with `2026-12-23` sessions `#1` (`09:00`), `#3` (`09:00`), `#2` (`18:00`) | Order for `2026-12-23` is `#1`, `#3`, `#2` (`date DESC, startTime ASC, id ASC`) |
| Filtered ordering | `GET /api/sessions?status=PENDING` | Still ordered `date DESC, startTime ASC, id ASC` |
| Student filter | `GET /api/sessions?studentId=3` | Only Student 3's sessions, sorted correctly |
| Combined filters | `GET /api/sessions?status=CONFIRMED&studentId=1` | Only Student 1's `CONFIRMED` sessions, sorted correctly |
| Empty `studentId` | `GET /api/sessions?studentId=` | Treated as unfiltered (`200 OK`) |
| Invalid `studentId` | `studentId=0`, `-1`, `abc`, `1.5`, `" "`, or overflow | `400 { "error": "..." }` |
| Missing student | `GET /api/sessions?studentId=999` | `404 { "error": "..." }` |
| Confirm future `PENDING` | `POST /api/sessions/2/confirm` (`2026-12-23 == TODAY`) or `#4` (`2026-12-24`) | `200 OK`, `session.status = "CONFIRMED"`, persists on reload |
| Confirm non-`PENDING` | `POST /api/sessions/1/confirm` (`CONFIRMED`) or `#11` (`COMPLETED`) or `#9` (`CANCELLED`) | `409 { "error": "..." }` |
| Confirm past `PENDING` | `POST /api/sessions/19/confirm` (`2026-12-20 < 2026-12-23`) | `409 { "error": "..." }` |
| Confirm missing session | `POST /api/sessions/999/confirm` | `404 { "error": "..." }` |
| Confirm malformed ID | `POST /api/sessions/abc/confirm` | `400 { "error": "..." }` |
| UI confirm & filters | Filter by student/status, click **Xác nhận** on a valid `PENDING` row and on `#19` | Valid row updates + shows `Đã xác nhận buổi #<id>` keeping filters; `#19` shows `.banner.err` |
