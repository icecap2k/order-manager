# El refactor de paquetes

> **Objetivo de esta página:** ver cómo se reorganizó un proyecto que ya funcionaba y tenía tests, sin romper nada, y entender por qué la estructura final de carpetas es la que es.

El proyecto nació con una estructura razonable pero con tres cosas que no eran las de un backend de verdad. Cuando ya había código (y 99 tests que lo protegían), las arreglamos en un único *commit*. Esta página cuenta qué se cambió, cómo, y **cómo sabemos que no se rompió nada**.

## Los tres problemas

1. **`com.example` es un nombre de relleno.** Es el que genera Spring Initializr. En Java, el paquete base es el dominio de la organización **al revés** más el nombre del proyecto, para evitar choques entre librerías. Pasó a ser `com.plainconcepts.orders`.
2. **`InMemoryOrderRepository` estaba suelto.** Su hermano JPA vivía en `infrastructure/persistence`, pero el de memoria estaba directamente en `infrastructure`. Son dos adaptadores del **mismo puerto** y deberían estar al mismo nivel.
3. **`domain` mezclaba cosas.** `Money` y `DomainException` no pertenecen al agregado `Order`: son piezas genéricas que cualquier otro agregado reutilizaría.

## Antes y después

El árbol **real** de `src/main/java` antes del refactor (sacado del historial de Git):

```text
com/example/orders/
├─ OrdersApplication.java
├─ application/
│  ├─ AddLineToOrder, CancelOrder, ConfirmOrder, CreateOrder, GetOrder, ListOrders
│  ├─ OrderNotFoundException.java
│  └─ port/OrderRepository.java
├─ domain/
│  ├─ DomainException, Money, Order, OrderLine, OrderStatus     ← todo junto
└─ infrastructure/
   ├─ InMemoryOrderRepository.java                              ← suelto
   ├─ config/ (OpenApiConfig, OrdersConfig)
   ├─ persistence/ (JpaOrderRepository, OrderEntity, OrderLineEntity, SpringDataOrderRepository)
   └─ web/ (ApiExceptionHandler, OrderController, OrderMapper, dto/…)
```

Y después:

```text
com/plainconcepts/orders/
├─ OrdersApplication.java
├─ application/
│  ├─ AddLineToOrder, CancelOrder, ConfirmOrder, CreateOrder, GetOrder, ListOrders
│  ├─ OrderNotFoundException.java
│  └─ port/OrderRepository.java
├─ domain/
│  ├─ order/    Order, OrderLine, OrderStatus                   ← el agregado
│  └─ shared/   Money, DomainException                          ← piezas genéricas
└─ infrastructure/
   ├─ config/ (OpenApiConfig, OrdersConfig)
   ├─ persistence/
   │  ├─ jpa/     JpaOrderRepository, OrderEntity, OrderLineEntity, SpringDataOrderRepository
   │  └─ memory/  InMemoryOrderRepository                       ← ahora junto a su hermano
   └─ web/ (ApiExceptionHandler, OrderController, OrderMapper, dto/…)
```

La capa `application` y el paquete `web` **no cambiaron de forma**: solo el nombre base. Los tests se reorganizaron igual, porque deben reflejar la misma estructura que el código que prueban.

## Cómo se hizo

### 1. Mover con Git, no con copiar y pegar

Se usó `git mv`, que mueve el fichero y deja que Git **recuerde su historial**. Gracias a eso, `git log --follow` sigue la vida de `Order.java` desde su primer *commit*, aunque haya cambiado de carpeta. Git detectó **45 renombrados**.

### 2. Reescribir `package` e `import` en 45 ficheros

Como una carpeta es parte del lenguaje, mover un fichero obliga a cambiar la línea `package` de su primera línea, y todos los `import` de quien lo use. Hacerlo a mano en 45 ficheros es una invitación al error, así que se hizo con un pequeño script. Esto es lo que cambió, por ejemplo, en `OrdersConfig`:

```diff
-import com.example.orders.infrastructure.InMemoryOrderRepository;
-import com.example.orders.infrastructure.persistence.JpaOrderRepository;
-import com.example.orders.infrastructure.persistence.SpringDataOrderRepository;
+import com.plainconcepts.orders.infrastructure.persistence.jpa.JpaOrderRepository;
+import com.plainconcepts.orders.infrastructure.persistence.jpa.SpringDataOrderRepository;
+import com.plainconcepts.orders.infrastructure.persistence.memory.InMemoryOrderRepository;
```

### 3. Un efecto secundario: los `import` que antes no hacían falta

