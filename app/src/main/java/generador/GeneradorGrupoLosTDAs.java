package generador;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Generador autónomo de laberintos en archivo único.
 */
public class GeneradorGrupoLosTDAs implements GeneradorDeLaberinto {

    /** Record privado interno para coordenadas. */
    private record PosCoord(int fila, int columna) {}

    /** Record privado interno para empaquetar el resultado de la decoración. */
    private record ResultadoDecoracion(PosCoord entrada, PosCoord salida, char[][] grillaDecorada) {}

    /**
     * Genera un plano de laberinto a partir del JSON de entrada.
     *
     * Precondición: parametrosJson es un JSON válido.
     * Postcondición: retorna un JSON estructurado con el plano.
     *
     * @param parametrosJson texto JSON con parámetros
     * @return texto JSON con la salida estructurada
     * @throws IllegalArgumentException si la entrada es inválida o faltan campos
     */
    @Override
    public String generar(String parametrosJson) {
        // Valida texto JSON nulo o vacío
        if (parametrosJson == null || parametrosJson.trim().isEmpty()) {
            throw new IllegalArgumentException("El JSON de parámetros no puede ser nulo o vacío.");
        }

        // Instancia Gson
        Gson gson = new Gson();
        // Deserializa el JSON
        JsonObject entrada = gson.fromJson(parametrosJson, JsonObject.class);

        // Valida restricciones del JSON
        validarCamposYRestricciones(entrada);

        // Lee filas
        int filas = entrada.get("filas").getAsInt();
        // Lee columnas
        int columnas = entrada.get("columnas").getAsInt();
        // Lee semilla
        long semilla = entrada.get("semilla").getAsLong();
        // Lee cofres
        int cantCofres = entrada.get("cofres").getAsInt();
        // Lee monstruos
        int cantMonstruos = entrada.get("monstruos").getAsInt();
        // Lee indicador de salida
        boolean conSalida = entrada.get("conSalida").getAsBoolean();

        // Inicializa Random con semilla
        Random random = new Random(semilla);
        // Inicializa grilla con paredes
        char[][] grilla = inicializarGrillaParedes(filas, columnas);

        // Ejecuta backtracking
        ejecutarBacktracking(grilla, filas, columnas, random);
        // Agrega bifurcaciones
        agregarBifurcaciones(grilla, filas, columnas, random);

        // Decora el laberinto
        ResultadoDecoracion dec = decorarLaberinto(grilla, filas, columnas, cantCofres, cantMonstruos, conSalida, random);

        // Construye y retorna respuesta JSON
        return construirRespuestaJson(gson, entrada, dec, filas, columnas, conSalida);
    }

    /**
     * Valida campos obligatorios, versión exacta, dificultad válida y dimensiones.
     *
     * Precondición: entrada no es nulo.
     * Postcondición: lanza excepción si hay campos faltantes, versión distinta de 1 o dificultad errónea.
     *
     * @param entrada objeto JsonObject con configuración
     * @throws IllegalArgumentException si falta algún campo o hay error de rango
     */
    private void validarCamposYRestricciones(JsonObject entrada) {
        // Valida campos obligatorios faltantes incluyendo version y dificultad
        if (entrada == null || !entrada.has("version") || !entrada.has("dificultad") || !entrada.has("filas") || !entrada.has("columnas") || !entrada.has("semilla")
                || !entrada.has("cofres") || !entrada.has("monstruos") || !entrada.has("conSalida")) {
            throw new IllegalArgumentException("Faltan campos obligatorios en el JSON de entrada.");
        }
        
        // Valida que la versión sea exactamente 1
        int version = entrada.get("version").getAsInt();
        if (version != 1) {
            throw new IllegalArgumentException("La versión del generador debe ser 1.");
        }

        // Valida que la dificultad pertenezca exclusivamente al conjunto permitido
        String dificultad = entrada.get("dificultad").getAsString();
        if (!dificultad.equals("FACIL") && !dificultad.equals("MEDIO") && !dificultad.equals("DIFICIL")) {
            throw new IllegalArgumentException("Dificultad inválida. Debe ser FACIL, MEDIO o DIFICIL.");
        }

        int filas = entrada.get("filas").getAsInt();
        int columnas = entrada.get("columnas").getAsInt();
        int cofres = entrada.get("cofres").getAsInt();
        int monstruos = entrada.get("monstruos").getAsInt();

        // Valida tamaño mínimo de 5x5
        if (filas < 5 || columnas < 5) {
            throw new IllegalArgumentException("Las dimensiones de filas y columnas deben ser al menos 5.");
        }
        
        // Valida cantidades no negativas
        if (cofres < 0 || monstruos < 0) {
            throw new IllegalArgumentException("La cantidad de cofres o monstruos no puede ser negativa.");
        }
        
        int celdasDisponibles = ((filas - 2) * (columnas - 2));
        // Valida espacio físico suficiente
        if ((cofres + monstruos + 2) > celdasDisponibles) {
            throw new IllegalArgumentException("Hay más cofres y monstruos de los que entran en el plano.");
        }
    }

