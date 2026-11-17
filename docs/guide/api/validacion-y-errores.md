# Validación y errores

> **Objetivo de esta página:** ver cómo la API rechaza peticiones inválidas con mensajes útiles y cómo convierte cada excepción en el código HTTP correcto, con respuestas **reales** de la aplicación en marcha.

## Dos tipos de problema, dos respuestas

Cuando algo sale mal, hay que distinguir **de quién es el fallo**:

| Situación | Ejemplo | Código HTTP |
|---|---|---|
| La petición está **mal formada** | Un campo vacío, JSON roto, un id que no es un UUID | **400** Bad Request |
| Lo pedido **no existe** | Un pedido con ese id no existe | **404** Not Found |
| La petición es válida pero **el estado actual no la permite** | Confirmar un pedido vacío | **409** Conflict |

Es la misma distinción que hicimos en el dominio entre `IllegalArgumentException` (dato mal formado) y `DomainException` (operación no permitida en este estado). Ahora la capa web la traduce a números.

## Parte 1: validar la entrada

Antes de que una petición llegue al caso de uso, se comprueban sus datos con **Bean Validation** (el estándar de Java para validar), que usa anotaciones. Se activa con `@Valid` en el controller.

### `CreateOrderRequest`

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/dto/CreateOrderRequest.java#L6-L7{6,7}

- **L6** — La cabecera del `record`: un solo componente, que se declara en la línea siguiente.
- **L7** — El componente `String currency` lleva dos anotaciones de validación:
  - **`@NotBlank`**: no puede ser `null`, ni vacío, ni solo espacios.
  - **`@Pattern(regexp = "[A-Z]{3}", message = "...")`**: debe coincidir con la expresión regular `[A-Z]{3}`, es decir, **exactamente tres letras mayúsculas** (el formato de un código ISO). El `message` es el texto que recibirá el cliente si falla.

### `AddLineRequest`

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/dto/AddLineRequest.java#L11-L15{11,12,13,14,15}

- **L11** — La cabecera del `record`, con cuatro componentes.
- **L12** — `@NotBlank String productId`: el producto no puede ser vacío.
- **L13** — `@Positive int quantity`: la cantidad debe ser **mayor que cero**. El `@Schema(requiredMode = REQUIRED)` solo afecta a la documentación OpenAPI: un `int` primitivo no puede ser nulo, pero springdoc no lo marcaba como obligatorio y el cliente generado lo veía opcional.
- **L14** — `@NotNull @PositiveOrZero BigDecimal unitPrice`: el precio no puede faltar (`@NotNull`) y debe ser **cero o más** (`@PositiveOrZero`; un precio de 0 es válido, igual que en `Money`).
- **L15** — `currency`: igual que en `CreateOrderRequest`.

### Qué ve el cliente

Una petición con **tres campos inválidos a la vez**:

```bash
curl -s -X POST localhost:8080/orders/<id>/lines -H 'Content-Type: application/json' \
  -d '{"productId":"","quantity":0,"unitPrice":-1,"currency":"EUR"}'
```

```json
{
    "detail": "request body is invalid",
    "instance": "/orders/d0d2ec72-ab05-48ad-98f7-fdbf8fb8ff3b/lines",
    "status": 400,
    "title": "Validation failed",
    "errors": {
        "quantity": "debe ser mayor que 0",
        "productId": "no debe estar vacío",
        "unitPrice": "debe ser mayor que o igual a 0"
    }
}
```

Dos observaciones sobre esa respuesta real:

::: info Los mensajes salen en español... a veces
`"debe ser mayor que 0"` es el mensaje por defecto de Bean Validation, y se genera en el **idioma del sistema** donde corre la JVM (aquí, español). En cambio el mensaje que escribimos a mano en el `@Pattern` está en inglés. En un proyecto real se unifica con un fichero de mensajes, o se fija el idioma.
:::

::: tip Todos los errores a la vez
La respuesta lista **todos** los campos inválidos, no solo el primero. Es mucho mejor para el cliente que obligarle a corregir de uno en uno.
:::

