package com.example.transferlimits.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Access to limits and daily consumption. */
public interface ChannelLimitRepository extends JpaRepository<ChannelLimitEntity, ChannelLimitKey> {

  /** Limits of every configured channel of the account, with the amount consumed on {@code day}. */
  @Query(
      nativeQuery = true,
      value =
          """
          SELECT l.channel             AS "channel",
                 l.per_operation_limit AS "perOperationLimit",
                 l.daily_limit         AS "dailyLimit",
                 COALESCE(u.consumed, 0.00) AS "consumed"
            FROM channel_limit l
            LEFT JOIN daily_usage u
              ON u.account_id = l.account_id AND u.channel = l.channel AND u.usage_date = :day
           WHERE l.account_id = :accountId
           ORDER BY l.channel
          """)
  List<ChannelLimitView> findStatus(
      @Param("accountId") String accountId, @Param("day") LocalDate day);

  /**
   * Adds {@code amount} to the consumption of the day only if the result stays within the channel's
   * current daily limit (read in the same statement, so a concurrent PUT is honoured). The caller
   * must have checked {@code amount <= perOperationLimit <= dailyLimit} (the latter is a DB
   * constraint). It is one atomic statement: concurrent calls on the same row are serialized by
   * PostgreSQL's row lock and the condition is re-evaluated on the latest value, so the limit can
   * never be exceeded.
   *
   * @return the new consumption, or empty if the amount does not fit in the daily limit
   */
  @Transactional
  @Query(
      nativeQuery = true,
      value =
          """
          INSERT INTO daily_usage (account_id, channel, usage_date, consumed)
          VALUES (:accountId, :channel, :day, :amount)
          ON CONFLICT (account_id, channel, usage_date) DO UPDATE
             SET consumed = daily_usage.consumed + EXCLUDED.consumed
           WHERE daily_usage.consumed + EXCLUDED.consumed <=
                 (SELECT daily_limit FROM channel_limit
                   WHERE account_id = :accountId AND channel = :channel)
          RETURNING consumed
          """)
  Optional<BigDecimal> consume(
      @Param("accountId") String accountId,
      @Param("channel") String channel,
      @Param("day") LocalDate day,
      @Param("amount") BigDecimal amount);
}