    /**
     * Inicializa una matriz bidimensional llena de paredes.
     *
     * Precondición: filas y columnas >= 5.
     * Postcondición: retorna una matriz llena de '#'.
     *
     * @param filas número de filas
     * @param columnas número de columnas
     * @return matriz de paredes
     * @throws IllegalArgumentException si las dimensiones son menores a 5
     */
    private char[][] inicializarGrillaParedes(int filas, int columnas) {
        // Valida dimensiones mínimas
        if (filas < 5 || columnas < 5) {
            throw new IllegalArgumentException("Dimensiones inválidas para inicializar la grilla.");
        }
        
        // Instancia matriz
        char[][] grilla = new char[filas][columnas];
        // Calcula total de celdas
        int totalCeldas = filas * columnas;
        
        // Recorre con un único bucle lineal
        for (int i = 0; i < totalCeldas; i++) {
            // Calcula fila con división
            int f = i / columnas;
            // Calcula columna con módulo
            int c = i % columnas;
            // Coloca pared
            grilla[f][c] = '#';
        }
        
        // Retorna grilla
        return grilla;
    }

    /**
     * Ejecuta el algoritmo de backtracking iterativo utilizando ArrayDeque.
     *
     * Precondición: grilla inicializada, random no es null.
     * Postcondición: modifica la matriz abriendo pasajes de piso.
     *
     * @param grilla matriz de caracteres
     * @param filas número de filas
     * @param columnas número de columnas
     * @param random instancia de Random
     * @throws IllegalArgumentException si la grilla o el random son nulos
     */
    private void ejecutarBacktracking(char[][] grilla, int filas, int columnas, Random random) {
        // Valida argumentos nulos
        if (grilla == null || random == null) {
            throw new IllegalArgumentException("La grilla y el random no pueden ser nulos.");
        }

        // Instancia pila explícita
        ArrayDeque<PosCoord> pila = new ArrayDeque<>();
        // Define celda inicial
        PosCoord inicial = new PosCoord(1, 1);
        // Marca inicio como piso
        grilla[1][1] = '.';
        // Apila inicio
        pila.push(inicial);

        // Itera con pila
        while (!pila.isEmpty()) {
            // Obtiene celda actual
            PosCoord actual = pila.peek();
            // Busca vecinos no visitados
            List<PosCoord> vecinos = obtenerVecinosNoVisitados(grilla, actual, filas, columnas);

            // Si hay vecinos libres
            if (!vecinos.isEmpty()) {
                // Mezcla aleatoriamente vecinos
                Collections.shuffle(vecinos, random);
                // Selecciona primer vecino
                PosCoord elegido = vecinos.get(0);

                // Calcula pared intermedia
                int pFila = (actual.fila() + elegido.fila()) / 2;
                int pCol = (actual.columna() + elegido.columna()) / 2;
                // Rompe pared intermedia
                grilla[pFila][pCol] = '.';
                // Convierte vecino en piso
                grilla[elegido.fila()][elegido.columna()] = '.';

                // Apila vecino elegido
                pila.push(elegido);
            } else {
                // Desapila por retroceso
                pila.pop();
            }
        }
    }

