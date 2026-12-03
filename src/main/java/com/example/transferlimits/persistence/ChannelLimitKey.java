package com.example.transferlimits.persistence;

import com.example.transferlimits.api.generated.model.Channel;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.io.Serializable;

/** Primary key of {@link ChannelLimitEntity}. */
@Embeddable
public record ChannelLimitKey(String accountId, @Enumerated(EnumType.STRING) Channel channel)
    implements Serializable {}
