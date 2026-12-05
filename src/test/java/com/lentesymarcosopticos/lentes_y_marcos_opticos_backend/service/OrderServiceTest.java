package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Brand;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSession;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionItem;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Order;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Payment;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentProvider;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Product;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.OrderRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.PaymentRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

	@Mock
	private OrderRepository orderRepository;
	@Mock
	private PaymentRepository paymentRepository;
	@Mock
	private AuthService authService;

	private OrderService service;
	private User user;
	private Product product;

	@BeforeEach
	void setUp() {
		service = new OrderService(orderRepository, paymentRepository, authService);
		user = new User();
		user.setId(UUID.randomUUID());
		user.setPhoneE164("+573001234567");
		user.setSoftixClientId("client-1");
		lenient().when(authService.currentUser()).thenReturn(user);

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

		lenient().when(orderRepository.nextOrderNumber()).thenReturn(7L);
		lenient().when(orderRepository.save(any(Order.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		lenient().when(paymentRepository.save(any(Payment.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void createsPaidOrderFromValidatedSession() {
		LocalDateTime paidAt = LocalDateTime.now();
		CheckoutSession session = session();
		Order order = service.createFromSession(session, PaymentProvider.WOMPI,
				"TX-123", paidAt);

		assertThat(order.getOrderNumber()).isEqualTo("ORD-000007");
		assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
		assertThat(order.getTotal()).isEqualByComparingTo("200.00");
		assertThat(order.getSubtotal()).isEqualByComparingTo("200.00");
		assertThat(order.getShippingCost()).isEqualByComparingTo("0");
		assertThat(order.getDeliveryMethod()).isEqualTo(DeliveryMethod.PICKUP);
		assertThat(order.getRecipientName()).isEqualTo("Ana Perez");
		assertThat(order.getContactPhone()).isEqualTo("+573001234567");
		assertThat(order.getSoftixClientId()).isEqualTo("client-1");
		assertThat(order.getItems()).hasSize(1);
		assertThat(order.getItemCount()).isEqualTo(1);
		assertThat(order.getItems().get(0).getSku()).isEqualTo("SKU-1");
		assertThat(order.getItems().get(0).getBrand()).isEqualTo("Ray-Ban");
		assertThat(order.getItems().get(0).getQuantity()).isEqualTo(2);
		assertThat(order.getItems().get(0).getLineTotal()).isEqualByComparingTo("200.00");

		ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
		verify(paymentRepository).save(paymentCaptor.capture());
		Payment payment = paymentCaptor.getValue();
		assertThat(payment.getProvider()).isEqualTo(PaymentProvider.WOMPI);
		assertThat(payment.getStatus()).isEqualTo(PaymentStatus.APPROVED);
		assertThat(payment.getReference()).isEqualTo("LM-TEST");
		assertThat(payment.getProviderTransactionId()).isEqualTo("TX-123");
		assertThat(payment.getAmount()).isEqualByComparingTo("200.00");
		assertThat(payment.getOrder()).isSameAs(order);
		assertThat(payment.getPaidAt()).isEqualTo(paidAt);
		assertThat(session.getStatus()).isEqualTo(CheckoutSessionStatus.COMPLETED);
		assertThat(session.getCompletedOrder()).isSameAs(order);
		assertThat(session.getCompletedAt()).isNotNull();
	}

	@Test
	void createsDeliveryOrderWithAddressSnapshot() {
		CheckoutSession session = session();
		session.setDeliveryMethod(DeliveryMethod.DELIVERY);
		session.setAddressLabel("Casa");
		session.setAddressStreet("Calle 1");
		session.setAddressDetails("Apto 2");
		session.setAddressCity("Cali");

		Order order = service.createFromSession(session, PaymentProvider.WOMPI,
				"TX-1", LocalDateTime.now());

		assertThat(order.getDeliveryMethod()).isEqualTo(DeliveryMethod.DELIVERY);
		assertThat(order.getAddressLabel()).isEqualTo("Casa");
		assertThat(order.getAddressStreet()).isEqualTo("Calle 1");
		assertThat(order.getAddressDetails()).isEqualTo("Apto 2");
		assertThat(order.getAddressCity()).isEqualTo("Cali");
	}

	@Test
	void returnsExistingOrderWhenSessionIsAlreadyCompleted() {
		CheckoutSession session = session();
		Order existing = new Order();
		existing.setId(UUID.randomUUID());
		existing.setOrderNumber("ORD-000001");
		session.setCompletedOrder(existing);

		Order result = service.createFromSession(session, PaymentProvider.WOMPI,
				"TX-123", LocalDateTime.now());

		assertThat(result).isSameAs(existing);
		verify(orderRepository, never()).save(any(Order.class));
		verify(paymentRepository, never()).save(any(Payment.class));
	}

	@Test
	void rejectsCancelledSession() {
		CheckoutSession session = session();
		session.setStatus(CheckoutSessionStatus.CANCELLED);

		assertThatThrownBy(() -> service.createFromSession(session,
				PaymentProvider.WOMPI, "TX-123", LocalDateTime.now()))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void rejectsCompletedSessionWithoutOrder() {
		CheckoutSession session = session();
		session.setStatus(CheckoutSessionStatus.COMPLETED);

		assertThatThrownBy(() -> service.createFromSession(session,
				PaymentProvider.WOMPI, "TX-123", LocalDateTime.now()))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
		verify(orderRepository, never()).save(any(Order.class));
	}

	@Test
	void cannotReadAnotherUsersOrder() {
		UUID orderId = UUID.randomUUID();
		when(orderRepository.findDetailByIdAndUserId(orderId, user.getId()))
				.thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.getUserOrder(orderId))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.NOT_FOUND));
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

		CheckoutSessionItem item = new CheckoutSessionItem();
		item.setProduct(product);
		item.setSku("SKU-1");
		item.setProductName("Aviator");
		item.setBrand("Ray-Ban");
		item.setReference("RB-1");
		item.setColor("Negro");
		item.setUnitPrice(new BigDecimal("100.00"));
		item.setQuantity(2);
		item.setRequestedQuantity(2);
		item.setAvailableQuantity(5);
		item.setLineTotal(new BigDecimal("200.00"));
		session.addItem(item);
		return session;
	}
}
