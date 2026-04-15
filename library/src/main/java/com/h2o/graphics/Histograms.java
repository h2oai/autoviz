package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.HistogramsResult;
import com.h2o.util.LinearScale;
import com.h2o.util.Statistics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Histograms {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int nRows, nCols, nBars;
    String transformation = "none";
    int digits = Globals.DIGITS;
    String mark = "bar";
    String jsonDialect = Parameters.VEGA;

    public Histograms(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public HistogramsResult compute(Parameters parameters) {

        int colIndex = -1;
        nBars = 0;
        if (parameters != null) {
            if (parameters.number_of_bars > 0)
                nBars = parameters.number_of_bars;
            if (parameters.variable_name != null)
                colIndex = dataSource.getColIndex(parameters.variable_name);
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
            if (parameters.transformation != null)
                transformation = parameters.transformation;
            if (parameters.mark != null)
                mark = parameters.mark;
        }

        if (colIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_VARIABLE_NAME + " not found");

        aggregatedTable = dataSource.getAggregatedTable(new int[]{colIndex});
        if (aggregatedTable == null)
            return null;

        colIndex = 0;    // because we aggregated on only one column
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();

        if (nBars <= 0)
            nBars = (int) (3 + Math.log(nRows) / Math.log(2) * Math.log(nRows) / Math.log(10));
        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            double count = aggregatedTable.getCount(i);
            counts[i] = count;
        }

        double[] values = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            values[i] = aggregatedTable.getDoubleValue(i, colIndex);
        }
        values = Statistics.transform(values, counts, transformation);

        List<Long> frequencies = new ArrayList<Long>();
        double[] dataLimits = Table.getLimits(values, null);
        Map<String, Double> bestScale = LinearScale.compute(dataLimits, 3, .8);

        boolean probabilityBars = (transformation.equals("none") && aggregatedTable.isIntegerColumn(colIndex) && dataLimits[1] - dataLimits[0] < 50);
        if (probabilityBars) {
            nBars = (int) (dataLimits[1] - dataLimits[0]) + 1;
            bestScale.put("scaleMin", dataLimits[0]);
            bestScale.put("scaleMax", dataLimits[1]);
            bestScale.put("numTicks", dataLimits[1] - dataLimits[0] + 1);
            if (parameters.mark == null)
                mark = "rule";
        } else {
            bestScale = LinearScale.bestLinearScale(dataLimits);
            double bars = bestScale.get("numTicks");
            for (int barsPerTick = 1; barsPerTick < 20; barsPerTick++) {
                bars = barsPerTick * (bestScale.get("numTicks") - 1);
                if (bars >= nBars)
                    break;
            }
            nBars = (int) bars;
        }

        double scaleMin = bestScale.get("scaleMin");
        double scaleMax = bestScale.get("scaleMax");
        double numTicks = bestScale.get("numTicks");

        double[] binCounts = new double[nBars];
        for (int i = 0; i < nRows; i++) {
            int binIndex = 0;
            double x = values[i];
            if (!Globals.isMissing(x)) {
                binIndex = (int) (nBars * (Globals.ONE_MINUS_EPSILON * (x - scaleMin) / (scaleMax - scaleMin)));
                binCounts[binIndex] = binCounts[binIndex] + counts[i];
            }
        }
        for (int k = 0; k < nBars; k++) {
            frequencies.add(Math.round(binCounts[k]));
        }
        String variableName = aggregatedTable.getColNames()[colIndex];
        if (jsonDialect.equals(Parameters.VEGA)) {
            HistogramsResult.Vega histogramsResult = new HistogramsResult().new Vega();
            histogramsResult.schema = Globals.VEGA_LITE_SCHEMA;
            Double start = Double.valueOf(scaleMin);
            Double width = (scaleMax - scaleMin) / nBars;
            Double step = width;
            if (probabilityBars) {
                width = 1.0;
                step = 1.0;
            }
            List<Map<String, Double>> bars = new ArrayList();
            for (int k = 0; k < nBars; k++) {
                Map<String, Double> bar = new HashMap();
                bar.put("bin_start", Formatter.roundDouble(start, digits));
                bar.put("bin_end", Formatter.roundDouble(start + width , digits));
                bar.put("count", Double.valueOf(frequencies.get(k)));
                start += width;
                bars.add(bar);
            }
            histogramsResult.data = new HashMap();
            histogramsResult.data.put("values", bars);
            histogramsResult.mark = new HashMap();
            histogramsResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xbins = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", variableName);
            xbins.put("binned", true);
            xbins.put("step", step);
            xAttributes.put("bin", xbins);
            xAttributes.put("field", "bin_start");
            xAttributes.put("type", "quantitative");
            xAttributes.put("axis", xAxisAttributes);
            histogramsResult.encoding.put("x", xAttributes);
            Map x2Attributes = new HashMap();
            x2Attributes.put("field", "bin_end");
            histogramsResult.encoding.put("x2", x2Attributes);
            Map yAttributes = new HashMap();
            yAttributes.put("field", "count");
            yAttributes.put("type", "quantitative");
            histogramsResult.encoding.put("y", yAttributes);
            if (probabilityBars) {
                histogramsResult.mark.put("type", "rule");
                histogramsResult.mark.put("size", Double.valueOf(3.0));
                histogramsResult.mark.put("color", "blue");
            } else {
                histogramsResult.mark.put("type", "bar");
            }
            return histogramsResult;
        }
        return null;
    }
}
