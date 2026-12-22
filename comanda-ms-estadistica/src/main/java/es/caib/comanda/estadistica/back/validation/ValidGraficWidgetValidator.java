package es.caib.comanda.estadistica.back.validation;

import es.caib.comanda.estadistica.back.intf.validation.ValidGraficWidget;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaGraficWidget;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@RequiredArgsConstructor
public class ValidGraficWidgetValidator extends ValidWidgetValidator implements ConstraintValidator<ValidGraficWidget, EstadisticaGraficWidget> {

    private static final String MSG_CAMP_OBLIGATORI = "es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator.campObligatori";
    private static final String MSG_PERCENTATGE_MIX = "es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator.indicadorsInfo.agregacio.percentatgeMix";
    private static final String MSG_AGREGACIO_NO_PERMESA = "es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator.agregacio.noPermesa";
    private static final String MSG_UNITAT_SUPERIOR_TEMPS = "es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator.unitatAgregacio.superiorATemps";
    private static final String MSG_TIPUS_GRAFIC_NO_SUPORTAT = "es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator.tipusGrafic.noSuportat";

    private final MessageSource messageSource;

    @Override
    public void initialize(final ValidGraficWidget constraintAnnotation) {
        ConstraintValidator.super.initialize(constraintAnnotation);
        super.initializeLocale(messageSource);
    }

    @Override
    public boolean isValid(EstadisticaGraficWidget widget, ConstraintValidatorContext context) {
        boolean isValid = true;
        context.disableDefaultConstraintViolation();

        isValid = validatePeriode(widget, context) && isValid;
        isValid = validateTipusGrafic(widget, context) && isValid;
        isValid = validateTipusDades(widget, context) && isValid;
        isValid = validateIndicadorsInfo(widget, context) && isValid;

        return isValid;
    }

    private boolean validateTipusGrafic(EstadisticaGraficWidget widget, ConstraintValidatorContext context) {
        TipusGraficEnum tipus = widget.getTipusGrafic();
        if (TipusGraficEnum.SCATTER_CHART.equals(tipus) || TipusGraficEnum.HEATMAP_CHART.equals(tipus)) {
            addConstraintViolation(context, MSG_TIPUS_GRAFIC_NO_SUPORTAT, "tipusGrafic");
            return false;
        }
        return true;
    }

    private boolean validateTipusDades(EstadisticaGraficWidget widget, ConstraintValidatorContext context) {
        if (widget.getTipusDades() == null) return true;

        boolean isValid = true;
        boolean aplicaTempsAgrupacio = !TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(widget.getTipusDades())
                || !Boolean.TRUE.equals(widget.getAgruparPerDimensioDescomposicio());

        if (aplicaTempsAgrupacio) {
            isValid = validateField(widget.getTempsAgrupacio() != null, context, "tempsAgrupacio", MSG_CAMP_OBLIGATORI);
        }

        if (TipusGraficDataEnum.UN_INDICADOR.equals(widget.getTipusDades()) || TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(widget.getTipusDades())) {
            isValid = validateField(widget.getIndicador() != null, context, "indicador", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateField(widget.getAgregacio() != null, context, "agregacio", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), widget.getAgregacio(), context, "agregacio") && isValid;

            if (TableColumnsEnum.AVERAGE.equals(widget.getAgregacio())) {
                isValid = validateField(widget.getUnitatAgregacio() != null, context, "unitatAgregacio", MSG_CAMP_OBLIGATORI) && isValid;
            }
            if (aplicaTempsAgrupacio) {
                isValid = validateUnitatNoSuperiorATemps(widget.getAgregacio(), widget.getUnitatAgregacio(), widget.getTempsAgrupacio(), context, "unitatAgregacio") && isValid;
            }
            if (TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(widget.getTipusDades())) {
                isValid = validateField(widget.getDescomposicioDimensio() != null, context, "descomposicioDimensio", MSG_CAMP_OBLIGATORI) && isValid;
            }
        } else if (TipusGraficDataEnum.VARIS_INDICADORS.equals(widget.getTipusDades())) {
            isValid = validateField(widget.getIndicadorsInfo() != null && !widget.getIndicadorsInfo().isEmpty(), context, "indicadorsInfo[0].indicador", MSG_CAMP_OBLIGATORI) && isValid;
        } else if (TipusGraficDataEnum.DOS_INDICADORS.equals(widget.getTipusDades())) {
            isValid = validateField(widget.getIndicador() != null, context, "indicador", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateField(widget.getAgregacio() != null, context, "agregacio", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), widget.getAgregacio(), context, "agregacio") && isValid;
            if (TableColumnsEnum.AVERAGE.equals(widget.getAgregacio())) {
                isValid = validateField(widget.getUnitatAgregacio() != null, context, "unitatAgregacio", MSG_CAMP_OBLIGATORI) && isValid;
            }
            isValid = validateUnitatNoSuperiorATemps(widget.getAgregacio(), widget.getUnitatAgregacio(), widget.getTempsAgrupacio(), context, "unitatAgregacio") && isValid;

            isValid = validateField(widget.getIndicadorMax() != null, context, "indicadorMax", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateField(widget.getAgregacioMax() != null, context, "agregacioMax", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), widget.getAgregacioMax(), context, "agregacioMax") && isValid;
            if (TableColumnsEnum.AVERAGE.equals(widget.getAgregacioMax())) {
                isValid = validateField(widget.getUnitatAgregacioMax() != null, context, "unitatAgregacioMax", MSG_CAMP_OBLIGATORI) && isValid;
            }
            isValid = validateUnitatNoSuperiorATemps(widget.getAgregacioMax(), widget.getUnitatAgregacioMax(), widget.getTempsAgrupacio(), context, "unitatAgregacioMax") && isValid;
        }

        return isValid;
    }

