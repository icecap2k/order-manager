# Los tests del frontend (Vitest)

> **Objetivo de esta página:** entender qué prueba cada test del front, qué es un doble de `OrdersApi`, y comprobar con mutaciones que los tests realmente protegen algo.

Angular 22 trae **Vitest** (con `jsdom` como navegador simulado) en lugar de Karma y Jasmine. La API es casi la misma (`describe`, `it`, `expect`), pero los dobles se crean con `vi.fn()` en lugar de `jasmine.createSpy`.

Hay **23 tests** en tres ficheros, que se ejecutan con:

```bash
cd frontend
source ~/.nvm/nvm.sh && nvm use 22
npx ng test --no-watch --coverage
```

La cobertura se midió con `@vitest/coverage-v8` (hay que instalarlo aparte): **95,7 % de líneas**, 90 % de ramas y 88,9 % de funciones.

## Dos niveles de test

| Fichero | Tests | Qué prueba | Qué sustituye |
|---|---|---|---|
| `orders.api.spec.ts` | 8 | `OrdersApi` y `problemMessage` | El servidor HTTP (`HttpTestingController`) |
| `order-list.spec.ts` | 5 | La lista | `OrdersApi` completa, por un doble |
| `order-detail.spec.ts` | 10 | El detalle | `OrdersApi` y `ActivatedRoute` |

Es la misma separación del backend: los tests del servicio comprueban **qué petición sale** (como `HttpRiskAssessorTest`), y los de los componentes comprueban **qué se pinta y a quién se llama** (como los tests con Mockito).

## Datos de prueba reutilizables

<<< @/../frontend/src/app/orders/testing.ts#L3-L19{3,4,14,15}

- **L3-L12** — `anOrder(overrides)`: fabrica un pedido válido con valores por defecto. Cada test **solo indica lo que le importa** (`anOrder({ status: 'CONFIRMED' })`) y el resto no estorba. El `...overrides` final pisa los valores por defecto.
- **L14-L19** — `lineOf(producto, cantidad, precio)`: una línea con su subtotal ya calculado.

## El servicio

<<< @/../frontend/src/app/orders/orders.api.spec.ts#L6-L16{7,8,10,11,12,13,16}

- **L10-L14** — `beforeEach` configura el módulo con `provideHttpClient()` más `provideHttpClientTesting()`: el cliente HTTP real, pero su "red" es un servidor simulado.
- **L16** — `http.verify()` al final de cada test falla si **quedó alguna petición sin esperar**: sirve para detectar llamadas que no esperabas.

<<< @/../frontend/src/app/orders/orders.api.spec.ts#L23-L36{23,24,25,26,27,30,31,32,33,34,35}

- **L23-L28** — `create('EUR')` debe hacer un `POST /orders` con cuerpo `{ currency: 'EUR' }`. `expectOne` falla si no hay **exactamente una** petición a esa URL.
- **L30-L36** — Comprueba que `addLine` envía el cuerpo que espera `AddLineRequest`, campo por campo.

## La lista

<<< @/../frontend/src/app/orders/order-list.spec.ts#L9-L24{10,13,14,15,16,20,21,22,23}

- **L10** — `const api = { list: vi.fn(), create: vi.fn() }`: un **doble** de `OrdersApi` con solo los métodos que usa la lista, como un `@Mock` de Mockito.
- **L13** — `vi.resetAllMocks()` antes de cada test, para que ningún test herede lo configurado por otro.
- **L14-L17** — Se configura el módulo de pruebas: el componente real, un router vacío y **el doble en lugar de `OrdersApi`** (`{ provide: OrdersApi, useValue: api }`). Es la misma sustitución de dependencias que hacía Mockito en Java.
- **L20-L24** — `render()` crea el componente, espera a que termine todo lo asíncrono (`whenStable`) y devuelve el DOM para inspeccionarlo.

