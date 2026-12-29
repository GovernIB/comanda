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
    private static final String MSG_TIPUS_DADES_NO_PERMES = "es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator.tipusDades.noPermes";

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

    public static boolean isTipusGraficNoSuportat(TipusGraficEnum tipus) {
        return TipusGraficEnum.SCATTER_CHART.equals(tipus) || TipusGraficEnum.HEATMAP_CHART.equals(tipus);
    }

    /**
     * Comprova la matriu de compatibilitat {@code (tipusGrafic, tipusDades)}, replicant la configuració del
     * frontend ({@code agregacions.ts#getHiddenTipusDadesForGrafic}).
     */
    public static boolean isTipusDadesCompatible(TipusGraficEnum tipusGrafic, TipusGraficDataEnum tipusDades) {
        if (tipusGrafic == null || tipusDades == null) {
            return true;
        }
        switch (tipusGrafic) {
            case PIE_CHART:
                return TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(tipusDades)
                        || TipusGraficDataEnum.VARIS_INDICADORS.equals(tipusDades);
            case BAR_CHART:
            case LINE_CHART:
                return !TipusGraficDataEnum.DOS_INDICADORS.equals(tipusDades);
            case SPARK_LINE_CHART:
                return TipusGraficDataEnum.UN_INDICADOR.equals(tipusDades);
            case GAUGE_CHART:
                return TipusGraficDataEnum.UN_INDICADOR.equals(tipusDades)
                        || TipusGraficDataEnum.DOS_INDICADORS.equals(tipusDades);
            case SCATTER_CHART:
            case HEATMAP_CHART:
                return false;
            default:
                return true;
        }
    }

    private boolean validateTipusGrafic(EstadisticaGraficWidget widget, ConstraintValidatorContext context) {
        TipusGraficEnum tipus = widget.getTipusGrafic();
        if (isTipusGraficNoSuportat(tipus)) {
            addConstraintViolation(context, MSG_TIPUS_GRAFIC_NO_SUPORTAT, "tipusGrafic");
            return false;
        }
        return true;
    }

    /**
     * Indica si l'agrupació temporal ({@code tempsAgrupacio}) aplica al gràfic. {@code GAUGE_CHART} i
     * {@code PIE_CHART} agreguen directament sobre tot el període (ignoren {@code tempsAgrupacio}), i
     * {@code UN_INDICADOR_AMB_DESCOMPOSICIO} amb {@code agruparPerDimensioDescomposicio=true} tampoc no
     * agrupa per temps.
     */
    public static boolean aplicaTempsAgrupacio(TipusGraficEnum tipusGrafic,
                                               TipusGraficDataEnum tipusDades,
                                               Boolean agruparPerDimensioDescomposicio) {
        if (TipusGraficEnum.GAUGE_CHART.equals(tipusGrafic) || TipusGraficEnum.PIE_CHART.equals(tipusGrafic)) {
            return false;
        }
        return !TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(tipusDades)
                || !Boolean.TRUE.equals(agruparPerDimensioDescomposicio);
    }

    private boolean validateTipusDades(EstadisticaGraficWidget widget, ConstraintValidatorContext context) {
        if (widget.getTipusDades() == null) return true;

        boolean isValid = true;
        if (!isTipusGraficNoSuportat(widget.getTipusGrafic())
                && !isTipusDadesCompatible(widget.getTipusGrafic(), widget.getTipusDades())) {
            addConstraintViolation(context, MSG_TIPUS_DADES_NO_PERMES, "tipusDades");
            isValid = false;
        }
        boolean aplicaTempsAgrupacio = aplicaTempsAgrupacio(
                widget.getTipusGrafic(), widget.getTipusDades(), widget.getAgruparPerDimensioDescomposicio());

        if (aplicaTempsAgrupacio) {
            isValid = validateField(widget.getTempsAgrupacio() != null, context, "tempsAgrupacio", MSG_CAMP_OBLIGATORI) && isValid;
        }

        if (TipusGraficDataEnum.UN_INDICADOR.equals(widget.getTipusDades()) || TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(widget.getTipusDades())) {
            isValid = validateField(widget.getIndicador() != null && widget.getIndicador().getId() != null, context, "indicador", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateField(widget.getAgregacio() != null, context, "agregacio", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), aplicaTempsAgrupacio, widget.getTempsAgrupacio(), widget.getAgregacio(), context, "agregacio") && isValid;

            if (TableColumnsEnum.AVERAGE.equals(widget.getAgregacio())) {
                isValid = validateField(widget.getUnitatAgregacio() != null, context, "unitatAgregacio", MSG_CAMP_OBLIGATORI) && isValid;
            }
            if (aplicaTempsAgrupacio) {
                isValid = validateUnitatNoSuperiorATemps(widget.getAgregacio(), widget.getUnitatAgregacio(), widget.getTempsAgrupacio(), context, "unitatAgregacio") && isValid;
            }
            if (TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(widget.getTipusDades())) {
                isValid = validateField(widget.getDescomposicioDimensio() != null && widget.getDescomposicioDimensio().getId() != null, context, "descomposicioDimensio", MSG_CAMP_OBLIGATORI) && isValid;
            }
        } else if (TipusGraficDataEnum.VARIS_INDICADORS.equals(widget.getTipusDades())) {
            isValid = validateField(widget.getIndicadorsInfo() != null && !widget.getIndicadorsInfo().isEmpty(), context, "indicadorsInfo[0].indicador", MSG_CAMP_OBLIGATORI) && isValid;
        } else if (TipusGraficDataEnum.DOS_INDICADORS.equals(widget.getTipusDades())) {
            isValid = validateField(widget.getIndicador() != null && widget.getIndicador().getId() != null, context, "indicador", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateField(widget.getAgregacio() != null, context, "agregacio", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), aplicaTempsAgrupacio, widget.getTempsAgrupacio(), widget.getAgregacio(), context, "agregacio") && isValid;
            if (TableColumnsEnum.AVERAGE.equals(widget.getAgregacio())) {
                isValid = validateField(widget.getUnitatAgregacio() != null, context, "unitatAgregacio", MSG_CAMP_OBLIGATORI) && isValid;
            }
            if (aplicaTempsAgrupacio) {
                isValid = validateUnitatNoSuperiorATemps(widget.getAgregacio(), widget.getUnitatAgregacio(), widget.getTempsAgrupacio(), context, "unitatAgregacio") && isValid;
            }

            isValid = validateField(widget.getIndicadorMax() != null && widget.getIndicadorMax().getId() != null, context, "indicadorMax", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateField(widget.getAgregacioMax() != null, context, "agregacioMax", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), aplicaTempsAgrupacio, widget.getTempsAgrupacio(), widget.getAgregacioMax(), context, "agregacioMax") && isValid;
            if (TableColumnsEnum.AVERAGE.equals(widget.getAgregacioMax())) {
                isValid = validateField(widget.getUnitatAgregacioMax() != null, context, "unitatAgregacioMax", MSG_CAMP_OBLIGATORI) && isValid;
            }
            if (aplicaTempsAgrupacio) {
                isValid = validateUnitatNoSuperiorATemps(widget.getAgregacioMax(), widget.getUnitatAgregacioMax(), widget.getTempsAgrupacio(), context, "unitatAgregacioMax") && isValid;
            }
            isValid = validateField(widget.getTipusValors() != null, context, "tipusValors", MSG_CAMP_OBLIGATORI) && isValid;
        }

        return isValid;
    }

    private boolean validateIndicadorsInfo(EstadisticaGraficWidget widget, ConstraintValidatorContext context) {
        if (widget.getIndicadorsInfo() == null || widget.getIndicadorsInfo().isEmpty()) return true;
        if (!TipusGraficDataEnum.VARIS_INDICADORS.equals(widget.getTipusDades())) return true;

        AtomicBoolean isValid = new AtomicBoolean(true);
        boolean aplicaTempsAgrupacio = aplicaTempsAgrupacio(
                widget.getTipusGrafic(), widget.getTipusDades(), widget.getAgruparPerDimensioDescomposicio());

        List<IndicadorTaula> indicadorsInfo = widget.getIndicadorsInfo();
        for (int i = 0; i < indicadorsInfo.size(); i++) {
            IndicadorTaula ind = indicadorsInfo.get(i);
            if (ind == null) {
                addConstraintViolation(context, MSG_CAMP_OBLIGATORI, "indicadorsInfo[" + i + "]");
                isValid.set(false);
                continue;
            }
            isValid.set(validateField(ind.getIndicador() != null && ind.getIndicador().getId() != null, context, "indicadorsInfo[" + i + "].indicador", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateField(ind.getTitol() != null && !ind.getTitol().isEmpty(), context, "indicadorsInfo[" + i + "].titol", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateField(ind.getAgregacio() != null, context, "indicadorsInfo[" + i + "].agregacio", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateAgregacioGrafic(widget.getTipusGrafic(), widget.getTipusDades(), aplicaTempsAgrupacio, widget.getTempsAgrupacio(), ind.getAgregacio(), context, "indicadorsInfo[" + i + "].agregacio") && isValid.get());
            isValid.set(validateField(!TableColumnsEnum.AVERAGE.equals(ind.getAgregacio()) || ind.getUnitatAgregacio() != null, context, "indicadorsInfo[" + i + "].unitatAgregacio", MSG_CAMP_OBLIGATORI) && isValid.get());
            if (aplicaTempsAgrupacio) {
                isValid.set(validateUnitatNoSuperiorATemps(ind.getAgregacio(), ind.getUnitatAgregacio(), widget.getTempsAgrupacio(), context, "indicadorsInfo[" + i + "].unitatAgregacio") && isValid.get());
            }
        }

        boolean hasPercentage = widget.getIndicadorsInfo().stream()
                .filter(java.util.Objects::nonNull)
                .anyMatch(ind -> TableColumnsEnum.PERCENTAGE.equals(ind.getAgregacio()));
        boolean hasNonPercentage = widget.getIndicadorsInfo().stream()
                .filter(java.util.Objects::nonNull)
                .anyMatch(ind -> ind.getAgregacio() != null && !TableColumnsEnum.PERCENTAGE.equals(ind.getAgregacio()));

        if (hasPercentage && hasNonPercentage) {
            for (int i = 0; i < indicadorsInfo.size(); i++) {
                IndicadorTaula ind = indicadorsInfo.get(i);
                if (ind != null && TableColumnsEnum.PERCENTAGE.equals(ind.getAgregacio())) {
                    addConstraintViolation(context, MSG_PERCENTATGE_MIX, "indicadorsInfo[" + i + "].agregacio");
                }
            }
            isValid.set(false);
        }

        return isValid.get();
    }

    private boolean validateAgregacioGrafic(TipusGraficEnum tipusGrafic, TipusGraficDataEnum tipusDades,
                                            boolean aplicaTempsAgrupacio, PeriodeUnitat tempsAgrupacio,
                                            TableColumnsEnum agregacio, ConstraintValidatorContext context, String node) {
        if (agregacio == null) return true;
        if (TableColumnsEnum.FIRST_SEEN.equals(agregacio) || TableColumnsEnum.LAST_SEEN.equals(agregacio)) {
            addConstraintViolation(context, MSG_AGREGACIO_NO_PERMESA, node);
            return false;
        }
        if (TableColumnsEnum.DIFFERENCE.equals(agregacio)
                && (TipusGraficEnum.PIE_CHART.equals(tipusGrafic)
                    || TipusGraficEnum.GAUGE_CHART.equals(tipusGrafic)
                    || (aplicaTempsAgrupacio && PeriodeUnitat.DIA.equals(tempsAgrupacio)))) {
            addConstraintViolation(context, MSG_AGREGACIO_NO_PERMESA, node);
            return false;
        }
        if (TableColumnsEnum.PERCENTAGE.equals(agregacio)
                && (TipusGraficEnum.GAUGE_CHART.equals(tipusGrafic) || TipusGraficDataEnum.DOS_INDICADORS.equals(tipusDades))) {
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
