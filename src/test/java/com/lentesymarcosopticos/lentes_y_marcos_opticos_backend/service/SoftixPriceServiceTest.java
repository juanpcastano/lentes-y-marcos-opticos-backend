package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixClient;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixClientException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixDtos.StockItem;

@ExtendWith(MockitoExtension.class)
class SoftixPriceServiceTest {

	@Mock
	private SoftixClient softixClient;

	@Test
	void mapsCurrentPricesForRequestedSkus() {
		when(softixClient.listBranchStock("1")).thenReturn(List.of(
				row("SKU-1", "100.00"), row("SKU-2", "200.50")));
		when(softixClient.listBranchStock("2")).thenReturn(List.of(
				row("SKU-1", "100.00"), row("SKU-3", "300.00")));

		Map<String, BigDecimal> prices = service("1,2")
				.currentPrices(Set.of("SKU-1", "SKU-2"));

		assertThat(prices).containsOnlyKeys("SKU-1", "SKU-2");
		assertThat(prices.get("SKU-1")).isEqualByComparingTo("100.00");
		assertThat(prices.get("SKU-2")).isEqualByComparingTo("200.50");
	}

	@Test
	void ignoresRowsWithoutCodeOrPrice() {
		when(softixClient.listBranchStock("1")).thenReturn(List.of(
				new StockItem(null, null, null, 1, new BigDecimal("10.00"), null, null),
				new StockItem("SKU-1", null, null, 1, null, null, null),
				row("SKU-1", "100.00")));

		Map<String, BigDecimal> prices = service("1").currentPrices(Set.of("SKU-1"));

		assertThat(prices).containsEntry("SKU-1", new BigDecimal("100.00"));
	}

	@Test
	void rejectsWhenNoBranchesAreConfigured() {
		assertThatThrownBy(() -> service("").currentPrices(Set.of("SKU-1")))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_GATEWAY));
	}

	@Test
	void rejectsWhenSoftixFails() {
		when(softixClient.listBranchStock("1"))
				.thenThrow(new SoftixClientException("fallo"));

		assertThatThrownBy(() -> service("1").currentPrices(Set.of("SKU-1")))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_GATEWAY));
	}

	private SoftixPriceService service(String branches) {
		return new SoftixPriceService(softixClient, branches);
	}

	private StockItem row(String sku, String price) {
		return new StockItem(sku, null, "MONTURA", 1, new BigDecimal(price), null, null);
	}
}
