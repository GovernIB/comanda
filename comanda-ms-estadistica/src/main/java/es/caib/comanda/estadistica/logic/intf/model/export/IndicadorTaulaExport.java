package es.caib.comanda.estadistica.logic.intf.model.export;

import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Classe per exportar un IndicadorTaula.
 *
 * @author Límit Tecnologies
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IndicadorTaulaExport implements Serializable {

    @javax.validation.constraints.NotBlank
    private String indicadorCodi;
    @javax.validation.constraints.NotNull
    private TableColumnsEnum agregacio;
    private PeriodeUnitat unitatAgregacio;
    @javax.validation.constraints.Size(max = 64)
    private String titol;
    private IndicadorRolEnum rol;

}
