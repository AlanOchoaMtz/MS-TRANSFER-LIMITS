package com.example.transferlimits;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class TransferLimitsApplicationTest {

  @Test
  void clockUsesTheConfiguredBusinessTimeZone() {
    ZoneId mexico = ZoneId.of("America/Mexico_City");

    assertThat(new TransferLimitsApplication().clock(mexico).getZone()).isEqualTo(mexico);
  }
}
