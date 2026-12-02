package sonido;

/**
 * Los sonidos del juego, nombrados por lo que pasa en la partida y no por el
 * archivo que suena.
 *
 * <p>Quien usa esta interfaz (el main o el controlador) solo dice "el héroe
 * pisó lava"; no sabe qué archivo es, ni si la máquina tiene parlantes. Hay
 * dos implementaciones:
 * <ul>
 *   <li>{@link SonidoDelJuego}: suena de verdad, con los archivos de
 *       {@code app/sonidos/}.</li>
 *   <li>{@link SinSonido}: no hace nada. Se usa si no hay audio, si faltan los
 *       archivos o si el jugador pide jugar en silencio.</li>
 * </ul>
 *
 * <p>Es el mismo patrón que {@code vista.Vista}: el juego depende de la
 * interfaz y no de una implementación concreta. El modelo no conoce esta
 * interfaz: el sonido se dispara desde afuera del modelo.
 *
 * <p>Ningún método lanza excepciones: un problema de sonido nunca debe cortar
 * la partida.
 */
public interface Sonido extends AutoCloseable {

    /** El héroe se movió a una celda de piso. */
    void reproducirPaso();

    /** El héroe entró al agua. */
    void reproducirAgua();

    /** El héroe entró a la lava. */
    void reproducirLava();

    /** El héroe abrió un cofre. */
    void reproducirCofre();

    /** El héroe perdió energía por un monstruo o una trampa. */
    void reproducirGolpe();

    /** El héroe cambió de piso o de tablero (escalera o pasillo). */
    void reproducirEscalera();

    /** El héroe usó un objeto del inventario. */
    void reproducirObjeto();

    /** La partida terminó y el héroe ganó. */
    void reproducirVictoria();

    /** La partida terminó y el héroe perdió. */
    void reproducirDerrota();

    /** Arranca la música de fondo, que suena en bucle hasta {@link #close()}. */
    void iniciarMusica();

    /** Detiene la música y libera los recursos de audio. Se llama al salir del juego. */
    @Override
    void close();
}
