package Principal;

import com.google.gson.Gson;

import entidades.Catalogo;
import entidades.CatalogosEntidades;
import entidades.cofres.Cofre;
import entidades.monstruos.Monstruo;
import entidades.objetos.CatalogoObjetos;
import generador.GeneradorDeLaberinto;
import generador.GeneradorJavaEdition;
import generador.ValidadorDePlanos;
import modelo.*;
import persistencia.ConversorMazmorra;
import persistencia.LectorConfiguracion;
import persistencia.MazmorraGuardada;
import persistencia.PersistenciaMazmorra;
import persistencia.PersistenciaRanking;
import sonido.DetectorDeSonidos;
import sonido.SinSonido;
import sonido.Sonido;
import sonido.SonidoDelJuego;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Random;


public class Controlador {

    static final String CONFIG_POR_DEFECTO = "configuracion.json";
    static final String CONFIG_ALTERNATIVO = "Configuracion.json";
    static final String RANKING_POR_DEFECTO = "ranking.json";
    static final String PARTIDA_POR_DEFECTO = "partida.json";
    /** Carpeta de los sonidos, al lado de configuracion.json. */
    static final String SONIDOS_POR_DEFECTO = "sonidos";
    private static final int VERSION_GENERADOR = 1;
    private static final int INTENTOS_DE_GENERACION = 8;

    private record ParametrosGenerador(int version, String dificultad, int filas, int columnas,
                                       Long semilla, int cofres, int monstruos, boolean conSalida) {
    }

    /** Solo lo que nos interesa del JSON que devuelve el generador. */
    private record PlanoGenerado(Posicion entrada, Posicion salida, String[] plano) {
    }

    private final String rutaRanking;
    private final String rutaPartida;
    private final Configuracion config;
    private final Random azar;
    private final Catalogo<Monstruo> catalogoMonstruos;
    private final Catalogo<Cofre> catalogoCofres;
    private final CatalogoObjetos objetos;
    private final Sonido sonido;
    private final DetectorDeSonidos detector;

    private Mazmorra partida;
    private Costo costos;
    private String mensaje = "Elegi una dificultad para empezar.";

    public Controlador(String[] args) {
        String rutaConfig = rutaConfiguracion(args);
        this.rutaRanking = rutaEn(rutaConfig, RANKING_POR_DEFECTO);
        this.rutaPartida = rutaEn(rutaConfig, PARTIDA_POR_DEFECTO);
        this.config = LectorConfiguracion.cargarConfiguracion(rutaConfig);
        this.azar = config.semilla() == null ? new Random() : new Random(config.semilla());
        this.catalogoMonstruos =
                CatalogosEntidades.monstruos(config.costos(), config.entidades(), azar);
        this.catalogoCofres = CatalogosEntidades.cofres(config.entidades());
        this.objetos = CatalogosEntidades.objetos(config.entidades(), azar);
        // Sonido: con --sin-sonido se juega en silencio
        this.sonido = List.of(args).contains("--sin-sonido") ? new SinSonido()
                : SonidoDelJuego.crear(Path.of(rutaEn(rutaConfig, SONIDOS_POR_DEFECTO)));
        this.detector = new DetectorDeSonidos(sonido);
    }

    /** Detiene la música y libera el audio. Se llama al cerrar la ventana. */
    public void cerrarSonido() {
        sonido.close();
    }

    // ---------- Estado ----------

    public boolean hayPartidaGuardada() {
        return Files.isRegularFile(Path.of(rutaPartida));
    }

    public boolean estaTerminada() {
        return partida != null && partida.estaTerminada();
    }

    public Mazmorra getPartida() {
        return partida;
    }

    public Costo getCostos() {
        return costos;
    }

    public String getMensaje() {
        return mensaje;
    }

    public String getRutaPartida() {
        return rutaPartida;
    }

    public String getRutaRanking() {
        return rutaRanking;
    }

