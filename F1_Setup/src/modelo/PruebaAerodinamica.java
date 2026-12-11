package modelo;

import java.util.Locale;

import modelo.Tuning.Track;

public final class PruebaAerodinamica extends PruebaReglaje {
    private static final long serialVersionUID = 1L;

    private final double velocidadPunta;

    public PruebaAerodinamica(String nombre, Track circuito, double tiempoReferencia, double tiempoPrueba,
                             boolean comparable, double velocidadPunta) {
        super(nombre, circuito, tiempoReferencia, tiempoPrueba, comparable);
        this.velocidadPunta = velocidadPunta;
        validarMetrica();
    }

    public double velocidadPunta() {
        return velocidadPunta;
    }

    @Override
    public String tipo() {
        return "Aerodinámica";
    }

    @Override
    public String metrica() {
        return "Velocidad punta (km/h)";
    }

    @Override
    public double valorMetrica() {
        return velocidadPunta;
    }

    @Override
    public String generarResumen() {
        return String.format(Locale.ROOT, "Velocidad punta de %.1f km/h. %s", velocidadPunta, resumenComparacion());
    }

    @Override
    protected void validarMetrica() {
        validarPositivo(velocidadPunta, "La velocidad punta");
    }
}
