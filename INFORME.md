# Informe Técnico — TP2: La Fuga de la Mazmorra

- **Materia:** CB100 Algoritmos y Estructuras de Datos — Cátedra Ing. Gustavo Schmidt (2C 2026)
- **Grupo:** `JavaEdition`
- **Integrantes:**
  - **Sabri** — Modelo Base (`Mazmorra`, `Mundo`, `Plano`, `Heroe`, `Agenda`, `ColocadorDeConexiones`)
  - **Franco** — Estructuras de Datos (`Lista`, `Pila`, `Cola`, `ColaDePrioridad`, `TablaHash`, `ArbolAVL`, `GrafoConPesos`)
  - **Lukas** — Generación de Laberintos, Validador y Grafos del Plano (`GeneradorJavaEdition`, `ValidadorDePlanos`, `GrafoDelPlano`)
  - **Sofía Toledo** — Entidades Polimórficas (`Monstruo` x5, `Cofre` x10, `Objeto` x6, `Catalogo<T>`)
  - **Sofi R** — Persistencia y Vista (`LectorConfiguracion`, `PersistenciaMazmorra`, `PersistenciaRanking`, `VistaBmp`)
  - **Santi** — Integración General, Programa Principal (`Main`) y Pruebas de Punta a Punta

---

## 1. Decisiones de Diseño y Arquitectura

El proyecto fue diseñado aplicando separación estricta de responsabilidades entre el **modelo del dominio**, las **estructuras de datos**, el **generador de laberintos**, la **persistencia en JSON** y la **vista gráfica (BMP)**.

### 1.1. Regla de Oro y Desacoplamiento
Se respetó en todo momento la regla central del enunciado: **el modelo no sabe cómo se dibuja ni cómo se guarda**.
- Ninguna clase dentro de `modelo/`, `entidades/` ni `estructuras/` importa `javax.imageio.ImageIO`, `java.awt.image.BufferedImage`, `Swing` ni `com.google.gson.Gson`.
- Las dos fronteras hacia el exterior están gobernadas por interfaces:
  1. `GeneradorDeLaberinto`: desacopla la creación del plano mediante un contrato de texto JSON (`String generar(String parametrosJson)`), permitiendo intercambiar nuestro `GeneradorJavaEdition` por el de cualquier otro grupo sin modificar el modelo.
  2. `Vista`: abstrae la representación visual de la partida y la lectura de teclas mediante `mostrarPartida(Plano plano, Heroe heroe, int numeroPaso)`, `leerTecla()` y `cerrar()`. La implementa `VistaBmp` (obligatoria, escribe un BMP por paso) y `VistaGrafica` (opcional, abre una ventana con `JuegoVisual`, la librería de la cátedra). Cambiar de una a otra es cambiar una línea del programa principal.

### 1.2. Uso de Records para Objetos de Valor
Todos los objetos inmutables que representan valores puros o transferencia de estado fueron modelados mediante `record` de Java:
- **En el modelo:** `Posicion(fila, columna)`, `Ubicacion(tablero, piso, posicion)`, `Conexion(origen, destino)`, `Costo(piso, agua, lava)`, `Puntaje(cofresAbiertos, energiaRestante, pasos)`, `EntradaDeRanking(nombre, puntaje, dificultad, fecha)`, `EventoProgramado(pasoDeVencimiento, evento)`, `ParametrosEntidades(...)` y `Configuracion(...)`.
- **En la persistencia:** `MazmorraGuardada`, `MundoGuardado`, `PlanoGuardado`, `HeroeGuardado`, `MonstruoGuardado`, `CofreGuardado`, `AgendaGuardada` y `LavaGuardada`, separados del modelo mediante clases conversoras (`ConversorMazmorra`, `ConversorMundo`, `ConversorPlano`, `ConversorHeroe`, `ConversorEntidades`, `ConversorAgenda`).

### 1.3. Estructuras de Datos y Complejidad
Cada estructura fue seleccionada según las operaciones críticas del juego. Siguiendo el régimen V2 del enunciado, se usa primero la API de Java y las estructuras propias solo donde la API no tiene equivalente (AVL y grafo):

| Estructura | Ubicación y Uso en el TP | Complejidad de Operación Crítica |
| :--- | :--- | :--- |
| **Pila (`ArrayDeque`)** | Backtracking en `GeneradorJavaEdition` y reconstrucción del camino inverso en `GrafoDelPlano` | Apilar y desapilar en $O(1)$ |
| **Cola (`ArrayDeque`)** | BFS en `ValidadorDePlanos` (R5 y R9), alcanzabilidad entre planos en `Mundo.salidaEsAlcanzable()` y `GrafoDelPlano.caminoMasCortoEnPasos()` | Encolar y desencolar en $O(1)$ |
| **Lista (`LinkedList` / `ArrayList`)** | Monstruos y cofres de cada `Plano` y log de la partida (`LinkedList`); conexiones en `Mundo`, caminos y adyacencias en `GrafoConPesos` (`ArrayList`) | Inserción al final en $O(1)$, recorrido en $O(N)$ |
| **Cola de Prioridad (`PriorityQueue`)** | Min-Heap para Dijkstra en `GrafoDelPlano` y eventos temporales en `Agenda` (con desempate FIFO) | Inserción y extracción del mínimo en $O(\log N)$ |
| **Tabla Hash (`HashMap` / `HashSet`)** | Inventario y efectos activos del héroe, celdas visitadas por plano, catálogo de fábricas (`Catalogo<T>`), vértices del grafo y distancias/padres en Dijkstra | Búsqueda e inserción en $O(1)$ promedio |
| **Árbol AVL (`ArbolAVL<T>`)** | `Ranking` de puntajes ordenado de forma balanceada para obtener el Top 10 mediante recorrido in-order | Inserción y búsqueda garantizadas en $O(\log N)$ |
| **Grafo con Pesos (`GrafoConPesos<Posicion>`)** | Base de `GrafoDelPlano`: cada celda transitable es un vértice y cada transición hacia un vecino es una arista dirigida con el costo del terreno destino | Consulta de vértices en $O(1)$ promedio y Dijkstra en $O((|V| + |E|) \log |V|)$ |

---

## 2. Diagramas de Clases y Jerarquías Polimórficas

### 2.1. Arquitectura General del Sistema

