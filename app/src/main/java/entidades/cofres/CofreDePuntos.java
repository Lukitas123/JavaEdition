package entidades.cofres;

import modelo.Heroe;
import modelo.Posicion;
import modelo.Agenda;
import modelo.Plano;

public class CofreDePuntos extends Cofre{
    public CofreDePuntos(Posicion posicion){
        super(posicion);
    }

    @Override
    protected void aplicarEfecto(Heroe heroe, Plano plano, Agenda agenda) {
        // no tiene que sumar los puntos pq se calcula desde heroe
    }
    @Override
    public String getTipo() {
        return "CofreDePuntos";
    }
}
