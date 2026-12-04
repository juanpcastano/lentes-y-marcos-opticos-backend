package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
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
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Brand;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Order;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Payment;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentProvider;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Product;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.ProductStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.AddressRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.OrderRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.PaymentRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

	@Mock
	private OrderRepository orderRepository;
	@Mock
	private ProductRepository productRepository;
	@Mock
	private AddressRepository addressRepository;
	@Mock
	private PaymentRepository paymentRepository;
	@Mock
	private AuthService authService;

	private OrderService service;
	private User user;
	private Product product;

	@BeforeEach
	void setUp() {
		service = new OrderService(orderRepository, productRepository, addressRepository,
				paymentRepository, authService);
		user = new User();
		user.setId(UUID.randomUUID());
		user.setPhoneE164("+573001234567");
		user.setSoftixClientId("client-1");
		when(authService.currentUser()).thenReturn(user);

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

		lenient().when(productRepository.findAllWithDetailsByIdIn(List.of(product.getId())))
				.thenReturn(List.of(product));
		lenient().when(orderRepository.nextOrderNumber()).thenReturn(7L);
		lenient().when(orderRepository.save(any(Order.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		lenient().when(paymentRepository.save(any(Payment.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void createsPaidOrderWithSnapshotsAndMockPayment() {
		CheckoutResponse response = service.createMockPaidOrder(new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 2)),
				DeliveryMethod.PICKUP, null));

		assertThat(response.orderNumber()).isEqualTo("ORD-000007");
		assertThat(response.status()).isEqualTo(OrderStatus.PAID);
		assertThat(response.total()).isEqualByComparingTo("200.00");

		ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
		verify(orderRepository).save(orderCaptor.capture());
		Order order = orderCaptor.getValue();
		assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
		assertThat(order.getDeliveryMethod()).isEqualTo(DeliveryMethod.PICKUP);
		assertThat(order.getSubtotal()).isEqualByComparingTo("200.00");
		assertThat(order.getShippingCost()).isEqualByComparingTo("0");
		assertThat(order.getItems()).hasSize(1);
		assertThat(order.getItemCount()).isEqualTo(1);
		assertThat(order.getItems().get(0).getSku()).isEqualTo("SKU-1");
		assertThat(order.getItems().get(0).getBrand()).isEqualTo("Ray-Ban");
		assertThat(order.getItems().get(0).getLineTotal()).isEqualByComparingTo("200.00");

		ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
		verify(paymentRepository).save(paymentCaptor.capture());
		Payment payment = paymentCaptor.getValue();
		assertThat(payment.getProvider()).isEqualTo(PaymentProvider.MOCK);
		assertThat(payment.getStatus()).isEqualTo(PaymentStatus.APPROVED);
		assertThat(payment.getAmount()).isEqualByComparingTo("200.00");
		assertThat(payment.getOrder()).isSameAs(order);
	}

	@Test
	void deliveryRequiresAnAddress() {
		assertThatThrownBy(() -> service.createMockPaidOrder(new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 1)),
				DeliveryMethod.DELIVERY, null)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void rejectsQuantityAboveStock() {
		assertThatThrownBy(() -> service.createMockPaidOrder(new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 6)),
				DeliveryMethod.PICKUP, null)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void rejectsInactiveProduct() {
		product.setStatus(ProductStatus.INACTIVE);

		assertThatThrownBy(() -> service.createMockPaidOrder(new CheckoutRequest(
				List.of(new CheckoutItemRequest(product.getId(), 1)),
				DeliveryMethod.PICKUP, null)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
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
}