```mermaid
classDiagram
    class Mazmorra {
        -Dificultad dificultad
        -Mundo mundo
        -Heroe heroe
        -Agenda agenda
        -Costo costos
        -EstadoPartida estado
        -CatalogoObjetos objetos
        -ParametrosEntidades parametrosEntidades
        -MotorDeJuego motor
        +moverHeroe(Direccion) boolean
        +esperar() void
        +usarObjeto(String) boolean
        +calcularPuntaje() Puntaje
    }

    class MotorDeJuego {
        +moverHeroe(Mazmorra, Direccion) boolean
        +esperar(Mazmorra) void
        +usarObjeto(Mazmorra, String) boolean
    }

    class Tablero~T~ {
        -int filas
        -int columnas
        -List celdas
        +celdaEn(Posicion) T
        +cambiarCelda(Posicion, T)
    }

    class EfectosPlano {
        +terrenoVisible(Posicion) Terreno
        +dormirMonstruos(int, int) int
        +activarPuente(int, int) int
    }

    class Mundo {
        -int tableros
        -int pisos
        -Plano[][] planos
        -List~Conexion~ conexiones
        +agregarPlano(int, int, Plano)
        +agregarConexion(Conexion)
        +salidaEsAlcanzable() boolean
    }

    class Plano {
        -Posicion entrada
        -Posicion salida
        -List~Monstruo~ monstruos
        -List~Cofre~ cofres
        -EfectosPlano efectos
        +esTransitable(Posicion) boolean
        +vecinosTransitables(Posicion) List~Posicion~
    }

    class GrafoDelPlano {
        -Plano plano
        -Costo costo
        -GrafoConPesos~Posicion~ grafo
        +caminoMinimo(Posicion, Posicion) List~Posicion~
        +costoCaminoMinimo(Posicion, Posicion) int
        +caminoMasCortoEnPasos(Posicion, Posicion) List~Posicion~
    }

    class GeneradorDeLaberinto {
        <<interface>>
        +generar(String parametrosJson) String
    }

    class GeneradorJavaEdition {
        +generar(String parametrosJson) String
    }

    class ValidadorDePlanos {
        +validar(String planoJson)
    }

    class Vista {
        <<interface>>
        +mostrarPartida(Plano, Heroe, int)
        +leerTecla()
        +cerrar()
    }

    class VistaBmp {
        -int tamanioCelda
        -int energiaMaxima
        +mostrarPartida(Plano, Heroe, int)
        +leerTecla()
    }

    class VistaGrafica {
        -int tamanioCelda
        -int energiaMaxima
        -JuegoVisual juego
        +mostrarPartida(Plano, Heroe, int)
        +leerTecla()
        +cerrar()
    }

    class JuegoVisual {
        <<librería de la cátedra>>
    }

    VistaBmp ..|> Vista
    VistaGrafica ..|> Vista
    VistaGrafica --> JuegoVisual

    Mazmorra *-- Mundo
    Mazmorra *-- Heroe
    Mazmorra *-- Agenda
    Mazmorra *-- MotorDeJuego
    Mazmorra *-- CatalogoObjetos
    Mazmorra --> ParametrosEntidades
    Tablero <|-- Plano : Terreno
    Mundo *-- Plano
    Plano *-- EfectosPlano
    Plano *-- Monstruo
    Plano *-- Cofre
    GrafoDelPlano --> Plano
    GrafoDelPlano *-- GrafoConPesos
    GeneradorJavaEdition ..|> GeneradorDeLaberinto
```

### 2.2. Jerarquía Polimórfica de Monstruos (5 Tipos)

La clase abstracta `Monstruo` implementa el patrón **Template Method** en `actuar(Plano, Heroe, Agenda)`: verifica si está activo, ejecuta el gancho `antesDeActuar(...)`, comprueba colisión previa con el héroe, delega la elección de la casilla en el método abstracto `decidirMovimiento(Plano, Posicion)` y, si alcanza al héroe, invoca el método abstracto `alcanzarAlHeroe(Heroe, Agenda)`.

```mermaid
classDiagram
    class Monstruo {
        <<abstract>>
        -Posicion posicion
        -Posicion posicionInicial
        -boolean activo
        +actuar(Plano, Heroe, Agenda)
        +getTipo()* String
        +estaDormido() boolean
        +decidirMovimiento(Plano, Posicion)* Posicion
        +alcanzarAlHeroe(Heroe, Agenda)*
        #antesDeActuar(Plano, Heroe, Agenda)
        #puedeActuar(Agenda) boolean
        #puedeMoverseEstePaso(Agenda) boolean
        #puedeMoverseA(Plano, Posicion) boolean
    }

    class Errante {
        -Random random
        -int danio
        +decidirMovimiento(Plano, Posicion) Posicion
        +alcanzarAlHeroe(Heroe, Agenda)
    }

    class Cazador {
        -Costo costo
        -int danio
        +decidirMovimiento(Plano, Posicion) Posicion
        +alcanzarAlHeroe(Heroe, Agenda)
    }

    class Fantasma {
        -Random random
        -boolean moverEsteTurno
        -int danio
        #antesDeActuar(Plano, Heroe, Agenda)
        #puedeMoverseEstePaso(Agenda) boolean
        #puedeMoverseA(Plano, Posicion) boolean
        +decidirMovimiento(Plano, Posicion) Posicion
        +alcanzarAlHeroe(Heroe, Agenda)
    }

    class Congelador {
        -int duracion
        +alcanzarAlHeroe(Heroe, Agenda)
    }

    class Dormilon {
        -EstadoDormilon estado
        -Integer pasoDespertar
        #antesDeActuar(Plano, Heroe, Agenda)
        #puedeActuar(Agenda) boolean
    }

    Monstruo <|-- Errante
    Monstruo <|-- Cazador
    Monstruo <|-- Fantasma
    Errante <|-- Congelador
    Cazador <|-- Dormilon
```

| Tipo de Monstruo | Movimiento (`decidirMovimiento`) | Efecto al Alcanzar (`alcanzarAlHeroe`) |
| :--- | :--- | :--- |
| **`Errante`** | Elige al azar una celda vecina transitable. | Aplica el daño configurado en `danioBasico` (30 por defecto), respetando el escudo, y vuelve a su posición inicial. |
| **`Cazador`** | Avanza 1 celda por el camino de menor costo de energía hacia el héroe usando Dijkstra (`GrafoDelPlano`). | Aplica el daño configurado en `danioBasico` (30 por defecto), respetando el escudo, y vuelve a su posición inicial. |
| **`Fantasma`** | Se mueve cada 2 turnos (`moverEsteTurno`), pero puede atravesar paredes dentro de los límites del plano. | Aplica el daño configurado en `danioBasico` (30 por defecto), respetando el escudo, y vuelve a su posición inicial. |
| **`Congelador`** | Se mueve al azar por celdas vecinas transitables. | Inmoviliza al héroe durante la cantidad de pasos configurada en `duracionCongelador`, agenda el vencimiento del efecto y vuelve a su posición inicial. No quita energía. |
| **`Dormilon`** | Al detectar al héroe a distancia Manhattan menor o igual a 3, agenda su despertar para el paso siguiente. Una vez despierto, persigue con Dijkstra. | Aplica el daño configurado (30 por defecto), respetando el escudo, y vuelve a su posición inicial. Conserva su estado despierto. |

Cada monstruo expone un identificador explícito mediante `getTipo()`. Los catálogos y la persistencia usan ese identificador, sin depender de `getClass().getSimpleName()`. La vista consulta `estaDormido()` para representar el estado de sueño sin interpretar el texto utilizado para persistirlo.

### 2.3. Jerarquía Polimórfica de Cofres (10 Tipos) y Objetos


`Cofre` define el método plantilla `abrir(Heroe, Plano, Agenda)`: comprueba que el cofre pertenezca al plano y no esté abierto, delega el efecto en `aplicarEfecto(Heroe, Plano, Agenda)`, lo marca como abierto, registra una apertura para el puntaje y lo retira del plano. Todos los tipos, incluidas las trampas, contabilizan una apertura. Los cofres que entregan objetos heredan de la clase intermedia `CofreDeObjeto`.