### Dos niveles de validación, a propósito

La validación del DTO **no sustituye** a la del dominio: se complementan.

| Nivel | Dónde | Para qué |
|---|---|---|
| DTO (`@Valid`) | Capa web | Mensajes claros **por campo** para el cliente |
| Dominio (constructores) | `Money`, `OrderLine`… | Garantizar que **nunca existe** un objeto inválido, venga de donde venga |

Un caso real que lo demuestra: el código de moneda `XXY` **pasa** el patrón `[A-Z]{3}` (son tres mayúsculas), pero no es un código ISO real. Lo rechaza el dominio al construir el `Money`:

```json
{
    "detail": "The input currency code: \"XXY\" is not a valid ISO 4217 code",
    "instance": "/orders/d0d2ec72-ab05-48ad-98f7-fdbf8fb8ff3b/lines",
    "status": 400,
    "title": "Bad request"
}
```

## Parte 2: traducir excepciones a HTTP

Los casos de uso y el dominio lanzan excepciones, y el controller no las captura. De traducirlas se encarga **una sola clase**.

::: tip Si vienes de TypeScript
Es el *exception filter* de NestJS, el *error middleware* de Express, o un `HttpInterceptor` de Angular, pero en el servidor: un único sitio donde se decide cómo se convierte cada error en una respuesta.
:::

### La clase

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L17-L18{17,18}

- **L17** — `@RestControllerAdvice`: esta clase intercepta las excepciones de **todos** los controllers y devuelve su resultado como cuerpo JSON.
- **L18** — `class ApiExceptionHandler`: sin `public`, visible solo en su paquete. Spring la encuentra igualmente al escanear.

Cada método marcado con `@ExceptionHandler(...)` dice "cuando salga esta excepción de cualquier controller, ejecútame". El formato de respuesta es **`ProblemDetail`**, un estándar (RFC 9457) para describir errores en JSON, con campos fijos: `status`, `title`, `detail` e `instance` (la URL de la petición).

### El pedido no existe → 404

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L20-L23{20,21,22}

- **L20** — Atiende `OrderNotFoundException`.
- **L21** — El método recibe la excepción capturada y devuelve un `ProblemDetail`.
- **L22** — Lo construye con estado `NOT_FOUND` (404), un título y el mensaje de la excepción (`"order not found: <id>"`).

```json
{
    "detail": "order not found: 00000000-0000-0000-0000-000000000000",
    "instance": "/orders/00000000-0000-0000-0000-000000000000",
    "status": 404,
    "title": "Order not found"
}
```

### Se viola una regla de negocio → 409

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L31-L34{31,32,33}

- **L31** — Atiende `DomainException`.
- **L32** — Mismo esquema: recibe la excepción.
- **L33** — Estado `CONFLICT` (409), título "Business rule violated" y el mensaje del dominio. La petición era válida, pero choca con el **estado actual** del pedido.

```json
{
    "detail": "cannot confirm an empty order",
    "instance": "/orders/c004850c-5e22-4ee3-a36a-4d731a51d7b7/confirm",
    "status": 409,
    "title": "Business rule violated"
}
```

### El cuerpo no pasa la validación → 400 con detalle

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L36-L43{36,37,38,39,40,41,42}

- **L36-L37** — Atiende `MethodArgumentNotValidException`, la que lanza Spring cuando falla un `@Valid`.
- **L38** — Crea un mapa campo → mensaje. Es un `LinkedHashMap`, que conserva el orden de inserción.
- **L39** — Recorre los errores de campo y los mete en el mapa con `putIfAbsent`: si un mismo campo falla en varias reglas, **se queda con el primer mensaje**.
- **L40** — Crea el `ProblemDetail` con estado 400 y título "Validation failed".
- **L41** — `problem.setProperty("errors", errors)` añade una propiedad **propia** al JSON: el mapa con los errores por campo (lo que viste arriba).
- **L42** — Lo devuelve.

### JSON roto o datos que el dominio rechaza → 400

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L46-L49{46,47,48}

