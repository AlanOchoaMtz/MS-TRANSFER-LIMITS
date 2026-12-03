package com.example.transferlimits.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.WebRequest;

class ApiExceptionHandlerTest {

  @Test
  void leavesBodiesThatAreNotProblemsUntouched() {
    ObjectProvider<Tracer> tracer = mock();
    ResponseEntity<Object> response =
        new ApiExceptionHandler(tracer)
            .createResponseEntity(
                "plain body", new HttpHeaders(), HttpStatus.BAD_REQUEST, mock(WebRequest.class));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isEqualTo("plain body");
  }
}
