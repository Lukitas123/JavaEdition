package modelo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class RepartidorDeEntidades {

    private RepartidorDeEntidades() {
    }

    public static List<Integer> repartir(
            int total, int cantidadPlanos, Random azar) {

        if (total < 0 || cantidadPlanos < 1 || azar == null) {
            throw new IllegalArgumentException(
                    "Total, cantidad de planos o azar invalidos");
        }

        List<Integer> cantidades = new ArrayList<>(Collections.nCopies(cantidadPlanos, total / cantidadPlanos));

        int sobrantes = total % cantidadPlanos;

        for (int i = 0; i < sobrantes; i++) {
            cantidades.set(i, cantidades.get(i) + 1);
        }

        if (sobrantes > 0) {
            Collections.shuffle(cantidades, azar);
        }

        return List.copyOf(cantidades);
    }

}
