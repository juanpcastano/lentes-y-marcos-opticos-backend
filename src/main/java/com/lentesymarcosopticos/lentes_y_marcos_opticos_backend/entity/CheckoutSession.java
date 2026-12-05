package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Checkout validado antes del pago. Guarda el snapshot de productos, precios y
 * entrega, pero no es un pedido ni descuenta stock. El pedido se crea solo
 * cuando el pago se confirma y se enlaza desde {@code completedOrder}.
 */
@Entity
@Table(name = "checkout_sessions")
@NoArgsConstructor
@Getter
@Setter
public class CheckoutSession {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(nullable = false, unique = true, length = 100)
	private String reference;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private CheckoutSessionStatus status = CheckoutSessionStatus.OPEN;

	@Enumerated(EnumType.STRING)
	@Column(name = "delivery_method", nullable = false, length = 20)
	private DeliveryMethod deliveryMethod;

	@Column(name = "recipient_name", length = 150)
	private String recipientName;

	@Column(name = "contact_phone", length = 20)
	private String contactPhone;

	@Column(name = "softix_client_id", length = 100)
	private String softixClientId;

	@Column(name = "address_label", length = 60)
	private String addressLabel;

	@Column(name = "address_street", length = 255)
	private String addressStreet;

	@Column(name = "address_details", length = 255)
	private String addressDetails;

	@Column(name = "address_city", length = 100)
	private String addressCity;

	@Column(nullable = false, precision = 14, scale = 2)
	private BigDecimal subtotal;

	@Column(name = "shipping_cost", nullable = false, precision = 14, scale = 2)
	private BigDecimal shippingCost = BigDecimal.ZERO;

	@Column(nullable = false, precision = 14, scale = 2)
	private BigDecimal total;

	@Column(nullable = false, length = 3)
	private String currency = "COP";

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "completed_order_id", unique = true)
	private Order completedOrder;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(nullable = false)
	private LocalDateTime updatedAt;

	@OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<CheckoutSessionItem> items = new ArrayList<>();

	public void addItem(CheckoutSessionItem item) {
		items.add(item);
		item.setSession(this);
	}
}
