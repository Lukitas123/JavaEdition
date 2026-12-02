package Principal;

import com.google.gson.Gson;

import entidades.Catalogo;
import entidades.CatalogosEntidades;
import entidades.cofres.Cofre;
import entidades.monstruos.Monstruo;
import entidades.objetos.Brujula;
import entidades.objetos.CatalogoObjetos;
import generador.GeneradorDeLaberinto;
import generador.GeneradorJavaEdition;
import generador.ValidadorDePlanos;
import modelo.Agenda;
import modelo.ColocadorDeConexiones;
import modelo.Configuracion;
import modelo.Conexion;
import modelo.Costo;
import modelo.Dificultad;
import modelo.Direccion;
import modelo.EntradaDeRanking;
import modelo.EstadoPartida;
import modelo.GrafoDelPlano;
import modelo.Heroe;
import modelo.Mazmorra;
import modelo.Mundo;
import modelo.ParametrosDeDificultad;
import modelo.Plano;
import modelo.Posicion;
import modelo.Puntaje;
import modelo.Ranking;
import modelo.RepartidorDeEntidades;
import modelo.Terreno;
import modelo.Ubicacion;
import persistencia.ConversorMazmorra;
import persistencia.LectorConfiguracion;
import persistencia.MazmorraGuardada;
import persistencia.PersistenciaMazmorra;
import persistencia.PersistenciaRanking;
import sonido.DetectorDeSonidos;
import sonido.SinSonido;
import sonido.Sonido;
import sonido.SonidoDelJuego;
import vista.Vista;
import vista.VistaBmp;


import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;

public class MainV4 {

    static final String CONFIG_POR_DEFECTO = "configuracion.json";
    static final String CONFIG_ALTERNATIVO = "Configuracion.json";
    static final String RANKING_POR_DEFECTO = "ranking.json";
    static final String PARTIDA_POR_DEFECTO = "partida.json";
    /** Carpeta de los sonidos, al lado de configuracion.json. */
    static final String SONIDOS_POR_DEFECTO = "sonidos";
    private static final int VERSION_GENERADOR = 1;
    private static final int INTENTOS_DE_GENERACION = 8;

    /** Simbolo segun el tipo que declara cada entidad. */
    private static final Map<String, Character> SIMBOLOS_MONSTRUO = Map.of(
            "Fantasma", 'F', "Cazador", 'Z', "Congelador", 'G',
            "Dormilon", 'D', "Errante", 'M');

    private record ParametrosGenerador(int version, String dificultad, int filas, int columnas,
                                       Long semilla, int cofres, int monstruos, boolean conSalida) {
    }

    private record PlanoGenerado(Posicion entrada, Posicion salida, String[] plano) {
    }

    public static void main(String[] args) {
        if (!tiene(args, "--consola")) {
            VentanaJuego.mostrar(args);
            return;
        }

        String rutaConfig = rutaConfiguracion(args);
        String rutaRanking = rutaEn(rutaConfig, RANKING_POR_DEFECTO);
        String rutaPartida = rutaEn(rutaConfig, PARTIDA_POR_DEFECTO);

        Configuracion config;
        try {
            config = LectorConfiguracion.cargarConfiguracion(rutaConfig);
        } catch (RuntimeException e) {
            System.out.println("No se pudo leer la configuracion: " + e.getMessage());
            System.out.println("Busque '" + rutaConfig + "' desde " + Path.of("").toAbsolutePath());
            return;
        }

        System.out.println("=== JavaEdition - La fuga de la mazmorra ===");
        Scanner teclado = new Scanner(System.in);
        Random azar = config.semilla() == null ? new Random() : new Random(config.semilla());

        Catalogo<Monstruo> catalogoMonstruos =
                CatalogosEntidades.monstruos(config.costos(), config.entidades(), azar);
        Catalogo<Cofre> catalogoCofres = CatalogosEntidades.cofres(config.entidades());
        CatalogoObjetos objetos = armarCatalogoObjetos(config, azar);

        boolean cargar = false;
        if (Files.isRegularFile(Path.of(rutaPartida))) {
            System.out.print("Hay una partida guardada en " + rutaPartida + ". ¿Cargar? (s/n): ");
            cargar = teclado.hasNextLine()
                    && teclado.nextLine().trim().equalsIgnoreCase("s");
        }

        Dificultad dificultad = cargar ? Dificultad.MEDIO : elegirDificultad(teclado);
        Mazmorra partida;
        Costo costos = config.costos();

        if (cargar) {
            try {
                MazmorraGuardada datos = PersistenciaMazmorra.cargar(rutaPartida);
                partida = ConversorMazmorra.aMazmorra(datos, azar);
                costos = partida.getCosto();
                System.out.println("Partida cargada en el paso "
                        + partida.getAgenda().getPasoActual() + ".");
            } catch (RuntimeException e) {
                System.out.println("No se pudo cargar la partida (" + e.getMessage()
                        + "). Empiezo una nueva.");
                dificultad = elegirDificultad(teclado);
                partida = nuevaPartida(config, dificultad, catalogoCofres, catalogoMonstruos, objetos);
            }
        } else {
            partida = nuevaPartida(config, dificultad, catalogoCofres, catalogoMonstruos, objetos);
        }

        VistaBmp registradorBmp = new VistaBmp(config.energiaInicial());
        Vista vista = registradorBmp;

        // Sonido: con --sin-sonido se juega en silencio
        Sonido sonido = tiene(args, "--sin-sonido") ? new SinSonido()
                : SonidoDelJuego.crear(Path.of(rutaEn(rutaConfig, SONIDOS_POR_DEFECTO)));
        DetectorDeSonidos detector = new DetectorDeSonidos(sonido);
        sonido.iniciarMusica();

        try {
            jugar(partida, costos, vista, registradorBmp, true, teclado, rutaRanking, rutaPartida, detector);
        } finally {
            // consola: no hay ventana gráfica que cerrar
            sonido.close();
        }
    }

