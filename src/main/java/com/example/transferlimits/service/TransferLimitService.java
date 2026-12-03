package com.example.transferlimits.service;

import com.example.transferlimits.api.generated.model.AccountLimitsResponse;
import com.example.transferlimits.api.generated.model.Channel;
import com.example.transferlimits.api.generated.model.ChannelLimitStatus;
import com.example.transferlimits.api.generated.model.TransferValidationRequest;
import com.example.transferlimits.api.generated.model.TransferValidationResponse;
import com.example.transferlimits.api.generated.model.UpdateChannelLimitRequest;
import com.example.transferlimits.error.ErrorCode;
import com.example.transferlimits.persistence.ChannelLimitEntity;
import com.example.transferlimits.persistence.ChannelLimitKey;
import com.example.transferlimits.persistence.ChannelLimitRepository;
import com.example.transferlimits.persistence.ChannelLimitView;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Business rules for account limits and transfer validation. */
@Service
public class TransferLimitService {

  private static final int MONEY_SCALE = 2;
  private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(MONEY_SCALE);

  private final ChannelLimitRepository repository;
  private final Clock clock;

  public TransferLimitService(ChannelLimitRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  /** Limits of every configured channel with today's consumption. */
  public AccountLimitsResponse getLimits(String accountId) {
    LocalDate today = LocalDate.now(clock);
    List<ChannelLimitStatus> channels =
        repository.findStatus(accountId, today).stream()
            .map(TransferLimitService::toStatus)
            .toList();
    if (channels.isEmpty()) {
      throw ErrorCode.LIMITS_NOT_FOUND.exception(Map.of("accountId", accountId));
    }
    return new AccountLimitsResponse(accountId, today, channels);
  }

  /** Creates or replaces the limits of one channel and returns its status for today. */
  public ChannelLimitStatus updateLimit(
      String accountId, Channel channel, UpdateChannelLimitRequest request) {
    BigDecimal perOperationLimit = money(request.getPerOperationLimit(), "perOperationLimit");
    BigDecimal dailyLimit = money(request.getDailyLimit(), "dailyLimit");
    if (perOperationLimit.compareTo(dailyLimit) > 0) {
      throw invalid("perOperationLimit must not exceed dailyLimit.");
    }
    repository.save(
        new ChannelLimitEntity(
            new ChannelLimitKey(accountId, channel), perOperationLimit, dailyLimit));
    return statusOf(accountId, channel);
  }

  /**
   * Approves the transfer and consumes the daily limit, or throws a 422 problem. The consumption is
   * a single atomic statement, so concurrent validations can never exceed the daily limit.
   */
  public TransferValidationResponse validate(String accountId, TransferValidationRequest request) {
    Channel channel = request.getChannel();
    BigDecimal amount = money(request.getAmount(), "amount");
    ChannelLimitEntity limit =
        repository
            .findById(new ChannelLimitKey(accountId, channel))
            .orElseThrow(() ->
                ErrorCode.LIMITS_NOT_FOUND.exception(
                    Map.of("accountId", accountId, "channel", channel)));

    if (amount.compareTo(limit.getPerOperationLimit()) > 0) {
      throw ErrorCode.PER_OPERATION_LIMIT_EXCEEDED.exception(
          Map.of("amount", amount, "channel", channel, "limit", limit.getPerOperationLimit()));
    }

    BigDecimal consumed =
        repository
            .consume(accountId, channel.name(), LocalDate.now(clock), amount)
            .orElseThrow(() ->
                ErrorCode.DAILY_LIMIT_EXCEEDED.exception(
                    Map.of(
                        "amount",
                        amount,
                        "channel",
                        channel,
                        "limit",
                        limit.getDailyLimit(),
                        "remaining",
                        statusOf(accountId, channel).getRemainingToday())));

    return new TransferValidationResponse(
        true, channel, amount, consumed, limit.getDailyLimit().subtract(consumed));
  }

  private ChannelLimitStatus statusOf(String accountId, Channel channel) {
    return getLimits(accountId).getChannels().stream()
        .filter(status -> status.getChannel() == channel)
        .findFirst()
        .orElseThrow();
  }

  private static ChannelLimitStatus toStatus(ChannelLimitView view) {
    return new ChannelLimitStatus(
        Channel.valueOf(view.getChannel()),
        view.getPerOperationLimit(),
        view.getDailyLimit(),
        view.getConsumed(),
        // Never negative: a PUT may lower the daily limit below what was already used today.
        view.getDailyLimit().subtract(view.getConsumed()).max(ZERO));
  }

  /** Rejects amounts with more than 2 decimals and normalizes the scale to 2. */
  private static BigDecimal money(BigDecimal value, String field) {
    if (value.stripTrailingZeros().scale() > MONEY_SCALE) {
      throw invalid(field + " must have at most 2 decimals.");
    }
    return value.setScale(MONEY_SCALE);
  }

  private static RuntimeException invalid(String reason) {
    return ErrorCode.VALIDATION_ERROR.exception(Map.of("reason", reason));
  }
}
