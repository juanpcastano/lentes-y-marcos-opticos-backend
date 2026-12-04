package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AdminOrderDetailDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AdminOrderSummaryDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutItemRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderAddressDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderDetailDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderItemDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderSummaryDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.PageResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Address;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Order;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderItem;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Payment;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentProvider;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Product;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.ProductImage;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.ProductStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.AddressRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.OrderRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.PaymentRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.ProductRepository;

import lombok.AllArgsConstructor;

/**
 * Pedidos. En esta fase solo existe la lectura y el checkout simulado: no hay
 * endpoint público para crear pedidos sin un pago aprobado. La creación real
 * desde el webhook de Wompi se conectará en la Fase 5 reutilizando el snapshot
 * de líneas y entrega.
 */
@Service
@AllArgsConstructor
public class OrderService {

	private static final BigDecimal SHIPPING_COST = BigDecimal.ZERO;
	private static final String CURRENCY = "COP";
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
	private final ProductRepository productRepository;
	private final AddressRepository addressRepository;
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
	 * Checkout simulado. El pedido se crea en el mismo instante en que se
	 * confirma el pago mock, nunca antes. Cuando entre Wompi real, este método
	 * se sustituye por la creación desde el webhook y el endpoint desaparece.
	 */
	@Transactional
	public CheckoutResponse createMockPaidOrder(CheckoutRequest request) {
		User user = authService.currentUser();
		if (request.items() == null || request.items().isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "El carrito está vacío");
		}

		List<UUID> productIds = request.items().stream()
				.map(CheckoutItemRequest::productId)
				.toList();
		Set<UUID> uniqueIds = new HashSet<>(productIds);
		if (uniqueIds.size() != productIds.size()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "El carrito contiene productos duplicados");
		}

		Map<UUID, Product> products = productRepository.findAllWithDetailsByIdIn(productIds).stream()
				.collect(Collectors.toMap(Product::getId, Function.identity()));
		if (products.size() != productIds.size()) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"Uno o más productos del carrito ya no existen");
		}

		Address address = resolveAddress(request, user);
		BigDecimal subtotal = BigDecimal.ZERO;
		Order order = new Order();
		order.setUser(user);
		order.setOrderNumber(nextOrderNumber());
		order.setStatus(OrderStatus.PAID);
		order.setDeliveryMethod(request.deliveryMethod());
		order.setContactPhone(user.getPhoneE164());
		order.setSoftixClientId(user.getSoftixClientId());
		order.setCurrency(CURRENCY);
		order.setPaidAt(LocalDateTime.now());
		if (address != null) {
			order.setAddressLabel(address.getLabel());
			order.setAddressStreet(address.getStreet());
			order.setAddressDetails(address.getDetails());
			order.setAddressCity(address.getCity().getName());
		}

		for (CheckoutItemRequest item : request.items()) {
			Product product = products.get(item.productId());
			validateProduct(product, item.quantity());
			BigDecimal unitPrice = product.getPrice();
			BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.quantity()));
			subtotal = subtotal.add(lineTotal);

			OrderItem line = new OrderItem();
			line.setProduct(product);
			line.setSku(product.getSku());
			line.setProductName(product.getName());
			line.setBrand(product.getBrand() == null ? null : product.getBrand().getName());
			line.setReference(product.getReference());
			line.setColor(product.getColor());
			line.setImageUrl(primaryImage(product));
			line.setUnitPrice(unitPrice);
			line.setQuantity(item.quantity());
			line.setLineTotal(lineTotal);
			order.addItem(line);
		}

		order.setItemCount(order.getItems().size());
		order.setSubtotal(subtotal);
		order.setShippingCost(SHIPPING_COST);
		order.setTotal(subtotal.add(SHIPPING_COST));
		orderRepository.save(order);

		Payment payment = new Payment();
		payment.setOrder(order);
		payment.setProvider(PaymentProvider.MOCK);
		payment.setReference("MOCK-" + UUID.randomUUID());
		payment.setProviderTransactionId("MOCK-TX-" + UUID.randomUUID());
		payment.setStatus(PaymentStatus.APPROVED);
		payment.setAmount(order.getTotal());
		payment.setCurrency(CURRENCY);
		payment.setPaidAt(LocalDateTime.now());
		paymentRepository.save(payment);

		return new CheckoutResponse(order.getId(), order.getOrderNumber(), order.getStatus(),
				order.getTotal(), order.getCurrency());
	}

	private Address resolveAddress(CheckoutRequest request, User user) {
		if (request.deliveryMethod() != DeliveryMethod.DELIVERY) {
			return null;
		}
		if (request.addressId() == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"Selecciona una dirección para la entrega a domicilio");
		}
		Address address = addressRepository.findByIdAndUser_Id(request.addressId(), user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
						"La dirección seleccionada no existe"));
		if (!Boolean.TRUE.equals(address.getCity().getIsActive())) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"La ciudad de la dirección ya no está disponible");
		}
		return address;
	}

	private void validateProduct(Product product, Integer quantity) {
		if (product == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"Uno o más productos del carrito ya no existen");
		}
		if (product.getStatus() != ProductStatus.ACTIVE || Boolean.TRUE.equals(product.getSoftixMissing())) {
			throw new ApiException(HttpStatus.CONFLICT,
					"El producto " + product.getName() + " ya no está disponible");
		}
		if (quantity == null || quantity < 1) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "La cantidad debe ser mayor que cero");
		}
		int stock = product.getStock() == null ? 0 : product.getStock();
		if (stock < quantity) {
			throw new ApiException(HttpStatus.CONFLICT,
					"No hay suficientes unidades de " + product.getName()
							+ " (disponibles: " + stock + ")");
		}
		if (product.getPrice() == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"El producto " + product.getName() + " no tiene precio configurado");
		}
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

	private String primaryImage(Product product) {
		if (product.getImages() == null || product.getImages().isEmpty()) {
			return null;
		}
		return product.getImages().stream()
				.sorted(java.util.Comparator.comparing(ProductImage::getIsPrimary,
						java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder()))
						.thenComparing(image -> image.getSortOrder() == null
								? Integer.MAX_VALUE
								: image.getSortOrder()))
				.map(ProductImage::getImageUrl)
				.findFirst()
				.orElse(null);
	}
}
