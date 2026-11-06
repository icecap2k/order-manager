# Tests web: `@WebMvcTest` y `@SpringBootTest`

> **Objetivo de esta página:** entender los dos tipos de test de la capa web, qué detecta cada uno y qué no, y verlo con tres experimentos reales rompiendo el código a propósito.

## Dos formas de probar una API

Probar un controller tiene un dilema: si cargas **toda** la aplicación, el test es lento y no sabes qué parte falla; si cargas **solo el controller**, es rápido, pero no comprueba que las piezas encajan. Por eso usamos **los dos**:

| | `@WebMvcTest` | `@SpringBootTest` |
|---|---|---|
| **Qué carga** | Solo la capa web: el controller, el manejador de errores y la conversión a JSON | La aplicación **entera**, con su repositorio y todo el cableado |
| **Los casos de uso** | **Mocks** (`@MockitoBean`) | Los reales |
| **Velocidad** | Rápido | Más lento |
| **Responde a** | ¿Traduce bien HTTP? (códigos, JSON, errores) | ¿Encajan las piezas? (cableado, flujos completos) |
| **Nuestra clase** | `OrderControllerTest` | `OrderApiIntegrationTest` |

::: tip Si vienes de Angular
Es la diferencia entre un test unitario de un componente con sus servicios *mockeados* (`TestBed` con `useValue`), y un test de integración que monta los módulos reales. Cada uno encuentra errores que el otro no ve.
:::

Ninguno de los dos abre un puerto de red: usan **`MockMvc`**, un objeto de Spring que simula peticiones HTTP directamente contra la aplicación, en memoria. Es muy rápido, pero significa que no pasa por el servidor real; por eso, además, probamos la aplicación arrancada con `curl` (las respuestas de las páginas anteriores son de ahí).

## `OrderControllerTest`: solo la capa web

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderControllerTest.java#L35-L59{35,36,38,40,41,43,44,46,47,49,50,52,53,55,56,58,59}

### Línea a línea

- **L35** — `@WebMvcTest(OrderController.class)`: carga **solo** la parte web de la aplicación para ese controller: él, el `ApiExceptionHandler`, la conversión a JSON y la validación. No carga `OrdersConfig`, ni repositorios, ni casos de uso.
- **L36** — La clase de test.
- **L38** — La moneda que usarán los tests.
- **L40-L41** — `@Autowired MockMvc mvc;`: Spring nos entrega el `MockMvc` ya configurado.
- **L43-L59** — Seis campos con **`@MockitoBean`**, uno por caso de uso. Es el `@Mock` de Mockito (capítulo 3) pero **registrado dentro del contexto de Spring**: como `OrdersConfig` no está cargada, los casos de uso no existen, y el controller los pide por constructor. `@MockitoBean` crea un mock de cada uno y se lo inyecta. Así el controller se prueba sin lógica real detrás.

### Los nueve tests

| Test | Qué demuestra |
|---|---|
| `createReturns201WithLocationAndBody` | Crear devuelve 201, cabecera `Location` y el JSON esperado |
| `createWithBadCurrencyReturns400WithFieldErrors` | Una moneda inválida da 400 con el error por campo |
| `malformedJsonReturns400` | Un JSON roto da 400 |
| `getReturnsOrderWithLinesAndTotal` | El JSON de un pedido incluye líneas, subtotal y total |
| `getUnknownOrderReturns404ProblemDetail` | Un pedido inexistente da 404 con formato de problema |
| `invalidUuidReturns400` | Un id que no es UUID da 400 |
| `listReturnsAllOrders` | La lista devuelve tantos pedidos como el caso de uso |
| `addLineWithInvalidFieldsReturns400` | Una línea con varios campos inválidos da 400 con todos los errores |
| `businessRuleViolationReturns409` | Una `DomainException` se traduce a 409 |

### Cuatro con lupa

#### Crear: código, cabecera y cuerpo

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderControllerTest.java#L64-L76{66,67,69,70,71,72,73,74,75}

