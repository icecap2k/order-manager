# OpenAPI y Swagger UI

> **Objetivo de esta página:** ver cómo la API se documenta sola, qué genera exactamente `springdoc` a partir de los controllers, y cómo la completamos a mano para que sea un contrato fiable.

## Qué es OpenAPI

**OpenAPI** es un estándar para describir una API REST en un fichero JSON: qué rutas existen, qué reciben y qué devuelven. **Swagger UI** es una página web que lee ese fichero y lo muestra como documentación interactiva, donde incluso puedes probar los endpoints desde el navegador.

La librería **springdoc** lee nuestros controllers y DTOs y genera todo eso **automáticamente**. No hay que escribir ni un fichero de documentación.

::: tip Si vienes de TypeScript
Es lo que hace `@nestjs/swagger` en NestJS, o `swagger-jsdoc` en Express: genera la especificación OpenAPI a partir del código y sirve la interfaz de Swagger.
:::

Con la aplicación arrancada, hay dos direcciones:

| URL | Qué es |
|---|---|
| <http://localhost:8080/swagger-ui> | La interfaz interactiva |
| <http://localhost:8080/v3/api-docs> | La especificación en JSON |

## Lo que escribimos nosotros: título y reglas globales

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/config/OpenApiConfig.java#L10-L31{10,11,13,14,15,16,17,18,19,23,24,25,26,27,28,29,30}

### Línea a línea

- **L10-L11** — `@Configuration` y la clase: define beans, como `OrdersConfig`.
- **L13-L14** — `@Bean OpenAPI ordersOpenApi()`: springdoc busca un bean de tipo `OpenAPI` y lo usa como base de la especificación.
- **L15-L19** — Construye el objeto raíz con estilo **fluido** (cada método devuelve el objeto): el título (`"Order Manager API"`), la versión y una descripción.
- **L23-L24** — `@Bean OpenApiCustomizer`: un gancho de springdoc que recibe la especificación **ya generada** y puede retocarla.
- **L25** — Recorre todos los esquemas (`components.schemas`): uno por cada DTO.
- **L26** — Solo los que acaban en `Response` (los DTOs de salida) y que tengan propiedades.
- **L27** — Los marca **todos los campos como obligatorios**. Nuestras respuestas nunca llevan `null`, pero springdoc no lo sabe y por defecto los declara opcionales. Sin esto, el cliente generado tendría `id?: string` y tendría que comprobar nulos que nunca llegan.

El resto (rutas, parámetros, esquemas) lo deduce springdoc del código, con una excepción importante: las respuestas, que veremos ahora.

## Qué genera springdoc, y qué tuvimos que anotar

Con solo controllers y DTOs, springdoc generaba esto (lo comprobamos al abrir `/v3/api-docs`):

- **`POST /orders` aparecía con respuesta `200`, y en realidad devuelve `201`.** springdoc deduce el código de la firma del método y no ve que dentro usamos `ResponseEntity.created(...)`.
- **No aparecía ningún error.** Los `400`, `404`, `409` y `503` salen de `ApiExceptionHandler`, no de los controllers, y springdoc no los relaciona con cada endpoint.

La corrección es anotar cada método del controller con `@ApiResponse` (ver la [página del controller](./controller#documentar-las-respuestas)). Ahora la especificación dice lo que ocurre de verdad:

| Operación | Respuestas documentadas |
|---|---|
| `GET /orders` | `200` |
| `POST /orders` | `201`, `400` |
| `GET /orders/{id}` | `200`, `400`, `404` |
| `POST /orders/{id}/lines` | `200`, `400`, `404`, `409` |
| `POST /orders/{id}/confirm` | `200`, `400`, `404`, `409` |
| `POST /orders/{id}/cancel` | `200`, `400`, `404`, `409` |
| `GET /orders/{id}/risk` | `200`, `400`, `404`, `503` |

Y siete esquemas: `CreateOrderRequest`, `AddLineRequest`, `OrderResponse`, `LineResponse`, `MoneyResponse`, `RiskResponse` y `ProblemDetail` (el formato de todos los errores).

::: warning Un detalle que costó descubrir
Al añadir `@ApiResponse` para los errores, **desaparecieron los `200`** de esos endpoints: en cuanto declaras alguna respuesta a mano, springdoc deja de añadir la de por defecto. Hubo que declarar también el `200` explícitamente. Lo vimos al listar las respuestas por operación tras el primer intento; sin esa comprobación, la especificación habría quedado sin el caso de éxito.
:::

## Del documento al contrato

Una especificación generada en cada arranque es documentación; para que sea un **contrato** hay que **fijarla en un fichero** que los demás consuman. Es `contract/openapi.json`, en la raíz del repositorio, y de él se generan los tipos del frontend (ver [capítulo 9, contrato compartido](../integracion/contrato)).

## Sus tests

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OpenApiDocsTest.java#L20-L35{20,21,27,28,29,30,31,32,33,34}

- **L20-L21** — `@SpringBootTest` levanta la aplicación completa y `@AutoConfigureMockMvc` prepara un `MockMvc` para hacerle peticiones sin abrir un puerto. Se explican en la [página de tests web](./tests-web).
- **L27-L28** — `@Test` y el nombre: "la documentación describe los endpoints de pedidos".
- **L29-L30** — Hace `GET /v3/api-docs` y espera un `200`.
- **L31** — `jsonPath("$.info.title")`: comprueba el título. `jsonPath` navega el JSON de la respuesta: `$` es la raíz.
- **L32-L34** — Comprueba que existen tres rutas en `paths`. Como contienen caracteres especiales (`/`, `{`), se acceden con corchetes y comillas.

Este primer test es **modesto**: comprueba que la documentación existe, no su contenido. Por eso hay un segundo test, que sí vigila el contenido (se explica en el [capítulo 9](../integracion/contrato)).

## Para comprobar lo que has entendido

::: details 1. ¿Quién genera la especificación OpenAPI: nosotros o springdoc?
Casi toda la genera springdoc leyendo controllers y DTOs. Nosotros aportamos el título, la versión, las respuestas (`@ApiResponse`) y la regla de campos obligatorios.
:::

::: details 2. ¿Por qué `POST /orders` figuraba con `200` si realmente devuelve `201`?
Porque springdoc deduce la respuesta de la firma del método (`ResponseEntity<OrderResponse>`) y no ve que dentro se usa `created(...)`. Hay que anotar el endpoint con `@ApiResponse(responseCode = "201")`.
:::

::: details 3. ¿Por qué no aparecían los errores 400, 404 y 409 en la especificación?
Porque se generan en `ApiExceptionHandler`, no en los controllers, y springdoc documenta lo que ve en los controllers. Hay que declararlos en cada método.
:::