    /** Energia inicial leida de configuracion.json, para la barra de VistaBmp. */
    public int getEnergiaInicial() {
        return config.energiaInicial();
    }

    public Puntaje getPuntaje() {
        return partida == null ? null : partida.calcularPuntaje();
    }

    // ---------- Acciones ----------

    public void nuevaPartida(Dificultad dificultad) {
        try {
            partida = crearPartida(dificultad);
            costos = config.costos();
            sonido.iniciarMusica();
            mensaje = "Partida nueva — Dificultad: " + dificultad
                    + "\nObjetivo: llegá a la salida antes de quedarte sin energía."
                    + "\nControles: Flechas o W/A/S/D para moverte.";
        } catch (RuntimeException e) {
            partida = null;
            mensaje = "No se pudo generar la mazmorra: " + e.getMessage();
        }
    }

    public boolean cargarPartida() {
        try {
            MazmorraGuardada datos = PersistenciaMazmorra.cargar(rutaPartida);
            partida = ConversorMazmorra.aMazmorra(datos, azar);
            costos = partida.getCosto();
            sonido.iniciarMusica();
            mensaje = "Partida cargada en el paso " + partida.getAgenda().getPasoActual() + ".";
            return true;
        } catch (RuntimeException e) {
            mensaje = "No se pudo cargar la partida: " + e.getMessage();
            if (partida.estaTerminada()) {
                mensaje += " Partida finalizada. " + resultado();
            }
            return false;
        }
    }

    public void mover(Direccion direccion) {
        if (partida == null) {
            mensaje = "Primero empezá una partida.";
            return;
        }
        if (partida.estaTerminada()) {
            mensaje = "La partida ya terminó. " + resultado();
            return;
        }

        Heroe heroe = partida.getHeroe();
        if (heroe.tieneEfecto(EfectoHeroe.INMOVILIZADO)) {
            Integer fin = heroe.vencimientoDe(EfectoHeroe.INMOVILIZADO);
            String hastaTexto = fin != null ? " (termina en el paso " + fin + ")" : "";
            mensaje = "¡Estás congelado" + hastaTexto + "! No podés moverte este turno. Apretá E para pasar el turno.";
            return;
        }

        Ubicacion ubicacionAntes = heroe.getUbicacion();
        Posicion actual = ubicacionAntes.posicion();
        Posicion destino = new Posicion(
                actual.fila() + direccion.getDeltaFila(),
                actual.columna() + direccion.getDeltaColumna());
        Plano planoAntes = partida.planoActual();
        Terreno terrenoDestino = planoAntes.estaDentro(destino) ? planoAntes.terrenoEn(destino) : Terreno.PARED;
        Cofre cofreEnDestino = planoAntes.estaDentro(destino) ? planoAntes.cofreEn(destino) : null;

        int energiaAntes = heroe.getEnergia();
        Map<String, Integer> inventarioAntes = heroe.getInventario();
        int efectosAntes = heroe.getListaEfectos().size();

        detector.antes(partida);
        boolean movido = partida.moverHeroe(direccion);
        detector.despues(partida);

        if (!movido) {
            mensaje = "No podés ir para ahí (hay una pared).";
            return;
        }

        StringBuilder detalle = new StringBuilder();
        int costoTerreno = partida.costoDe(terrenoDestino);
        switch (terrenoDestino) {
            case LAVA -> detalle.append("Pisaste lava (-").append(costoTerreno).append(" de energía).");
            case AGUA -> detalle.append("Cruzaste agua (-").append(costoTerreno).append(" de energía).");
            default -> detalle.append("Te moviste (-").append(costoTerreno).append(" de energía).");
        }

        int diferenciaTotal = energiaAntes - heroe.getEnergia();
        int energiaExtraPerdida = diferenciaTotal - costoTerreno;

        // Revisar si se obtuvo algún objeto nuevo del cofre
        String objetoObtenido = null;
        for (Map.Entry<String, Integer> entry : heroe.getInventario().entrySet()) {
            int antes = inventarioAntes.getOrDefault(entry.getKey(), 0);
            if (entry.getValue() > antes) {
                objetoObtenido = entry.getKey();
                break;
            }
        }

        if (cofreEnDestino != null) {
            if (objetoObtenido != null) {
                detalle.append("\n¡Abriste un cofre (+100 puntos)! Obtuviste: ")
                        .append(objetoObtenido)
                        .append(". Pulsá U para usarlo cuando quieras.");
            } else if (energiaExtraPerdida > 0) {
                detalle.append("\n¡Cuidado, cofre trampa! (-").append(energiaExtraPerdida).append(" de energía).");
            } else {
                detalle.append("\n¡Abriste un cofre (+100 puntos)!");
            }
        } else if (energiaExtraPerdida > 0) {
            detalle.append("\n¡Te pegaron! (-").append(energiaExtraPerdida).append(" de energía).");
        }

        if (heroe.getUbicacion().tablero() != ubicacionAntes.tablero()) {
            detalle.append("\n¡Cruzaste un pasillo hacia el Tablero ").append(heroe.getUbicacion().tablero()).append("!");
        } else if (heroe.getUbicacion().piso() != ubicacionAntes.piso()) {
            detalle.append("\n¡Usaste una escalera hacia el Piso ").append(heroe.getUbicacion().piso()).append("!");
        }

        if (heroe.tieneEfecto(EfectoHeroe.INMOVILIZADO)) {
            Integer fin = heroe.vencimientoDe(EfectoHeroe.INMOVILIZADO);
            String hastaTexto = fin != null ? " (termina en el paso " + fin + ")" : "";
            detalle.append("\n¡Te congelaron").append(hastaTexto).append("! Apretá E para pasar turno.");
        }

        if (partida.estaTerminada()) {
            detalle.append("\n").append(resultado());
        }
        mensaje = detalle.toString();
    }