```mermaid
classDiagram
    class Cofre {
        <<abstract>>
        -Posicion posicion
        -boolean abierto
        +abrir(Heroe, Plano, Agenda)
        #aplicarEfecto(Heroe, Plano, Agenda)*
    }

    class CofreDeObjeto {
        <<abstract>>
        -String idObjeto
        #aplicarEfecto(Heroe, Plano, Agenda)
    }

    Cofre <|-- CofreDePuntos
    Cofre <|-- CofreDePuente
    Cofre <|-- TrampaDeEnergia
    Cofre <|-- TrampaDeLava
    Cofre <|-- CofreDeObjeto

    CofreDeObjeto <|-- CofreDePocion
    CofreDeObjeto <|-- CofreDeSueno
    CofreDeObjeto <|-- CofreZapatosDeAgua
    CofreDeObjeto <|-- CofreDeDaga
    CofreDeObjeto <|-- CofreDeEscudo
    CofreDeObjeto <|-- CofreDeBrujula
```

| Tipo de Cofre | Categoría | Efecto al Abrirse / Usarse |
| :--- | :--- | :--- |
| **`CofreDePuntos`** | Puntaje | No aplica un efecto adicional. Su apertura incrementa el contador de cofres abiertos, que aporta 100 puntos por cofre al puntaje final. |
| **`CofreDePocion`** | Objeto / Curación | Guarda `pocion_energia` en el inventario. Al usarla, recupera la energía configurada en `energiaPocion`. |
| **`CofreDeDaga`** | Objeto / Monstruos | Guarda `daga` en el inventario. Al usarla, elimina permanentemente un monstruo ortogonalmente adyacente al héroe; si hay varios, elige uno al azar. Si no hay ninguno, no consume el objeto ni el turno. |
| **`CofreDeEscudo`** | Objeto / Temporal / Protección | Guarda `escudo` en el inventario. Al usarlo, evita el daño de monstruos durante `duracionEscudo` (10 pasos por defecto), incluyendo el turno de uso. Los usos sucesivos acumulan duración. |
| **`CofreZapatosDeAgua`** | Objeto / Temporal / Terreno | Guarda `zapatos_agua` en el inventario. Al usarlos, el agua cuesta como piso durante la duración configurada en `duracionZapatosAgua` (20 pasos por defecto), con vencimiento programado en la agenda. |
| **`CofreDeBrujula`** | Objeto / Orientación | Guarda `brujula` en el inventario. Al usarla, indica la orientación relativa de la salida si está en el plano actual; de lo contrario, informa que está en otro plano. No indica conexiones ni calcula un camino. |
| **`CofreDeSueno`** | Objeto / Temporal / Monstruos | Guarda `sueno` en el inventario. Al usarlo, impide actuar a todos los monstruos del plano actual durante la duración configurada en `duracionSueno` y agenda el fin del efecto. |
| **`CofreDePuente`** | Temporal / Terreno | Al abrirse, hace que todas las celdas de agua y lava del terreno base del plano se comporten temporalmente como piso. Cancela la lava temporal activa y agenda el fin del puente según `duracionPuente`. |
| **`TrampaDeEnergia`** | Trampa | Al abrirse, resta la energía configurada en `danioTrampaEnergia`. Como los demás cofres, suma una apertura para el puntaje y desaparece del plano. |
| **`TrampaDeLava`** | Trampa / Temporal / Terreno | Al abrirse, convierte temporalmente en lava las celdas vecinas transitables, no solamente las de piso, y agenda el fin del efecto según `duracionLava`. |

---

## 3. Respuestas al Cuestionario

### 1) ¿Por qué la agenda es una cola de prioridad y no una lista ordenada? Comparen insertar y sacar el próximo en cada caso.
- **Qué necesita la agenda:** Al empezar cada paso, `Agenda.hayEventoVencido()` pregunta si el próximo evento ya venció, y si es así se saca con `sacarProximo()`. Nunca hace falta recorrer los eventos en orden; solo importa **cuál es el próximo que vence**.
- **Con una lista ordenada:** Sacar el próximo es $O(1)$, porque está al principio. Pero insertar es $O(n)$: hay que recorrer la lista hasta encontrar su lugar. Si la lista no está ordenada (como la teníamos en la entrega intermedia), es al revés: insertar cuesta $O(1)$ y sacar el próximo $O(n)$, porque hay que revisarla entera para encontrar el mínimo.
- **Con una cola de prioridad (`PriorityQueue`, un min-heap):** Insertar y sacar el próximo cuestan $O(\log n)$, y consultar cuál es el próximo con `peek()` cuesta $O(1)$. El heap no mantiene todo ordenado: solo garantiza que el mínimo está arriba, que es justo lo que pide la agenda.
- **Desempate:** Si dos eventos vencen en el mismo paso, el `compareTo` de `EntradaAgenda` los ordena por un número de secuencia, así que sale primero el que se programó antes (FIFO).

### 2) ¿Qué diferencia de costo hay entre buscar en el inventario si es lista y si es tabla hash? ¿Cuántas veces por paso se consulta?
- **Con una lista:** Para saber si el héroe tiene un objeto hay que recorrerla comparando uno por uno, así que buscar cuesta $O(n)$, donde $n$ es la cantidad de objetos distintos. Agregar o quitar una unidad también obliga a buscar primero.
- **Con tabla hash:** En `Heroe` el inventario es un `HashMap<String, Integer>` (id del objeto → cantidad). `tieneObjeto`, `agregarObjeto` y `quitarObjeto` calculan el hash del id y van directo a su posición: $O(1)$ en promedio. Guardar la cantidad como valor evita tener repetidos: dos zapatos son una sola entrada con cantidad 2.
- **¿Cuántas veces por paso?:** Al usar un objeto, se consulta para ver si el héroe lo tiene y para descontarlo. Al abrir un cofre de objeto, para sumarlo. Los efectos activos están en otro `HashMap` (`EfectoHeroe` → paso de vencimiento) y se consultan en cada paso: si el héroe está inmovilizado, si tiene zapatos al entrar al agua, y si tiene escudo cada vez que un monstruo lo alcanza. En total son unas pocas consultas por paso, más una por cada monstruo que llega al héroe.
- **Conclusión:** Como el inventario del juego es chico, la diferencia por paso no es enorme. Pero con hash cada consulta cuesta lo mismo sin importar cuántos objetos haya, mientras que con la lista el costo crece con el inventario y se repite en cada paso de la partida.

