# DTOs y `OrderMapper`

> **Objetivo de esta página:** entender por qué la API no devuelve directamente el objeto `Order`, y leer los *records* de respuesta y la clase que traduce entre el dominio y el JSON.

## El problema: ¿por qué no devolver `Order` tal cual?

Sería lo más corto: que el controller devolviera un `Order` y Spring lo convirtiera a JSON. No lo hacemos por tres razones:

- **El contrato de la API quedaría atado al dominio.** Si renombras un método de `Order`, rompes a los clientes sin darte cuenta.
- **`Order` no tiene forma de JSON.** Contiene un `Currency`, un enum, métodos que no son datos… El JSON que queremos usa tipos simples (cadenas, números).
- **El dominio no debería saber que existe HTTP.**

La solución es un objeto intermedio, un **DTO** (*Data Transfer Object*): una clase que solo transporta datos y tiene exactamente la forma del JSON.

::: tip Si vienes de TypeScript
Es la misma razón por la que en Angular tienes una `interface OrderDto` separada del modelo que usan tus componentes: el JSON que viaja por la red y el modelo interno de tu aplicación son cosas distintas, y mezclarlas hace que cualquier cambio en una rompa la otra.
:::

Los DTO de **entrada** (lo que el cliente envía) son `CreateOrderRequest` y `AddLineRequest`, y se explican en la [página de validación](./validacion-y-errores), porque su particularidad son las reglas de validación. Aquí vemos los de **salida**.

## Los DTOs de salida

Son tres `record`, uno dentro de otro, igual que el JSON que producen.

### `MoneyResponse`

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/dto/MoneyResponse.java#L5-L5{5}

- **L5** — Un importe y su moneda. Se ve el `record` de una sola línea: `amount` es un `BigDecimal` (se serializa como número con sus decimales) y `currency` es un **`String`** con el código ISO (`"EUR"`), no un objeto `Currency`: el cliente de la API no tiene por qué conocer los tipos de Java.

### `LineResponse`

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/dto/LineResponse.java#L3-L3{3}

- **L3** — Una línea del pedido: el producto, la cantidad, el precio unitario y el **subtotal ya calculado** (ambos como `MoneyResponse`). Incluir el subtotal ahorra al cliente hacer la multiplicación.

### `OrderResponse`

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/dto/OrderResponse.java#L7-L12{7,8,9,10,11,12}

- **L7-L12** — El pedido completo. La cabecera del `record` ocupa varias líneas por legibilidad, pero es una sola declaración. Cinco componentes: el `id` (un `UUID`, que viaja como cadena), la moneda y el **estado como `String`** (no como el enum `OrderStatus`: la API no depende del tipo de Java), la lista de líneas y el total. La anotación `@Schema(allowableValues = ...)` del estado no cambia el JSON: solo hace que la especificación OpenAPI declare los cuatro valores posibles, y de ahí el tipo `OrderStatus` de Angular.

Este es el JSON real que devuelve la API al añadir una línea (los identificadores cambian en cada ejecución):

```json
{
    "id": "d0d2ec72-ab05-48ad-98f7-fdbf8fb8ff3b",
    "currency": "EUR",
    "status": "CREATED",
    "lines": [
        {
            "productId": "A",
            "quantity": 2,
            "unitPrice": { "amount": 9.99, "currency": "EUR" },
            "subtotal":  { "amount": 19.98, "currency": "EUR" }
        }
    ],
    "total": { "amount": 19.98, "currency": "EUR" }
}
```

Cada nombre del JSON es el nombre de un componente del `record`: Spring los convierte automáticamente, sin código. Los `record` son ideales para DTOs precisamente por eso: son inmutables, sin ruido, y su forma *es* el contrato.

## El traductor: `OrderMapper`

El **mapper** es la clase que convierte entre el dominio y los DTOs, en los dos sentidos.

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderMapper.java#L13-L24{13,15,17,18,19,20,21,22,23}

### Línea a línea

