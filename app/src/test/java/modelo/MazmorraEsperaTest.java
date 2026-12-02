package modelo;

import com.google.gson.Gson;
import entidades.monstruos.Cazador;
import modelo.eventos.FinEfectoHeroe;
import org.junit.jupiter.api.Test;
import persistencia.ConversorMazmorra;
import persistencia.MazmorraGuardada;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MazmorraEsperaTest {

    private Mazmorra partida(int energia) {
        Plano plano = new Plano(
                new Terreno[][]{
                        {Terreno.PISO, Terreno.PISO, Terreno.PISO}
                },
                new Posicion(1, 1),
                new Posicion(1, 3));

        Mundo mundo = new Mundo(1, 1);
        mundo.agregarPlano(1, 1, plano);

        ParametrosEntidades parametros = new ParametrosEntidades(
                30, 25, 3, 15, 10, 20, 10, 7, 100, 3);

        return new Mazmorra(
                Dificultad.FACIL,
                mundo,
                new Heroe(energia, mundo.getInicio()),
                new Agenda(),
                new Costo(1, 3, 8),
                parametros);
    }

    @Test
    void esperarRecuperaTresSinTope() {
        Mazmorra partida = partida(99);

        partida.esperar();
        partida.esperar();

        assertEquals(105, partida.getHeroe().getEnergia());
        assertEquals(2, partida.getAgenda().getPasoActual());
    }

    @Test
    void congeladoNoRecuperaHastaQueVenceElEfecto() {
        Mazmorra partida = partida(100);
        Heroe heroe = partida.getHeroe();

        heroe.activarEfecto(EfectoHeroe.INMOVILIZADO, 2);
        partida.getAgenda().programar(
                2, new FinEfectoHeroe(EfectoHeroe.INMOVILIZADO));

        partida.esperar();

        assertEquals(100, heroe.getEnergia());
        assertEquals(1, partida.getAgenda().getPasoActual());
        assertTrue(heroe.tieneEfecto(EfectoHeroe.INMOVILIZADO));

        partida.esperar();

        assertFalse(heroe.tieneEfecto(EfectoHeroe.INMOVILIZADO));
        assertEquals(103, heroe.getEnergia());
    }

    @Test
    void recuperaAntesDelAtaqueYLosMonstruosSiguenActuando() {
        Mazmorra partida = partida(28);

        partida.planoActual().agregarMonstruo(
                new Cazador(
                        new Posicion(1, 2),
                        partida.getCosto(),
                        30));

        partida.esperar();

        assertEquals(1, partida.getHeroe().getEnergia());
        assertEquals(EstadoPartida.EN_CURSO, partida.getEstado());
    }

    @Test
    void conservaLaRecuperacionAlGuardarYCargar() {
        Mazmorra original = partida(100);
        Gson gson = new Gson();

        String json = gson.toJson(
                ConversorMazmorra.aGuardada(original));

        MazmorraGuardada guardada = gson.fromJson(
                json, MazmorraGuardada.class);

        Mazmorra restaurada = ConversorMazmorra.aMazmorra(
                guardada, new Random(1));

        assertEquals(
                3, restaurada.getParametrosEntidades().energiaEspera());

        restaurada.esperar();

        assertEquals(103, restaurada.getHeroe().getEnergia());
    }

    @Test
    void unaPartidaTerminadaNoPuedeRecuperarEnergia() {
        Mazmorra partida = partida(1);

        partida.moverHeroe(Direccion.DERECHA);

        assertEquals(EstadoPartida.PERDIDA, partida.getEstado());
        assertThrows(IllegalStateException.class, partida::esperar);
        assertEquals(0, partida.getHeroe().getEnergia());
    }
}