### 3) ¿Por qué el ranking es un ABB y no un arreglo ordenado? ¿Qué pasa si los puntajes llegan en orden creciente, y cómo lo resuelve el AVL?
- **Arreglo ordenado:** Encontrar dónde va un puntaje nuevo es $O(\log n)$ con búsqueda binaria, pero para meterlo hay que correr un lugar todos los elementos que están después, y eso es $O(n)$.
- **ABB:** Insertar es bajar por el árbol eligiendo izquierda o derecha, $O(h)$, donde $h$ es la altura. No hay que mover nada: se cuelga un nodo nuevo. El árbol queda siempre ordenado, y el top 10 sale con un recorrido in-order que se corta a los 10 elementos.
- **Puntajes en orden creciente:** Un ABB común se degenera. Cada puntaje nuevo siempre va del mismo lado, así que el árbol termina siendo una "lista" con altura $h = n$. Insertar pasa a costar $O(n)$ y cargar $n$ puntajes cuesta $O(n^2)$, peor que el arreglo.
- **Cómo lo resuelve el AVL:** Después de cada inserción, `ArbolAVL` revisa el factor de balance de cada nodo (altura izquierda − altura derecha). Si da 2 o −2, aplica rotaciones (simples o dobles) que reacomodan el árbol sin perder el orden. Así la altura se mantiene en $O(\log n)$ y insertar cuesta $O(\log n)$ siempre, lleguen como lleguen los puntajes.

### 4) Dijkstra en un plano de $25 \times 40$: ¿cuántos vértices y aristas tiene el grafo? ¿Cuál es el costo de un camino mínimo?
- **Vértices ($|V|$):** El plano de $25 \times 40$ tiene $1000$ celdas en total. Como en `GrafoDelPlano` solo agregamos las celdas transitables y la regla R7 exige que sean entre el $30\%$ y el $60\%$ del plano, el grafo tiene **entre 300 y 600 vértices**.
- **Aristas ($|E|$):** Desde cada casilla solo nos podemos mover en 4 direcciones (arriba, abajo, izquierda, derecha), así que cada vértice tiene como máximo 4 aristas salientes. En total hay **como mucho $4 \cdot |V|$ aristas** (máximo 2400 aristas dirigidas, y en promedio alrededor de 1000).
- **Costo de calcular el camino mínimo:** Usando Dijkstra con `PriorityQueue` (Min-Heap) y `HashMap`, la complejidad es $O((|V| + |E|) \log |V|)$. Como $|E| \le 4|V|$, queda en **$O(|V| \log |V|)$**.

### 5) El generador usa su pila y no la recursión de Java. ¿Qué profundidad alcanza la recursión en un plano de $25 \times 40$, y qué pasaría con la pila de la JVM? ¿Por qué el laberinto resultante es conexo, y por qué hay que abrir paredes después para que tenga bifurcaciones?
- **Profundidad y pila de la JVM:** En un plano de $25 \times 40$ ($1000$ celdas), como hasta el $60\%$ pueden ser piso y el backtracking avanza abriendo de a 2 celdas, una rama larga puede alcanzar **entre 250 y 500 niveles de profundidad**. Si usáramos la recursión de Java, cada llamada ocuparía un *stack frame* en la pila de llamadas de la JVM y en tableros grandes podría tirar un `StackOverflowError`. Usando una pila explícita (`ArrayDeque`) en memoria dinámica (*Heap*), no dependemos de la profundidad de la pila de llamadas de la JVM.
- **¿Por qué sale conexo?** Porque arrancamos desde una sola celda inicial `(1, 1)` y cada celda nueva que abrimos se une directo con la que está en el tope de la pila. Eso arma un árbol generador donde todas las celdas abiertas están conectadas entre sí (cumple R5).
- **¿Por qué hay que abrir paredes después?** Porque el backtracking puro arma un árbol sin ciclos (casi todo son pasillos simples de 2 vecinos y callejones sin salida), por lo que no llega al $10\%$ de bifurcaciones que pide R6. Al romper algunas paredes internas entre dos pisos ya creados, cerramos ciclos y creamos caminos alternativos (celdas con 3 o 4 vecinos).

### 6) Un BMP de un plano de $25 \times 40$ con celdas de 16 píxeles: ¿cuántos bytes ocupa? ¿Y la película de una partida de 300 pasos? Comparen con lo que ocuparía en PNG, y expliquen la diferencia con lo que vimos entre WAV y MP3.

En un BMP de 24 bits, son 3 bytes por píxel junto con 54 bytes provenientes de su cabecera. Un plano de 25x40 con celdas de 16 píxeles c/u mide 640 x 400 píxeles, o sea, 256.000 píxeles. Entonces la cantidad de bytes que ocupa sería: 256.000 px * 3 bytes + 54 bytes = **``768.054 bytes``**. 

Una película de 300 pasos ocupa 300 * 768.054 = **``230.416.200 bytes``**. En nuestra implementación, la barra de energía suma 30 píxeles de alto, lo cual haría que la imagen sea de 640 x 430 y que pese **825.654 bytes** en total, y la película de 300 pasos **247.696.200 bytes**.

Al comprimir este BMP a un PNG, la cantidad de bytes que ocupa se reduce a solo **``4.756 bytes``** (4,64 KB).

El BMP guarda cada píxel sin comprimir, de forma similar a como WAV guarda cada muestra de audio sin comprimir. PNG comprime sin perder información y se reconstruye exactamente la misma imagen, y como un plano tiene grandes zonas de un solo color, queda mucho más chico. MP3, en cambio, comprime descartando información que el oído casi no percibe, así que no se recupera el original. Entonces BMP es a PNG lo que WAV es a un formato sin pérdida, y MP3 es el caso con pérdida.



### 7) El generador de otro grupo corrió en su juego. ¿Pasó el validador a la primera? Si no, ¿qué regla falló y por qué la interfaz no la pudo impedir?
- **JSONs de ejemplo:** Los tres archivos de ejemplo (`FACIL`, `MEDIO` y `DIFICIL`) pasaron nuestro `ValidadorDePlanos` a la primera sin errores.
- **Al correrlo en el juego:** A la primera falló cuando la configuración tenía `"semilla": null`, porque el generador del otro grupo esperaba siempre una semilla numérica. Configurando una semilla numérica, corrió y pasó el validador sin errores en las tres dificultades.


### 8) Si hicieron la ventana gráfica: ¿qué tuvieron que cambiar en el modelo? Si la respuesta no es nada, ¿qué estaba mal acoplado?

Sí, se implementó la ventana gráfica como una segunda implementación de la interfaz `Vista`: `VistaGrafica`, que usa `JuegoVisual` de la librería de la cátedra. Ninguna clase del modelo importa `ImageIO`, Swing ni `JuegoVisual`, y alcanza con cambiar una línea del programa principal para elegir `VistaGrafica` en vez de `VistaBmp`. Lo único que hubo que sumar fue un método de consulta, `estaDormido()`, en `Monstruo` y `Dormilon`, para que la vista pueda mostrar el sprite del monstruo dormido sin conocer la clase concreta pero esto no cambia el comportamiento de ninguna regla. Si la ventana pudiera mostrarse a partir de lo que ya exponía el modelo, ese método no habría hecho falta, así que lo anotamos como un acoplamiento menor.

El sonido también se agregó sin tocar el modelo. El paquete `sonido` tiene una interfaz `Sonido` con un método por evento del juego (paso, agua, lava, cofre, golpe, escalera, objeto, victoria y derrota) y dos implementaciones: `SonidoDelJuego`, que reproduce los MP3 con `ReproductorDeSonido` de la cátedra, y `SinSonido`, que no hace nada. Como el modelo no avisa qué pasó en cada paso, `DetectorDeSonidos` compara una "foto" de la partida antes y después de cada acción (energía, cofres abiertos, objetos, ubicación y estado) usando solo métodos de consulta que ya existían. El programa principal envuelve cada acción entre `detector.antes(...)` y `detector.despues(...)`. Ninguna clase de `modelo/` ni de `entidades/` importa algo de sonido.

