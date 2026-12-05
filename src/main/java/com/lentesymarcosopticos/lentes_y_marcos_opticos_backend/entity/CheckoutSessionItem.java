package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Línea de una sesión de checkout con el snapshot validado contra Softix.
 * `product_id` es una referencia débil para no perder la historia si el
 * producto se elimina.
 */
@Entity
@Table(name = "checkout_session_items")
@NoArgsConstructor
@Getter
@Setter
public class CheckoutSessionItem {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", nullable = false)
	private CheckoutSession session;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "product_id")
	private Product product;

	@Column(nullable = false, length = 100)
	private String sku;

	@Column(name = "product_name", nullable = false, length = 255)
	private String productName;

	@Column(length = 100)
	private String brand;

	@Column(length = 100)
	private String reference;

	@Column(length = 100)
	private String color;

	@Column(name = "image_url", length = 500)
	private String imageUrl;

	@Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
	private BigDecimal unitPrice;

	@Column(name = "previous_unit_price", precision = 14, scale = 2)
	private BigDecimal previousUnitPrice;

	@Column(nullable = false)
	private Integer quantity;

	@Column(name = "requested_quantity", nullable = false)
	private Integer requestedQuantity;

	@Column(name = "available_quantity", nullable = false)
	private Integer availableQuantity;

	@Column(name = "line_total", nullable = false, precision = 14, scale = 2)
	private BigDecimal lineTotal;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private LocalDateTime createdAt;
}
