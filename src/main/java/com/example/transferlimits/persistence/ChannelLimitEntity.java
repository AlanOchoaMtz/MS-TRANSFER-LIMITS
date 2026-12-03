package com.example.transferlimits.persistence;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Per-operation and daily limit of one account on one channel. */
@Entity
@Table(name = "channel_limit")
public class ChannelLimitEntity {

  @EmbeddedId private ChannelLimitKey id;
  private BigDecimal perOperationLimit;
  private BigDecimal dailyLimit;

  protected ChannelLimitEntity() {}

  public ChannelLimitEntity(
      ChannelLimitKey id, BigDecimal perOperationLimit, BigDecimal dailyLimit) {
    this.id = id;
    this.perOperationLimit = perOperationLimit;
    this.dailyLimit = dailyLimit;
  }

  public BigDecimal getPerOperationLimit() {
    return perOperationLimit;
  }

  public BigDecimal getDailyLimit() {
    return dailyLimit;
  }
}
