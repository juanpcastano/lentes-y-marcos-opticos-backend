package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutItemRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutSessionItemDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutSessionResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutWarningCode;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutWarningDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderAddressDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Address;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSession;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionItem;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Order;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentProvider;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Product;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.ProductImage;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.ProductStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixDtos.CustomerResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.AddressRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CheckoutSessionRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.ProductRepository;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Checkout previo al pago. Valida cliente, productos, precios, disponibilidad y
 * entrega contra Softix, y deja una sesión con snapshots y una referencia
 * segura. El pedido definitivo no se crea aquí: nace cuando el pago se
 * confirma (mock en desarrollo, Wompi en la Fase 5).
 */
@Service
@Slf4j
@AllArgsConstructor
public class CheckoutService {

	private static final String CURRENCY = "COP";
	private static final int MAX_ITEMS = 50;
	private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

	private final AuthService authService;
	private final ProductRepository productRepository;
	private final AddressRepository addressRepository;
	private final SoftixCustomerGateway customerGateway;
	private final InventoryService inventoryService;
	private final SoftixPriceService priceService;
	private final CheckoutSessionRepository sessionRepository;
	private final OrderService orderService;
	private final CheckoutSettings settings;

	@Transactional
	public CheckoutSessionResponse createSession(CheckoutRequest request) {
		User user = requireLinkedUser();
		if (request.deliveryMethod() == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"Selecciona un método de entrega");
		}
		validateItems(request.items());
		Map<UUID, Product> products = loadProducts(request.items());
		Address address = resolveAddress(request, user);
		CustomerResponse customer = validateCustomer(user);

		Map<String, Integer> availability = new LinkedHashMap<>();
		for (Product product : products.values()) {
			availability.put(product.getSku().trim(),
					inventoryService.availability(product.getSku().trim()).availableQuantity());
		}
		Map<String, BigDecimal> livePrices = priceService
				.currentPrices(products.values().stream()
						.map(product -> product.getSku().trim())
						.collect(Collectors.toSet()));

		CheckoutSession session = new CheckoutSession();
		session.setUser(user);
		session.setReference(newReference());
		session.setStatus(CheckoutSessionStatus.OPEN);
		session.setDeliveryMethod(request.deliveryMethod());
		session.setRecipientName(fullName(customer));
		session.setContactPhone(user.getPhoneE164());
		session.setSoftixClientId(user.getSoftixClientId());
		session.setCurrency(CURRENCY);
		session.setExpiresAt(Instant.now().plus(Duration.ofMinutes(settings.getSessionTtlMinutes())));
		if (address != null) {
			session.setAddressLabel(address.getLabel());
			session.setAddressStreet(address.getStreet());
			session.setAddressDetails(address.getDetails());
			session.setAddressCity(address.getCity().getName());
		}