- **L13** — `final class OrderMapper`: sin `public`, es visible **solo dentro de su paquete** (lo usa únicamente el controller). `final` impide que alguien herede de ella.
- **L15** — `private OrderMapper() {}`: un constructor privado y vacío. Nadie puede crear instancias: es una clase de utilidades con métodos estáticos, el equivalente a un módulo de funciones sueltas de TypeScript.
- **L17** — `static OrderResponse toResponse(Order order)`: convierte un pedido del dominio en su DTO de respuesta.
- **L18** — `new OrderResponse(...)` construye el DTO pasando sus cinco componentes, uno por línea.
- **L19** — El `id` pasa tal cual.
- **L20** — `order.currency().getCurrencyCode()`: de objeto `Currency` a la cadena `"EUR"`.
- **L21** — `order.status().name()`: de enum a su nombre como cadena (`"CREATED"`).
- **L22** — `order.lines().stream().map(OrderMapper::toResponse).toList()`: convierte **cada línea** a su DTO. `OrderMapper::toResponse` es una referencia a método; como hay varias versiones de `toResponse` (para `Order`, `OrderLine` y `Money`), Java elige la que recibe una `OrderLine` según el tipo de los elementos.
- **L23** — `toResponse(order.total())`: el total, un `Money`, se convierte con la tercera versión.

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/web/OrderMapper.java#L26-L38{26,27,28,31,32,33,36,37}

- **L26** — `static OrderLine toDomain(AddLineRequest request)`: el camino **inverso**: del DTO de entrada a un objeto del dominio.
- **L27** — Construye un `Money` a partir del número recibido y del código de moneda (`Currency.getInstance(request.currency())` lo convierte a `Currency`). Aquí pueden saltar excepciones: un código de moneda que no existe, o un importe negativo.
- **L28** — Con ese `Money`, construye la `OrderLine`. Como el constructor del `record` valida, una cantidad inválida también falla aquí.
- **L31-L33** — Versión **privada** de `toResponse` para una línea: convierte el precio unitario y el subtotal a `MoneyResponse`.
- **L36-L37** — La conversión más pequeña: de `Money` a `MoneyResponse`, sacando el número y el código de la moneda.

## ¿Por qué así?

- **Una clase aparte y no código suelto en el controller**, para que el controller solo se ocupe de HTTP y la traducción esté en un único sitio, fácil de cambiar.
- **Métodos estáticos**: el mapper no guarda estado ni necesita dependencias, así que no hace falta que sea un objeto gestionado por Spring.
- **A mano y no con una librería.** Para proyectos grandes existen generadores como MapStruct, que crean estas conversiones a partir de anotaciones. Con cinco DTOs, escribirlo a mano es más claro y no añade dependencias.

::: warning Un cabo suelto
La conversión del `CreateOrderRequest` (pasar `"EUR"` a `Currency`) no está en el mapper: la hace el propio controller. Es una pequeña incoherencia: funcionaría igual en el mapper, y sería más consistente. Un buen ejercicio para refactorizar.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Por qué la API no devuelve directamente un `Order`?
Porque acoplaría el contrato JSON al dominio (renombrar un método rompería a los clientes) y porque `Order` no tiene la forma de datos simples que queremos exponer. Un DTO separa las dos cosas.
:::

::: details 2. ¿Por qué `status` es un `String` en `OrderResponse` y no un `OrderStatus`?
Para que el contrato de la API no dependa de un tipo de Java. El cliente recibe `"CREATED"` como texto, y el enum del dominio puede cambiar sin que la API se entere (mientras el mapper siga produciendo el mismo texto).
:::

::: details 3. ¿Qué significa que `OrderMapper` tenga un constructor privado?
Que no se puede instanciar: solo tiene métodos estáticos, como un módulo de funciones. Evita que alguien escriba `new OrderMapper()` sin sentido.
:::

::: details 4. En `AddLineRequest`, el DTO trae el precio como número y la moneda como texto. ¿Dónde se convierten en un `Money`?
En `OrderMapper.toDomain` (línea 27), que construye el `Money` con `new Money(precio, Currency.getInstance(moneda))`.
:::
