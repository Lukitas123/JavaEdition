package persistencia;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import modelo.Configuracion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;


/**Pruebas de la lectura del archivo de configuracion*/
public class LectorConfiguracionTest {
    /**Si el archivo no existe, el lector tira IllegalArgumentException*/
    @Test 
    void leeSinEncontrarArchivo(){
        String ruta= "no_existe.json";
        assertThrows(IllegalArgumentException.class, () -> {
            LectorConfiguracion.leerConfiguracion(ruta);
        });
    }
    /**Si el archivo existe, el lector tira el contenido del archivo que contiene a energiaInicial*/
    @Test 
    void leeArchivo(){
        String config=LectorConfiguracion.leerConfiguracion("configuracion.json");
        assertTrue(config.contains("energiaInicial"));
    }
    /**Chequeo que la informacion del json este en el objeto creado*/
    @Test
    void puedePasarAObjeto(@TempDir Path carpeta) throws IOException {
        Path ruta = carpeta.resolve("configuracion.json");

        Files.writeString(ruta, """
            {
              "energiaInicial": 120,
              "costos": {
                "piso": 1,
                "agua": 3,
                "lava": 8
              },
              "semilla": 42,
              "entidades": %s,
              "dificultades": {
                "MEDIO": {
                  "tableros": 1,
                  "pisos": 3,
                  "filas": 15,
                  "columnas": 20,
                  "cofres": 6,
                  "monstruos": 6
                }
              }
            }
            """.formatted(
                new Gson().toJson(modelo.ParametrosDePrueba.ENTIDADES)));

        Configuracion config =
                LectorConfiguracion.cargarConfiguracion(ruta.toString());

        assertEquals(120, config.energiaInicial());
        assertEquals(Long.valueOf(42), config.semilla());
        assertEquals(6, config.dificultades().MEDIO().cofres());
    }
}
