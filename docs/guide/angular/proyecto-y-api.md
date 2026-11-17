# El proyecto Angular y la capa de API

> **Objetivo de esta página:** ver cómo se arranca el frontend, cómo habla con el backend Java sin problemas de CORS, y cómo se traducen a TypeScript los contratos de la API.

Aquí estás en casa: es Angular. Lo interesante no es Angular en sí, sino **cómo encaja con lo que ya construimos**: los DTOs de Java se convierten en interfaces, los `ProblemDetail` en mensajes de usuario y la arquitectura por capas se repite en pequeño.

::: tip Dos reglas que repetimos del backend
1. **Un solo sitio conoce el mundo exterior.** En Java era el adaptador; aquí es `OrdersApi`. Los componentes nunca usan `HttpClient` directamente.
2. **Los componentes solo orquestan.** No hay reglas de negocio en el frontend: si un pedido no se puede confirmar, lo dice el backend (409) y el front muestra el mensaje.
:::

## Crear el proyecto

```bash
cd frontend
npx @angular/cli new frontend --routing --style=css --ssr=false --skip-git --defaults
```

Salió **Angular 22**, con componentes *standalone* (sin `NgModule`), señales (*signals*) y **Vitest** como ejecutor de tests, en lugar de Karma y Jasmine.

::: warning Incidente: Node demasiado viejo
El primer intento falló con `The Angular CLI requires a minimum Node.js version of v22.22.3`: la máquina tenía la **22.13.1**. Como Node lo gestiona `nvm`, la solución fue `nvm install 22` (que instaló la 22.23.4) y dejarla como versión por defecto, sin tocar nada del sistema. Ojo: `nvm` es una función de la terminal, así que en scripts hay que ejecutar `source ~/.nvm/nvm.sh && nvm use 22` antes de `npx` o `npm`.
:::

## El proxy: por qué no hace falta CORS

El front corre en `http://localhost:4200` y el backend en `http://localhost:8080`. Para el navegador son **orígenes distintos**, y bloquearía las llamadas (CORS) salvo que el backend las autorice. Hay dos soluciones: configurar CORS en Spring, o hacer que el navegador solo hable con su propio origen y que el servidor de desarrollo **reenvíe** las peticiones.

Elegimos la segunda, porque no obliga a tocar el backend:

<<< @/../frontend/proxy.conf.js#L3-L9{4,5,6,7}

- **L4** — Toda petición cuya ruta empiece por `/orders` se reenvía...
- **L5** — ...a `http://localhost:8080`, donde está Spring.
- **L6** — `"secure": false` solo indica que no se valida un certificado HTTPS (aquí no hay).
- **L7** — `bypass`: una función que decide, petición a petición, si **no** reenviar. Si el navegador pide una **página** (su cabecera `Accept` incluye `text/html`), se sirve `/index.html` de Angular; las llamadas de `HttpClient` piden JSON y sí se reenvían.

Y en `angular.json`, el servidor de desarrollo se configura para usar ese fichero con `"proxyConfig": "proxy.conf.js"`. Se comprobó así: `curl -H 'Accept: application/json' localhost:4200/orders` devuelve la respuesta del backend Java a través del puerto 4200.

::: danger Un fallo real que tuvo la primera versión
La primera versión del proxy era un JSON sin `bypass`, y **todo** lo que empezara por `/orders` iba a Java. Funcionaba al navegar desde la lista, pero si escribías `localhost:4200/orders` o **recargabas** la página de un detalle (`/orders/<id>`), el navegador pedía esa URL como página y el proxy la enviaba al backend: salía la *Whitelabel Error Page* de Spring o el JSON de la API, no la aplicación. Lo detectó quien probaba la app escribiendo la URL, no los tests. La causa: la ruta de la API (`/orders`) y la ruta de la pantalla coinciden. Con `bypass` se distingue por el tipo de petición. La alternativa más limpia a largo plazo es que la API cuelgue de un prefijo propio (`/api/orders`).
:::

::: info Solo para desarrollo
El proxy existe únicamente en `ng serve`. En producción habría que servir el front y la API desde el mismo dominio (con un *reverse proxy*) o configurar CORS. Eso entra en la épica de Docker Compose.
:::

## Arranque de la aplicación

<<< @/../frontend/src/main.ts#L1-L6{5,6}

- **L5** — `bootstrapApplication(App, appConfig)`: arranca la aplicación con el componente raíz `App` y la configuración global. Sin `NgModule`.
- **L6** — Si el arranque falla, se registra el error en consola.

<<< @/../frontend/src/app/app.config.ts#L1-L8{6,7}

- **L6** — `appConfig` es el objeto con los **proveedores globales** (el equivalente al `providers` de `AppModule`).
- **L7** — Tres: `provideBrowserGlobalErrorListeners()` captura errores globales; `provideRouter(routes)` activa el router; `provideHttpClient()` registra `HttpClient`. **Sin este último, inyectar `HttpClient` falla** al arrancar.

<<< @/../frontend/src/app/app.routes.ts#L1-L9{5,6,7,8}

- **L5** — La lista de rutas, tipada como `Routes`.
- **L6** — La ruta vacía (`/`) muestra la lista de pedidos.
- **L7** — `orders/:id`: `:id` es un parámetro que el detalle lee de la URL.
- **L8** — Cualquier otra ruta redirige a la raíz.

<<< @/../frontend/src/app/app.ts#L1-L12{4,5,6,7,8,9,10,12}

- **L4-L5** — `@Component` con su selector e `imports` de lo que usa la plantilla (`RouterOutlet` para pintar la ruta activa y `RouterLink` para el enlace).
- **L6-L10** — La plantilla va **en línea** (`template`), no en un fichero aparte, porque es de dos líneas: una cabecera con enlace a la raíz y un `<router-outlet />` donde se pintan las páginas.
- **L12** — La clase está vacía: no hay estado ni lógica.

