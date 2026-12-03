package com.example.transferlimits.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

class ErrorCodeTest {

  @Test
  void buildsAnRfc9457ProblemFromTheTemplate() {
    ProblemDetail problem =
        ErrorCode.DAILY_LIMIT_EXCEEDED.problem(
            Map.of(
                "amount", "600.00", "channel", "WEB", "limit", "10000.00", "remaining", "500.00"));

    assertThat(problem.getStatus()).isEqualTo(422);
    assertThat(problem.getTitle()).isEqualTo("Daily limit exceeded");
    assertThat(problem.getType()).isEqualTo(URI.create("urn:problem-type:daily-limit-exceeded"));
    assertThat(problem.getDetail())
        .isEqualTo(
            "Transfer of 600.00 MXN exceeds the WEB daily limit of 10000.00 MXN;"
                + " remaining today: 500.00 MXN.");
    assertThat(problem.getProperties()).containsEntry("code", "DAILY_LIMIT_EXCEEDED");
  }

  @Test
  void usesTheTemplateDefaultWhenAValueIsMissing() {
    assertThat(ErrorCode.LIMITS_NOT_FOUND.problem(Map.of("accountId", "1")).getDetail())
        .isEqualTo("No limits configured for account 1 on any channel.");
  }

  @Test
  void neverInterpolatesPlaceholdersInsideValues() {
    String detail =
        ErrorCode.VALIDATION_ERROR
            .problem(Map.of("reason", "${java:version} ${reason}"))
            .getDetail();

    assertThat(detail).isEqualTo("${java:version} ${reason}");
  }

  @Test
  void exceptionCarriesTheStatusAndTheProblem() {
    ErrorResponseException ex = ErrorCode.INTERNAL_ERROR.exception(Map.of());

    assertThat(ex.getStatusCode().value()).isEqualTo(500);
    assertThat(ex.getBody().getDetail()).isEqualTo("An unexpected error occurred.");
  }
}