    public void esperar() {
        if (partida == null) {
            mensaje = "Primero empezá una partida.";
            return;
        }
        if (partida.estaTerminada()) {
            mensaje = "La partida ya terminó. " + resultado();
            return;
        }
        boolean estabaCongelado = partida.getHeroe().tieneEfecto(EfectoHeroe.INMOVILIZADO);

        detector.antes(partida);
        partida.esperar();
        detector.despues(partida);

        StringBuilder detalle = new StringBuilder("Esperaste un turno.");
        if (estabaCongelado && !partida.getHeroe().tieneEfecto(EfectoHeroe.INMOVILIZADO)) {
            detalle.append("\n¡Ya se pasó el congelamiento! Podés volver a moverte.");
        } else if (partida.getHeroe().tieneEfecto(EfectoHeroe.INMOVILIZADO)) {
            Integer fin = partida.getHeroe().vencimientoDe(EfectoHeroe.INMOVILIZADO);
            String hastaTexto = fin != null ? " (termina en el paso " + fin + ")" : "";
            detalle.append("\nSeguís congelado").append(hastaTexto).append(". Apretá E para esperar otro turno.");
        }

        if (partida.estaTerminada()) {
            detalle.append("\n").append(resultado());
        }
        mensaje = detalle.toString();
    }

    public void guardar() {
        if (partida == null) {
            mensaje = "No hay partida para guardar.";
            return;
        }
        try {
            PersistenciaMazmorra.guardar(ConversorMazmorra.aGuardada(partida), rutaPartida);
            mensaje = "Partida guardada en " + rutaPartida + ".";
        } catch (RuntimeException e) {
            mensaje = "No se pudo guardar: " + e.getMessage();
        }
    }