- **L66** — Prepara un pedido real (`Order.create`) que el mock devolverá.
- **L67** — `when(createOrder.execute(EUR)).thenReturn(order)`: configura el mock de `CreateOrder`: "cuando te llamen con EUR, devuelve este pedido". Es el mismo `when/thenReturn` del capítulo 3.
- **L69** — `mvc.perform(post("/orders")...)`: simula una petición `POST /orders` con el cuerpo `{"currency":"EUR"}`. Las comillas dentro del texto Java van escapadas (`\"`).
- **L70** — `status().isCreated()`: la respuesta debe ser `201`.
- **L71** — `header().string("Location", ...)`: y la cabecera `Location` debe apuntar a `/orders/<id>`.
- **L72-L75** — `jsonPath(...)` navega el JSON de la respuesta, donde `$` es la raíz: comprueba el `id`, que el estado sea `CREATED` y que el total sea 0 en EUR. Es el equivalente de `expect(res.body.status).toBe("CREATED")`.

#### Un error de validación

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderControllerTest.java#L78-L84{80,81,82,83}

- **L80** — Envía `{"currency":"euro"}`: no son tres **mayúsculas**.
- **L81** — Espera `400`.
- **L82** — Y que el **título** del error sea exactamente `"Validation failed"`. Este detalle será importante más abajo.
- **L83** — Y que exista un error asociado al campo `currency` (`$.errors.currency`).

#### Un error de negocio

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderControllerTest.java#L141-L150{143,144,146,147,148,149}

- **L143** — Un `id` aleatorio.
- **L144** — Configura el mock: `thenThrow(new DomainException(...))` hace que `ConfirmOrder` **lance** la excepción al ejecutarse. Así se prueba solo la traducción a HTTP, sin necesidad de montar un pedido vacío de verdad.
- **L146-L149** — Hace `POST /orders/<id>/confirm` y espera `409`, el título `"Business rule violated"` y el mensaje original en `detail`.

#### Un pedido que no existe

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderControllerTest.java#L105-L114{107,108,110,111,112,113}

- **L107-L108** — El mock lanza `OrderNotFoundException` para ese `id`.
- **L110-L113** — `GET /orders/<id>`: espera `404`, el título `"Order not found"` y un `detail` con el mensaje que incluye el id.

## `OrderApiIntegrationTest`: la aplicación entera

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderApiIntegrationTest.java#L18-L34{18,19,20,22,23,25,26,27,28,29,30,31,32,33}

- **L18** — `@SpringBootTest`: levanta el contexto **completo**: el controller real, los casos de uso reales (cableados por `OrdersConfig`) y el repositorio según el perfil por defecto (memoria). Aquí nada es un mock.
- **L19** — `@AutoConfigureMockMvc`: como no es `@WebMvcTest`, hay que pedir explícitamente que prepare un `MockMvc`.
- **L20** — La clase.
- **L22-L23** — El `MockMvc`, inyectado.
- **L25-L34** — `createOrder()`: una función auxiliar que crea un pedido de verdad y devuelve su `id`.
- **L26-L28** — Hace `POST /orders` con `{"currency":"EUR"}`.
- **L29** — Exige que la respuesta sea `201`.
- **L30-L32** — `andReturn().getResponse().getContentAsString()` recupera el cuerpo de la respuesta como texto.
- **L33** — `JsonPath.read(json, "$.id")` extrae el campo `id` del JSON. Es la forma de "encadenar" peticiones: el `id` que devolvió una sirve para la siguiente.

### Un flujo completo

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderApiIntegrationTest.java#L42-L60{44,46,49,50,52,54,56,58,59}

- **L44** — Crea un pedido y guarda su `id`.
- **L46-L50** — **Añade una línea**: 2 unidades a 9,99 €. Espera `200` y un total de **19,98** (2 × 9,99).
- **L52-L54** — **Lo confirma**: espera `200` y estado `CONFIRMED`.
- **L56-L59** — **Lo vuelve a consultar** con un `GET`: sigue en `CONFIRMED` y tiene una línea. Este paso es el que demuestra que el cambio **se guardó**: lo lee de nuevo del repositorio.

Es un test que ningún mock podría hacer: recorre el controller, los casos de uso, el dominio y el repositorio **reales**.

### Los otros tres

