package com.carrental.identity.adapter.in.rest.client;

import com.carrental.identity.adapter.in.rest.client.request.UpdateBankAccountRequest;
import com.carrental.identity.adapter.in.rest.client.response.BankAccountResponse;
import com.carrental.identity.application.command.UpdateBankAccountCommand;
import com.carrental.identity.application.port.in.GetBankAccountUseCase;
import com.carrental.identity.application.port.in.UpdateBankAccountUseCase;
import com.carrental.shared.api.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** BR-214: singleton /me, không nhận chủ trong path/body và không thay cấu trúc envelope. */
@RestController
@RequestMapping(path = "/api/v1/client/accounts/me/bank-account", produces = MediaType.APPLICATION_JSON_VALUE)
class ClientBankAccountController {
    private final GetBankAccountUseCase reads;
    private final UpdateBankAccountUseCase writes;
    ClientBankAccountController(GetBankAccountUseCase reads, UpdateBankAccountUseCase writes) {
        this.reads = reads; this.writes = writes;
    }
    @GetMapping
    ResponseEntity<ApiResponse<BankAccountResponse>> get() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(BankAccountResponse.fromDomain(reads.get())));
    }
    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ApiResponse<BankAccountResponse>> update(@RequestBody UpdateBankAccountRequest request) {
        var command = UpdateBankAccountCommand.from(request.bankCode(), request.accountNumber(), request.accountHolder());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(BankAccountResponse.fromDomain(writes.update(command))));
    }
}