    public String usar(String nombre) {
        if (partida == null) {
            mensaje = "Primero empezá una partida.";
            return mensaje;
        }
        if (partida.estaTerminada()) {
            mensaje = "La partida ya termino. " + resultado();
            return mensaje;
        }
        String id = idDe(nombre);
        if (!partida.getHeroe().tieneObjeto(id)) {
            mensaje = "No tenés '" + id + "' en el inventario.";
            return mensaje;
        }
        int entradasAntes = partida.getLog().cantidad();
        try {
            detector.antes(partida);
            boolean usado = partida.usarObjeto(id);
            detector.despues(partida);
            if (!usado) {
                mensaje = "No se pudo usar '" + id + "'.";
                return mensaje;
            }
            mensaje = mensajesNuevos(entradasAntes) + "Usaste " + id + ".";
        } catch (RuntimeException e) {
            mensaje = "No se pudo usar '" + id + "': " + e.getMessage();
        }
        return mensaje;
    }

    private String mensajesNuevos(int desde) {
        List<String> entradas = partida.getLog().ultimas(partida.getLog().cantidad() - desde);
        if (entradas.isEmpty()) {
            return "";
        }
        StringBuilder texto = new StringBuilder();
        for (String entrada : entradas) {
            texto.append(entrada).append('\n');
        }
        return texto.toString();
    }

    public String rutaTexto() {
        if (partida == null) {
            mensaje = "Primero empezá una partida.";
            return mensaje;
        }
        Posicion salida = partida.planoActual().getSalida();
        if (salida == null) {
            mensaje = "La salida está en otro plano; buscá la conexión (X o +).";
            return mensaje;
        }
        Posicion origen = partida.getHeroe().getUbicacion().posicion();
        GrafoDelPlano grafo = new GrafoDelPlano(partida.planoActual(), costos);
        List<Posicion> camino = grafo.caminoMinimo(origen, salida);
        if (camino.isEmpty()) {
            mensaje = "No hay camino hasta la salida.";
            return mensaje;
        }
        int costo = grafo.costoCaminoMinimo(origen, salida);
        StringBuilder texto = new StringBuilder("Dijkstra: ")
                .append(camino.size() - 1).append(" pasos, costo ")
                .append(costo).append(" de energía.\nSeguí: ");
        int hasta = Math.min(6, camino.size());
        for (int i = 1; i < hasta; i++) {
            texto.append(camino.get(i));
            texto.append(i + 1 < hasta ? " -> " : "");
        }
        mensaje = texto.toString();
        return mensaje;
    }

    public String inventarioTexto() {
        if (partida == null) {
            mensaje = "Primero empezá una partida.";
            return mensaje;
        }
        Map<String, Integer> inventario = partida.getHeroe().getInventario();
        if (inventario.isEmpty()) {
            mensaje = "El inventario está vacío.";
            return mensaje;
        }
        StringBuilder texto = new StringBuilder("Inventario:\n");
        for (Map.Entry<String, Integer> entry : inventario.entrySet()) {
            texto.append("  ").append(entry.getKey()).append(" x").append(entry.getValue()).append('\n');
        }
        texto.append("Efectos activos: ")
                .append(partida.getHeroe().getListaEfectos().size());
        mensaje = texto.toString();
        return mensaje;
    }

    public String registrarEnRanking(String nombre) {
        if (partida == null) {
            return "No hay partida terminada.";
        }
        try {
            String nombreFinal = nombre == null || nombre.trim().isEmpty()
                    ? "Jugador" : nombre.trim();
            Ranking ranking = PersistenciaRanking.armarRanking(rutaRanking);
            ranking.agregar(new EntradaDeRanking(nombreFinal, partida.calcularPuntaje().valor(),
                    partida.getDificultad(), LocalDate.now().toString()));
            PersistenciaRanking.guardarRanking(ranking.totalEntradas(), rutaRanking);

            StringBuilder texto = new StringBuilder("TOP 10:\n");
            List<EntradaDeRanking> mejores = ranking.top10();
            for (int i = 0; i < mejores.size(); i++) {
                EntradaDeRanking entrada = mejores.get(i);
                texto.append("  ").append(i + 1).append(". ").append(entrada.nombre())
                        .append(" - ").append(entrada.puntaje())
                        .append(" (").append(entrada.dificultad()).append(")\n");
            }
            return texto.toString();
        } catch (RuntimeException e) {
            return "No se pudo actualizar el ranking: " + e.getMessage();
        }
    }

