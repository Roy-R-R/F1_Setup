package modelo;

import java.util.List;

/** Entrega las celdas de cada fila para que el escritor les dé formato CSV. */
@FunctionalInterface
public interface IExportable {
    List<List<String>> filasCsv();
}
