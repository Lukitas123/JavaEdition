package sonido;

import java.util.ArrayList;
import java.util.List;

/**
 * Un {@link Sonido} falso para los tests: no suena, anota qué se le pidió.
 * Así se puede verificar "al abrir un cofre se pidió el sonido de cofre"
 * sin parlantes.
 */
class SonidoDePrueba implements Sonido {

    private final List<String> pedidos = new ArrayList<>();

    /** @return los sonidos pedidos, en orden ("paso", "cofre", ...) */
    List<String> pedidos() {
        return pedidos;
    }

    @Override
    public void reproducirPaso() {
        pedidos.add("paso");
    }

    @Override
    public void reproducirAgua() {
        pedidos.add("agua");
    }

    @Override
    public void reproducirLava() {
        pedidos.add("lava");
    }

    @Override
    public void reproducirCofre() {
        pedidos.add("cofre");
    }

    @Override
    public void reproducirGolpe() {
        pedidos.add("golpe");
    }

    @Override
    public void reproducirEscalera() {
        pedidos.add("escalera");
    }

    @Override
    public void reproducirObjeto() {
        pedidos.add("objeto");
    }

    @Override
    public void reproducirVictoria() {
        pedidos.add("victoria");
    }

    @Override
    public void reproducirDerrota() {
        pedidos.add("derrota");
    }

    @Override
    public void iniciarMusica() {
        pedidos.add("musica");
    }

    @Override
    public void close() {
    }
}
