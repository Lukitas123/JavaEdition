package Principal;

import modelo.Dificultad;
import modelo.Direccion;
import modelo.Heroe;
import modelo.Puntaje;
import vista.VistaBmp;
import vista.Visual;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;


public class VentanaJuego {

    private final Controlador controlador;
    private final JFrame frame;
    private final Visual tablero;
    private final JTextArea estado;
    private final JTextArea mensajes;
    private final JComboBox<String> objetos;
    private final VistaBmp registrador;
    private int ultimoPaso = -1;

    private boolean rankingRegistrado;
    private boolean iniciado;

    public static void mostrar(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Controlador controlador;
            try {
                controlador = new Controlador(args);
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(null,
                        "No se pudo iniciar el juego: " + e.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            VentanaJuego ventana = new VentanaJuego(controlador);
            if (ventana.iniciado) {
                ventana.setVisible(true);
            }
        });
    }

    private VentanaJuego(Controlador controlador) {
        this.controlador = controlador;
        this.registrador = new VistaBmp(controlador.getEnergiaInicial());

        frame = new JFrame("JavaEdition - La fuga de la mazmorra");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout(6, 6));

        tablero = new Visual(null, 25);
        JScrollPane scrollTablero = new JScrollPane(tablero,
                javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollTablero.setPreferredSize(new java.awt.Dimension(800, 500));
        frame.add(scrollTablero, BorderLayout.CENTER);

        estado = new JTextArea(2, 34);
        estado.setEditable(false);
        estado.setFocusable(false);
        estado.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 15));
        estado.setBorder(BorderFactory.createTitledBorder("Estado"));
        frame.add(estado, BorderLayout.NORTH);

        mensajes = new JTextArea(8, 34);
        mensajes.setEditable(false);
        mensajes.setFocusable(false);
        mensajes.setLineWrap(true);
        mensajes.setWrapStyleWord(true);
        mensajes.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 18));
        JScrollPane scrollMensajes = new JScrollPane(mensajes);
        scrollMensajes.setBorder(BorderFactory.createTitledBorder("Mensajes"));

        objetos = new JComboBox<>();
        JPanel panelDerecho = new JPanel(new BorderLayout(6, 6));
        panelDerecho.add(scrollMensajes, BorderLayout.CENTER);

        JPanel panelAbajo = new JPanel(new GridLayout(0, 2, 4, 4));
        panelAbajo.add(boton("Guardar", controlador::guardar));
        panelAbajo.add(boton("Esperar (E)", controlador::esperar));
        panelAbajo.add(boton("Ruta (R)", () -> controlador.rutaTexto()));
        panelAbajo.add(boton("Inventario (I)", () -> controlador.inventarioTexto()));
        panelAbajo.add(objetos);
        panelAbajo.add(boton("Usar", () -> {
            Object elegido = objetos.getSelectedItem();
            if (elegido == null) {
                controlador.usar("");
            } else {
                controlador.usar(elegido.toString());
            }
        }));
        panelAbajo.add(boton("Salir y guardar", this::salir));
        panelAbajo.add(new JLabel("Flechas/WASD: mover"));
        panelAbajo.setBorder(BorderFactory.createTitledBorder("Acciones"));
        panelDerecho.add(panelAbajo, BorderLayout.SOUTH);

        frame.add(panelDerecho, BorderLayout.EAST);
        enlazarTeclas();
        java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager()
                .addKeyEventDispatcher(e -> {
                    if (e.getID() != java.awt.event.KeyEvent.KEY_PRESSED || !frame.isActive()) {
                        return false;
                    }
                    switch (e.getKeyCode()) {
                        case java.awt.event.KeyEvent.VK_UP, java.awt.event.KeyEvent.VK_W -> {
                            controlador.mover(Direccion.ARRIBA);
                            trasAccion();
                            return true;
                        }
                        case java.awt.event.KeyEvent.VK_DOWN, java.awt.event.KeyEvent.VK_S -> {
                            controlador.mover(Direccion.ABAJO);
                            trasAccion();
                            return true;
                        }
                        case java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_A -> {
                            controlador.mover(Direccion.IZQUIERDA);
                            trasAccion();
                            return true;
                        }
                        case java.awt.event.KeyEvent.VK_RIGHT, java.awt.event.KeyEvent.VK_D -> {
                            controlador.mover(Direccion.DERECHA);
                            trasAccion();
                            return true;
                        }
                        case java.awt.event.KeyEvent.VK_E -> {
                            controlador.esperar();
                            trasAccion();
                            return true;
                        }
                        case java.awt.event.KeyEvent.VK_U -> {
                            usarObjetoSeleccionado();
                            return true;
                        }
                        default -> {
                            return false;
                        }
                    }
                });
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);

        if (!iniciar()) {
            controlador.cerrarSonido();
            frame.dispose();
            return;
        }
        iniciado = true;
        refrescar();
    }

    private void usarObjetoSeleccionado() {
        Object elegido = objetos.getSelectedItem();
        if (elegido == null && objetos.getItemCount() > 0) {
            elegido = objetos.getItemAt(0);
        }
        controlador.usar(elegido == null ? "" : elegido.toString());
        trasAccion();
    }

    public void setVisible(boolean visible) {
        frame.setVisible(visible);
    }

    private JButton boton(String texto, Runnable accion) {
        JButton boton = new JButton(texto);
        boton.setFocusable(false);
        boton.addActionListener(e -> {
            accion.run();
            trasAccion();
        });
        return boton;
    }

    private void enlazarTeclas() {
        enlazar("W", () -> controlador.mover(Direccion.ARRIBA));
        enlazar("S", () -> controlador.mover(Direccion.ABAJO));
        enlazar("A", () -> controlador.mover(Direccion.IZQUIERDA));
        enlazar("D", () -> controlador.mover(Direccion.DERECHA));
        enlazar("UP", () -> controlador.mover(Direccion.ARRIBA));
        enlazar("DOWN", () -> controlador.mover(Direccion.ABAJO));
        enlazar("LEFT", () -> controlador.mover(Direccion.IZQUIERDA));
        enlazar("RIGHT", () -> controlador.mover(Direccion.DERECHA));
        enlazar("E", controlador::esperar);
        enlazar("R", () -> controlador.rutaTexto());
        enlazar("I", () -> controlador.inventarioTexto());
        enlazar("G", controlador::guardar);
    }

    private void enlazar(String tecla, Runnable accion) {
        JComponent raiz = frame.getRootPane();
        raiz.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(tecla), tecla);
        raiz.getActionMap().put(tecla, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                accion.run();
                trasAccion();
            }
        });
    }

    private boolean iniciar() {
        if (controlador.hayPartidaGuardada()) {
            Object[] opciones = {"Cargar partida", "Partida nueva", "Salir"};
            int respuesta = JOptionPane.showOptionDialog(frame,
                    "Hay una partida guardada en " + controlador.getRutaPartida() + ".",
                    "JavaEdition", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                    null, opciones, opciones[0]);
            if (respuesta == 0) {
                boolean ok = controlador.cargarPartida();
                if (ok) {
                    tablero.setMundo(controlador.getPartida().getMundo());
                    ultimoPaso = -1;

                    rankingRegistrado = controlador.estaTerminada();

                    if (controlador.estaTerminada()) {
                        JOptionPane.showMessageDialog(
                                frame,
                                controlador.getMensaje(),
                                "Partida finalizada",
                                JOptionPane.INFORMATION_MESSAGE);
                    }
                }
                return ok;
            }
            if (respuesta == 2) {
                return false;
            }
        }

        Object[] dificultades = {"Fácil", "Medio", "Difícil", "Salir"};
        int respuesta = JOptionPane.showOptionDialog(frame,
                "Elegí la dificultad:", "JavaEdition",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, dificultades, dificultades[1]);
        if (respuesta < 0 || respuesta == 3) {
            return false;
        }
        Dificultad[] valores = {Dificultad.FACIL, Dificultad.MEDIO, Dificultad.DIFICIL};
        controlador.nuevaPartida(valores[respuesta]);
        if (controlador.getPartida() != null) {
            tablero.setMundo(controlador.getPartida().getMundo());
            ultimoPaso = -1;
        }
        return controlador.getPartida() != null;
    }

    private void trasAccion() {
        if (controlador.estaTerminada() && !rankingRegistrado) {
            rankingRegistrado = true;
            controlador.guardar();
            String nombre = JOptionPane.showInputDialog(frame,
                    "Nombre para el ranking:", "Jugador");
            String mensajeFinal = controlador.resultado();
            if (nombre != null) {
                String top = controlador.registrarEnRanking(nombre);
                mensajeFinal += "\n\n" + top;
            } else {
                mensajeFinal += "\n\nNo se registro en el ranking.";
            }
            JOptionPane.showMessageDialog(frame,
                    mensajeFinal,
                    "Partida terminada", JOptionPane.INFORMATION_MESSAGE);
        }

        refrescar();
    }

    private void refrescar() {
        if (controlador.getPartida() != null) {
            Heroe heroe = controlador.getPartida().getHeroe();
            int paso = controlador.getPartida().getAgenda().getPasoActual();
            tablero.mostrarPartida(controlador.getPartida().planoActual(), heroe, paso);

            if (paso != ultimoPaso) {
                registrador.mostrarPartida(controlador.getPartida().planoActual(), heroe, paso);
                ultimoPaso = paso;
            }

            Puntaje puntaje = controlador.getPuntaje();
            estado.setText("Tablero " + heroe.getUbicacion().tablero()
                    + " | Piso " + heroe.getUbicacion().piso()
                    + " | Dificultad: " + controlador.getPartida().getDificultad()
                    + "\nEnergía: " + heroe.getEnergia()
                    + " | Cofres: " + heroe.getCofresAbiertos()
                    + " | Pasos: " + paso
                    + (puntaje == null ? "" : " | Puntaje: " + puntaje.valor()));
            actualizarObjetos(heroe);
        } else {
            estado.setText("Sin partida.");
        }
        mensajes.setText(controlador.getMensaje());
        mensajes.setCaretPosition(0);
        tablero.revalidate();
    }

    private void actualizarObjetos(Heroe heroe) {
        Object seleccionado = objetos.getSelectedItem();
        List<String> ids = new ArrayList<>(heroe.getInventario().keySet());
        java.util.Collections.sort(ids);
        objetos.setModel(new DefaultComboBoxModel<>(ids.toArray(new String[0])));
        if (seleccionado != null && ids.contains(seleccionado.toString())) {
            objetos.setSelectedItem(seleccionado.toString());
        } else if (!ids.isEmpty()) {
            objetos.setSelectedIndex(0);
        }
    }

    private void salir() {
        controlador.guardar();
        controlador.cerrarSonido();
        frame.dispose();
    }
}