package es.caib.comanda.estadistica.logic.intf.model.enumerats;

/**
 * Enumeració que defineix les diferents columnes disponibles en una taula de dades estadístiques.
 * <p>
 * Aquesta enumeració s'utilitza per identificar i categoritzar les diferents columnes que poden estar presents
 * en una taula de dades. Cada valor de l'enumeració representa un tipus específic d'informació estadística o mètrica.
 * <p>
 * Enumerats disponibles:
 * - SUM: Representa el valor total d'una determinada mètrica.
 * - PERCENTAGE: Percentatge associat als valors d'una columna.
 * - FIRST_SEEN: Data o moment de la primera aparició d'un registre o valor.
 * - LAST_SEEN: Data o moment de la darrera aparició d'un registre o valor.
 * - AVERAGE: Promig dels valors d'una columna o conjunt estadístic.
 * - MAX: Valor màxim diari dins el període.
 * - MIN: Valor mínim diari dins el període.
 * - INITIAL: Valor del primer dia amb dades del període.
 * - FINAL: Valor de l'últim dia amb dades del període.
 * - DIFFERENCE: Diferència entre el valor final i el valor inicial del període.
 * <p>
 * Objectiu: Proporcionar una llista enumerativa que permeti identificar de manera centralitzada i explícita les columnes
 * que poden aparèixer en operacions estadístiques o informes.
 *
 * @author Límit Tecnologies
 */
public enum TableColumnsEnum {
    //    COUNT,
    SUM,
    AVERAGE,
    PERCENTAGE,
    FIRST_SEEN,
    LAST_SEEN,
    MAX,
    MIN,
    INITIAL,
    FINAL,
    DIFFERENCE;

    /** Agregacions que es resolen a partir de les dades diàries (no de les mensuals). */
    public boolean isDiaria() {
        switch (this) {
            case FIRST_SEEN:
            case LAST_SEEN:
            case INITIAL:
            case FINAL:
            case DIFFERENCE:
                return true;
            default:
                return false;
        }
    }

    /** Agregacions que ignoren els dies sense dades. */
    public boolean isIgnoraDiesSenseDades() {
        switch (this) {
            case AVERAGE:
            case MAX:
            case MIN:
            case INITIAL:
            case FINAL:
            case DIFFERENCE:
                return true;
            default:
                return false;
        }
    }

    /** Agregacions que admeten una unitat d'agregació (subperíode). */
    public boolean isUnitatAgregacioPermesa() {
        return this == AVERAGE || this == MAX || this == MIN;
    }

    /** Àlies de la columna de resultat a les consultes SQL. */
    public String getResultAlias() {
        switch (this) {
            case AVERAGE:
                return "average_result";
            case FIRST_SEEN:
                return "first_seen";
            case LAST_SEEN:
                return "last_seen";
            case MAX:
                return "max_result";
            case MIN:
                return "min_result";
            case INITIAL:
                return "initial_result";
            case FINAL:
                return "final_result";
            case DIFFERENCE:
                return "difference_result";
            case SUM:
            case PERCENTAGE:
            default:
                return "total_sum";
        }
    }
}
