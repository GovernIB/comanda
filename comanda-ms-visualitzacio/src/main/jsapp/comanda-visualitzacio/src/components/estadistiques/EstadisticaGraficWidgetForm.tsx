import Grid from "@mui/material/Grid";
import {Divider, Box, Typography} from "@mui/material";
import {FormField, useFormContext} from "reactlib";
import * as React from "react";
import { useMemo, useEffect, useRef} from "react";
import EstadisticaWidgetFormFields, { FieldHelp } from "./EstadisticaWidgetFormFields";
import VisualAttributesPanel from "./VisualAttributesPanel";
import { columnesIndicador } from '../sharedAdvancedSearch/advancedSearchColumns';
import { useTranslation } from "react-i18next";
import ColorPaletteSelector from "../ColorPaletteSelector";
import ColumnesTable from "./ColumnesTable.tsx";
import {
    AGREGACIONS_AMB_UNITAT,
    TIPUS_GRAFIC_NO_SUPORTATS,
    aplicaTempsAgrupacioForGrafic,
    getHiddenAgregacioValuesForGrafic,
    getHiddenTipusDadesForGrafic,
    getUnitatsSuperiorsATemps,
} from './agregacions';
import FormFieldCustomAdvancedSearch from '../FormFieldCustomAdvancedSearch';
import { WidgetPreview } from "./WidgetPreview.tsx";

/** Camps que sobreescriuen l'estil de la plantilla (excloent-ne `lineWidth`, que s'inicialitza sempre a 2 en muntar-se) */
export const GRAFIC_OVERRIDE_FIELDS = [
    'colorText', 'colorFons', 'mostrarVora', 'colorVora', 'ampleVora',
    'colorsPaleta', 'mostrarReticula', 'llegendaX',
    'barStacked', 'barHorizontal', 'lineShowPoints', 'area', 'lineSmooth',
    'outerRadius', 'pieDonut', 'innerRadius', 'pieShowLabels', 'labelSize',
    'gaugeMin', 'gaugeMax', 'gaugeRangs', 'heatmapMinValue', 'heatmapMaxValue',
    'midaFontTitol', 'midaFontDescripcio',
];

/** Indica si el widget té algun valor que sobreescrigui la plantilla (per mostrar l'indicador de "personalitzat") */
export const hasVisualOverrides = (data: any): boolean =>
    GRAFIC_OVERRIDE_FIELDS.some(field => data?.[field] !== undefined && data?.[field] !== null && data?.[field] !== '');

type EstadisticaGraficWidgetFormProps = {
    mode?: 'full' | 'stats' | 'indicators' | 'visual';
    dashboardPlantilla?: any;
    destacat?: boolean;
    /** Indica si s'han de mostrar els camps que sobreescriuen la plantilla (per defecte, sí). La previsualització es mostra sempre. */
    showOverrideFields?: boolean;
};