---

## 4. Manual de Usuario

### 4.1. Requisitos y Ejecución
- **Java JDK:** 17 o superior.
- **Compilar y ejecutar todos los tests:**
  ```bash
  ./gradlew test
  ```
- **Ejecutar el juego:**
  ```bash
  ./gradlew run
  ```

### 4.2. Archivo de Configuración (`configuracion.json`)
Al iniciar, el juego lee el archivo `app/configuracion.json`:
```json
{
  "energiaInicial": 100,
  "costos": { "piso": 1, "agua": 3, "lava": 8 },
  "semilla": null,
  "entidades": {
    "danioBasico": 30,
    "danioTrampaEnergia": 25,
    "duracionCongelador": 3,
    "duracionPuente": 15,
    "duracionLava": 10,
    "duracionZapatosAgua": 20,
    "duracionEscudo": 10,
    "duracionSueno": 7,
    "energiaPocion": 100,
    "energiaEspera": 3
  },
  "dificultades": {
    "FACIL":   { "tableros": 1, "pisos": 1, "filas": 25, "columnas": 40, "cofres": 12, "monstruos": 4  },
    "MEDIO":   { "tableros": 1, "pisos": 3, "filas": 15, "columnas": 20, "cofres": 6,  "monstruos": 6  },
    "DIFICIL": { "tableros": 3, "pisos": 3, "filas": 15, "columnas": 20, "cofres": 3,  "monstruos": 10 }
  }
}
```
El bloque `entidades` configura el daño de monstruos y trampas, las duraciones de los efectos en pasos y la energía recuperada al usar una poción o esperar. `energiaEspera` admite cero para desactivar la recuperación por espera.

- Si `"semilla"` es `null`, cada partida genera un laberinto aleatorio distinto. Si se coloca un número entero (ej. `42`), la partida será 100% reproducible.

### 4.3. Controles de Juego y Salida BMP
Durante la partida se ingresan los comandos por consola:
- `w`: Moverse hacia **Arriba**
- `s`: Moverse hacia **Abajo**
- `a`: Moverse hacia **Izquierda**
- `d`: Moverse hacia **Derecha**
- `u`: **Usar** un objeto del inventario
- `e`: **Esperar** (consume un turno sin moverse ni pagar costo de terreno; recupera energía si el héroe no está inmovilizado).
- `g`: **Guardar** la partida actual en JSON
- `q`: **Salir** de la partida

**Recuperación al esperar — extensión del equipo:** para compensar el gasto de energía al recorrer los tableros, agregamos una recuperación configurable de 3 puntos por espera, sin límite máximo. No es una regla exigida por la consigna. Al esperar, primero se ejecutan los eventos vencidos; si el héroe ya no está inmovilizado, recupera energía y después actúan los monstruos. Por eso, esperar no evita ataques y puede terminar en derrota. Si el congelamiento vence al comenzar ese paso, ya puede recuperar energía. Esta regla también permite acumular energía indefinidamente cuando no se recibe daño, aumentando el puntaje final.

Se exporta una imagen del estado inicial o cargado y otra después de cada paso válido, incluidos los movimientos, las esperas y el uso de objetos. Los intentos inválidos no generan un paso nuevo. Los archivos se guardan en la carpeta `salida/` del directorio de ejecución, con nombres como `paso-0000.bmp`, `paso-0001.bmp`, etc. Las imágenes usan el siguiente código de colores:
- **Gris oscuro:** Pared (`#`)
- **Gris claro:** Piso (`.`)
- **Azul:** Agua (`~`)
- **Rojo:** Lava (`^`)
- **Círculo Naranja:** Héroe
- **Círculo Marrón:** Cofre
- **Círculo Magenta:** Monstruo
- **Cuadrado Amarillo:** Salida

#### Ventana gráfica
Si el programa se inicia con la ventana gráfica, el tablero se muestra en una ventana en vez de escribirse en archivos BMP. Las flechas o las teclas W A S D mueven al héroe; Espacio espera; Enter usa un objeto; Retroceso (o Z) guarda la partida; Escape o cerrar la ventana termina la partida. Abajo se ve la energía y el número de paso. Las imágenes del juego están en la carpeta `sprites`: si falta alguna, esa pieza se dibuja con un color. 

### 4.4. Sonido
El juego tiene música de fondo y efectos de sonido, tanto en la consola como en la ventana:

| Qué pasa en la partida | Qué suena |
|---|---|
| El héroe camina sobre piso | `paso.mp3` |
| Entra al agua / a la lava | `agua.mp3` / `lava.mp3` |
| Abre un cofre (también una trampa) | `cofre.mp3` |
| Lo alcanza un monstruo o pierde energía de más | `golpe.mp3` |
| Usa una escalera o un pasillo | `escalera.mp3` |
| Usa un objeto del inventario | `objeto.mp3` |
| Gana / pierde la partida | `victoria.mp3` / `derrota.mp3` |
| Durante toda la partida, en bucle | `musica.mp3` |

- Los archivos están en `app/sonidos/`, al lado de `configuracion.json`.
- Para jugar en silencio se agrega la opción `--sin-sonido` (por ejemplo `--consola --sin-sonido`).
- Si la computadora no tiene audio o falta la carpeta, el juego avisa por consola y sigue en silencio. Si falta un solo archivo, solo ese evento queda mudo.

---

## 5. Manual del Programador

### 5.1. Organización de Paquetes
- `estructuras/`: TDAs genéricos. El juego usa solo los que la API de Java no tiene (`ArbolAVL<T>`, `GrafoConPesos<T>`); el resto de las estructuras se toman de `java.util`. Las propias `Lista<T>`, `Pila<T>`, `Cola<T>`, `ColaDePrioridad<T>` y `TablaHash<K,V>` se conservan con sus tests, pero el juego no las usa.
- `generador/`: Interfaz `GeneradorDeLaberinto`, implementación autocontenida `GeneradorJavaEdition` (backtracking con pila a distancia 2, apertura de bifurcaciones y decoración BFS) y `ValidadorDePlanos` (verificación de las reglas R1 a R11).
- `modelo/`: Clases centrales de la lógica del juego (`Mazmorra`, `MotorDeJuego`, `Mundo`, `Tablero<T>`, `Plano`, `EfectosPlano`, `Heroe`, `Agenda`, `ColocadorDeConexiones`, `RepartidorDeEntidades`, `GrafoDelPlano`, `Ranking`, `ParametrosEntidades` y records de dominio).
- `entidades/`:
  - `monstruos/`: `Monstruo` y sus 5 subclases (`Errante`, `Cazador`, `Fantasma`, `Congelador`, `Dormilon`).
  - `cofres/`: `Cofre`, `CofreDeObjeto` y las 10 subclases de cofres.
  - `objetos/`: `Objeto`, `CatalogoObjetos` y las implementaciones de ítems (`ZapatosDeAgua`, `Daga`, `Escudo`, `Brujula`, `PocionDeEnergia`, `Sueno`).
  - `Catalogo<T>` y `CatalogosEntidades`: registro polimórfico mediante funciones fábrica (`Posicion -> T`).