## Los tipos: generados desde el contrato

<<< @/../frontend/src/app/orders/order.model.ts#L1-L12{1,4,6,7,8,9,10,11,12}

Estos tipos **no se escriben a mano**: se derivan de `src/app/api/schema.d.ts`, un fichero que genera la herramienta `openapi-typescript` a partir de `contract/openapi.json` (el contrato que publica el backend; ver el [capítulo 9](../integracion/contrato)).

- **L1** — Importa `components`, el tipo generado que contiene todos los esquemas del contrato.
- **L4** — Atajo local para `components['schemas']`.
- **L6-L8** — `Money`, `OrderLine` y `Order` son alias de `MoneyResponse`, `LineResponse` y `OrderResponse` de Java. Mantenemos los nombres del dominio para que el resto de la aplicación no cambie.
- **L9** — `OrderStatus` se deriva de `Order['status']`: es la unión `'CREATED' | 'CONFIRMED' | 'SHIPPED' | 'CANCELLED'`, que sale de la anotación `allowableValues` del DTO Java. El compilador no deja escribir un estado que no exista.
- **L10-L11** — `Risk` y `RiskLevel` salen de `RiskResponse`.
- **L12** — `AddLineRequest` es el cuerpo que enviamos.

El fichero generado se regenera con `npm run gen:api` y **se versiona**, para que el frontend compile sin necesitar el backend.

::: tip Lo que ganamos
Si el backend cambia un campo (por ejemplo, renombra `lines` a `items`), el test de contrato de Java falla hasta que se actualiza `contract/openapi.json`; al regenerar los tipos, **cada uso de `order.lines` deja de compilar**. El error aparece en la compilación, no en producción.
:::

- **`amount` y `unitPrice` son `number`.** En Java son `BigDecimal` y en el JSON viajan como números; JavaScript los guarda como `float`. Para **mostrar** importes sirve, pero el front **nunca calcula** con ellos: los totales los calcula el backend, con aritmética exacta.

## `OrdersApi`: el único que habla HTTP

<<< @/../frontend/src/app/orders/orders.api.ts#L7-L38{7,8,9,11,12,15,16,19,20,23,24,27,28,31,32,35,36}

- **L7** — `@Injectable({ providedIn: 'root' })`: una única instancia para toda la aplicación. No hay que registrarla en ningún sitio.
- **L9** — `inject(HttpClient)`: la forma moderna de pedir una dependencia, equivalente a ponerla en el constructor.
- **L11-L12** — `list()`: `GET /orders`. Devuelve un `Observable<Order[]>`: la petición **no se envía hasta que alguien se suscribe**.
- **L15-L16** — `get(id)`: `GET /orders/{id}`.
- **L19-L20** — `create(currency)`: `POST /orders` con `{ currency }`, el cuerpo que espera `CreateOrderRequest`.
- **L23-L24** — `addLine`: `POST /orders/{id}/lines`, con el cuerpo `AddLineRequest`.
- **L27-L28** y **L31-L32** — `confirm` y `cancel`: `POST` sin cuerpo (`null`), porque el backend no lo necesita.
- **L35-L36** — `risk`: `GET /orders/{id}/risk`, el endpoint que a su vez llama al servicio Python.

Los métodos solo **construyen** la petición y devuelven el tipo esperado; no tratan errores ni guardan estado.

<<< @/../frontend/src/app/orders/orders.api.ts#L40-L57{41,42,43,44,46,47,48,52,53,56}

- **L41** — `problemMessage` recibe `unknown` (cualquier cosa que llegue a un `catch` o a un `error`) y devuelve un texto.
- **L42** — Solo trata `HttpErrorResponse`, el error que lanza `HttpClient`.
- **L43-L44** — Estado `0` significa que **la petición ni llegó** (servidor caído, red cortada): mensaje propio.
- **L46** — El cuerpo del error es el `ProblemDetail` del backend (`detail` y, en validación, `errors`).
- **L47-L50** — Si es un error de **validación** (400), el backend manda `errors` por campo (`{currency: "must be..."}`): se muestran como `campo: mensaje`, separados por `;`.
- **L52-L53** — Si hay un `detail` (409, 404, 503...), se muestra tal cual: `order not editable`, `the risk service is not responding`...
- **L56** — Si no es nada de lo anterior, un mensaje genérico.

Es la contrapartida exacta del `ApiExceptionHandler`: el backend **decide** el texto y el front lo **muestra**.

::: warning Un límite de esta función
Los `detail` del backend están en **inglés** y los textos propios del front en español. Un usuario real vería un idioma mezclado. Es una mejora pendiente: el backend podría devolver códigos de error estables y el front traducirlos.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Por qué el front no usa `HttpClient` en los componentes?
Por la misma razón que el caso de uso no usaba JPA: si todas las URLs viven en `OrdersApi`, cambiar la API toca un fichero, y los tests de los componentes sustituyen **una sola clase** por una falsa.
:::

::: details 2. ¿Qué pasa en el navegador sin el proxy?
Las peticiones a `localhost:8080` desde `localhost:4200` las bloquea CORS: el navegador no deja leer la respuesta si el backend no autoriza ese origen. Con el proxy, el navegador solo ve `localhost:4200`.
:::

::: details 3. ¿Por qué `unitPrice` es `number` si en Java es `BigDecimal`?
JSON no distingue tipos numéricos, y JavaScript solo tiene `number` (coma flotante). Está bien para mostrar un importe, pero el front no debe sumar ni multiplicar dinero: ese cálculo lo hace el backend.
:::

Siguiente: [los componentes](./componentes).
