package sonido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import entidades.cofres.CofreDePuntos;
import entidades.monstruos.Monstruo;
import entidades.objetos.CatalogoObjetos;
import entidades.objetos.PocionDeEnergia;
import modelo.Agenda;
import modelo.Conexion;
import modelo.Costo;
import modelo.Dificultad;
import modelo.Direccion;
import modelo.Heroe;
import modelo.Mazmorra;
import modelo.Mundo;
import modelo.ParametrosEntidades;
import modelo.Plano;
import modelo.Posicion;
import modelo.Terreno;
import modelo.Ubicacion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Se juegan partidas chicas de verdad (con el modelo real) y se verifica qué
 * sonido pidió el detector después de cada acción.
 */
class DetectorDeSonidosTest {

    /** Costos de piso, agua y lava. */
    private static final Costo COSTOS = new Costo(1, 3, 8);

    private static final ParametrosEntidades PARAMETROS =
            new ParametrosEntidades(30, 25, 3, 15, 10, 20, 10, 7, 25, 0);

    /** Monstruo que se queda quieto y, si el héroe lo pisa, le hace 30 de daño. */
    private static class MonstruoQuieto extends Monstruo {
        MonstruoQuieto(Posicion posicion) {
            super(posicion);
        }

        @Override
        public Posicion decidirMovimiento(Plano plano, Posicion posicionHeroe) {
            return getPosicion();
        }

        @Override
        public void alcanzarAlHeroe(Heroe heroe, Agenda agenda) {
            daniarAlHeroe(heroe, 30);
        }

        @Override
        public String getTipo() {
            return "monstruo_quieto";
        }
    }

    private SonidoDePrueba sonido;
    private DetectorDeSonidos detector;

    @BeforeEach
    void preparar() {
        sonido = new SonidoDePrueba();
        detector = new DetectorDeSonidos(sonido);
    }

    // ------------------------------------------------------------ armado

    /** Arma un plano desde cadenas: E es la entrada y S, si hay, la salida. */
    private static Plano plano(String... filas) {
        Terreno[][] terreno = new Terreno[filas.length][filas[0].length()];
        Posicion entrada = null;
        Posicion salida = null;
        for (int f = 0; f < filas.length; f++) {
            for (int c = 0; c < filas[f].length(); c++) {
                char simbolo = filas[f].charAt(c);
                terreno[f][c] = Terreno.desdeSimbolo(simbolo);
                if (simbolo == 'E') {
                    entrada = new Posicion(f + 1, c + 1);
                }
                if (simbolo == 'S') {
                    salida = new Posicion(f + 1, c + 1);
                }
            }
        }
        return new Plano(terreno, entrada, salida);
    }

    /**
     * Plano de prueba con la entrada en (2,2). A la derecha hay piso, abajo agua
     * y en diagonal lava; la salida está en (2,4).
     */
    private static Plano planoDePrueba() {
        return plano(
                "#####",
                "#E.S#",
                "#~^.#",
                "#####");
    }

    private static Mazmorra partida(Plano plano, int energia) {
        Mundo mundo = new Mundo(1, 1);
        mundo.agregarPlano(1, 1, plano);
        return nuevaMazmorra(mundo, energia);
    }

    private static Mazmorra nuevaMazmorra(Mundo mundo, int energia) {
        CatalogoObjetos catalogo = new CatalogoObjetos();
        catalogo.registrar(PocionDeEnergia.id, new PocionDeEnergia(30));
        return new Mazmorra(Dificultad.FACIL, mundo, new Heroe(energia, mundo.getInicio()),
                new Agenda(), COSTOS, PARAMETROS, catalogo);
    }

    /** Hace una acción entre antes() y despues(), como lo hará el juego. */
    private List<String> jugar(Mazmorra partida, Runnable accion) {
        detector.antes(partida);
        accion.run();
        detector.despues(partida);
        return sonido.pedidos();
    }

    // ------------------------------------------------------------ terreno

