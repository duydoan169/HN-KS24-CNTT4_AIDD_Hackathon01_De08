# Implementation Plan — SPEC-01 (Ordering, Student Filter, Confirmation)

**Specification:** `docs/specs/SPEC-01.md`  
**Scope:** Backend + Frontend changes for Assignment Section 4.1 only (no `SPEC-02` / `SPEC-03` work).

---

## Step 1: Repository Ordering & Global Parameter Error Handling
**Files:**
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/repository/TutoringSessionRepository.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/exception/GlobalExceptionHandler.java`

**Tasks:**
1. Replace `findAllByOrderBySessionDateDescStartTimeDescIdDesc()` with `findAllByOrderBySessionDateDescStartTimeAscIdAsc()`.
2. Add `@ExceptionHandler(MethodArgumentTypeMismatchException.class)` to `GlobalExceptionHandler` returning `400 Bad Request` with `ApiErrorResponse("Invalid value for parameter '" + ex.getName() + "'")` (no stack traces or internal details).

**Verification:**
- `SessionControllerSpec01Test.confirmSession_malformedPathIdReturns400ApiErrorWithoutInternalDetails` compiles and passes once Step 2 controller/service signatures exist.

---

## Step 2: Backend Service & Controller (`studentId` Filter + `confirmSession`)
**Files:**
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/service/SessionService.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/controller/SessionController.java`

**Tasks:**
1. Update `SessionService.listSessions(String statusFilter, String studentIdFilter)`:
   - Validate `statusFilter` strictly (`SessionStatus.valueOf(...)`, empty/null = unfiltered) before querying.
   - Validate `studentIdFilter` before querying: null or `""` = unfiltered; non-empty must match `^[1-9]\d*$` and parse with `Long.parseLong` (catching `NumberFormatException` → `400 { "error": "studentId must be a positive whole number" }`); check `studentRepository.existsById(studentId)` → `404` if missing.
   - Query `findAllByOrderBySessionDateDescStartTimeAscIdAsc()` and apply `status` and `studentId` filters in memory.
2. Add `@Transactional public TutoringSession confirmSession(Long sessionId)` in `SessionService`:
   - Lookup session (`404` if missing).
   - Reject `status != SessionStatus.PENDING` (`409`).
   - Reject `sessionDate.isBefore(getToday())` (`409`), keeping `TODAY` allowed using `TUTORHUB_TODAY` (`Asia/Ho_Chi_Minh`).
   - Set `SessionStatus.CONFIRMED` and save.
3. Update `SessionController`:
   - Add `@RequestParam(required = false) String studentId` to `listSessions(...)`.
   - Add `@PostMapping("/{id}/confirm")` returning `Map.of("session", sessionService.confirmSession(id))`.

**Verification:**
- Run `.\gradlew.bat test` in `tutorhub-sessions/backend` (with JDK 17 configured): all tests in `SessionServiceSpec01Test` and `SessionControllerSpec01Test` pass.
- Reset DB with `database/init.sql`, start backend, and verify via `curl.exe`:
  - `GET /api/sessions` shows `2026-12-23` order `#1, #3, #2`.
  - `GET /api/sessions?studentId=3` and combined `status` + `studentId` return filtered sorted results; invalid `studentId` (`0`, `-1`, `" "`, `abc`, overflow) returns `400`; `999` returns `404`.
  - `POST /api/sessions/2/confirm` returns `200` (`CONFIRMED`); `#19` and `#1` return `409`; `999` returns `404`; `abc` returns `400`.

---

## Step 3: Frontend API Client & React UI
**Files:**
- `tutorhub-sessions/frontend/src/api/sessionsApi.js`
- `tutorhub-sessions/frontend/src/App.jsx`

**Tasks:**
1. Update `fetchSessions({ status = "", studentId = "" } = {})` in `sessionsApi.js` to send `studentId` when non-empty, and add `confirmSession(sessionId)` calling `POST /api/sessions/${sessionId}/confirm`.
2. Update `App.jsx`:
   - Expand `filters` state to `{ status: "", studentId: "" }` and add `confirmingId` state (`null`).
   - Add student `<select>` (`Tất cả học viên` + `students`) in `.filter-row` (gracefully rendering only the default option if initial `fetchStudents()` fails and surfaces `.banner.err`).
   - Add `Hành động` table column showing **Xác nhận** on every `PENDING` row (disabled when `confirmingId === session.id`).
   - Implement `handleConfirm(sessionId)` setting `confirmingId`, showing `Đã xác nhận buổi #<id>` on success, calling `refreshList(filters)` explicitly with current `filters`, and displaying errors in `.banner.err`.

**Verification:**
- Run `npm run build` in `tutorhub-sessions/frontend` (after `npm install`): succeeds with 0 errors.
- Manual UI check with fresh `init.sql`: verify `2026-12-23` order (`#1, #3, #2`), filter by student + status, confirm a `PENDING` row (`#2` or `#4`), reload page to confirm persistence, click **Xác nhận** on `#19` to verify `.banner.err` `409`, and verify 0 red console errors.

---

## Step 4: Scope & Regression Check
**Tasks:**
1. Confirm existing booking (`POST /api/sessions`), `/api/health`, `/api/tutors`, and `/api/students` remain intact.
2. Check `git diff --stat` and `git status` to verify only `SPEC-01` files were changed.
