package com.tutorhub.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({SessionController.class, GlobalExceptionHandler.class})
class SessionControllerSpec03Test {

  @Autowired private MockMvc mockMvc;

  @MockBean private SessionService sessionService;

  @Test
  void completeSession_returns200WithSessionAndStudentPoints() throws Exception {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    Student student = new Student();
    student.setId(1L);
    student.setPoints(118);

    TutoringSession session = new TutoringSession();
    session.setId(1L);
    session.setTutor(tutor);
    session.setStudent(student);
    session.setHours(2);
    session.setActualHours(1);
    session.setPaidAmount(180000);
    session.setPointsUsed(20);
    session.setPointsEarned(18);
    session.setStatus(SessionStatus.COMPLETED);

    when(sessionService.completeSession(eq(1L), any()))
        .thenReturn(Map.of("session", session, "studentPoints", 118));

    mockMvc
        .perform(
            post("/api/sessions/1/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pointsUsed\":20,\"actualHours\":1}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.session.status").value("COMPLETED"))
        .andExpect(jsonPath("$.session.actualHours").value(1))
        .andExpect(jsonPath("$.studentPoints").value(118));
  }

  @Test
  void getSessionReport_returns200And400OnInvalidRange() throws Exception {
    when(sessionService.getSessionReport("2026-12-12", "2026-12-23"))
        .thenReturn(
            Map.of(
                "from", "2026-12-12",
                "to", "2026-12-23",
                "completedCount", 6,
                "cancelledCount", 3,
                "cancellationRate", 33,
                "revenue", 2350000));
    when(sessionService.getSessionReport("2026-12-25", "2026-12-20"))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "from date must not be after to date"));

    mockMvc
        .perform(get("/api/reports/sessions").param("from", "2026-12-12").param("to", "2026-12-23"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedCount").value(6))
        .andExpect(jsonPath("$.cancelledCount").value(3))
        .andExpect(jsonPath("$.cancellationRate").value(33))
        .andExpect(jsonPath("$.revenue").value(2350000));

    mockMvc
        .perform(get("/api/reports/sessions").param("from", "2026-12-25").param("to", "2026-12-20"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("from date must not be after to date"));
  }
}
