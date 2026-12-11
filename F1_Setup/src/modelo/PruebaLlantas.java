package modelo;

import java.util.Locale;

import modelo.Tuning.Track;

public final class PruebaLlantas extends PruebaReglaje {
    private static final long serialVersionUID = 1L;

    private final double temperaturaPromedio;

    public PruebaLlantas(String nombre, Track circuito, double tiempoReferencia, double tiempoPrueba,
                        boolean comparable, double temperaturaPromedio) {
        super(nombre, circuito, tiempoReferencia, tiempoPrueba, comparable);
        this.temperaturaPromedio = temperaturaPromedio;
        validarMetrica();
    }

    public double temperaturaPromedio() {
        return temperaturaPromedio;
    }

    @Override
    public String tipo() {
        return "Llantas";
    }

    @Override
    public String metrica() {
        return "Temperatura promedio (°C)";
    }

    @Override
    public double valorMetrica() {
        return temperaturaPromedio;
    }

    @Override
    public String generarResumen() {
        return String.format(Locale.ROOT, "Temperatura promedio de %.1f °C. %s", temperaturaPromedio,
            resumenComparacion());
    }

    @Override
    protected void validarMetrica() {
        validarPositivo(temperaturaPromedio, "La temperatura promedio");
    }
}
