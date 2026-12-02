package sonido;

import modelo.EstadoPartida;
import modelo.Heroe;
import modelo.Mazmorra;
import modelo.Terreno;
import modelo.Ubicacion;

/**
 * Decide qué sonido corresponde a cada acción del jugador, sin tocar el modelo.
 *
 * <p>El modelo no avisa qué pasó en cada paso (y no debe saber nada del
 * sonido). Por eso el detector saca una "foto" de la partida antes de la
 * acción y otra después, y compara las dos:
 *
 * <pre>{@code
 * detector.antes(partida);
 * partida.moverHeroe(direccion);    // o esperar(), o usarObjeto(id)
 * detector.despues(partida);        // acá suena lo que corresponda
 * }</pre>
 *
 * <p>Suena un solo sonido por acción, el más importante, en este orden:
 * <ol>
 *   <li>la partida terminó: victoria o derrota;</li>
 *   <li>se abrió un cofre (aunque sea una trampa): cofre;</li>
 *   <li>el héroe cambió de tablero o de piso: escalera;</li>
 *   <li>el héroe no se movió: objeto si usó uno, golpe si perdió energía;</li>
 *   <li>el héroe se movió y perdió más energía que lo que cuesta el terreno
 *       (lo alcanzó un monstruo): golpe;</li>
 *   <li>si no, según el terreno al que llegó: agua, lava o paso.</li>
 * </ol>
 * Si la acción no fue válida (por ejemplo, chocar una pared), las fotos son
 * iguales y no suena nada.
 *
 * <p>Solo usa métodos de consulta del modelo ({@code get...}), así que no
 * cambia la partida. Nunca lanza excepciones.
 */
public class DetectorDeSonidos {

    /** Lo que importa de la partida para decidir el sonido, en un momento dado. */
    private record Foto(int energia, int cofres, int objetos, Ubicacion ubicacion, EstadoPartida estado) {

        static Foto de(Mazmorra partida) {
            Heroe heroe = partida.getHeroe();
            return new Foto(heroe.getEnergia(), heroe.getCofresAbiertos(), heroe.cantidadDeObjetos(),
                    heroe.getUbicacion(), partida.getEstado());
        }
    }

    private final Sonido sonido;

    /** La foto tomada en {@link #antes}, o null si no hay ninguna pendiente. */
    private Foto fotoAnterior;

    /**
     * @param sonido dónde se reproducen los sonidos
     * @throws IllegalArgumentException si el sonido es null
     */
    public DetectorDeSonidos(Sonido sonido) {
        if (sonido == null) {
            throw new IllegalArgumentException("El sonido no puede ser null");
        }
        this.sonido = sonido;
    }

    /**
     * Saca la foto de la partida antes de la acción del jugador.
     *
     * @param partida la partida en curso; si es null no hace nada
     */
    public void antes(Mazmorra partida) {
        fotoAnterior = (partida == null) ? null : Foto.de(partida);
    }

    /**
     * Compara la partida con la foto de {@link #antes} y reproduce el sonido
     * que corresponde. Si no se llamó antes a {@link #antes}, no hace nada.
     *
     * @param partida la misma partida, después de la acción
     */
    public void despues(Mazmorra partida) {
        Foto anterior = fotoAnterior;
        fotoAnterior = null;
        if (anterior == null || partida == null) {
            return;
        }
        Foto actual = Foto.de(partida);

        if (actual.estado() != anterior.estado()) {
            sonarFinDePartida(actual.estado());
        } else if (actual.cofres() > anterior.cofres()) {
            sonido.reproducirCofre();
        } else if (cambioDePlano(anterior.ubicacion(), actual.ubicacion())) {
            sonido.reproducirEscalera();
        } else if (actual.ubicacion().equals(anterior.ubicacion())) {
            sonarSinMovimiento(anterior, actual);
        } else {
            sonarMovimiento(partida, anterior, actual);
        }
    }

    private void sonarFinDePartida(EstadoPartida estado) {
        if (estado == EstadoPartida.GANADA) {
            sonido.reproducirVictoria();
        } else if (estado == EstadoPartida.PERDIDA) {
            sonido.reproducirDerrota();
        }
    }

    /** El héroe esperó o usó un objeto. */
    private void sonarSinMovimiento(Foto anterior, Foto actual) {
        if (actual.objetos() < anterior.objetos()) {
            sonido.reproducirObjeto();
        } else if (actual.energia() < anterior.energia()) {
            sonido.reproducirGolpe();
        }
    }

    /** El héroe caminó a otra celda del mismo plano. */
    private void sonarMovimiento(Mazmorra partida, Foto anterior, Foto actual) {
        Terreno terreno = partida.planoActual().terrenoEn(actual.ubicacion().posicion());
        int energiaPerdida = anterior.energia() - actual.energia();
        if (energiaPerdida > costoDe(partida, terreno)) {
            sonido.reproducirGolpe();
            return;
        }
        switch (terreno) {
            case AGUA -> sonido.reproducirAgua();
            case LAVA -> sonido.reproducirLava();
            default -> sonido.reproducirPaso();
        }
    }

    private static boolean cambioDePlano(Ubicacion antes, Ubicacion despues) {
        return antes.tablero() != despues.tablero() || antes.piso() != despues.piso();
    }

    /** Lo que cuesta entrar al terreno; si no se puede calcular, se toma como "sin golpe". */
    private static int costoDe(Mazmorra partida, Terreno terreno) {
        try {
            return partida.costoDe(terreno);
        } catch (IllegalArgumentException e) {
            return Integer.MAX_VALUE;
        }
    }
}
