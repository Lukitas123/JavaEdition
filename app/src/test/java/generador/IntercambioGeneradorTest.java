package generador;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class IntercambioGeneradorTest {
    private final ValidadorDePlanos validador = new ValidadorDePlanos();

    @Test
    void validaEjemplosDelOtroGrupo() throws IOException {
        assertDoesNotThrow(() -> validador.validar(Files.readString(Path.of("src/main/java/Intercambio/ejemplos_facil.json"))));
        assertDoesNotThrow(() -> validador.validar(Files.readString(Path.of("src/main/java/Intercambio/ejemplos_medio.json"))));
        assertDoesNotThrow(() -> validador.validar(Files.readString(Path.of("src/main/java/Intercambio/ejemplos_dificil.json"))));
    }
}