- `persistencia/`: Lectura de `configuracion.json` (`LectorConfiguracion`), guardado/carga del ranking (`PersistenciaRanking`) y serialización completa de la partida (`PersistenciaMazmorra`, conversores y records `...Guardado`).
- `vista/`: Interfaz `Vista` e implementación `VistaBmp` y `VistaGrafica`
- `sprites`: imagenes en formato `.png`
- `sonido/`: interfaz `Sonido` (un método por evento del juego), `SonidoDelJuego` (suena con los MP3), `SinSonido` (silencio) y `DetectorDeSonidos` (decide qué sonido corresponde comparando la partida antes y después de cada acción).
- `librerias/ReproductorDeSonido`: librería de sonido de la cátedra, copiada sin cambios salvo el paquete. Para leer MP3 necesita la dependencia `mp3spi` declarada en `app/build.gradle`.
- `app/sonidos/`: archivos `.mp3` de los efectos y la música.

### 5.2. Cómo extender el juego con un nuevo Monstruo o Cofre
1. **Crear la subclase:** para un monstruo, extender `Monstruo` o reutilizar una subclase existente e implementar los comportamientos que cambian. Para un cofre con efecto propio, extender `Cofre` e implementar `aplicarEfecto(Heroe, Plano, Agenda)`; si entrega un objeto, extender `CofreDeObjeto` y proporcionar el identificador del objeto.
2. **Definir el identificador y registrar la fábrica:** implementar `getTipo()` con un identificador explícito y estable. Registrar una fábrica con ese mismo identificador en `CatalogosEntidades.monstruos(...)` o `CatalogosEntidades.cofres(...)`, pasando los parámetros que necesite el constructor. Se puede usar una referencia a constructor si coincide con la firma de la fábrica, o una expresión lambda si necesita argumentos adicionales. La persistencia reconstruye la entidad a partir de ese registro.
3. **Crear su test unitario** en `app/src/test/java/entidades/`, cubriendo su comportamiento y los casos inválidos correspondientes.

4. **Ponerle imagen a un tipo nuevo:** copiar un PNG a `app/sprites/` con el nombre exacto de la clase (`NombreDeLaClase.png`). No hay que tocar código: `VistaGrafica` busca ese archivo y, si no lo encuentra, dibuja un círculo de color.

### 5.3. Cómo funciona y cómo extender el sonido
- **Flujo:** al iniciar, `SonidoDelJuego.crear(carpeta)` carga cada efecto una sola vez. Si no hay audio o no existe la carpeta devuelve un `SinSonido`, así el resto del código nunca pregunta si hay sonido. En cada acción del jugador el programa principal hace:
  ```java
  detector.antes(partida);
  partida.moverHeroe(direccion);   // o esperar(), o usarObjeto(id)
  detector.despues(partida);       // suena lo que corresponda
  ```
- **Prioridad:** suena un solo efecto por acción. Primero victoria/derrota, después cofre, escalera, objeto, golpe y por último el terreno (agua, lava o paso). Si la acción no fue válida, no suena nada.
- **Agregar un sonido nuevo:**
  1. Copiar el `.mp3` a `app/sonidos/`.
  2. Agregar su nombre como constante en `SonidoDelJuego` y sumarlo al arreglo `EFECTOS`.
  3. Declarar el método en la interfaz `Sonido` e implementarlo en `SonidoDelJuego`, en `SinSonido` y en el `SonidoDePrueba` de los tests.
  4. Agregar la regla que lo dispara en `DetectorDeSonidos` y un test en `DetectorDeSonidosTest`.
- **Tests:** `DetectorDeSonidosTest` juega partidas chicas con el modelo real y un `SonidoDePrueba` que anota qué se pidió, así se prueba sin parlantes. `SonidoDelJuegoTest` verifica que el sonido nunca rompa el juego (carpeta inexistente, archivos faltantes, sin audio).

### 5.4. Turnos, uso de objetos y duración de efectos

`Mazmorra` mantiene el estado de la partida y delega la ejecución de las reglas en `MotorDeJuego`. Antes de consumir un turno se valida la acción: intentar entrar a una pared, usar un objeto que no está en el inventario o usar una daga sin objetivos no avanza el paso ni modifica la partida.

Al comenzar una acción válida, se avanza la agenda y se ejecutan los eventos vencidos. Después se resuelve la acción del héroe y, si la partida continúa, actúan los monstruos del plano actual. Usar una poción también consume un turno: los monstruos pueden moverse, atacar y volver a su posición inicial durante esa acción, sin que se creen nuevos monstruos.

`Objeto.puedeUsarse` consulta la disponibilidad sin aplicar efectos. Una vez autorizado el uso, se ejecutan los eventos pendientes, se aplica el objeto y se descuenta una unidad del inventario.

Los efectos de zapatos de agua, escudo y sueño incluyen el turno de uso dentro de su duración. Sus usos sucesivos acumulan duración; los eventos de finalización consultan el vencimiento vigente para no cancelar una extensión posterior.

### 5.5. Reparto de entidades y conexiones del mundo

Las cantidades de cofres y monstruos de cada dificultad son totales de la partida, no cantidades por plano. `RepartidorDeEntidades` divide cada total entre la cantidad de planos y distribuye los sobrantes al azar, de modo que las cantidades por plano difieran como máximo en uno. El reparto utiliza una semilla derivada de la configuración para poder reproducirlo.

| Dificultad | Planos | Cofres totales | Monstruos totales |
|---|---|---|---|
| Fácil | 1 | 12 | 4 |
| Medio | 3 | 6 | 6 |
| Difícil | 9 | 3 | 10 |

Cada entidad se elige independientemente del catálogo correspondiente. Por eso pueden repetirse tipos de monstruos o cofres: el reparto equilibra cantidades entre planos, pero no impone una cantidad por tipo.

`ColocadorDeConexiones` une los pisos consecutivos de cada tablero mediante escaleras. En Difícil, además, coloca pasillos bidireccionales entre los tableros 1–2, 2–3 y 3–1, todos en el piso 1, cerrando un ciclo. El mundo tiene seis escaleras y tres pasillos; al finalizar se verifica que la salida sea alcanzable desde la entrada.

### 5.6. Guardado y restauración de partidas

La persistencia conserva el estado de la partida (`EN_CURSO`, `GANADA` o `PERDIDA`), el mundo, el héroe, la agenda, los costos y los parámetros de entidades. Crear un héroe nuevo exige energía positiva, pero `Heroe.restaurar` admite energía cero para reconstruir partidas terminadas. El resultado se restaura desde el estado guardado: llegar a la salida con energía cero puede ser una victoria.

Una partida terminada puede cargarse para visualizarla, pero no permite mover, esperar ni usar objetos. Cargarla no vuelve a solicitar su registro en el ranking.

`energiaEspera` forma parte de los parámetros persistidos. Los archivos anteriores que no incluyen ese campo se cargan con valor cero, por lo que no recuperan energía al esperar.

---

## 6. Participación Individual por Integrante

