package sonido;

/**
 * Implementación de {@link Sonido} que no hace nada.
 *
 * <p>Se usa cuando no se puede o no se quiere sonar: la máquina no tiene
 * audio, falta la carpeta de sonidos, o se juega con {@code --sin-sonido}.
 * Gracias a esta clase, el resto del juego llama a los métodos de sonido
 * siempre igual, sin preguntar antes "¿hay sonido?".
 */
public class SinSonido implements Sonido {

    @Override
    public void reproducirPaso() {
    }

    @Override
    public void reproducirAgua() {
    }

    @Override
    public void reproducirLava() {
    }

    @Override
    public void reproducirCofre() {
    }

    @Override
    public void reproducirGolpe() {
    }

    @Override
    public void reproducirEscalera() {
    }

    @Override
    public void reproducirObjeto() {
    }

    @Override
    public void reproducirVictoria() {
    }

    @Override
    public void reproducirDerrota() {
    }

    @Override
    public void iniciarMusica() {
    }

    @Override
    public void close() {
    }
}
