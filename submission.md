# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 08
- **Họ và tên:** (Điền họ và tên)
- **Lớp:** (Điền lớp, VD: HN-KS24-CNTT4)
- **Link repository GitHub:** https://github.com/duydoan169/HN-KS24-CNTT4_AIDD_Hackathon01_De08
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java `17.0.21.1+2-LTS` (Microsoft OpenJDK), Node.js `v22.18.0`

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp buổi học bị rút ngắn do gia sư (mục 4.3):

```text
- Đặc tả (Specifications):
  - docs/specs/SPEC-01.md (Mục 4.1: Sửa thứ tự danh sách, lọc theo studentId, xác nhận buổi)
  - docs/specs/SPEC-02.md (Mục 4.2: Thêm giờ, bảng session_extensions, tính phí theo khung giờ, lịch sử)
  - docs/specs/SPEC-03.md (Mục 4.3: Hoàn thành buổi, điểm thưởng, buổi bị rút ngắn, báo cáo)
- Kế hoạch triển khai (Plans):
  - docs/plans/PLAN-01.md
  - docs/plans/PLAN-02.md
  - docs/plans/PLAN-03.md
- Quy tắc tự quyết định cho trường hợp buổi học bị rút ngắn do gia sư (mục 4.3):
  - Tệp: docs/specs/SPEC-03.md
  - Mục: "3. Unresolved Rule Decision: Tutor-Shortened Sessions" và chi tiết tính tiền/điểm/hạn mức tuần tại Mục "4.1" và "4.2".
  - Tóm tắt quyết định: Nhập trường tùy chọn actualHours (số nguyên từ 1 đến hours, mặc định = hours) ngay trong biểu mẫu/API Hoàn thành buổi (POST /api/sessions/{id}/complete), lưu vào cột sessions.actual_hours (giữ nguyên hours, endTime, price, extension_fee). Tính lại tổng tiền theo số giờ thực học (giờ đặt ban đầu tính 100% giá giờ; giờ thêm thực học giữ nguyên quy tắc 100% trước 18:00 và 150% từ 18:00 trở đi; giờ chưa học không tính tiền). Trần dùng điểm 30% và điểm cộng pointsEarned tính trên số tiền thực tế sau điều chỉnh. Khi buổi đã COMPLETED, hạn mức giờ/tuần tính theo actualHours (hoặc hours nếu actual_hours là NULL).
- Quy ước dự án: Hiện chưa có tệp quy ước riêng (VD: AGENTS.md / CONVENTIONS.md) trong repository; cần bổ sung thủ công nếu yêu cầu chấm riêng tệp quy ước.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo học viên, xác nhận buổi)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: thứ tự các buổi ngày `2026-12-23`, lọc học viên 3, `studentId` sai, học viên không tồn tại, xác nhận buổi đã qua, xác nhận buổi không tồn tại).

```shell
# 1. Kiểm thử Backend (18/18 passed: 14 trong SessionServiceSpec01Test + 4 trong SessionControllerSpec01Test) và build Frontend
cd tutorhub-sessions/backend && .\gradlew.bat test --no-daemon
cd ../frontend && npm run build

