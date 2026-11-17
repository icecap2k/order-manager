# El cliente Java: llamar a Python

> **Objetivo de esta página:** conectar Spring con el servicio Python usando exactamente el patrón que ya conoces: un **puerto** en la capa de aplicación y un **adaptador** en infraestructura.

Hasta ahora el único "mundo exterior" del backend era la base de datos, y lo escondíamos tras `OrderRepository`. Un servicio HTTP es otro mundo exterior, así que el patrón se repite sin cambios:

```mermaid
flowchart LR
  ctl["OrderController<br/>GET /orders/{id}/risk"]:::infra
  uc["AssessOrderRisk<br/>(caso de uso)"]:::app
  port["RiskAssessor<br/>(puerto)"]:::app
  http["HttpRiskAssessor<br/>(adaptador)"]:::infra
  py["risk-service<br/>FastAPI"]:::ext
  ctl --> uc --> port
  http -.->|implementa| port
  http -->|POST /risk/assess| py
  classDef app fill:#047857,stroke:#065f46,color:#fff
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
  classDef ext fill:#7c3aed,stroke:#5b21b6,color:#fff
```

El caso de uso ni sabe que existe HTTP, ni Python, ni JSON. Mañana podría cambiarse por un modelo local o por otra empresa sin tocarlo.

::: tip Si vienes de Angular
Es el mismo razonamiento que inyectar un `HttpClient` detrás de una interfaz `RiskGateway` en vez de llamar a `fetch` desde el componente. El puerto es la interfaz; `HttpRiskAssessor` es la implementación real; en los tests se sustituye por una falsa.
:::

## El puerto

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/port/RiskAssessor.java#L7-L19{7,9,15,18}

### Línea a línea

- **L7** — `public interface RiskAssessor`: el contrato, sin ninguna anotación de Spring.
- **L9** — `enum Level`: los tres niveles, declarados **dentro** de la interfaz para que viajen con ella.
- **L15** — `record Assessment(...)`: el resultado como `record` inmutable (puntuación, nivel, motivos).
- **L18** — `Assessment assess(Order order)`: la única operación. Recibe un pedido **del dominio**, no un DTO, y devuelve el resultado.

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/port/RiskServiceUnavailableException.java#L3-L9{4,6,7}

- **L4** — Una excepción propia que **no es de HTTP**: el caso de uso solo sabe que "el servicio no pudo responder", sin saber si fue un timeout o un 500.
- **L6-L7** — Guarda el mensaje y la excepción original (`cause`), para no perder la pista de qué falló de verdad.

## El caso de uso

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/AssessOrderRisk.java#L8-L22{8,10,11,13,14,15,18,19,20}

- **L8** — Clase normal, sin `@Service`: igual que los otros seis casos de uso, se registra en `OrdersConfig`.
- **L10-L11** — Dos dependencias, **ambas puertos**: el repositorio y el evaluador de riesgo.
- **L13-L15** — Constructor que las guarda.
- **L18** — `execute` recibe solo el id del pedido.
- **L19** — Carga el pedido o lanza `OrderNotFoundException`, el mismo patrón que `GetOrder`.
- **L20** — Delega en el puerto. No hay nada más: este caso de uso solo une dos puertos.

## El adaptador HTTP

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/client/HttpRiskAssessor.java#L12-L24{12,14,16,18,20,22,23}

- **L12** — `implements RiskAssessor`: aquí es donde el adaptador "enchufa" en el puerto.
- **L14-L18** — Tres `record` privados que describen el **JSON del otro servicio**: una línea, la petición y la respuesta. Son el equivalente de las interfaces TypeScript que escribirías para tipar un `fetch`. Viven dentro del adaptador porque el formato del servicio Python es un detalle suyo, no del dominio.
- **L20** — El `RestClient` de Spring, el cliente HTTP moderno (el sucesor de `RestTemplate`).
- **L22-L23** — Se lo pasan por constructor, así los tests pueden darle uno falso.

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/client/HttpRiskAssessor.java#L26-L39{27,28,29,31,32,33,34,35,36}

