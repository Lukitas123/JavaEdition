package entidades.monstruos;

import modelo.Heroe;
import modelo.Posicion;
import modelo.Agenda;
import modelo.Plano;

import java.util.List;

import java.util.Random;

/**
 * Monstruo que elige al azar una celda vecina transitable.
 *
 * Cuando alcanza al héroe, le quita 30 puntos de energía y vuelve a su
 * posición inicial.
 */
public class Errante extends Monstruo{
    private final Random random;
    private final int danio;

    public Errante(Posicion posicionInicial, Random random, int danio){
        super(posicionInicial);
        if (random == null){
            throw new IllegalArgumentException("El generador aleatorio no puede ser null");
        }
        if (danio < 0) {
            throw new IllegalArgumentException(
                    "El danio no puede ser negativo");
        }
        this.random = random;
        this.danio = danio;
    }


    /**
     * Le quita 30 puntos de energía al héroe y devuelve al errante a su posición
     * inicial.
     *
     * Pre: héroe y agenda no son {@code null}; el errante alcanzó al héroe.
     * Post: la energía del héroe disminuye en 30, sin bajar de cero, y la posición del errante
     * pasa a ser su posición inicial.
     * No programa eventos en la agenda.
     *
     * @param heroe héroe alcanzado
     * @param agenda agenda de la partida; el errante no la modifica
     */
    @Override
    public void alcanzarAlHeroe(Heroe heroe, Agenda agenda) {
        daniarAlHeroe(heroe,danio);
        volverAlInicio();
    }

    /**
     * Elige al azar una de las celdas vecinas transitables.
     *
     * Pre: plano y posición del héroe no son {@code null}.
     * Post:si existe al menos una celda vecina transitable, devuelve una elegida al azar;
     * si no existe ninguna, devuelve la posición actual. No modifica directamente la posición del
     * monstruo.
     *
     * @param plano plano donde se mueve el errante
     * @param posicionHeroe posición del héroe
     * @return destino elegido, o la posición actual si no puede moverse
     */
    @Override
    public Posicion decidirMovimiento(Plano plano, Posicion posicionHeroe) {
        if(plano == null || posicionHeroe== null){
            throw new IllegalArgumentException("El plano y la posicion del heroe no pueden ser null");
        }
        List<Posicion> vecinos = plano.vecinosTransitables(getPosicion());

        if(vecinos.isEmpty()){
            return getPosicion();
        }
        int indice = random.nextInt(vecinos.size());
        return vecinos.get(indice);
    }
    @Override
    public String getTipo() {
        return "Errante";
    }

}
