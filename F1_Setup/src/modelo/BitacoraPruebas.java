package modelo;

import java.util.ArrayList;
import java.util.List;

public final class BitacoraPruebas {
    private ArrayList<PruebaReglaje> registros = new ArrayList<>();

    public List<PruebaReglaje> registros() {
        return List.copyOf(registros);
    }

    public void registrar(PruebaReglaje prueba) {
        validarRegistro(prueba);
        registros.add(prueba);
    }

    public void modificar(int indice, PruebaReglaje prueba) {
        validarRegistro(prueba);
        registros.set(indice, prueba);
    }

    public void eliminar(int indice) {
        registros.remove(indice);
    }

    public void reemplazar(List<PruebaReglaje> pruebas) {
        ArrayList<PruebaReglaje> revisadas = new ArrayList<>(pruebas);
        for (PruebaReglaje prueba : revisadas) {
            validarRegistro(prueba);
        }
        registros = revisadas;
    }

    public int comparables() {
        int cantidad = 0;
        for (PruebaReglaje prueba : registros) {
            if (prueba.comparable()) {
                cantidad++;
            }
        }
        return cantidad;
    }

    public double promedioMejora() {
        int cantidad = comparables();
        double promedio = 0.0;
        if (cantidad > 0) {
            for (PruebaReglaje prueba : registros) {
                if (prueba.comparable()) {
                    promedio += prueba.mejoraSegundos() / cantidad;
                }
            }
        }
        return promedio;
    }

    static void validarRegistro(IValidable prueba) {
        if (prueba == null) {
            throw new IllegalArgumentException("Se esperaba una prueba.");
        }
        prueba.validar();
    }
}
