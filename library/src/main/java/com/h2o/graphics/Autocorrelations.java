package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.AutocorrelationsResult;
import com.h2o.util.Statistics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Autocorrelations {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String jsonDialect = Parameters.VEGA;

    public Autocorrelations(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public AutocorrelationsResult compute(Parameters parameters) {

        /* get parameters */
        int xColIndex = -1;
        int yColIndex = -1;
        String subtype = Parameters.JSON_ACF;
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.x_variable_name != null)
                xColIndex = dataSource.getColIndex(parameters.x_variable_name);
            if (parameters.y_variable_name != null)
                yColIndex = dataSource.getColIndex(parameters.y_variable_name);
            if (parameters.subtype != null)
                subtype = parameters.subtype;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        if (xColIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_X_VARIABLE_NAME + " not found");

        if (subtype.equals(Parameters.JSON_CCF) && yColIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_Y_VARIABLE_NAME + " not found");

        if (dataSource.isCategorical()[xColIndex] || (yColIndex >= 0 && dataSource.isCategorical()[yColIndex]))
            throw new IllegalArgumentException("categorical column cannot be used for time series plots");

        int[] colIndices;
        if (yColIndex < 0)
            colIndices = new int[]{xColIndex};
        else
            colIndices = new int[]{xColIndex, yColIndex};
        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null) {
            return null;
        }
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();
        int nLags = Math.min(25, nRows);
        xColIndex = 0;
        if (yColIndex >= 0)
            yColIndex = 1;

        String xVarName = aggregatedTable.getColNames()[0];
        String yVarName = aggregatedTable.getColNames()[1];

        double[] x = new double[nRows];
        double[] y = new double[nRows];
        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            x[i] = aggregatedTable.getDoubleValue(i, xColIndex);
            y[i] = aggregatedTable.getDoubleValue(i, yColIndex);
            counts[i] = aggregatedTable.getCount(i);
        }
        double[][] graph;
        if (subtype.equals(Parameters.JSON_CCF) && yColIndex >= 0) {
            graph = Statistics.crossCorrelationFunction(x, y, counts, nLags);
        } else {
            graph = Statistics.autoCorrelationFunction(x, counts, nLags);
            if (subtype.equals(Parameters.JSON_PACF)) {
                graph = Statistics.partialAutoCorrelationFunction(graph, nRows, nLags);
            }
        }

        List<Double> yValues = new ArrayList<Double>();
        List<Integer> xValues = new ArrayList<Integer>();
        for (int i = 0; i < graph.length; i++) {
            Double g = graph[i][0];
            g = Formatter.roundDouble(g, digits);
            if (g == null)
                g = Double.NaN;
            yValues.add(g);
            if (subtype.equals(Parameters.JSON_CCF))
                xValues.add(Integer.valueOf((int) (i - graph.length / 2.0)));
            else
                xValues.add(Integer.valueOf(i));
        }

        if (jsonDialect.equals(Parameters.VEGA)) {
            AutocorrelationsResult.Vega autocorrelationsResult = new AutocorrelationsResult().new Vega();
            String method = "";
            String label = "";
            if (subtype.equals(Parameters.JSON_ACF)) {
                method = "Autocorrelation";
                label = xVarName;
            } else if (subtype.equals(Parameters.JSON_PACF)) {
                method = "Partial Autocorrelation";
                label = xVarName;
            } else if (subtype.equals(Parameters.JSON_CCF)) {
                method = "Cross Correlation";
                label = xVarName + " and " + yVarName;
            }
            autocorrelationsResult.title = method + " Plot for " + label;
            String xField = "x";
            String yField = "y";
            String xType = "quantitative";
            String yType = "quantitative";
            List<Map<String, String>> bar = new ArrayList();
            for (int k = 0; k < xValues.size(); k++) {
                Map<String, String> barValues = new HashMap();
                barValues.put("x", xValues.get(k).toString());
                barValues.put("y", yValues.get(k).toString());
                bar.add(barValues);
            }
            autocorrelationsResult.data = new HashMap();
            autocorrelationsResult.data.put("values", bar);
            autocorrelationsResult.mark = "bar";
            autocorrelationsResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", "Lag");
            xAxisAttributes.put("domain", false);
            xAxisAttributes.put("ticks", false);
            xAxisAttributes.put("labelAngle", 0);
            xAxisAttributes.put("labelPadding", 4);
            xAttributes.put("field", xField);
            xAttributes.put("type", xType);
            xAttributes.put("axis", xAxisAttributes);
            autocorrelationsResult.encoding.put("x", xAttributes);
            Map yAttributes = new HashMap();
            Map yAxisAttributes = new HashMap();
            yAxisAttributes.put("title", method);
            yAttributes.put("field", yField);
            yAttributes.put("type", yType);
            yAttributes.put("axis", yAxisAttributes);
            autocorrelationsResult.encoding.put("y", yAttributes);
            return autocorrelationsResult;
        }
        return null;
    }
}