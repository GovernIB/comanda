import { describe, expect, it } from 'vitest';
import {
    getHiddenAgregacioValuesForGrafic,
    getPeriodLevel,
    getUnitatsSuperiorsATemps,
    isUnitatSuperiorATemps,
} from './agregacions';

describe('agregacions', () => {
    it('getPeriodLevel_retornaNivellCorrecteICeroPerValorsBuitsODesconeguts', () => {
        expect(getPeriodLevel(undefined)).toBe(0);
        expect(getPeriodLevel('')).toBe(0);
        expect(getPeriodLevel('DESCONEGUT')).toBe(0);
        expect(getPeriodLevel('DIA')).toBe(1);
        expect(getPeriodLevel('SETMANA')).toBe(2);
        expect(getPeriodLevel('MES')).toBe(3);
        expect(getPeriodLevel('TRIMESTRE')).toBe(4);
        expect(getPeriodLevel('ANY')).toBe(5);
    });

    it('getUnitatsSuperiorsATemps_retornaNomésLesUnitatsMesGruixudes', () => {
        expect(getUnitatsSuperiorsATemps(undefined)).toEqual([]);
        expect(getUnitatsSuperiorsATemps('DESCONEGUT')).toEqual([]);
        expect(getUnitatsSuperiorsATemps('DIA')).toEqual(['SETMANA', 'MES', 'TRIMESTRE', 'ANY']);
        expect(getUnitatsSuperiorsATemps('SETMANA')).toEqual(['MES', 'TRIMESTRE', 'ANY']);
        expect(getUnitatsSuperiorsATemps('MES')).toEqual(['TRIMESTRE', 'ANY']);
        expect(getUnitatsSuperiorsATemps('TRIMESTRE')).toEqual(['ANY']);
        expect(getUnitatsSuperiorsATemps('ANY')).toEqual([]);
    });

    it('isUnitatSuperiorATemps_nomesAplicaAAgregacionsAmbUnitat', () => {
        expect(isUnitatSuperiorATemps('AVERAGE', 'MES', 'DIA')).toBe(true);
        expect(isUnitatSuperiorATemps('MAX', 'ANY', 'TRIMESTRE')).toBe(true);
        expect(isUnitatSuperiorATemps('MIN', 'SETMANA', 'DIA')).toBe(true);

        expect(isUnitatSuperiorATemps('AVERAGE', 'DIA', 'DIA')).toBe(false);
        expect(isUnitatSuperiorATemps('AVERAGE', 'DIA', 'MES')).toBe(false);
        expect(isUnitatSuperiorATemps('SUM', 'ANY', 'DIA')).toBe(false);
        expect(isUnitatSuperiorATemps('INITIAL', 'ANY', 'DIA')).toBe(false);
        expect(isUnitatSuperiorATemps('AVERAGE', undefined, 'DIA')).toBe(false);
        expect(isUnitatSuperiorATemps('AVERAGE', 'MES', undefined)).toBe(false);
        expect(isUnitatSuperiorATemps(undefined, 'MES', 'DIA')).toBe(false);
    });

    it('getHiddenAgregacioValuesForGrafic_aplicaReglesPerTipusGraficITipusDades', () => {
        expect(getHiddenAgregacioValuesForGrafic('BAR_CHART', 'UN_INDICADOR')).toEqual(['FIRST_SEEN', 'LAST_SEEN']);
        expect(getHiddenAgregacioValuesForGrafic('LINE_CHART', 'VARIS_INDICADORS')).toEqual(['FIRST_SEEN', 'LAST_SEEN']);
        expect(getHiddenAgregacioValuesForGrafic('PIE_CHART', 'VARIS_INDICADORS')).toEqual(['FIRST_SEEN', 'LAST_SEEN', 'DIFFERENCE']);
        expect(getHiddenAgregacioValuesForGrafic('GAUGE_CHART', 'UN_INDICADOR')).toEqual(['FIRST_SEEN', 'LAST_SEEN', 'DIFFERENCE']);
        expect(getHiddenAgregacioValuesForGrafic('BAR_CHART', 'DOS_INDICADORS')).toEqual(['FIRST_SEEN', 'LAST_SEEN', 'PERCENTAGE']);
        expect(getHiddenAgregacioValuesForGrafic('GAUGE_CHART', 'DOS_INDICADORS')).toEqual(['FIRST_SEEN', 'LAST_SEEN', 'DIFFERENCE', 'PERCENTAGE']);
    });
});
