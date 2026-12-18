ĐÁNH GIÁ CHẤT LƯỢNG KỸ NĂNG 
AI-DRIVEN SOFTWARE DEVELOPMENT 
HACKATHON 01 
[Đề bài số 08] 
THỜI GIAN: 150 phút 
************ 
Yêu cầu chung 
• Làm bài cá nhân trên Windows hoặc macOS. 
• Công cụ: Java 17, MySQL 8, Node.js 18+, Antigravity IDE, Git, trình duyệt 
web, tài khoản GitHub. Không cần cài Gradle: dùng gradlew có sẵn trong 
backend/ (lần chạy đầu cần Internet để tải Gradle và thư viện). 
• Mức AI: AI-2. Được dùng Antigravity IDE để làm bài. Bạn tự chọn cách viết quy 
ước, đặc tả, kế hoạch và cách giao việc cho agent, miễn đạt đủ yêu cầu và tiêu chí 
chấm bên dưới. Được dùng Phụ lục 1 và Phụ lục 2. Không sao chép bài của người 
khác. 
• Tạo repository trên GitHub cá nhân theo cú pháp [Tên Lớp]_AIDD_Hackathon01 
(VD: HN-KS26-CNTT1_AIDD_Hackathon01). 
• Nộp bài: đẩy toàn bộ mã nguồn và submission.md lên repository, sau đó nộp link 
repository GitHub vào bài thi trên hệ thống thi. 
• Tệp .env chứa mật khẩu MySQL của bạn: sửa dòng DB_PASSWORD trong .env cho 
đúng máy của bạn. Không đưa tệp .env lên GitHub. 
1. Bối cảnh 
Trung tâm gia sư TutorHub dùng ứng dụng nội bộ tutorhub-sessions để quản lý 
các buổi học thuê gia sư theo giờ: mỗi buổi là một học viên học với một gia sư trong 
một ngày. Ứng dụng gồm Backend Java 17 + Spring Boot 3 + MySQL (cổng 8080) 
và Frontend React + Vite (cổng 5173). 
Ứng dụng mới làm xong phần xem danh sách gia sư, học viên, xem và lọc buổi học, đặt 
buổi. Nhân viên trung tâm đã báo một số lỗi. Bạn tiếp nhận dự án và dùng agent trong 
Antigravity IDE để sửa lỗi và làm tiếp các chức năng còn thiếu. 
2. Mục tiêu 
• Viết quy ước dự án, đặc tả và kế hoạch trước khi giao việc cho agent. 
• Giao việc cho agent theo từng bước nhỏ, tự kiểm chứng kết quả bằng cách chạy 
thật. 
• Sửa lỗi có sẵn và hoàn thành 3 nhóm chức năng nghiệp vụ trên cả Backend, 
MySQL và giao diện React. 
• Tự quyết định một quy tắc nghiệp vụ mà đề chưa quy định, ghi vào đặc tả và làm 
đúng như đã ghi. 
• Đọc một đoạn mã do agent sinh ra và chỉ ra lỗi trước khi đưa vào dự án. 
• Giữ kho mã sạch: commit theo tiến độ, không đưa bí mật hay thư mục build lên 
GitHub. 
3. Tài liệu phát kèm 
Tải tài nguyên của đề (tệp starter-kit.zip) tại link sau, bấm vào là tải về: 
https://drive.google.com/uc?export=download&id=1R3DeXnLk8FxwQHiEmUofRxU
Bl_g1JLCF 
Giải nén starter-kit.zip, bạn có: 
starter-kit/ 
├── submission.md         
phiếu nộp bài, ghi bằng chứng 
├── sample-agent.diff     
mã agent sinh ra (mục 4.4, không sửa) 
└── tutorhub-sessions/ 
├── .env              
kết nối MySQL của bạn (không commit) 
├── .env.example 
├── .gitignore 
├── database/init.sql tạo lại CSDL, nạp 6 gia sư, 4 học viên, 22 buổi 
├── backend/          
Spring Boot, chạy bằng gradlew 
└── frontend/         
React + Vite 
Đã có sẵn: 
• GET /api/tutors: danh sách gia sư. GET /api/students: danh sách học viên, 
gồm hạn mức giờ mỗi tuần weeklyHourLimit và điểm thưởng points. 
• GET /api/sessions: danh sách buổi học, lọc theo status. Danh sách phải xếp 
theo ngày học giảm dần (ngày mới nhất ở trên); cùng ngày thì theo giờ bắt đầu 
tăng dần; cùng ngày, cùng giờ thì theo id tăng dần. 
• POST /api/sessions: đặt buổi (kiểm tra dữ liệu, tính price, chặn gia sư hoặc 
học viên đã có buổi trong ngày, chặn vượt hạn mức giờ mỗi tuần). Buổi mới có 
trạng thái PENDING. 
• Giao diện React: bảng danh sách, ô chọn trạng thái, biểu mẫu đặt buổi. 
• Bảng sessions đã có đủ cột: extension_count, extension_fee, points_used, 
paid_amount, points_earned, completed_date. Bảng lưu lịch sử thêm giờ do 
bạn tự thiết kế. 
Quy ước nền của hệ thống: 
• Ngày hiện tại của hệ thống là TODAY = 2026-12-23, thứ Tư (đọc từ 
TUTORHUB_TODAY trong .env). Không sửa giá trị này. 
• Trạng thái buổi: PENDING (chờ gia sư xác nhận), CONFIRMED (gia sư đã xác 
nhận), COMPLETED (đã học xong), CANCELLED (đã huỷ). 
• Giờ học: trung tâm mở từ 08:00 đến 21:00. Giờ bắt đầu là giờ tròn (phút 00). Mỗi 
buổi đặt từ 1 đến 3 giờ. Giờ kết thúc = giờ bắt đầu + số giờ hours. Buổi phải kết 
thúc không muộn hơn 21:00 (kết thúc đúng 21:00 được). 
• Giá buổi price = số giờ đặt × giá giờ của gia sư. Khi thêm giờ, price giữ 
nguyên; phí thêm giờ cộng vào extensionFee. 
• Mỗi gia sư dạy tối đa 1 buổi mỗi ngày. Mỗi học viên học tối đa 1 buổi mỗi ngày. 
• Hạn mức giờ mỗi tuần: tổng số giờ các buổi của một học viên trong một tuần 
không được vượt weeklyHourLimit của học viên đó. Tuần tính từ thứ Hai đến 
Chủ nhật (VD ngày 2026-12-23 thuộc tuần 2026-12-21 đến 2026-12-27). 
• Buổi CANCELLED không tính vào bất kỳ kiểm tra nào ở trên. Buổi PENDING, 
CONFIRMED, COMPLETED đều được tính. 
• Tiền là số nguyên VND. Điểm thưởng là số nguyên, khi dùng thì 1 điểm = 1.000 
đồng. 
• Lỗi trả về dạng { "error": "..." } với mã 400 (dữ liệu sai), 404 (không tìm 
thấy), 409 (vi phạm trạng thái hoặc quy tắc). 
• Mọi tên tệp, lớp, biến, hàm, bảng, cột mới đặt bằng tiếng Anh có nghĩa. 
Gia sư trong init.sql (tiền tính bằng VND): 
ID 
1 
Gia sư 
Nguyen Thanh Tam 
Môn 
Giá giờ 
MATH 
2 
Tran Bao Ngoc 
200.000 
MATH 
3 
Le Hoang Phuc 
160.000 
ENGLISH 
4 
Ta Minh Quan 
180.000 
ENGLISH 
5 
Vu Duc Minh 
150.000 
CODING 
6 
Do Khanh Linh 
250.000 
CODING 
Học viên trong init.sql: 
ID 
Học viên 
220.000 
Hạn mức giờ/tuần 
Điểm thưởng 
1 
Nguyen Gia Huy 
6 
2 
Tran Minh Chau 
120 
8 
3 
Le Bao Anh 
40 
6 
4 
Pham Quoc Khanh 
0 
10 
Buổi học trong init.sql: 
300 
 
 
Mỗi lần chạy init.sql sẽ xoá toàn bộ CSDL tutorhub_db (kể cả bảng bạn tự tạo) rồi nạp lại dữ liệu 
này. Dừng Backend trước khi chạy, chạy xong thì bật lại Backend. 
ID Gia sư Học 
viên 
Ngày học Giờ học Giá buổi Trạng thái Ghi 
chú 
1 1 1 2026-12-23 09:00–11:00 400.000 CONFIRMED  
2 3 2 2026-12-23 18:00–20:00 360.000 PENDING  
3 5 3 2026-12-23 09:00–10:00 250.000 PENDING  
4 2 4 2026-12-24 14:00–16:00 320.000 PENDING  
5 4 1 2026-12-26 17:00–19:00 300.000 CONFIRMED  
6 6 2 2026-12-24 19:00–20:00 220.000 CONFIRMED  
7 1 3 2026-12-28 10:00–13:00 200.000 PENDING (1) 
8 3 4 2026-12-27 15:00–17:00 360.000 CONFIRMED  
9 2 1 2026-12-25 08:00–10:00 320.000 CANCELLED  
10 5 2 2026-12-22 18:00–20:00 500.000 CONFIRMED  
11 4 3 2026-12-21 16:00–18:00 300.000 COMPLETED (2) 
12 6 4 2026-12-19 09:00–12:00 660.000 COMPLETED (3) 
13 1 2 2026-12-18 19:00–21:00 200.000 COMPLETED (4) 
14 3 1 2026-12-17 17:00–19:00 360.000 CANCELLED  
15 2 3 2026-12-16 14:00–16:00 320.000 COMPLETED (5) 
16 5 4 2026-12-15 10:00–12:00 500.000 CANCELLED  
17 6 1 2026-12-12 15:00–17:00 440.000 COMPLETED (6) 
18 4 2 2026-12-29 09:00–11:00 300.000 PENDING  
19 3 3 2026-12-20 18:00–19:00 180.000 PENDING  
20 1 4 2026-12-30 20:00–21:00 200.000 PENDING  
21 5 1 2026-12-24 10:00–12:00 500.000 PENDING  
22 2 2 2026-12-21 19:00–21:00 320.000 COMPLETED (7) 
 
