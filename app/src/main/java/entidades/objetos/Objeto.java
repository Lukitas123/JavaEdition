package entidades.objetos;

import modelo.Agenda;
import modelo.Heroe;
import modelo.Plano;


public interface Objeto {
    default boolean puedeUsarse(Heroe heroe, Plano plano, Agenda agenda) {
        if (heroe == null || plano == null || agenda == null) {
            throw new IllegalArgumentException(
                    "Heroe, plano y agenda son obligatorios");
        }
        return true;
    }

    ResultadoUso usar(Heroe heroe, Plano plano, Agenda agenda);
}
