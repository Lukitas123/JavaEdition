package vista;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import librerias.JuegoVisual;
import librerias.Tecla;
import entidades.cofres.Cofre;
import entidades.monstruos.Monstruo;
import modelo.Heroe;
import modelo.Plano;
import modelo.Posicion;
import modelo.EfectosPlano;


/** Vista que muestra la partida en una ventana, usando JuegoVisual */
public class VistaGrafica implements Vista{
    private static final int TAMANIO_CELDA_POR_DEFECTO = 100;
    private static final String[] CARPETAS_SPRITES ={"sprites", "JavaEdition/app/sprites"};

    private final int tamanioCelda;
    private final int energiaMaxima;
    private final List<String> personajesEnPantalla = new ArrayList<>();
    private JuegoVisual juego;

    /** Crea una vista con celdas del tamaño por defecto */
    public VistaGrafica(int energiaMaxima){
        if (energiaMaxima <= 0){
            throw new IllegalArgumentException("La energia maxima debe ser mayor que 0");
        }
        this.tamanioCelda=TAMANIO_CELDA_POR_DEFECTO;
        this.energiaMaxima=energiaMaxima;
    }

    /** Crea una vista con el tamaño de celda y la energia maxima */
    public VistaGrafica(int tamanioCelda, int energiaMaxima){
        if (tamanioCelda < 8 || energiaMaxima <= 0){
            throw new IllegalArgumentException("La celda debe medir al menos 8 pixeles y la energia maxima ser mayor que 0");
        }
        this.tamanioCelda = tamanioCelda;
        this.energiaMaxima = energiaMaxima;
    }

    /** Redibuja el plano, las entidades y la barra de mensaje con la energia y el paso */
    @Override
    public void mostrarPartida(Plano plano, Heroe heroe, int numeroPaso){
        if (juego == null){
            juego = abrirVentana(plano);
        }
        juego.cargar(construirGrilla(plano));
        quitarPersonajes();
        dibujarEntidades(plano, heroe);
        juego.mostrarMensaje("energia: " + heroe.getEnergia() + " / " + energiaMaxima + "   Paso: " + numeroPaso);
    }

    /** Espera una tecla en la ventana y la traduce al caracter que usa el juego */
    @Override
    public char leerTecla() {
        if (juego == null) {
            throw new IllegalStateException("Primero hay que llamar a mostrarPartida");
        }
        Tecla tecla = juego.esperarTecla();
        if (tecla == Tecla.ESCAPE || tecla == Tecla.CERRAR) {
            return 'q';
        }
        if (tecla == Tecla.ESPACIO) {
            return 'e';
        }
        if (tecla == Tecla.ENTER) {
            return 'u';
        }
        if (tecla == Tecla.RETROCESO) {
            return 'g';
        }
        if (tecla.esDireccion()) {
            if (tecla.deltaFila() < 0) {
                return 'w';
            }
            if (tecla.deltaFila() > 0) {
                return 's';
            }
            if (tecla.deltaColumna() < 0) {
                return 'a';
            }
            return 'd';
        }
        return ' ';
    }

    /** Cierra la ventana si esta abierta */
    @Override
    public void cerrar(){
        if (juego != null){
            juego.cerrar();
        }
    }

    /** Pasa el plano a una grilla de simbolos: 
     *# pared 
     *. piso 
     *~ agua
     *^ lava
     *S salida.
     */
    static String[] construirGrilla(Plano plano){
        String[] grilla = new String[plano.getFilas()];
        for (int fila = 1; fila <= plano.getFilas(); fila++){
            StringBuilder texto = new StringBuilder();
            for (int colum = 1; colum <= plano.getColumnas(); colum++){
                texto.append(simboloDe(plano, new Posicion(fila, colum)));
            }
            grilla[fila - 1] = texto.toString();
        }
        return grilla;
    }

