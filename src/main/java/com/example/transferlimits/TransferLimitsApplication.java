package com.example.transferlimits;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** Entry point of MS-TRANSFER-LIMITS. */
@SpringBootApplication
public class TransferLimitsApplication {

  public static void main(String[] args) {
    SpringApplication.run(TransferLimitsApplication.class, args);
  }

  /** Defines the business day used for daily limits. */
  @Bean
  Clock clock(@Value("${transfer-limits.time-zone}") ZoneId zone) {
    return Clock.system(zone);
  }
}
