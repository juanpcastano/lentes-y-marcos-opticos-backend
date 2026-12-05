package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutItemRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutSessionResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutWarningCode;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.InventoryAvailabilityResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Address;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Brand;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSession;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionItem;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.City;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Order;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentProvider;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Product;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.ProductStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixDtos.CustomerResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.AddressRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CheckoutSessionRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

	@Mock
	private AuthService authService;
	@Mock
	private ProductRepository productRepository;
	@Mock
	private AddressRepository addressRepository;
	@Mock
	private SoftixCustomerGateway customerGateway;
	@Mock
	private InventoryService inventoryService;
	@Mock
	private SoftixPriceService priceService;
	@Mock
	private CheckoutSessionRepository sessionRepository;
	@Mock
	private OrderService orderService;

	private CheckoutService service;
	private User user;
	private Product product;

	@BeforeEach
	void setUp() {
		CheckoutSettings settings = new CheckoutSettings(15, 7, BigDecimal.ZERO, true);
		service = new CheckoutService(authService, productRepository, addressRepository,
				customerGateway, inventoryService, priceService, sessionRepository,
				orderService, settings);

		user = new User();
		user.setId(UUID.randomUUID());
		user.setPhoneE164("+573001234567");
		user.setPhoneVerifiedAt(LocalDateTime.now());
		user.setSoftixClientId("client-1");

		Brand brand = new Brand();
		brand.setName("Ray-Ban");
		product = new Product();
		product.setId(UUID.randomUUID());
		product.setSku("SKU-1");
		product.setName("Aviator");
		product.setReference("RB-1");
		product.setColor("Negro");
		product.setBrand(brand);
		product.setPrice(new BigDecimal("100.00"));
		product.setStock(5);
		product.setStatus(ProductStatus.ACTIVE);
		product.setSoftixMissing(false);

		lenient().when(authService.currentUser()).thenReturn(user);
		lenient().when(customerGateway.fetchCustomer("client-1"))
				.thenReturn(customer(false));
		lenient().when(customerGateway.phoneMatches(any(), anyString())).thenReturn(true);
		lenient().when(productRepository.findAllWithDetailsByIdIn(anyList()))
				.thenReturn(List.of(product));
		lenient().when(inventoryService.availability("SKU-1"))
				.thenReturn(new InventoryAvailabilityResponse("SKU-1", 5));
		lenient().when(priceService.currentPrices(anySet()))
				.thenReturn(Map.of("SKU-1", new BigDecimal("100.00")));
		lenient().when(sessionRepository.save(any(CheckoutSession.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void createsPickupSessionWithLiveStockAndPrice() {
		CheckoutSessionResponse response = service.createSession(request(2, DeliveryMethod.PICKUP));

		assertThat(response.reference()).startsWith("LM-");
		assertThat(response.status()).isEqualTo(CheckoutSessionStatus.OPEN);
		assertThat(response.deliveryMethod()).isEqualTo(DeliveryMethod.PICKUP);
		assertThat(response.total()).isEqualByComparingTo("200.00");
		assertThat(response.previousTotal()).isEqualByComparingTo("200.00");
		assertThat(response.amountInCents()).isEqualTo(20000);
		assertThat(response.currency()).isEqualTo("COP");
		assertThat(response.paymentMode()).isEqualTo(PaymentProvider.MOCK);
		assertThat(response.warnings()).isEmpty();
		assertThat(response.items()).hasSize(1);
		assertThat(response.items().get(0).quantity()).isEqualTo(2);
		assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("100.00");
		assertThat(response.items().get(0).lineTotal()).isEqualByComparingTo("200.00");

		ArgumentCaptor<CheckoutSession> captor = ArgumentCaptor.forClass(CheckoutSession.class);
		verify(sessionRepository).save(captor.capture());
		CheckoutSession saved = captor.getValue();
		assertThat(saved.getStatus()).isEqualTo(CheckoutSessionStatus.OPEN);
		assertThat(saved.getExpiresAt()).isAfter(Instant.now());
		assertThat(saved.getItems()).hasSize(1);
		assertThat(saved.getItems().get(0).getRequestedQuantity()).isEqualTo(2);
	}

	@Test
	void adjustsQuantityWhenStockDropped() {
		when(inventoryService.availability("SKU-1"))
				.thenReturn(new InventoryAvailabilityResponse("SKU-1", 2));

		CheckoutSessionResponse response = service.createSession(request(3, DeliveryMethod.PICKUP));

		assertThat(response.items().get(0).quantity()).isEqualTo(2);
		assertThat(response.items().get(0).requestedQuantity()).isEqualTo(3);
		assertThat(response.total()).isEqualByComparingTo("200.00");
		assertThat(response.previousTotal()).isEqualByComparingTo("300.00");
		assertThat(response.quantityAdjusted()).isTrue();
		assertThat(response.warnings()).anyMatch(
				warning -> warning.code() == CheckoutWarningCode.QUANTITY_ADJUSTED);
	}

	@Test
	void warnsWhenLivePriceChanged() {
		when(priceService.currentPrices(anySet()))
				.thenReturn(Map.of("SKU-1", new BigDecimal("120.00")));

		CheckoutSessionResponse response = service.createSession(request(1, DeliveryMethod.PICKUP));

		assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("120.00");
		assertThat(response.items().get(0).previousUnitPrice()).isEqualByComparingTo("100.00");
		assertThat(response.total()).isEqualByComparingTo("120.00");
		assertThat(response.previousTotal()).isEqualByComparingTo("100.00");
		assertThat(response.priceChanged()).isTrue();
		assertThat(response.warnings()).anyMatch(
				warning -> warning.code() == CheckoutWarningCode.PRICE_CHANGED);
		assertThat(product.getPrice()).isEqualByComparingTo("120.00");
	}

	@Test
	void usesLocalPriceWhenSoftixHasNoPriceForSku() {
		when(priceService.currentPrices(anySet())).thenReturn(Map.of());

		CheckoutSessionResponse response = service.createSession(request(1, DeliveryMethod.PICKUP));

		assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("100.00");
		assertThat(response.items().get(0).previousUnitPrice()).isEqualByComparingTo("100.00");
		assertThat(response.priceChanged()).isFalse();
		assertThat(response.warnings()).isEmpty();
	}

	@Test
	void rejectsWhenStockIsZero() {
		when(inventoryService.availability("SKU-1"))
				.thenReturn(new InventoryAvailabilityResponse("SKU-1", 0));

		assertThatThrownBy(() -> service.createSession(request(1, DeliveryMethod.PICKUP)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void rejectsInactiveProduct() {
		product.setStatus(ProductStatus.INACTIVE);

		assertThatThrownBy(() -> service.createSession(request(1, DeliveryMethod.PICKUP)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void rejectsDuplicateProducts() {
		CheckoutRequest request = new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 1),
						new CheckoutItemRequest(product.getId(), 1)),
				DeliveryMethod.PICKUP, null);

		assertThatThrownBy(() -> service.createSession(request))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void rejectsEmptyCart() {
		CheckoutRequest request = new CheckoutRequest(List.of(), DeliveryMethod.PICKUP, null);

		assertThatThrownBy(() -> service.createSession(request))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void deliveryRequiresAnAddress() {
		CheckoutRequest request = new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 1)),
				DeliveryMethod.DELIVERY, null);

		assertThatThrownBy(() -> service.createSession(request))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void rejectsInactiveDeliveryCity() {
		UUID addressId = UUID.randomUUID();
		City city = new City();
		city.setName("Cali");
		city.setIsActive(false);
		Address address = new Address();
		address.setId(addressId);
		address.setCity(city);
		address.setLabel("Casa");
		address.setStreet("Calle 1");
		when(addressRepository.findByIdAndUser_Id(addressId, user.getId()))
				.thenReturn(Optional.of(address));

		CheckoutRequest request = new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 1)),
				DeliveryMethod.DELIVERY, addressId);

		assertThatThrownBy(() -> service.createSession(request))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void rejectsBlockedSoftixCustomer() {
		when(customerGateway.fetchCustomer("client-1")).thenReturn(customer(true));

		assertThatThrownBy(() -> service.createSession(request(1, DeliveryMethod.PICKUP)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void rejectsCustomerWithDifferentPhone() {
		when(customerGateway.phoneMatches(any(), anyString())).thenReturn(false);

		assertThatThrownBy(() -> service.createSession(request(1, DeliveryMethod.PICKUP)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void rejectsUnlinkedUser() {
		user.setSoftixClientId(null);

		assertThatThrownBy(() -> service.createSession(request(1, DeliveryMethod.PICKUP)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void completesMockPaymentFromValidatedSession() {
		CheckoutSession session = session();
		Order order = paidOrder();
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));
		when(orderService.createFromSession(any(CheckoutSession.class), eq(PaymentProvider.MOCK),
				startsWith("MOCK-TX-"), any(LocalDateTime.class)))
				.thenReturn(order);

		CheckoutResponse response = service.completeMockPayment("LM-TEST");

		assertThat(response.orderId()).isEqualTo(order.getId());
		assertThat(response.orderNumber()).isEqualTo("ORD-000007");
		assertThat(response.status()).isEqualTo(OrderStatus.PAID);
		assertThat(response.total()).isEqualByComparingTo("200.00");
		assertThat(session.getStatus()).isEqualTo(CheckoutSessionStatus.COMPLETED);
		assertThat(session.getCompletedOrder()).isSameAs(order);
		assertThat(session.getCompletedAt()).isNotNull();
	}

	@Test
	void completesMockPaymentIdempotently() {
		CheckoutSession session = session();
		Order order = paidOrder();
		session.setStatus(CheckoutSessionStatus.COMPLETED);
		session.setCompletedOrder(order);
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		CheckoutResponse response = service.completeMockPayment("LM-TEST");

		assertThat(response.orderId()).isEqualTo(order.getId());
		verify(orderService, never()).createFromSession(any(), any(), any(), any());
	}

	@Test
	void rejectsExpiredSessionAtPayment() {
		CheckoutSession session = session();
		session.setExpiresAt(Instant.now().minusSeconds(1));
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		assertThatThrownBy(() -> service.completeMockPayment("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.GONE));
		verify(orderService, never()).createFromSession(any(), any(), any(), any());
	}

	@Test
	void validateSessionPassesWhenStockAndPriceMatch() {
		CheckoutSession session = session();
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		CheckoutSessionResponse response = service.validateSession("LM-TEST");

		assertThat(response.reference()).isEqualTo("LM-TEST");
		assertThat(response.status()).isEqualTo(CheckoutSessionStatus.OPEN);
	}

	@Test
	void validateSessionRejectsPriceChanged() {
		CheckoutSession session = session();
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));
		when(priceService.currentPrices(anySet()))
				.thenReturn(Map.of("SKU-1", new BigDecimal("120.00")));

		assertThatThrownBy(() -> service.validateSession("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
		verify(orderService, never()).createFromSession(any(), any(), any(), any());
	}

	@Test
	void validateSessionRejectsStockChanged() {
		CheckoutSession session = session();
		session.getItems().get(0).setQuantity(3);
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));
		when(inventoryService.availability("SKU-1"))
				.thenReturn(new InventoryAvailabilityResponse("SKU-1", 2));

		assertThatThrownBy(() -> service.validateSession("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
		verify(orderService, never()).createFromSession(any(), any(), any(), any());
	}

	@Test
	void validateSessionRejectsInactiveProduct() {
		CheckoutSession session = session();
		product.setStatus(ProductStatus.INACTIVE);
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		assertThatThrownBy(() -> service.validateSession("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
		verify(orderService, never()).createFromSession(any(), any(), any(), any());
	}

	@Test
	void validateSessionRejectsExpiredSession() {
		CheckoutSession session = session();
		session.setExpiresAt(Instant.now().minusSeconds(1));
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		assertThatThrownBy(() -> service.validateSession("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.GONE));
	}

	@Test
	void cancelSessionMarksOpenAsCancelled() {
		CheckoutSession session = session();
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		service.cancelSession("LM-TEST");

		assertThat(session.getStatus()).isEqualTo(CheckoutSessionStatus.CANCELLED);
	}

	@Test
	void cancelSessionIsIdempotent() {
		CheckoutSession session = session();
		session.setStatus(CheckoutSessionStatus.CANCELLED);
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		service.cancelSession("LM-TEST");

		assertThat(session.getStatus()).isEqualTo(CheckoutSessionStatus.CANCELLED);
	}

	@Test
	void cancelSessionRejectsCompletedPayment() {
		CheckoutSession session = session();
		session.setStatus(CheckoutSessionStatus.COMPLETED);
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		assertThatThrownBy(() -> service.cancelSession("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
		assertThat(session.getStatus()).isEqualTo(CheckoutSessionStatus.COMPLETED);
	}

	@Test
	void mockPaymentDoesNotRevalidateAfterPayment() {
		CheckoutSession session = session();
		Order order = paidOrder();
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));
		when(orderService.createFromSession(any(CheckoutSession.class), eq(PaymentProvider.MOCK),
				startsWith("MOCK-TX-"), any(LocalDateTime.class)))
				.thenReturn(order);

		CheckoutResponse response = service.completeMockPayment("LM-TEST");

		assertThat(response.orderId()).isEqualTo(order.getId());
		verify(priceService, never()).currentPrices(anySet());
		verify(inventoryService, never()).availability(anyString());
		verify(orderService).createFromSession(any(CheckoutSession.class),
				eq(PaymentProvider.MOCK), startsWith("MOCK-TX-"), any(LocalDateTime.class));
	}

	@Test
	void cannotCompleteAnotherUsersSession() {
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.completeMockPayment("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.NOT_FOUND));
	}

	@Test
	void createsDeliverySessionWithAddressSnapshot() {
		UUID addressId = UUID.randomUUID();
		City city = new City();
		city.setName("Cali");
		city.setIsActive(true);
		Address address = new Address();
		address.setId(addressId);
		address.setCity(city);
		address.setLabel("Casa");
		address.setStreet("Calle 1");
		address.setDetails("Apto 2");
		when(addressRepository.findByIdAndUser_Id(addressId, user.getId()))
				.thenReturn(Optional.of(address));

		CheckoutRequest request = new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 1)),
				DeliveryMethod.DELIVERY, addressId);
		CheckoutSessionResponse response = service.createSession(request);

		assertThat(response.deliveryMethod()).isEqualTo(DeliveryMethod.DELIVERY);
		assertThat(response.address()).isNotNull();
		assertThat(response.address().label()).isEqualTo("Casa");
		assertThat(response.address().street()).isEqualTo("Calle 1");
		assertThat(response.address().details()).isEqualTo("Apto 2");
		assertThat(response.address().city()).isEqualTo("Cali");
		assertThat(response.total()).isEqualByComparingTo("100.00");
	}

	@Test
	void rejectsMissingProduct() {
		when(productRepository.findAllWithDetailsByIdIn(anyList()))
				.thenReturn(List.of());

		assertThatThrownBy(() -> service.createSession(request(1, DeliveryMethod.PICKUP)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void validateSessionRejectsCompletedSession() {
		CheckoutSession session = session();
		session.setStatus(CheckoutSessionStatus.COMPLETED);
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		assertThatThrownBy(() -> service.validateSession("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void cannotCancelAnotherUsersSession() {
		when(sessionRepository.findByReferenceAndUserIdForUpdate("LM-TEST", user.getId()))
				.thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.cancelSession("LM-TEST"))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.NOT_FOUND));
	}

	@Test
	void returnsSessionForOwner() {
		CheckoutSession session = session();
		when(sessionRepository.findByReferenceAndUser_Id("LM-TEST", user.getId()))
				.thenReturn(Optional.of(session));

		CheckoutSessionResponse response = service.getSession("LM-TEST");

		assertThat(response.reference()).isEqualTo("LM-TEST");
		assertThat(response.status()).isEqualTo(CheckoutSessionStatus.OPEN);
		assertThat(response.items()).hasSize(1);
	}

	private CheckoutRequest request(int quantity, DeliveryMethod deliveryMethod) {
		return new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), quantity)),
				deliveryMethod, null);
	}

	private CheckoutSession session() {
		CheckoutSession session = new CheckoutSession();
		session.setReference("LM-TEST");
		session.setStatus(CheckoutSessionStatus.OPEN);
		session.setUser(user);
		session.setDeliveryMethod(DeliveryMethod.PICKUP);
		session.setRecipientName("Ana Perez");
		session.setContactPhone(user.getPhoneE164());
		session.setSoftixClientId(user.getSoftixClientId());
		session.setCurrency("COP");
		session.setSubtotal(new BigDecimal("200.00"));
		session.setShippingCost(new BigDecimal("0.00"));
		session.setTotal(new BigDecimal("200.00"));
		session.setExpiresAt(Instant.now().plusSeconds(600));

		CheckoutSessionItem item = new CheckoutSessionItem();
		item.setProduct(product);
		item.setSku("SKU-1");
		item.setProductName("Aviator");
		item.setBrand("Ray-Ban");
		item.setReference("RB-1");
		item.setColor("Negro");
		item.setUnitPrice(new BigDecimal("100.00"));
		item.setPreviousUnitPrice(new BigDecimal("100.00"));
		item.setQuantity(2);
		item.setRequestedQuantity(2);
		item.setAvailableQuantity(5);
		item.setLineTotal(new BigDecimal("200.00"));
		session.addItem(item);
		return session;
	}

	private Order paidOrder() {
		Order order = new Order();
		order.setId(UUID.randomUUID());
		order.setOrderNumber("ORD-000007");
		order.setStatus(OrderStatus.PAID);
		order.setTotal(new BigDecimal("200.00"));
		order.setCurrency("COP");
		return order;
	}

	private CustomerResponse customer(boolean blockedSales) {
		return new CustomerResponse(
				"1234567890", "CC", "Ana", null, "Perez", null,
				"3001234567", null, "ana@example.com", null, null, "76", "001", "Femenino",
				null, null, null, null, null, null, null, null, null, null,
				blockedSales, null, null, null, null, null, null,
				null, null, null, null, null, null, null, null, null, null, null);
	}
}
