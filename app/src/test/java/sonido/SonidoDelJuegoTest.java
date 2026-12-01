package sonido;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Los tests no pueden escuchar: verifican que el sonido nunca rompa el juego,
 * aunque falten archivos o no haya placa de audio.
 */
class SonidoDelJuegoTest {

    @TempDir
    Path carpetaVacia;

    /** Llama a todos los métodos de la interfaz, como haría una partida. */
    private void usarTodo(Sonido sonido) {
        sonido.iniciarMusica();
        sonido.reproducirPaso();
        sonido.reproducirAgua();
        sonido.reproducirLava();
        sonido.reproducirCofre();
        sonido.reproducirGolpe();
        sonido.reproducirEscalera();
        sonido.reproducirObjeto();
        sonido.reproducirVictoria();
        sonido.reproducirDerrota();
        sonido.close();
    }

    @Test
    @DisplayName("si la carpeta no existe, se juega en silencio con SinSonido")
    void carpetaInexistenteDevuelveSinSonido() {
        Sonido sonido = SonidoDelJuego.crear(carpetaVacia.resolve("no-existe"));
        assertInstanceOf(SinSonido.class, sonido);
    }

    @Test
    @DisplayName("si la carpeta es null, se juega en silencio con SinSonido")
    void carpetaNullDevuelveSinSonido() {
        assertInstanceOf(SinSonido.class, SonidoDelJuego.crear(null));
    }

    @Test
    @DisplayName("si la carpeta existe pero faltan los archivos, nada lanza excepciones")
    void carpetaSinArchivosNoRompe() {
        Sonido sonido = SonidoDelJuego.crear(carpetaVacia);
        assertNotNull(sonido);
        assertDoesNotThrow(() -> usarTodo(sonido));
    }

    @Test
    @DisplayName("con los sonidos reales del juego, nada lanza excepciones")
    void sonidosRealesNoRompen() {
        Sonido sonido = SonidoDelJuego.crear();
        assertNotNull(sonido);
        assertDoesNotThrow(() -> usarTodo(sonido));
    }

    @Test
    @DisplayName("SinSonido acepta todas las llamadas sin hacer nada")
    void sinSonidoNoHaceNada() {
        assertDoesNotThrow(() -> usarTodo(new SinSonido()));
    }
}