    @Test
    @DisplayName("caminar sobre piso suena paso")
    void caminarSobrePisoSuenaPaso() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        assertEquals(List.of("paso"), jugar(partida, () -> partida.moverHeroe(Direccion.DERECHA)));
    }

    @Test
    @DisplayName("entrar al agua suena agua")
    void entrarAlAguaSuenaAgua() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        assertEquals(List.of("agua"), jugar(partida, () -> partida.moverHeroe(Direccion.ABAJO)));
    }

    @Test
    @DisplayName("entrar a la lava suena lava")
    void entrarALaLavaSuenaLava() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        partida.moverHeroe(Direccion.DERECHA);
        assertEquals(List.of("lava"), jugar(partida, () -> partida.moverHeroe(Direccion.ABAJO)));
    }

    // ------------------------------------------------------------ eventos

    @Test
    @DisplayName("abrir un cofre suena cofre")
    void abrirUnCofreSuenaCofre() {
        Plano plano = planoDePrueba();
        plano.agregarCofre(new CofreDePuntos(new Posicion(2, 3)));
        Mazmorra partida = partida(plano, 100);
        assertEquals(List.of("cofre"), jugar(partida, () -> partida.moverHeroe(Direccion.DERECHA)));
    }

    @Test
    @DisplayName("si un monstruo alcanza al héroe al moverse, suena golpe y no paso")
    void monstruoAlMoverseSuenaGolpe() {
        Plano plano = planoDePrueba();
        plano.agregarMonstruo(new MonstruoQuieto(new Posicion(2, 3)));
        Mazmorra partida = partida(plano, 100);
        assertEquals(List.of("golpe"), jugar(partida, () -> partida.moverHeroe(Direccion.DERECHA)));
    }

    @Test
    @DisplayName("si un monstruo golpea al héroe mientras espera, suena golpe")
    void monstruoAlEsperarSuenaGolpe() {
        Plano plano = planoDePrueba();
        plano.agregarMonstruo(new MonstruoQuieto(new Posicion(2, 3)));
        Mazmorra partida = partida(plano, 100);
        partida.moverHeroe(Direccion.DERECHA);             // queda sobre el monstruo
        assertEquals(List.of("golpe"), jugar(partida, partida::esperar));
    }

    @Test
    @DisplayName("usar un objeto suena objeto")
    void usarUnObjetoSuenaObjeto() {
        Mazmorra partida = partida(planoDePrueba(), 50);
        partida.getHeroe().agregarObjeto(PocionDeEnergia.id);
        assertEquals(List.of("objeto"), jugar(partida, () -> partida.usarObjeto(PocionDeEnergia.id)));
    }

    @Test
    @DisplayName("usar una escalera o pasillo suena escalera")
    void usarUnaConexionSuenaEscalera() {
        Mundo mundo = new Mundo(1, 2);
        mundo.agregarPlano(1, 1, plano(
                "#####",
                "#E..#",
                "#####"));
        mundo.agregarPlano(1, 2, plano(
                "#####",
                "#E.S#",
                "#####"));
        mundo.agregarConexion(new Conexion(
                new Ubicacion(1, 1, new Posicion(2, 3)),
                new Ubicacion(1, 2, new Posicion(2, 3))));
        Mazmorra partida = nuevaMazmorra(mundo, 100);
        assertEquals(List.of("escalera"), jugar(partida, () -> partida.moverHeroe(Direccion.DERECHA)));
    }

    // ------------------------------------------------------------ fin de partida

    @Test
    @DisplayName("llegar a la salida suena victoria")
    void llegarALaSalidaSuenaVictoria() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        partida.moverHeroe(Direccion.DERECHA);
        assertEquals(List.of("victoria"), jugar(partida, () -> partida.moverHeroe(Direccion.DERECHA)));
    }

    @Test
    @DisplayName("quedarse sin energía suena derrota")
    void quedarseSinEnergiaSuenaDerrota() {
        Mazmorra partida = partida(planoDePrueba(), 2);
        assertEquals(List.of("derrota"), jugar(partida, () -> partida.moverHeroe(Direccion.ABAJO)));
    }

    // ------------------------------------------------------------ casos sin sonido

    @Test
    @DisplayName("chocar contra una pared no suena nada")
    void chocarContraParedNoSuena() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        assertTrue(jugar(partida, () -> partida.moverHeroe(Direccion.ARRIBA)).isEmpty());
    }

    @Test
    @DisplayName("esperar sin que pase nada no suena nada")
    void esperarSinNadaNoSuena() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        assertTrue(jugar(partida, partida::esperar).isEmpty());
    }

    @Test
    @DisplayName("despues() sin antes() no suena nada ni falla")
    void despuesSinAntesNoHaceNada() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        partida.moverHeroe(Direccion.DERECHA);
        detector.despues(partida);
        assertTrue(sonido.pedidos().isEmpty());
    }

    @Test
    @DisplayName("cada foto se usa una sola vez")
    void cadaFotoSeUsaUnaVez() {
        Mazmorra partida = partida(planoDePrueba(), 100);
        jugar(partida, () -> partida.moverHeroe(Direccion.DERECHA));
        detector.despues(partida);                          // sin un antes() nuevo
        assertEquals(List.of("paso"), sonido.pedidos());
    }

    @Test
    @DisplayName("no se puede crear sin un Sonido")
    void sinSonidoLanzaExcepcion() {
        assertThrows(IllegalArgumentException.class, () -> new DetectorDeSonidos(null));
    }
}
