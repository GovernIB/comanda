package es.caib.comanda.estadistica.back.validation;

import es.caib.comanda.estadistica.back.intf.validation.ValidTaulaWidget;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaTaulaWidget;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@RequiredArgsConstructor
public class ValidTaulaWidgetValidator extends ValidWidgetValidator implements ConstraintValidator<ValidTaulaWidget, EstadisticaTaulaWidget> {

    private static final String MSG_CAMP_OBLIGATORI = "es.caib.comanda.estadistica.back.validation.ValidTaulaWidgetValidator.campObligatori";
    private static final String MSG_COLUMNA_ORDENACIO_INVALIDA = "es.caib.comanda.estadistica.back.validation.ValidTaulaWidgetValidator.columnaOrdenacio.invalida";
    private static final String MSG_LIMIT_RESULTATS_INVALID = "es.caib.comanda.estadistica.back.validation.ValidTaulaWidgetValidator.limitResultats.invalid";

    private final MessageSource messageSource;

    @Override
    public void initialize(final ValidTaulaWidget constraintAnnotation) {
        ConstraintValidator.super.initialize(constraintAnnotation);
        super.initializeLocale(messageSource);
    }

    @Override
    public boolean isValid(EstadisticaTaulaWidget widget, ConstraintValidatorContext context) {
        boolean isValid = true;
        context.disableDefaultConstraintViolation();

        isValid = validatePeriode(widget, context) && isValid;
        isValid = validateColumnes(widget, context) && isValid;
        isValid = validateDimensioAgrupacio(widget, context) && isValid;
        isValid = validateOrdenacioILimit(widget, context) && isValid;

        return isValid;
    }

    private boolean validateOrdenacioILimit(EstadisticaTaulaWidget widget, ConstraintValidatorContext context) {
        boolean isValid = true;
        if (widget.getColumnaOrdenacio() != null) {
            int maxIndex = widget.getColumnes() != null ? widget.getColumnes().size() - 1 : -1;
            isValid = validateField(
                    widget.getColumnaOrdenacio() >= 0 && widget.getColumnaOrdenacio() <= maxIndex,
                    context, "columnaOrdenacio", MSG_COLUMNA_ORDENACIO_INVALIDA) && isValid;
        }
        if (widget.getLimitResultats() != null) {
            isValid = validateField(
                    widget.getLimitResultats() > 0,
                    context, "limitResultats", MSG_LIMIT_RESULTATS_INVALID) && isValid;
        }
        return isValid;
    }

    private boolean validateDimensioAgrupacio(EstadisticaTaulaWidget widget, ConstraintValidatorContext context) {
        // ConsultaEstadisticaHelper.getDadesWidgetTaula sempre desreferencia dimensioAgrupacio; sense
        // aquesta validació, un widget guardat sense agrupació provoca un NullPointerException en consultar-lo.
        return validateField(widget.getDimensioAgrupacio() != null && widget.getDimensioAgrupacio().getId() != null, context, "dimensioAgrupacio", MSG_CAMP_OBLIGATORI);
    }

    private boolean validateColumnes(EstadisticaTaulaWidget widget, ConstraintValidatorContext context) {
        if (widget.getColumnes() == null || widget.getColumnes().isEmpty()) {
            addConstraintViolation(context, MSG_CAMP_OBLIGATORI, "columnes[0].indicador");
            return false;
        }

        AtomicBoolean isValid = new AtomicBoolean(true);

        List<IndicadorTaula> columnes = widget.getColumnes();
        for (int i = 0; i < columnes.size(); i++) {
            IndicadorTaula ind = columnes.get(i);
            if (ind == null) {
                addConstraintViolation(context, MSG_CAMP_OBLIGATORI, "columnes[" + i + "]");
                isValid.set(false);
                continue;
            }
            isValid.set(validateField(ind.getIndicador() != null && ind.getIndicador().getId() != null, context, "columnes[" + i + "].indicador", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateField(ind.getTitol() != null && !ind.getTitol().isEmpty(), context, "columnes[" + i + "].titol", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateField(ind.getAgregacio() != null, context, "columnes[" + i + "].agregacio", MSG_CAMP_OBLIGATORI) && isValid.get());
            isValid.set(validateField(!TableColumnsEnum.AVERAGE.equals(ind.getAgregacio()) || ind.getUnitatAgregacio() != null, context, "columnes[" + i + "].unitatAgregacio", MSG_CAMP_OBLIGATORI) && isValid.get());
        }

        return isValid.get();
    }

}
