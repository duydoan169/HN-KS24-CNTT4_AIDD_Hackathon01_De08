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
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SessionServiceSpec02Test {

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
      int weeklyLimit,
      LocalDate date,
      LocalTime startTime,
      int hours,
      SessionStatus status,
      int extensionCount) {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    tutor.setHourlyRate(hourlyRate);

    Student student = new Student();
    student.setId(1L);
    student.setWeeklyHourLimit(weeklyLimit);

    TutoringSession s = new TutoringSession();
    s.setId(id);
    s.setTutor(tutor);
    s.setStudent(student);
    s.setSessionDate(date);
    s.setStartTime(startTime);
    s.setHours(hours);
    s.setPrice(hours * hourlyRate);
    s.setStatus(status);
    s.setExtensionCount(extensionCount);
    s.setExtensionFee(0);
    return s;
  }

  private ExtendSessionRequest req(int extraHours) {
    ExtendSessionRequest r = new ExtendSessionRequest();
    r.setExtraHours(IntNode.valueOf(extraHours));
    return r;
  }

  @Test
  void extendSession_straddling1800_updatesSessionCalculatesSplitFeeAndSavesHistory() {
    TutoringSession s8 =
        makeSession(
            8L, 180000, 10, LocalDate.of(2026, 12, 27), LocalTime.of(15, 0), 2, SessionStatus.CONFIRMED, 0);
    when(sessionRepository.findById(8L)).thenReturn(Optional.of(s8));
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(any(), any(), any(), any()))
        .thenReturn(List.of(s8));
    when(sessionRepository.save(s8)).thenReturn(s8);

    SessionExtension savedLog = new SessionExtension();
    savedLog.setId(1L);
    savedLog.setSessionId(8L);
    savedLog.setFee(450000);
    when(extensionRepository.findBySessionIdOrderByIdAsc(8L)).thenReturn(List.of(savedLog));

    Map<String, Object> result = sessionService.extendSession(8L, req(2));

    assertEquals(450000, result.get("fee"));
    assertEquals(4, s8.getHours());
    assertEquals(1, s8.getExtensionCount());
    assertEquals(450000, s8.getExtensionFee());
    assertEquals(List.of(savedLog), result.get("history"));

    ArgumentCaptor<SessionExtension> captor = ArgumentCaptor.forClass(SessionExtension.class);
    verify(extensionRepository).save(captor.capture());
    assertEquals(LocalTime.of(17, 0), captor.getValue().getOldEndTime());
    assertEquals(LocalTime.of(19, 0), captor.getValue().getNewEndTime());
    assertEquals(LocalDate.of(2026, 12, 23), captor.getValue().getCreatedDate());
  }

  @Test
  void extendSession_endingAt2100OnToday_succeedsAtEveningRate() {
    TutoringSession s =
        makeSession(
            2L, 180000, 8, LocalDate.of(2026, 12, 23), LocalTime.of(19, 0), 1, SessionStatus.PENDING, 0);
    when(sessionRepository.findById(2L)).thenReturn(Optional.of(s));
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(any(), any(), any(), any()))
        .thenReturn(List.of(s));
    when(sessionRepository.save(s)).thenReturn(s);
    when(extensionRepository.findBySessionIdOrderByIdAsc(2L)).thenReturn(List.of());

    Map<String, Object> result = sessionService.extendSession(2L, req(1));

    assertEquals(270000, result.get("fee"));
    assertEquals(LocalTime.of(21, 0), s.getEndTime());
  }

  @Test
  void extendSession_invalidExtraHoursThrows400WithoutQueryingSession() {
    ExtendSessionRequest floatReq = new ExtendSessionRequest();
    floatReq.setExtraHours(DoubleNode.valueOf(1.5));

    ExtendSessionRequest stringReq = new ExtendSessionRequest();
    stringReq.setExtraHours(TextNode.valueOf("1"));

    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.extendSession(1L, null)).getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.extendSession(1L, req(3))).getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.extendSession(1L, floatReq)).getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.extendSession(1L, stringReq)).getStatus());
    verifyNoInteractions(sessionRepository);
  }

  @Test
  void extendSession_completedOrPastOrMaxCountOrAfter2100OrWeeklyLimitThrows409() {
    TutoringSession completed =
        makeSession(11L, 150000, 10, LocalDate.of(2026, 12, 23), LocalTime.of(16, 0), 2, SessionStatus.COMPLETED, 0);
    when(sessionRepository.findById(11L)).thenReturn(Optional.of(completed));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.extendSession(11L, req(1))).getStatus());

    TutoringSession past =
        makeSession(19L, 180000, 10, LocalDate.of(2026, 12, 20), LocalTime.of(18, 0), 1, SessionStatus.PENDING, 0);
    when(sessionRepository.findById(19L)).thenReturn(Optional.of(past));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.extendSession(19L, req(1))).getStatus());

    TutoringSession maxCount =
        makeSession(7L, 200000, 10, LocalDate.of(2026, 12, 28), LocalTime.of(10, 0), 3, SessionStatus.PENDING, 2);
    when(sessionRepository.findById(7L)).thenReturn(Optional.of(maxCount));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.extendSession(7L, req(1))).getStatus());

    TutoringSession after2100 =
        makeSession(20L, 200000, 10, LocalDate.of(2026, 12, 30), LocalTime.of(20, 0), 1, SessionStatus.PENDING, 0);
    when(sessionRepository.findById(20L)).thenReturn(Optional.of(after2100));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.extendSession(20L, req(1))).getStatus());

    TutoringSession overLimit =
        makeSession(5L, 150000, 6, LocalDate.of(2026, 12, 26), LocalTime.of(17, 0), 2, SessionStatus.CONFIRMED, 0);
    TutoringSession other1 =
        makeSession(1L, 200000, 6, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, SessionStatus.CONFIRMED, 0);
    TutoringSession other2 =
        makeSession(21L, 250000, 6, LocalDate.of(2026, 12, 24), LocalTime.of(10, 0), 2, SessionStatus.PENDING, 0);
    when(sessionRepository.findById(5L)).thenReturn(Optional.of(overLimit));
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(any(), any(), any(), any()))
        .thenReturn(List.of(overLimit, other1, other2));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.extendSession(5L, req(1))).getStatus());
  }

  @Test
  void getExtensionHistory_missingSessionThrows404AndExistingReturnsList() {
    when(sessionRepository.existsById(999L)).thenReturn(false);
    assertEquals(
        HttpStatus.NOT_FOUND,
        assertThrows(ApiException.class, () -> sessionService.getExtensionHistory(999L)).getStatus());

    when(sessionRepository.existsById(7L)).thenReturn(true);
    when(extensionRepository.findBySessionIdOrderByIdAsc(7L)).thenReturn(List.of());
    assertEquals(List.of(), sessionService.getExtensionHistory(7L));
  }
}