Ghi chú: Bảng in theo id; ứng dụng phải hiện theo thứ tự ở mục 3. Buổi COMPLETED có ngày hoàn thành 
bằng ngày học. (1) đặt 10:00–11:00, đã thêm giờ 2 lần, tổng phí thêm giờ 400.000. (2) dùng 0 điểm, 
thực trả 300.000, được 30 điểm. (3) dùng 50 điểm, thực trả 610.000, được 61 điểm. (4) đặt 19:00
20:00, đã thêm giờ 1 lần, phí thêm giờ 300.000; dùng 0 điểm, thực trả 500.000, được 50 điểm. (5) dùng 
0 điểm, thực trả 320.000, được 32 điểm. (6) dùng 0 điểm, thực trả 440.000, được 44 điểm. (7) dùng 20 
điểm, thực trả 300.000, được 30 điểm. 
4. Yêu cầu nghiệp vụ 
Bạn tự thiết kế đường dẫn API, bảng lịch sử và giao diện. Làm cả Backend, MySQL và 
React cho từng mục. Không làm hỏng các chức năng đã có sẵn. 
Cách chấm phần sản phẩm: giảng viên chạy mã của bạn trên một bộ dữ liệu khác 
init.sql (cùng cấu trúc bảng, khác gia sư, học viên, ngày, giờ và số tiền). Mã chỉ đúng 
với dữ liệu mẫu (viết cứng id, ngày, giờ, số tiền) sẽ không được điểm ở ý đó. 
4.1. Sửa thứ tự danh sách, lọc theo học viên và xác nhận buổi 
• Lỗi nhân viên báo: trong cùng một ngày, buổi muộn lại đứng trên buổi sớm. VD 
ngày 2026-12-23 đang hiện #2 (18:00), #3 (09:00), #1 (09:00); đúng phải là #1, #3, 
#2. Sửa để danh sách luôn đúng thứ tự ở mục 3 (ngày giảm dần, rồi giờ bắt đầu 
tăng dần, rồi id tăng dần), kể cả khi có lọc. 
• Lọc theo học viên studentId: chỉ trả các buổi của học viên đó, dùng được cùng 
lúc với lọc trạng thái. studentId không phải số nguyên dương → 400. Học viên 
không tồn tại → 404. Thêm ô chọn học viên trên giao diện. 
• Xác nhận buổi (gia sư nhận dạy): chuyển buổi từ PENDING sang CONFIRMED. – Chỉ xác nhận được buổi PENDING. Trạng thái khác → 409. Buổi không tồn tại 
→ 404. – Ngày học đã qua (sessionDate < TODAY) → 409. Buổi hôm nay vẫn xác 
nhận được. – Có nút Xác nhận trên giao diện. 
4.2. Thêm giờ cho buổi học có tính phí và lưu lịch sử 
• Đầu vào: số giờ thêm extraHours, là 1 hoặc 2. Giá trị khác (VD 0, 3, chữ) hoặc 
thiếu → 400. Giờ thêm nối tiếp ngay sau giờ kết thúc hiện tại. 
• Giới hạn 1–3 giờ chỉ áp dụng khi đặt buổi; sau khi thêm giờ, buổi có thể dài hơn 3 
giờ (chỉ bị chặn bởi 21:00 và hạn mức tuần). 
• Trạng thái: chỉ thêm giờ được cho buổi PENDING hoặc CONFIRMED. Buổi 
COMPLETED hoặc CANCELLED → 409. Buổi không tồn tại → 404. 
• Ngày học: buổi đã qua ngày học (sessionDate < TODAY) → 409. Buổi hôm nay 
vẫn thêm giờ được. 
• Số lần: mỗi buổi thêm giờ tối đa 2 lần. Thêm lần nữa → 409. 
• Giờ đóng cửa: giờ kết thúc mới sau 21:00 → 409. Kết thúc đúng 21:00 thì được. 
VD #20 (20:00–21:00) thêm 1 giờ → 409. 
• Hạn mức giờ mỗi tuần: tổng giờ của học viên trong tuần của buổi đó, tính cả giờ 
thêm, vượt weeklyHourLimit → 409. Bằng hạn mức thì được. VD học viên 1 
tuần này đã có 6 giờ (#1, #21, #5; #9 đã huỷ không tính), hạn mức 6: thêm 1 giờ 
cho #5 → 409. 
• Phí thêm giờ (tính riêng cho từng giờ thêm, theo giờ bắt đầu của giờ đó, trên giá 
giờ của gia sư): – Giờ bắt đầu trước 18:00: 100%. – Giờ bắt đầu từ 18:00 trở đi: 150%. – VD #8 (15:00–17:00, giá giờ 180.000) thêm 2 giờ: giờ 17:00 tính 100%, giờ 
18:00 tính 150% → phí = 180.000 + 270.000 = 450.000. 
• Khi thêm giờ thành công: – Tăng số giờ hours, tăng số lần thêm giờ, cộng phí vào extensionFee. 
– Lưu mỗi lần thêm giờ vào MySQL: giờ kết thúc cũ, giờ kết thúc mới, số giờ 
thêm, phí, ngày thực hiện. – Phản hồi gồm buổi đã cập nhật, fee của lần này và danh sách lịch sử history. 
• Có nút Thêm giờ và chỗ xem lịch sử thêm giờ của từng buổi trên giao diện. Tải lại 
trang, lịch sử vẫn còn. 
4.3. Hoàn thành buổi, dùng và tích điểm thưởng, báo cáo 
• Hoàn thành buổi: – Chỉ hoàn thành được buổi CONFIRMED. Trạng thái khác → 409. Buổi không tồn 
tại → 404. – Buổi chưa tới ngày học (sessionDate > TODAY) → 409. Buổi hôm nay hoặc 
đã qua thì được. – Số điểm dùng pointsUsed không bắt buộc, là số nguyên ≥ 0, không nhập → 0. 
Âm hoặc không phải số → 400. – Tổng tiền = price + extensionFee. – Trần dùng điểm: điểm chỉ trả được tối đa 30% tổng tiền. Số điểm tối đa = 
phần nguyên của (tổng tiền × 30% ÷ 1.000). VD tổng 418.000: 30% là 125.400 
→ tối đa 125 điểm. Dùng quá → 409. – Dùng nhiều hơn số điểm học viên đang có → 409. – Thực trả paidAmount = tổng tiền − pointsUsed × 1.000. – Điểm cộng pointsEarned = phần nguyên của (paidAmount ÷ 10.000). VD 
thực trả 287.000 → 28 điểm. – Điểm của học viên sau buổi = điểm cũ − pointsUsed + pointsEarned. – VD hoàn thành #10 (tổng 500.000, tối đa 150 điểm), học viên 2 dùng 40 điểm: 
thực trả 460.000, được 46 điểm, học viên 2 còn 40 − 40 + 46 = 46 điểm. – Lưu pointsUsed, paidAmount, pointsEarned, đổi trạng thái thành 
COMPLETED, ghi completed_date = TODAY, cập nhật điểm của học viên. – Phản hồi gồm buổi đã cập nhật và số điểm mới của học viên. – Sau khi COMPLETED, thêm giờ hoặc xác nhận buổi đó → 409. 
• Quy tắc bạn tự quyết: đề không quy định trường hợp buổi học bị rút ngắn do 
gia sư: gia sư dạy ít hơn số giờ đã đặt (VD #1 đặt 09:00–11:00 nhưng gia sư về lúc 
10:00). Trong đặc tả, ghi câu hỏi, quyết định của bạn (học viên trả bao nhiêu, điểm 
thưởng tính thế nào, nhân viên nhập thông tin này ở đâu), lý do và một ca kiểm. 
Mã phải chạy đúng như đặc tả đã ghi. 
• Báo cáo buổi học từ ngày from đến ngày to (gồm hai đầu; thiếu ngày, ngày sai 
hoặc from sau to → 400): 
– Tính các buổi có ngày học trong khoảng. Chỉ đếm buổi COMPLETED và 
CANCELLED. – Số buổi hoàn thành, số buổi huỷ, tỷ lệ huỷ = số buổi huỷ × 100 ÷ (số buổi hoàn 
thành + số buổi huỷ), làm tròn đến số nguyên (phần lẻ từ 0,5 làm tròn lên); 
không có buổi thì là 0. VD 1 buổi huỷ, 7 buổi hoàn thành: 100 ÷ 8 = 12,5 → 
13%. – Doanh thu = tổng paidAmount của các buổi COMPLETED đó. – Xem được báo cáo trên giao diện. 
4.4. Phản biện mã do agent sinh ra 
Mở sample-agent.diff (không sửa tệp này). Đây là đoạn mã một coding agent viết 
cho mục 4.1 và 4.2. Đoạn mã có đúng 3 lỗi làm sai quy tắc nghiệp vụ ở mục 3 và mục 
4. 
Ghi vào bảng ở mục 5 của submission.md, mỗi lỗi một dòng: đoạn mã lỗi, hậu quả khi 
chạy thật (nêu một ví dụ bằng dữ liệu mẫu), cách sửa đúng. 
4.5. Quy trình làm việc với AI và bàn giao 
• Trước khi giao việc cho agent: trong repository có tệp quy ước dự án cho agent 
(cụ thể, kiểm chứng được), tài liệu đặc tả nêu rõ trường hợp biên, phạm vi không 
làm và quy tắc bạn tự quyết ở mục 4.3, và kế hoạch chia việc thành từng bước có 
cách kiểm. 
• Bằng chứng chạy thật: ghi đầu vào và kết quả chạy thật vào submission.md, 
gồm ca thành công và ca lỗi của mục 4.1, 4.2, 4.3. Không chép lời báo cáo của 
agent thay cho kết quả chạy. 
• Git: commit đầu tiên là starter-kit chưa sửa. Sau đó có ít nhất 3 commit theo tiến 
độ. Ghi kết quả git diff --stat để cho thấy không sửa lan ra ngoài phạm vi. 
npm run build ở frontend/ chạy không lỗi. git status sạch. Không commit 
.env, backend/build/, backend/.gradle/, frontend/node_modules/. 
5. Thang điểm (100 điểm) 
STT 
Hạng mục 
Mô tả chi tiết 
Điểm 
A 
SẢN PHẨM 
(Backend + MySQL 
+ React) 
55 
1 
4.1. Thứ tự danh sách, 
lọc theo học viên và 
xác nhận buổi 
Danh sách đúng thứ tự ngày giảm, giờ tăng, id tăng, kể cả 
khi lọc trạng thái (2đ); lọc học viên đúng, kết hợp được với 
lọc trạng thái, studentId sai → 400, không tồn tại → 404 
(2đ); xác nhận buổi PENDING chưa qua ngày (2đ); chặn 
sai trạng thái, buổi đã qua → 409, không tồn tại → 404 
(2đ); ô chọn học viên và nút Xác nhận trên giao diện (2đ) 
10 
 
 
STT Hạng mục Mô tả chi tiết Điểm 
2 4.2. Thêm giờ và lịch 
sử 
Phí đúng khi giờ thêm trước 18:00, buổi được dài hơn 3 
giờ (3đ); phí đúng khi giờ thêm vắt qua mốc 18:00 và khi 
giờ thêm đều từ 18:00 (3đ); hạn mức giờ mỗi tuần: bằng 
hạn mức được, vượt → 409, không tính buổi đã huỷ và 
buổi tuần khác (3đ); chặn quá 2 lần → 409, kết thúc đúng 
21:00 được, sau 21:00 → 409 (3đ); chặn sai trạng thái, 
buổi đã qua → 409, không tồn tại → 404, số giờ thêm sai 
→ 400 (3đ); lịch sử lưu trong MySQL (1,5đ) và xem được 
trên giao diện (1,5đ) 
18 
3 4.3. Hoàn thành buổi, 
điểm thưởng và báo 
cáo 
Hoàn thành không dùng điểm: thực trả và điểm cộng đúng 
(2đ); dùng điểm: trừ tiền, điểm cộng tính trên tiền thực trả, 
cập nhật điểm học viên, kể cả dùng đúng mức tối đa (2đ); 
dùng quá 30% hoặc quá số điểm đang có → 409 (2đ); số 
điểm sai → 400, sai trạng thái, buổi chưa tới ngày → 409, 
không tồn tại → 404 (2đ); không thêm giờ, không xác 
nhận được sau COMPLETED (1đ); rút ngắn do gia sư: đặc 
tả ghi rõ câu hỏi, quyết định, lý do và mã chạy đúng như 
vậy (2đ); báo cáo đúng số buổi hoàn thành, số buổi huỷ, tỷ 
lệ huỷ (1,5đ) và doanh thu (1,5đ); tham số báo cáo sai → 
400 (1đ); báo cáo hiển thị trên giao diện (2đ) 
17 
4 Ghép nối và chạy Làm trọn các thao tác 4.1–4.3 trên giao diện, tải lại trang 
dữ liệu vẫn còn (4đ); npm run build không lỗi, không lỗi 
đỏ trên Console (2đ); chức năng có sẵn (đặt buổi, chặn gia 
sư đã có buổi trong ngày, lọc trạng thái) vẫn đúng (2đ); 
Backend chạy được bằng gradlew với init.sql gốc (2đ) 
10 
B PHẢN BIỆN MÃ 
AGENT 
 15 
5 4.4. Ba lỗi trong 
sample-agent.diff 
Mỗi lỗi 5đ: chỉ đúng đoạn mã lỗi (2đ) + hậu quả đúng, có 
ví dụ (1,5đ) + cách sửa đúng (1,5đ) 
15 
C QUY TRÌNH AI
DRIVEN, BẰNG 
CHỨNG, GIT 
 30 
6 Chuẩn bị trước khi 
giao việc 
Quy ước dự án cụ thể, kiểm chứng được (3đ); đặc tả có 
trường hợp biên và phạm vi không làm (4đ); kế hoạch chia 
bước, mỗi bước có cách kiểm (3đ) 
10 
7 Bằng chứng chạy thật Bằng chứng ca thành công và ca lỗi của 4.1 (3đ), 4.2 (3đ), 
4.3 (3đ); kết quả git diff --stat và nhận xét phạm vi 
sửa (3đ) 
12 
8 Git và an toàn kho mã Commit đầu là starter-kit chưa sửa, ≥ 3 commit theo tiến 
độ (4đ); git status sạch, không commit .env, thư mục 
build, node_modules (4đ) 
8 
 Tổng cộng  100 
 
Nguyên tắc chấm: 
• Ý từ 1 điểm trở lên chấm 3 mức: đạt đủ / 50% / không đạt. Ý 0,5 điểm: đạt hoặc 
không. 
• Chấm theo cách làm của sinh viên: tên API, tên bảng, tên tệp tài liệu, bố cục giao 
diện khác lời giải mẫu vẫn được điểm tối đa nếu đúng quy tắc nghiệp vụ. 
• Phần sản phẩm được chấm lại trên bộ dữ liệu khác init.sql (xem đầu mục 4). 
• Một lỗi chỉ trừ một lần, không trừ lặp ở hạng mục khác. 
• Bằng chứng giả: giảng viên chạy lại một số ca trên mã nộp với init.sql gốc. 
Kết quả ghi trong submission.md mà mã nộp không thể tạo ra → 0 điểm mục 7. 
Số id hoặc dữ liệu khác đi do bạn đã thử nhiều lần thì không tính là giả. 
• Đưa .env lên GitHub → 0 điểm ý "không commit" (4đ) của mục 8. 
Lưu ý: bài giống nhau bất thường giữa hai sinh viên (cùng mã, cùng bằng chứng) bị xử 
lý theo quy chế thi. Giảng viên có thể hỏi trực tiếp 2–3 câu về mã và đặc tả bạn đã nộp. 
PHỤ LỤC 1. Lệnh thường dùng 
Công dụng 
Windows (PowerShell) 
Nạp lại CSDL mẫu (chạy 
trong tutorhub
sessions/) 
Get-Content database/init.sql 
| mysql -u root -p 
macOS (Terminal) 
mysql -u root -p < 
database/init.sql 
Chạy Backend (trong 
backend/) 
.\gradlew.bat bootRun 
./gradlew bootRun 
Chạy Frontend (trong 
frontend/) 
npm install rồi npm run dev 
npm install rồi npm run dev 
Build Frontend 
npm run build 
Gọi thử API 
npm run build 
curl.exe -X POST 
http://localhost:8080/api/... -H "Content-Type: 
application/json" -d 
'{\"extraHours\":1}' 
curl -X POST 
http://localhost:8080/api/... -H "Content-Type: 
application/json" -d 
'{"extraHours":1}' 
Xem lịch sử, tóm tắt thay 
đổi 
git log --oneline, git diff -
stat 
git log --oneline, git diff -
stat 
Các lệnh trên chỉ minh hoạ cú pháp. Đường dẫn API trong ví dụ là của bạn tự đặt. 
PHỤ LỤC 2. Xử lý lỗi môi trường 
1. Backend báo Access denied for user 'root' hoặc Unknown database 
'tutorhub_db' 
• Bước 1: Mở tutorhub-sessions/.env, sửa DB_PASSWORD thành mật khẩu 
MySQL trên máy bạn. Lưu tệp. 
• Bước 2: Nạp CSDL mẫu bằng lệnh ở Phụ lục 1. 
• Bước 3: Chạy lại Backend từ thư mục backend/. 
2. Báo cổng 8080 hoặc 5173 đang bị dùng 
• Bước 1: Tìm cửa sổ Terminal đang chạy Backend/Frontend cũ, bấm Ctrl + C để 
dừng. 
• Bước 2: Nếu không tìm thấy, tìm tiến trình giữ cổng: – Windows: netstat -ano | findstr :8080 rồi taskkill /PID <số PID> 
/F. – macOS: lsof -i :8080 rồi kill <PID>. 
• Bước 3: Chạy lại, mở http://localhost:8080/api/health phải thấy 
"today":"2026-12-23". 
3. Cần làm lại dữ liệu mẫu 
• Bước 1: Dừng Backend. 
• Bước 2: Chạy lại init.sql (lệnh ở Phụ lục 1). 
• Bước 3: Chạy lại Backend. Không gõ chung các bước trên một dòng. 
4. gradlew trên macOS báo Permission denied 
• Bước 1: Trong backend/, chạy chmod +x gradlew. 
• Bước 2: Chạy lại ./gradlew bootRun. 