const EstadisticaGraficWidgetForm: React.FC<EstadisticaGraficWidgetFormProps> = ({ mode = 'full', dashboardPlantilla, destacat, showOverrideFields = true }) => {
    const { data, apiRef } = useFormContext();
    const { t } = useTranslation();
    const previewData = useMemo(() =>({
        entornCodi: 'ENT',
        titol: data.titol || t($ => $.page.plantilla.sample.chartTitle),
        descripcio: data.descripcio,
        destacat: data.destacat || destacat,
        colorText: data.colorText,
        colorFons: data.colorFons,
        mostrarVora: data.mostrarVora,
        colorVora: data.colorVora,
        ampleVora: data.ampleVora,
        tipusGrafic: data.tipusGrafic || 'BAR_CHART',
        tipusDades: data.tipusDades,
        llegendaX: data.llegendaX,
        // llegendaY: data.llegendaY || 'Eix Y',
        // Sense fallback fix: un valor per defecte aquí faria que sempre "sobreescrigués" els colors
        // de la plantilla a resolveWidgetStyles (només s'aplica la plantilla si el camp és buit).
        colorsPaleta: data.colorsPaleta,
        mostrarReticula: data.mostrarReticula !== undefined ? data.mostrarReticula : false,
        barStacked: data.barStacked || false,
        barHorizontal: data.barHorizontal || false,
        lineShowPoints: data.lineShowPoints !== undefined ? data.lineShowPoints : false,
        lineSmooth: data.lineSmooth || false,
        lineWidth: data.lineWidth || 2,
        area: data.area || false,
        pieDonut: data.pieDonut || false,
        pieShowLabels: data.pieShowLabels !== undefined ? data.pieShowLabels : false,
        outerRadius: data.outerRadius,
        innerRadius: data.innerRadius,
        labelSize: data.labelSize,
        gaugeMin: data.gaugeMin,
        gaugeMax: data.gaugeMax,
        gaugeColors: data.gaugeColors,
        gaugeRangs: data.gaugeRangs,
        tipusValors: data.tipusValors,
        heatmapColors: data.heatmapColors,
        heatmapMinValue: data.heatmapMinValue,
        heatmapMaxValue: data.heatmapMaxValue,
        midaFontTitol: data.midaFontTitol,
        midaFontDescripcio: data.midaFontDescripcio,
    }), [data, destacat])

    const isMostrarVora: boolean = data?.mostrarVora;
    // Get current graphic type (BAR_CHART, LINE_CHART, PIE_CHART, SCATTER_CHART, SPARK_LINE_CHART, GAUGE_CHART, HEATMAP_CHART)
    const chartType = data?.tipusGrafic;
    const isChartTypeSelected = chartType ?? false;
    const isPieTypeVisible = chartType === 'PIE_CHART';
    const isBarTypeVisible = chartType === 'BAR_CHART';
    const isLineTypeVisible = chartType === 'LINE_CHART';
    const isScatterTypeVisible = chartType === 'SCATTER_CHART';
    const isSparkLineTypeVisible = chartType === 'SPARK_LINE_CHART';
    const isGaugeTypeVisible = chartType === 'GAUGE_CHART';
    const isHeatTypeVisible = chartType === 'HEATMAP_CHART';
    const dataType: string = data?.tipusDades;
    const isUnIndicador: boolean = dataType === 'UN_INDICADOR';
    const isUnIndicadorAmbDescomposicio: boolean = dataType === 'UN_INDICADOR_AMB_DESCOMPOSICIO';
    const isVarisIndicadors: boolean = dataType === 'VARIS_INDICADORS';
    const isDosIndicadors: boolean = dataType === 'DOS_INDICADORS';
    const tipusDadesOcultar = useMemo(
        (): string[] => getHiddenTipusDadesForGrafic(chartType),
        [chartType]
    );

    const hiddenAgregacioValues = useMemo(
        () => getHiddenAgregacioValuesForGrafic(
            chartType,
            dataType,
            data?.tempsAgrupacio,
            data?.agruparPerDimensioDescomposicio
        ),
        [chartType, dataType, data?.tempsAgrupacio, data?.agruparPerDimensioDescomposicio]
    );
    const aplicaTempsAgrupacio = aplicaTempsAgrupacioForGrafic(
        chartType,
        dataType,
        data?.agruparPerDimensioDescomposicio
    );
    const hiddenUnitatValues = useMemo(
        () => (aplicaTempsAgrupacio ? getUnitatsSuperiorsATemps(data?.tempsAgrupacio) : []),
        [aplicaTempsAgrupacio, data?.tempsAgrupacio]
    );

    const handlePaletteChange = (newPalette: string[]) => {
        const paletteString = newPalette.join(',');
        apiRef?.current?.setFieldValue('colorsPaleta', paletteString);
    };

    const clearIncompatibleAgregacions = (nextHiddenAgregacions: string[], nextHiddenUnitats: string[] = []) => {
        if (data?.agregacio && nextHiddenAgregacions.includes(data.agregacio)) {
            apiRef?.current?.setFieldValue('agregacio', null);
            if (data?.unitatAgregacio != null) {
                apiRef?.current?.setFieldValue('unitatAgregacio', null);
            }
        } else if (data?.unitatAgregacio && nextHiddenUnitats.includes(data.unitatAgregacio)) {
            apiRef?.current?.setFieldValue('unitatAgregacio', null);
        }
        if (data?.agregacioMax && nextHiddenAgregacions.includes(data.agregacioMax)) {
            apiRef?.current?.setFieldValue('agregacioMax', null);
            if (data?.unitatAgregacioMax != null) {
                apiRef?.current?.setFieldValue('unitatAgregacioMax', null);
            }
        } else if (data?.unitatAgregacioMax && nextHiddenUnitats.includes(data.unitatAgregacioMax)) {
            apiRef?.current?.setFieldValue('unitatAgregacioMax', null);
        }
        if (Array.isArray(data?.indicadorsInfo)) {
            let changed = false;
            const nextRows = data.indicadorsInfo.map((row: Record<string, unknown>) => {
                const agregacio = typeof row?.agregacio === 'string' ? row.agregacio : undefined;
                const unitatAgregacio = typeof row?.unitatAgregacio === 'string' ? row.unitatAgregacio : undefined;
                const invalidAgregacio = !!(agregacio && nextHiddenAgregacions.includes(agregacio));
                const invalidUnitat = !!(unitatAgregacio && nextHiddenUnitats.includes(unitatAgregacio));
                if (invalidAgregacio || invalidUnitat) {
                    changed = true;
                    const updatedRow = { ...row };
                    if (invalidAgregacio) {
                        delete updatedRow.agregacio;
                        delete updatedRow.unitatAgregacio;
                    } else if (invalidUnitat) {
                        delete updatedRow.unitatAgregacio;
                    }
                    return updatedRow;
                }
                return row;
            });
            if (changed) {
                apiRef?.current?.setFieldValue('indicadorsInfo', nextRows);
            }
        }
    };

    const handleTipusGraficChange = (value: string) => {
        const nextHiddenTipusDades = getHiddenTipusDadesForGrafic(value);
        const currentTipusDadesValid = !!(data?.tipusDades && !nextHiddenTipusDades.includes(data.tipusDades));
        if (data?.tipusDades && !currentTipusDadesValid) {
            apiRef?.current?.setFieldValue('tipusDades', null);
            if (data?.agruparPerDimensioDescomposicio) {
                apiRef?.current?.setFieldValue('agruparPerDimensioDescomposicio', false);
            }
            if (data?.descomposicioDimensio != null) {
                apiRef?.current?.setFieldValue('descomposicioDimensio', null);
            }
        }
        const effectiveTipusDades = currentTipusDadesValid ? data.tipusDades : undefined;
        let effectiveAgrupar = currentTipusDadesValid ? data?.agruparPerDimensioDescomposicio : false;
        if (value === 'PIE_CHART' && effectiveTipusDades === 'UN_INDICADOR_AMB_DESCOMPOSICIO') {
            if (!effectiveAgrupar) {
                apiRef?.current?.setFieldValue('agruparPerDimensioDescomposicio', true);
            }
            effectiveAgrupar = true;
        }
        if (effectiveTipusDades !== 'DOS_INDICADORS' && data?.tipusValors != null) {
            apiRef?.current?.setFieldValue('tipusValors', null);
        }
        if (effectiveTipusDades !== 'UN_INDICADOR_AMB_DESCOMPOSICIO' && data?.descomposicioDimensio != null && currentTipusDadesValid) {
            apiRef?.current?.setFieldValue('descomposicioDimensio', null);
        }
        const nextAplicaTemps = aplicaTempsAgrupacioForGrafic(value, effectiveTipusDades, effectiveAgrupar);
        if (!nextAplicaTemps && data?.tempsAgrupacio != null) {
            apiRef?.current?.setFieldValue('tempsAgrupacio', null);
        }
        clearIncompatibleAgregacions(
            getHiddenAgregacioValuesForGrafic(
                value,
                effectiveTipusDades,
                nextAplicaTemps ? data?.tempsAgrupacio : undefined,
                effectiveAgrupar
            ),
            nextAplicaTemps ? getUnitatsSuperiorsATemps(data?.tempsAgrupacio) : []
        );
    };

    const handleTipusDadesChange = (value: string) => {
        let nextAgrupar = value === 'UN_INDICADOR_AMB_DESCOMPOSICIO' ? data?.agruparPerDimensioDescomposicio : false;
        if (value !== 'UN_INDICADOR_AMB_DESCOMPOSICIO') {
            if (data?.agruparPerDimensioDescomposicio) {
                apiRef?.current?.setFieldValue('agruparPerDimensioDescomposicio', false);
            }
            if (data?.descomposicioDimensio != null) {
                apiRef?.current?.setFieldValue('descomposicioDimensio', null);
            }
        } else if (chartType === 'PIE_CHART') {
            if (!data?.agruparPerDimensioDescomposicio) {
                apiRef?.current?.setFieldValue('agruparPerDimensioDescomposicio', true);
            }
            nextAgrupar = true;
        }
        if (value !== 'DOS_INDICADORS' && data?.tipusValors != null) {
            apiRef?.current?.setFieldValue('tipusValors', null);
        }
        const nextAplicaTemps = aplicaTempsAgrupacioForGrafic(chartType, value, nextAgrupar);
        clearIncompatibleAgregacions(
            getHiddenAgregacioValuesForGrafic(
                chartType,
                value,
                nextAplicaTemps ? data?.tempsAgrupacio : undefined,
                nextAgrupar
            ),
            nextAplicaTemps ? getUnitatsSuperiorsATemps(data?.tempsAgrupacio) : []
        );
    };

    const handleAgregacioChange = (value: string) => {
        if (!AGREGACIONS_AMB_UNITAT.includes(value) && data?.unitatAgregacio != null) {
            apiRef?.current?.setFieldValue('unitatAgregacio', null);
        }
    };

    const handleAgregacioMaxChange = (value: string) => {
        if (!AGREGACIONS_AMB_UNITAT.includes(value) && data?.unitatAgregacioMax != null) {
            apiRef?.current?.setFieldValue('unitatAgregacioMax', null);
        }
    };

    const handleAgruparPerDimensioChange = (value: boolean) => {
        if (value) {
            apiRef?.current?.setFieldValue('tempsAgrupacio', undefined);
            return;
        }
        const nextAplicaTemps = aplicaTempsAgrupacioForGrafic(chartType, dataType, false);
        if (nextAplicaTemps && data?.tempsAgrupacio) {
            clearIncompatibleAgregacions(
                getHiddenAgregacioValuesForGrafic(chartType, dataType, data.tempsAgrupacio, false),
                getUnitatsSuperiorsATemps(data.tempsAgrupacio)
            );
        }
    };

    const handleTempsAgrupacioChange = (value: string) => {
        if (value) {
            apiRef?.current?.setFieldValue('agruparPerDimensioDescomposicio', undefined);
        }
        clearIncompatibleAgregacions(
            getHiddenAgregacioValuesForGrafic(chartType, dataType, value, false),
            getUnitatsSuperiorsATemps(value)
        );
    };

    const initializedRef = useRef(false);
    useEffect(() => {
        if (!initializedRef.current) {
            if (data?.mostrarCapcalera === undefined) {
                apiRef.current?.setFieldValue('lineWidth', 2);
            }
            initializedRef.current = true;
        }
    }, [data]);
    const indicadorDimensioNamedQueries = React.useMemo(() => [`filterByAppGroupByNom:${data?.aplicacio?.id}`], [data?.aplicacio?.id]);

    if (mode === 'stats') {
        return renderStatsFields();
    }

    if (mode === 'indicators') {
        return <Grid container spacing={2}>{renderIndicatorFields()}</Grid>;
    }

    if (mode === 'visual') {
        return renderVisualContent();
    }

    return (
        <Grid container spacing={2}>
            <Grid size={{xs: 12, sm: 8}}>
                {renderStatsFields()}
            </Grid>
            <Grid id={'cv'} size={{xs: 12, sm: 4}}>
                <VisualAttributesPanel widgetType="grafic" title={t($ => $.page.widget.form.configVisual)}>
                    {renderVisualContent()}
                </VisualAttributesPanel>
            </Grid>
        </Grid>
    );

    function renderStatsFields() {
        return (
            <EstadisticaWidgetFormFields>
                {renderIndicatorFields()}
            </EstadisticaWidgetFormFields>
        );
    }

    function renderIndicatorFields() {
        return (
            <>
                <Grid size={12}><Divider sx={{ my: 1 }} >{t($ => $.page.widget.form.grafic)}</Divider></Grid>
                {/* 1a fila: tipus de gràfic i tipus de dades */}
                <Grid size={6}><FormField name="tipusGrafic" hiddenEnumValues={TIPUS_GRAFIC_NO_SUPORTATS} onChange={handleTipusGraficChange} required/></Grid>
                { isChartTypeSelected && (
                    <>
                        <Grid size={6}>
                            <FormField name="tipusDades" hiddenEnumValues={tipusDadesOcultar} onChange={handleTipusDadesChange} required/>
                            <FieldHelp text={t($ => $.page.widget.form.help.tipusDades)} />
                        </Grid>
                        {/* 2a fila: indicador, títol, tipus i unitat d'agregació */}
                        { (isUnIndicador || isUnIndicadorAmbDescomposicio || isDosIndicadors) && (
                            <>
                                <Grid size={4}>
                                    <FormFieldCustomAdvancedSearch
                                        name="indicador"
                                        namedQueries={indicadorDimensioNamedQueries}
                                        advancedSearchColumns={columnesIndicador}
                                        advancedSearchDataGridProps={{ rowHeight: 30, }}
                                        advancedSearchDialogHeight={500}
                                        required
                                    />
                                </Grid>
                                <Grid size={4}><FormField name="titolIndicador" required={false} /></Grid>
                                <Grid size={2}>
                                    <FormField name="agregacio" hiddenEnumValues={hiddenAgregacioValues} onChange={handleAgregacioChange} required/>
                                    <FieldHelp text={t($ => $.page.widget.form.help.agregacio)} />
                                </Grid>
                                <Grid size={2}>
                                    <FormField
                                        name="unitatAgregacio"
                                        hiddenEnumValues={hiddenUnitatValues}
                                        required={data.agregacio === 'AVERAGE'}
                                        disabled={!AGREGACIONS_AMB_UNITAT.includes(data.agregacio)}
                                    />
                                    <FieldHelp text={t($ => $.page.widget.form.help.unitatAgregacio)} />
                                </Grid>
                            </>
                        )}
                        { isDosIndicadors && (
                            <>
                                <Grid size={4}>
                                    <FormFieldCustomAdvancedSearch
                                        name="indicadorMax"
                                        namedQueries={indicadorDimensioNamedQueries}
                                        advancedSearchColumns={columnesIndicador}
                                        advancedSearchDataGridProps={{ rowHeight: 30, }}
                                        advancedSearchDialogHeight={500}
                                        required
                                    />
                                </Grid>
                                <Grid size={4}><FormField name="titolIndicadorMax" required={false} /></Grid>
                                <Grid size={2}>
                                    <FormField name="agregacioMax" hiddenEnumValues={hiddenAgregacioValues} onChange={handleAgregacioMaxChange} required/>
                                </Grid>
                                <Grid size={2}>
                                    <FormField
                                        name="unitatAgregacioMax"
                                        hiddenEnumValues={hiddenUnitatValues}
                                        required={data.agregacioMax === 'AVERAGE'}
                                        disabled={!AGREGACIONS_AMB_UNITAT.includes(data.agregacioMax)}
                                    />
                                </Grid>
                                <Grid size={4}>
                                    <FormField name="tipusValors" required/>
                                </Grid>
                            </>
                        )}
                        {/* 3a fila: agrupació temporal i, si escau, dimensió de descomposició */}
                        <Grid size={isUnIndicadorAmbDescomposicio ? 4 : 12}>
                            <FormField
                                name="tempsAgrupacio"
                                onChange={handleTempsAgrupacioChange}
                                disabled={!aplicaTempsAgrupacio}
                                required={aplicaTempsAgrupacio}
                            />
                            <FieldHelp text={t($ => $.page.widget.form.help.tempsAgrupacio)} />
                        </Grid>
                        { isUnIndicadorAmbDescomposicio && (
                            <>
                                <Grid size={4}>
                                    <FormField
                                        name="agruparPerDimensioDescomposicio"
                                        type={"checkbox"}
                                        disabled={isPieTypeVisible}
                                        componentProps={isPieTypeVisible ? { checked: true } : undefined}
                                        onChange={handleAgruparPerDimensioChange}
                                    />
                                    <FieldHelp text={t($ => $.page.widget.form.help.agruparPerDimensioDescomposicio)} />
                                </Grid>
                                <Grid size={4}>
                                    <FormField name="descomposicioDimensio" namedQueries={indicadorDimensioNamedQueries} required/>
                                    <FieldHelp text={t($ => $.page.widget.form.help.descomposicioDimensio)} />
                                </Grid>
                            </>
                        )}
                        { isVarisIndicadors && (
                            <Grid size={12}>
                                <ColumnesTable name="indicadorsInfo"
                                               label={t($ => $.page.widget.grafic.indicadors)}
                                               value={data.indicadorsInfo}
                                               mostrarUnitat={true}
                                               hiddenAgregacioValues={hiddenAgregacioValues}
                                               hiddenUnitatValues={hiddenUnitatValues}
                                               onChange={(value) => {
                                                   apiRef.current?.setFieldValue('indicadorsInfo', value);
                                               }}
                                />
                            </Grid>
                        )}
                    </>
                )}
            </>
        );
    }

    function renderVisualContent() {
        return (
            <Box sx={{ p: 2 }}>
                <Typography variant="subtitle2" sx={{ mb: 2 }}>{t($ => $.page.widget.form.preview)}</Typography>
                <Box sx={{ height: '240px' }}>
                    <WidgetPreview
                            widgetType="GRAFIC"
                            widgetData={previewData}
                            dashboardPlantilla={dashboardPlantilla}
                        />
                </Box>
                {showOverrideFields && renderGraficFormFields()}
            </Box>
        );
    }

    // Render form fields for grafic widget
    function renderGraficFormFields() {
        return (
            <Grid container spacing={2}>
                <Grid size={12}><Typography variant="subtitle2" sx={{ mt: 3, mb: 0 }}>{t($ => $.page.widget.form.configGeneral)}</Typography></Grid>
                <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="colorText" label={t($ => $.page.widget.atributsVisuals.colorText)} type="color" required={false} /></Grid>
                <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="colorFons" label={t($ => $.page.widget.atributsVisuals.colorFons)} type="color" required={false} /></Grid>
                <Grid size={12}><FormField name="mostrarVora" label={t($ => $.page.widget.atributsVisuals.mostrarVora)} type="checkbox" /></Grid>
                { isMostrarVora && (
                    <>
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="colorVora" label={t($ => $.page.widget.atributsVisuals.colorVora)} type="color" required={false} /></Grid>
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="ampleVora" label={t($ => $.page.widget.atributsVisuals.ampleVora)} type="number" required={false} /></Grid>
                    </>
                )}
                {/*<Grid size={12} sx={{backgroundColor: 'background.paper'}}><FormField name="atributsVisuals.colorsPaleta" label="Colors de la paleta" type="color" /></Grid>*/}
                <Grid size={12} sx={{backgroundColor: 'background.paper'}}><ColorPaletteSelector initialColors={data?.colorsPaleta} onPaletteChange={handlePaletteChange} /></Grid>
                { (isBarTypeVisible || isLineTypeVisible || isScatterTypeVisible) && (
                    <>
                        <Grid size={12}><FormField name="mostrarReticula" label={t($ => $.page.widget.atributsVisuals.mostrarReticula)} type="checkbox" /></Grid>
                        <Grid size={12}><FormField name="llegendaX" /></Grid>
                    </>
                )}
                {isBarTypeVisible && (
                    <>
                        <Grid size={12}><Typography variant="subtitle2" sx={{ mt: 1, mb: 1 }}>{t($ => $.page.widget.form.graficBar)}</Typography></Grid>
                        <Grid size={6}><FormField name="barStacked" label={t($ => $.page.widget.atributsVisuals.barStacked)} type="checkbox" /></Grid>
                        <Grid size={6}><FormField name="barHorizontal" label={t($ => $.page.widget.atributsVisuals.barHorizontal)} type="checkbox" /></Grid>
                    </>
                )}
                {(isLineTypeVisible || isSparkLineTypeVisible) && (
                    <>
                        <Grid size={12}><Typography variant="subtitle2" sx={{ mt: 1, mb: 1 }}>{t($ => $.page.widget.form.graficLin)}</Typography></Grid>
                        <Grid size={6}><FormField name="lineShowPoints" label={t($ => $.page.widget.atributsVisuals.lineShowPoints)} type="checkbox" /></Grid>
                        <Grid size={6}><FormField name="area" label={t($ => $.page.widget.atributsVisuals.area)} type="checkbox" /></Grid>
                        <Grid size={6}><FormField name="lineSmooth" label={t($ => $.page.widget.atributsVisuals.lineSmooth)} type="checkbox" /></Grid>
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="lineWidth" label={t($ => $.page.widget.atributsVisuals.lineWidth)} type="number" required={false} /></Grid>
                    </>
                )}
                {isPieTypeVisible && (
                    <>
                        <Grid size={6}><Typography variant="subtitle2" sx={{ mt: 1, mb: 1 }}>{t($ => $.page.widget.form.graficPst)}</Typography></Grid>
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="outerRadius" label={t($ => $.page.widget.atributsVisuals.outerRadius)} type="number" required={false} /></Grid>
                        <Grid size={6}><FormField name="pieDonut" label={t($ => $.page.widget.atributsVisuals.pieDonut)} type="checkbox" /></Grid>
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="innerRadius" label={t($ => $.page.widget.atributsVisuals.innerRadius)} type="number" required={false} /></Grid>
                        <Grid size={6}><FormField name="pieShowLabels" label={t($ => $.page.widget.atributsVisuals.pieShowLabels)} type="checkbox" /></Grid>
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="labelSize" label={t($ => $.page.widget.atributsVisuals.labelSize)} type="number" required={false} /></Grid>
                    </>
                )}
                {isGaugeTypeVisible && (
                    <>
                        <Grid size={12}><Typography variant="subtitle2" sx={{ mt: 1, mb: 1 }}>{t($ => $.page.widget.form.graficGug)}</Typography></Grid>
                        { !(isDosIndicadors && data?.tipusValors === 'PERCENTAGE') && (
                            <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="gaugeMin" label={t($ => $.page.widget.atributsVisuals.gaugeMin)} type="number" required={false} /></Grid>
                        )}
                        { !isDosIndicadors && (
                            <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="gaugeMax" label={t($ => $.page.widget.atributsVisuals.gaugeMax)} type="number" required={false} /></Grid>
                        )}
                        {/*<Grid size={12}><FormField name="atributsVisuals.gaugeColors" label="Colors (separats per comes)" /></Grid>*/}
                        <Grid size={12} sx={{backgroundColor: 'background.paper'}}><FormField name="gaugeRangs" label={t($ => $.page.widget.atributsVisuals.gaugeRangs)} /></Grid>
                    </>
                )}
                {isHeatTypeVisible && (
                    <>
                        <Grid size={12}><Typography variant="subtitle2" sx={{ mt: 1, mb: 1 }}>{t($ => $.page.widget.form.graficMap)}</Typography></Grid>
                        {/*<Grid size={12}><FormField name="atributsVisuals.heatmapColors" label="Colors (separats per comes)" /></Grid>*/}
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="heatmapMinValue" label={t($ => $.page.widget.atributsVisuals.heatmapMinValue)} type="number" required={false} /></Grid>
                        <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="heatmapMaxValue" label={t($ => $.page.widget.atributsVisuals.heatmapMaxValue)} type="number" required={false} /></Grid>
                    </>
                )}
                <Grid size={12}><Typography variant="subtitle2" sx={{ mt: 3, mb: 2 }}>{t($ => $.page.widget.form.configFont)}</Typography></Grid>
                <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="midaFontTitol" label={t($ => $.page.widget.atributsVisuals.midaFontTitol)} type="number" required={false} /></Grid>
                <Grid size={6} sx={{backgroundColor: 'background.paper'}}><FormField name="midaFontDescripcio" label={t($ => $.page.widget.atributsVisuals.midaFontDescripcio)} type="number" required={false} /></Grid>
            </Grid>
        );
    }
}

export default EstadisticaGraficWidgetForm;
