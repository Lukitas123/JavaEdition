package vista;

import entidades.cofres.Cofre;
import entidades.monstruos.Monstruo;
import modelo.Heroe;
import modelo.Mundo;
import modelo.Posicion;
import modelo.Plano;
import modelo.Terreno;
import modelo.Ubicacion;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vista que usa los sprites PNG del repo para heroe, cofres, monstruos y terreno.
 * En consola genera un BMP y un PNG por paso en salida.
 */
public class VistaSprites implements Vista {

    private static final int TAMANO_CELDA = 16;
    private static final String CARPETA_SALIDA = "salida";

    /** Tablas de despacho por el tipo que declara cada entidad. */
    private static final Map<String, Color> COLORES_MONSTRUO = Map.of(
            "Fantasma", Color.CYAN);
    private static final Map<String, String> SPRITES_COFRE = Map.ofEntries(
            Map.entry("CofreDePocion", "Cofres/cofre_de_pocion"),
            Map.entry("TrampaDeEnergia", "Cofres/trampa_de_energia"),
            Map.entry("CofreZapatosDeAgua", "Cofres/cofreZapatosDeAgua"),
            Map.entry("CofreDeSueno", "Cofres/CofreDeSueno"),
            Map.entry("CofreDePuente", "Cofres/CofreDePuente"));
    private static final Map<String, String> SPRITES_MONSTRUO = Map.of(
            "Errante", "monstruo/errante_1.png",
            "Cazador", "monstruo/cazador.png",
            "Congelador", "monstruo/congelador.png");
    private static final Map<String, Character> LETRAS_MONSTRUO = Map.of(
            "Fantasma", 'F', "Dormilon", 'D', "Congelador", 'G', "Cazador", 'Z');

    private final int tamanoCelda;
    private Mundo mundo;
    private final Path carpetaSprites;

    private final Map<String, BufferedImage> cache = new HashMap<>();

    /** Posicion del heroe en el dibujo anterior: sirve para elegir el sprite segun la direccion. */
    private Posicion ultimaPosicionHeroe;

    /** Los cofres abiertos se quitan del Plano, asi que hay que recordarlos. */
    private final Map<Plano, Set<Posicion>> cofresConocidos = new IdentityHashMap<>();
    private final Map<Plano, Set<Posicion>> cofresAbiertos = new IdentityHashMap<>();

    public VistaSprites() {
        this(null, null, TAMANO_CELDA);
    }

    public VistaSprites(Mundo mundo) {
        this(mundo, null, TAMANO_CELDA);
    }

    public VistaSprites(Mundo mundo, Path carpetaSprites) {
        this(mundo, carpetaSprites, TAMANO_CELDA);
    }

    public VistaSprites(Mundo mundo, Path carpetaSprites, int tamanoCelda) {
        if (tamanoCelda < 1) {
            throw new IllegalArgumentException("El tamaño de celda debe ser positivo");
        }
        this.mundo = mundo;
        this.carpetaSprites = carpetaSprites;
        this.tamanoCelda = tamanoCelda;
    }

    /** Permite reutilizar la vista cuando se empieza una partida nueva. */
    public void setMundo(Mundo mundo) {
        this.mundo = mundo;
    }

    public int getTamanoCelda() {
        return tamanoCelda;
    }

    @Override
    public void mostrarPartida(Plano plano, Heroe heroe, int numeroPaso) {
        if (plano == null || heroe == null) {
            throw new IllegalArgumentException("El plano y el heroe son obligatorios");
        }

        int ancho = tamanoCelda * plano.getColumnas();
        int alto = tamanoCelda * plano.getFilas() + 30;
        String spriteHeroe = spriteHeroeDe(heroe.getUbicacion().posicion(), numeroPaso);
        BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagen.createGraphics();
        try {
            pintarEn(g, plano, heroe, numeroPaso, ancho, spriteHeroe);
        } finally {
            g.dispose();
        }
        guardar(imagen, numeroPaso);
    }


    @Override
    public char leerTecla() {
        return ' ';
    }

    /** Sprite correspondiente al paso actual; se calcula una sola vez por turno. */
    public String spriteHeroePara(Posicion posicion, int numeroPaso) {
        return spriteHeroeDe(posicion, numeroPaso);
    }

