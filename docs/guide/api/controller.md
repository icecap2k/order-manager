# `OrderController`: la puerta de entrada

> **Objetivo de esta página:** leer el controller, la clase que recibe las peticiones HTTP, y ver que no contiene ninguna regla de negocio: solo traduce HTTP a llamadas a casos de uso.

El controller es un **adaptador de entrada**, hermano del repositorio (que era un adaptador de salida). Su trabajo tiene tres pasos, siempre los mismos:

1. **Recibir** la petición y convertir el JSON y la URL en tipos de Java.
2. **Llamar** al caso de uso adecuado.
3. **Devolver** el resultado como JSON, con el código HTTP correcto.

## Los endpoints

| Método y ruta | Método Java | Caso de uso | Respuesta |
|---|---|---|---|
| `POST /orders` | `create` | `CreateOrder` | `201 Created` + cabecera `Location` |
| `GET /orders` | `list` | `ListOrders` | `200` |
| `GET /orders/{id}` | `get` | `GetOrder` | `200` |
| `POST /orders/{id}/lines` | `addLine` | `AddLineToOrder` | `200` |
| `POST /orders/{id}/confirm` | `confirm` | `ConfirmOrder` | `200` |
| `POST /orders/{id}/cancel` | `cancel` | `CancelOrder` | `200` |

::: tip Si vienes de TypeScript (NestJS o Express)
| Spring | NestJS | Express |
|---|---|---|
| `@RestController` | `@Controller()` | un `Router` |
| `@RequestMapping("/orders")` | `@Controller('orders')` | `router.use('/orders', ...)` |
| `@PostMapping`, `@GetMapping` | `@Post()`, `@Get()` | `router.post`, `router.get` |
| `@PathVariable UUID id` | `@Param('id') id` | `req.params.id` |
| `@RequestBody` | `@Body()` | `req.body` |
:::

## La clase y sus dependencias

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderController.java#L33-L45{33,34,35,37,39,40,41,42,43,44,45}

### Línea a línea

