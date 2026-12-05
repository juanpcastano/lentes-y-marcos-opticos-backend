package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AdminOrderDetailDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AdminOrderSummaryDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderAddressDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderDetailDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderItemDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderSummaryDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.PageResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSession;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionItem;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Order;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderItem;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Payment;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentProvider;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.OrderRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.PaymentRepository;

import lombok.AllArgsConstructor;

/**
 * Pedidos. La creación definitiva ocurre únicamente a partir de una sesión de
 * checkout cuyo pago ya fue confirmado; la Fase 5 llamará al mismo método
 * desde el webhook de Wompi.
 */
@Service
@AllArgsConstructor
public class OrderService {

	private static final int MAX_PAGE_SIZE = 100;
	private static final Map<String, String> ADMIN_ORDER_SORT_FIELDS = Map.of(
			"orderNumber", "orderNumber",
			"customerPhone", "user.phoneE164",
			"status", "status",
			"deliveryMethod", "deliveryMethod",
			"itemCount", "itemCount",
			"total", "total",
			"createdAt", "createdAt");

	private final OrderRepository orderRepository;
	private final PaymentRepository paymentRepository;
	private final AuthService authService;

	@Transactional(readOnly = true)
	public PageResponse<OrderSummaryDto> listUserOrders(int page, int size) {
		User user = authService.currentUser();
		Page<Order> result = orderRepository.findByUser_Id(user.getId(), pageRequest(page, size));
		List<OrderSummaryDto> content = result.getContent().stream()
				.map(this::toSummary)
				.toList();
		return new PageResponse<>(content, result.getNumber(), result.getSize(),
				result.getTotalElements(), result.getTotalPages());
	}