El resto de los tests de la lista:
- **Sin pedidos** muestra "No hay pedidos todavía.".
- **Con un pedido** pinta una fila con su estado, número de líneas y `20.00 EUR`.
- **Si falla la carga** aparece el mensaje de error.
- **Con moneda inválida** (`euro`) el botón queda desactivado.
- **Al crear** llama a `create('EUR')` y navega a `['/orders', id]` (el `Router` se vigila con un `spyOn`, sin navegar de verdad).

## El detalle

Los diez tests del detalle cubren el comportamiento visible:

| Test | Qué protege |
|---|---|
| carga el pedido por el id de la ruta | `ActivatedRoute` → `get('abc')` |
| lista líneas y total | la tabla y el pie |
| no se puede confirmar un pedido vacío | botón Confirmar desactivado |
| confirmado: sin formulario ni Confirmar, pero sí Cancelar | `canEdit` y `canCancel` |
| cancelado: sin Cancelar | `canCancel` |
| el botón Añadir está desactivado si el formulario es inválido | validadores |
| envía la línea **con la moneda del pedido** y muestra el pedido actualizado | `addLine` y `apply` |
| error 409 al confirmar: muestra el `detail` del backend | `problemMessage` en pantalla |
| muestra el nivel de riesgo (`HIGH`, 70 puntos) | `loadRisk` |
| 503 del servicio de riesgo: muestra el mensaje | el error propagado desde Python |

<<< @/../frontend/src/app/orders/order-detail.spec.ts#L26-L34{26,27,28,29,30,31,32,33}

- **L27** — Cada test decide qué pedido "devuelve" la API.
- **L28-L29** — Crea el componente y espera a que se pinte.
- **L31-L32** — Un ayudante `button('Confirmar')` que busca un botón **por su texto**; devuelve `undefined` si no está. Así los tests de visibilidad comprueban con `toBeUndefined()` que el botón **no existe**.

## ¿Protegen de verdad? Dos mutaciones

Como en el backend, se rompió código a propósito para ver si algún test se enteraba. Después se restauró el original y los 23 tests volvieron a pasar.

| Mutación | Resultado |
|---|---|
| Quitar `[disabled]="o.lines.length === 0"` del botón Confirmar | **1 test falla:** "cannot confirm an empty order" |
| Enviar `currency: 'USD'` en lugar de la moneda del pedido | **1 test falla:** "sends the line with the order currency..." |

En cada caso falló **exactamente el test pensado para eso**, ni más ni menos.

::: warning Lo que no se ha probado
- No hay test de integración real front ↔ back: los tests del front usan dobles. Lo que valida que funcionan juntos es el recorrido manual en el navegador.
- El caso del error **503** se cubre en un test, pero no se reprodujo a mano en el navegador (apagando Python).
- Quedan líneas sin ejecutar por ningún test (las reportó la cobertura): el `return` de guarda de `create` (`order-list.ts` L67) y su callback de error (L71); el `return` de guarda de `addLine` (`order-detail.ts` L96); la acción **Cancelar** (L107, ningún test pulsa ese botón); y `get()` en `orders.api.ts` (L16): ningún test del servicio lo llama (los de componentes usan un doble).
:::

## Para comprobar lo que has entendido

::: details 1. ¿Por qué se sustituye `OrdersApi` por un doble en los tests de componentes?
Porque queremos probar **el componente**, no la red ni el backend. Con un doble controlamos exactamente qué responde la API (un pedido, un error 409, un 503) y comprobamos qué se pinta, sin arrancar nada.
:::

::: details 2. ¿Para qué sirve `http.verify()`?
Para detectar peticiones **inesperadas**: si el código hace una llamada que el test no declaró con `expectOne`, el test falla en lugar de ignorarla.
:::

::: details 3. Los tests pasan. ¿Cómo sé que no son tests que pasarían con cualquier código?
Rompiendo el código a propósito (una mutación) y viendo si algún test falla. Si ninguno falla, ese comportamiento no está protegido.
:::
