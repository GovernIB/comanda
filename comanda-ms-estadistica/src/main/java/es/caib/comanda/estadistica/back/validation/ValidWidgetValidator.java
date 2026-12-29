package es.caib.comanda.estadistica.back.validation;

import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAbsolutTipus;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeEspecificAny;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.periode.PresetPeriode;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaWidget;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalDate;
import java.time.Year;
import java.time.temporal.WeekFields;
import java.util.Locale;

@Slf4j
@NoArgsConstructor
public abstract class ValidWidgetValidator {

    protected static final String MSG_CAMP_OBLIGATORI = "es.caib.comanda.estadistica.back.validation.ValidWidgetValidator.campObligatori";
    protected static final String MSG_VALOR_INVALID = "es.caib.comanda.estadistica.back.validation.ValidWidgetValidator.valorInvalid";

    public static boolean requiresPresetCount(PresetPeriode preset) {
        if (preset == null) {
            return false;
        }
        switch (preset) {
            case DARRERS_N_DIES:
            case DARRERES_N_SETMANES:
            case DARRERS_N_MESOS:
            case DARRERS_N_TRIMESTRES:
            case DARRERS_N_ANYS:
                return true;
            default:
                return false;
        }
    }

    public static int getMaxSpecificPeriodForUnit(PeriodeUnitat unitat) {
        if (unitat == null) {
            return 0;
        }
        switch (unitat) {
            case SETMANA: return 53;
            case MES: return 12;
            case TRIMESTRE: return 4;
            default: return 0;
        }
    }

    /**
     * Retorna el màxim valor vàlid per a una unitat de {@code SPECIFIC_PERIOD_OF_YEAR}. Quan la unitat és
     * {@code SETMANA} i l'any és explícit ({@code SPECIFIC_YEAR}), retorna el nombre real de setmanes ISO-8601
     * d'aquell any (52 o 53). Per a {@code CURRENT_YEAR}/{@code PREVIOUS_YEAR} es manté 53 perquè el widget no
     * passi a ser invàlid en canviar d'any (vegeu {@code PeriodeResolverHelper} que acota al màxim real de l'any).
     */
    public static int getMaxSpecificPeriodForUnit(PeriodeUnitat unitat,
                                                  PeriodeEspecificAny anyReferencia,
                                                  Integer anyValor) {
        if (unitat == PeriodeUnitat.SETMANA
                && PeriodeEspecificAny.SPECIFIC_YEAR.equals(anyReferencia)
                && anyValor != null
                && anyValor >= Year.MIN_VALUE
                && anyValor <= Year.MAX_VALUE) {
            return getIsoWeeksInYear(anyValor);
        }
        return getMaxSpecificPeriodForUnit(unitat);
    }

    public static int getIsoWeeksInYear(int year) {
        return LocalDate.of(year, 12, 28).get(WeekFields.ISO.weekOfWeekBasedYear());
    }

    private MessageSource messageSource;
    private Locale locale;

    protected void initializeLocale(MessageSource messageSource) {
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        this.locale = request.getLocale();
        this.messageSource = messageSource;
    }