	@Transactional(readOnly = true)
	public OrderDetailDto getUserOrder(UUID id) {
		User user = authService.currentUser();
		Order order = orderRepository.findDetailByIdAndUserId(id, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pedido no encontrado"));
		return toDetail(order);
	}

	@Transactional(readOnly = true)
	public PageResponse<AdminOrderSummaryDto> listAdminOrders(OrderStatus status, String search,
			String sort, int page, int size) {
		String query = search == null ? null : search.trim();
		Pageable pageable = pageRequest(page, size, resolveAdminSort(sort));
		Page<Order> result;
		if (status != null && query != null && !query.isBlank()) {
			result = orderRepository.findByStatusAndOrderNumberContainingIgnoreCase(status, query, pageable);
		} else if (status != null) {
			result = orderRepository.findByStatus(status, pageable);
		} else if (query != null && !query.isBlank()) {
			result = orderRepository.findByOrderNumberContainingIgnoreCase(query, pageable);
		} else {
			result = orderRepository.findAll(pageable);
		}
		List<AdminOrderSummaryDto> content = result.getContent().stream()
				.map(this::toAdminSummary)
				.toList();
		return new PageResponse<>(content, result.getNumber(), result.getSize(),
				result.getTotalElements(), result.getTotalPages());
	}

	@Transactional(readOnly = true)
	public AdminOrderDetailDto getAdminOrder(UUID id) {
		Order order = orderRepository.findDetailById(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pedido no encontrado"));
		return toAdminDetail(order);
	}

	/**
	 * Crea el pedido y el pago aprobado a partir de una sesión validada. Es
	 * idempotente por la referencia única del pago y por la sesión completada.
	 */
	@Transactional
	public Order createFromSession(CheckoutSession session, PaymentProvider provider,
			String providerTransactionId, LocalDateTime paidAt) {
		if (session.getCompletedOrder() != null) {
			return session.getCompletedOrder();
		}
		if (session.getStatus() == CheckoutSessionStatus.COMPLETED) {
			throw new ApiException(HttpStatus.CONFLICT,
					"El pedido de esta sesión ya fue creado");
		}
		if (session.getStatus() == CheckoutSessionStatus.CANCELLED) {
			throw new ApiException(HttpStatus.CONFLICT,
					"La sesión de checkout fue cancelada");
		}
		if (session.getItems() == null || session.getItems().isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"La sesión de checkout no tiene productos");
		}

		Order order = new Order();
		order.setUser(session.getUser());
		order.setOrderNumber(nextOrderNumber());
		order.setStatus(OrderStatus.PAID);
		order.setDeliveryMethod(session.getDeliveryMethod());
		order.setRecipientName(session.getRecipientName());
		order.setContactPhone(session.getContactPhone());
		order.setAddressLabel(session.getAddressLabel());
		order.setAddressStreet(session.getAddressStreet());
		order.setAddressDetails(session.getAddressDetails());
		order.setAddressCity(session.getAddressCity());
		order.setSoftixClientId(session.getSoftixClientId());
		order.setCurrency(session.getCurrency());
		order.setPaidAt(paidAt);

		for (CheckoutSessionItem item : session.getItems()) {
			OrderItem line = new OrderItem();
			line.setProduct(item.getProduct());
			line.setSku(item.getSku());
			line.setProductName(item.getProductName());
			line.setBrand(item.getBrand());
			line.setReference(item.getReference());
			line.setColor(item.getColor());
			line.setImageUrl(item.getImageUrl());
			line.setUnitPrice(item.getUnitPrice());
			line.setQuantity(item.getQuantity());
			line.setLineTotal(item.getLineTotal());
			order.addItem(line);
		}

		order.setItemCount(order.getItems().size());
		order.setSubtotal(session.getSubtotal());
		order.setShippingCost(session.getShippingCost());
		order.setTotal(session.getTotal());
		orderRepository.save(order);

		Payment payment = new Payment();
		payment.setOrder(order);
		payment.setProvider(provider);
		payment.setReference(session.getReference());
		payment.setProviderTransactionId(providerTransactionId);
		payment.setStatus(PaymentStatus.APPROVED);
		payment.setAmount(session.getTotal());
		payment.setCurrency(session.getCurrency());
		payment.setPaidAt(paidAt);
		paymentRepository.save(payment);

		// La sesión queda completada en la misma transacción, de modo que el
		// webhook de Wompi de la Fase 5 herede la misma idempotencia.
		session.setStatus(CheckoutSessionStatus.COMPLETED);
		session.setCompletedOrder(order);
		session.setCompletedAt(java.time.Instant.now());
		return order;
	}

	private String nextOrderNumber() {
		Long sequence = orderRepository.nextOrderNumber();
		long value = sequence == null ? 1L : sequence;
		return String.format("ORD-%06d", value);
	}

	private Pageable pageRequest(int page, int size) {
		return pageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	private Pageable pageRequest(int page, int size, Sort sort) {
		int safePage = Math.max(page, 0);
		int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
		return PageRequest.of(safePage, safeSize, sort);
	}

	private Sort resolveAdminSort(String sort) {
		Sort fallback = Sort.by(Sort.Direction.DESC, "createdAt");
		if (sort == null || sort.isBlank()) {
			return fallback;
		}
		String[] parts = sort.split(",", 2);
		String field = ADMIN_ORDER_SORT_FIELDS.get(parts[0].trim());
		if (field == null) {
			return fallback;
		}
		Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
				? Sort.Direction.ASC
				: Sort.Direction.DESC;
		return Sort.by(direction, field);
	}

	private OrderSummaryDto toSummary(Order order) {
		return new OrderSummaryDto(order.getId(), order.getOrderNumber(), order.getStatus(),
				order.getDeliveryMethod(), order.getTotal(), order.getCurrency(),
				order.getCreatedAt(), order.getItemCount());
	}

	private AdminOrderSummaryDto toAdminSummary(Order order) {
		return new AdminOrderSummaryDto(order.getId(), order.getOrderNumber(),
				order.getUser().getPhoneE164(), order.getStatus(), order.getDeliveryMethod(),
				order.getTotal(), order.getCurrency(), order.getCreatedAt(),
				order.getItemCount());
	}

	private OrderDetailDto toDetail(Order order) {
		return new OrderDetailDto(order.getId(), order.getOrderNumber(), order.getStatus(),
				order.getDeliveryMethod(), order.getRecipientName(), order.getContactPhone(),
				addressSnapshot(order), order.getSubtotal(), order.getShippingCost(),
				order.getTotal(), order.getCurrency(), order.getPaidAt(), order.getCreatedAt(),
				items(order));
	}

	private AdminOrderDetailDto toAdminDetail(Order order) {
		return new AdminOrderDetailDto(order.getId(), order.getOrderNumber(),
				order.getUser().getPhoneE164(), order.getStatus(), order.getDeliveryMethod(),
				order.getRecipientName(), order.getContactPhone(), addressSnapshot(order),
				order.getSubtotal(), order.getShippingCost(), order.getTotal(),
				order.getCurrency(), order.getPaidAt(), order.getCreatedAt(), items(order));
	}

	private OrderAddressDto addressSnapshot(Order order) {
		if (order.getDeliveryMethod() != DeliveryMethod.DELIVERY) {
			return null;
		}
		return new OrderAddressDto(order.getAddressLabel(), order.getAddressStreet(),
				order.getAddressDetails(), order.getAddressCity());
	}

	private List<OrderItemDto> items(Order order) {
		return order.getItems().stream()
				.map(item -> new OrderItemDto(item.getId(), item.getSku(), item.getProductName(),
						item.getBrand(), item.getReference(), item.getColor(), item.getImageUrl(),
						item.getUnitPrice(), item.getQuantity(), item.getLineTotal()))
				.toList();
	}
}
