package modelo;

import java.io.Serializable;
import java.util.List;
import java.util.Locale;

import modelo.Tuning.Track;

/** Datos compartidos por todas las pruebas de reglaje. Los tiempos se registran en segundos. */
public abstract class PruebaReglaje implements Serializable, IExportable, IValidable {
    private static final long serialVersionUID = 1L;

    private String nombre;
    private final Track circuito;
    private final double tiempoReferencia;
    private final double tiempoPrueba;
    private final boolean comparable;

    protected PruebaReglaje(String nombre, Track circuito, double tiempoReferencia, double tiempoPrueba,
                           boolean comparable) {
        setNombre(nombre);
        this.circuito = circuito;
        this.tiempoReferencia = tiempoReferencia;
        this.tiempoPrueba = tiempoPrueba;
        this.comparable = comparable;
        validarDatosComunes();
    }

    public String nombre() {
        return nombre;
    }

    public final void setNombre(String nombre) {
        this.nombre = nombreValidado(nombre);
    }

    public Track circuito() {
        return circuito;
    }

    public double tiempoReferencia() {
        return tiempoReferencia;
    }

    public double tiempoPrueba() {
        return tiempoPrueba;
    }

    public boolean comparable() {
        return comparable;
    }

    public double mejoraSegundos() {
        return comparable ? tiempoReferencia - tiempoPrueba : 0.0;
    }

    public abstract String tipo();

    public abstract String metrica();

    public abstract double valorMetrica();

    public abstract String generarResumen();

    protected abstract void validarMetrica();

    @Override
    public final void validar() {
        validarDatosComunes();
        validarMetrica();
    }

    private void validarDatosComunes() {
        nombreValidado(nombre);
        if (circuito == null) {
            throw new IllegalArgumentException("Selecciona un circuito para la prueba.");
        }
        validarPositivo(tiempoReferencia, "El tiempo de referencia");
        validarPositivo(tiempoPrueba, "El tiempo de la prueba");
    }

    private static String nombreValidado(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Escribe un nombre para la prueba.");
        }
        String limpio = nombre.strip();
        if (limpio.length() > 120) {
            throw new IllegalArgumentException("El nombre de la prueba admite hasta 120 caracteres.");
        }
        return limpio;
    }

    protected static void validarPositivo(double valor, String campo) {
        if (!Double.isFinite(valor) || valor <= 0) {
            throw new IllegalArgumentException(campo + " debe ser un número finito mayor que cero.");
        }
    }

    protected final String resumenComparacion() {
        if (!comparable) {
            return "Prueba sin comparación de tiempos.";
        }
        double mejora = mejoraSegundos();
        if (mejora == 0.0) {
            return "El tiempo fue igual al de referencia.";
        }
        String formato = mejora > 0.0 ? "Mejoró %.3f s frente a la referencia."
                                     : "Empeoró %.3f s frente a la referencia.";
        return String.format(Locale.ROOT, formato, Math.abs(mejora));
    }

    @Override
    public final List<List<String>> filasCsv() {
        return List.of(List.of(tipo(), nombre, circuito.name(), Double.toString(tiempoReferencia),
            Double.toString(tiempoPrueba), comparable ? "Sí" : "No", metrica(), Double.toString(valorMetrica()),
            comparable ? Double.toString(mejoraSegundos()) : "", generarResumen()));
    }
}
