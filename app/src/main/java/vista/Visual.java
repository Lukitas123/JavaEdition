package vista;

import modelo.Heroe;
import modelo.Mundo;
import modelo.Plano;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;


public class Visual extends JPanel implements Vista {

    private final VistaSprites dibujante;

    private Plano plano;
    private Heroe heroe;
    private int numeroPaso;
    private String spriteHeroe;

    public Visual(Mundo mundo, int tamanoCelda) {
        this.dibujante = new VistaSprites(mundo, null, tamanoCelda);
        setBackground(Color.BLACK);
    }

    /** Se llama al empezar una partida nueva o al cargar una guardada. */
    public void setMundo(Mundo mundo) {
        dibujante.setMundo(mundo);
    }

    @Override
    public void mostrarPartida(Plano plano, Heroe heroe, int numeroPaso) {
        this.plano = plano;
        this.heroe = heroe;
        this.numeroPaso = numeroPaso;
        this.spriteHeroe = dibujante.spriteHeroePara(
                heroe.getUbicacion().posicion(), numeroPaso);
        revalidate();
        repaint();
    }

    @Override
    public char leerTecla() {
        return ' ';
    }

    @Override
    public Dimension getPreferredSize() {
        if (plano == null) {
            return new Dimension(640, 480);
        }
        int celda = dibujante.getTamanoCelda();
        return new Dimension(celda * plano.getColumnas(), celda * plano.getFilas());
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (plano == null || heroe == null) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            int celdaAncho = getWidth() / plano.getColumnas();
            int celdaAlto = getHeight() / plano.getFilas();
            int celdaDinamica = Math.max(12, Math.min(celdaAncho, celdaAlto));

            int anchoTotal = celdaDinamica * plano.getColumnas();
            int altoTotal = celdaDinamica * plano.getFilas();
            int offsetX = (getWidth() - anchoTotal) / 2;
            int offsetY = (getHeight() - altoTotal) / 2;

            g2.translate(offsetX, offsetY);
            dibujante.pintarEnConCelda(g2, plano, heroe, numeroPaso, anchoTotal, spriteHeroe, celdaDinamica);
        } finally {
            g2.dispose();
        }
    }
}