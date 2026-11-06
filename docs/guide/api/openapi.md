# OpenAPI y Swagger UI

> **Objetivo de esta página:** ver cómo la API se documenta sola, qué genera exactamente `springdoc` a partir de los controllers, y dónde la documentación automática se queda corta.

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

## Lo único que escribimos: el título

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/config/OpenApiConfig.java#L8-L19{8,9,11,12,13,14,15,16,17}

### Línea a línea

- **L8** — `@Configuration`: la clase define beans, como `OrdersConfig`.
- **L9** — `public class OpenApiConfig`.
- **L11** — `@Bean`: registra el objeto que devuelve el método. springdoc busca un bean de tipo `OpenAPI` y lo usa como base de la especificación.
- **L12** — `OpenAPI ordersOpenApi()`: el método que lo fabrica.
- **L13** — `new OpenAPI()`: el objeto raíz de la especificación.
- **L14** — `.info(new Info()...)`: la sección de información general, construida con un estilo **fluido**: cada método devuelve el objeto, así que se encadenan.
- **L15-L17** — El título (`"Order Manager API"`), la versión (`"0.0.1"`) y una descripción.

Todo lo demás (rutas, parámetros, esquemas) lo deduce springdoc del código.

## Qué genera springdoc, en realidad

Esto es lo que produce de verdad la aplicación (OpenAPI 3.1):

| Operación | Nombre (`operationId`) | Respuestas documentadas |
|---|---|---|
| `GET /orders` | `list` | `200` |
| `POST /orders` | `create` | `200` |
| `GET /orders/{id}` | `get` | `200` |
| `POST /orders/{id}/lines` | `addLine` | `200` |
| `POST /orders/{id}/confirm` | `confirm` | `200` |
| `POST /orders/{id}/cancel` | `cancel` | `200` |

Y cinco esquemas, uno por cada DTO: `CreateOrderRequest`, `AddLineRequest`, `OrderResponse`, `LineResponse` y `MoneyResponse`. El nombre de cada operación sale del nombre del método Java del controller.

## Dónde se queda corta

::: warning La documentación automática solo ve lo que el código dice "de frente"
Mira la tabla con atención:

- **`POST /orders` aparece con respuesta `200`, y en realidad devuelve `201`.** springdoc no sabe que dentro del método usamos `ResponseEntity.created(...)`: lo deduce de la firma y asume el código por defecto. La documentación **contradice** el comportamiento real.
- **No aparece ningún error.** Los `400`, `404` y `409` que vimos en la página anterior no existen en la especificación, porque salen de `ApiExceptionHandler`, no de los controllers.
- **No hay descripciones por endpoint.** No hemos añadido anotaciones de OpenAPI (`@Operation`, `@ApiResponse`, `@Schema`).
:::

Para que la documentación fuera fiel habría que anotarla a mano. Es un buen ejercicio, pero también una lección importante: **una documentación generada es tan buena como la información que le das**, y conviene contrastarla con el comportamiento real (por eso en esta guía mostramos respuestas capturadas de la aplicación en marcha).

## Su test

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OpenApiDocsTest.java#L13-L28{13,14,20,21,22,23,24,25,26,27}

- **L13-L14** — `@SpringBootTest` levanta la aplicación completa y `@AutoConfigureMockMvc` prepara un `MockMvc` para hacerle peticiones sin abrir un puerto. Los dos se explican en la [página de tests web](./tests-web).
- **L20-L21** — `@Test` y el nombre: "la documentación describe los endpoints de pedidos".
- **L22** — Hace `GET /v3/api-docs`.
- **L23** — Espera un `200`.
- **L24** — `jsonPath("$.info.title").value("Order Manager API")`: comprueba que el título es el configurado. `jsonPath` navega el JSON de la respuesta: `$` es la raíz.
- **L25-L27** — Comprueba que existen tres rutas en `paths`. Como las rutas contienen caracteres especiales (`/`, `{`), se acceden con corchetes y comillas: `$.paths['/orders/{id}/confirm']`.

Es un test **modesto**: comprueba que la documentación existe y menciona las rutas principales, pero no su contenido. No habría detectado el defecto del `201` de arriba.

## Para comprobar lo que has entendido

::: details 1. ¿Quién genera la especificación OpenAPI: nosotros o springdoc?
Casi toda la genera springdoc leyendo controllers y DTOs. Nosotros solo aportamos el título, la versión y la descripción en `OpenApiConfig`.
:::

::: details 2. ¿Por qué `POST /orders` figura con `200` si realmente devuelve `201`?
Porque springdoc deduce la respuesta de la firma del método (`ResponseEntity<OrderResponse>`) y no ve que dentro se usa `created(...)`. Habría que anotar el endpoint a mano (`@ApiResponse(responseCode = "201")`) para que fuera exacto.
:::

::: details 3. ¿Por qué no aparecen los errores 400, 404 y 409 en la especificación?
Porque se generan en `ApiExceptionHandler`, no en los controllers, y springdoc documenta lo que ve en los controllers.
:::