- **L33** — `@RestController`: marca la clase como controller REST. Equivale a `@Controller` más `@ResponseBody`: lo que devuelvan sus métodos se escribe directamente como **cuerpo de la respuesta** (JSON), en lugar de interpretarse como el nombre de una vista HTML.
- **L34** — `@RequestMapping("/orders")`: la ruta base. Todos los endpoints de la clase cuelgan de `/orders`.
- **L35** — `public class OrderController`: una clase normal.
- **L37** — Una constante con el tipo de contenido de los errores (`application/problem+json`), que usan las anotaciones de documentación (ver [más abajo](#documentar-las-respuestas)).
- **L39-L45** — Campos `private final`, uno por caso de uso: los seis de este capítulo y, el último (`assessOrderRisk`), añadido en la épica 7. Fíjate en lo que **no** hay: ni un `OrderRepository`, ni acceso a la base de datos. El controller solo conoce casos de uso.

## El constructor: Spring rellena las dependencias

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderController.java#L47-L62{47,48,49,50,51,52,53,54,55,56,57,58,59,60,61}

- **L47-L54** — El constructor pide, como parámetros, los casos de uso (los seis de este capítulo y, desde la épica 7, `AssessOrderRisk`, que se explica en el [capítulo 7](../servicio-python/cliente-java)). Es **inyección por constructor**, la misma idea que viste en los casos de uso. Con un único constructor, Spring lo usa solo: ve qué tipos pide, busca objetos de esos tipos que tenga registrados y se los pasa. (De dónde salen lo explica la [página de cableado](./cableado).)
- **L55-L61** — Guarda cada dependencia en su campo.

## Crear un pedido

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderController.java#L64-L70{64,65,66,67,68,69}

- **L64-L65** — Dos `@ApiResponse`: documentan que el endpoint responde `201` (con un `OrderResponse`) y `400` (con un `ProblemDetail`). No cambian el comportamiento, solo la especificación OpenAPI (ver [abajo](#documentar-las-respuestas)).
- **L66** — `@PostMapping` sin ruta: atiende `POST /orders` (la ruta base de la clase).
- **L67** — La firma tiene tres detalles:
  - **`ResponseEntity<OrderResponse>`** es el tipo de respuesta cuando quieres controlar el código HTTP y las cabeceras, no solo el cuerpo.
  - **`@RequestBody`** le dice a Spring que convierta el **JSON del cuerpo** en un objeto `CreateOrderRequest`.
  - **`@Valid`** activa las reglas de validación de ese DTO antes de entrar al método (la [página de validación](./validacion-y-errores) lo detalla).
- **L68** — Convierte la cadena `"EUR"` a un `Currency` y llama al caso de uso, que devuelve el pedido creado.
- **L69** — `ResponseEntity.created(URI)` construye una respuesta **`201 Created`** con la cabecera `Location` apuntando al nuevo recurso (`/orders/<id>`), y `.body(...)` le pone el JSON de respuesta, ya traducido por el mapper.

La petición y la respuesta reales:

```bash
curl -i -X POST localhost:8080/orders -H 'Content-Type: application/json' -d '{"currency":"EUR"}'
```

```http
HTTP/1.1 201
Location: /orders/9ebe313e-6b83-4428-a84b-6af130e5e842
Content-Type: application/json

{"id":"9ebe313e-6b83-4428-a84b-6af130e5e842","currency":"EUR","status":"CREATED","lines":[],"total":{"amount":0.00,"currency":"EUR"}}
```

Es una ejecución real contra la aplicación arrancada; el identificador será distinto en la tuya. Fíjate en que la cabecera `Location` y el `id` del cuerpo coinciden: el cliente ya sabe dónde está el pedido que acaba de crear.

## Listar y consultar

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderController.java#L72-L83{72,73,74,77,78,79,80,81,82}

- **L72-L74** — `list`: `@GetMapping` atiende `GET /orders`. Llama a `ListOrders` y convierte cada pedido a su DTO con `stream().map(OrderMapper::toResponse).toList()`. Al devolver directamente una lista, el código HTTP por defecto es `200`.
- **L77-L79** — Las anotaciones de respuesta: `200`, `400` (id mal formado) y `404` (no existe).
- **L80** — `@GetMapping("/{id}")` atiende `GET /orders/<algo>`: la parte entre llaves es una **variable de ruta**.
- **L81** — `@PathVariable UUID id`: Spring toma ese trozo de la URL y lo **convierte a `UUID`**. Si no tiene forma de UUID (`/orders/not-a-uuid`), falla antes de entrar al método y la API responde `400`.
- **L82** — Llama a `GetOrder` y traduce el resultado.

## Las tres acciones sobre un pedido

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderController.java#L85-L110{85,86,87,88,89,90,91,94,95,96,97,98,99,100,103,104,105,106,107,108,109}

- **L85-L88** — Las anotaciones de respuesta de `addLine`: `200`, `400`, `404` y `409` (el estado del pedido no lo permite).
- **L89-L91** — `addLine`: `POST /orders/<id>/lines`. Combina las dos formas de entrada: el `id` viene de la **URL** y la línea del **cuerpo JSON** (con `@Valid`). `OrderMapper.toDomain(request)` convierte el DTO en una `OrderLine` del dominio, se la pasa al caso de uso y el resultado se traduce a respuesta.
- **L94-L100** — `confirm` (anotaciones `200`, `400`, `404`, `409` en L94-L97): `POST /orders/<id>/confirm`. Una sola línea: llama al caso de uso y traduce.
- **L103-L109** — `cancel` (anotaciones en L103-L106): idéntico, con `CancelOrder`.

Todos los métodos son prácticamente de una línea. **Ninguno tiene un `if`**, ni una regla, ni acceso a datos. Si el controller empezara a decidir cosas, estaríamos filtrando lógica de negocio hacia la capa web.

## Documentar las respuestas

Las líneas `@ApiResponse` que has visto sobre cada método **no hacen nada en ejecución**: solo alimentan la especificación OpenAPI. Existen porque springdoc, por sí solo, documentaba `POST /orders` como `200` y no mostraba ningún error (detalle en la [página de OpenAPI](./openapi)). Con ellas, cada endpoint declara los códigos que puede devolver: `201`/`200` con su DTO y `400`, `404`, `409` o `503` con un `ProblemDetail` (el formato de error de la API).

El coste es repetición: cinco métodos llevan casi las mismas anotaciones. Es una deuda conocida; una alternativa sería agruparlas en una anotación propia.

## ¿Por qué así?

- **`POST /orders/{id}/confirm` y no `PATCH /orders/{id}` con `{ "status": "CONFIRMED" }`.** Confirmar o cancelar no es "cambiar un campo": son **operaciones de negocio** con sus propias reglas (no se confirma un pedido vacío). Modelarlas como acciones con nombre refleja el dominio y evita que el cliente intente cualquier cambio de estado arbitrario.
- **Solo `create` devuelve `201`.** Es lo correcto: es el único endpoint que *crea* un recurso nuevo, y por eso lleva `Location`.
- **El controller no maneja los errores.** Si un caso de uso lanza `DomainException` u `OrderNotFoundException`, el controller no hace `try/catch`: un componente aparte los convierte en respuestas HTTP (lo verás en la página de errores).

## Para comprobar lo que has entendido

::: details 1. ¿Qué hace `@RequestBody` y qué hace `@PathVariable`?
`@RequestBody` convierte el JSON del **cuerpo** de la petición en un objeto Java. `@PathVariable` toma un trozo de la **URL** (lo que va entre llaves) y lo convierte al tipo indicado.
:::

::: details 2. ¿Por qué `create` devuelve un `ResponseEntity` y los demás métodos devuelven el DTO directamente?
Porque `create` necesita controlar el código HTTP (`201`) y una cabecera (`Location`). Los demás se conforman con el `200` por defecto, así que basta devolver el objeto.
:::

::: details 3. ¿Cómo recibe el controller sus casos de uso si nadie escribe `new OrderController(...)`?
Spring lo construye por nosotros: ve que el constructor pide un tipo por cada caso de uso, busca objetos de esos tipos que tenga registrados y se los pasa. De dónde salen esos objetos lo explica la página de cableado.
:::

::: details 4. Alguien propone añadir en `confirm` un `if (pedido.lineas().isEmpty()) ...`. ¿Está bien?
No. Esa regla ya vive en el dominio (`Order.confirm`). Si se repite en el controller, habría dos sitios que mantener, y el resto de llamadores del caso de uso no la tendrían. El controller solo traduce.
:::
