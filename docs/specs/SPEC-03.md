# SPEC-03: Session Completion, Reward Points, Shortened Sessions, and Reports

**Assignment Reference:** Section 4.3 (`ASSIGNMENT.md`)  
**Status:** Draft for Review  

---

## 1. Objective & Scope

### In Scope
1. Add nullable `actual_hours` (`Integer actualHours`) to `TutoringSession` (created via Hibernate `ddl-auto=update`, leaving `database/init.sql` untouched).
2. Add `POST /api/sessions/{id}/complete` to complete `CONFIRMED` sessions on or before `TODAY`, supporting optional `pointsUsed` and optional `actualHours` (tutor-shortened session rule), updating student reward points atomically.
3. Update `SessionService.sessionHoursForQuota` so `COMPLETED` sessions count `actualHours ?? hours` in weekly hour limits for both new bookings and extensions.
4. Add `GET /api/reports/sessions?from=YYYY-MM-DD&to=YYYY-MM-DD` for completion/cancellation counts, half-up rounded cancellation rate, and `paidAmount` revenue.
5. Update `sessionsApi.js` and `App.jsx` with the **Hoàn thành** flow (including `pointsUsed` and `actualHours`), dual booked/actual duration display when shortened, student points refresh, and a report card.

### Out of Scope (Do Not Implement in SPEC-03)
- Modifying `tutorhub-sessions/database/init.sql`, `sample-agent.diff`, or `.env`.
- Separate session-shortening endpoint (handled inside `POST /api/sessions/{id}/complete`).
- Changing `SPEC-01` or `SPEC-02` API contracts.

---

## 2. Affected Files

- **New:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/dto/CompleteSessionRequest.java`
- **Modified:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/model/TutoringSession.java`
- **Modified:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/repository/TutoringSessionRepository.java`
- **Modified:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/service/SessionService.java`
- **Modified:** `tutorhub-sessions/backend/src/main/java/com/tutorhub/controller/SessionController.java`
- **Modified:** `tutorhub-sessions/frontend/src/api/sessionsApi.js`
- **Modified:** `tutorhub-sessions/frontend/src/App.jsx`

---

## 3. Unresolved Rule Decision: Tutor-Shortened Sessions

- **Question:** What happens when a tutor teaches fewer hours (`actualHours < hours`) than booked/extended?
- **Decision:** Prorate the charge based on `actualHours` taught, compute the 30% reward-point redemption cap and earned points from the prorated amount, enter optional `actualHours` inside Complete Session (defaulting to `session.hours`), store it in `sessions.actual_hours` while preserving `hours`, `endTime`, `price`, and `extension_fee`, and count `actualHours ?? hours` toward `weeklyHourLimit` once `COMPLETED`.
- **Rationale:** Students pay only for delivered teaching hours and regain unused weekly quota when a tutor leaves early, while preserving original booking/extension audit fields and compatibility with `init.sql` and external grading datasets.

---

## 4. Backend Specification

### 4.1 Complete Session (`POST /api/sessions/{id}/complete`)

- **Request Body (`CompleteSessionRequest`, optional):**
  ```json
  { "pointsUsed": 20, "actualHours": 1 }
  ```
  Both fields are `JsonNode` (optional; request body itself may be omitted).
- **Validation & Business Rules (in order):**
  1. **`pointsUsed` (`400`):** If omitted/null → `0`. If present, must be a JSON integral number (`>= 0`, convertible to `int`); floats, strings, booleans, or negative values → `400 { "error": "pointsUsed must be a whole number >= 0" }`.
  2. **`actualHours` syntax (`400`):** If omitted/null → deferred to `session.getHours()`. If present, must be a JSON integral number (`>= 1`, convertible to `int`); floats, strings, booleans, or `< 1` → `400 { "error": "actualHours must be a whole number between 1 and session hours" }`.
  3. **Lookup (`404`):** Find session `{id}` (`404 { "error": "Session not found" }`).
  4. **`actualHours` upper bound (`400`):** Resolve `effectiveActualHours = actualHours ?? session.getHours()`. If `effectiveActualHours > session.getHours()` → `400 { "error": "actualHours must be a whole number between 1 and session hours" }`.
  5. **Status (`409`):** Only `CONFIRMED` sessions can be completed (`PENDING`, `COMPLETED`, `CANCELLED` → `409`).
  6. **Date (`409`):** If `session.getSessionDate().isAfter(getToday())` (`sessionDate > TODAY`) → `409`. (`sessionDate <= TODAY` is allowed.)
- **Pricing & Points Calculation:**
  - **Adjusted total (`adjustedTotal`):**
    - If `effectiveActualHours == session.getHours()`: `adjustedTotal = session.getPrice() + session.getExtensionFee()`.
    - Otherwise (`effectiveActualHours < session.getHours()`):
      - `originalBookedHours = session.getPrice() / session.getTutor().getHourlyRate()`.
      - If `effectiveActualHours <= originalBookedHours`: `adjustedTotal = effectiveActualHours * hourlyRate`.
      - If `effectiveActualHours > originalBookedHours`: `adjustedTotal = session.getPrice() + calculateExtraHoursFee(hourlyRate, session.getStartTime().plusHours(originalBookedHours), effectiveActualHours - originalBookedHours)` (`100%` before `18:00`, `150%` from `18:00`).
  - **30% point cap (`409`):** `maxPoints = (int) (((long) adjustedTotal * 30L) / 100L / 1000L)`. If `pointsUsed > maxPoints` → `409 { "error": "pointsUsed exceeds 30% maximum limit" }`.
  - **Student balance (`409`):** If `pointsUsed > student.getPoints()` → `409 { "error": "Insufficient student reward points" }`.
  - **Payment & points:**
    - `paidAmount = adjustedTotal - pointsUsed * 1000`
    - `pointsEarned = paidAmount / 10000`
    - `newStudentPoints = student.getPoints() - pointsUsed + pointsEarned`
