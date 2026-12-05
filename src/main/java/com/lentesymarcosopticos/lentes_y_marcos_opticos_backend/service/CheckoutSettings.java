package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.Getter;

/** Configuración del checkout previo al pago. */
@Component
@Getter
public class CheckoutSettings {

	private final long sessionTtlMinutes;
	private final long sessionRetentionDays;
	private final BigDecimal shippingCost;
	private final boolean mockPaymentEnabled;

	public CheckoutSettings(
			@Value("${checkout.session-ttl-minutes:15}") long sessionTtlMinutes,
			@Value("${checkout.session-retention-days:7}") long sessionRetentionDays,
			@Value("${checkout.shipping-cost:0}") BigDecimal shippingCost,
			@Value("${checkout.mock-payment-enabled:false}") boolean mockPaymentEnabled) {
		this.sessionTtlMinutes = Math.max(1, sessionTtlMinutes);
		this.sessionRetentionDays = Math.max(1, sessionRetentionDays);
		this.shippingCost = shippingCost == null ? BigDecimal.ZERO : shippingCost;
		this.mockPaymentEnabled = mockPaymentEnabled;
	}
}