    /**
     * Dibuja el estado directamente en un Graphics2D. Lo usa Visual para pintar
     * un JPanel sin escribir archivos.
     */
    public void pintarEn(Graphics2D g, Plano plano, Heroe heroe, int numeroPaso,
                         int ancho, String spriteHeroe) {
        if (plano == null || heroe == null) {
            throw new IllegalArgumentException("El plano y el heroe son obligatorios");
        }
        actualizarCofres(plano);

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        dibujarTerreno(g, plano);
        dibujarMarcas(g, plano);
        dibujarCofres(g, plano);
        dibujarMonstruos(g, plano, numeroPaso);
        dibujarHeroe(g, heroe.getUbicacion().posicion(), spriteHeroe);
        // dibujarBarraEnergia(g, heroe, plano, numeroPaso, ancho);
    }

    public void pintarEnConCelda(Graphics2D g, Plano plano, Heroe heroe, int numeroPaso,
                                 int ancho, String spriteHeroe, int celda) {
        VistaSprites temporal = new VistaSprites(this.mundo, this.carpetaSprites, celda);
        temporal.ultimaPosicionHeroe = this.ultimaPosicionHeroe;
        temporal.cofresConocidos.putAll(this.cofresConocidos);
        temporal.cofresAbiertos.putAll(this.cofresAbiertos);
        temporal.pintarEn(g, plano, heroe, numeroPaso, ancho, spriteHeroe);
    }

    // Dibujo

    private void dibujarTerreno(Graphics2D g, Plano plano) {
        for (int fila = 1; fila <= plano.getFilas(); fila++) {
            for (int columna = 1; columna <= plano.getColumnas(); columna++) {
                Posicion posicion = new Posicion(fila, columna);
                Terreno terreno = plano.terrenoEn(posicion);
                if (!dibujarSprite(g, spriteTerreno(terreno), posicion, colorDe(terreno), '\0')) {
                    int x = (columna - 1) * tamanoCelda;
                    int y = (fila - 1) * tamanoCelda;
                    g.setColor(colorDe(terreno));
                    g.fillRect(x, y, tamanoCelda, tamanoCelda);
                }
            }
        }
    }

    /** Entrada, salida y conexiones: se marcan sobre el terreno. */
    private void dibujarMarcas(Graphics2D g, Plano plano) {
        Ubicacion ubicacionPlano = ubicacionDe(plano);

        for (int fila = 1; fila <= plano.getFilas(); fila++) {
            for (int columna = 1; columna <= plano.getColumnas(); columna++) {
                Posicion posicion = new Posicion(fila, columna);
                int x = (columna - 1) * tamanoCelda;
                int y = (fila - 1) * tamanoCelda;

                if (posicion.equals(plano.getEntrada())) {
                    g.setColor(Color.GREEN);
                    g.fillRect(x + 4, y + 4, 8, 8);
                } else if (posicion.equals(plano.getSalida())) {
                    if (!dibujarSprite(g, "terreno/salida.png", posicion, Color.YELLOW, '\0')) {
                        g.setColor(Color.YELLOW);
                        g.fillRect(x + 2, y + 2, 12, 12);
                    }
                } else if (ubicacionPlano != null && mundo != null) {
                    var conexion = mundo.conexionEn(new Ubicacion(ubicacionPlano.tablero(),
                            ubicacionPlano.piso(), posicion));
                    if (conexion != null) {
                        boolean esEscalera = conexion.origen().tablero() == conexion.destino().tablero();
                        if (esEscalera) {
                            // ESCALERA: escalones blancos/amarillos bien visibles
                            int margen = tamanoCelda / 5;
                            int anchoEsc = tamanoCelda - 2 * margen;
                            g.setColor(new Color(40, 25, 10, 200));
                            g.fillRect(x + margen, y + margen, anchoEsc, anchoEsc);
                            g.setColor(Color.WHITE);
                            for (int i = 1; i <= 3; i++) {
                                int yLinea = y + margen + (anchoEsc * i) / 4;
                                g.drawLine(x + margen + 2, yLinea, x + margen + anchoEsc - 2, yLinea);
                            }
                        } else {
                            // PASILLO: portal violeta/celeste brillante en el borde
                            int margen = tamanoCelda / 5;
                            int tam = tamanoCelda - 2 * margen;
                            g.setColor(new Color(180, 0, 255));
                            g.fillOval(x + margen, y + margen, tam, tam);
                            g.setColor(Color.CYAN);
                            g.drawOval(x + margen, y + margen, tam, tam);
                        }
                    }
                }
            }
        }
    }

    private void dibujarCofres(Graphics2D g, Plano plano) {
        Set<Posicion> abiertos = cofresAbiertos.getOrDefault(plano, Collections.emptySet());

        for (Cofre cofre : plano.getCofres()) {
            if (!cofre.estaAbierto()) {
                dibujarSprite(g, spriteCofre(cofre, false), cofre.getPosicion(),
                        new Color(139, 69, 19), 'C');
            }
        }
        for (Posicion posicion : abiertos) {
            dibujarSprite(g, "Cofres/cofre_comun_abierto.png", posicion,
                    new Color(205, 133, 63), 'c');
        }
    }