    /** Elige el simbolo de una celda: la salida tiene prioridad sobre el terreno */
    private static char simboloDe(Plano plano, Posicion posicion){
        if (plano.tieneSalida() && posicion.equals(plano.getSalida())){
            return 'S';
        }
        return switch (plano.terrenoEn(posicion)){
            case PARED -> '#';
            case PISO -> '.';
            case AGUA -> '~';
            case LAVA -> '^';
        };
    }

    /** Abre la ventana con el tamaño del plano y define como se ve cada simbolo */
    private JuegoVisual abrirVentana(Plano plano){
        JuegoVisual ventana = new JuegoVisual("La fuga de la mazmorra",
                plano.getFilas(), plano.getColumnas(), tamanioCelda);
        definirSimbolo(ventana, '#', "PARED", Color.GRAY);
        definirSimbolo(ventana, '.', "PISO", Color.LIGHT_GRAY);
        definirSimbolo(ventana, '~', "AGUA", Color.BLUE);
        definirSimbolo(ventana, '^', "LAVA", Color.RED);
        definirSimbolo(ventana, 'S', "SALIDA", Color.YELLOW);
        ventana.mostrar();
        return ventana;
    }

    /** Busca NOMBRE.png. Devuelve null si no esta en ninguna. */
    private static Path buscarSprite(String nombre){
        for (String carpeta : CARPETAS_SPRITES){
            Path imagen = Path.of(carpeta, nombre + ".png");
            if (Files.isRegularFile(imagen)){
                return imagen;
            }
        }
        return null;
    }

    /** Busca NOMBRE_variante.png. Si no existe, directamente busca NOMBRE.png. Devuelve null si no hay ninguno */
    private static Path buscarSpriteConVariante(String nombre, String variante){
        if (variante != null) {
            Path conVariante = buscarSprite(nombre + "_" + variante);
            if (conVariante != null) {
                return conVariante;
            }
        }
        return buscarSprite(nombre);
    }

    /** Usa la imagen NOMBRE.png si existe, y si no, el color de respaldo. */
    private void definirSimbolo(JuegoVisual ventana, char simbolo, String nombre, Color respaldo){
        Path imagen = buscarSprite(nombre);
        if (imagen != null){
            ventana.definirCelda(simbolo, imagen);
        } else{
            ventana.definirCelda(simbolo, respaldo);
        }
    }

    /** Agrega cofres, monstruos y heroe como personajes */
    private void dibujarEntidades(Plano plano, Heroe heroe){
        for (int i = 0; i < plano.getCofres().size(); i++){
            Cofre cofre = plano.getCofres().get(i);
            agregarPersonaje("cofre-" + i, cofre.getTipo(), null ,new Color(139, 69, 19), cofre.getPosicion());
        }
        for (int i = 0; i < plano.getMonstruos().size(); i++){
            Monstruo monstruo = plano.getMonstruos().get(i);
            String variante = null;
            if (monstruo.estaDormido()){
                variante="dormido";
            }
            agregarPersonaje("monstruo-" + i, monstruo.getTipo(), variante, Color.MAGENTA, monstruo.getPosicion());
        }
        agregarPersonaje("heroe", "Heroe", null, Color.ORANGE, heroe.getUbicacion().posicion());
    }

    /** Agrega un personaje con su sprite si existe, si no va como un circulo de color */
    private void agregarPersonaje(String nombre, String sprite,String variante, Color porDefecto, Posicion posicion){
        Path imagen = buscarSpriteConVariante(sprite,variante);
        if (imagen != null){
            juego.agregarPersonaje(nombre, imagen, posicion.fila(), posicion.columna());
        } else{
            juego.agregarPersonaje(nombre, porDefecto, posicion.fila(), posicion.columna());
        }
        personajesEnPantalla.add(nombre);
    }

    /** Saca de la ventana los personajes del paso anterior */
    private void quitarPersonajes(){
        for (String nombre : personajesEnPantalla){
            juego.quitarPersonaje(nombre);
        }
        personajesEnPantalla.clear();
    }
}