    public String resultado() {
        if (partida == null) {
            return "Sin partida.";
        }
        return partida.getEstado() == EstadoPartida.GANADA
                ? "GANASTE." : "PERDISTE: te quedaste sin energía.";
    }

    // ---------- Armado del mundo con los datos nuevos ----------

    private Mazmorra crearPartida(Dificultad dificultad) {
        ParametrosDeDificultad parametros = parametrosDe(dificultad);
        Mundo mundo = construirMundo(parametros, dificultad);

        Heroe heroe = new Heroe(config.energiaInicial(), mundo.getInicio());
        Agenda agenda = new Agenda();
        mundo.planoEn(heroe.getUbicacion()).marcarVisitada(heroe.getUbicacion().posicion());

        return new Mazmorra(dificultad, mundo, heroe, agenda,
                config.costos(), config.entidades(), objetos);
    }

    private Mundo construirMundo(ParametrosDeDificultad parametros, Dificultad dificultad) {
        Gson gson = new Gson();
        GeneradorDeLaberinto generador = new GeneradorJavaEdition();
        ValidadorDePlanos validador = new ValidadorDePlanos();
        RuntimeException ultimoError = null;

        for (int intento = 1; intento <= INTENTOS_DE_GENERACION; intento++) {
            try {
                Mundo mundo = new Mundo(parametros.tableros(), parametros.pisos());
                int cantidadPlanos = parametros.tableros() * parametros.pisos();

                Random azarReparto = randomDe(semillaDe(config.semilla(), 0, 0, intento));

                List<Integer> cofresPorPlano = RepartidorDeEntidades.repartir(parametros.cofres(), cantidadPlanos, azarReparto);

                List<Integer> monstruosPorPlano = RepartidorDeEntidades.repartir(parametros.monstruos(), cantidadPlanos, azarReparto);

                for (int tablero = 1; tablero <= parametros.tableros(); tablero++) {
                    for (int piso = 1; piso <= parametros.pisos(); piso++) {
                        int indicePlano = (tablero - 1) * parametros.pisos() + (piso - 1);
                        boolean conSalida = tablero == parametros.tableros()
                                && piso == parametros.pisos();
                        Long semilla = semillaDe(config.semilla(), tablero, piso, intento);
                        ParametrosGenerador params = new ParametrosGenerador(
                                VERSION_GENERADOR,
                                dificultad.name(),
                                parametros.filas(),
                                parametros.columnas(),
                                semilla,
                                cofresPorPlano.get(indicePlano),
                                monstruosPorPlano.get(indicePlano),
                                conSalida);

                        String planoJson = generador.generar(gson.toJson(params));
                        validador.validar(planoJson);
                        PlanoGenerado generado = gson.fromJson(planoJson, PlanoGenerado.class);
                        Plano plano = construirPlano(generado, randomDe(semilla));
                        mundo.agregarPlano(tablero, piso, plano);
                        plano.marcarVisitada(plano.getEntrada());
                    }
                }

                Long semillaConexiones = semillaDe(config.semilla(), 99, 99, intento);
                new ColocadorDeConexiones(randomDe(semillaConexiones)).conectarTodo(mundo);
                if (!mundo.salidaEsAlcanzable()) {
                    throw new IllegalStateException("La salida no es alcanzable.");
                }
                return mundo;
            } catch (RuntimeException e) {
                ultimoError = e;
            }
        }
        throw new IllegalStateException("No se pudo generar un mundo valido despues de "
                + INTENTOS_DE_GENERACION + " intentos: "
                + (ultimoError == null ? "" : ultimoError.getMessage()), ultimoError);
    }

