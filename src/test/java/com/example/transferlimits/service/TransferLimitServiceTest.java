package com.example.transferlimits.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.transferlimits.api.generated.model.AccountLimitsResponse;
import com.example.transferlimits.api.generated.model.Channel;
import com.example.transferlimits.api.generated.model.ChannelLimitStatus;
import com.example.transferlimits.api.generated.model.TransferValidationRequest;
import com.example.transferlimits.api.generated.model.TransferValidationResponse;
import com.example.transferlimits.api.generated.model.UpdateChannelLimitRequest;
import com.example.transferlimits.persistence.ChannelLimitEntity;
import com.example.transferlimits.persistence.ChannelLimitKey;
import com.example.transferlimits.persistence.ChannelLimitRepository;
import com.example.transferlimits.persistence.ChannelLimitView;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.AbstractStringAssert;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

@ExtendWith(MockitoExtension.class)
class TransferLimitServiceTest {

  private static final String ACCOUNT = "1000000001";
  private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
  // 05:00 UTC is still the previous day in Mexico City: the business day must follow the zone.
  private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T05:00:00Z"), MEXICO);
  private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);
  private static final ChannelLimitKey WEB_KEY = new ChannelLimitKey(ACCOUNT, Channel.WEB);

  @Mock private ChannelLimitRepository repository;
  private TransferLimitService service;

  @BeforeEach
  void setUp() {
    service = new TransferLimitService(repository, CLOCK);
  }

  @Test
  void getLimitsReturnsEveryChannelWithRemainingForToday() {
    given(repository.findStatus(ACCOUNT, TODAY))
        .willReturn(List.of(view("WEB", "5000.00", "10000.00", "7500.00")));

    AccountLimitsResponse response = service.getLimits(ACCOUNT);

    assertThat(response.getAccountId()).isEqualTo(ACCOUNT);
    assertThat(response.getDate()).isEqualTo(TODAY);
    assertThat(response.getChannels())
        .containsExactly(
            new ChannelLimitStatus(
                Channel.WEB,
                amount("5000.00"),
                amount("10000.00"),
                amount("7500.00"),
                amount("2500.00")));
  }

  @Test
  void remainingIsNeverNegativeWhenTheDailyLimitWasLoweredBelowTodaysUsage() {
    given(repository.findStatus(ACCOUNT, TODAY))
        .willReturn(List.of(view("WEB", "1000.00", "2000.00", "2500.00")));

    assertThat(service.getLimits(ACCOUNT).getChannels().getFirst().getRemainingToday())
        .isEqualTo(amount("0.00"));
  }

  @Test
  void getLimitsFailsWithNotFoundWhenAccountHasNoLimits() {
    given(repository.findStatus(ACCOUNT, TODAY)).willReturn(List.of());

    assertProblem(() -> service.getLimits(ACCOUNT), 404, "LIMITS_NOT_FOUND")
        .contains("account 1000000001 on any channel");
  }

  @Test
  void updateLimitStoresNormalizedAmountsAndReturnsTodayStatus() {
    given(repository.findStatus(ACCOUNT, TODAY))
        .willReturn(
            List.of(
                view("BRANCH", "100.00", "200.00", "50.00"),
                view("WEB", "5000.00", "10000.00", "0.00")));

    ChannelLimitStatus status =
        service.updateLimit(
            ACCOUNT,
            Channel.WEB,
            new UpdateChannelLimitRequest(new BigDecimal("5000"), new BigDecimal("10000")));

    assertThat(status.getChannel()).isEqualTo(Channel.WEB);
    assertThat(status.getRemainingToday()).isEqualTo(amount("10000.00"));
    verify(repository)
        .save(
            argThat(entity ->
                entity.getPerOperationLimit().equals(amount("5000.00"))
                    && entity.getDailyLimit().equals(amount("10000.00"))));
  }

  @Test
  void updateLimitRejectsPerOperationAboveDaily() {
    assertProblem(
            () ->
                service.updateLimit(
                    ACCOUNT,
                    Channel.WEB,
                    new UpdateChannelLimitRequest(amount("20.00"), amount("10.00"))),
            400,
            "VALIDATION_ERROR")
        .contains("perOperationLimit must not exceed dailyLimit");
    verify(repository, never()).save(any());
  }

  @Test
  void updateLimitRejectsMoreThanTwoDecimals() {
    assertProblem(
            () ->
                service.updateLimit(
                    ACCOUNT,
                    Channel.WEB,
                    new UpdateChannelLimitRequest(new BigDecimal("1.001"), amount("10.00"))),
            400,
            "VALIDATION_ERROR")
        .contains("perOperationLimit must have at most 2 decimals");
  }

  @Test
  void validateApprovesAndConsumesTheDailyLimit() {
    given(repository.findById(WEB_KEY)).willReturn(Optional.of(limit("5000.00", "10000.00")));
    given(repository.consume(ACCOUNT, "WEB", TODAY, amount("4000.00")))
        .willReturn(Optional.of(amount("9000.00")));

    TransferValidationResponse response =
        service.validate(
            ACCOUNT, new TransferValidationRequest(Channel.WEB, new BigDecimal("4000")));

    assertThat(response.getApproved()).isTrue();
    assertThat(response.getAmount()).isEqualTo(amount("4000.00"));
    assertThat(response.getConsumedToday()).isEqualTo(amount("9000.00"));
    assertThat(response.getRemainingToday()).isEqualTo(amount("1000.00"));
  }

  @Test
  void validateApprovesAnAmountEqualToThePerOperationLimit() {
    given(repository.findById(WEB_KEY)).willReturn(Optional.of(limit("5000.00", "10000.00")));
    given(repository.consume(ACCOUNT, "WEB", TODAY, amount("5000.00")))
        .willReturn(Optional.of(amount("5000.00")));

    assertThat(
            service
                .validate(ACCOUNT, new TransferValidationRequest(Channel.WEB, amount("5000.00")))
                .getApproved())
        .isTrue();
  }

  @Test
  void validateRejectsAboveThePerOperationLimitWithoutConsuming() {
    given(repository.findById(WEB_KEY)).willReturn(Optional.of(limit("5000.00", "10000.00")));

    assertProblem(
            () ->
                service.validate(
                    ACCOUNT, new TransferValidationRequest(Channel.WEB, amount("5000.01"))),
            422,
            "PER_OPERATION_LIMIT_EXCEEDED")
        .contains("Transfer of 5000.01 MXN exceeds the WEB per-operation limit of 5000.00 MXN.");
    verify(repository, never()).consume(anyString(), anyString(), any(), any());
  }

  @Test
  void validateRejectsWhenTheDailyLimitWouldBeExceeded() {
    given(repository.findById(WEB_KEY)).willReturn(Optional.of(limit("5000.00", "10000.00")));
    given(repository.consume(ACCOUNT, "WEB", TODAY, amount("1500.00")))
        .willReturn(Optional.empty());
    given(repository.findStatus(ACCOUNT, TODAY))
        .willReturn(List.of(view("WEB", "5000.00", "10000.00", "9000.00")));

    assertProblem(
            () ->
                service.validate(
                    ACCOUNT, new TransferValidationRequest(Channel.WEB, amount("1500.00"))),
            422,
            "DAILY_LIMIT_EXCEEDED")
        .contains(
            "Transfer of 1500.00 MXN exceeds the WEB daily limit of 10000.00 MXN;"
                + " remaining today: 1000.00 MXN.");
  }

  @Test
  void validateFailsWithNotFoundWhenTheChannelHasNoLimits() {
    given(repository.findById(WEB_KEY)).willReturn(Optional.empty());

    assertProblem(
            () ->
                service.validate(
                    ACCOUNT, new TransferValidationRequest(Channel.WEB, amount("1.00"))),
            404,
            "LIMITS_NOT_FOUND")
        .contains("account 1000000001 on WEB");
  }

  @Test
  void validateRejectsMoreThanTwoDecimalsBeforeTouchingTheDatabase() {
    assertProblem(
            () ->
                service.validate(
                    ACCOUNT, new TransferValidationRequest(Channel.WEB, new BigDecimal("1.234"))),
            400,
            "VALIDATION_ERROR")
        .contains("amount must have at most 2 decimals");
    verify(repository, never()).findById(any());
  }

  /** Asserts the call fails with an RFC 9457 problem and returns an assertion on its detail. */
  private static AbstractStringAssert<?> assertProblem(
      ThrowingCallable call, int status, String code) {
    Throwable thrown = catchThrowable(call);
    assertThat(thrown).isInstanceOf(ErrorResponseException.class);
    ProblemDetail problem = ((ErrorResponseException) thrown).getBody();
    assertThat(problem.getStatus()).isEqualTo(status);
    assertThat(problem.getProperties()).containsEntry("code", code);
    return assertThat(problem.getDetail());
  }

  private static BigDecimal amount(String value) {
    return new BigDecimal(value);
  }

  private static ChannelLimitEntity limit(String perOperation, String daily) {
    return new ChannelLimitEntity(WEB_KEY, amount(perOperation), amount(daily));
  }

  private static ChannelLimitView view(
      String channel, String perOperation, String daily, String consumed) {
    return new ChannelLimitView() {
      @Override
      public String getChannel() {
        return channel;
      }

      @Override
      public BigDecimal getPerOperationLimit() {
        return amount(perOperation);
      }

      @Override
      public BigDecimal getDailyLimit() {
        return amount(daily);
      }

      @Override
      public BigDecimal getConsumed() {
        return amount(consumed);
      }
    };
  }
}