- **L27** — `assess` cumple el contrato del puerto.
- **L28-L30** — Convierte las líneas del dominio en `LineBody`: id, cantidad y el importe (`unitPrice().amount()` es un `BigDecimal`).
- **L31** — Construye el cuerpo con el código de moneda (`"EUR"`).
- **L32** — `try`: toda la llamada de red puede fallar.
- **L33** — La cadena de llamadas: `post()` inicia una petición POST, `uri("/risk/assess")` añade la ruta a la URL base, `body(body)` la serializa a JSON, `retrieve()` la envía y `body(ResponseBody.class)` convierte la respuesta en un objeto. Un código 4xx o 5xx lanza excepción.
- **L34** — Traduce la respuesta del servicio a `Assessment`, el tipo del puerto.
- **L35-L36** — Cualquier fallo se traduce a `RiskServiceUnavailableException`, conservando la causa.

::: warning Una decisión discutible
En L35 se captura también `NullPointerException`. Es para el caso en que el servicio responda `200` **sin cuerpo**: `body(...)` devuelve `null` y `response.score()` falla. Funciona (hay un test), pero capturar un NPE es un olor: lo limpio sería comprobar `null` de forma explícita. Queda anotado como mejora.
:::

## La configuración

<<< @/../backend/src/main/resources/application.properties#L9-L11{10,11}

- **L10** — `risk.service.base-url`: dónde está el servicio. Cambiarlo no requiere recompilar.
- **L11** — `risk.service.timeout=2s`: sin límite de tiempo, un servicio Python colgado **colgaría también al backend Java**. Con 2 segundos, falla rápido.

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/config/OrdersConfig.java#L73-L88{73,74,75,76,77,78,79,80,81,84,85,86}

- **L73-L74** — Un `@Bean` de tipo `RiskAssessor` (el puerto) que recibe, con `@Value`, los dos valores de `application.properties`. `${risk.service.timeout:2s}` lleva un valor por defecto tras los dos puntos, por si falta.
- **L77-L79** — Crea la fábrica de peticiones con los tiempos máximos de conexión y de lectura.
- **L80-L81** — Construye el `RestClient` con la URL base y lo mete en el adaptador. **Este es el único sitio** donde alguien sabe que el puerto lo implementa HTTP.
- **L84-L86** — El bean del caso de uso, con el repositorio y el evaluador.

## El endpoint y el error 503

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderController.java#L112-L119{112,113,114,115,116,117,118}

- **L112-L115** — Las anotaciones de respuesta: `200`, `400`, `404` y `503` (el servicio Python no responde).
- **L116** — `@GetMapping("/{id}/risk")`: atiende `GET /orders/{id}/risk`.
- **L117** — Recibe el `id` de la ruta y devuelve un `RiskResponse`.
- **L118** — Llama al caso de uso y convierte el resultado con `RiskResponse.from(...)`.

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/dto/RiskResponse.java#L7-L12{7,8,10,11}

- **L7-L8** — `RiskResponse`: el DTO de salida, un `record` de tres campos. El nivel viaja como `String`, no como el `enum` del puerto, para que el contrato HTTP no dependa de un tipo interno; `@Schema(allowableValues = ...)` documenta los tres valores posibles en la especificación.
- **L10-L11** — Método estático que traduce el `Assessment` del puerto a este DTO (`level().name()` convierte el enum en texto). Es la misma idea que `OrderMapper`, pero para un solo tipo.

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L25-L28{25,26,27}

- **L25-L27** — Si el servicio Python no responde, el cliente recibe un **503 Service Unavailable** con un `ProblemDetail`, no un 500 genérico. Un 503 dice "no es culpa de tu petición, y puedes reintentar", y el detalle no filtra el mensaje interno.

## Probado de verdad: Java llama a Python

Con los dos servicios arrancados (el de Python en el 8001 y el backend en el 8080), se creó un pedido, se le añadió una línea de 150 unidades a 120,50 € y se pidió su riesgo:

```text
GET /orders/{id}/risk
{"score":70,"level":"HIGH","reasons":["total >= 10000","una línea con cantidad >= 100"]}   [200]
```

Después se **paró el servicio Python** y se repitió la misma petición:

```text
{"detail":"the risk service is not responding","status":503,"title":"Risk service unavailable", ...}   [503]
```

Y con un id de pedido que no existe: **404**, sin llegar a llamar a Python.

## Los tests

Se añadieron **8 tests**, y el total del backend pasó a **107, ninguno saltado** (108 tras añadir el test de contrato en el [capítulo 9](../integracion/contrato)), con cobertura de **99,2 %** de líneas y **100 %** de ramas.

- `AssessOrderRiskTest` (2, con Mockito): delega el pedido cargado en el puerto, y si el pedido no existe falla **sin llamar al servicio** (`verifyNoInteractions`).
- `HttpRiskAssessorTest` (3): usa `MockRestServiceServer`, un servidor HTTP **simulado** dentro del test. Comprueba que la petición sale como POST a `/risk/assess` con el JSON en camelCase (`productId`, `unitPrice`...), que la respuesta se interpreta bien, y que un error 500 o un cuerpo vacío acaban en `RiskServiceUnavailableException`.
- `OrderControllerTest` (3 nuevos): el endpoint devuelve 200 con el resultado, 404 si el pedido no existe y 503 si el servicio no responde.

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/client/HttpRiskAssessorTest.java#L28-L59{34,35,36,37,38,42,43,44,45,46,47,48,49,53,55,56,57,58}

- **L34-L36** — Crea un `RestClient.Builder`, le **engancha** el servidor simulado (`bindTo`) y construye el adaptador con el cliente resultante. Así el adaptador no sabe que no hay red real.
- **L37-L38** — Un pedido de ejemplo con una línea de 2 × 600 €.
- **L43-L49** — La **expectativa**: se espera un POST a esa URL con cuatro valores concretos en el JSON. Si el adaptador mandara `product_id` en lugar de `productId`, este test fallaría.
- **L49** — Y qué contesta el servidor simulado: un JSON con 25 puntos.
- **L53** — Ejecuta el adaptador de verdad.
- **L55-L57** — Comprueba que la respuesta se tradujo bien.
- **L58** — `server.verify()` confirma que la petición esperada **realmente se hizo**.

::: warning Lo que estos tests no garantizan
El adaptador se prueba contra un servidor **simulado por nosotros**: si entendemos mal el contrato del servicio Python, el test pasará igualmente. Lo que sí demuestra que el contrato real coincide es la prueba manual de arriba (200 con datos reales). Un contrato OpenAPI también para este tramo haría que esa comprobación fuera automática; el [capítulo 9](../integracion/contrato) lo hace para Java ↔ Angular, pero **no** para Java ↔ Python, que sigue pendiente.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Por qué `RiskAssessor` está en `application.port` y `HttpRiskAssessor` en `infrastructure.client`?
Porque el puerto expresa **lo que la aplicación necesita** ("evaluar el riesgo de un pedido") y el adaptador, **cómo se consigue** (HTTP a un servicio Python). La dependencia apunta hacia dentro: el adaptador conoce el puerto, nunca al revés.
:::

::: details 2. ¿Qué pasa si el servicio Python tarda 10 segundos en responder?
A los 2 segundos salta el *timeout* de lectura configurado, el `RestClient` lanza una excepción, el adaptador la traduce a `RiskServiceUnavailableException` y el cliente recibe un 503. Sin timeout, el hilo del backend esperaría y el fallo de Python se propagaría a Java.
:::

::: details 3. ¿Por qué los tests del adaptador no arrancan Python?
Porque son tests de **un solo componente**: queremos probar que el adaptador habla bien con *un* servidor, no que el otro servicio funcione. Son rápidos y no dependen de nada externo. La contrapartida (el contrato real) se cubre con la prueba de integración manual, y más adelante con Docker Compose.
:::
