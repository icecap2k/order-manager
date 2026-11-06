# `OrderLine`: una línea de pedido

> **Objetivo de esta página:** ver cómo un segundo *value object* reutiliza `Money`, y entender dos detalles de `record` que se pasan por alto: los tipos primitivos y los métodos calculados.

Una **línea de pedido** dice: "quiero 3 unidades del producto `SKU-1` a 2,50 € cada una". Como `Money`, es un value object: se define por sus datos, es inmutable y se valida al crearse.

## El código

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/OrderLine.java#L6-L21{6,8,11,14,19}

### Línea a línea

- **L6** — `public record OrderLine(String productId, int quantity, Money unitPrice)`: tres componentes. Fíjate en que `quantity` es `int` (un tipo **primitivo**), mientras que `productId` y `unitPrice` son objetos. Un `int` nunca puede ser `null`, y por eso no necesita comprobación de nulos; los objetos sí.
- **L8** — El constructor compacto, igual que en `Money`: valida antes de guardar los campos.
- **L9-L10** — Comprueba que `productId` y `unitPrice` no sean `null`. Para `quantity` no hace falta: es primitivo.
- **L11-L13** — `productId.isBlank()` es `true` si la cadena está vacía **o solo tiene espacios**. Es más estricta que `isEmpty()`, que dejaría pasar `" "`. Si es en blanco, `IllegalArgumentException`.
- **L14-L16** — La cantidad debe ser positiva: `quantity <= 0` lanza `IllegalArgumentException`. Ni cero unidades ni negativas.
- **L19-L21** — `subtotal()` es un **método calculado**: el subtotal no se guarda en ningún campo, se calcula cada vez como `unitPrice.multiply(quantity)`. Delega la aritmética en `Money`, que ya sabe hacerla bien. Que no sea un campo evita que se desincronice si cambiaran el precio o la cantidad.

## ¿Por qué así?

- **El subtotal no se almacena.** Un dato derivado guardado es un dato que puede quedar desactualizado. Calcularlo es barato y siempre correcto.
- **Validar en el constructor** significa que en todo el programa **no puede existir una `OrderLine` inválida**: quien reciba una, puede fiarse de ella sin volver a comprobar nada.
- **`productId` es un `String`**, no una clase propia. Podría serlo (un `ProductId`), y en un proyecto mayor probablemente lo sería; aquí se mantuvo simple.
- Igual que en `Money`, los datos mal formados lanzan `IllegalArgumentException`, no `DomainException`.

::: info Dos líneas "iguales" para `equals`, pero no para el pedido
Como cualquier `record`, dos `OrderLine` con los mismos tres datos son `equals`. Pero `Order` no usa ese `equals` para detectar duplicados: compara solo el `productId`, porque no se puede repetir un **producto** aunque cambie la cantidad. Lo verás en la [página de `Order`](./order).
:::

## Sus tests

`OrderLineTest` tiene tres tests, uno por cada regla:

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderLineTest.java#L11-L24{13,15,20,22}

- **L11-L12** — `@Test` y el nombre: "el subtotal es el precio unitario por la cantidad".
- **L13** — Prepara una línea: 3 unidades de `SKU-1` a 2,50 €. `var` infiere el tipo `OrderLine`.
- **L15** — Comprueba que el subtotal es 7,50 € (3 × 2,50).
- **L18-L19** — El segundo test: la cantidad debe ser positiva.
- **L20-L21** — `assertThatThrownBy(() -> new OrderLine(...))` comprueba que construir una línea con cantidad 0 **lanza** `IllegalArgumentException`. La lambda `() -> ...` es necesaria: AssertJ tiene que ser quien ejecute el código, para poder capturar la excepción. Si lo ejecutaras tú antes, el test reventaría sin llegar a comprobar nada.
- **L22-L23** — Lo mismo con cantidad negativa (`-2`): se prueban los dos lados de la regla `quantity <= 0`, el borde (0) y un valor claramente inválido.

El tercer test, `productIdMustNotBeBlank` (L26-L30), hace lo mismo con un `productId` formado solo por un espacio.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué `quantity` no tiene comprobación de nulos?
Porque es un `int`, un tipo primitivo, y los primitivos no pueden ser `null`. `productId` y `unitPrice` son objetos y sí pueden serlo.
:::

::: details 2. ¿Qué diferencia hay entre `isBlank()` e `isEmpty()`?
`isEmpty()` solo es `true` para la cadena vacía `""`. `isBlank()` también lo es para cadenas con solo espacios, como `"   "`.
:::

::: details 3. ¿Por qué `subtotal()` es un método y no un campo del record?
Porque es un dato derivado (precio × cantidad). Guardarlo permitiría que se desincronice; calcularlo siempre es correcto.
:::
