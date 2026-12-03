package com.example.transferlimits.error;

import java.net.URI;
import java.util.Map;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Every error the service returns, with its HTTP status and its RFC 9457 title. The detail is
 * rendered from a template with Apache Commons Text.
 */
public enum ErrorCode {
  VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Invalid request", "${reason}"),
  LIMITS_NOT_FOUND(
      HttpStatus.NOT_FOUND,
      "Limits not found",
      "No limits configured for account ${accountId} on ${channel:-any channel}."),
  PER_OPERATION_LIMIT_EXCEEDED(
      HttpStatus.UNPROCESSABLE_CONTENT,
      "Per-operation limit exceeded",
      "Transfer of ${amount} MXN exceeds the ${channel} per-operation limit of ${limit} MXN."),
  DAILY_LIMIT_EXCEEDED(
      HttpStatus.UNPROCESSABLE_CONTENT,
      "Daily limit exceeded",
      "Transfer of ${amount} MXN exceeds the ${channel} daily limit of ${limit} MXN;"
          + " remaining today: ${remaining} MXN."),
  INTERNAL_ERROR(
      HttpStatus.INTERNAL_SERVER_ERROR, "Internal error", "An unexpected error occurred.");

  private final HttpStatus status;
  private final String title;
  private final String template;

  ErrorCode(HttpStatus status, String title, String template) {
    this.status = status;
    this.title = title;
    this.template = template;
  }

  /** Builds the problem, filling the template with {@code values}. */
  public ProblemDetail problem(Map<String, ?> values) {
    // Values are inserted literally: a value containing "${...}" is never interpolated.
    String detail =
        new StringSubstitutor(values).setDisableSubstitutionInValues(true).replace(template);
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setType(URI.create("urn:problem-type:" + name().toLowerCase().replace('_', '-')));
    problem.setProperty("code", name());
    return problem;
  }

  /** Exception rendered by Spring MVC as the problem built from {@code values}. */
  public ErrorResponseException exception(Map<String, ?> values) {
    return new ErrorResponseException(status, problem(values), null);
  }
}
