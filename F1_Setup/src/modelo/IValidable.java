package modelo;

/** Contrato para objetos cuyos datos pueden validarse antes de usarlos. */
@FunctionalInterface
public interface IValidable {
    void validar();
}