    private Plano construirPlano(PlanoGenerado generado, Random azar) {
        String[] filas = generado.plano();
        Terreno[][] terreno = new Terreno[filas.length][filas[0].length()];
        for (int f = 0; f < filas.length; f++) {
            for (int c = 0; c < filas[f].length(); c++) {
                terreno[f][c] = Terreno.desdeSimbolo(filas[f].charAt(c));
            }
        }

        Plano plano = new Plano(terreno, generado.entrada(), generado.salida());
        for (int f = 0; f < filas.length; f++) {
            for (int c = 0; c < filas[f].length(); c++) {
                Posicion posicion = new Posicion(f + 1, c + 1);
                switch (filas[f].charAt(c)) {
                    case 'M' -> plano.agregarMonstruo(catalogoMonstruos.sortear(posicion, azar));
                    case 'C' -> plano.agregarCofre(catalogoCofres.sortear(posicion, azar));
                    default -> { }
                }
            }
        }
        return plano;
    }

    // ---------- Helpers ----------

    private String idDe(String nombre) {
        return switch (nombre == null ? "" : nombre.toLowerCase()) {
            case "pocion", "pocion_energia", "poción" -> entidades.objetos.PocionDeEnergia.id;
            case "zapatos", "zapatos_agua" -> entidades.objetos.ZapatosDeAgua.ID_OBJETO;
            case "dormir", "sueno", "sueño" -> entidades.objetos.Sueno.ID_OBJETO;
            case "brujula", "brújula" -> entidades.objetos.Brujula.ID_OBJETO;
            default -> nombre == null ? "" : nombre;
        };
    }

    private ParametrosDeDificultad parametrosDe(Dificultad dificultad) {
        return switch (dificultad) {
            case FACIL -> config.dificultades().FACIL();
            case DIFICIL -> config.dificultades().DIFICIL();
            default -> config.dificultades().MEDIO();
        };
    }

    private static Long semillaDe(Long base, int tablero, int piso, int intento) {
        if (base == null) {
            return null;
        }
        return base + (long) intento * 1_000_003L + ((long) tablero * 1000 + piso) * 7919L;
    }

    private static Random randomDe(Long semilla) {
        return semilla == null ? new Random() : new Random(semilla);
    }

    static String rutaConfiguracion(String[] args) {
        for (String arg : args) {
            if (arg.startsWith("--")) {
                continue;
            }
            String limpio = arg.replace("\"", "").replace("'", "").trim();
            Path ruta;
            try {
                ruta = Path.of(limpio);
            } catch (RuntimeException ignore) {
                continue;
            }
            if (Files.isRegularFile(ruta)) {
                return limpio;
            }
            Path nombre = ruta.getFileName();
            if (nombre != null) {
                Path encontrada = buscarHaciaArriba(nombre.toString());
                if (encontrada != null) {
                    return encontrada.toString();
                }
            }
        }
        Path encontrada = buscarHaciaArriba(CONFIG_POR_DEFECTO, CONFIG_ALTERNATIVO);
        return encontrada != null ? encontrada.toString() : CONFIG_POR_DEFECTO;
    }

    /** Busca el archivo en la carpeta actual y en sus padres, directo y dentro de app/. */
    private static Path buscarHaciaArriba(String... nombres) {
        Path directorio = Path.of("").toAbsolutePath();
        while (directorio != null) {
            for (String nombre : nombres) {
                Path directo = directorio.resolve(nombre);
                if (Files.isRegularFile(directo)) {
                    return directo;
                }
                Path enApp = directorio.resolve("app").resolve(nombre);
                if (Files.isRegularFile(enApp)) {
                    return enApp;
                }
            }
            directorio = directorio.getParent();
        }
        return null;
    }

    static String rutaEn(String rutaConfig, String nombreArchivo) {
        Path directorio = Path.of(rutaConfig).toAbsolutePath().getParent();
        return directorio == null ? nombreArchivo
                : directorio.resolve(nombreArchivo).toString();
    }
}