    // Armado

    static Mazmorra nuevaPartida(Configuracion config, Dificultad dificultad,
                                 Catalogo<Cofre> catalogoCofres,
                                 Catalogo<Monstruo> catalogoMonstruos,
                                 CatalogoObjetos objetos) {
        ParametrosDeDificultad parametros = parametrosDe(config, dificultad);
        Mundo mundo = construirMundo(config, parametros, dificultad,
                catalogoCofres, catalogoMonstruos);

        Heroe heroe = new Heroe(config.energiaInicial(), mundo.getInicio());
        Agenda agenda = new Agenda();
        mundo.planoEn(heroe.getUbicacion()).marcarVisitada(heroe.getUbicacion().posicion());

        System.out.println("Mundo: " + parametros.tableros() + " tablero(s) x "
                + parametros.pisos() + " piso(s).");
        return new Mazmorra(dificultad, mundo, heroe, agenda,
                config.costos(), config.entidades(), objetos);
    }

    private static Mundo construirMundo(Configuracion config, ParametrosDeDificultad parametros,
                                        Dificultad dificultad, Catalogo<Cofre> catalogoCofres,
                                        Catalogo<Monstruo> catalogoMonstruos) {
        Gson gson = new Gson();
        GeneradorDeLaberinto generador = new GeneradorJavaEdition();
        ValidadorDePlanos validador = new ValidadorDePlanos();
        RuntimeException ultimoError = null;

        for (int intento = 1; intento <= INTENTOS_DE_GENERACION; intento++) {
            try {
                Mundo mundo = new Mundo(parametros.tableros(), parametros.pisos());
                int cantidadPlanos = parametros.tableros() * parametros.pisos();

                Random azarReparto = randomDe(semillaDe(config.semilla(), 0, 0, intento));

                List<Integer> cofresPorPlano = RepartidorDeEntidades.repartir(
                        parametros.cofres(), cantidadPlanos, azarReparto);
                List<Integer> monstruosPorPlano = RepartidorDeEntidades.repartir(
                        parametros.monstruos(), cantidadPlanos, azarReparto);

                for (int tablero = 1; tablero <= parametros.tableros(); tablero++) {
                    for (int piso = 1; piso <= parametros.pisos(); piso++) {
                        boolean conSalida = tablero == parametros.tableros()
                                && piso == parametros.pisos();
                        Long semilla = semillaDe(config.semilla(), tablero, piso, intento);

                        int indicePlano = (tablero - 1) * parametros.pisos() + (piso - 1);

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
                        Plano plano = construirPlano(generado, randomDe(semilla),
                                catalogoCofres, catalogoMonstruos);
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

    private static Plano construirPlano(PlanoGenerado generado, Random azar,
                                        Catalogo<Cofre> catalogoCofres,
                                        Catalogo<Monstruo> catalogoMonstruos) {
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

    // Loop

    private static void jugar(Mazmorra partida, Costo costos, Vista vista, VistaBmp registradorBmp, boolean consola,
                              Scanner teclado, String rutaRanking, String rutaPartida,
                              DetectorDeSonidos detector) {

        boolean terminadaAlEntrar = partida.estaTerminada();
        mostrar(partida, vista, registradorBmp, consola);
        while (!partida.estaTerminada()) {
            dibujar(partida);
            Heroe heroe = partida.getHeroe();
            System.out.println("Tablero " + heroe.getUbicacion().tablero()
                    + " | Piso " + heroe.getUbicacion().piso()
                    + " | Energia: " + heroe.getEnergia()
                    + " | Cofres: " + heroe.getCofresAbiertos()
                    + " | Pasos: " + partida.getAgenda().getPasoActual()
                    + " | Puntaje: " + partida.calcularPuntaje().valor());
            System.out.print("> ");

            String comando = leerComando(vista, consola, teclado);
            if (comando == null) {
                guardar(partida, rutaPartida);
                System.out.println("Se cerro la entrada. Partida guardada.");
                return;
            }

            if (comando.equals("q") || comando.equals("salir")) {
                guardar(partida, rutaPartida);
                System.out.println("Saliste de la partida (progreso guardado).");
                return;
            }
            if (comando.equals("g") || comando.equals("guardar")) {
                guardar(partida, rutaPartida);
                continue;
            }
            if (comando.equals("ayuda") || comando.equals("?")) {
                System.out.println("w/a/s/d o arriba/abajo/izquierda/derecha: moverse | e: esperar");
                System.out.println("u: usar objeto del inventario | ruta: Dijkstra hasta la salida");
                System.out.println("inventario | g: guardar | q: salir y guardar");
                continue;
            }
            if (comando.equals("u")) {
                System.out.print("Objeto: ");
                String objeto = teclado.hasNextLine() ? teclado.nextLine().trim() : "";

                if (usarObjeto(partida, objeto, detector)) {
                    mostrar(partida, vista, registradorBmp, consola);
                }
                continue;
            }
            if (comando.equals("ruta")) {
                mostrarRuta(partida, costos);
                continue;
            }
            if (comando.equals("inventario")) {
                mostrarInventario(partida);
                continue;
            }
            if (comando.startsWith("usar ")) {
                if (usarObjeto(partida, comando.substring(5).trim(), detector)) {
                    mostrar(partida, vista, registradorBmp, consola);
                }
                continue;
            }
            if (esObjeto(comando)) {
                if (usarObjeto(partida, comando, detector)) {
                    mostrar(partida, vista, registradorBmp, consola);
                }
                continue;
            }

            if (comando.equals("e") || comando.equals("esperar")) {
                detector.antes(partida);
                partida.esperar();
                detector.despues(partida);
            } else {
                Direccion direccion = direccionDe(comando);
                if (direccion == null) {
                    System.out.println("Comando invalido (w/a/s/d, e, ruta, inventario, usar, q).");
                    continue;
                }
                int energiaAntes = heroe.getEnergia();
                detector.antes(partida);
                boolean valido = partida.moverHeroe(direccion);
                detector.despues(partida);
                if (!valido) {
                    System.out.println("No podes ir para ahi.");
                    continue;
                }
                int costo = energiaAntes - heroe.getEnergia();
                if (costo > 0) {
                    System.out.println("El terreno costo " + costo + " de energia.");
                }
            }

            mostrar(partida, vista, registradorBmp, consola);
        }

        dibujar(partida);
        Puntaje puntaje = partida.calcularPuntaje();
        System.out.println("PUNTAJE: " + puntaje.valor()
                + " (cofres " + puntaje.cofresAbiertos() + " x100 + energia "
                + puntaje.energiaRestante() + " x2 - pasos " + puntaje.pasos() + ")");
        System.out.println(partida.getEstado() == EstadoPartida.GANADA
                ? "GANASTE!" : "PERDISTE: te quedaste sin energia.");
        if (!terminadaAlEntrar) {
            registrarEnRanking(partida, puntaje, rutaRanking, teclado);
        }    }

    private static String leerComando(Vista vista, boolean consola, Scanner teclado) {
        if (!consola) {
            char tecla = vista.leerTecla();
            return tecla == ' ' ? "" : String.valueOf(tecla);
        }
        if (!teclado.hasNextLine()) {
            return null;
        }
        return teclado.nextLine().trim().toLowerCase();
    }

    private static void mostrar(Mazmorra partida, Vista vista, VistaBmp registradorBmp, boolean consola) {
        Heroe heroe = partida.getHeroe();
        int paso = partida.getAgenda().getPasoActual();
        vista.mostrarPartida(partida.planoActual(), heroe, paso);
        if (!consola) {
            registradorBmp.mostrarPartida(partida.planoActual(), heroe, paso);
        }
    }

    // Acciones

    private static void mostrarRuta(Mazmorra partida, Costo costos) {
        Plano plano = partida.planoActual();
        Posicion salida = plano.getSalida();
        if (salida == null) {
            System.out.println("La salida esta en otro plano; buscate la conexion (X o +).");
            return;
        }
        Posicion origen = partida.getHeroe().getUbicacion().posicion();
        GrafoDelPlano grafo = new GrafoDelPlano(plano, costos);
        List<Posicion> camino = grafo.caminoMinimo(origen, salida);
        if (camino.isEmpty()) {
            System.out.println("No hay camino hasta la salida.");
            return;
        }
        System.out.println("Dijkstra: " + (camino.size() - 1) + " pasos, costo "
                + grafo.costoCaminoMinimo(origen, salida) + " de energia.");
        System.out.print("Seguí: ");
        int hasta = Math.min(6, camino.size());
        for (int i = 1; i < hasta; i++) {
            System.out.print(camino.get(i) + (i + 1 < hasta ? " -> " : ""));
        }
        System.out.println();
    }

    private static void mostrarInventario(Mazmorra partida) {
        Map<String, Integer> inventario = partida.getHeroe().getInventario();
        if (inventario.isEmpty()) {
            System.out.println("El inventario esta vacio.");
            return;
        }
        System.out.println("Inventario:");
        for (Map.Entry<String, Integer> entry : inventario.entrySet()) {
            System.out.println("  " + entry.getKey() + " x" + entry.getValue());
        }
        System.out.println("Efectos activos: " + partida.getHeroe().getListaEfectos().size());
    }

    private static boolean usarObjeto(Mazmorra partida, String nombre, DetectorDeSonidos detector) {
        String id = idDe(nombre);
        if (!partida.getHeroe().tieneObjeto(id)) {
            System.out.println(
                    "No tenes '" + id + "' en el inventario.");
            return false;
        }
        int entradasAntes = partida.getLog().cantidad();
        try {
            detector.antes(partida);
            boolean usado = partida.usarObjeto(id);
            detector.despues(partida);
            if (!usado) {
                System.out.println("No se pudo usar '" + id + "'.");
                return false;
            }
            for (String entrada : partida.getLog().ultimas(
                    partida.getLog().cantidad() - entradasAntes)) {
                System.out.println(entrada);
            }
            System.out.println("Usaste " + id + ".");
            return true;
        } catch (RuntimeException e) {
            System.out.println("No se pudo usar '" + id + "': " + e.getMessage());
            return false;
        }
    }

    static CatalogoObjetos armarCatalogoObjetos(Configuracion config, Random azar) {
        return CatalogosEntidades.objetos(config.entidades(), azar);
    }

    private static boolean esObjeto(String comando) {
        return switch (comando) {
            case "pocion", "pocion_energia", "poción", "zapatos", "zapatos_agua", "escudo",
                 "sueno", "sueño", "dormir", "daga", "brujula", "brújula" -> true;
            default -> false;
        };
    }

    private static String idDe(String nombre) {
        return switch (nombre == null ? "" : nombre.toLowerCase()) {
            case "pocion", "pocion_energia", "poción" -> entidades.objetos.PocionDeEnergia.id;
            case "zapatos", "zapatos_agua" -> entidades.objetos.ZapatosDeAgua.ID_OBJETO;
            case "dormir", "sueno", "sueño" -> entidades.objetos.Sueno.ID_OBJETO;
            case "brujula", "brújula" -> Brujula.ID_OBJETO;
            default -> nombre == null ? "" : nombre;
        };
    }

    // Ranking y guardado

    private static void guardar(Mazmorra partida, String ruta) {
        try {
            PersistenciaMazmorra.guardar(ConversorMazmorra.aGuardada(partida), ruta);
            System.out.println("Partida guardada en " + ruta + ".");
        } catch (RuntimeException e) {
            System.out.println("No se pudo guardar: " + e.getMessage());
        }
    }

    private static void registrarEnRanking(Mazmorra partida, Puntaje puntaje,
                                           String rutaRanking, Scanner teclado) {
        try {
            System.out.print("Nombre para el ranking: ");
            String nombre = teclado.hasNextLine() ? teclado.nextLine().trim() : "";
            if (nombre.isEmpty()) {
                nombre = "Jugador";
            }
            Ranking ranking = PersistenciaRanking.armarRanking(rutaRanking);
            ranking.agregar(new EntradaDeRanking(nombre, puntaje.valor(),
                    partida.getDificultad(), LocalDate.now().toString()));
            PersistenciaRanking.guardarRanking(ranking.totalEntradas(), rutaRanking);

            System.out.println("TOP 10:");
            List<EntradaDeRanking> mejores = ranking.top10();
            for (int i = 0; i < mejores.size(); i++) {
                EntradaDeRanking entrada = mejores.get(i);
                System.out.println("  " + (i + 1) + ". " + entrada.nombre()
                        + " - " + entrada.puntaje() + " (" + entrada.dificultad() + ")");
            }
        } catch (RuntimeException e) {
            System.out.println("No se pudo actualizar el ranking: " + e.getMessage());
        }
    }

    // Consola

    private static void dibujar(Mazmorra partida) {
        Mundo mundo = partida.getMundo();
        Heroe heroe = partida.getHeroe();
        Plano plano = partida.planoActual();
        Posicion posicionHeroe = heroe.getUbicacion().posicion();
        StringBuilder dibujo = new StringBuilder();

        for (int fila = 1; fila <= plano.getFilas(); fila++) {
            for (int columna = 1; columna <= plano.getColumnas(); columna++) {
                Posicion posicion = new Posicion(fila, columna);
                char simbolo = plano.terrenoEn(posicion).getSimbolo();

                if (posicion.equals(posicionHeroe)) {
                    simbolo = 'H';
                } else {
                    Monstruo monstruo = plano.monstruoEn(posicion);
                    if (monstruo != null) {
                        simbolo = simboloDe(monstruo);
                    } else if (plano.cofreEn(posicion) != null) {
                        simbolo = 'C';
                    } else if (posicion.equals(plano.getSalida())) {
                        simbolo = 'S';
                    } else if (posicion.equals(plano.getEntrada())) {
                        simbolo = 'E';
                    } else {
                        Conexion conexion = mundo.conexionEn(
                                new Ubicacion(heroe.getUbicacion().tablero(),
                                        heroe.getUbicacion().piso(), posicion));
                        if (conexion != null) {
                            simbolo = conexion.origen().piso() == conexion.destino().piso()
                                    ? '+' : 'X';
                        }
                    }
                }
                dibujo.append(simbolo);
            }
            dibujo.append('\n');
        }
        System.out.print(dibujo);
    }

    private static char simboloDe(Monstruo monstruo) {
        return SIMBOLOS_MONSTRUO.getOrDefault(monstruo.getTipo(), 'M');
    }

    private static Direccion direccionDe(String comando) {
        return switch (comando) {
            case "w", "arriba" -> Direccion.ARRIBA;
            case "s", "abajo" -> Direccion.ABAJO;
            case "a", "izquierda" -> Direccion.IZQUIERDA;
            case "d", "derecha" -> Direccion.DERECHA;
            default -> null;
        };
    }

    private static ParametrosDeDificultad parametrosDe(Configuracion config, Dificultad dificultad) {
        return switch (dificultad) {
            case FACIL -> config.dificultades().FACIL();
            case DIFICIL -> config.dificultades().DIFICIL();
            default -> config.dificultades().MEDIO();
        };
    }

    private static Dificultad elegirDificultad(Scanner teclado) {
        while (true) {
            System.out.println("1) FACIL  2) MEDIO  3) DIFICIL  q) Salir");
            System.out.print("Dificultad: ");
            if (!teclado.hasNextLine()) {
                System.out.println("\nSin entrada por consola: uso MEDIO.");
                return Dificultad.MEDIO;
            }
            String opcion = teclado.nextLine().trim().toLowerCase();
            switch (opcion) {
                case "1", "facil" -> { return Dificultad.FACIL; }
                case "2", "medio", "" -> { return Dificultad.MEDIO; }
                case "3", "dificil" -> { return Dificultad.DIFICIL; }
                case "q", "salir" -> { System.exit(0); return Dificultad.MEDIO; }
                default -> System.out.println("Opcion invalida.");
            }
        }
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

    private static boolean tiene(String[] args, String valor) {
        for (String arg : args) {
            if (arg.equals(valor)) {
                return true;
            }
        }
        return false;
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