- **Atomic Persistence (`@Transactional`):**
  - Update `session`: `actualHours = effectiveActualHours`, `pointsUsed`, `paidAmount`, `pointsEarned`, `status = SessionStatus.COMPLETED`, `completedDate = getToday()`. (`hours`, `price`, `extensionFee`, `endTime` stay unchanged.)
  - Update `student.setPoints(newStudentPoints)` and save both.
- **Response (`200 OK`):**
  ```json
  {
    "session": { ... },
    "studentPoints": 118
  }
  ```

### 4.2 Weekly Hour Quota Update
- `SessionService.sessionHoursForQuota(TutoringSession s)`:
  - `COMPLETED` → `s.getActualHours() != null ? s.getActualHours() : s.getHours()`
  - `PENDING` / `CONFIRMED` → `s.getHours()`
  - `CANCELLED` → excluded by repository query (`StatusNot(CANCELLED)`).
- Applies identically in both `createSession` and `extendSession`.

### 4.3 Session Report (`GET /api/reports/sessions`)
- **Query Params:** `from`, `to` (both required, `YYYY-MM-DD`).
- **Validation (`400`):** Parse via `parseStrictDate(from, "from")` and `parseStrictDate(to, "to")`. If `fromDate.isAfter(toDate)` → `400 { "error": "from date must not be after to date" }`.
- **Calculation (inclusive `fromDate <= sessionDate <= toDate`):**
  - Fetch sessions in date range (`TutoringSessionRepository.findBySessionDateBetween(fromDate, toDate)`).
  - Count `COMPLETED` (`completedCount`) and `CANCELLED` (`cancelledCount`); ignore `PENDING`.
  - `total = completedCount + cancelledCount`.
  - `cancellationRate`: `0` if `total == 0`; else `BigDecimal.valueOf(cancelledCount * 100L).divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP).intValue()` (`0.5` rounds up).
  - `revenue`: sum of `paidAmount` across the counted `COMPLETED` sessions.
- **Response (`200 OK`):**
  ```json
  {
    "from": "2026-12-12",
    "to": "2026-12-23",
    "completedCount": 6,
    "cancelledCount": 3,
    "cancellationRate": 33,
    "revenue": 2350000
  }
  ```

---

## 5. Frontend Specification (`sessionsApi.js` & `App.jsx`)

- **`sessionsApi.js`:**
  - `completeSession(sessionId, payload)` → `POST /api/sessions/${sessionId}/complete`
  - `fetchSessionReport({ from, to })` → `GET /api/reports/sessions?from=...&to=...`
- **`App.jsx`:**
  - **Table duration display:** When `session.status === "COMPLETED" && session.actualHours != null && session.actualHours !== session.hours`, render `${session.startTime} – ${session.endTime} (${session.hours} giờ đặt / ${session.actualHours} giờ học)`; otherwise render `${session.startTime} – ${session.endTime} (${session.hours} giờ)`.
  - **Hoàn thành action:** Show **Hoàn thành** button on `CONFIRMED` rows (including future-date rows so `409` surfaces in `.banner.err`). Clicking opens a compact inline panel with `pointsUsed` (default `0`), `actualHours` (default `session.hours`), current student points, and submit/cancel (disabled while in flight). On success: show `.banner.ok` with `paidAmount` and `studentPoints`, close panel, and refresh both sessions (`refreshList(filters)`) and students (`fetchStudents()`).
  - **Report card:** Add a compact **Báo cáo buổi học** `.card` with `from` (`date`), `to` (`date`), **Xem báo cáo** button, displaying `Số buổi hoàn thành`, `Số buổi huỷ`, `Tỷ lệ huỷ`, and `Doanh thu`.

---

## 6. Key Verification Criteria

| Case | Input / Condition | Expected Result |
|---|---|---|
| Complete without points | `CONFIRMED` session on/before `TODAY`, `{}` | `200`, `paidAmount = price + extensionFee`, `pointsEarned = floor(paidAmount / 10000)` |
| Max 30% points boundary | Total `418000`: `pointsUsed = 125` vs `126` | `125` → `200`; `126` → `409` |
| Shortened session (`#1`) | `#1` (`09:00–11:00`, `400000`), `actualHours = 1`, `pointsUsed = 20` | `200`, `adjustedTotal = 200000`, `paidAmount = 180000`, `pointsEarned = 18`, `studentPoints = 118`, weekly hours = `1` |
| Shortened cap rejection (`#1`) | Fresh `#1`, `actualHours = 1`, `pointsUsed = 61` | `409` (exceeds 30% of `200000` = `60`) |
| Invalid inputs | `pointsUsed: -1` / `"5"` / `1.5`; `actualHours: 0` / `3` on `2h` session | `400 { "error": "..." }` |
| State / date / missing | Non-`CONFIRMED` or `sessionDate > TODAY`; missing ID | `409` / `404` |
| Report & half-up rounding | `1` cancelled, `7` completed; `0` sessions; `from > to` | `13%` (`200`), `0%` (`200`), `400` |
