package modelo;

import java.util.Locale;

import modelo.Tuning.Track;

public final class PruebaFrenos extends PruebaReglaje {
    private static final long serialVersionUID = 1L;

    private final double distanciaFrenado;

    public PruebaFrenos(String nombre, Track circuito, double tiempoReferencia, double tiempoPrueba,
                       boolean comparable, double distanciaFrenado) {
        super(nombre, circuito, tiempoReferencia, tiempoPrueba, comparable);
        this.distanciaFrenado = distanciaFrenado;
        validarMetrica();
    }

    public double distanciaFrenado() {
        return distanciaFrenado;
    }

    @Override
    public String tipo() {
        return "Frenos";
    }

    @Override
    public String metrica() {
        return "Distancia de frenado (m)";
    }

    @Override
    public double valorMetrica() {
        return distanciaFrenado;
    }

    @Override
    public String generarResumen() {
        return String.format(Locale.ROOT, "Distancia de frenado de %.1f m. %s", distanciaFrenado, resumenComparacion());
    }

    @Override
    protected void validarMetrica() {
        validarPositivo(distanciaFrenado, "La distancia de frenado");
    }
}
