package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.DistributionPlotsResult;
import com.h2o.util.Distributions;
import com.h2o.util.Sorts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DistributionPlots {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    Boolean isTransposed = false;
    String jsonDialect = Parameters.VEGA;

    public DistributionPlots(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public DistributionPlotsResult compute(Parameters parameters) {
        /* get parameters */

        String subtype = Parameters.JSON_PROBABILITY_PLOT;
        String distribution = Parameters.JSON_NORMAL;
        String mark = "point";
        int xColIndex = -1;
        int yColIndex = -1;
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.x_variable_name != null)
                xColIndex = dataSource.getColIndex(parameters.x_variable_name);
            if (parameters.y_variable_name != null)
                yColIndex = dataSource.getColIndex(parameters.y_variable_name);
            if (parameters.subtype != null)
                subtype = parameters.subtype;
            if (parameters.distribution != null)
                distribution = parameters.distribution;
            if (parameters.transpose != null)
                isTransposed = parameters.transpose;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
            if (parameters.mark != null && (parameters.mark.equals("point") || parameters.mark.equals("square")))
                mark = parameters.mark;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        if (xColIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_X_VARIABLE_NAME + " not found");

        if (subtype.equals(Parameters.JSON_QUANTILE_PLOT) && yColIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_Y_VARIABLE_NAME + " not found");

        if (dataSource.isCategorical()[xColIndex] || (yColIndex >= 0 && dataSource.isCategorical()[yColIndex]))
            throw new IllegalArgumentException("categorical column cannot be used for distribution plot");

        if (subtype.equals(Parameters.JSON_PROBABILITY_PLOT) && yColIndex >= 0)
            throw new IllegalArgumentException("cannot specify two variables for probability plot");

        int[] colIndices = new int[]{xColIndex, yColIndex};
        if (yColIndex < 0)
            colIndices = new int[]{xColIndex};
        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null)
            return null;
        String[] colNames = aggregatedTable.getColNames();

        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();
        xColIndex = 0;
        if (yColIndex >= 0)
            yColIndex = 1;
        boolean isAggregated = false;
        double total = 0.;
        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            double count = aggregatedTable.getCount(i);
            if (count > 1)
                isAggregated = true;
            counts[i] = count;
            total += count;
        }

        String xVariableName = colNames[xColIndex];
        String yVariableName = null;
        List<Double> xValues = new ArrayList<Double>();
        List<Double> yValues = new ArrayList<Double>();
        int[] xRowIndices = sortValues(xColIndex, nRows);
        xValues = expandRows(counts, total, xRowIndices, xColIndex);

        if (subtype.equals(Parameters.JSON_QUANTILE_PLOT)) {
            int[] yRowIndices = sortValues(yColIndex, nRows);
            yVariableName = colNames[yColIndex];
            yValues = expandRows(counts, total, yRowIndices, yColIndex);
        } else if (subtype.equals(Parameters.JSON_PROBABILITY_PLOT)) {
            int n = xValues.size();
            double p = 0;
            double q = 1;
            int type = Distributions.NORMAL;
            yVariableName = Parameters.JSON_NORMAL + " Quantiles";
            if (distribution.equals(Parameters.JSON_UNIFORM)) {
                type = Distributions.UNIFORM;
                yVariableName = Parameters.JSON_UNIFORM + " Quantiles";
            }
            double[] orders = Distributions.orderStatistics(type, n, p, q);
            for (int i = 0; i < orders.length; i++) {
                yValues.add(Formatter.roundDouble(orders[i], digits));
            }
        }

        if (jsonDialect.equals(Parameters.VEGA)) {
            DistributionPlotsResult.Vega distributionPlotsResult = new DistributionPlotsResult().new Vega();
            distributionPlotsResult.schema = Globals.VEGA_LITE_SCHEMA;
            String xField = "x";
            String yField = "y";
            String xAxisLabel = xVariableName;
            String yAxisLabel = yVariableName;
            if (isTransposed) {
                xField = "y";
                yField = "x";
                xAxisLabel = yVariableName;
                yAxisLabel = xVariableName;
            }

            List<Map<String, Object>> points = new ArrayList();
            for (int i = 0; i < xValues.size(); i++) {
                Map<String, Object> point = new HashMap();
                Double xv = null;
                if (xValues != null)
                    xv = xValues.get(i);
                Double yv = null;
                if (yValues != null)
                    yv = yValues.get(i);
                if (xv != null && yv != null && !Globals.isMissing(xv) && !Globals.isMissing(yv)) {
                    point.put("x", Formatter.roundDouble((double) xv, digits));
                    point.put("y", Formatter.roundDouble((double) yv, digits));
                    points.add(point);
                }
            }
            distributionPlotsResult.data = new HashMap();
            distributionPlotsResult.data.put("values", points);
            Map markAttributes = new HashMap();
            markAttributes.put("type", mark);
            markAttributes.put("filled", Boolean.valueOf(true));
            markAttributes.put("size", 9);
            distributionPlotsResult.mark = markAttributes;
            distributionPlotsResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", xAxisLabel);
            xAttributes.put("field", xField);
            xAttributes.put("type", "quantitative");
            xAttributes.put("axis", xAxisAttributes);
            distributionPlotsResult.encoding.put("x", xAttributes);
            Map yAttributes = new HashMap();
            Map yAxisAttributes = new HashMap();
            yAxisAttributes.put("title", yAxisLabel);
            yAttributes.put("field", yField);
            yAttributes.put("type", "quantitative");
            yAttributes.put("axis", yAxisAttributes);
            distributionPlotsResult.encoding.put("y", yAttributes);
            return distributionPlotsResult;
        }
        return null;
    }

    private List expandRows(double[] counts, double total, int[] rowIndices, int colIndex) {
        List values = new ArrayList();
        for (int i = 0; i < nRows; i++) {
            double rawCount = counts[i];
            double proportion = rawCount / total;
            int weightedCount = (int) (proportion * nRows);
            if (weightedCount < 1)
                weightedCount = 1;
            for (int j = 0; j < weightedCount; j++) {
                double value = aggregatedTable.getDoubleValue(rowIndices[i], colIndex);
                if (!Double.isNaN(value))
                    values.add(Formatter.roundDouble(value, digits));
            }
        }
        return values;
    }

    private int[] sortValues(int colIndex, int nRows) {
        if (colIndex < 0 || aggregatedTable.isCategorical[colIndex])
            return null;
        double[] values = new double[nRows];
        for (int i = 0; i < nRows; i++)
            values[i] = aggregatedTable.getDoubleValue(i, colIndex);
        return Sorts.indexedDoubleArraySort(values);
    }
}