package Principal;

import com.google.gson.Gson;
import entidades.CatalogosEntidades;
import modelo.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RepartoDeEntidadesTest {

    @Test
    void consolaYGuiRespetanTotalesYReparto(@TempDir Path carpeta)
            throws IOException {

        Configuracion config = new Configuracion(
                100,
                new Costo(1, 3, 8),
                42L,
                new Dificultades(
                        new ParametrosDeDificultad(
                                1, 1, 25, 40, 12, 4),
                        new ParametrosDeDificultad(
                                1, 3, 15, 20, 6, 6),
                        new ParametrosDeDificultad(
                                3, 3, 15, 20, 3, 10)),
                ParametrosDePrueba.ENTIDADES);

        Path ruta = carpeta.resolve("configuracion.json");
        Files.writeString(ruta, new Gson().toJson(config));

        for (Dificultad dificultad : Dificultad.values()) {
            Random azar = new Random(config.semilla());

            Mazmorra consola = MainV4.nuevaPartida(
                    config,
                    dificultad,
                    CatalogosEntidades.cofres(config.entidades()),
                    CatalogosEntidades.monstruos(
                            config.costos(), config.entidades(), azar),
                    CatalogosEntidades.objetos(
                            config.entidades(), azar));

            Controlador controlador = new Controlador(
                    new String[]{ruta.toString()});
            controlador.nuevaPartida(dificultad);

            assertNotNull(
                    controlador.getPartida(),
                    controlador.getMensaje());

            ParametrosDeDificultad parametros = switch (dificultad) {
                case FACIL -> config.dificultades().FACIL();
                case MEDIO -> config.dificultades().MEDIO();
                case DIFICIL -> config.dificultades().DIFICIL();
            };

            verificarMundos(
                    consola.getMundo(),
                    controlador.getPartida().getMundo(),
                    parametros);
        }
    }

    @Test
    void sorteoRespetaSemillaYPermiteDistintosRepartos() {
        assertEquals(
                RepartidorDeEntidades.repartir(3, 9, new Random(42)),
                RepartidorDeEntidades.repartir(3, 9, new Random(42)));

        Set<List<Integer>> repartos = new HashSet<>();

        for (long semilla = 1; semilla <= 20; semilla++) {
            repartos.add(RepartidorDeEntidades.repartir(
                    3, 9, new Random(semilla)));
        }

        assertTrue(repartos.size() > 1);
    }

    private static void verificarMundos(
            Mundo consola,
            Mundo gui,
            ParametrosDeDificultad parametros) {

        List<Integer> cofres = new ArrayList<>();
        List<Integer> monstruos = new ArrayList<>();

        for (int tablero = 1; tablero <= consola.getTableros(); tablero++) {
            for (int piso = 1; piso <= consola.getPisos(); piso++) {
                Plano planoConsola = consola.planoEn(tablero, piso);
                Plano planoGui = gui.planoEn(tablero, piso);

                int cantidadCofres = planoConsola.getCofres().size();
                int cantidadMonstruos = planoConsola.getMonstruos().size();

                assertEquals(
                        cantidadCofres, planoGui.getCofres().size());
                assertEquals(
                        cantidadMonstruos, planoGui.getMonstruos().size());

                cofres.add(cantidadCofres);
                monstruos.add(cantidadMonstruos);
            }
        }

        verificarCantidades(cofres, parametros.cofres());
        verificarCantidades(monstruos, parametros.monstruos());
    }

    private static void verificarCantidades(
            List<Integer> cantidades, int totalEsperado) {

        assertEquals(
                totalEsperado,
                cantidades.stream().mapToInt(Integer::intValue).sum());

        assertTrue(
                Collections.max(cantidades)
                        - Collections.min(cantidades) <= 1);
    }
}