    /**
     * Obtiene los vecinos a distancia 2 que son paredes.
     *
     * Precondición: grilla y p no son null.
     * Postcondición: retorna lista de coordenadas vecinas válidas.
     *
     * @param grilla matriz de caracteres
     * @param p coordenada actual
     * @param filas número de filas
     * @param columnas número de columnas
     * @return lista de vecinos
     * @throws IllegalArgumentException si grilla o p son nulos
     */
    private List<PosCoord> obtenerVecinosNoVisitados(char[][] grilla, PosCoord p, int filas, int columnas) {
        // Valida argumentos nulos
        if (grilla == null || p == null) {
            throw new IllegalArgumentException("La grilla y la coordenada no pueden ser nulas.");
        }
        
        // Crea lista de vecinos
        List<PosCoord> lista = new ArrayList<>();
        // Desplazamientos fila
        int[] dFila = {-2, 2, 0, 0};
        // Desplazamientos columna
        int[] dCol = {0, 0, -2, 2};

        // Recorre direcciones
        for (int i = 0; i < 4; i++) {
            // Calcula fila vecina
            int nF = p.fila() + dFila[i];
            // Calcula columna vecina
            int nC = p.columna() + dCol[i];
            
            // Verifica límites internos
            if (nF > 0 && nF < filas - 1 && nC > 0 && nC < columnas - 1) {
                // Si es pared, agrega a lista
                if (grilla[nF][nC] == '#') {
                    lista.add(new PosCoord(nF, nC));
                }
            }
        }
        
        // Retorna lista
        return lista;
    }

    /**
     * Abre paredes al azar para asegurar bifurcaciones.
     *
     * Precondición: grilla y random no son null.
     * Postcondición: transforma algunas paredes interiores en pisos.
     *
     * @param grilla matriz de caracteres
     * @param filas número de filas
     * @param columnas número de columnas
     * @param random instancia de Random
     * @throws IllegalArgumentException si grilla o random son nulos
     */
    private void agregarBifurcaciones(char[][] grilla, int filas, int columnas, Random random) {
        // Valida argumentos nulos
        if (grilla == null || random == null) {
            throw new IllegalArgumentException("La grilla y el random no pueden ser nulos.");
        }
        
        // Calcula total de celdas
        int totalCeldas = filas * columnas;
        
        // Recorre con bucle lineal único
        for (int i = 0; i < totalCeldas; i++) {
            // Calcula fila actual
            int f = i / columnas;
            // Calcula columna actual
            int c = i % columnas;
            
            // Omite los bordes exteriores
            if (f > 0 && f < filas - 1 && c > 0 && c < columnas - 1) {
                // Si es pared
                if (grilla[f][c] == '#') {
                    int cuenta = 0;
                    // Cuenta superior
                    if (grilla[f - 1][c] == '.') cuenta++;
                    // Cuenta inferior
                    if (grilla[f + 1][c] == '.') cuenta++;
                    // Cuenta izquierda
                    if (grilla[f][c - 1] == '.') cuenta++;
                    // Cuenta derecha
                    if (grilla[f][c + 1] == '.') cuenta++;

                    // Abre pared por probabilidad y vecinos
                    if (cuenta >= 2 && random.nextDouble() < 0.15) {
                        grilla[f][c] = '.';
                    }
                }
            }
        }
    }

