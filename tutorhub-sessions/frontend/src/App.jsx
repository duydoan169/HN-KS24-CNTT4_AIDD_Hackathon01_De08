import { useEffect, useState } from "react";
import {
  completeSession,
  confirmSession,
  createSession,
  extendSession,
  fetchHealth,
  fetchSessionExtensions,
  fetchSessionReport,
  fetchSessions,
  fetchStudents,
  fetchTutors,
} from "./api/sessionsApi";

const INITIAL_FORM = {
  tutorId: "1",
  studentId: "1",
  sessionDate: "2026-12-29",
  startTime: "10:00",
  hours: "1",
};

const STATUS_LABELS = {
  PENDING: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  COMPLETED: "Đã học xong",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [tutors, setTutors] = useState([]);
  const [students, setStudents] = useState([]);
  const [sessions, setSessions] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", studentId: "" });
  const [confirmingId, setConfirmingId] = useState(null);
  const [extendTarget, setExtendTarget] = useState(null);
  const [extending, setExtending] = useState(false);
  const [completeTarget, setCompleteTarget] = useState(null);
  const [completing, setCompleting] = useState(false);
  const [historyState, setHistoryState] = useState(null);
  const [reportRange, setReportRange] = useState({ from: "2026-12-12", to: "2026-12-23" });
  const [report, setReport] = useState(null);
  const [reporting, setReporting] = useState(false);
  const [banner, setBanner] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, sessionsData] = await Promise.all([fetchHealth(), fetchSessions(nextFilters)]);
      setToday(healthData.today);
      setSessions(sessionsData.sessions);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    Promise.all([fetchTutors(), fetchStudents()])
      .then(([tutorsData, studentsData]) => {
        setTutors(tutorsData.tutors);
        setStudents(studentsData.students);
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createSession({
        ...form,
        tutorId: Number(form.tutorId),
        studentId: Number(form.studentId),
        hours: Number(form.hours),
      });
      setBanner({ type: "ok", text: `Đã đặt buổi #${data.session.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleConfirm(sessionId) {
    setConfirmingId(sessionId);
    try {
      const data = await confirmSession(sessionId);
      setBanner({ type: "ok", text: `Đã xác nhận buổi #${data.session.id}` });
      await refreshList(filters);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setConfirmingId(null);
    }
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendTarget) return;
    setExtending(true);
    try {
      const extraHours = Number(extendTarget.extraHours);
      const data = await extendSession(extendTarget.id, extraHours);
      setBanner({
        type: "ok",
        text: `Đã thêm ${extraHours} giờ cho buổi #${data.session.id} — Phí: ${money(data.fee)}`,
      });
      if (historyState?.sessionId === data.session.id) {
        setHistoryState({ sessionId: data.session.id, items: data.history });
      }
      setExtendTarget(null);
      await refreshList(filters);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setExtending(false);
    }
  }

  async function handleViewHistory(sessionId) {
    try {
      const data = await fetchSessionExtensions(sessionId);
      setHistoryState({ sessionId, items: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openCompletePanel(session) {
    const studentInfo = students.find((st) => st.id === session.student?.id) || session.student;
    setCompleteTarget({
      id: session.id,
      bookedHours: session.hours,
      studentPoints: studentInfo?.points ?? 0,
      pointsUsed: "0",
      actualHours: String(session.hours),
    });
  }

  async function handleCompleteSubmit(event) {
    event.preventDefault();
    if (!completeTarget) return;
    setCompleting(true);
    try {
      const data = await completeSession(completeTarget.id, {
        pointsUsed: Number(completeTarget.pointsUsed),
        actualHours: Number(completeTarget.actualHours),
      });
      setBanner({
        type: "ok",
        text: `Hoàn thành buổi #${data.session.id} — Thực trả: ${money(data.session.paidAmount)} — Điểm mới: ${data.studentPoints}`,
      });
      setCompleteTarget(null);
      const [, studentsData] = await Promise.all([refreshList(filters), fetchStudents()]);
      setStudents(studentsData.students);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setCompleting(false);
    }
  }

  async function handleLoadReport(event) {
    event.preventDefault();
    setReporting(true);
    try {
      const data = await fetchSessionReport(reportRange);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setReporting(false);
    }
  }

  return (
    <div>
      <h1>TutorHub</h1>
      <div className="meta">Quản lý buổi học gia sư · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt buổi học</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.tutorId} onChange={(e) => setForm({ ...form, tutorId: e.target.value })}>
            {tutors.map((tutor) => (
              <option key={tutor.id} value={tutor.id}>
                {tutor.name} - {tutor.subject} ({money(tutor.hourlyRate)}/giờ)
              </option>
            ))}
          </select>
          <select value={form.studentId} onChange={(e) => setForm({ ...form, studentId: e.target.value })}>
            {students.map((student) => (
              <option key={student.id} value={student.id}>{student.name}</option>
            ))}
          </select>
          <span />
          <label>
            Ngày học <input type="date" value={form.sessionDate} onChange={(e) => setForm({ ...form, sessionDate: e.target.value })} />
          </label>
          <label>
            Giờ bắt đầu <input value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          </label>
          <label>
            Số giờ{" "}
            <select value={form.hours} onChange={(e) => setForm({ ...form, hours: e.target.value })}>
              <option value="1">1</option>
              <option value="2">2</option>
              <option value="3">3</option>
            </select>
          </label>
          <button type="submit">Đặt buổi</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.studentId} onChange={(e) => changeFilter("studentId", e.target.value)}>
            <option value="">Tất cả học viên</option>
            {students.map((student) => (
              <option key={student.id} value={student.id}>{student.name}</option>
            ))}
          </select>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Gia sư</th><th>Học viên</th><th>Ngày học</th><th>Giờ</th><th>Tiền</th><th>Trạng thái</th><th>Hành động</th>
            </tr>
          </thead>
          <tbody>
            {sessions.map((session) => (
              <tr key={session.id}>
                <td>{session.id}</td>
                <td>{session.tutor?.name}</td>
                <td>{session.student?.name}</td>
                <td>{session.sessionDate}</td>
                <td>
                  {session.startTime} – {session.endTime} (
                  {session.status === "COMPLETED" &&
                  session.actualHours != null &&
                  session.actualHours !== session.hours
                    ? `${session.hours} giờ đặt / ${session.actualHours} giờ học`
                    : `${session.hours} giờ`}
                  )
                </td>
                <td>{money(session.status === "COMPLETED" ? session.paidAmount : session.price + session.extensionFee)}</td>
                <td>{STATUS_LABELS[session.status] || session.status}</td>
                <td>
                  {session.status === "PENDING" && (
                    <button
                      type="button"
                      disabled={confirmingId === session.id}
                      onClick={() => handleConfirm(session.id)}
                    >
                      Xác nhận
                    </button>
                  )}
                  {(session.status === "PENDING" || session.status === "CONFIRMED") && (
                    <button
                      type="button"
                      className="secondary"
                      onClick={() => setExtendTarget({ id: session.id, extraHours: "1" })}
                    >
                      Thêm giờ
                    </button>
                  )}
                  {session.status === "CONFIRMED" && (
                    <button
                      type="button"
                      className="secondary"
                      onClick={() => openCompletePanel(session)}
                    >
                      Hoàn thành
                    </button>
                  )}
                  <button
                    type="button"
                    className="secondary"
                    onClick={() => handleViewHistory(session.id)}
                  >
                    Lịch sử
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {extendTarget && (
        <div className="card">
          <h3>Thêm giờ cho buổi #{extendTarget.id}</h3>
          <form className="filter-row" onSubmit={handleExtendSubmit}>
            <select
              value={extendTarget.extraHours}
              onChange={(e) => setExtendTarget({ ...extendTarget, extraHours: e.target.value })}
            >
              <option value="1">1 giờ</option>
              <option value="2">2 giờ</option>
            </select>
            <button type="submit" disabled={extending}>Xác nhận thêm giờ</button>
            <button type="button" className="secondary" onClick={() => setExtendTarget(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {completeTarget && (
        <div className="card">
          <h3>
            Hoàn thành buổi #{completeTarget.id} (Điểm hiện có: {completeTarget.studentPoints})
          </h3>
          <form className="filter-row" onSubmit={handleCompleteSubmit}>
            <label>
              Điểm thưởng dùng{" "}
              <input
                type="number"
                min="0"
                step="1"
                value={completeTarget.pointsUsed}
                onChange={(e) => setCompleteTarget({ ...completeTarget, pointsUsed: e.target.value })}
              />
            </label>
            <label>
              Số giờ học thực tế (tối đa {completeTarget.bookedHours}){" "}
              <input
                type="number"
                min="1"
                max={completeTarget.bookedHours}
                step="1"
                value={completeTarget.actualHours}
                onChange={(e) => setCompleteTarget({ ...completeTarget, actualHours: e.target.value })}
              />
            </label>
            <button type="submit" disabled={completing}>Xác nhận hoàn thành</button>
            <button type="button" className="secondary" onClick={() => setCompleteTarget(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {historyState && (
        <div className="card">
          <div className="filter-row">
            <h3 style={{ margin: 0 }}>Lịch sử thêm giờ — Buổi #{historyState.sessionId}</h3>
            <button type="button" className="secondary" onClick={() => setHistoryState(null)}>
              Đóng
            </button>
          </div>
          {historyState.items.length === 0 ? (
            <p className="meta" style={{ marginBottom: 0 }}>
              Chưa có bản ghi lịch sử thêm giờ chi tiết cho buổi #{historyState.sessionId}.
            </p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th><th>Giờ cũ → mới</th><th>Số giờ thêm</th><th>Phí</th><th>Ngày thêm</th>
                </tr>
              </thead>
              <tbody>
                {historyState.items.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.oldEndTime} → {item.newEndTime}</td>
                    <td>+{item.extraHours} giờ</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.createdDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
      <div className="card">
        <h3>Báo cáo buổi học</h3>
        <form className="filter-row" onSubmit={handleLoadReport}>
          <label>
            Từ ngày{" "}
            <input
              type="date"
              value={reportRange.from}
              onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })}
            />
          </label>
          <label>
            Đến ngày{" "}
            <input
              type="date"
              value={reportRange.to}
              onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })}
            />
          </label>
          <button type="submit" disabled={reporting}>Xem báo cáo</button>
        </form>
        {report && (
          <table>
            <thead>
              <tr>
                <th>Khoảng ngày</th><th>Số buổi hoàn thành</th><th>Số buổi huỷ</th><th>Tỷ lệ huỷ</th><th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>{report.from} → {report.to}</td>
                <td>{report.completedCount}</td>
                <td>{report.cancelledCount}</td>
                <td>{report.cancellationRate}%</td>
                <td>{money(report.revenue)}</td>
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
