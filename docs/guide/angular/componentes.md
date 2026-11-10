# Los componentes: lista y detalle

> **Objetivo de esta página:** leer los dos componentes de la aplicación y ver cómo reflejan los estados del pedido, los formularios reactivos y los errores del backend.

Hay dos pantallas: la **lista** (con el formulario para crear un pedido) y el **detalle** (líneas, añadir línea, confirmar, cancelar y riesgo). Ambos siguen el mismo esquema: señales para el estado, `OrdersApi` para hablar con el backend y una plantilla con `@if` y `@for`.

## `OrderList`

<<< @/../frontend/src/app/orders/order-list.ts#L8-L46{8,9,10,11}

- **L8-L10** — Componente *standalone*: el `imports` lista lo que usa la plantilla (`ReactiveFormsModule` para `[formGroup]`, `RouterLink` para los enlaces y `DecimalPipe` para formatear números).
- **L11** — La plantilla en línea (hasta la L45).

<<< @/../frontend/src/app/orders/order-list.ts#L12-L45{14,17,19,22,23,26,27,29,34,36,37,38,39}

- **L14** — `[formGroup]="form"` enlaza el formulario reactivo de la clase; `(ngSubmit)="create()"` llama a `create()` al enviarlo.
- **L17** — `formControlName="currency"` conecta el `input` con el control `currency`. `maxlength="3"` limita lo que se puede escribir.
- **L19** — El botón se **desactiva** mientras el formulario es inválido (`form.invalid`).
- **L22-L23** — `@if (error(); as message)`: si la señal `error` tiene texto, se pinta el aviso. `role="alert"` lo hace accesible para lectores de pantalla (y fácil de localizar en tests).
- **L26-L27** — Sin pedidos, un texto; si no, la tabla.
- **L34** — `@for ... track order.id`: una fila por pedido. `track` le dice a Angular cómo identificar cada fila para no reconstruir todo el DOM al cambiar la lista.
- **L36** — Enlace al detalle (`/orders/<id>`); se muestran solo los 8 primeros caracteres del UUID.
- **L37** — El estado como etiqueta, con una clase CSS con el mismo nombre del estado (`CONFIRMED`...).
- **L38-L39** — Número de líneas y total formateado con dos decimales (`number: '1.2-2'`) más la moneda.

<<< @/../frontend/src/app/orders/order-list.ts#L47-L74{47,48,49,51,52,54,55,58,59,60,61,65,66,69,70,71}

- **L47** — La clase implementa `OnInit` para cargar los datos al iniciarse.
- **L48-L49** — Dos dependencias con `inject`: la API y el `Router`.
- **L51-L52** — Dos **señales**: la lista de pedidos y el mensaje de error (`null` si no hay). Las plantillas leen una señal llamándola: `orders()`, `error()`.
- **L54-L56** — El formulario reactivo: `nonNullable` hace que los valores sean `string` (no `string | null`). El control `currency` empieza en `'EUR'` y exige dos cosas: `required` y `pattern(/^[A-Z]{3}$/)` (tres mayúsculas, **la misma regla** que el DTO Java).
- **L58-L63** — `ngOnInit` llama a `list()` y se suscribe: si llega la lista, la guarda en la señal; si falla, guarda el mensaje de `problemMessage`.
- **L65-L67** — Defensa extra: si el formulario es inválido, no hace nada (el botón desactivado ya lo evita, pero una tecla Intro no pasaría por el botón).
- **L69-L72** — Crea el pedido con la moneda del formulario y, al recibir el pedido creado, **navega a su detalle**. Un error se muestra igual que arriba.

## `OrderDetail`

<<< @/../frontend/src/app/orders/order-detail.ts#L9-L41{9,10,11,12,13,15,16,19,20,22,27,34,38,39}

- **L11** — Los mismos tres `imports` que en la lista.
- **L13** — Enlace para volver a la lista.
- **L15-L17** — El mismo bloque de error.
- **L19** — `@if (order(); as o)`: hasta que no llegue el pedido no se pinta nada. `as o` da un nombre al valor ya "desenvuelto" (sin `null`).
- **L20** — Título con el id corto y el estado.
- **L27-L33** — Una fila por línea del pedido (`track line.productId`: el dominio **no permite repetir** producto, así que sirve como identificador).
- **L34-L36** — `@empty`: lo que se muestra si no hay líneas.
- **L38-L40** — El pie de la tabla con el total que **ha calculado el backend**.

<<< @/../frontend/src/app/orders/order-detail.ts#L43-L70{43,45,46,47,48,49,54,55,57,58,60,63,64,65,66,70}

