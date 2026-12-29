package es.caib.comanda.estadistica.logic.helper;

import es.caib.comanda.estadistica.logic.intf.model.periode.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class PeriodeResolverHelperTest {

    private final LocalDate today = LocalDate.now();

    // ========================================================================
    // 1. TESTOS PARAMETritzats PER A PRESET PERIODS
    // ========================================================================

    @ParameterizedTest
    @MethodSource("provideExactRollingPresetPeriods")
    @DisplayName("resolvePeriod: resol correctament períodes rolling sense aproximacions de dies")
    void resolvePeriod_quanPresetRolling_llavorsCalculaDatesExactes(PresetPeriode preset, Function<LocalDate, LocalDate> expectedStartCalc) {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(preset).build();

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert: Comparem la data exacta, no un nombre aproximat de dies
        assertThat(result.start).isEqualTo(expectedStartCalc.apply(today));
        assertThat(result.end).isEqualTo(today);
    }

    private static Stream<Arguments> provideExactRollingPresetPeriods() {
        return Stream.of(
            arguments(PresetPeriode.DARRERS_7_DIES, (Function<LocalDate, LocalDate>) d -> d.minusDays(7)),
            arguments(PresetPeriode.DARRERS_14_DIES, (Function<LocalDate, LocalDate>) d -> d.minusDays(14)),
            arguments(PresetPeriode.DARRERS_30_DIES, (Function<LocalDate, LocalDate>) d -> d.minusDays(30)),
            arguments(PresetPeriode.DARRERS_90_DIES, (Function<LocalDate, LocalDate>) d -> d.minusDays(90)),
            arguments(PresetPeriode.DARRERS_180_DIES, (Function<LocalDate, LocalDate>) d -> d.minusDays(180)),
            arguments(PresetPeriode.DARRERS_365_DIES, (Function<LocalDate, LocalDate>) d -> d.minusDays(365)),
            arguments(PresetPeriode.DARRERES_4_SETMANES, (Function<LocalDate, LocalDate>) d -> d.minusWeeks(4)),
            arguments(PresetPeriode.DARRERES_12_SETMANES, (Function<LocalDate, LocalDate>) d -> d.minusWeeks(12)),
            arguments(PresetPeriode.DARRERES_52_SETMANES, (Function<LocalDate, LocalDate>) d -> d.minusWeeks(52)),
            arguments(PresetPeriode.DARRERS_3_MESOS, (Function<LocalDate, LocalDate>) d -> d.minusMonths(3)),
            arguments(PresetPeriode.DARRERS_6_MESOS, (Function<LocalDate, LocalDate>) d -> d.minusMonths(6)),
            arguments(PresetPeriode.DARRERS_12_MESOS, (Function<LocalDate, LocalDate>) d -> d.minusMonths(12)),
            arguments(PresetPeriode.DARRERS_4_TRIMESTRES, (Function<LocalDate, LocalDate>) d -> d.minusMonths(12)),
            arguments(PresetPeriode.DARRER_1_ANY, (Function<LocalDate, LocalDate>) d -> d.minusYears(1)),
            arguments(PresetPeriode.DARRERS_5_ANYS, (Function<LocalDate, LocalDate>) d -> d.minusYears(5)),
            arguments(PresetPeriode.AVUI, (Function<LocalDate, LocalDate>) d -> d)
        );
    }

    @Test
    @DisplayName("resolvePeriod: DARRER_COMPLET_MES calcula correctament el mes anterior")
    void resolvePeriod_quanDarrerCompletMes_llavorsCalculaPrimerIUltimDiaMesAnterior() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRER_COMPLET_MES).build();
        LocalDate lastMonth = today.minusMonths(1);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert
        assertThat(result.start).isEqualTo(lastMonth.withDayOfMonth(1));
        assertThat(result.end).isEqualTo(lastMonth.withDayOfMonth(lastMonth.lengthOfMonth()));
    }

    @Test
    @DisplayName("resolvePeriod: DARRER_COMPLET_TRIMESTRE calcula correctament el trimestre anterior")
    void resolvePeriod_quanDarrerCompletTrimestre_llavorsCalculaTrimestreAnterior() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRER_COMPLET_TRIMESTRE).build();
        LocalDate lastQuarterRef = today.minusMonths(3);
        int quarterStartMonth = ((lastQuarterRef.getMonthValue() - 1) / 3) * 3 + 1;
        LocalDate expectedStart = LocalDate.of(lastQuarterRef.getYear(), quarterStartMonth, 1);
        LocalDate expectedEnd = expectedStart.plusMonths(3).minusDays(1);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert
        assertThat(result.start).isEqualTo(expectedStart);
        assertThat(result.end).isEqualTo(expectedEnd);
    }

    @Test
    @DisplayName("resolvePeriod: AQUEST_TRIMESTRE_FINS_ARA calcula correctament des de l'inici del trimestre")
    void resolvePeriod_quanAquestTrimestreFinsAra_llavorsCalculaDesIniciTrimestre() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.AQUEST_TRIMESTRE_FINS_ARA).build();
        int currentQuarterStartMonth = ((today.getMonthValue() - 1) / 3) * 3 + 1;
        LocalDate expectedStart = LocalDate.of(today.getYear(), currentQuarterStartMonth, 1);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert
        assertThat(result.start).isEqualTo(expectedStart);
        assertThat(result.end).isEqualTo(today);
    }

    @ParameterizedTest
    @MethodSource("provideGenericNPresetPeriods")
    @DisplayName("resolvePeriod: resol correctament períodes genèrics N amb càlcul exacte")
    void resolvePeriod_quanPresetGenericN_llavorsCalculaDatesExactes(PresetPeriode preset, int count, Function<LocalDate, LocalDate> expectedStartCalc) {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(preset).presetCount(count).build();

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert
        assertThat(result.start).isEqualTo(expectedStartCalc.apply(today));
        assertThat(result.end).isEqualTo(today);
    }

    private static Stream<Arguments> provideGenericNPresetPeriods() {
        return Stream.of(
            arguments(PresetPeriode.DARRERS_N_DIES, 5, (Function<LocalDate, LocalDate>) d -> d.minusDays(5)),
            arguments(PresetPeriode.DARRERES_N_SETMANES, 2, (Function<LocalDate, LocalDate>) d -> d.minusWeeks(2)),
            arguments(PresetPeriode.DARRERS_N_MESOS, 2, (Function<LocalDate, LocalDate>) d -> d.minusMonths(2)),
            arguments(PresetPeriode.DARRERS_N_TRIMESTRES, 1, (Function<LocalDate, LocalDate>) d -> d.minusMonths(3)),
            arguments(PresetPeriode.DARRERS_N_ANYS, 1, (Function<LocalDate, LocalDate>) d -> d.minusYears(1))
        );
    }

    // ========================================================================
    // 2. TESTOS PER A PERÍODES RELATIUS I HELPERS
    // ========================================================================

    @ParameterizedTest
    @EnumSource(value = PeriodeAnchor.class, names = {"ARA", "INICI_DIA", "INICI_SETMANA", "INICI_MES", "INICI_TRIMESTRE", "INICI_ANY"})
    @DisplayName("calculateReferenceDate: calcula correctament la data de referència per a cada anchor")
    void calculateReferenceDate_quanAnchorValid_llavorsCalculaDataCorrecta(PeriodeAnchor anchor) {
        // Arrange
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.RELATIU)
            .relatiuPuntReferencia(anchor)
            .relatiuCount(1)
            .relatiueUnitat(PeriodeUnitat.DIA)
            .build();

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert: Verify the end date matches the anchor logic
        LocalDate expectedEnd;
        switch (anchor) {
            case INICI_SETMANA: expectedEnd = today.with(ChronoField.DAY_OF_WEEK, 1); break;
            case INICI_MES: expectedEnd = today.withDayOfMonth(1); break;
            case INICI_TRIMESTRE:
                int q = (today.getMonthValue() - 1) / 3;
                expectedEnd = LocalDate.of(today.getYear(), q * 3 + 1, 1);
                break;
            case INICI_ANY: expectedEnd = LocalDate.of(today.getYear(), 1, 1); break;
            default: expectedEnd = today; break;
        }
        assertThat(result.end).isEqualTo(expectedEnd);
    }

    @Test
    @DisplayName("alignDate: aplica COMPLETE_UNITS correctament per a SETMANA, MES i TRIMESTRE")
    void alignDate_quanCompleteUnits_llavorsAlineaAlIniciDeLaUnitat() {
        // Arrange
        LocalDate midMonth = LocalDate.of(2023, 5, 15);

        // Act & Assert Setmana
        LocalDate startWeek = PeriodeResolverHelper.resolvePeriod(Periode.builder()
            .periodeMode(PeriodeMode.RELATIU).relatiuPuntReferencia(PeriodeAnchor.ARA)
            .relatiuCount(0).relatiueUnitat(PeriodeUnitat.SETMANA).relatiuAlineacio(PeriodeAlineacio.COMPLETE_UNITS).build()).end;
        assertThat(startWeek.getDayOfWeek().getValue()).isEqualTo(1); // Dilluns

        // Act & Assert Mes
        LocalDate startMonth = PeriodeResolverHelper.resolvePeriod(Periode.builder()
            .periodeMode(PeriodeMode.RELATIU).relatiuPuntReferencia(PeriodeAnchor.ARA)
            .relatiuCount(0).relatiueUnitat(PeriodeUnitat.MES).relatiuAlineacio(PeriodeAlineacio.COMPLETE_UNITS).build()).end;
        assertThat(startMonth.getDayOfMonth()).isEqualTo(1);

        // Act & Assert Trimestre
        LocalDate startQuarter = PeriodeResolverHelper.resolvePeriod(Periode.builder()
            .periodeMode(PeriodeMode.RELATIU).relatiuPuntReferencia(PeriodeAnchor.ARA)
            .relatiuCount(0).relatiueUnitat(PeriodeUnitat.TRIMESTRE).relatiuAlineacio(PeriodeAlineacio.COMPLETE_UNITS).build()).end;
        assertThat(startQuarter.getMonthValue()).isIn(1, 4, 7, 10);
        assertThat(startQuarter.getDayOfMonth()).isEqualTo(1);
    }

    // ========================================================================
    // 3. TESTOS PER A PERÍODES ABSOLUTS
    // ========================================================================

    @Test
    @DisplayName("resolveAbsolutePeriod: DATE_RANGE utilitza LocalDate.now() si dataFi és null")
    void resolveAbsolutePeriod_quanDateRangeSenseDataFi_llavorsUsaAvui() {
        // Arrange
        LocalDate start = LocalDate.of(2023, 1, 1);
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.DATE_RANGE)
            .absolutDataInici(start)
            .absolutDataFi(null)
            .build();

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert
        assertThat(result.start).isEqualTo(start);
        assertThat(result.end).isEqualTo(today);
    }

    @Test
    @DisplayName("resolveAbsolutePeriod: SPECIFIC_PERIOD_OF_YEAR calcula correctament per a MES")
    void resolveAbsolutePeriod_quanSpecificPeriodMes_llavorsCalculaDatesCorrectes() {
        // Arrange
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.CURRENT_YEAR)
            .absolutPeriodeUnitat(PeriodeUnitat.MES)
            .absolutPeriodeInici(3)
            .absolutPeriodeFi(5)
            .build();

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert
        assertThat(result.start).isEqualTo(LocalDate.of(today.getYear(), 3, 1));
        assertThat(result.end).isEqualTo(LocalDate.of(today.getYear(), 5, 31));
    }

    @Test
    @DisplayName("calculateYear: llança excepció quan és SPECIFIC_YEAR però el valor és null")
    void calculateYear_quanSpecificYearNull_llancaExcepcio() {
        // Arrange
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.SPECIFIC_YEAR)
            .absolutAnyValor(null)
            .absolutPeriodeUnitat(PeriodeUnitat.MES)
            .build();

        // Act & Assert
        assertThatThrownBy(() -> PeriodeResolverHelper.resolvePeriod(periode))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Specific year value is required");
    }

    // ========================================================================
    // 4. TESTOS PER A resolvePreviousPeriod (Lògica Complexa)
    // ========================================================================

    @Test
    @DisplayName("resolvePreviousPeriod: PRESET desplaça el període enrere per la seva durada")
    void resolvePreviousPeriod_quanPreset_llavorsDesplaçaEnrerePerDurada() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRERS_7_DIES).build();
        PeriodeResolverHelper.PeriodeDates current = new PeriodeResolverHelper.PeriodeDates(today.minusDays(10), today.minusDays(3));

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        // Assert
        long duration = ChronoUnit.DAYS.between(current.start, current.end) + 1; // 8 days
        assertThat(result.start).isEqualTo(current.start.minusDays(duration));
        assertThat(result.end).isEqualTo(current.end.minusDays(duration));
    }

    @Test
    @DisplayName("resolvePreviousPeriod: RELATIU duplica el count i acaba el dia abans de l'inici actual")
    void resolvePreviousPeriod_quanRelatiu_llavorsDuplicaCountIAcabarDiaAbans() {
        // Arrange
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.RELATIU)
            .relatiuPuntReferencia(PeriodeAnchor.ARA)
            .relatiuCount(5)
            .relatiueUnitat(PeriodeUnitat.DIA)
            .build();
        PeriodeResolverHelper.PeriodeDates current = new PeriodeResolverHelper.PeriodeDates(today.minusDays(5), today);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        // Assert
        assertThat(result.end).isEqualTo(current.start.minusDays(1));
        // El start hauria de ser 10 dies enrere respecte a 'today' (count * 2)
        assertThat(result.start).isEqualTo(today.minusDays(10));
    }

    @Test
    @DisplayName("resolvePreviousPeriod: ABSOLUT SPECIFIC_PERIOD va a l'últim període de l'any anterior si firstPeriod == 1")
    void resolvePreviousPeriod_quanAbsolutFirstPeriod1_llavorsVaAnyAnterior() {
        // Arrange
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.CURRENT_YEAR)
            .absolutPeriodeUnitat(PeriodeUnitat.TRIMESTRE)
            .absolutPeriodeInici(1)
            .absolutPeriodeFi(1)
            .build();
        LocalDate currentStart = LocalDate.of(today.getYear(), 1, 1);
        LocalDate currentEnd = LocalDate.of(today.getYear(), 3, 31);
        PeriodeResolverHelper.PeriodeDates current = new PeriodeResolverHelper.PeriodeDates(currentStart, currentEnd);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        // Assert: Hauria de ser el 4t trimestre de l'any anterior
        assertThat(result.start.getYear()).isEqualTo(today.getYear() - 1);
        assertThat(result.start.getMonthValue()).isEqualTo(10);
        assertThat(result.end.getMonthValue()).isEqualTo(12);
    }

    @Test
    @DisplayName("resolvePreviousPeriod: ABSOLUT SPECIFIC_PERIOD va al període anterior del mateix any si firstPeriod > 1")
    void resolvePreviousPeriod_quanAbsolutFirstPeriodMajor1_llavorsVaPeriodeAnteriorMateixAny() {
        // Arrange
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.CURRENT_YEAR)
            .absolutPeriodeUnitat(PeriodeUnitat.MES)
            .absolutPeriodeInici(3)
            .absolutPeriodeFi(3)
            .build();
        LocalDate currentStart = LocalDate.of(today.getYear(), 3, 1);
        LocalDate currentEnd = LocalDate.of(today.getYear(), 3, 31);
        PeriodeResolverHelper.PeriodeDates current = new PeriodeResolverHelper.PeriodeDates(currentStart, currentEnd);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        // Assert: Hauria de ser el mes 2 (Febrer) del mateix any
        assertThat(result.start.getYear()).isEqualTo(today.getYear());
        assertThat(result.start.getMonthValue()).isEqualTo(2);
        assertThat(result.end.getMonthValue()).isEqualTo(2);
    }

    // ========================================================================
    // 5. TESTOS PER A resolvePeriod AMB FILTRE DE CAPÇALERA (filterBounds)
    // ========================================================================

    @Test
    @DisplayName("resolvePeriod amb filtre: DARRER_COMPLET_DIA agafa l'últim dia del període del filtre")
    void resolvePeriod_quanDarrerCompletDiaAmbFiltre_llavorsAgafaUltimDiaDelFiltre() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRER_COMPLET_DIA).build();
        PeriodeResolverHelper.PeriodeDates filtre = new PeriodeResolverHelper.PeriodeDates(
            LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 20));

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode, filtre);

        // Assert: no s'ha de restar un dia respecte de l'extrem del filtre, ja és tancat/complet
        assertThat(result.start).isEqualTo(LocalDate.of(2026, 3, 20));
        assertThat(result.end).isEqualTo(LocalDate.of(2026, 3, 20));
    }

    @Test
    @DisplayName("resolvePeriod amb filtre: DARRERA_COMPLETA_SETMANA queda ancorada al final del filtre")
    void resolvePeriod_quanDarreraCompletaSetmanaAmbFiltre_llavorsNoSuperaElFinalDelFiltre() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRERA_COMPLETA_SETMANA).build();
        LocalDate filterEnd = LocalDate.of(2026, 3, 20); // divendres
        PeriodeResolverHelper.PeriodeDates filtre = new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), filterEnd);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode, filtre);

        // Assert: la setmana completa ha d'acabar abans (o com a molt) del final del filtre
        assertThat(result.end).isBeforeOrEqualTo(filterEnd);
        assertThat(ChronoUnit.DAYS.between(result.start, result.end)).isEqualTo(6);
    }

    @Test
    @DisplayName("resolvePeriod amb filtre: DARRERS_30_DIES agafa els últims 30 dies del període del filtre quan hi càpiguen")
    void resolvePeriod_quanDarrers30DiesAmbFiltreMesLlarg_llavorsAgafaUltims30DiesDinsDelFiltre() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRERS_30_DIES).build();
        LocalDate filterEnd = LocalDate.of(2026, 6, 15);
        PeriodeResolverHelper.PeriodeDates filtre = new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), filterEnd);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode, filtre);

        // Assert
        assertThat(result.start).isEqualTo(filterEnd.minusDays(30));
        assertThat(result.end).isEqualTo(filterEnd);
    }

    @Test
    @DisplayName("resolvePeriod amb filtre: DARRERS_30_DIES agafa tot el període del filtre quan aquest és més curt")
    void resolvePeriod_quanDarrers30DiesAmbFiltreMesCurt_llavorsAgafaTotElPeriodeDelFiltre() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRERS_30_DIES).build();
        LocalDate filterStart = LocalDate.of(2026, 6, 1);
        LocalDate filterEnd = LocalDate.of(2026, 6, 10); // només 10 dies, menys que els 30 sol·licitats
        PeriodeResolverHelper.PeriodeDates filtre = new PeriodeResolverHelper.PeriodeDates(filterStart, filterEnd);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode, filtre);

        // Assert: com que els 30 dies no hi càpiguen, s'agafa el període sencer del filtre
        assertThat(result.start).isEqualTo(filterStart);
        assertThat(result.end).isEqualTo(filterEnd);
    }

    @Test
    @DisplayName("resolvePeriod amb filtre: si el filtre no té data d'inici, no es limita l'inici del període del component")
    void resolvePeriod_quanFiltreSenseDataInici_llavorsNoLimitaInici() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRERS_7_DIES).build();
        LocalDate filterEnd = LocalDate.of(2026, 6, 15);
        PeriodeResolverHelper.PeriodeDates filtre = new PeriodeResolverHelper.PeriodeDates(null, filterEnd);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode, filtre);

        // Assert
        assertThat(result.start).isEqualTo(filterEnd.minusDays(7));
        assertThat(result.end).isEqualTo(filterEnd);
    }

    @Test
    @DisplayName("resolvePeriod amb filtre: RELATIU també queda ancorat i limitat pel filtre")
    void resolvePeriod_quanRelatiuAmbFiltre_llavorsAncoraAlFinalDelFiltre() {
        // Arrange
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.RELATIU)
            .relatiuPuntReferencia(PeriodeAnchor.ARA)
            .relatiuCount(10)
            .relatiueUnitat(PeriodeUnitat.DIA)
            .build();
        LocalDate filterStart = LocalDate.of(2026, 6, 1);
        LocalDate filterEnd = LocalDate.of(2026, 6, 5); // període de 5 dies, més curt que els 10 sol·licitats
        PeriodeResolverHelper.PeriodeDates filtre = new PeriodeResolverHelper.PeriodeDates(filterStart, filterEnd);

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode, filtre);

        // Assert
        assertThat(result.start).isEqualTo(filterStart);
        assertThat(result.end).isEqualTo(filterEnd);
    }

    @Test
    @DisplayName("resolvePeriod: sense filterBounds (null) el comportament és idèntic al d'un sol paràmetre")
    void resolvePeriod_quanFilterBoundsNull_llavorsComportamentIdenticASenseFiltre() {
        // Arrange
        Periode periode = Periode.builder().periodeMode(PeriodeMode.PRESET).presetPeriode(PresetPeriode.DARRER_COMPLET_DIA).build();

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode, null);

        // Assert
        assertThat(result.start).isEqualTo(today.minusDays(1));
        assertThat(result.end).isEqualTo(today.minusDays(1));
    }

    @Test
    @DisplayName("resolveAbsolutePeriod: DATE_RANGE amb només data de fi no falla i deixa la data d'inici sense limitar")
    void resolveAbsolutePeriod_quanDateRangeSenseDataInici_llavorsNoFallaINoLimitaInici() {
        // Arrange
        LocalDate end = LocalDate.of(2026, 3, 20);
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.DATE_RANGE)
            .absolutDataInici(null)
            .absolutDataFi(end)
            .build();

        // Act
        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        // Assert: no llança excepció, i la data d'inici es tracta com si no es filtrés per període (sense límit)
        assertThat(result.start).isNull();
        assertThat(result.end).isEqualTo(end);
    }

    @Test
    @DisplayName("resolvePreviousPeriod: RELATIU ancorat a un filtre del passat no produeix un rang invertit")
    void resolvePreviousPeriod_quanRelatiuAmbFiltreDelPassat_llavorsAncoraAlPeriodeActual() {
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.RELATIU)
            .relatiuPuntReferencia(PeriodeAnchor.ARA)
            .relatiuCount(10)
            .relatiueUnitat(PeriodeUnitat.DIA)
            .relatiuAlineacio(PeriodeAlineacio.ROLLING)
            .build();
        LocalDate pastStart = LocalDate.of(2024, 3, 1);
        LocalDate pastEnd = LocalDate.of(2024, 3, 11);
        PeriodeResolverHelper.PeriodeDates current = new PeriodeResolverHelper.PeriodeDates(pastStart, pastEnd);

        PeriodeResolverHelper.PeriodeDates previous = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        assertThat(previous.start).isBeforeOrEqualTo(previous.end);
        assertThat(previous.end).isEqualTo(LocalDate.of(2024, 2, 29));
        assertThat(previous.start).isEqualTo(LocalDate.of(2024, 2, 20));
    }

    @Test
    @DisplayName("resolvePreviousPeriod: RELATIU limitat per un filtre curt manté sempre start <= end")
    void resolvePreviousPeriod_quanRelatiuAmbFiltreCurt_llavorsManteStartMenorIgualEnd() {
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.RELATIU)
            .relatiuPuntReferencia(PeriodeAnchor.ARA)
            .relatiuCount(10)
            .relatiueUnitat(PeriodeUnitat.DIA)
            .relatiuAlineacio(PeriodeAlineacio.ROLLING)
            .build();
        PeriodeResolverHelper.PeriodeDates current = new PeriodeResolverHelper.PeriodeDates(
            LocalDate.of(2024, 6, 1), LocalDate.of(2024, 6, 5));

        PeriodeResolverHelper.PeriodeDates previous = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        assertThat(previous.start).isBeforeOrEqualTo(previous.end);
        assertThat(previous.start).isEqualTo(LocalDate.of(2024, 5, 27));
        assertThat(previous.end).isEqualTo(LocalDate.of(2024, 5, 31));
    }

    @ParameterizedTest
    @MethodSource("provideIsoWeek1Cases")
    @DisplayName("resolveAbsolutePeriod: SPECIFIC_PERIOD_OF_YEAR amb SETMANA segueix l'any de setmana ISO-8601")
    void resolveAbsolutePeriod_specificPeriodSetmana_segueixIso8601(int year, int firstWeek, int lastWeek, LocalDate expectedStart, LocalDate expectedEnd) {
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.SPECIFIC_YEAR)
            .absolutAnyValor(year)
            .absolutPeriodeUnitat(PeriodeUnitat.SETMANA)
            .absolutPeriodeInici(firstWeek)
            .absolutPeriodeFi(lastWeek)
            .build();

        PeriodeResolverHelper.PeriodeDates result = PeriodeResolverHelper.resolvePeriod(periode);

        assertThat(result.start).isEqualTo(expectedStart);
        assertThat(result.end).isEqualTo(expectedEnd);
    }

    private static Stream<Arguments> provideIsoWeek1Cases() {
        return Stream.of(
            // 2021: 1 gen és divendres (2020-W53) -> 2021-W01 comença dilluns 2021-01-04
            arguments(2021, 1, 1, LocalDate.of(2021, 1, 4), LocalDate.of(2021, 1, 10)),
            // 2022: 1 gen és dissabte (2021-W52) -> 2022-W01 comença dilluns 2022-01-03
            arguments(2022, 1, 1, LocalDate.of(2022, 1, 3), LocalDate.of(2022, 1, 9)),
            // 2023: 1 gen és diumenge (2022-W52) -> 2023-W01 comença dilluns 2023-01-02
            arguments(2023, 1, 1, LocalDate.of(2023, 1, 2), LocalDate.of(2023, 1, 8)),
            // 2024: 1 gen és dilluns -> 2024-W01 comença dilluns 2024-01-01
            arguments(2024, 1, 2, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 14)),
            // 2026: 1 gen és dijous -> 2026-W01 comença dilluns 2025-12-29; any de 53 setmanes ISO
            arguments(2026, 1, 1, LocalDate.of(2025, 12, 29), LocalDate.of(2026, 1, 4)),
            arguments(2026, 53, 53, LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)),
            // 2020: any de 53 setmanes ISO (W53 = 2020-12-28..2021-01-03)
            arguments(2020, 53, 53, LocalDate.of(2020, 12, 28), LocalDate.of(2021, 1, 3))
        );
    }

    @Test
    @DisplayName("resolvePreviousPeriod: SPECIFIC_PERIOD SETMANA 1 de 2021 resol a la setmana 53 de 2020 (contigua)")
    void resolvePreviousPeriod_specificPeriodSetmana1DespresAnyDe53Setmanes_resolASetmana53() {
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.SPECIFIC_YEAR)
            .absolutAnyValor(2021)
            .absolutPeriodeUnitat(PeriodeUnitat.SETMANA)
            .absolutPeriodeInici(1)
            .absolutPeriodeFi(1)
            .build();
        PeriodeResolverHelper.PeriodeDates current = PeriodeResolverHelper.resolvePeriod(periode);
        assertThat(current.start).isEqualTo(LocalDate.of(2021, 1, 4));
        assertThat(current.end).isEqualTo(LocalDate.of(2021, 1, 10));

        PeriodeResolverHelper.PeriodeDates previous = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        // 2020 té 53 setmanes ISO -> W53 és 2020-12-28..2021-01-03, exactament contigua a 2021-W01
        assertThat(previous.start).isEqualTo(LocalDate.of(2020, 12, 28));
        assertThat(previous.end).isEqualTo(LocalDate.of(2021, 1, 3));
    }

    @Test
    @DisplayName("resolvePreviousPeriod: SPECIFIC_PERIOD SETMANA 1 de 2026 resol a la setmana 52 de 2025 (contigua)")
    void resolvePreviousPeriod_specificPeriodSetmana1DespresAnyDe52Setmanes_resolASetmana52() {
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.SPECIFIC_YEAR)
            .absolutAnyValor(2026)
            .absolutPeriodeUnitat(PeriodeUnitat.SETMANA)
            .absolutPeriodeInici(1)
            .absolutPeriodeFi(1)
            .build();
        PeriodeResolverHelper.PeriodeDates current = PeriodeResolverHelper.resolvePeriod(periode);
        assertThat(current.start).isEqualTo(LocalDate.of(2025, 12, 29));

        PeriodeResolverHelper.PeriodeDates previous = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);

        // 2025 té 52 setmanes ISO -> W52 és 2025-12-22..2025-12-28, exactament contigua a 2026-W01
        assertThat(previous.start).isEqualTo(LocalDate.of(2025, 12, 22));
        assertThat(previous.end).isEqualTo(LocalDate.of(2025, 12, 28));
    }

    @Test
    @DisplayName("resolvePeriod i resolvePreviousPeriod: SETMANA 53 en un any de 52 setmanes s'acota a W52 sense desbordar a l'any següent")
    void resolveAbsolutePeriod_setmana53EnAnyDe52Setmanes_acotaASetmana52() {
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR)
            .absolutAnyReferencia(PeriodeEspecificAny.SPECIFIC_YEAR)
            .absolutAnyValor(2025)
            .absolutPeriodeUnitat(PeriodeUnitat.SETMANA)
            .absolutPeriodeInici(53)
            .absolutPeriodeFi(53)
            .build();

        PeriodeResolverHelper.PeriodeDates current = PeriodeResolverHelper.resolvePeriod(periode);
        // 2025-W52 = 2025-12-22..2025-12-28 (no 2026-W01 = 2025-12-29..2026-01-04)
        assertThat(current.start).isEqualTo(LocalDate.of(2025, 12, 22));
        assertThat(current.end).isEqualTo(LocalDate.of(2025, 12, 28));

        PeriodeResolverHelper.PeriodeDates previous = PeriodeResolverHelper.resolvePreviousPeriod(periode, current);
        // Setmana anterior a W52 acotada -> 2025-W51 = 2025-12-15..2025-12-21
        assertThat(previous.start).isEqualTo(LocalDate.of(2025, 12, 15));
        assertThat(previous.end).isEqualTo(LocalDate.of(2025, 12, 21));
    }

    @Test
    @DisplayName("resolvePreviousPeriod: rang invertit (start > end) retorna null en lloc de desplaçar al futur")
    void resolvePreviousPeriod_rangInvertit_retornaNull() {
        Periode periode = Periode.builder()
            .periodeMode(PeriodeMode.ABSOLUT)
            .absolutTipus(PeriodeAbsolutTipus.DATE_RANGE)
            .absolutDataInici(LocalDate.of(2026, 6, 15))
            .absolutDataFi(LocalDate.of(2026, 6, 1))
            .build();
        PeriodeResolverHelper.PeriodeDates inverted = PeriodeResolverHelper.resolvePeriod(periode);

        assertThat(PeriodeResolverHelper.resolvePreviousPeriod(periode, inverted)).isNull();
    }
}