    private void dibujarMonstruos(Graphics2D g, Plano plano, int numeroPaso) {
        for (Monstruo monstruo : plano.getMonstruos()) {
            String sprite = spriteMonstruo(monstruo, numeroPaso);
            char letra = letraDe(monstruo);
            Color color = COLORES_MONSTRUO.getOrDefault(monstruo.getTipo(), Color.MAGENTA);
            dibujarSprite(g, sprite, monstruo.getPosicion(), color, letra);
        }
    }

    private void dibujarHeroe(Graphics2D g, Posicion posicion, String sprite) {
        dibujarSprite(g, sprite, posicion, Color.ORANGE, 'H');
    }

    private void dibujarBarraEnergia(Graphics2D g, Heroe heroe, Plano plano,
                                     int numeroPaso, int ancho) {
        int y = plano.getFilas() * tamanoCelda;
        g.setColor(Color.BLACK);
        g.fillRect(0, y, ancho, 30);
        g.setColor(Color.GREEN);
        g.drawString("Energía: " + heroe.getEnergia() + "   Paso: " + numeroPaso, 10, y + 20);
    }

    /** @return true si pudo dibujar el PNG, false si tuvo que usar el circulo. */
    private boolean dibujarSprite(Graphics2D g, String sprite, Posicion posicion,
                                  Color colorFallback, char letra) {
        int x = (posicion.columna() - 1) * tamanoCelda;
        int y = (posicion.fila() - 1) * tamanoCelda;
        BufferedImage imagen = sprite == null ? null : imagenDe(sprite);

        if (imagen == null) {
            if (letra != '\0') {
                g.setColor(colorFallback);
                g.fillOval(x, y, tamanoCelda, tamanoCelda);
                g.setColor(Color.WHITE);
                g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
                g.drawString(String.valueOf(letra), x + 4, y + 12);
            }
            return false;
        }
        g.drawImage(imagen, x, y, tamanoCelda, tamanoCelda, null);
        return true;
    }

    // Logica

    private void actualizarCofres(Plano plano) {
        Set<Posicion> actuales = new HashSet<>();

        for (Cofre cofre : plano.getCofres()) {
            Posicion posicion = cofre.getPosicion();
            actuales.add(posicion);
            cofresConocidos.computeIfAbsent(plano, clave -> new HashSet<>()).add(posicion);
            Set<Posicion> abiertos = cofresAbiertos.get(plano);
            if (abiertos != null) {
                abiertos.remove(posicion);
            }
        }

        Set<Posicion> conocidos = cofresConocidos.get(plano);
        if (conocidos != null) {
            Set<Posicion> abiertos = cofresAbiertos.computeIfAbsent(plano, clave -> new HashSet<>());
            for (Posicion posicion : conocidos) {
                if (!actuales.contains(posicion)) {
                    abiertos.add(posicion);
                }
            }
        }
    }

    /** Elige frente / perfil derecho / perfil izquierdo según el último movimiento. */
    private String spriteHeroeDe(Posicion actual, int numeroPaso) {
        String lado = "frente";
        if (ultimaPosicionHeroe != null) {
            int deltaFila = actual.fila() - ultimaPosicionHeroe.fila();
            int deltaColumna = actual.columna() - ultimaPosicionHeroe.columna();
            if (Math.abs(deltaColumna) > Math.abs(deltaFila)) {
                lado = deltaColumna > 0 ? "perfil_der" : "perfil_izq";
            }

        }
        ultimaPosicionHeroe = actual;

        int cuadro = Math.floorMod(numeroPaso, 3) + 1;

        String separador = "frente".equals(lado) ? "" : "_";
        return "Heroe/heroe_" + lado + separador + cuadro + ".png";
    }

    private String spriteTerreno(Terreno terreno) {
        return switch (terreno) {
            case PARED -> "terreno/pared.png";
            case PISO -> "terreno/piso.png";
            case AGUA -> "terreno/agua.png";
            case LAVA -> "terreno/lava.png";
        };
    }

    /** Usa los sprites cuando existen para ese tipo de cofre. */
    private String spriteCofre(Cofre cofre, boolean abierto) {
        String sufijo = abierto ? "_abierto.png" : "_cerrado.png";
        return SPRITES_COFRE.getOrDefault(cofre.getTipo(), "Cofres/cofre_comun") + sufijo;
    }

