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
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.service.SessionService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({SessionController.class, GlobalExceptionHandler.class})
class SessionControllerSpec02Test {

  @Autowired private MockMvc mockMvc;

  @MockBean private SessionService sessionService;

  @Test
  void extendSession_returns200WithSessionFeeAndHistory() throws Exception {
    Tutor tutor = new Tutor();
    tutor.setId(3L);
    Student student = new Student();
    student.setId(4L);
    TutoringSession session = new TutoringSession();
    session.setId(8L);
    session.setTutor(tutor);
    session.setStudent(student);
    session.setHours(4);
    session.setExtensionCount(1);
    session.setExtensionFee(450000);
    session.setStatus(SessionStatus.CONFIRMED);

    SessionExtension ext = new SessionExtension();
    ext.setId(1L);
    ext.setSessionId(8L);
    ext.setOldEndTime(LocalTime.of(17, 0));
    ext.setNewEndTime(LocalTime.of(19, 0));
    ext.setExtraHours(2);
    ext.setFee(450000);
    ext.setCreatedDate(LocalDate.of(2026, 12, 23));

    when(sessionService.extendSession(eq(8L), any()))
        .thenReturn(Map.of("session", session, "fee", 450000, "history", List.of(ext)));

    mockMvc
        .perform(
            post("/api/sessions/8/extend")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"extraHours\":2}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.session.id").value(8))
        .andExpect(jsonPath("$.fee").value(450000))
        .andExpect(jsonPath("$.history[0].extraHours").value(2));
  }

  @Test
  void extendSession_invalidRequestReturns400ApiError() throws Exception {
    when(sessionService.extendSession(eq(8L), any()))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be 1 or 2"));

    mockMvc
        .perform(
            post("/api/sessions/8/extend")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"extraHours\":\"1\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("extraHours must be 1 or 2"));
  }

  @Test
  void getExtensionHistory_returns200And404WhenMissing() throws Exception {
    when(sessionService.getExtensionHistory(7L)).thenReturn(List.of());
    when(sessionService.getExtensionHistory(999L))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Session not found"));

    mockMvc
        .perform(get("/api/sessions/7/extensions"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history").isArray());

    mockMvc
        .perform(get("/api/sessions/999/extensions"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Session not found"));
  }
}