    /**
     * Ubica entrada, salida, cofres y monstruos.
     *
     * Precondición: grillaBase y random no son null.
     * Postcondición: retorna ResultadoDecoracion con las entidades colocadas.
     *
     * @param grillaBase matriz base
     * @param filas número de filas
     * @param columnas número de columnas
     * @param cantCofres cantidad de cofres
     * @param cantMonstruos cantidad de monstruos
     * @param conSalida indicador de salida
     * @param random instancia de Random
     * @return ResultadoDecoracion
     * @throws IllegalArgumentException si no hay espacio suficiente
     */
    private ResultadoDecoracion decorarLaberinto(char[][] grillaBase, int filas, int columnas, 
                                                 int cantCofres, int cantMonstruos, boolean conSalida, Random random) {
        // Lista de pisos libres
        List<PosCoord> pisosLibres = new ArrayList<>();
        // Total de celdas
        int totalCeldas = filas * columnas;
        
        // Recolecta pisos con bucle lineal único
        for (int i = 0; i < totalCeldas; i++) {
            int f = i / columnas;
            int c = i % columnas;
            if (f > 0 && f < filas - 1 && c > 0 && c < columnas - 1) {
                if (grillaBase[f][c] == '.') {
                    pisosLibres.add(new PosCoord(f, c));
                }
            }
        }

        // Requeridos totales
        int requeridos = cantCofres + cantMonstruos + (conSalida ? 2 : 1);
        // Valida espacio
        if (pisosLibres.size() < requeridos) {
            throw new IllegalArgumentException("Hay más cofres y monstruos de los que entran en el plano.");
        }

        // Mezcla pisos libres
        Collections.shuffle(pisosLibres, random);
        
        // Crea grilla final
        char[][] grilla = new char[filas][columnas];
        // Copia grilla base
        for (int i = 0; i < filas; i++) {
            System.arraycopy(grillaBase[i], 0, grilla[i], 0, columnas);
        }

        // Asigna entrada
        PosCoord entradaPos = pisosLibres.remove(0);
        grilla[entradaPos.fila()][entradaPos.columna()] = 'E';

        PosCoord salidaPos = null;
        // Asigna salida si corresponde
        if (conSalida) {
            salidaPos = encontrarCeldaMasLejana(grilla, entradaPos, filas, columnas);
            grilla[salidaPos.fila()][salidaPos.columna()] = 'S';
            pisosLibres.remove(salidaPos);
        }

        // Asigna cofres
        for (int i = 0; i < cantCofres; i++) {
            PosCoord p = pisosLibres.remove(0);
            grilla[p.fila()][p.columna()] = 'C';
        }

        // Asigna monstruos estrictamente respetando R11
        for (int i = 0; i < cantMonstruos; i++) {
            PosCoord p = null;
            for (int j = 0; j < pisosLibres.size(); j++) {
                PosCoord candidato = pisosLibres.get(j);
                int dist = Math.abs(candidato.fila() - entradaPos.fila()) + Math.abs(candidato.columna() - entradaPos.columna());
                if (dist >= 3) {
                    p = pisosLibres.remove(j);
                    break;
                }
            }
            // Si no encuentra a distancia >= 3, lanza excepción estricta para cumplir R11
            if (p == null) {
                throw new IllegalArgumentException("R11: No hay espacio suficiente para ubicar monstruos a distancia >= 3.");
            }
            grilla[p.fila()][p.columna()] = 'M';
        }

        // Coloca agua (~) y lava (^) en hasta un 15% de los pisos libres restantes
        for (int i = 0; i < pisosLibres.size(); i++) {
            if (random.nextDouble() < 0.15) {
                PosCoord p = pisosLibres.get(i);
                // Alterna entre agua y lava según aleatoriedad
                grilla[p.fila()][p.columna()] = random.nextBoolean() ? '~' : '^';
            }
        }

        // Retorna decoración
        return new ResultadoDecoracion(entradaPos, salidaPos, grilla);
    }

    /**
     * Encuentra la celda más lejana mediante un recorrido BFS por el laberinto.
     *
     * Precondición: grilla e inicio no son null.
     * Postcondición: retorna la coordenada alcanzable a mayor distancia caminando.
     *
     * @param grilla matriz de caracteres
     * @param inicio celda de inicio
     * @param filas número de filas
     * @param columnas número de columnas
     * @return coordenada más lejana por BFS
     * @throws IllegalArgumentException si grilla o inicio son nulos
     */
    private PosCoord encontrarCeldaMasLejana(char[][] grilla, PosCoord inicio, int filas, int columnas) {
        // Valida argumentos nulos
        if (grilla == null || inicio == null) {
            throw new IllegalArgumentException("La grilla y el inicio no pueden ser nulos.");
        }
        
        // Cola para el BFS
        ArrayDeque<PosCoord> cola = new ArrayDeque<>();
        // Matriz de visitados
        boolean[][] visitado = new boolean[filas][columnas];
        PosCoord masLejana = inicio;

        // Encola inicio
        cola.addLast(inicio);
        visitado[inicio.fila()][inicio.columna()] = true;

        // Direcciones de movimiento
        int[] dFila = {-1, 1, 0, 0};
        int[] dCol = {0, 0, -1, 1};

        // Procesa cola BFS
        while (!cola.isEmpty()) {
            PosCoord actual = cola.pollFirst();
            masLejana = actual;

            // Recorre vecinos
            for (int i = 0; i < 4; i++) {
                int nF = actual.fila() + dFila[i];
                int nC = actual.columna() + dCol[i];
                
                // Verifica límites
                if (nF >= 0 && nF < filas && nC >= 0 && nC < columnas) {
                    // Si no visitado y no es pared
                    if (!visitado[nF][nC] && grilla[nF][nC] != '#') {
                        visitado[nF][nC] = true;
                        cola.addLast(new PosCoord(nF, nC));
                    }
                }
            }
        }
        
        // Retorna la celda más lejana hallada por BFS
        return masLejana;
    }
    
