// Agregacions per a les quals té sentit indicar una unitat (període) d'agregació.
export const AGREGACIONS_AMB_UNITAT: string[] = ['AVERAGE', 'MAX', 'MIN'];

// Agregacions que retornen una data (no admeten comparació amb el període anterior ni gràfics).
export const AGREGACIONS_DATA: string[] = ['FIRST_SEEN', 'LAST_SEEN'];

// Tipus de gràfic pendents d'implementació i rebutjats pel backend.
export const TIPUS_GRAFIC_NO_SUPORTATS: string[] = ['SCATTER_CHART', 'HEATMAP_CHART'];

// Ordre creixent de granularitat dels períodes (replicant ValidWidgetValidator / ValidGraficWidgetValidator).
export const PERIODE_UNITAT_ORDRE: string[] = ['DIA', 'SETMANA', 'MES', 'TRIMESTRE', 'ANY'];

export const getPeriodLevel = (unitat?: string): number =>
    unitat ? PERIODE_UNITAT_ORDRE.indexOf(unitat) + 1 : 0;

export const getUnitatsSuperiorsATemps = (tempsAgrupacio?: string): string[] => {
    const level = getPeriodLevel(tempsAgrupacio);
    if (level === 0) return [];
    return PERIODE_UNITAT_ORDRE.filter((u) => getPeriodLevel(u) > level);
};

export const isUnitatSuperiorATemps = (
    agregacio?: string,
    unitatAgregacio?: string,
    tempsAgrupacio?: string
): boolean => {
    if (!agregacio || !AGREGACIONS_AMB_UNITAT.includes(agregacio) || !unitatAgregacio || !tempsAgrupacio) {
        return false;
    }
    return getPeriodLevel(unitatAgregacio) > getPeriodLevel(tempsAgrupacio);
};

export const getHiddenTipusDadesForGrafic = (tipusGrafic?: string): string[] => {
    if (tipusGrafic === 'PIE_CHART' || tipusGrafic === 'SCATTER_CHART' || tipusGrafic === 'HEATMAP_CHART') {
        return ['UN_INDICADOR', 'DOS_INDICADORS'];
    }
    if (tipusGrafic === 'BAR_CHART' || tipusGrafic === 'LINE_CHART') {
        return ['DOS_INDICADORS'];
    }
    if (tipusGrafic === 'SPARK_LINE_CHART') {
        return ['DOS_INDICADORS', 'UN_INDICADOR_AMB_DESCOMPOSICIO', 'VARIS_INDICADORS'];
    }
    if (tipusGrafic === 'GAUGE_CHART') {
        return ['UN_INDICADOR_AMB_DESCOMPOSICIO', 'VARIS_INDICADORS'];
    }
    return [];
};

export const aplicaTempsAgrupacioForGrafic = (
    tipusGrafic?: string,
    tipusDades?: string,
    agruparPerDimensioDescomposicio?: boolean
): boolean => {
    if (tipusGrafic === 'GAUGE_CHART' || tipusGrafic === 'PIE_CHART') {
        return false;
    }
    return !(tipusDades === 'UN_INDICADOR_AMB_DESCOMPOSICIO' && agruparPerDimensioDescomposicio === true);
};

export const getHiddenAgregacioValuesForGrafic = (
    tipusGrafic?: string,
    tipusDades?: string,
    tempsAgrupacio?: string,
    agruparPerDimensioDescomposicio?: boolean
): string[] => {
    const hidden = [...AGREGACIONS_DATA];
    const aplicaTemps = aplicaTempsAgrupacioForGrafic(tipusGrafic, tipusDades, agruparPerDimensioDescomposicio);
    if (
        tipusGrafic === 'PIE_CHART'
        || tipusGrafic === 'GAUGE_CHART'
        || (aplicaTemps && tempsAgrupacio === 'DIA')
    ) {
        hidden.push('DIFFERENCE');
    }
    if (tipusGrafic === 'GAUGE_CHART' || tipusDades === 'DOS_INDICADORS') {
        hidden.push('PERCENTAGE');
    }
    return hidden;
};
