package com.example.transferlimits.error;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Renders every error as RFC 9457 {@code application/problem+json}. Spring MVC already builds the
 * problem for framework exceptions and for {@link ErrorCode#exception}; this class adds the stable
 * {@code code} and the OpenTelemetry {@code traceId} to all of them.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  /** Code for framework 4xx other than 400: unknown path, wrong method or media type. */
  static final String UNSUPPORTED = "UNSUPPORTED_REQUEST";

  private final ObjectProvider<Tracer> tracer;

  public ApiExceptionHandler(ObjectProvider<Tracer> tracer) {
    this.tracer = tracer;
  }

  /** Path and body constraints declared in the OpenAPI contract. */
  @ExceptionHandler(ConstraintViolationException.class)
  ResponseEntity<Object> handleConstraintViolation(
      ConstraintViolationException ex, WebRequest request) {
    // Built from the violations, not ex.getMessage(), which exposes Java method names.
    String reason =
        ex.getConstraintViolations().stream()
            .map(violation -> leafName(violation.getPropertyPath()) + " " + violation.getMessage())
            .sorted()
            .collect(Collectors.joining("; "));
    ProblemDetail problem = ErrorCode.VALIDATION_ERROR.problem(Map.of("reason", reason));
    return handleExceptionInternal(ex, problem, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);
  }

  /** Anything unexpected: logged with its stack trace, returned without internal details. */
  @ExceptionHandler(Exception.class)
  ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
    log.error("Unexpected error", ex);
    ProblemDetail problem = ErrorCode.INTERNAL_ERROR.problem(Map.of());
    return handleExceptionInternal(
        ex, problem, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
  }

  @Override
  protected ResponseEntity<Object> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
    if (body instanceof ProblemDetail problem) {
      // Problems built by ErrorCode already carry a code; framework ones (bad JSON, unknown path,
      // wrong method or media type) do not.
      if (problem.getProperties() == null) {
        problem.setProperty(
            "code", statusCode.value() == 400 ? ErrorCode.VALIDATION_ERROR.name() : UNSUPPORTED);
      }
      traceId().ifPresent(traceId -> problem.setProperty("traceId", traceId));
    }
    return super.createResponseEntity(body, headers, statusCode, request);
  }

  private static String leafName(Path path) {
    String name = "";
    for (Path.Node node : path) {
      name = node.getName();
    }
    return name;
  }

  private Optional<String> traceId() {
    return Optional.ofNullable(tracer.getIfAvailable())
        .map(Tracer::currentSpan)
        .map(Span::context)
        .map(TraceContext::traceId);
  }
}