- **L43** — El formulario de añadir línea solo existe si `canEdit()` es verdadero, es decir, si el pedido está en `CREATED`. Es la regla del dominio ("solo se edita en `CREATED`") reflejada en la interfaz: **como ayuda, no como garantía**. Si alguien llamara a la API directamente, el backend rechazaría la operación igualmente.
- **L45-L49** — Formulario con tres campos y un botón desactivado mientras sea inválido.
- **L54-L56** — Confirmar: solo visible en `CREATED` y **desactivado si no hay líneas** (el dominio no deja confirmar un pedido vacío).
- **L57-L59** — Cancelar: visible en `CREATED` y `CONFIRMED` (según la máquina de estados, un pedido enviado o cancelado no se cancela).
- **L60** — "Evaluar riesgo" siempre disponible.
- **L63-L66** — Si hay un resultado de riesgo, se pinta con la clase del nivel (`LOW`, `MEDIUM`, `HIGH`) para el color, la puntuación y los motivos.
- **L70** — Cierra la plantilla en línea.

<<< @/../frontend/src/app/orders/order-detail.ts#L72-L91{72,73,74,76,77,78,80,81,83,84,85,86,89,90}

- **L74** — El id se lee **una vez** de la URL: `snapshot.paramMap.get('id')`. El `!` afirma que existe, porque la ruta `orders/:id` solo se activa con un id.
- **L76-L78** — Tres señales: el pedido, el riesgo y el error.
- **L80** — `computed`: una señal **derivada**. `canEdit` se recalcula sola cuando cambia el pedido; no hay que mantenerla a mano.
- **L81** — `canCancel`, igual: el estado está entre `CREATED` y `CONFIRMED`.
- **L83-L87** — El formulario de línea: `productId` obligatorio, `quantity` con mínimo 1 y `unitPrice` con mínimo 0, las mismas reglas que los `@NotBlank`, `@Positive` y `@PositiveOrZero` del DTO Java.
- **L89-L91** — Al iniciarse, carga el pedido.

<<< @/../frontend/src/app/orders/order-detail.ts#L93-L130{93,94,95,96,98,99,102,103,106,107,110,111,112,113,114,116,121,122,123,124,125,126,128}

- **L93-L100** — `addLine`: comprueba que haya pedido y que el formulario sea válido, envía los tres campos **más la moneda del pedido** (el usuario no la escribe; el backend exige que coincida con la del pedido) y limpia el formulario con `reset()`.
- **L102-L108** — `confirm` y `cancel`: llaman a la API y aplican la respuesta.
- **L110-L118** — `loadRisk`: pide el riesgo y lo guarda; si el servicio Python falla, el backend devuelve 503 y aquí aparece su mensaje.
- **L121-L129** — `apply`: un método privado que **todas las acciones** reutilizan. El backend responde siempre con el **pedido actualizado**, así que se guarda en la señal, se borra el error anterior y se descarta el riesgo antiguo (porque tras un cambio ya no es válido).

::: info Por qué `apply` guarda lo que devuelve el servidor
Una alternativa sería modificar el pedido local (añadir la línea, cambiar el estado...) para que la pantalla se actualice al instante. Pero entonces el front **duplicaría reglas** del dominio. Con `apply`, la fuente de la verdad es siempre la respuesta del backend: más lento, pero imposible que el front y el servidor discrepen.
:::

## Probado en el navegador

Con los tres servicios arrancados (Angular en el 4200, Java en el 8080 y Python en el 8001) se hizo el recorrido completo desde la interfaz: crear un pedido (se navegó solo al detalle), añadir `sku-demo` con 150 unidades a 120,50 € (aparecieron la línea y el total de 18.075,00 EUR), pulsar **Evaluar riesgo** (`HIGH`, 70 puntos, "total >= 10000, una línea con cantidad >= 100") y **Confirmar**; al volver a la lista el pedido salía `CONFIRMED` con 1 línea.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué el botón Confirmar se desactiva con un pedido vacío si el backend ya lo rechaza?
Porque es **mejor experiencia**: se evita una petición que sabemos que fallará. Pero la regla real vive en el dominio Java; el front solo la anticipa. Si se quitara el `disabled`, el backend devolvería 409 y la pantalla mostraría el mensaje.
:::

::: details 2. ¿Para qué sirve `apply` y por qué limpia el riesgo?
Es el punto único donde se guarda el pedido que devuelve el backend. Limpia el riesgo porque una evaluación de un pedido anterior ya no vale cuando el pedido ha cambiado.
:::

::: details 3. ¿Qué diferencia hay entre `canEdit()` y un `if (order.status === 'CREATED')` en la plantilla?
Que `canEdit` es una señal `computed`: se calcula una vez y solo se recalcula cuando cambia el pedido, y se reutiliza en dos sitios (el formulario y el botón Confirmar) sin repetir la condición.
:::

Siguiente: [los tests del frontend](./tests).