| Test | Qué demuestra |
|---|---|
| `confirmedOrderRejectsNewLines` | Tras confirmar, añadir una línea da **409** (el error de dominio real, no uno simulado) |
| `lineInAnotherCurrencyIsRejected` | Una línea en USD en un pedido EUR da 409 |
| `cancelledOrderStaysListed` | Un pedido cancelado sigue apareciendo en la lista, con estado `CANCELLED` |

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OrderApiIntegrationTest.java#L84-L92{86,87,89,91}

- **L86-L87** — Crea un pedido y lo cancela.
- **L89** — Pide la lista completa y recoge el cuerpo como texto.
- **L91** — Comprueba que contiene el `id` y la palabra `CANCELLED`. Busca el `id` **dentro** de la lista, en vez de esperar una lista exacta, porque el contexto (y su repositorio en memoria) se **comparte** entre los tests de la clase: otros tests ya habrán creado pedidos.

## Rompe el código para ver qué salta

Tres cambios reales sobre el código de la API, ejecutando los tests web:

| Cambio | `OrderControllerTest` (9) | `OrderApiIntegrationTest` (4) | `OpenApiDocsTest` (1) |
|---|---|---|---|
| `DomainException` → 400 en vez de 409 | **1 falla** (`businessRuleViolationReturns409`) | **2 fallan** (`confirmedOrderRejectsNewLines`, `lineInAnotherCurrencyIsRejected`) | pasa |
| Quitar `@Valid` de `create` | **1 falla** (`createWithBadCurrencyReturns400WithFieldErrors`) | pasan | pasa |
| Quitar el bean de `ListOrders` en `OrdersConfig` | **9 pasan** | **4 errores** | **1 error** |

Tres lecciones, una por fila:

1. **Los dos tipos de test se complementan.** El error de código HTTP lo detectan ambos, por vías distintas: el de capa web con un error simulado, el de integración con uno real del dominio.
2. **El estado HTTP no basta como aserción.** Al quitar `@Valid`, la API **sigue devolviendo 400**: la moneda `"euro"` llega al dominio y `Currency.getInstance` lanza `IllegalArgumentException`, que otro manejador traduce también a 400. Lo único que cambia es el **título** del error (`"Bad request"` en vez de `"Validation failed"`) y la ausencia del detalle por campo. Solo lo caza el test que comprueba el título (L76). Por eso conviene afirmar más que el código de estado.
3. **Los errores de cableado solo los ve un test de contexto completo.** Quitar el bean `ListOrders` deja los **9 tests del controller en verde** (para ellos, `ListOrders` es un mock) mientras la aplicación real **no arranca**. Los tests con `@SpringBootTest` fallan todos, incluido `OpenApiDocsTest`, que no tiene nada que ver con pedidos pero necesita el contexto.

::: danger Un `@WebMvcTest` en verde no significa que la aplicación arranque
Es la lección más valiosa del capítulo. Con mocks se puede probar muy bien la traducción HTTP, pero **nunca** detectarás un bean que falta. Para eso están los tests con el contexto completo.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Qué diferencia hay entre `@Mock` y `@MockitoBean`?
Los dos crean un mock de Mockito. `@Mock` vive solo dentro del test; `@MockitoBean` lo **registra en el contexto de Spring**, sustituyendo (o creando) el bean de ese tipo para que otros beans, como el controller, lo reciban inyectado.
:::

::: details 2. ¿Por qué `OrderControllerTest` no necesita `OrdersConfig`?
Porque `@WebMvcTest` solo carga la capa web, y los casos de uso que el controller pide se sustituyen por mocks con `@MockitoBean`. No hace falta cablear nada real.
:::

::: details 3. ¿Por qué `cancelledOrderStaysListed` busca el id dentro de la lista en vez de comparar la lista entera?
Porque el contexto y su repositorio en memoria se comparten entre los tests de la clase: la lista contiene también los pedidos de otros tests. Solo se puede afirmar con seguridad que el suyo está.
:::

::: details 4. Quitas `@Valid` de `create` y la API sigue devolviendo 400 para una moneda inválida. ¿Cómo lo detectan los tests?
Porque `createWithBadCurrencyReturns400WithFieldErrors` no solo comprueba el 400, sino también el título `"Validation failed"` y el error del campo `currency`, que desaparecen al quitar `@Valid` (el 400 que queda lo genera el manejador de `IllegalArgumentException` con otro título).
:::
