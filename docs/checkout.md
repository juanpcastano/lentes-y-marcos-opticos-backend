# Checkout y validación de inventario

Implementado el 2026-12-05 como Fase 4. Este documento describe el flujo
previo al pago real de Wompi (Fase 5).

## Objetivo

Evitar que un cliente inicie un pago cuando el carrito, la ficha Softix, la
disponibilidad, el precio o la entrega no son válidos. La sesión de checkout
**no es un pedido** y no descuenta stock.

## Flujo

```text
carrito (estado temporal del navegador)
  -> POST /api/checkout/sessions
       valida usuario, ficha Softix, productos, stock vivo, precio vivo y entrega
       deja una sesión con snapshots y una referencia única
  -> el cliente revisa el pedido y los cambios de precio/cantidad, si los hay
  -> POST /api/checkout/sessions/{reference}/validate
       revalida stock y precio justo antes de iniciar el pago
       si falla, no se abre el pago ni se cobra
  -> pago (mock en desarrollo o Wompi en Fase 5)
  -> confirmación del pago / webhook
       OrderService.createFromSession crea el pedido y el pago aprobados
```

El pedido solo existe después de un pago confirmado. La sesión no reemplaza esa
regla. La revalidación de stock y precio ocurre **antes** de abrir el pago, no
después de que el cliente haya pagado.

## Modelo

Migración `V130__create_checkout_sessions.sql`.

### `checkout_sessions`

- usuario;
- `reference` única y opaca, que será la referencia de Wompi;
- estado: `OPEN`, `COMPLETED`, `EXPIRED`, `CANCELLED`;
- método de entrega (`DELIVERY` o `PICKUP`);
- snapshot de nombre, teléfono, `softix_client_id` y dirección;
- subtotal, envío, total y moneda;
- `expires_at`, `completed_at` y `completed_order_id`;
- fechas de creación y actualización.

### `checkout_session_items`

Snapshot por línea: producto, SKU, nombre, marca, referencia, color, imagen,
precio unitario vivo, precio anterior, cantidad solicitada, cantidad validada,
disponibilidad y total de línea.

## Validaciones

1. Usuario autenticado, teléfono verificado y cuenta vinculada a Softix.
2. Ficha Softix consultada en vivo por el documento guardado en
   `users.softix_client_id`: debe existir, tener documento, no estar bloqueada
   para ventas y su móvil debe seguir coincidiendo con el teléfono verificado.
3. Carrito no vacío, sin productos duplicados y con un máximo de 50 líneas.
4. Productos existentes, activos y con SKU.
5. Domicilio: dirección propia y ciudad activa. Recogida: no exige dirección.
6. Disponibilidad viva con `GET /api/Inventories/available/{sku}`.
7. Precio vivo con `GET /api/Inventarios/monturas/lista/{sede}` para todas las
   sedes configuradas en `SOFTIX_BRANCH_IDS`.

Si Softix no responde, no se crea la sesión y no se puede pagar.

## Stock y precio

- Si el stock bajó, la cantidad se ajusta al máximo disponible y se devuelve un
  aviso `QUANTITY_ADJUSTED`.
- Si el stock llegó a 0, la sesión no se crea y se devuelve `409` con el
  producto afectado.
- Si el precio vivo difiere del precio local que mostró el carrito, se usa el
  precio vivo, se devuelve un aviso `PRICE_CHANGED` y el cliente decide si paga
  el total actualizado. El backend actualiza `products.price` con el precio
  vivo, de modo que catálogo, ficha y carrito muestran el mismo valor; la
  sesión conserva `previous_unit_price` para poder explicar el cambio.
- Justo antes de abrir el pago se revalidan stock y precio con
  `POST /api/checkout/sessions/{reference}/validate`. Si cambiaron otra vez, no
  se cobra y se pide revisar el total.
- Cuando el pago ya fue confirmado, el webhook no rechaza por stock o precio:
  crea el pedido y, si Softix falla al registrar la venta, queda pendiente para
  gestión administrativa.
