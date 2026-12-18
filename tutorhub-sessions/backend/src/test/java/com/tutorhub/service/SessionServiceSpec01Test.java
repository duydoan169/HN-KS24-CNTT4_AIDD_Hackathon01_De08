package com.tutorhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SessionServiceSpec01Test {

  @Mock private TutoringSessionRepository sessionRepository;
  @Mock private TutorRepository tutorRepository;
  @Mock private StudentRepository studentRepository;

  private SessionService sessionService;

  @BeforeEach
  void setUp() {
    sessionService =
        new SessionService(sessionRepository, tutorRepository, studentRepository, "2026-12-23");
  }

  private TutoringSession makeSession(
      Long id, Long studentId, LocalDate date, LocalTime startTime, SessionStatus status) {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    tutor.setHourlyRate(200000);

    Student student = new Student();
    student.setId(studentId);
    student.setWeeklyHourLimit(6);

    TutoringSession s = new TutoringSession();
    s.setId(id);
    s.setTutor(tutor);
    s.setStudent(student);
    s.setSessionDate(date);
    s.setStartTime(startTime);
    s.setHours(2);
    s.setPrice(400000);
    s.setStatus(status);
    return s;
  }

  @Test
  void listSessions_usesSortedQueryAndCombinesStatusAndStudentId() {
    TutoringSession s1 =
        makeSession(1L, 1L, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), SessionStatus.CONFIRMED);
    TutoringSession s2 =
        makeSession(2L, 2L, LocalDate.of(2026, 12, 23), LocalTime.of(18, 0), SessionStatus.CONFIRMED);
    TutoringSession s5 =
        makeSession(5L, 1L, LocalDate.of(2026, 12, 26), LocalTime.of(17, 0), SessionStatus.PENDING);

    when(studentRepository.existsById(1L)).thenReturn(true);
    when(sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc())
        .thenReturn(List.of(s5, s1, s2));

    List<TutoringSession> result = sessionService.listSessions("CONFIRMED", "1");

    assertEquals(List.of(s1), result);
    verify(sessionRepository).findAllByOrderBySessionDateDescStartTimeAscIdAsc();
  }

  @Test
  void listSessions_emptyStudentIdIsTreatedAsOmitted() {
    TutoringSession s1 =
        makeSession(1L, 1L, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), SessionStatus.CONFIRMED);
    when(sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc())
        .thenReturn(List.of(s1));

    List<TutoringSession> result = sessionService.listSessions("", "");

    assertEquals(List.of(s1), result);
    verifyNoInteractions(studentRepository);
  }

  @ParameterizedTest
  @ValueSource(strings = {" ", "0", "-1", "1.5", "abc", "99999999999999999999"})
  void listSessions_invalidStudentIdThrows400WithoutQueryingSessions(String rawStudentId) {
    ApiException ex =
        assertThrows(ApiException.class, () -> sessionService.listSessions("", rawStudentId));

    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    assertEquals("studentId must be a positive whole number", ex.getMessage());
    verifyNoInteractions(sessionRepository);
  }

  @Test
  void listSessions_lowercaseStatusThrows400WithoutQueryingSessions() {
    ApiException ex =
        assertThrows(ApiException.class, () -> sessionService.listSessions("pending", ""));

    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    verifyNoInteractions(sessionRepository);
  }

  @Test
  void listSessions_missingStudentThrows404WithoutQueryingSessions() {
    when(studentRepository.existsById(999L)).thenReturn(false);

    ApiException ex =
        assertThrows(ApiException.class, () -> sessionService.listSessions("", "999"));

    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    verifyNoInteractions(sessionRepository);
  }

  @Test
  void confirmSession_pendingOnTodayTransitionsToConfirmed() {
    TutoringSession s2 =
        makeSession(2L, 2L, LocalDate.of(2026, 12, 23), LocalTime.of(18, 0), SessionStatus.PENDING);
    when(sessionRepository.findById(2L)).thenReturn(Optional.of(s2));
    when(sessionRepository.save(s2)).thenReturn(s2);

    TutoringSession confirmed = sessionService.confirmSession(2L);

    assertEquals(SessionStatus.CONFIRMED, confirmed.getStatus());
    verify(sessionRepository).save(s2);
  }

  @Test
  void confirmSession_pastPendingThrows409() {
    TutoringSession s19 =
        makeSession(19L, 3L, LocalDate.of(2026, 12, 20), LocalTime.of(18, 0), SessionStatus.PENDING);
    when(sessionRepository.findById(19L)).thenReturn(Optional.of(s19));

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.confirmSession(19L));

    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void confirmSession_nonPendingThrows409() {
    TutoringSession s1 =
        makeSession(1L, 1L, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(s1));

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.confirmSession(1L));

    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void confirmSession_missingSessionThrows404() {
    when(sessionRepository.findById(999L)).thenReturn(Optional.empty());

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.confirmSession(999L));

    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }
}