    private String spriteMonstruo(Monstruo monstruo, int numeroPaso) {
        String tipo = monstruo.getTipo();
        if ("Dormilon".equals(tipo)) {
            return monstruo.estaDormido()
                    ? "monstruo/dormilon_dormido.png"
                    : "monstruo/dormilon_despierto.png";
        }
        if ("Fantasma".equals(tipo)) {
            return Math.floorMod(numeroPaso + monstruo.getPosicion().fila(), 2) == 0
                    ? "monstruo/fantasma_1.png" : "monstruo/fantasma_2.png";
        }
        return SPRITES_MONSTRUO.get(tipo);
    }

    private char letraDe(Monstruo monstruo) {
        return LETRAS_MONSTRUO.getOrDefault(monstruo.getTipo(), 'M');
    }

    private Ubicacion ubicacionDe(Plano plano) {
        if (mundo == null) {
            return null;
        }
        for (int tablero = 1; tablero <= mundo.getTableros(); tablero++) {
            for (int piso = 1; piso <= mundo.getPisos(); piso++) {
                if (mundo.planoEn(tablero, piso) == plano) {
                    return new Ubicacion(tablero, piso, new Posicion(1, 1));
                }
            }
        }
        return null;
    }

    private Color colorDe(Terreno terreno) {
        return switch (terreno) {
            case PARED -> Color.GRAY;
            case PISO -> Color.LIGHT_GRAY;
            case AGUA -> Color.BLUE;
            case LAVA -> Color.RED;
        };
    }

    // Carga de sprites

    private BufferedImage imagenDe(String nombre) {
        if (!cache.containsKey(nombre)) {
            cache.put(nombre, cargar(nombre));
        }
        return cache.get(nombre);
    }

    private BufferedImage cargar(String nombre) {
        List<String> nombres = alternativas(nombre);
        List<Path> candidatas = new ArrayList<>();

        for (String n : nombres) {
            String relativa = n.replace('/', File.separatorChar);
            if (carpetaSprites != null) {
                candidatas.add(carpetaSprites.resolve(relativa));
            }
            candidatas.add(Path.of("Sprites", relativa));
            candidatas.add(Path.of("app", "Sprites", relativa));
            candidatas.add(Path.of("..", "Sprites", relativa));
            candidatas.add(Path.of("..", "app", "Sprites", relativa));
            candidatas.add(Path.of("app", "src", "main", "resources", "Sprites", relativa));
            candidatas.add(Path.of("app", relativa));
            candidatas.add(Path.of(relativa));
        }

        for (Path candidata : candidatas) {
            if (Files.isRegularFile(candidata)) {
                try {
                    return ImageIO.read(candidata.toFile());
                } catch (IOException e) {
                    System.err.println("No se pudo leer el sprite " + candidata + ": " + e.getMessage());
                }
            }
        }

        for (String n : nombres) {
            String recurso = "/Sprites/" + n.replace(File.separatorChar, '/');
            try (InputStream entrada = VistaSprites.class.getResourceAsStream(recurso)) {
                if (entrada != null) {
                    return ImageIO.read(entrada);
                }
            } catch (IOException e) {
                System.err.println("No se pudo leer el recurso " + recurso + ": " + e.getMessage());
            }
        }

        BufferedImage porNombre = buscarPorNombreBase(nombre);
        if (porNombre != null) {
            return porNombre;
        }

        System.err.println("Sprite no encontrado : " + nombre);
        return null;
    }

