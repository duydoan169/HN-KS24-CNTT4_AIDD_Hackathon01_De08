package com.tutorhub.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tutorhub.exception.ApiException;
import com.tutorhub.exception.GlobalExceptionHandler;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.service.SessionService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({SessionController.class, GlobalExceptionHandler.class})
class SessionControllerSpec01Test {

  @Autowired private MockMvc mockMvc;

  @MockBean private SessionService sessionService;

  private TutoringSession sampleSession(Long id, SessionStatus status) {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    tutor.setName("Nguyen Thanh Tam");
    Student student = new Student();
    student.setId(1L);
    student.setName("Nguyen Gia Huy");

    TutoringSession session = new TutoringSession();
    session.setId(id);
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(LocalDate.of(2026, 12, 23));
    session.setStartTime(LocalTime.of(9, 0));
    session.setHours(2);
    session.setPrice(400000);
    session.setStatus(status);
    return session;
  }

  @Test
  void listSessions_forwardsStatusAndStudentId() throws Exception {
    TutoringSession session = sampleSession(1L, SessionStatus.CONFIRMED);
    when(sessionService.listSessions("CONFIRMED", "1")).thenReturn(List.of(session));

    mockMvc
        .perform(get("/api/sessions").param("status", "CONFIRMED").param("studentId", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sessions[0].id").value(1))
        .andExpect(jsonPath("$.sessions[0].status").value("CONFIRMED"));
  }

  @Test
  void confirmSession_validIdReturns200WithSessionWrapper() throws Exception {
    TutoringSession session = sampleSession(2L, SessionStatus.CONFIRMED);
    when(sessionService.confirmSession(2L)).thenReturn(session);

    mockMvc
        .perform(post("/api/sessions/2/confirm"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.session.id").value(2))
        .andExpect(jsonPath("$.session.status").value("CONFIRMED"));
  }

  @Test
  void confirmSession_malformedPathIdReturns400ApiErrorWithoutInternalDetails() throws Exception {
    mockMvc
        .perform(post("/api/sessions/abc/confirm"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").isString())
        .andExpect(jsonPath("$.error", not(containsString("NumberFormatException"))));
  }

  @Test
  void confirmSession_serviceConflictReturns409ApiError() throws Exception {
    when(sessionService.confirmSession(19L))
        .thenThrow(new ApiException(HttpStatus.CONFLICT, "Cannot confirm a session in the past"));

    mockMvc
        .perform(post("/api/sessions/19/confirm"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Cannot confirm a session in the past"));
  }
}