### 6.1. Lukas — Generación de Laberintos, Validador y Grafos del Plano
- **Clases y tests a cargo:** `GeneradorDeLaberinto`, `GeneradorJavaEdition`, `ValidadorDePlanos`, `GrafoDelPlano`, `GeneradorJavaEditionTest`, `ValidadorDePlanosTest`, `GrafoDelPlanoTest`.
- **Explicación personal:**
  - **`GeneradorJavaEdition`:** Armé el generador usando backtracking con pila a distancia 2 para crear los pasillos conectados, después un paso que abre paredes internas para llegar al mínimo de piso y bifurcaciones, y por último la decoración de `E`, `S` (con BFS en la celda más lejana), monstruos, cofres y agua/lava. También lo dejé en un solo archivo sin imports propios para el intercambio.
  - **`ValidadorDePlanos`:** Implementé los chequeos de las 11 reglas (R1 a R11) sobre el JSON del plano usando recorridos de la grilla y un BFS con `ArrayDeque` usado como cola para validar que sea conexo (R5) y que la salida esté en la celda más lejana (R9).
  - **`GrafoDelPlano`:** Armé el grafo del plano por composición sobre `GrafoConPesos<Posicion>`, cargando las celdas transitables y los costos de entrar a cada vecino (`PISO`, `AGUA`, `LAVA`). Implementé `caminoMinimo` y `costoCaminoMinimo` con Dijkstra (`PriorityQueue` y `HashMap`) y `caminoMasCortoEnPasos` con BFS.
  - **Tests:** Hice los tests de determinismo y 20 semillas por dificultad del generador, los 11 planos inválidos (uno por regla) del validador, y los tests de Dijkstra y BFS del grafo.

### 6.2. Sabrina Araceli Sarmiento — Modelo Base, Reglas del Juego, Agenda y Conexiones
- **Clases y tests a cargo:** `Plano`, `Mundo`, `Heroe`, `Mazmorra`, `Agenda`, `ColocadorDeConexiones`, `Puntaje`, `Ranking`, records del modelo y sus tests unitarios.
- **Explicación personal:**
- **Records del modelo y `Heroe`:** Implementé los records inmutables (`Posicion`, `Ubicacion`, `Conexion`, `EventoProgramado`, `Costo`) para usarlos por valor en estructuras hash, y la clase `Heroe` que administra energía, ubicación, inventario, efectos activos y cofres abiertos sin acoplarse a la vista ni a archivos.
- **`Plano`, `Mundo` y `ColocadorDeConexiones`:** Armé `Plano` con grilla de terrenos, celdas visitadas en tabla hash y entidades; `Mundo` con matriz de acceso $O(1)$ por tablero y piso y verificación de alcanzabilidad mediante BFS sobre el grafo de planos; y `ColocadorDeConexiones` con `Random` determinista para unir pisos y tableros abriendo paredes interiores si hace falta, sin aislar zonas.
- **`Agenda` y `Mazmorra`:** Implementé `Agenda` como una cola de prioridad ordenada por paso de vencimiento y orden de llegada, y `Mazmorra` como estado y punto de acceso a la partida, que delega en `MotorDeJuego` la ejecución de cada paso (eventos vencidos, movimiento o espera del héroe, apertura de cofres, uso de conexiones sin rebote y turno de los monstruos).
- **`Puntaje`, `Ranking` y Tests:** Desarrollé el cálculo de puntaje según la regla 9 y el historial ordenado en `Ranking`, junto con los tests unitarios de todas estas clases (movimientos, costos de terreno, conexiones entre planos, ejecución de eventos y condiciones de victoria y derrota).

### 6.3. Franco — Estructuras de Datos Genéricas y Sonido
- **Clases y tests a cargo:** `Nodo<T>`, `Lista<T>`, `Pila<T>`, `Cola<T>`, `ColaDePrioridad<T>`, `TablaHash<K, V>`, `ArbolAVL<T>`, `GrafoConPesos<T>` y sus tests unitarios. Sonido del juego: paquete `sonido` (`Sonido`, `SinSonido`, `SonidoDelJuego`, `DetectorDeSonidos`), incorporación de `ReproductorDeSonido` y sus tests. Respuestas 1 a 3 del cuestionario.
- **Explicación personal:**
  - **Primeras estructuras (`Nodo`, `Lista`, `Pila`, `Cola`, `TablaHash`, `ColaDePrioridad`):** Las implementé desde cero y genéricas. `Lista`, `Pila` y `Cola` usan nodos enlazados (`Nodo<T>`) y guardan referencias al primero y al último, así apilar, desapilar, encolar y desencolar son $O(1)$. `TablaHash` resuelve colisiones por encadenamiento, con una `Lista` propia en cada posición. `ColaDePrioridad` es un min-heap sobre un arreglo que se redimensiona: insertar y extraer el mínimo cuestan $O(\log n)$.
  - **`ArbolAVL<T>`:** Es un árbol binario de búsqueda genérico (`T extends Comparable<T>`) que se mantiene balanceado. Cada nodo guarda su altura; después de insertar se recalcula el factor de balance (altura izquierda menos altura derecha) y, si queda en $\pm 2$, se aplica la rotación que corresponde a cada uno de los cuatro casos: simple a la derecha (LL), simple a la izquierda (RR), o doble (LR y RL). Así la altura queda en $O(\log n)$ y también la inserción y la búsqueda. Los duplicados no se reinsertan, y `inorden()` devuelve los elementos ordenados. El juego lo usa en `Ranking`: como `EntradaDeRanking` se compara de mayor a menor puntaje, el top 10 son los primeros diez del recorrido inorden.
  - **`GrafoConPesos<T>`:** Es un grafo genérico con listas de adyacencia: cada vértice guarda sus aristas con su peso, y un `HashMap` del dato al vértice permite encontrar cualquier vértice en $O(1)$. Admite aristas dirigidas y no dirigidas, y rechaza los pesos negativos, porque Dijkstra no funciona con ellos. `GrafoDelPlano` lo usa con `Posicion` como vértice y el costo del terreno como peso, para calcular el camino mínimo hasta la salida.
  - **Tests:** Hice un test por cada caso de rotación del AVL, tests que insertan en orden creciente y decreciente para verificar que la altura siga siendo logarítmica, y un test con muchos valores aleatorios que comprueba que el árbol siga cumpliendo las propiedades de AVL. En el grafo probé aristas dirigidas y no dirigidas, la actualización de pesos, los casos inválidos y una grilla de $10 \times 10$ con `Posicion`.
  - **Sonido:** Incorporé la librería de sonido de la cátedra y armé el paquete `sonido` siguiendo el mismo patrón que `Vista`: una interfaz con los eventos del juego y dos implementaciones, una real y una silenciosa. Para no modificar el modelo, `DetectorDeSonidos` compara la partida antes y después de cada acción y elige el sonido. La integración en `MainV4`, `Controlador` y `VentanaJuego` se limita a crear el sonido, envolver las acciones y cerrarlo al salir.

