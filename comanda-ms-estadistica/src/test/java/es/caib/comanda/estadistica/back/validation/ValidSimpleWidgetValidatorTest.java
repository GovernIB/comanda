package es.caib.comanda.estadistica.back.validation;

import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaSimpleWidget;
import es.caib.comanda.ms.logic.intf.model.ResourceReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;

import javax.validation.ConstraintValidatorContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
public class ValidSimpleWidgetValidatorTest {

    @Mock
    private MessageSource messageSource;

    @Mock
    private ConstraintValidatorContext context;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder builder;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder.NodeBuilderDefinedContext nodeBuilder;

    private ValidSimpleWidgetValidator validator;

    @BeforeEach
    void setUp() {
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                new org.springframework.web.context.request.ServletRequestAttributes(request));

        validator = new ValidSimpleWidgetValidator(messageSource);
        validator.initialize(null);

        lenient().when(context.buildConstraintViolationWithTemplate(anyString())).thenReturn(builder);
        lenient().when(builder.addNode(anyString())).thenReturn(nodeBuilder);
        lenient().when(nodeBuilder.addConstraintViolation()).thenReturn(context);
        lenient().when(messageSource.getMessage(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenThrow(new org.springframework.context.NoSuchMessageException("mock"));
    }

    private EstadisticaSimpleWidget createValidWidget(TableColumnsEnum tipusIndicador) {
        EstadisticaSimpleWidget widget = new EstadisticaSimpleWidget();
        widget.setIndicador(ResourceReference.toResourceReference(1L));
        widget.setTipusIndicador(tipusIndicador);
        return widget;
    }

    @Test
    void testInvalidPercentageEnSimpleWidget() {
        EstadisticaSimpleWidget widget = createValidWidget(TableColumnsEnum.PERCENTAGE);

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidAverageSensePeriodeIndicador() {
        EstadisticaSimpleWidget widget = createValidWidget(TableColumnsEnum.AVERAGE);

        assertFalse(validator.isValid(widget, context));
        org.mockito.Mockito.verify(context).buildConstraintViolationWithTemplate(ValidWidgetValidator.MSG_CAMP_OBLIGATORI);
    }

    @Test
    void testValidAverageAmbPeriodeIndicador() {
        EstadisticaSimpleWidget widget = createValidWidget(TableColumnsEnum.AVERAGE);
        widget.setPeriodeIndicador(PeriodeUnitat.MES);

        assertTrue(validator.isValid(widget, context));
    }

    @ParameterizedTest
    @EnumSource(value = TableColumnsEnum.class, names = {"SUM", "MAX", "MIN", "INITIAL", "FINAL", "DIFFERENCE", "FIRST_SEEN", "LAST_SEEN"})
    void testValidNovesAgregacionsSensePeriodeIndicador(TableColumnsEnum agregacio) {
        EstadisticaSimpleWidget widget = createValidWidget(agregacio);

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidIndicadorNull() {
        EstadisticaSimpleWidget widget = new EstadisticaSimpleWidget();
        widget.setTipusIndicador(TableColumnsEnum.SUM);

        assertFalse(validator.isValid(widget, context));
        org.mockito.Mockito.verify(context).buildConstraintViolationWithTemplate(ValidWidgetValidator.MSG_CAMP_OBLIGATORI);
        org.mockito.Mockito.verify(builder).addNode("indicador");
    }

    @Test
    void testInvalidIndicadorSenseId() {
        EstadisticaSimpleWidget widget = new EstadisticaSimpleWidget();
        widget.setIndicador(new ResourceReference<>());
        widget.setTipusIndicador(TableColumnsEnum.SUM);

        assertFalse(validator.isValid(widget, context));
        org.mockito.Mockito.verify(context).buildConstraintViolationWithTemplate(ValidWidgetValidator.MSG_CAMP_OBLIGATORI);
        org.mockito.Mockito.verify(builder).addNode("indicador");
    }
}
