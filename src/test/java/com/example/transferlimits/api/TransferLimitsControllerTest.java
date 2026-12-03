package com.example.transferlimits.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.transferlimits.api.generated.model.AccountLimitsResponse;
import com.example.transferlimits.api.generated.model.Channel;
import com.example.transferlimits.api.generated.model.ChannelLimitStatus;
import com.example.transferlimits.api.generated.model.TransferValidationResponse;
import com.example.transferlimits.error.ErrorCode;
import com.example.transferlimits.service.TransferLimitService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** HTTP layer: contract validation, status codes and RFC 9457 bodies. The service is mocked. */
@WebMvcTest(TransferLimitsController.class)
class TransferLimitsControllerTest {

  private static final String BASE = "/api/v1/accounts/1000000001";
  private static final MediaType PROBLEM = MediaType.APPLICATION_PROBLEM_JSON;

  @Autowired private MockMvc mvc;
  @MockitoBean private TransferLimitService service;
  @MockitoBean private Tracer tracer;

  private static final ChannelLimitStatus WEB_STATUS =
      new ChannelLimitStatus(
          Channel.WEB,
          new BigDecimal("5000.00"),
          new BigDecimal("10000.00"),
          new BigDecimal("0.00"),
          new BigDecimal("10000.00"));

  @Test
  void getLimitsReturnsTheAccountStatus() throws Exception {
    given(service.getLimits("1000000001"))
        .willReturn(
            new AccountLimitsResponse(
                "1000000001", LocalDate.of(2026, 12, 1), List.of(WEB_STATUS)));

    mvc.perform(get(BASE + "/limits"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.date").value("2026-12-01"))
        .andExpect(jsonPath("$.channels[0].channel").value("WEB"))
        .andExpect(jsonPath("$.channels[0].remainingToday").value(10000.00));
  }

  @Test
  void updateLimitReturnsTheChannelStatus() throws Exception {
    given(service.updateLimit(eq("1000000001"), eq(Channel.WEB), any())).willReturn(WEB_STATUS);

    mvc.perform(
            put(BASE + "/limits/WEB")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"perOperationLimit\":5000,\"dailyLimit\":10000}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.dailyLimit").value(10000.00));
  }

  @Test
  void validateTransferReturnsTheApproval() throws Exception {
    given(service.validate(eq("1000000001"), any()))
        .willReturn(
            new TransferValidationResponse(
                true,
                Channel.WEB,
                new BigDecimal("4000.00"),
                new BigDecimal("4000.00"),
                new BigDecimal("6000.00")));

    mvc.perform(
            post(BASE + "/transfer-validations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"channel\":\"WEB\",\"amount\":4000}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.approved").value(true))
        .andExpect(jsonPath("$.remainingToday").value(6000.00));
  }

  @Test
  void limitRejectionIsA422ProblemWithCodeAndTraceId() throws Exception {
    Span span = mock(Span.class);
    TraceContext context = mock(TraceContext.class);
    given(tracer.currentSpan()).willReturn(span);
    given(span.context()).willReturn(context);
    given(context.traceId()).willReturn("4bf92f3577b34da6a3ce929d0e0e4736");
    given(service.validate(eq("1000000001"), any()))
        .willThrow(
            ErrorCode.DAILY_LIMIT_EXCEEDED.exception(
                Map.of(
                    "amount",
                    "1500.00",
                    "channel",
                    "WEB",
                    "limit",
                    "10000.00",
                    "remaining",
                    "1000.00")));

    mvc.perform(
            post(BASE + "/transfer-validations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"channel\":\"WEB\",\"amount\":1500}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(content().contentType(PROBLEM))
        .andExpect(jsonPath("$.code").value("DAILY_LIMIT_EXCEEDED"))
        .andExpect(jsonPath("$.title").value("Daily limit exceeded"))
        .andExpect(jsonPath("$.traceId").value("4bf92f3577b34da6a3ce929d0e0e4736"));
  }

  @Test
  void invalidAccountIdIsA400Problem() throws Exception {
    mvc.perform(get("/api/v1/accounts/ACC-1/limits"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(PROBLEM))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.detail").value("accountId must match \"^[A-Za-z0-9]{1,34}$\""))
        .andExpect(jsonPath("$.traceId").doesNotExist());
  }

  @Test
  void unknownChannelInBodyIsA400ProblemWithCode() throws Exception {
    mvc.perform(
            post(BASE + "/transfer-validations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"channel\":\"ATM\",\"amount\":10}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(PROBLEM))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  @Test
  void nonJsonBodyIsA415ProblemWithCode() throws Exception {
    mvc.perform(
            post(BASE + "/transfer-validations")
                .contentType(MediaType.TEXT_PLAIN)
                .content("WEB 10"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(content().contentType(PROBLEM))
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_REQUEST"));
  }

  @Test
  void nonPositiveAmountIsA400Problem() throws Exception {
    mvc.perform(
            post(BASE + "/transfer-validations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"channel\":\"WEB\",\"amount\":0}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  @Test
  void unexpectedErrorIsA500ProblemWithoutInternalDetails() throws Exception {
    given(service.getLimits("1000000001")).willThrow(new IllegalStateException("db password=x"));

    mvc.perform(get(BASE + "/limits"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentType(PROBLEM))
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.detail").value("An unexpected error occurred."));
  }
}
