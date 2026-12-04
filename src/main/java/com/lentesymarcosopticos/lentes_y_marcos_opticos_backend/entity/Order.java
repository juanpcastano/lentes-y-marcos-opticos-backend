package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity;

import java.math.BigDecimal;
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
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Pedido persistente. Solo se crea después de confirmar el pago. Los datos de
 * entrega y de producto se guardan como snapshots.
 */
@Entity
@Table(name = "orders")
@NoArgsConstructor
@Getter
@Setter
public class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "order_number", nullable = false, unique = true, length = 20)
	private String orderNumber;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private OrderStatus status;

	@Enumerated(EnumType.STRING)
	@Column(name = "delivery_method", nullable = false, length = 20)
	private DeliveryMethod deliveryMethod;

	@Column(name = "recipient_name", length = 150)
	private String recipientName;

	@Column(name = "contact_phone", length = 20)
	private String contactPhone;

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

	@Column(name = "item_count", nullable = false)
	private int itemCount;

	@Column(name = "shipping_cost", nullable = false, precision = 14, scale = 2)
	private BigDecimal shippingCost = BigDecimal.ZERO;

	@Column(nullable = false, precision = 14, scale = 2)
	private BigDecimal total;

	@Column(nullable = false, length = 3)
	private String currency = "COP";

	@Column(name = "softix_client_id", length = 100)
	private String softixClientId;

	@Column(name = "softix_sale_id", length = 100)
	private String softixSaleId;

	@Column(name = "paid_at")
	private LocalDateTime paidAt;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(nullable = false)
	private LocalDateTime updatedAt;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<OrderItem> items = new ArrayList<>();

	public void addItem(OrderItem item) {
		items.add(item);
		item.setOrder(this);
	}
}