En Java, las clases **del mismo paquete se ven entre sí sin importarse**. `Order`, `Money` y `DomainException` vivían juntas, así que `Order` nunca importó a las otras dos. Al separarlas en `domain.order` y `domain.shared`, dejaron de compartir paquete y hubo que añadir los `import`. En `Order.java`, el cambio real fue este:

```diff
-package com.example.orders.domain;
+package com.plainconcepts.orders.domain.order;
+
+import com.plainconcepts.orders.domain.shared.DomainException;
+import com.plainconcepts.orders.domain.shared.Money;
```

Lo mismo le pasó a `OrderLine` (con `Money`) y a sus tests. Es el único cambio "nuevo" del refactor, y es una consecuencia directa de haber separado lo que antes estaba junto.

### 4. Compilar desde cero

Se ejecutó `./mvnw clean verify`. El `clean` es importante: sin él, `target/` conservaría clases compiladas de la estructura vieja (`com/example/...`) y podrían ocultar errores.

## Cómo sabemos que no se rompió nada

Es la parte más importante de un refactor: **demostrar que no cambió el comportamiento**. Hubo dos pruebas:

1. **Los 99 tests siguen pasando**, y la cobertura sigue por encima del 90 %. Con una precisión: en la primera ejecución Docker estaba apagado, así que se ejecutaron 87 y se saltaron los 12 de Postgres; esos 12 se verificaron después, en una segunda pasada con Docker encendido (99 ejecutados, 0 saltados).
2. **Un `diff` que lo demuestra.** Se comparó el código antes y después, ignorando las líneas `package` e `import`. Esto es **todo** lo que cambió en `backend/` además de esas líneas:

```diff
-	<groupId>com.example</groupId>
+	<groupId>com.plainconcepts</groupId>
```

Una sola línea: el `groupId` del `pom.xml`. Ni una instrucción de lógica de negocio cambió. El *commit* completo (`47 files changed, 161 insertions(+), 130 deletions(-)`) son, casi por entero, líneas `package` e `import`.

::: tip Por qué se pudo hacer con tranquilidad
Un refactor grande suele dar miedo. Aquí no lo dio por dos razones: había **tests** que avisarían de cualquier rotura, y los cambios eran **mecánicos** (mover y renombrar), no de lógica. Mezclar un refactor con cambios de comportamiento es lo que lo hace peligroso: si algo falla, no sabes cuál de las dos cosas lo causó.
:::

## Lo que NO se cambió, a propósito

No se llevó más lejos porque con un solo agregado sería estructura prematura:

- **`application` sigue plano.** Con varios agregados se agruparía como `application.order`, `application.customer`.
- **Nombres hexagonales estrictos** (`adapter.in.web`, `adapter.out.persistence`): son una convención válida, pero `infrastructure/web` y `infrastructure/persistence` dicen lo mismo y ya eran consistentes.
- **La interfaz del repositorio sigue en `application`.** El DDD clásico de Evans la pone en `domain`, y el estilo hexagonal en `application`. Ambas son válidas; lo que importa es que la dependencia apunte hacia dentro.

Son convenciones de equipo: en un proyecto real conviene preguntar cuál se usa.

## Lecciones

- **Primero tests, luego estructura.** Un refactor seguro necesita una red de tests antes de empezar.
- **Separa el refactor de los cambios de comportamiento**, en commits distintos.
- **`git mv` conserva el historial**; copiar y borrar lo pierde.
- **Compila con `clean`** tras mover cosas.
- **Comprueba con un `diff`**, no solo con la sensación de que "debería estar bien".

## Para comprobar lo que has entendido

::: details 1. ¿Por qué `Order` tuvo que añadir `import` de `Money` y `DomainException` tras el refactor, si antes no los necesitaba?
Porque antes las tres clases estaban en el mismo paquete, y en Java las clases del mismo paquete se ven entre sí sin importarse. Al separarlas en `domain.order` y `domain.shared`, dejaron de compartir paquete.
:::

::: details 2. ¿Qué ventaja tiene `git mv` frente a copiar el fichero y borrar el original?
Que Git conserva el historial del fichero. Con `git log --follow` puedes ver su vida completa aunque haya cambiado de carpeta.
:::

::: details 3. ¿Cómo se demostró que el refactor no cambió el comportamiento?
Con los 99 tests en verde y con un `diff` que, ignorando las líneas `package` e `import`, mostró que la única línea distinta de todo el backend era el `groupId` del `pom.xml`.
:::

::: details 4. ¿Por qué se ejecutó `./mvnw clean verify` y no solo `verify`?
Porque `clean` borra `target/`, donde quedan las clases compiladas con la estructura antigua. Sin él, podrían ocultar un error de la nueva.
:::
