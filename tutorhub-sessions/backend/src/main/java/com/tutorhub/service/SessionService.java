package com.tutorhub.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.tutorhub.dto.CompleteSessionRequest;
import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.dto.ExtendSessionRequest;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.SessionExtensionRepository;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {
  public static final ZoneId SYSTEM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  public static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
  public static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
  public static final int MAX_BOOKED_HOURS = 3;
  public static final int MAX_EXTENSION_COUNT = 2;
  public static final int MAX_EXTRA_HOURS = 2;
  public static final LocalTime EVENING_START = LocalTime.of(18, 0);
  public static final int EVENING_RATE_PERCENT = 150;

  private final TutoringSessionRepository sessionRepository;
  private final TutorRepository tutorRepository;
  private final StudentRepository studentRepository;
  private final SessionExtensionRepository extensionRepository;
  private final String configuredToday;

  public SessionService(
      TutoringSessionRepository sessionRepository,
      TutorRepository tutorRepository,
      StudentRepository studentRepository,
      String configuredToday) {
    this(sessionRepository, tutorRepository, studentRepository, null, configuredToday);
  }

  @Autowired
  public SessionService(
      TutoringSessionRepository sessionRepository,
      TutorRepository tutorRepository,
      StudentRepository studentRepository,
      SessionExtensionRepository extensionRepository,
      @Value("${tutorhub.today:2026-12-23}") String configuredToday) {
    this.sessionRepository = sessionRepository;
    this.tutorRepository = tutorRepository;
    this.studentRepository = studentRepository;
    this.extensionRepository = extensionRepository;
    this.configuredToday = configuredToday;
  }

  /** Returns configured system date (TUTORHUB_TODAY) in Asia/Ho_Chi_Minh context. */
  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  public List<Tutor> listTutors() {
    return tutorRepository.findAllByOrderByIdAsc();
  }

  public List<Student> listStudents() {
    return studentRepository.findAllByOrderByIdAsc();
  }

  /** Parses a strictly positive studentId string or throws 400. */
  private Long parsePositiveStudentId(String rawStudentId) {
    if (!rawStudentId.matches("^[1-9]\\d*$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "studentId must be a positive whole number");
    }
    try {
      return Long.parseLong(rawStudentId);
    } catch (NumberFormatException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "studentId must be a positive whole number");
    }
  }

  /** Lists sessions ordered by date DESC, startTime ASC, id ASC, optionally filtered by status and studentId. */
  public List<TutoringSession> listSessions(String statusFilter, String studentIdFilter) {
    SessionStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = SessionStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    Long studentId = null;
    if (studentIdFilter != null && !studentIdFilter.isEmpty()) {
      studentId = parsePositiveStudentId(studentIdFilter);
      if (!studentRepository.existsById(studentId)) {
        throw new ApiException(HttpStatus.NOT_FOUND, "Student not found");
      }
    }

    List<TutoringSession> sessions = sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc();
    if (status != null) {
      final SessionStatus targetStatus = status;
      sessions = sessions.stream().filter(s -> s.getStatus() == targetStatus).toList();
    }
    if (studentId != null) {
      final Long targetStudentId = studentId;
      sessions = sessions.stream().filter(s -> s.getStudent().getId().equals(targetStudentId)).toList();
    }
    return sessions;
  }

  /** Confirms a PENDING session if its date has not passed. */
  @Transactional
  public TutoringSession confirmSession(Long sessionId) {
    TutoringSession session = sessionRepository.findById(sessionId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    if (session.getStatus() != SessionStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING sessions can be confirmed");
    }
    if (session.getSessionDate().isBefore(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot confirm a session in the past");
    }
    session.setStatus(SessionStatus.CONFIRMED);
    return sessionRepository.save(session);
  }

  /** Hours counted toward the student's weekly quota (COMPLETED uses actualHours ?? hours). */
  private int sessionHoursForQuota(TutoringSession session) {
    if (session.getStatus() == SessionStatus.COMPLETED && session.getActualHours() != null) {
      return session.getActualHours();
    }
    return session.getHours();
  }

  /** Hours of the student's sessions (not CANCELLED) in the Monday-Sunday week of the given date. */
  private int bookedHoursInWeek(Long studentId, LocalDate date, Long ignoredSessionId) {
    LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    LocalDate weekEnd = weekStart.plusDays(6);
    return sessionRepository
        .findByStudentIdAndSessionDateBetweenAndStatusNot(studentId, weekStart, weekEnd, SessionStatus.CANCELLED)
        .stream()
        .filter(s -> !s.getId().equals(ignoredSessionId))
        .mapToInt(this::sessionHoursForQuota)
        .sum();
  }

  private int parseExtraHours(ExtendSessionRequest request) {
    if (request == null
        || request.getExtraHours() == null
        || !request.getExtraHours().isIntegralNumber()
        || !request.getExtraHours().canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be 1 or 2");
    }
    int extraHours = request.getExtraHours().asInt();
    if (extraHours < 1 || extraHours > MAX_EXTRA_HOURS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be 1 or 2");
    }
    return extraHours;
  }

  /** Calculates extra-hour fee per added hour: 100% before 18:00, 150% from 18:00 onwards. */
  private int calculateExtraHoursFee(int hourlyRate, LocalTime firstExtraHour, int extraHours) {
    int fee = 0;
    for (int i = 0; i < extraHours; i++) {
      LocalTime hourStart = firstExtraHour.plusHours(i);
      int percent = hourStart.isBefore(EVENING_START) ? 100 : EVENING_RATE_PERCENT;
      fee += (hourlyRate * percent) / 100;
    }
    return fee;
  }

  /** Extends a PENDING or CONFIRMED session by 1 or 2 hours and records extension history. */
  @Transactional
  public Map<String, Object> extendSession(Long sessionId, ExtendSessionRequest request) {
    int extraHours = parseExtraHours(request);
    TutoringSession session = sessionRepository.findById(sessionId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    if (session.getStatus() != SessionStatus.PENDING && session.getStatus() != SessionStatus.CONFIRMED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING or CONFIRMED sessions can be extended");
    }
    LocalDate today = getToday();
    if (session.getSessionDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot extend a session in the past");
    }
    if (session.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum extension limit (2) reached");
    }
    LocalTime oldEndTime = session.getEndTime();
    if (oldEndTime.getHour() + extraHours > CLOSING_TIME.getHour()) {
      throw new ApiException(HttpStatus.CONFLICT, "The session must end by 21:00");
    }
    LocalTime newEndTime = oldEndTime.plusHours(extraHours);
    Student student = session.getStudent();
    int otherWeekHours = bookedHoursInWeek(student.getId(), session.getSessionDate(), session.getId());
    if (otherWeekHours + session.getHours() + extraHours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    int fee = calculateExtraHoursFee(session.getTutor().getHourlyRate(), oldEndTime, extraHours);
    session.setHours(session.getHours() + extraHours);
    session.setExtensionCount(session.getExtensionCount() + 1);
    session.setExtensionFee(session.getExtensionFee() + fee);
    TutoringSession saved = sessionRepository.save(session);

    SessionExtension log = new SessionExtension();
    log.setSessionId(sessionId);
    log.setOldEndTime(oldEndTime);
    log.setNewEndTime(newEndTime);
    log.setExtraHours(extraHours);
    log.setFee(fee);
    log.setCreatedDate(today);
    extensionRepository.save(log);

    List<SessionExtension> history = extensionRepository.findBySessionIdOrderByIdAsc(sessionId);
    return Map.of("session", saved, "fee", fee, "history", history);
  }

  /** Returns extension history records for a session ordered chronologically. */
  public List<SessionExtension> getExtensionHistory(Long sessionId) {
    if (!sessionRepository.existsById(sessionId)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Session not found");
    }
    return extensionRepository.findBySessionIdOrderByIdAsc(sessionId);
  }

  private Integer parseOptionalInt(JsonNode node, int minValue, String errorMessage) {
    if (node == null || node.isNull()) {
      return null;
    }
    if (!node.isIntegralNumber() || !node.canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, errorMessage);
    }
    int val = node.asInt();
    if (val < minValue) {
      throw new ApiException(HttpStatus.BAD_REQUEST, errorMessage);
    }
    return val;
  }

  private int calculateAdjustedTotal(TutoringSession session, int effectiveActualHours) {
    if (effectiveActualHours == session.getHours()) {
      return session.getPrice() + session.getExtensionFee();
    }
    int hourlyRate = session.getTutor().getHourlyRate();
    int originalBookedHours = session.getPrice() / hourlyRate;
    if (effectiveActualHours <= originalBookedHours) {
      return effectiveActualHours * hourlyRate;
    }
    int taughtExtra = effectiveActualHours - originalBookedHours;
    LocalTime firstExtraHour = session.getStartTime().plusHours(originalBookedHours);
    return session.getPrice() + calculateExtraHoursFee(hourlyRate, firstExtraHour, taughtExtra);
  }

  /** Completes a CONFIRMED session, applying optional actualHours proration and reward points. */
  @Transactional
  public Map<String, Object> completeSession(Long sessionId, CompleteSessionRequest request) {
    Integer parsedPoints =
        parseOptionalInt(
            request != null ? request.getPointsUsed() : null,
            0,
            "pointsUsed must be a whole number >= 0");
    int pointsUsed = parsedPoints != null ? parsedPoints : 0;
    Integer parsedActualHours =
        parseOptionalInt(
            request != null ? request.getActualHours() : null,
            1,
            "actualHours must be a whole number between 1 and session hours");

    TutoringSession session = sessionRepository.findById(sessionId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    int effectiveActualHours = parsedActualHours != null ? parsedActualHours : session.getHours();
    if (effectiveActualHours > session.getHours()) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "actualHours must be a whole number between 1 and session hours");
    }
    if (session.getStatus() != SessionStatus.CONFIRMED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only CONFIRMED sessions can be completed");
    }
    LocalDate today = getToday();
    if (session.getSessionDate().isAfter(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot complete a future session");
    }

    int adjustedTotal = calculateAdjustedTotal(session, effectiveActualHours);
    int maxPoints = (int) (((long) adjustedTotal * 30L) / 100L / 1000L);
    if (pointsUsed > maxPoints) {
      throw new ApiException(HttpStatus.CONFLICT, "pointsUsed exceeds 30% maximum limit");
    }
    Student student = session.getStudent();
    if (pointsUsed > student.getPoints()) {
      throw new ApiException(HttpStatus.CONFLICT, "Insufficient student reward points");
    }

    int paidAmount = adjustedTotal - pointsUsed * 1000;
    int pointsEarned = paidAmount / 10000;
    int newStudentPoints = student.getPoints() - pointsUsed + pointsEarned;

    student.setPoints(newStudentPoints);
    studentRepository.save(student);

    session.setActualHours(effectiveActualHours);
    session.setPointsUsed(pointsUsed);
    session.setPaidAmount(paidAmount);
    session.setPointsEarned(pointsEarned);
    session.setStatus(SessionStatus.COMPLETED);
    session.setCompletedDate(today);
    TutoringSession saved = sessionRepository.save(session);

    return Map.of("session", saved, "studentPoints", newStudentPoints);
  }

  /** Computes completed/cancelled session counts, rounded cancellation rate, and revenue for [from, to]. */
  public Map<String, Object> getSessionReport(String rawFrom, String rawTo) {
    LocalDate fromDate = parseStrictDate(rawFrom, "from");
    LocalDate toDate = parseStrictDate(rawTo, "to");
    if (fromDate.isAfter(toDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from date must not be after to date");
    }

    List<TutoringSession> sessions = sessionRepository.findBySessionDateBetween(fromDate, toDate);
    int completedCount = 0;
    int cancelledCount = 0;
    int revenue = 0;
    for (TutoringSession s : sessions) {
      if (s.getStatus() == SessionStatus.COMPLETED) {
        completedCount++;
        revenue += s.getPaidAmount();
      } else if (s.getStatus() == SessionStatus.CANCELLED) {
        cancelledCount++;
      }
    }
    int total = completedCount + cancelledCount;
    int cancellationRate =
        total == 0
            ? 0
            : BigDecimal.valueOf(cancelledCount * 100L)
                .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP)
                .intValue();

    return Map.of(
        "from", fromDate.toString(),
        "to", toDate.toString(),
        "completedCount", completedCount,
        "cancelledCount", cancelledCount,
        "cancellationRate", cancellationRate,
        "revenue", revenue);
  }

  public TutoringSession createSession(CreateSessionRequest request) {
    if (request == null || request.getTutorId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "tutorId is required");
    }
    if (request.getStudentId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "studentId is required");
    }
    Tutor tutor = tutorRepository.findById(request.getTutorId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Tutor not found"));
    Student student = studentRepository.findById(request.getStudentId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found"));
    LocalDate sessionDate = parseStrictDate(request.getSessionDate(), "sessionDate");
    if (sessionDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "sessionDate cannot be in the past");
    }
    String rawStart = request.getStartTime();
    if (rawStart == null || !rawStart.matches("^\\d{2}:00$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime must be a whole hour HH:00");
    }
    LocalTime startTime;
    try {
      startTime = LocalTime.parse(rawStart);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime is not a valid time");
    }
    Integer hours = request.getHours();
    if (hours == null || hours < 1 || hours > MAX_BOOKED_HOURS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "hours must be 1, 2 or 3");
    }
    if (startTime.isBefore(OPENING_TIME) || startTime.getHour() + hours > CLOSING_TIME.getHour()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A session must be between 08:00 and 21:00");
    }
    if (!sessionRepository.findByTutorIdAndSessionDateAndStatusNot(
        tutor.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Tutor already has a session on this date");
    }
    if (!sessionRepository.findByStudentIdAndSessionDateAndStatusNot(
        student.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student already has a session on this date");
    }
    if (bookedHoursInWeek(student.getId(), sessionDate, -1L) + hours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    TutoringSession session = new TutoringSession();
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(sessionDate);
    session.setStartTime(startTime);
    session.setHours(hours);
    session.setPrice(hours * tutor.getHourlyRate());
    session.setStatus(SessionStatus.PENDING);
    return sessionRepository.save(session);
  }
}
