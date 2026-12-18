# Implementation Plan — SPEC-02 (Session Extensions & History)

**Specification:** `docs/specs/SPEC-02.md`  
**Scope:** Backend + Frontend changes for Assignment Section 4.2 only (no `SPEC-03` features).

---

## Step 1: Persistence & DTO (`SessionExtension`, Repository, Request DTO)
**Files:**
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/model/SessionExtension.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/repository/SessionExtensionRepository.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/dto/ExtendSessionRequest.java`

**Tasks:**
1. Create `SessionExtension` entity mapped to `session_extensions` (`id`, `sessionId`, `oldEndTime`, `newEndTime`, `extraHours`, `fee`, `createdDate`). Keep `database/init.sql` unmodified (`ddl-auto=update` creates the table).
2. Create `SessionExtensionRepository` with `findBySessionIdOrderByIdAsc(Long sessionId)`.
3. Create `ExtendSessionRequest` with `JsonNode extraHours` to support strict JSON integer checking.

**Verification:**
- Classes compile cleanly in Step 2.

---

## Step 2: Backend Service & Endpoints (`extendSession` + `getExtensionHistory`)
**Files:**
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/service/SessionService.java`
- `tutorhub-sessions/backend/src/main/java/com/tutorhub/controller/SessionController.java`

**Tasks:**
1. Inject `SessionExtensionRepository` into `SessionService` (keeping a 4-arg constructor delegate if helpful or updating `SessionServiceSpec01Test` constructor call if changed).
2. Add `sessionHoursForQuota(TutoringSession)` helper inside `bookedHoursInWeek` so weekly-hour checks stay directly compatible with `SPEC-03`.
3. Implement `@Transactional extendSession(Long sessionId, ExtendSessionRequest request)`:
   - Strictly validate `extraHours` (`1` or `2` JSON integer only → `400`).
   - Check session exists (`404`), status `PENDING`/`CONFIRMED` (`409`), `sessionDate >= TODAY` (`409`), `extensionCount < 2` (`409`), `newEndTime <= 21:00` (`409`), and weekly limit (`409`).
   - Compute per-hour fee (`100%` before `18:00`, `150%` from `18:00`), update `sessions` (`hours`, `extensionCount`, `extensionFee`), save `SessionExtension` (`createdDate = getToday()`), and return `{ session, fee, history }`.
4. Implement `getExtensionHistory(Long sessionId)` (`404` if session missing, else ordered list).
5. Wire `POST /api/sessions/{id}/extend` and `GET /api/sessions/{id}/extensions` in `SessionController`.

**Verification:**
- Run `.\gradlew.bat test --no-daemon`: `SessionServiceSpec01Test`, `SessionControllerSpec01Test`, `SessionServiceSpec02Test`, and `SessionControllerSpec02Test` all pass.
- Live `curl.exe` verification against fresh `database/init.sql` (including `#8` `+2h` split fee `450000`, `21:00` boundary, `#7` max count `409`, `#20` after `21:00` `409`, `#5` weekly limit `409`, invalid `extraHours` `400`, and `GET .../extensions` persistence).

---

## Step 3: Frontend API Client & React UI
**Files:**
- `tutorhub-sessions/frontend/src/api/sessionsApi.js`
- `tutorhub-sessions/frontend/src/App.jsx`

**Tasks:**
1. Add `extendSession(sessionId, extraHours)` and `fetchSessionExtensions(sessionId)` to `sessionsApi.js`.
2. Update `App.jsx`:
   - Add **Thêm giờ** button on `PENDING` and `CONFIRMED` rows and **Lịch sử** button on every row.
   - Add a compact inline extend panel (`1 giờ` / `2 giờ`, submit/cancel, in-flight disable).
   - Add an extension history viewer showing fetched records (or an empty-history message when `history` is `[]`).
   - On successful extension, update an open history panel if viewing that session, show `.banner.ok` with ID and fee, and call `refreshList(filters)` preserving both active filters.

**Verification:**
- Run `npm run build` in `tutorhub-sessions/frontend` (0 errors).
- Browser/live smoke check: extend a session, view history, reload page and confirm persisted hours/fee/history, verify `409` error banner on `#7`/`#20`/`#5`, and verify 0 red console errors.