# 2. Chạy thật trên MySQL đã nạp database/init.sql và Backend bootRun
curl.exe -s "http://localhost:8080/api/sessions"
curl.exe -s "http://localhost:8080/api/sessions?studentId=3"
curl.exe -s "http://localhost:8080/api/sessions?status=CONFIRMED&studentId=1"
curl.exe -s "http://localhost:8080/api/sessions?studentId=0"
curl.exe -s "http://localhost:8080/api/sessions?studentId=-1"
curl.exe -s "http://localhost:8080/api/sessions?studentId=%20"
curl.exe -s "http://localhost:8080/api/sessions?studentId=abc"
curl.exe -s "http://localhost:8080/api/sessions?studentId=99999999999999999999"
curl.exe -s "http://localhost:8080/api/sessions?studentId=999"
curl.exe -s -X POST "http://localhost:8080/api/sessions/2/confirm"
curl.exe -s -X POST "http://localhost:8080/api/sessions/1/confirm"
curl.exe -s -X POST "http://localhost:8080/api/sessions/19/confirm"
curl.exe -s -X POST "http://localhost:8080/api/sessions/999/confirm"
curl.exe -s -X POST "http://localhost:8080/api/sessions/abc/confirm"
```

```text
- Unit & MockMvc tests: 18/18 passed (SessionServiceSpec01Test: 14/14, SessionControllerSpec01Test: 4/4). Frontend build: thành công (32 modules).
- GET /api/sessions -> HTTP 200: Ngày 2026-12-23 xếp đúng thứ tự #1 (09:00), #3 (09:00), #2 (18:00) (date DESC, startTime ASC, id ASC).
- GET /api/sessions?studentId=3 -> HTTP 200: Chỉ trả về 5 buổi của học viên 3 (#7, #3, #11, #19, #15) theo đúng thứ tự.
- GET /api/sessions?status=CONFIRMED&studentId=1 -> HTTP 200: Trả về 2 buổi CONFIRMED của học viên 1 (#5 ngày 2026-12-26, #1 ngày 2026-12-23).
- GET /api/sessions?studentId=0 | -1 | %20 | abc | 99999999999999999999 -> HTTP 400: {"error":"studentId must be a positive whole number"}.
- GET /api/sessions?studentId=999 -> HTTP 404: {"error":"Student not found"}.
- POST /api/sessions/2/confirm -> HTTP 200: {"session":{"id":2,...,"sessionDate":"2026-12-23","status":"CONFIRMED",...}}.
- POST /api/sessions/1/confirm -> HTTP 409: {"error":"Only PENDING sessions can be confirmed"}.
- POST /api/sessions/19/confirm -> HTTP 409: {"error":"Cannot confirm a session in the past"}.
- POST /api/sessions/999/confirm -> HTTP 404: {"error":"Session not found"}.
- POST /api/sessions/abc/confirm -> HTTP 400: {"error":"Invalid value for parameter 'id'"}.
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Thêm giờ và lịch sử)

Ghi các ca: giờ thêm trước 18:00, giờ thêm vắt qua mốc 18:00, buổi dài hơn 3 giờ sau khi thêm, kết thúc đúng 21:00, kết thúc sau 21:00, vượt hạn mức giờ/tuần, thêm giờ lần 3, số giờ thêm sai, buổi đã qua, xem lịch sử.

```shell
# 1. Kiểm thử Backend (26/26 passed: bao gồm 5 ca SessionServiceSpec02Test + 3 ca SessionControllerSpec02Test) và build Frontend
cd tutorhub-sessions/backend && .\gradlew.bat test --no-daemon
cd ../frontend && npm run build

# 2. Chạy thật trên MySQL đã nạp lại database/init.sql và Backend bootRun
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"extraHours\":2}" "http://localhost:8080/api/sessions/8/extend"
curl.exe -s "http://localhost:8080/api/sessions/8/extensions"
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"extraHours\":1}" "http://localhost:8080/api/sessions/11/extend"
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"extraHours\":1}" "http://localhost:8080/api/sessions/9/extend"
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"extraHours\":0}" "http://localhost:8080/api/sessions/8/extend"
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"extraHours\":\"1\"}" "http://localhost:8080/api/sessions/8/extend"
```

```text
- Unit & MockMvc tests: 26/26 passed (SessionServiceSpec01Test: 14, SessionControllerSpec01Test: 4, SessionServiceSpec02Test: 5, SessionControllerSpec02Test: 3). Frontend build: thành công (32 modules).
- Kết quả chạy thật qua API (trên dữ liệu gốc init.sql):
  - POST /api/sessions/8/extend {"extraHours":2} (15:00-17:00, giá 180.000/h, vắt qua mốc 18:00 và tổng 4 giờ > 3 giờ) -> HTTP 200:
    fee=450000 (180000 + 270000), hours=4, endTime="19:00", extensionCount=1, extensionFee=450000, history có 1 bản ghi (oldEndTime="17:00", newEndTime="19:00", extraHours=2, fee=450000, createdDate="2026-12-23").
  - GET /api/sessions/8/extensions -> HTTP 200: Trả về đúng bản ghi lịch sử đã lưu trong MySQL (bảng session_extensions).
  - POST /api/sessions/11/extend {"extraHours":1} (COMPLETED) -> HTTP 409: {"error":"Only PENDING or CONFIRMED sessions can be extended"}.
  - POST /api/sessions/9/extend {"extraHours":1} (CANCELLED) -> HTTP 409: {"error":"Only PENDING or CONFIRMED sessions can be extended"}.
  - POST /api/sessions/8/extend {"extraHours":0} và {"extraHours":"1"} -> HTTP 400: {"error":"extraHours must be 1 or 2"}.
- Các ca biên khác đã được kiểm chứng bằng unit test trong SessionServiceSpec02Test (chưa chạy lại qua curl.exe trực tiếp):
  - Kết thúc đúng 21:00 trong ngày TODAY (19:00-20:00 + 1h, giá 150%) -> hợp lệ; kết thúc sau 21:00 (#20: 20:00-21:00 + 1h) -> 409.
  - Thêm giờ lần 3 (#7 đã extensionCount=2) -> 409; buổi đã qua ngày (#19: 2026-12-20) -> 409; vượt hạn mức giờ/tuần (#5 đã đủ 6/6 giờ) -> 409; missing session #999 khi xem lịch sử -> 404.
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Hoàn thành buổi, điểm thưởng và báo cáo)

Ghi các ca: hoàn thành không dùng điểm, dùng điểm, dùng đúng mức tối đa, dùng quá 30%, dùng quá số điểm đang có, số điểm sai, buổi chưa tới ngày, buổi rút ngắn do gia sư (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
# 1. Kiểm thử Backend (34/34 passed: bao gồm 6 ca SessionServiceSpec03Test + 2 ca SessionControllerSpec03Test) và build Frontend
cd tutorhub-sessions/backend && .\gradlew.bat test --no-daemon
cd ../frontend && npm run build

# 2. Chạy thật trên MySQL đã nạp lại database/init.sql và Backend bootRun
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"pointsUsed\":40}" "http://localhost:8080/api/sessions/10/complete"
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"pointsUsed\":20,\"actualHours\":1}" "http://localhost:8080/api/sessions/1/complete"
curl.exe -s "http://localhost:8080/api/reports/sessions?from=2026-12-15&to=2026-12-21"
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"pointsUsed\":-1}" "http://localhost:8080/api/sessions/1/complete"
curl.exe -s -X POST -H "Content-Type: application/json" -d "{\"actualHours\":3}" "http://localhost:8080/api/sessions/5/complete"
curl.exe -s "http://localhost:8080/api/reports/sessions?from=2026-12-25&to=2026-12-20"
```

```text
- Unit & MockMvc tests: 34/34 passed (SessionServiceSpec01Test: 14, SessionControllerSpec01Test: 4, SessionServiceSpec02Test: 5, SessionControllerSpec02Test: 3, SessionServiceSpec03Test: 6, SessionControllerSpec03Test: 2). Frontend build: thành công (32 modules).
- Kết quả chạy thật qua API (trên dữ liệu gốc init.sql):
  - Hoàn thành buổi #10 (dùng 40 điểm): POST /api/sessions/10/complete {"pointsUsed":40} -> HTTP 200:
    status="COMPLETED", actualHours=2, paidAmount=460000, pointsEarned=46, completedDate="2026-12-23", studentPoints=46 (40 - 40 + 46).
  - Hoàn thành buổi rút ngắn #1 (09:00-11:00, 400.000, actualHours=1, pointsUsed=20): POST /api/sessions/1/complete {"pointsUsed":20,"actualHours":1} -> HTTP 200:
    hours=2, endTime="11:00", actualHours=1, paidAmount=180000 (200.000 - 20.000), pointsEarned=18, completedDate="2026-12-23", studentPoints=118 (120 - 20 + 18).
  - Báo cáo khoảng ngày 2026-12-15 đến 2026-12-21: GET /api/reports/sessions?from=2026-12-15&to=2026-12-21 -> HTTP 200:
    {"from":"2026-12-15","to":"2026-12-21","completedCount":5,"cancelledCount":2,"cancellationRate":29,"revenue":2030000} (200 / 7 = 28.57 -> làm tròn 29%).
  - Số điểm sai (pointsUsed=-1) -> HTTP 400: {"error":"pointsUsed must be a whole number >= 0"}.
  - Số giờ thực học vượt booked hours (actualHours=3 cho buổi #5 dài 2h) -> HTTP 400: {"error":"actualHours must be a whole number between 1 and session hours"}.
  - Báo cáo sai tham số (from > to: 2026-12-25 > 2026-12-20) -> HTTP 400: {"error":"from date must not be after to date"}.
- Các ca biên khác đã được kiểm chứng trong SessionServiceSpec03Test (chưa chạy lại qua curl.exe trực tiếp):
  - Hoàn thành không dùng điểm, dùng đúng trần 30% (125/418.000 -> 200), vượt trần 30% (126/418.000 -> 409; hoặc buổi #1 rút ngắn còn 200.000 dùng 61 điểm -> 409), buổi chưa tới ngày (#5 ngày 2026-12-26) -> 409, sai trạng thái -> 409, hoàn trả giờ dư vào hạn mức tuần khi buổi rút ngắn đã COMPLETED.
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `SessionService.calculateExtraHoursFee` (dòng 224 trong `sample-agent.diff`): `fee += hourlyRate * (ratePercentFor(hourStart) / 100);` | Chia số nguyên `ratePercentFor(hourStart) / 100` làm `150 / 100` bị cắt phần thập phân thành `1` thay vì `1.5`, nên mọi giờ thêm từ `18:00` trở đi bị tính 100% thay vì 150%. VD với dữ liệu mẫu: buổi `#8` (`15:00–17:00`, giá giờ `180.000`) thêm `2` giờ (`17:00` và `18:00`) chỉ tính `180.000 * 1 + 180.000 * 1 = 360.000` thay vì `180.000 + 270.000 = 450.000`. | Nhân trước rồi mới chia nguyên: `fee += (hourlyRate * ratePercentFor(hourStart)) / 100;` |
| 2 | `SessionService.confirmSession` (dòng 288–295 trong `sample-agent.diff`): chỉ kiểm tra `session.getSessionDate().isBefore(getToday())` mà không kiểm tra `session.getStatus() != SessionStatus.PENDING` | Cho phép xác nhận lại các buổi không ở trạng thái `PENDING` (kể cả `CONFIRMED`, `COMPLETED`, `CANCELLED`) miễn ngày học `>= TODAY`. VD với dữ liệu mẫu: gọi `POST /api/sessions/9/confirm` (buổi `#9` ngày `2026-12-25 >= 2026-12-23`, trạng thái `CANCELLED`) hoặc `#1` (`CONFIRMED`) không trả `409` mà trả `200` và đổi ngược `#9` từ `CANCELLED` thành `CONFIRMED`. | Bổ sung kiểm tra trạng thái trước khi lưu: `if (session.getStatus() != SessionStatus.PENDING) { throw new ApiException(HttpStatus.CONFLICT, "Only PENDING sessions can be confirmed"); }` |
| 3 | `SessionService.extendSession` (dòng 315 trong `sample-agent.diff`): `if (!newEndTime.isBefore(CLOSING_TIME)) { throw new ApiException(HttpStatus.CONFLICT, "The session must end by 21:00"); }` | Dùng `!newEndTime.isBefore(21:00)` tức là chặn cả trường hợp kết thúc đúng `21:00` (`21:00` không trước `21:00`). VD với dữ liệu mẫu: buổi `#6` (`19:00–20:00`, `2026-12-24`, `CONFIRMED`) hoặc `#2` (`18:00–20:00`, `2026-12-23`, `PENDING`) khi thêm `1` giờ để kết thúc đúng `21:00` bị từ chối nhầm với lỗi `409` thay vì thành công. | Chỉ chặn khi giờ kết thúc vượt quá `21:00`: `if (newEndTime.isAfter(CLOSING_TIME))` (hoặc `if (oldEndTime.getHour() + extraHours > CLOSING_TIME.getHour())`). |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
$ git log --oneline
a503dcf feat: thêm chức năng hoàn thành buổi học và báo cáo
b921431 feat: thêm chức năng gia hạn buổi học và xem lịch sử
bd7337a feat: thêm lọc buổi học và xác nhận buổi học
65b49c8 init

$ git diff --stat 65b49c8 HEAD
 ASSIGNMENT.md                                      | 420 +++++++++++++++++++++
 docs/plans/PLAN-01.md                              |  72 ++++
 docs/plans/PLAN-02.md                              |  60 +++
 docs/plans/PLAN-03.md                              |  63 ++++
 docs/specs/SPEC-01.md                              | 133 +++++++
 docs/specs/SPEC-02.md                              | 121 ++++++
 docs/specs/SPEC-03.md                              | 136 +++++++
 tutorhub-sessions/.gitignore                       |   1 +
 .../com/tutorhub/controller/SessionController.java |  44 ++-
 .../com/tutorhub/dto/CompleteSessionRequest.java   |  14 +
 .../com/tutorhub/dto/ExtendSessionRequest.java     |  10 +
 .../tutorhub/exception/GlobalExceptionHandler.java |   8 +
 .../java/com/tutorhub/model/SessionExtension.java  |  55 +++
 .../java/com/tutorhub/model/TutoringSession.java   |   6 +
 .../repository/SessionExtensionRepository.java     |   9 +
 .../repository/TutoringSessionRepository.java      |   4 +-
 .../java/com/tutorhub/service/SessionService.java  | 285 +++++++++++++-
 .../controller/SessionControllerSpec01Test.java    |  98 +++++
 .../controller/SessionControllerSpec02Test.java    | 106 ++++++
 .../controller/SessionControllerSpec03Test.java    |  94 +++++
 .../tutorhub/service/SessionServiceSpec01Test.java | 173 +++++++++
 .../tutorhub/service/SessionServiceSpec02Test.java | 221 +++++++++++
 .../tutorhub/service/SessionServiceSpec03Test.java | 264 +++++++++++++
 tutorhub-sessions/frontend/src/App.jsx             | 299 ++++++++++++++-
 tutorhub-sessions/frontend/src/api/sessionsApi.js  |  42 ++-
 25 files changed, 2724 insertions(+), 14 deletions(-)

$ git status
On branch main
Your branch is up to date with 'origin/main'.

nothing to commit, working tree clean

$ npm run build (trong tutorhub-sessions/frontend)
> tutorhub-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-D5ARogeF.css    0.97 kB │ gzip:  0.47 kB
dist/assets/index-DT9aPAyJ.js   153.10 kB │ gzip: 48.84 kB
✓ built in 833ms

Nhận xét phạm vi sửa: Các thay đổi mã nguồn chỉ nằm trong phạm vi Backend (controller, dto, model, repository, service, exception, test), Frontend (src/App.jsx, src/api/sessionsApi.js) và tài liệu đặc tả/kế hoạch (docs/); không sửa database/init.sql hay sample-agent.diff và không commit .env, backend/build/, backend/.gradle/, frontend/node_modules/. (Lưu ý: ASSIGNMENT.md và dòng ignore tương ứng trong tutorhub-sessions/.gitignore đã được đưa vào commit bd7337a; sau khi điền submission.md cần commit bổ sung tệp submission.md.)
```