    protected boolean validatePeriode(EstadisticaWidget widget, ConstraintValidatorContext context) {
        boolean isValid = true;

        if (PeriodeMode.PRESET.equals(widget.getPeriodeMode())) {
            isValid = validateField(widget.getPresetPeriode() != null, context, "presetPeriode", MSG_CAMP_OBLIGATORI);
            if (requiresPresetCount(widget.getPresetPeriode())) {
                if (widget.getPresetCount() == null) {
                    isValid = validateField(false, context, "presetCount", MSG_CAMP_OBLIGATORI) && isValid;
                } else {
                    isValid = validateField(widget.getPresetCount() > 0, context, "presetCount", MSG_VALOR_INVALID) && isValid;
                }
            }
        } else if (PeriodeMode.RELATIU.equals(widget.getPeriodeMode())) {
            isValid = validateField(widget.getRelatiuPuntReferencia() != null, context, "relatiuPuntReferencia", MSG_CAMP_OBLIGATORI);
            if (widget.getRelatiuCount() == null) {
                isValid = validateField(false, context, "relatiuCount", MSG_CAMP_OBLIGATORI) && isValid;
            } else {
                isValid = validateField(widget.getRelatiuCount() > 0, context, "relatiuCount", MSG_VALOR_INVALID) && isValid;
            }
            isValid = validateField(widget.getRelatiueUnitat() != null, context, "relatiueUnitat", MSG_CAMP_OBLIGATORI) && isValid;
            isValid = validateField(widget.getRelatiuAlineacio() != null, context, "relatiuAlineacio", MSG_CAMP_OBLIGATORI) && isValid;
        } else if (PeriodeMode.ABSOLUT.equals(widget.getPeriodeMode())) {
            isValid = validateField(widget.getAbsolutTipus() != null, context, "absolutTipus", MSG_CAMP_OBLIGATORI);
            if (widget.getAbsolutTipus() != null) {
                if (PeriodeAbsolutTipus.DATE_RANGE.equals(widget.getAbsolutTipus())) {
                    isValid = validateField(widget.getAbsolutDataInici() != null, context, "absolutDataInici", MSG_CAMP_OBLIGATORI) && isValid;
                    if (widget.getAbsolutDataInici() != null && widget.getAbsolutDataFi() != null) {
                        isValid = validateField(!widget.getAbsolutDataFi().isBefore(widget.getAbsolutDataInici()), context, "absolutDataFi", MSG_VALOR_INVALID) && isValid;
                    }
                } else if (PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR.equals(widget.getAbsolutTipus())) {
                    isValid = validateField(widget.getAbsolutAnyReferencia() != null, context, "absolutAnyReferencia", MSG_CAMP_OBLIGATORI) && isValid;
                    if (widget.getAbsolutAnyReferencia() != null && PeriodeEspecificAny.SPECIFIC_YEAR.equals(widget.getAbsolutAnyReferencia())) {
                        isValid = validateField(widget.getAbsolutAnyValor() != null, context, "absolutAnyValor", MSG_CAMP_OBLIGATORI) && isValid;
                    }
                    isValid = validateField(widget.getAbsolutPeriodeUnitat() != null, context, "absolutPeriodeUnitat", MSG_CAMP_OBLIGATORI) && isValid;
                    isValid = validateField(widget.getAbsolutPeriodeInici() != null, context, "absolutPeriodeInici", MSG_CAMP_OBLIGATORI) && isValid;
                    isValid = validateField(widget.getAbsolutPeriodeFi() != null, context, "absolutPeriodeFi", MSG_CAMP_OBLIGATORI) && isValid;
                    if (widget.getAbsolutPeriodeUnitat() != null) {
                        int maxPeriod = getMaxSpecificPeriodForUnit(
                                widget.getAbsolutPeriodeUnitat(),
                                widget.getAbsolutAnyReferencia(),
                                widget.getAbsolutAnyValor());
                        if (maxPeriod == 0) {
                            isValid = validateField(false, context, "absolutPeriodeUnitat", MSG_VALOR_INVALID) && isValid;
                        } else {
                            Integer inici = widget.getAbsolutPeriodeInici();
                            Integer fi = widget.getAbsolutPeriodeFi();
                            if (inici != null) {
                                isValid = validateField(inici >= 1 && inici <= maxPeriod, context, "absolutPeriodeInici", MSG_VALOR_INVALID) && isValid;
                            }
                            if (fi != null) {
                                boolean fiValid = fi >= 1 && fi <= maxPeriod && (inici == null || fi >= inici);
                                isValid = validateField(fiValid, context, "absolutPeriodeFi", MSG_VALOR_INVALID) && isValid;
                            }
                        }
                    }
                }
            }
        }

        return isValid;
    }

    protected boolean validateField(boolean condition, ConstraintValidatorContext context, String fieldName, String message) {
        if (!condition) {
            addConstraintViolation(context, message, fieldName);
            return false;
        }
        return true;
    }

    protected void addConstraintViolation(ConstraintValidatorContext context, String msgKey, String fieldName) {
        String message;
        try {
            message = messageSource.getMessage(
                    msgKey,
                    null,
                    locale);
        } catch (NoSuchMessageException e) {
            message = msgKey;
        }
        context.buildConstraintViolationWithTemplate(message)
               .addNode(fieldName)
               .addConstraintViolation();
    }
}