		BigDecimal subtotal = ZERO;
		for (CheckoutItemRequest item : request.items()) {
			Product product = products.get(item.productId());
			String sku = product.getSku().trim();
			int available = availability.getOrDefault(sku, 0);
			if (available <= 0) {
				throw new ApiException(HttpStatus.CONFLICT,
						"El producto " + product.getName() + " ya no está disponible",
						lineDetails(product, sku));
			}

			int requestedQuantity = item.quantity();
			int quantity = Math.min(requestedQuantity, available);
			BigDecimal previousUnitPrice = normalize(product.getPrice());
			BigDecimal livePrice = normalize(livePrices.get(sku));
			BigDecimal unitPrice = livePrice != null ? livePrice : previousUnitPrice;
			if (unitPrice == null || unitPrice.signum() <= 0) {
				throw new ApiException(HttpStatus.BAD_REQUEST,
						"El producto " + product.getName() + " no tiene un precio válido");
			}
			if (livePrice != null
					&& (previousUnitPrice == null || livePrice.compareTo(previousUnitPrice) != 0)) {
				// El catálogo local es una caché: si el checkout ve el precio vivo,
				// se actualiza de una vez para que el carrito y la ficha coincidan.
				product.setPrice(livePrice);
				productRepository.save(product);
				log.info("Precio local actualizado desde Softix: sku={}, anterior={}, nuevo={}",
						sku, previousUnitPrice, livePrice);
			}

			BigDecimal lineTotal = unitPrice
					.multiply(BigDecimal.valueOf(quantity))
					.setScale(2, RoundingMode.HALF_UP);
			subtotal = subtotal.add(lineTotal);

			CheckoutSessionItem line = new CheckoutSessionItem();
			line.setProduct(product);
			line.setSku(sku);
			line.setProductName(product.getName());
			line.setBrand(product.getBrand() == null ? null : product.getBrand().getName());
			line.setReference(product.getReference());
			line.setColor(product.getColor());
			line.setImageUrl(primaryImage(product));
			line.setUnitPrice(unitPrice);
			line.setPreviousUnitPrice(previousUnitPrice);
			line.setQuantity(quantity);
			line.setRequestedQuantity(requestedQuantity);
			line.setAvailableQuantity(available);
			line.setLineTotal(lineTotal);
			session.addItem(line);
		}

		BigDecimal shippingCost = request.deliveryMethod() == DeliveryMethod.DELIVERY
				? normalize(settings.getShippingCost())
				: ZERO;
		session.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
		session.setShippingCost(shippingCost);
		session.setTotal(subtotal.add(shippingCost).setScale(2, RoundingMode.HALF_UP));