    private List<String> alternativas(String nombre) {
        List<String> nombres = new ArrayList<>();
        nombres.add(nombre);

        switch (nombre) {
            case "terreno/pared.png" -> nombres.add("PARED.png");
            case "terreno/piso.png" -> nombres.add("PISO.png");
            case "terreno/agua.png" -> nombres.add("AGUA.png");
            case "terreno/lava.png" -> nombres.add("LAVA.png");
            case "terreno/salida.png" -> {
                nombres.add("Salida.png");
                nombres.add("SALIDA.png");
                nombres.add("salida.png");
            }
            default -> { }
        }

        if (nombre.startsWith("Heroe/heroe_")) {
            String base = nombre.substring("Heroe/".length()); // heroe_frente1.png etc
            if (base.equals("heroe_frente1.png")) {
                nombres.add("Heroe.png");
            }
            nombres.add("heroe_EXTRA/" + base);
            nombres.add(base);
        }

        if (nombre.startsWith("monstruo/")) {
            String base = nombre.substring("monstruo/".length());
            switch (base) {
                case "errante_1.png" -> nombres.add("Errante.png");
                case "cazador.png" -> nombres.add("Cazador.png");
                case "congelador.png" -> nombres.add("Congelador.png");
                case "dormilon_dormido.png" -> nombres.add("Dormilon_dormido.png");
                case "dormilon_despierto.png" -> nombres.add("Dormilon.png");
                case "fantasma_1.png", "fantasma_2.png" -> nombres.add("Fantasma.png");
                default -> { }
            }

            nombres.add(base);
        }

        if (nombre.startsWith("Cofres/")) {
            String base = nombre.substring("Cofres/".length());
            if (base.startsWith("cofre_comun_")) {
                String suf = base.substring("cofre_comun_".length());
                if (suf.equals("cerrado.png")) {
                    nombres.add("CofreDePuntos.png");
                } else if (suf.equals("abierto.png")) {
                    nombres.add("Cofres_Abiertos/CofreDePuntos.png");
                    nombres.add("cofre_comun_abierto.png");
                }
            } else {
                String tipo = base.replace("_cerrado.png", "").replace("_abierto.png", "");
                boolean abierto = base.endsWith("_abierto.png");
                if (abierto) {
                    nombres.add("Cofres_Abiertos/" + tipo + "_abierto.png");
                    nombres.add("Cofres_Abiertos/" + base);
                } else {
                    nombres.add(tipo + ".png");
                    nombres.add(capitalizar(tipo) + ".png");
                }

                switch (tipo) {
                    case "trampa_de_energia" -> {
                        nombres.add(abierto ? "Cofres_Abiertos/trampa_de_energia_abierto.png" : "TrampaDeEnergia.png");
                    }
                    case "TrampaDeEnergia" -> {
                        nombres.add(abierto ? "Cofres_Abiertos/trampa_de_energia_abierto.png" : "TrampaDeEnergia.png");
                    }
                    case "cofreZapatosDeAgua", "CofreZapatosDeAgua" -> {
                        nombres.add(abierto ? "Cofres_Abiertos/cofreZapatosDeAgua_abierto.png" : "CofreZapatosDeAgua.png");
                    }
                    case "cofre_de_pocion", "CofreDePocion" -> {
                        nombres.add(abierto ? "Cofres_Abiertos/cofre_de_pocion_abierto.png" : "CofreDePocion.png");
                    }
                    case "CofreDeSueno" -> {
                        nombres.add(abierto ? "Cofres_Abiertos/CofreDeSueno_abierto.png" : "CofreDeSueno.png");
                    }
                    case "CofreDePuntos" -> {
                        nombres.add(abierto ? "Cofres_Abiertos/CofreDePuntos.png" : "CofreDePuntos.png");
                    }
                    case "CofreDePuente" -> {
                        nombres.add(abierto ? "Cofres_Abiertos/CofreDePuente_abierto.png" : "CofreDePuente.png");
                    }
                    default -> { }
                }
            }
        }

        return nombres;
    }

    private String capitalizar(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private BufferedImage buscarPorNombreBase(String nombre) {
        String base = Path.of(nombre.replace('/', File.separatorChar)).getFileName().toString();
        List<Path> raices = new ArrayList<>();
        if (carpetaSprites != null) {
            raices.add(carpetaSprites);
        }
        raices.add(Path.of("Sprites"));
        raices.add(Path.of("app", "Sprites"));
        raices.add(Path.of("..", "Sprites"));
        raices.add(Path.of("..", "app", "Sprites"));
        raices.add(Path.of("app", "src", "main", "resources", "Sprites"));

        for (Path raiz : raices) {
            if (!Files.isDirectory(raiz)) {
                continue;
            }
            try (var stream = Files.walk(raiz, 4)) {
                Path encontrada = stream
                        .filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().equalsIgnoreCase(base))
                        .findFirst()
                        .orElse(null);
                if (encontrada != null) {
                    try {
                        return ImageIO.read(encontrada.toFile());
                    } catch (IOException e) {
                        System.err.println("No se pudo leer el sprite " + encontrada + ": " + e.getMessage());
                    }
                }
            } catch (IOException ignored) {
                // seguir probando otras raices
            }
        }
        return null;
    }

    private void guardar(BufferedImage imagen, int paso) {
        File carpeta = new File(CARPETA_SALIDA);
        if (!carpeta.exists()) {
            carpeta.mkdirs();
        }
        try {
            ImageIO.write(imagen, "bmp",
                    new File(String.format(CARPETA_SALIDA + "/paso-%04d.bmp", paso)));
            ImageIO.write(imagen, "png",
                    new File(String.format(CARPETA_SALIDA + "/paso-%04d.png", paso)));
        } catch (IOException e) {
            System.err.println("Error al guardar la imagen del paso " + paso + ": " + e.getMessage());
        }
    }
}