    /**
     * Construye el JSON de respuesta final serializando explícitamente los valores nulos.
     *
     * Precondición: gson, entrada, dec no son null.
     * Postcondición: retorna cadena JSON formateada con "salida": null cuando corresponda.
     *
     * @param gson instancia Gson base
     * @param entrada JsonObject de entrada
     * @param dec resultado de decoración
     * @param filas número de filas
     * @param columnas número de columnas
     * @param conSalida indicador de salida
     * @return cadena JSON
     * @throws IllegalArgumentException si argumentos son nulos
     */
    private String construirRespuestaJson(Gson gson, JsonObject entrada, ResultadoDecoracion dec, 
                                        int filas, int columnas, boolean conSalida) {
        // Valida nulos
        if (gson == null || entrada == null || dec == null) {
            throw new IllegalArgumentException("Los objetos para armar el JSON no pueden ser nulos.");
        }
        
        // Crea Gson configurado para conservar los campos nulos ("salida": null)
        Gson gsonConNulos = new GsonBuilder().serializeNulls().create();

        // Objeto JSON salida
        JsonObject salidaJson = new JsonObject();
        salidaJson.addProperty("version", 1);
        salidaJson.addProperty("generador", "Grupo Los TDAs");
        salidaJson.add("parametros", entrada);

        // Entrada base 1
        JsonObject objEntrada = new JsonObject();
        objEntrada.addProperty("fila", dec.entrada().fila() + 1);
        objEntrada.addProperty("columna", dec.entrada().columna() + 1);
        salidaJson.add("entrada", objEntrada);

        // Salida base 1 o null explícito requerido por el contrato
        if (conSalida && dec.salida() != null) {
            JsonObject objSalida = new JsonObject();
            objSalida.addProperty("fila", dec.salida().fila() + 1);
            objSalida.addProperty("columna", dec.salida().columna() + 1);
            salidaJson.add("salida", objSalida);
        } else {
            salidaJson.add("salida", null);
        }

        // Arreglo plano
        JsonArray arrPlano = new JsonArray();
        for (int f = 0; f < filas; f++) {
            arrPlano.add(new String(dec.grillaDecorada()[f]));
        }
        salidaJson.add("plano", arrPlano);

        // Retorna JSON string serializando los nulos correctamente
        return gsonConNulos.toJson(salidaJson);
    }

    /**
     * Retorna los tres JSON de ejemplo obligatorios generados con semilla 1,
     * utilizando los tamaños y proporciones exactos de configuracion.json
     * (Fácil 25×40 con 12 cofres y 4 monstruos, Medio 15×20 con 2 cofres y 2 monstruos,
     * Difícil 15×20 con 3 cofres y 10 monstruos).
     *
     * Precondición: ninguna.
     * Postcondición: retorna un arreglo con los 3 JSON de ejemplo para el intercambio.
     *
     * @return arreglo de cadenas JSON de ejemplo
     */
    public String[] obtenerJsonEjemplos() {
        // FACIL: 25 filas por 40 columnas, semilla 1, 12 cofres y 4 monstruos
        String facil = "{\"version\":1,\"dificultad\":\"FACIL\",\"filas\":25,\"columnas\":40,\"semilla\":1,\"cofres\":12,\"monstruos\":4,\"conSalida\":true}";
        // MEDIO: 15 filas por 20 columnas, semilla 1, 2 cofres y 2 monstruos
        String medio = "{\"version\":1,\"dificultad\":\"MEDIO\",\"filas\":15,\"columnas\":20,\"semilla\":1,\"cofres\":2,\"monstruos\":2,\"conSalida\":true}";
        // DIFICIL: 15 filas por 20 columnas, semilla 1, 3 cofres y 10 monstruos
        String dificil = "{\"version\":1,\"dificultad\":\"DIFICIL\",\"filas\":15,\"columnas\":20,\"semilla\":1,\"cofres\":3,\"monstruos\":10,\"conSalida\":true}";
        
        // Retorna el arreglo con los tres JSON requeridos
        return new String[] { generar(facil), generar(medio), generar(dificil) };
    }
}