		sessionRepository.save(session);
		log.info("Sesión de checkout creada: referencia={}, usuario={}, líneas={}, total={}",
				session.getReference(), user.getId(), session.getItems().size(), session.getTotal());
		return toResponse(session);
	}

	@Transactional(readOnly = true)
	public CheckoutSessionResponse getSession(String reference) {
		User user = authService.currentUser();
		CheckoutSession session = sessionRepository
				.findByReferenceAndUser_Id(reference, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
						"Sesión de checkout no encontrada"));
		return toResponse(session);
	}

	/**
	 * Segunda validación, justo antes de iniciar el pago real. Es el punto donde
	 * se debe bloquear si el stock o el precio cambiaron. No crea pago ni pedido.
	 */
	@Transactional
	public CheckoutSessionResponse validateSession(String reference) {
		User user = authService.currentUser();
		CheckoutSession session = sessionRepository
				.findByReferenceAndUserIdForUpdate(reference, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
						"Sesión de checkout no encontrada"));

		if (session.getStatus() == CheckoutSessionStatus.COMPLETED) {
			throw new ApiException(HttpStatus.CONFLICT,
					"La sesión de checkout ya fue completada");
		}
		requireOpenSession(session);
		revalidate(session);
		return toResponse(session);
	}

	/**
	 * Cancela una sesión que el usuario abandonó desde el checkout. Si ya estaba
	 * cancelada o expirada, no hace nada; si ya se pagó, no se permite.
	 */
	@Transactional
	public void cancelSession(String reference) {
		User user = authService.currentUser();
		CheckoutSession session = sessionRepository
				.findByReferenceAndUserIdForUpdate(reference, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
						"Sesión de checkout no encontrada"));
		if (session.getStatus() == CheckoutSessionStatus.COMPLETED) {
			throw new ApiException(HttpStatus.CONFLICT,
					"La sesión de checkout ya fue completada");
		}
		if (session.getStatus() == CheckoutSessionStatus.OPEN) {
			session.setStatus(CheckoutSessionStatus.CANCELLED);
		}
	}

	@Transactional
	public CheckoutResponse completeMockPayment(String reference) {
		User user = authService.currentUser();
		CheckoutSession session = sessionRepository
				.findByReferenceAndUserIdForUpdate(reference, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
						"Sesión de checkout no encontrada"));

		if (session.getStatus() == CheckoutSessionStatus.COMPLETED) {
			Order existing = session.getCompletedOrder();
			if (existing == null) {
				throw new ApiException(HttpStatus.CONFLICT,
						"El pedido de esta sesión ya fue creado");
			}
			return toCheckoutResponse(existing);
		}
		requireOpenSession(session);

		// Este endpoint simula la confirmación del pago/webhook. El stock y el
		// precio ya se validaron en validateSession(), antes de "pagar".
		Order order = orderService.createFromSession(session, PaymentProvider.MOCK,
				"MOCK-TX-" + UUID.randomUUID(), LocalDateTime.now());
		session.setStatus(CheckoutSessionStatus.COMPLETED);
		session.setCompletedOrder(order);
		session.setCompletedAt(Instant.now());
		log.info("Sesión de checkout completada: referencia={}, pedido={}",
				session.getReference(), order.getOrderNumber());
		return toCheckoutResponse(order);
	}

	private void requireOpenSession(CheckoutSession session) {
		if (session.getStatus() == CheckoutSessionStatus.CANCELLED) {
			throw new ApiException(HttpStatus.CONFLICT,
					"La sesión de checkout fue cancelada");
		}
		if (session.getStatus() == CheckoutSessionStatus.EXPIRED
				|| session.getExpiresAt().isBefore(Instant.now())) {
			throw new ApiException(HttpStatus.GONE,
					"La sesión de checkout expiró. Vuelve a intentarlo.");
		}
	}

	/**
	 * Revalida la sesión justo antes de cobrar. Si el stock o el precio cambió
	 * desde que se creó la sesión, no se cobra y se pide revisar el total.
	 */
	private void revalidate(CheckoutSession session) {
		validateCustomer(session.getUser());

		List<CheckoutSessionItem> items = session.getItems();
		if (items == null || items.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"La sesión de checkout no tiene productos");
		}
		Set<String> skus = items.stream()
				.map(CheckoutSessionItem::getSku)
				.collect(Collectors.toSet());
		Map<String, BigDecimal> livePrices = priceService.currentPrices(skus);

		for (CheckoutSessionItem item : items) {
			Product product = item.getProduct();
			if (product == null
					|| product.getStatus() != ProductStatus.ACTIVE
					|| Boolean.TRUE.equals(product.getSoftixMissing())) {
				throw new ApiException(HttpStatus.CONFLICT,
						"El producto " + item.getProductName() + " ya no está disponible",
						lineDetails(product, item.getSku()));
			}
			int available = inventoryService.availability(item.getSku()).availableQuantity();
			if (available < item.getQuantity()) {
				throw new ApiException(HttpStatus.CONFLICT,
						"No hay suficientes unidades de " + item.getProductName()
								+ " (disponibles: " + available + ")",
						lineDetails(product, item.getSku()));
			}
			BigDecimal livePrice = normalize(livePrices.get(item.getSku()));
			if (livePrice != null && livePrice.compareTo(item.getUnitPrice()) != 0) {
				throw new ApiException(HttpStatus.CONFLICT,
						"El precio de " + item.getProductName()
								+ " cambió. Revisa el total antes de pagar.",
						lineDetails(product, item.getSku()));
			}
		}
	}

	private User requireLinkedUser() {
		User user = authService.currentUser();
		if (user.getSoftixClientId() == null || user.getSoftixClientId().isBlank()) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Tu cuenta todavía no está vinculada con la óptica.");
		}
		if (user.getPhoneVerifiedAt() == null) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Verifica tu teléfono para continuar.");
		}
		return user;
	}

	private void validateItems(List<CheckoutItemRequest> items) {
		if (items == null || items.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "El carrito está vacío");
		}
		if (items.size() > MAX_ITEMS) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"El carrito tiene demasiados productos");
		}
		Set<UUID> ids = new HashSet<>();
		for (CheckoutItemRequest item : items) {
			if (item == null || item.productId() == null) {
				throw new ApiException(HttpStatus.BAD_REQUEST,
						"El carrito contiene un producto inválido");
			}
			if (item.quantity() == null || item.quantity() < 1) {
				throw new ApiException(HttpStatus.BAD_REQUEST,
						"La cantidad debe ser mayor que cero");
			}
			if (!ids.add(item.productId())) {
				throw new ApiException(HttpStatus.BAD_REQUEST,
						"El carrito contiene productos duplicados");
			}
		}
	}

	private Map<UUID, Product> loadProducts(List<CheckoutItemRequest> items) {
		List<UUID> ids = items.stream().map(CheckoutItemRequest::productId).toList();
		Map<UUID, Product> products = productRepository.findAllWithDetailsByIdIn(ids).stream()
				.collect(Collectors.toMap(Product::getId, Function.identity(), (first, second) -> first));
		if (products.size() != ids.size()) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
					"Uno o más productos del carrito ya no existen");
		}

		Set<String> skus = new HashSet<>();
		for (CheckoutItemRequest item : items) {
			Product product = products.get(item.productId());
			if (product.getStatus() != ProductStatus.ACTIVE
					|| Boolean.TRUE.equals(product.getSoftixMissing())) {
				throw new ApiException(HttpStatus.CONFLICT,
						"El producto " + product.getName() + " ya no está disponible");
			}
			if (product.getSku() == null || product.getSku().isBlank()) {
				throw new ApiException(HttpStatus.CONFLICT,
						"El producto " + product.getName() + " no tiene un SKU válido");
			}
			if (!skus.add(product.getSku().trim())) {
				throw new ApiException(HttpStatus.BAD_REQUEST,
						"El carrito contiene productos duplicados");
			}
		}
		return products;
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

	private CustomerResponse validateCustomer(User user) {
		CustomerResponse customer = customerGateway.fetchCustomer(user.getSoftixClientId());
		if (customer == null) {
			throw new ApiException(HttpStatus.BAD_GATEWAY,
					"No pudimos validar tus datos con la óptica");
		}
		if (customer.documentType() == null || customer.documentType().isBlank()) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Tu ficha no tiene un documento válido. Contáctanos.");
		}
		if (customer.documentId() == null || customer.documentId().isBlank()) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Tu ficha no tiene un documento válido. Contáctanos.");
		}
		if (Boolean.TRUE.equals(customer.blockedSales())) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Tu ficha está bloqueada para ventas. Contáctanos.");
		}
		if (!customerGateway.phoneMatches(customer, user.getPhoneE164())) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Los datos de contacto de tu ficha cambiaron. Contáctanos.");
		}
		return customer;
	}

	private CheckoutSessionResponse toResponse(CheckoutSession session) {
		List<CheckoutWarningDto> warnings = new ArrayList<>();
		for (CheckoutSessionItem item : session.getItems()) {
			if (item.getPreviousUnitPrice() != null
					&& item.getUnitPrice().compareTo(item.getPreviousUnitPrice()) != 0) {
				warnings.add(new CheckoutWarningDto(CheckoutWarningCode.PRICE_CHANGED,
						"El precio de " + item.getProductName() + " cambió",
						item.getProduct() == null ? null : item.getProduct().getId(),
						item.getSku()));
			}
			if (item.getQuantity() < item.getRequestedQuantity()) {
				warnings.add(new CheckoutWarningDto(CheckoutWarningCode.QUANTITY_ADJUSTED,
						"La cantidad de " + item.getProductName() + " se ajustó a "
								+ item.getQuantity() + " unidad(es)",
						item.getProduct() == null ? null : item.getProduct().getId(),
						item.getSku()));
			}
		}

		BigDecimal previousSubtotal = session.getItems().stream()
				.map(item -> previousUnitPrice(item)
						.multiply(BigDecimal.valueOf(item.getRequestedQuantity())))
				.reduce(ZERO, BigDecimal::add);
		BigDecimal previousTotal = previousSubtotal.add(session.getShippingCost())
				.setScale(2, RoundingMode.HALF_UP);

		CheckoutSessionStatus status = session.getStatus();
		if (status == CheckoutSessionStatus.OPEN
				&& session.getExpiresAt().isBefore(Instant.now())) {
			status = CheckoutSessionStatus.EXPIRED;
		}
		Order completed = session.getCompletedOrder();

		return new CheckoutSessionResponse(
				session.getReference(),
				status,
				session.getExpiresAt(),
				session.getDeliveryMethod(),
				addressSnapshot(session),
				session.getItems().stream().map(this::toItemDto).toList(),
				session.getSubtotal(),
				session.getShippingCost(),
				session.getTotal(),
				previousTotal,
				toCents(session.getTotal()),
				session.getCurrency(),
				warnings.stream().anyMatch(warning -> warning.code() == CheckoutWarningCode.PRICE_CHANGED),
				warnings.stream().anyMatch(warning -> warning.code() == CheckoutWarningCode.QUANTITY_ADJUSTED),
				List.copyOf(warnings),
				settings.isMockPaymentEnabled() ? PaymentProvider.MOCK : PaymentProvider.WOMPI,
				completed == null ? null : completed.getId(),
				completed == null ? null : completed.getOrderNumber());
	}

	private CheckoutResponse toCheckoutResponse(Order order) {
		return new CheckoutResponse(order.getId(), order.getOrderNumber(), order.getStatus(),
				order.getTotal(), order.getCurrency());
	}

	private CheckoutSessionItemDto toItemDto(CheckoutSessionItem item) {
		return new CheckoutSessionItemDto(
				item.getId(),
				item.getProduct() == null ? null : item.getProduct().getId(),
				item.getSku(),
				item.getProductName(),
				item.getBrand(),
				item.getReference(),
				item.getColor(),
				item.getImageUrl(),
				item.getUnitPrice(),
				item.getPreviousUnitPrice(),
				item.getQuantity(),
				item.getRequestedQuantity(),
				item.getAvailableQuantity(),
				item.getLineTotal());
	}

	private OrderAddressDto addressSnapshot(CheckoutSession session) {
		if (session.getDeliveryMethod() != DeliveryMethod.DELIVERY) {
			return null;
		}
		return new OrderAddressDto(session.getAddressLabel(), session.getAddressStreet(),
				session.getAddressDetails(), session.getAddressCity());
	}

	private BigDecimal previousUnitPrice(CheckoutSessionItem item) {
		return item.getPreviousUnitPrice() == null ? item.getUnitPrice() : item.getPreviousUnitPrice();
	}

	private String newReference() {
		return "LM-" + UUID.randomUUID().toString().replace("-", "");
	}

	private BigDecimal normalize(BigDecimal value) {
		return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
	}

	private long toCents(BigDecimal value) {
		return value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
	}

	private String fullName(CustomerResponse customer) {
		String name = java.util.stream.Stream
				.of(customer.firstName(), customer.middleName(), customer.lastName(),
						customer.secondLastName())
				.filter(value -> value != null && !value.isBlank())
				.map(String::trim)
				.collect(Collectors.joining(" "));
		return name.isBlank() ? null : name;
	}

	private String primaryImage(Product product) {
		if (product.getImages() == null || product.getImages().isEmpty()) {
			return null;
		}
		return product.getImages().stream()
				.sorted(Comparator.comparing(ProductImage::getIsPrimary,
						Comparator.nullsLast(Comparator.reverseOrder()))
						.thenComparing(image -> image.getSortOrder() == null
								? Integer.MAX_VALUE
								: image.getSortOrder()))
				.map(ProductImage::getImageUrl)
				.findFirst()
				.orElse(null);
	}

	private Map<String, String> lineDetails(Product product, String sku) {
		Map<String, String> details = new LinkedHashMap<>();
		if (product != null && product.getId() != null) {
			details.put("productId", product.getId().toString());
		}
		details.put("sku", sku);
		return details;
	}
}
