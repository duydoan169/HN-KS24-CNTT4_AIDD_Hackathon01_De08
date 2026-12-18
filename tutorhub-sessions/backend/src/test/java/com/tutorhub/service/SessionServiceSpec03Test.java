package com.tutorhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.tutorhub.dto.CompleteSessionRequest;
import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.SessionExtensionRepository;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SessionServiceSpec03Test {

  @Mock private TutoringSessionRepository sessionRepository;
  @Mock private TutorRepository tutorRepository;
  @Mock private StudentRepository studentRepository;
  @Mock private SessionExtensionRepository extensionRepository;

  private SessionService sessionService;

  @BeforeEach
  void setUp() {
    sessionService =
        new SessionService(
            sessionRepository,
            tutorRepository,
            studentRepository,
            extensionRepository,
            "2026-12-23");
  }

  private TutoringSession makeSession(
      Long id,
      int hourlyRate,
      int studentPoints,
      int weeklyLimit,
      LocalDate date,
      LocalTime startTime,
      int hours,
      int price,
      int extensionFee,
      SessionStatus status) {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    tutor.setHourlyRate(hourlyRate);

    Student student = new Student();
    student.setId(1L);
    student.setWeeklyHourLimit(weeklyLimit);
    student.setPoints(studentPoints);

    TutoringSession s = new TutoringSession();
    s.setId(id);
    s.setTutor(tutor);
    s.setStudent(student);
    s.setSessionDate(date);
    s.setStartTime(startTime);
    s.setHours(hours);
    s.setPrice(price);
    s.setExtensionFee(extensionFee);
    s.setStatus(status);
    return s;
  }

  private CompleteSessionRequest req(Integer pointsUsed, Integer actualHours) {
    CompleteSessionRequest r = new CompleteSessionRequest();
    if (pointsUsed != null) r.setPointsUsed(IntNode.valueOf(pointsUsed));
    if (actualHours != null) r.setActualHours(IntNode.valueOf(actualHours));
    return r;
  }

  @Test
  void completeSession_withoutPoints_paysFullTotalAndEarnsPoints() {
    TutoringSession s10 =
        makeSession(
            10L, 250000, 40, 8, LocalDate.of(2026, 12, 22), LocalTime.of(18, 0), 2, 500000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(10L)).thenReturn(Optional.of(s10));
    when(sessionRepository.save(s10)).thenReturn(s10);

    Map<String, Object> result = sessionService.completeSession(10L, null);

    assertEquals(SessionStatus.COMPLETED, s10.getStatus());
    assertEquals(2, s10.getActualHours());
    assertEquals(500000, s10.getPaidAmount());
    assertEquals(50, s10.getPointsEarned());
    assertEquals(LocalDate.of(2026, 12, 23), s10.getCompletedDate());
    assertEquals(90, result.get("studentPoints"));
    verify(studentRepository).save(s10.getStudent());
  }

  @Test
  void completeSession_maxPointsBoundary_allows125AndRejects126On418000() {
    TutoringSession s =
        makeSession(
            1L, 209000, 500, 8, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 418000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(s));
    when(sessionRepository.save(s)).thenReturn(s);

    Map<String, Object> ok = sessionService.completeSession(1L, req(125, null));
    assertEquals(293000, s.getPaidAmount());
    assertEquals(29, s.getPointsEarned());
    assertEquals(404, ok.get("studentPoints"));

    s.setStatus(SessionStatus.CONFIRMED);
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.completeSession(1L, req(126, null))).getStatus());
  }

  @Test
  void completeSession_shortenedSession1_proratesEnforcesAdjustedCapAndUpdatesPoints() {
    TutoringSession s1 =
        makeSession(
            1L, 200000, 120, 6, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 400000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(s1));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.completeSession(1L, req(61, 1))).getStatus());

    when(sessionRepository.save(s1)).thenReturn(s1);
    Map<String, Object> ok = sessionService.completeSession(1L, req(20, 1));

    assertEquals(2, s1.getHours());
    assertEquals(1, s1.getActualHours());
    assertEquals(180000, s1.getPaidAmount());
    assertEquals(18, s1.getPointsEarned());
    assertEquals(118, ok.get("studentPoints"));
  }

  @Test
  void createSession_usesActualHoursForCompletedSessionsInWeeklyLimit() {
    Tutor tutor = new Tutor();
    tutor.setId(2L);
    tutor.setHourlyRate(160000);
    Student student = new Student();
    student.setId(1L);
    student.setWeeklyHourLimit(6);

    TutoringSession shortenedCompleted =
        makeSession(
            1L, 200000, 118, 6, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 400000, 0, SessionStatus.COMPLETED);
    shortenedCompleted.setActualHours(1);
    TutoringSession confirmed =
        makeSession(
            5L, 150000, 118, 6, LocalDate.of(2026, 12, 26), LocalTime.of(17, 0), 2, 300000, 0, SessionStatus.CONFIRMED);
    TutoringSession pending =
        makeSession(
            21L, 250000, 118, 6, LocalDate.of(2026, 12, 24), LocalTime.of(10, 0), 2, 500000, 0, SessionStatus.PENDING);

    when(tutorRepository.findById(2L)).thenReturn(Optional.of(tutor));
    when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
    when(sessionRepository.findByTutorIdAndSessionDateAndStatusNot(any(), any(), any())).thenReturn(List.of());
    when(sessionRepository.findByStudentIdAndSessionDateAndStatusNot(any(), any(), any())).thenReturn(List.of());
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(any(), any(), any(), any()))
        .thenReturn(List.of(shortenedCompleted, confirmed, pending));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    CreateSessionRequest createReq = new CreateSessionRequest();
    createReq.setTutorId(2L);
    createReq.setStudentId(1L);
    createReq.setSessionDate("2026-12-25");
    createReq.setStartTime("10:00");
    createReq.setHours(1);

    TutoringSession created = sessionService.createSession(createReq);
    assertEquals(1, created.getHours());
  }

  @Test
  void completeSession_rejectsInvalidInputsAndInvalidStates() {
    CompleteSessionRequest badPointsStr = new CompleteSessionRequest();
    badPointsStr.setPointsUsed(TextNode.valueOf("5"));
    CompleteSessionRequest badActualFloat = new CompleteSessionRequest();
    badActualFloat.setActualHours(DoubleNode.valueOf(1.5));

    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.completeSession(1L, badPointsStr)).getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.completeSession(1L, badActualFloat)).getStatus());
    verifyNoInteractions(sessionRepository);

    TutoringSession s =
        makeSession(
            5L, 150000, 120, 6, LocalDate.of(2026, 12, 26), LocalTime.of(17, 0), 2, 300000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(5L)).thenReturn(Optional.of(s));

    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.completeSession(5L, req(0, 3))).getStatus());
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.completeSession(5L, req(0, 2))).getStatus());

    s.setSessionDate(LocalDate.of(2026, 12, 23));
    s.setStatus(SessionStatus.PENDING);
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.completeSession(5L, req(0, 2))).getStatus());
  }

  @Test
  void getSessionReport_calculatesCountsHalfUpRateRevenueAndValidatesDates() {
    TutoringSession comp1 =
        makeSession(11L, 150000, 0, 6, LocalDate.of(2026, 12, 21), LocalTime.of(16, 0), 2, 300000, 0, SessionStatus.COMPLETED);
    comp1.setPaidAmount(300000);
    TutoringSession comp2 =
        makeSession(12L, 220000, 0, 6, LocalDate.of(2026, 12, 19), LocalTime.of(9, 0), 3, 660000, 0, SessionStatus.COMPLETED);
    comp2.setPaidAmount(610000);
    TutoringSession comp3 = comp1;
    TutoringSession comp4 = comp1;
    TutoringSession comp5 = comp1;
    TutoringSession comp6 = comp1;
    TutoringSession comp7 = comp1;
    TutoringSession canc =
        makeSession(14L, 180000, 0, 6, LocalDate.of(2026, 12, 17), LocalTime.of(17, 0), 2, 360000, 0, SessionStatus.CANCELLED);
    TutoringSession pend =
        makeSession(19L, 180000, 0, 6, LocalDate.of(2026, 12, 20), LocalTime.of(18, 0), 1, 180000, 0, SessionStatus.PENDING);

    when(sessionRepository.findBySessionDateBetween(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 23)))
        .thenReturn(List.of(comp1, comp2, comp3, comp4, comp5, comp6, comp7, canc, pend));

    Map<String, Object> report = sessionService.getSessionReport("2026-12-15", "2026-12-23");
    assertEquals(7, report.get("completedCount"));
    assertEquals(1, report.get("cancelledCount"));
    assertEquals(13, report.get("cancellationRate"));
    assertEquals(2410000, report.get("revenue"));

    when(sessionRepository.findBySessionDateBetween(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2)))
        .thenReturn(List.of());
    Map<String, Object> emptyReport = sessionService.getSessionReport("2026-12-01", "2026-12-02");
    assertEquals(0, emptyReport.get("cancellationRate"));

    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.getSessionReport("2026-12-25", "2026-12-20")).getStatus());
  }
}
