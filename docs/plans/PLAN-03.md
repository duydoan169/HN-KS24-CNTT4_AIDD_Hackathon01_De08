# Implementation Plan — SPEC-03 (Completion, Reward Points, Shortened Sessions, Reports)

**Specification:** `docs/specs/SPEC-03.md`  
**Scope:** Backend + Frontend changes for Assignment Section 4.3 only.

---

## Step 1: Entity, Repository Query & Completion DTO
**Files:**
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/model/TutoringSession.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/repository/TutoringSessionRepository.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/dto/CompleteSessionRequest.java`

**Tasks:**
1. Add nullable `@Column(name = "actual_hours") private Integer actualHours;` (with getter/setter) to `TutoringSession` (auto-migrated by `ddl-auto=update`; `database/init.sql` untouched).
2. Add `List<TutoringSession> findBySessionDateBetween(LocalDate from, LocalDate to);` to `TutoringSessionRepository`.
3. Create `CompleteSessionRequest` with `JsonNode pointsUsed` and `JsonNode actualHours` for strict JSON integer validation.

**Verification:**
- Compiles cleanly in Step 2.

---

## Step 2: Backend Service & Controller (`completeSession` + `getSessionReport` + Quota Update)
**Files:**
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/service/SessionService.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/controller/SessionController.java`

**Tasks:**
1. Update `SessionService.sessionHoursForQuota(TutoringSession)` so `COMPLETED` sessions with `actualHours != null` return `actualHours` (falling back to `hours` when `null`).
2. Implement `@Transactional public Map<String, Object> completeSession(Long sessionId, CompleteSessionRequest request)`:
   - Strictly parse optional `pointsUsed` (default `0`, integer `>= 0` → `400`) and `actualHours` (integer `>= 1` → `400`).
   - Lookup session (`404`), verify `actualHours <= session.getHours()` (`400`), verify `CONFIRMED` status (`409`), verify `sessionDate <= getToday()` (`409`).
   - Compute `adjustedTotal` (`price + extensionFee` if not shortened; prorated original + taught extension hours if `actualHours < hours`).
   - Enforce 30% cap `floor(adjustedTotal * 30% / 1000)` and `student.getPoints()` balance (`409`).
   - Compute `paidAmount`, `pointsEarned = paidAmount / 10000`, update `session` and `student.points`, save both, and return `{ session, studentPoints }`.
3. Implement `getSessionReport(String rawFrom, String rawTo)`:
   - Validate `from`/`to` via `parseStrictDate` (`400`), reject `from > to` (`400`), count `COMPLETED`/`CANCELLED`, compute `RoundingMode.HALF_UP` cancellation rate (`0` if total is `0`) and `paidAmount` revenue sum.
4. Wire `POST /api/sessions/{id}/complete` and `GET /api/reports/sessions` (Wait: note `SessionController` has `@RequestMapping("/api/sessions")`, so either put `@GetMapping("/api/reports/sessions")` in a method or remove class-level prefix / add a simple method on `ReportController` or adjust `SessionController` mapping).
   - *Cleanest approach without extra controller files:* keep `SessionController` on `/api/sessions` for `/sessions/**`, or put `@GetMapping("/reports/sessions")` on a tiny `ReportController` / or `@RequestMapping("/api")` on `SessionController`? Putting `@GetMapping("/reports/sessions")` in `ReportController` or keeping `SessionControllerSpec03Test` aligned: notice `SessionControllerSpec03Test` uses `@WebMvcTest({SessionController.class, GlobalExceptionHandler.class})`, so placing `@GetMapping("/api/reports/sessions")` inside `SessionController` (by moving `@RequestMapping("/api/sessions")` down to methods or keeping a single `@RequestMapping("/api")` on `SessionController`) ensures `SessionControllerSpec03Test` works with zero extra controller classes!

**Verification:**
- Run `.\gradlew.bat test --no-daemon`: all SPEC-01, SPEC-02, and SPEC-03 tests pass.
- Live `curl.exe` verification against fresh `database/init.sql` (including shortened `#1` completion + `61`-point `409` cap test with DB reset between runs, weekly hour quota freed by `#1`, `COMPLETED` blocking extend/confirm, and report counts/rounding/revenue).

---

## Step 3: Frontend API Client & React UI
**Files:**
- `tutorhub-sessions/frontend/src/api/sessionsApi.js`
- `tutorhub-sessions/frontend/src/App.jsx`

**Tasks:**
1. Add `completeSession(sessionId, payload)` and `fetchSessionReport({ from, to })` to `sessionsApi.js`.
2. Update `App.jsx`:
   - Render `hours giờ đặt / actualHours giờ học` in the duration cell when `status === "COMPLETED" && actualHours != null && actualHours !== hours`.
   - Show **Hoàn thành** button on `CONFIRMED` rows, opening an inline completion panel (`pointsUsed` default `0`, `actualHours` default `session.hours`, student current points, submit/cancel with in-flight disable).
   - On completion success, show `.banner.ok` with `paidAmount` and `studentPoints`, and refresh both `sessions` (`refreshList(filters)`) and `students` (`fetchStudents()`).
   - Add a **Báo cáo buổi học** `.card` with `from`/`to` inputs, **Xem báo cáo** button, and report metrics (`completedCount`, `cancelledCount`, `cancellationRate%`, `revenue`).

**Verification:**
- Run `npm run build` in `tutorhub-sessions/frontend` (0 errors).
- Live/UI smoke verification across completion, shortened session, reload persistence, and report view.
