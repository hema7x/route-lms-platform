package com.route.lms.payment.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.payment.dto.CheckoutResponse;
import com.route.lms.payment.dto.PaymentRequest;
import com.route.lms.payment.dto.PaymentResponse;
import com.route.lms.payment.dto.PaymentSettingsRequest;
import com.route.lms.payment.dto.PaymentSettingsResponse;
import com.route.lms.payment.dto.RejectRequest;
import com.route.lms.payment.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    public List<PaymentResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.list(user);
    }

    @GetMapping("/cohorts/{id}/checkout")
    @PreAuthorize("hasRole('STUDENT')")
    public CheckoutResponse checkout(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.checkout(id, user.id());
    }

    @PostMapping("/cohorts/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public PaymentResponse send(@PathVariable Long id, @Valid @RequestBody PaymentRequest request,
                                @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.send(id, request.fileId(), user.id());
    }

    @PostMapping("/payments/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public PaymentResponse approve(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.approve(id, user.id());
    }

    @PostMapping("/payments/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public PaymentResponse reject(@PathVariable Long id, @Valid @RequestBody RejectRequest request,
                                  @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.reject(id, request.reason(), user.id());
    }

    @GetMapping("/admin/payment-settings")
    @PreAuthorize("hasRole('ADMIN')")
    public PaymentSettingsResponse settings() {
        return paymentService.settings();
    }

    @PutMapping("/admin/payment-settings")
    @PreAuthorize("hasRole('ADMIN')")
    public PaymentSettingsResponse saveSettings(@Valid @RequestBody PaymentSettingsRequest request) {
        return paymentService.saveSettings(request.instructions());
    }
}
