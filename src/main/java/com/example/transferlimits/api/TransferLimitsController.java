package com.example.transferlimits.api;

import com.example.transferlimits.api.generated.TransferLimitsApi;
import com.example.transferlimits.api.generated.model.AccountLimitsResponse;
import com.example.transferlimits.api.generated.model.Channel;
import com.example.transferlimits.api.generated.model.ChannelLimitStatus;
import com.example.transferlimits.api.generated.model.TransferValidationRequest;
import com.example.transferlimits.api.generated.model.TransferValidationResponse;
import com.example.transferlimits.api.generated.model.UpdateChannelLimitRequest;
import com.example.transferlimits.service.TransferLimitService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** HTTP adapter for the contract-generated {@link TransferLimitsApi}. */
@RestController
public class TransferLimitsController implements TransferLimitsApi {

  private final TransferLimitService service;

  public TransferLimitsController(TransferLimitService service) {
    this.service = service;
  }

  @Override
  public ResponseEntity<AccountLimitsResponse> getAccountLimits(String accountId) {
    return ResponseEntity.ok(service.getLimits(accountId));
  }

  @Override
  public ResponseEntity<ChannelLimitStatus> updateChannelLimit(
      String accountId, Channel channelId, UpdateChannelLimitRequest request) {
    return ResponseEntity.ok(service.updateLimit(accountId, channelId, request));
  }

  @Override
  public ResponseEntity<TransferValidationResponse> validateTransfer(
      String accountId, TransferValidationRequest request) {
    return ResponseEntity.ok(service.validate(accountId, request));
  }
}