    private boolean validateIndicadorsInfo(EstadisticaGraficWidget widget, ConstraintValidatorContext context) {
        if (widget.getIndicadorsInfo() == null || widget.getIndicadorsInfo().isEmpty()) return true;
        if (!TipusGraficDataEnum.VARIS_INDICADORS.equals(widget.getTipusDades())) return true;

        AtomicBoolean isValid = new AtomicBoolean(true);

        List<IndicadorTaula> indicadorsInfo = widget.getIndicadorsInfo();
        for (int i = 0; i < indicadorsInfo.size(); i++) {
            IndicadorTaula ind = indicadorsInfo.get(i);
            isValid.set(validateField(ind.getIndicador() != null && ind.getIndicador().getId() != null, context, "indicadorsInfo[" + i + "].indicador", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateField(ind.getTitol() != null && !ind.getTitol().isEmpty(), context, "indicadorsInfo[" + i + "].titol", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateField(ind.getAgregacio() != null, context, "indicadorsInfo[" + i + "].agregacio", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), ind.getAgregacio(), context, "indicadorsInfo[" + i + "].agregacio") && isValid.get());
            isValid.set(validateField(!TableColumnsEnum.AVERAGE.equals(ind.getAgregacio()) || ind.getUnitatAgregacio() != null, context, "indicadorsInfo[" + i + "].unitatAgregacio", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateUnitatNoSuperiorATemps(ind.getAgregacio(), ind.getUnitatAgregacio(), widget.getTempsAgrupacio(), context, "indicadorsInfo[" + i + "].unitatAgregacio") && isValid.get());
        }

        boolean hasPercentage = widget.getIndicadorsInfo().stream().anyMatch(ind -> TableColumnsEnum.PERCENTAGE.equals(ind.getAgregacio()));
        boolean hasNonPercentage = widget.getIndicadorsInfo().stream().anyMatch(ind -> ind.getAgregacio() != null && !TableColumnsEnum.PERCENTAGE.equals(ind.getAgregacio()));

        if (hasPercentage && hasNonPercentage) {
            for (int i = 0; i < indicadorsInfo.size(); i++) {
                if (TableColumnsEnum.PERCENTAGE.equals(indicadorsInfo.get(i).getAgregacio())) {
                    addConstraintViolation(context, MSG_PERCENTATGE_MIX, "indicadorsInfo[" + i + "].agregacio");
                }
            }
            isValid.set(false);
        }

        return isValid.get();
    }

    private boolean validateAgregacioGrafic(TipusGraficEnum tipusGrafic, TipusGraficDataEnum tipusDades,
                                            TableColumnsEnum agregacio, ConstraintValidatorContext context, String node) {
        if (agregacio == null) return true;
        if (TableColumnsEnum.FIRST_SEEN.equals(agregacio) || TableColumnsEnum.LAST_SEEN.equals(agregacio)) {
            addConstraintViolation(context, MSG_AGREGACIO_NO_PERMESA, node);
            return false;
        }
        if (TableColumnsEnum.DIFFERENCE.equals(agregacio)
                && (TipusGraficEnum.PIE_CHART.equals(tipusGrafic) || TipusGraficEnum.GAUGE_CHART.equals(tipusGrafic))) {
            addConstraintViolation(context, MSG_AGREGACIO_NO_PERMESA, node);
            return false;
        }
        if (TableColumnsEnum.PERCENTAGE.equals(agregacio) && TipusGraficDataEnum.DOS_INDICADORS.equals(tipusDades)) {
            addConstraintViolation(context, MSG_AGREGACIO_NO_PERMESA, node);
            return false;
        }
        return true;
    }

    private boolean validateUnitatNoSuperiorATemps(TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio,
                                                   PeriodeUnitat tempsAgrupacio, ConstraintValidatorContext context, String node) {
        if (agregacio == null || !agregacio.isUnitatAgregacioPermesa() || unitatAgregacio == null || tempsAgrupacio == null) {
            return true;
        }
        if (getPeriodLevel(unitatAgregacio) > getPeriodLevel(tempsAgrupacio)) {
            addConstraintViolation(context, MSG_UNITAT_SUPERIOR_TEMPS, node);
            return false;
        }
        return true;
    }

    private static int getPeriodLevel(PeriodeUnitat unitat) {
        switch (unitat) {
            case DIA: return 1;
            case SETMANA: return 2;
            case MES: return 3;
            case TRIMESTRE: return 4;
            case ANY: return 5;
            default: return 0;
        }
    }

}