- No hay reserva de stock. La venta en Softix (Fase 6) es el último control; si
  falla después del pago, el pedido queda para gestión administrativa.

## Precio y centavos

No se redondea a pesos. Se conservan los centavos que devuelve Softix y solo se
normaliza a dos decimales. El monto para Wompi se obtiene con
`total.movePointRight(2)`; el frontend muestra centavos cuando existen.

## Referencia de Wompi

La referencia de la sesión tiene el formato `LM-<uuid sin guiones>`. Es única,
opaca y no revela el pedido. En la Fase 5 se usará como `reference` de Wompi y
se firmará con SHA-256 de
`reference + amount_in_cents + currency + integrity_secret`.

La Fase 4 no redirige a Wompi. Solo deja la referencia, el monto y la sesión
validada listos.

## Pago simulado

El mock reproduce el orden de producción:

1. `POST /api/checkout/sessions/{reference}/validate` revalida stock, precio y
   ficha. Si falla, el frontend no abre la ventana de pago.
2. `POST /api/checkout/sessions/{reference}/mock-pay` simula la confirmación del
   pago/webhook y crea el pedido con `provider = MOCK`. No vuelve a validar stock
   ni precio, porque en producción el dinero ya se habría debitado.

El mock-pay está disponible solo con `CHECKOUT_MOCK_PAYMENT_ENABLED=true` y es un
puente de desarrollo hasta la Fase 5. Es idempotente: si la sesión ya está
`COMPLETED`, devuelve el pedido existente y no crea otro.

## Endpoints

| Método | Ruta | Uso |
|---|---|---|
| `POST` | `/api/checkout/sessions` | Valida el carrito y crea la sesión. |
| `GET` | `/api/checkout/sessions/{reference}` | Consulta el estado de la sesión. |
| `POST` | `/api/checkout/sessions/{reference}/validate` | Revalida stock y precio antes de abrir el pago. |
| `POST` | `/api/checkout/sessions/{reference}/cancel` | Cancela una sesión que el usuario abandonó. |
| `POST` | `/api/checkout/sessions/{reference}/mock-pay` | Simula la confirmación del pago y crea el pedido (solo desarrollo). |

Todos requieren autenticación y solo permiten acceder a sesiones del propio
usuario.

## Errores relevantes

- `400`: carrito vacío, duplicados, dirección faltante o inválida.
- `404`: sesión o dirección inexistente para el usuario.
- `409`: producto no disponible, stock insuficiente, ficha bloqueada, teléfono
  de la ficha cambiado, precio cambiado al validar antes del pago o sesión
  cancelada.
- `410`: sesión expirada.
- `502`: Softix no disponible.

## Configuración

```properties
CHECKOUT_MOCK_PAYMENT_ENABLED=true
CHECKOUT_SESSION_TTL_MINUTES=15
CHECKOUT_SESSION_RETENTION_DAYS=7
CHECKOUT_SESSION_CLEANUP_CRON=0 */10 * * * *
CHECKOUT_SHIPPING_COST=0
```

El envío sigue en `0` hasta que la óptica defina la regla real. Las sesiones
vencidas se marcan con una tarea programada y las antiguas se eliminan; el
pedido conserva sus propios snapshots. Cuando el usuario cancela la ventana de
pago o vuelve al carrito, el frontend llama a `/cancel` y la sesión pasa a
`CANCELLED`; si abandona la página, la sesión expira a los 15 minutos.

## Pendiente para la Fase 5

- Crear la transacción o el checkout de Wompi con la referencia y el monto de la
  sesión.
- Añadir `WOMPI_INTEGRITY_SECRET` y calcular `signature:integrity`.
- Implementar el webhook público, validar firma, monto, moneda y referencia.
- Crear el pedido desde el webhook reutilizando `OrderService.createFromSession`.
- Llamar a `validateSession` justo antes de crear la transacción de Wompi; el
  webhook no debe revalidar stock/precio.
- Definir el comportamiento de pagos rechazados, pendientes y expirados.
