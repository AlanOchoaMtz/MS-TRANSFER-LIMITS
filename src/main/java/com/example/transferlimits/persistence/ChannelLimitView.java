package com.example.transferlimits.persistence;

import java.math.BigDecimal;

/** Read model of one channel: its limits and the amount consumed on a given day. */
public interface ChannelLimitView {

  String getChannel();

  BigDecimal getPerOperationLimit();

  BigDecimal getDailyLimit();

  BigDecimal getConsumed();
}
