package es.caib.comanda.estadistica.logic.intf.model.enumerats;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests per a TableColumnsEnum")
class TableColumnsEnumTest {

    @Test
    @DisplayName("isDiaria: només per FIRST_SEEN, LAST_SEEN, INITIAL, FINAL i DIFFERENCE")
    void isDiaria() {
        Set<TableColumnsEnum> esperats = EnumSet.of(FIRST_SEEN, LAST_SEEN, INITIAL, FINAL, DIFFERENCE);
        for (TableColumnsEnum v : values()) {
            assertEquals(esperats.contains(v), v.isDiaria(), v.name());
        }
    }

    @Test
    @DisplayName("isIgnoraDiesSenseDades: només per AVERAGE, MAX, MIN, INITIAL, FINAL i DIFFERENCE")
    void isIgnoraDiesSenseDades() {
        Set<TableColumnsEnum> esperats = EnumSet.of(AVERAGE, MAX, MIN, INITIAL, FINAL, DIFFERENCE);
        for (TableColumnsEnum v : values()) {
            assertEquals(esperats.contains(v), v.isIgnoraDiesSenseDades(), v.name());
        }
    }

    @Test
    @DisplayName("isUnitatAgregacioPermesa: només per AVERAGE, MAX i MIN")
    void isUnitatAgregacioPermesa() {
        Set<TableColumnsEnum> esperats = EnumSet.of(AVERAGE, MAX, MIN);
        for (TableColumnsEnum v : values()) {
            assertEquals(esperats.contains(v), v.isUnitatAgregacioPermesa(), v.name());
        }
    }

    @Test
    @DisplayName("getResultAlias: àlies de resultat per a cada agregació")
    void getResultAlias() {
        assertEquals("total_sum", SUM.getResultAlias());
        assertEquals("total_sum", PERCENTAGE.getResultAlias());
        assertEquals("average_result", AVERAGE.getResultAlias());
        assertEquals("first_seen", FIRST_SEEN.getResultAlias());
        assertEquals("last_seen", LAST_SEEN.getResultAlias());
        assertEquals("max_result", MAX.getResultAlias());
        assertEquals("min_result", MIN.getResultAlias());
        assertEquals("initial_result", INITIAL.getResultAlias());
        assertEquals("final_result", FINAL.getResultAlias());
        assertEquals("difference_result", DIFFERENCE.getResultAlias());
    }
}