- **L46** — Una sola anotación atiende **dos tipos** de excepción (las llaves forman una lista): `HttpMessageNotReadableException` (el JSON es ilegible) e `IllegalArgumentException` (el dominio rechazó un dato, como un importe negativo o la moneda `XXY`).
- **L47** — Recibe un `Exception` genérico, porque el método sirve a los dos tipos.
- **L48** — 400 con título "Bad request" y el mensaje de la excepción.

### Un id que no es un UUID → 400

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L51-L54{51,52,53}

- **L51-L52** — Atiende `MethodArgumentTypeMismatchException`: la que sale cuando un `@PathVariable UUID` recibe algo que no es un UUID.
- **L53** — 400 con el mensaje `invalid value for 'id'`: `ex.getName()` es el nombre del parámetro que falló.

### El método auxiliar

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/ApiExceptionHandler.java#L56-L60{56,57,58,59}

- **L56** — `private static ProblemDetail problem(...)`: un método de apoyo que evita repetir las mismas tres líneas en cada handler.
- **L57** — `ProblemDetail.forStatusAndDetail(status, detail)` crea el objeto con su código y su descripción.
- **L58** — `problem.setTitle(title)` le pone el título.
- **L59** — Lo devuelve.

## Resumen: de la excepción al código

| Excepción | Código | Título |
|---|:---:|---|
| `OrderNotFoundException` | 404 | Order not found |
| `DomainException` | 409 | Business rule violated |
| `MethodArgumentNotValidException` | 400 | Validation failed |
| `HttpMessageNotReadableException`, `IllegalArgumentException` | 400 | Bad request |
| `MethodArgumentTypeMismatchException` | 400 | Bad request |

Los errores se devuelven con el tipo de contenido `application/problem+json` (lo comprobamos en el 400 de validación y en el 404).

## ¿Por qué así?

- **Un único sitio para los errores.** Sin esto, cada método del controller tendría su `try/catch`, o el cliente vería un genérico `500`.
- **Los códigos reflejan quién se equivocó**: 400 y 404 son errores del cliente, y 409 es "tu petición es correcta pero el estado no lo permite".
- **Formato estándar (`ProblemDetail`)**: cualquier cliente sabe interpretar el error sin documentación especial.

::: warning Tres defectos reales, dichos con franqueza
1. **`IllegalArgumentException` es un cajón de sastre.** Cualquier `IllegalArgumentException` que salga de cualquier parte, incluso por un *bug* nuestro, se convierte en un 400 "Bad request". Para esta aplicación encaja, pero puede esconder errores del servidor como si fueran del cliente.
2. **Se filtran mensajes internos.** Con un JSON roto, la respuesta real incluye el texto del analizador: `"JSON parse error: Unexpected character ('n' (code 110)): was expecting double-quote to start property name"`. Enseña detalles de implementación al cliente; en un sistema real se sustituiría por un mensaje genérico.
3. **Idiomas mezclados** en los mensajes de validación, como viste antes.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Por qué confirmar un pedido vacío devuelve 409 y no 400?
Porque la petición está bien formada: el id existe y el cuerpo es válido. Lo que falla es una regla de negocio dependiente del **estado actual** del pedido (está vacío). 400 se reserva para peticiones mal formadas.
:::

::: details 2. La moneda `XXY` supera la validación del DTO pero la API devuelve 400. ¿Quién la rechaza?
El dominio: `Currency.getInstance("XXY")` lanza `IllegalArgumentException` al construir el `Money`, y el manejador lo traduce a 400. El DTO solo comprueba el formato (tres mayúsculas), no que el código exista.
:::

::: details 3. ¿Qué hace `putIfAbsent` en el manejador de validación?
Añade el mensaje al mapa solo si ese campo aún no tiene uno. Si un campo incumple varias reglas, el cliente ve el primer mensaje.
:::

::: details 4. ¿Por qué el controller no tiene ningún `try/catch`?
Porque `ApiExceptionHandler` intercepta las excepciones de todos los controllers en un único sitio. Así el controller queda limpio y los errores se tratan igual en toda la API.
:::
