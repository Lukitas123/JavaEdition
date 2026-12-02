package sonido;

import java.nio.file.Files;
import java.nio.file.Path;

import librerias.ReproductorDeSonido;

/**
 * Implementación de {@link Sonido} que suena de verdad, usando el
 * {@link ReproductorDeSonido} de la cátedra y los archivos de
 * {@code app/sonidos/}.
 *
 * <p>No se construye con {@code new}: se usa {@link #crear()} o
 * {@link #crear(Path)}, que devuelven un {@link SinSonido} si algo impide
 * sonar. Así el juego nunca se rompe por culpa del sonido.
 *
 * <p>Cada efecto se carga una sola vez, al crear el objeto. Si falta el
 * archivo de un efecto, ese evento queda en silencio y el resto suena igual.
 *
 * <p><b>Cómo agregar un sonido nuevo:</b> poner el {@code .mp3} en
 * {@code app/sonidos/}, agregar su constante acá y en {@link #EFECTOS},
 * declarar el método en {@link Sonido}, e implementarlo acá y en
 * {@link SinSonido}.
 */
public final class SonidoDelJuego implements Sonido {

    /** Carpetas donde se buscan los sonidos: desde {@code app/} (lo que usa Gradle) o desde la raíz del repo. */
    private static final Path[] CARPETAS_POSIBLES = { Path.of("sonidos"), Path.of("app", "sonidos") };

    /** Extensión de todos los archivos de sonido. */
    private static final String EXTENSION = ".mp3";

    // Nombres de los efectos. Cada uno corresponde a un archivo <nombre>.mp3.
    private static final String PASO = "paso";
    private static final String AGUA = "agua";
    private static final String LAVA = "lava";
    private static final String COFRE = "cofre";
    private static final String GOLPE = "golpe";
    private static final String ESCALERA = "escalera";
    private static final String OBJETO = "objeto";
    private static final String VICTORIA = "victoria";
    private static final String DERROTA = "derrota";

    /** Todos los efectos que se intentan cargar al iniciar. */
    private static final String[] EFECTOS = {
            PASO, AGUA, LAVA, COFRE, GOLPE, ESCALERA, OBJETO, VICTORIA, DERROTA
    };

    /** Archivo de la música de fondo. */
    private static final String MUSICA = "musica" + EXTENSION;

    /** Volumen de la música (0 a 100): más baja que los efectos para que no los tape. */
    private static final int VOLUMEN_DE_MUSICA = 35;

    private final ReproductorDeSonido reproductor;
    private final Path carpeta;

    private SonidoDelJuego(ReproductorDeSonido reproductor, Path carpeta) {
        this.reproductor = reproductor;
        this.carpeta = carpeta;
    }

    /**
     * Crea el sonido del juego buscando la carpeta {@code sonidos} en los
     * lugares habituales.
     *
     * @return un {@link SonidoDelJuego} listo para sonar, o un
     *         {@link SinSonido} si no se encuentra la carpeta o no hay audio
     */
    public static Sonido crear() {
        for (Path posible : CARPETAS_POSIBLES) {
            if (Files.isDirectory(posible)) {
                return crear(posible);
            }
        }
        System.err.println("[Sonido] No se encontró la carpeta de sonidos: el juego sigue sin sonido.");
        return new SinSonido();
    }

    /**
     * Crea el sonido del juego con los archivos de la carpeta indicada.
     *
     * @param carpeta la carpeta con los {@code .mp3}
     * @return un {@link SonidoDelJuego} listo para sonar, o un
     *         {@link SinSonido} si la carpeta no existe o no hay audio
     */
    public static Sonido crear(Path carpeta) {
        if (carpeta == null || !Files.isDirectory(carpeta)) {
            System.err.println("[Sonido] No existe la carpeta " + carpeta + ": el juego sigue sin sonido.");
            return new SinSonido();
        }
        ReproductorDeSonido reproductor = new ReproductorDeSonido();
        if (!reproductor.hayAudioDisponible()) {
            reproductor.cerrar();                 // el reproductor ya avisó por consola
            return new SinSonido();
        }
        SonidoDelJuego sonido = new SonidoDelJuego(reproductor, carpeta);
        sonido.cargarEfectos();
        return sonido;
    }

    /** Carga cada efecto una vez. Si uno falla, avisa y sigue con los demás. */
    private void cargarEfectos() {
        for (String efecto : EFECTOS) {
            Path archivo = carpeta.resolve(efecto + EXTENSION);
            try {
                reproductor.cargarEfecto(efecto, archivo);
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.err.println("[Sonido] No se pudo cargar " + archivo + ": ese efecto queda en silencio.");
            }
        }
    }

    /** Reproduce un efecto solo si se pudo cargar; si no, no hace nada. */
    private void reproducir(String efecto) {
        if (reproductor.tieneEfecto(efecto)) {
            reproductor.reproducirEfecto(efecto);
        }
    }

    @Override
    public void reproducirPaso() {
        reproducir(PASO);
    }

    @Override
    public void reproducirAgua() {
        reproducir(AGUA);
    }

    @Override
    public void reproducirLava() {
        reproducir(LAVA);
    }

    @Override
    public void reproducirCofre() {
        reproducir(COFRE);
    }

    @Override
    public void reproducirGolpe() {
        reproducir(GOLPE);
    }

    @Override
    public void reproducirEscalera() {
        reproducir(ESCALERA);
    }

    @Override
    public void reproducirObjeto() {
        reproducir(OBJETO);
    }

    @Override
    public void reproducirVictoria() {
        reproducir(VICTORIA);
    }

    @Override
    public void reproducirDerrota() {
        reproducir(DERROTA);
    }

    /** Arranca la música en bucle. Si falta el archivo, el juego sigue sin música. */
    @Override
    public void iniciarMusica() {
        Path archivo = carpeta.resolve(MUSICA);
        try {
            reproductor.setVolumenDeMusica(VOLUMEN_DE_MUSICA);
            reproductor.reproducirMusica(archivo);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println("[Sonido] No se pudo reproducir " + archivo + ": el juego sigue sin música.");
        }
    }

    @Override
    public void close() {
        reproductor.cerrar();
    }
}