### 6.4. Sofía Toledo — Monstruos, Cofres, Objetos y Catálogo Polimórfico
- **Clases y tests a cargo:** `Monstruo` (y sus 5 subclases), `Cofre` y `CofreDeObjeto` (y sus 10 subclases), `Objeto` (y sus implementaciones), `Catalogo<T>`, `CatalogosEntidades` y sus tests unitarios.
- **Explicación personal:**
  - **Monstruos:** Implementé los cinco tipos a partir del método plantilla `Monstruo.actuar`, que concentra las verificaciones y delega el movimiento y el efecto al alcanzar al héroe. Reutilicé el movimiento de `Errante` en `Congelador` y la persecución de `Cazador` en `Dormilon`. El Dormilón programa su despertar para el paso siguiente y conserva su estado despierto después de atacar.
  - **Cofres:** Organicé la apertura común en `Cofre.abrir`, dejando el efecto particular en cada subclase. Incorporé `CofreDeObjeto` para evitar repetir la entrega de objetos al inventario. Todos los cofres, incluidas las trampas, cuentan como una apertura para el puntaje y se retiran del plano.
  - **Objetos y efectos:** Separé la obtención de un objeto de su uso y la consulta de disponibilidad de la aplicación del efecto. La daga elimina un único monstruo ortogonalmente adyacente, elegido al azar si hay varios; si no hay objetivos, no consume objeto ni turno. Revisé el orden entre eventos y uso de objetos, el cómputo del turno de uso y la acumulación de las duraciones de zapatos, escudo y sueño.
  - **Catálogos y persistencia:** Utilicé catálogos de fábricas e identificadores explícitos mediante `getTipo()` para crear y reconstruir entidades sin depender de sus nombres de clase. La vista consulta `estaDormido()` sin interpretar el estado serializado del monstruo.
  - **Integración:** Participé en las correcciones del reparto de entidades entre planos, el cierre del ciclo de tableros en Difícil, la restauración de héroes con energía cero y la generación de BMP después de usar objetos. También incorporé la recuperación configurable al esperar, sin recuperación mientras el héroe permanece inmovilizado, como extensión acordada por el equipo.
  - **Pruebas:** Trabajé con pruebas de comportamientos de monstruos, apertura de cofres, uso válido e inválido de objetos, vencimiento de efectos e integración con el motor y la persistencia.

### 6.5. Sofía Rial — Persistencia en JSON y Vista BMP
- **Clases y tests a cargo:** `LectorConfiguracion`, `PersistenciaRanking`, records `...Guardado`, conversores de persistencia, `Vista`, `VistaBmp`,`VistaGrafica`, sprites y sus tests unitarios.
- **Explicación personal:**
     - **`LectorConfiguracion:`** Lee `configuracion.json` con Gson y devuelve un record `Configuracion` con la energía inicial, los costos de terreno, la semilla y los parámetros de cada dificultad.
     - **`PersistenciaRanking:`** Armé el ranking sobre el AVL construido. `EntradaDeRanking` es un record con nombre, puntaje, dificultad y fecha, y su `compareTo` ordena de mayor a menor puntaje y desempata por nombre, fecha y dificultad ya que el AVL descarta lo que compara como igual, y dos partidas distintas no pueden confundirse con una sola.`Ranking` guarda las entradas en el AVL y permite agregar una entrada, pedir el top 10 y pedir todas las entradas ordenadas. `PersistenciaRanking` lee y escribe `ranking.json` y arma un `Ranking` a partir del archivo; si el archivo no existe o está vacío, el resultado es un ranking vacío.
     - **``Guardado de partida:``** Cada elemento del juego se copia a un record `...Guardado` en `persistencia`, ya que el modelo no puede conocer JSON y porque Gson no sabe qué clase concreta crear al leer un `Monstruo` o un `Cofre`. Para cada pieza escribí un conversor con dos operaciones, de objeto a record y de record a objeto, y los catálogos recrean los monstruos y cofres a partir del nombre de su tipo, así que el guardado no conoce ningún tipo concreto. `PersistenciaMazmorra` convierte la `MazmorraGuardada`, que contiene a todas las demás, a texto con Gson y la escribe en `partida.json`, y hace lo inverso al retomar.
     - **``Vista, VistaBmp y VistaGrafica:``** La interfaz está estructurada con tres operaciones: mostrar el plano, leer una tecla y cerrar el juego. `VistaBmp` escribe un BMP por paso en `salida/`, con un color por tipo de terreno, la salida marcada, círculos para el héroe, los monstruos y los cofres, y una barra de energía hecha con rectángulos en la parte inferior de la imagen, proporcional a la energía máxima.
     `VistaGrafica` implementa la misma interfaz con `JuegoVisual`. Traduce el plano a una grilla de símbolos y cada entidad a un personaje de la ventana y las flechas del teclado a las teclas que entiende el juego y conecta dichas entidades con sus correspondientes "sprites"
     - **``Tests:``** Hay un test por cada conversor, de ranking y de la vista (el de la vista comprueba el tamaño de la imagen y el largo de la barra de energía).
     - **``Sprites:``** Dibujé los sprites en Krita y Paint sobre un lienzo de 64 × 64 tomando como referencia las dimensiones y los conceptos de la librería de imágenes de la cátedra. Están en `app/sprites/` y `VistaGrafica` los usa; el nombre de cada archivo es el nombre de la clase de la entidad o el del terreno. Existen algunas variantes animadas pero no están implementadas.


### 6.6. Santiago Nuñez — Integración General, Programa Principal y Pruebas E2E
- **Clases y tests a cargo:** Clase principal (`Main`/`App`), armado de partida desde configuración, integración de consola con modelo/vista/persistencia y pruebas de punta a punta.
- **Explicación personal:**
  - `MainV4`: **Punto de entrada**
  
    Si se ejecuta sin `--consola`, delega el modo gráfico a `VentanaJuego.mostrar(args)`.
    Si se ejecuta con `--consola`, carga configuracion.json, arma catálogos, carga/crea partida, genera el mundo y corre el loop de consola.
    En consola usa `VistaBmp` maneja comandos, guardado, puntaje y ranking.
   - `VentanaJuego`:
    Crea y conecta `Controlador`, `Visual`  y `VistaBmp`.
    Configura teclas/botones para mover, esperar, usar objeto, guardar, cargar, ayuda, etc.
    Al terminar la partida guarda, pide nombre para el ranking y muestra el resultado.
   - `Controlador`:
    Mantiene la `Mazmorra`, rutas de config/partida/ranking y el mensaje de estado.
    ***Ejecuta acciones***: nueva partida, cargar, guardar, mover, esperar, usar objeto, ruta Dijkstra, inventario.
    Genera la partida, calcula puntaje y registra el ranking.
   - `Visual`: **JPanel que implementa Vista**
    
     Es el componente gráfico donde se dibuja la partida en la ventana.
    Guarda el estado actual (plano, heroe, paso, spriteHeroe) y en paintComponent, delega el dibujo real a `VistaSprites.pintarEn(...)`.
    `mostrarPartida(...)` actualiza estado y llama repaint().
  - `VistaSprites`: **Motor de render con sprites**
  
    Dibuja terreno, marcas (entrada/salida/conexiones), cofres, monstruos, héroe y barra de energía sobre un Graphics2D.
    Resuelve sprites desde app/Sprites, si falta un sprite, usa formas/colores de respaldo.
    También puede exportar imágenes por paso (bmp/png) en salida/.
    