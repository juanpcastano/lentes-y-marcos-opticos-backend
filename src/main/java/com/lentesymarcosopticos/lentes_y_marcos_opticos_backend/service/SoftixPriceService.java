package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixClient;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixClientException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixDtos.StockItem;

import lombok.extern.slf4j.Slf4j;

/**
 * Precio vivo de Softix por SKU usando el stock de cada sede. Para el checkout
 * se consultan todas las sedes configuradas una sola vez y se arma el mapa de
 * precios, en lugar de consultar producto por producto.
 */
@Service
@Slf4j
public class SoftixPriceService {

	private final SoftixClient softixClient;
	private final List<String> branchIds;

	public SoftixPriceService(SoftixClient softixClient,
			@Value("${softix.branch-ids:}") String configuredBranchIds) {
		this.softixClient = softixClient;
		this.branchIds = Arrays.stream(configuredBranchIds.split(","))
				.map(String::trim)
				.filter(value -> !value.isBlank())
				.toList();
	}

	public Map<String, BigDecimal> currentPrices(Set<String> skus) {
		if (skus == null || skus.isEmpty()) {
			return Map.of();
		}
		if (branchIds.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_GATEWAY,
					"No hay sedes de Softix configuradas para validar precios");
		}

		Map<String, BigDecimal> prices = new HashMap<>();
		try {
			for (String branchId : branchIds) {
				List<StockItem> rows = softixClient.listBranchStock(branchId);
				if (rows == null) {
					continue;
				}
				for (StockItem row : rows) {
					if (row == null || row.codigo() == null || row.valor() == null) {
						continue;
					}
					String sku = row.codigo().trim();
					if (!skus.contains(sku)) {
						continue;
					}
					BigDecimal price = row.valor().setScale(2, RoundingMode.HALF_UP);
					BigDecimal previous = prices.putIfAbsent(sku, price);
					if (previous != null && previous.compareTo(price) != 0) {
						log.warn("Softix devolvió precios distintos para el SKU {} en sedes distintas",
								sku);
					}
				}
			}
			return prices;
		} catch (SoftixClientException ex) {
			throw new ApiException(HttpStatus.BAD_GATEWAY,
					"No fue posible validar los precios en Softix");
		}
	}
}
