package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.LoessRegressionsResult;
import com.h2o.util.Sorts;

import java.util.*;

public class LoessRegressions {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String jsonDialect = Parameters.VEGA;
    double bandwidth = .5;
    boolean isLookingForOutliers = false;

    public LoessRegressions(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private int iterations = 5;

    public LoessRegressionsResult compute(Parameters parameters) {
        /* get parameters */
        int yColIndex = 0;
        int xColIndex = 0;
        String mark = "circle";
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.y_variable_name != null)
                yColIndex = dataSource.getColIndex(parameters.y_variable_name);
            if (yColIndex == -1)
                yColIndex = 0;
            xColIndex = dataSource.getColIndex(parameters.x_variable_name);
            if (xColIndex == -1)
                xColIndex = 0;
            if (parameters.bandwidth != null)
                bandwidth = parameters.bandwidth;
            if (parameters.mark != null && (parameters.mark.equals("circle") || parameters.mark.equals("point") || parameters.mark.equals("square")))
                mark = parameters.mark;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        if (bandwidth <= 0 || bandwidth > 1)
            throw new IllegalArgumentException("illegal bandwidth");

        if (xColIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_X_VARIABLE_NAME + " not found");

        if (yColIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_Y_VARIABLE_NAME + " not found");

        aggregatedTable = dataSource.getAggregatedTable(new int[]{xColIndex, yColIndex});
        if (aggregatedTable == null)
            return null;

        xColIndex = 0;
        yColIndex = 1;
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();
        String[] colNames = aggregatedTable.getColNames();

        double[] counts = new double[nRows];
        double[] xdata = new double[nRows];
        double[] ydata = new double[nRows];
        Arrays.fill(counts, 1);
        boolean isAggregated = false;
        boolean isSeries = aggregatedTable.isSeriesColumn(yColIndex);
        for (int i = 0; i < nRows; i++) {
            double count = aggregatedTable.getCount(i);
            if (count > 1)
                isAggregated = true;
            counts[i] = count;
            ydata[i] = aggregatedTable.getDoubleValue(i, yColIndex);
            if (isSeries)
                xdata[i] = i;
            else
                xdata[i] = aggregatedTable.getDoubleValue(i, xColIndex);
        }
        if (xdata == null || ydata == null || xdata.length < 3 || ydata.length < 3 || xdata.length != ydata.length)
            return null;

        int[] indices = Sorts.indexedDoubleArraySort(xdata);
        double[] x = new double[nRows];
        double[] y = new double[nRows];
        double[] frequencies = new double[nRows];
        for (int i = 0; i < x.length; i++) {
            x[i] = xdata[indices[i]];
            y[i] = ydata[indices[i]];
            frequencies[i] = counts[indices[i]];
        }
        int neighbors = (int) (bandwidth * nRows);

        String xVariableName = colNames[xColIndex];
        String yVariableName = colNames[yColIndex];
        if (isSeries)
            xVariableName = "Case Index";
        double[] estimates = new double[nRows];
        double[] resids = new double[nRows];
        double[] sortedResiduals = new double[nRows];
        double[] weights = new double[nRows];
        Arrays.fill(weights, 1);

        for (int iteration = 0; iteration < iterations; ++iteration) {
            int[] window = new int[]{0, neighbors - 1};
            for (int i = 0; i < nRows; ++i) {
                double xi = x[i];
                if (i > 0)
                    moveWindow(x, frequencies, i, window);

                int left = window[0];
                int right = window[1];
                int limit;
                if (x[i] - x[left] > x[right] - x[i]) {
                    limit = left;
                } else {
                    limit = right;
                }

                double sumWeights = 0;
                double sumX = 0;
                double sumXSquared = 0;
                double sumY = 0;
                double sumXY = 0;
                double denom = Math.abs(1.0 / (x[limit] - xi));
                if (x[limit] == xi)
                    denom = 1.0;
                for (int k = left; k <= right; k++) {
                    double xk = x[k];
                    double yk = y[k];
                    double dist = xk - xi;
                    if (k < i)
                        dist = xi - xk;
                    double wt = tricube(dist * denom) * weights[k] * frequencies[k];
                    if (wt == 0.0)
                        wt = Globals.EPSILON;
                    double xkw = xk * wt;
                    sumWeights += wt;
                    sumX += xkw;
                    sumXSquared += xk * xkw;
                    sumY += yk * wt;
                    sumXY += yk * xkw;
                }

                double meanX = sumX / sumWeights;
                double meanY = sumY / sumWeights;
                double meanXY = sumXY / sumWeights;
                double meanXSquared = sumXSquared / sumWeights;
                if (sumWeights == 0 || Double.isNaN(sumWeights))
                    return null;

                double[] coefficients = new double[2];
                if (Math.sqrt(Math.abs(meanXSquared - meanX * meanX)) < Globals.FUZZ)
                    coefficients[1] = 0;
                else
                    coefficients[1] = (meanXY - meanX * meanY) / (meanXSquared - meanX * meanX);

                coefficients[0] = meanY - coefficients[1] * meanX;

                estimates[i] = coefficients[1] * xi + coefficients[0];
                resids[i] = Math.abs(y[i] - estimates[i]);
            }

            System.arraycopy(resids, 0, sortedResiduals, 0, nRows);
            Arrays.sort(sortedResiduals);
            double medianResidual = sortedResiduals[nRows / 2];
            for (int i = 0; i < nRows; i++) {
                double res6 = resids[i] / (6 * medianResidual);
                if (res6 >= 1) {
                    weights[i] = 0;
                } else {
                    double w = 1 - res6 * res6;
                    weights[i] = w * w;
                }
            }
        }
        List<Double> xValues = new ArrayList<Double>();
        List<Double> yValues = new ArrayList<Double>();
        List<Double> predicted = new ArrayList<Double>();
        List<Double> residuals = new ArrayList<Double>();
        for (int i = 0; i < nRows; i++) {
            xValues.add(x[i]);
            yValues.add(y[i]);
            predicted.add(estimates[i]);
            residuals.add(resids[i]);
        }
        Formatter.roundDoubles(xValues, digits);
        Formatter.roundDoubles(yValues, digits);
        Formatter.roundDoubles(predicted, digits);
        Formatter.roundDoubles(residuals, digits);

        if (jsonDialect.equals(Parameters.VEGA)) {
            LoessRegressionsResult.Vega loessRegressionsResult = new LoessRegressionsResult().new Vega();
            if (predicted == null)
                return null;
            loessRegressionsResult.schema = Globals.VEGA_LITE_SCHEMA;
            List<Map<String, Object>> points = new ArrayList();
            boolean hasOutliers = false;
            for (int i = 0; i < nRows; i++) {
                Map<String, Object> point = new HashMap();
                if (weights[i] == 0) {
                    weights[i] = 1;
                    hasOutliers = true;
                } else {
                    weights[i] = 0;
                }
                Double xv = null;
                if (xValues != null)
                    xv = xValues.get(i);
                Double yv = null;
                if (yValues != null)
                    yv = yValues.get(i);
                Double zv = null;
                if (predicted != null)
                    zv = predicted.get(i);
                String wv = "No";
                if (weights[i] == 1) {
                    wv = "Yes";
                }
                point.put("x", Formatter.roundDouble(xv, digits));
                point.put("y", Formatter.roundDouble(yv, digits));
                point.put("z", Formatter.roundDouble(zv, digits));
                point.put("Outliers", wv);
                point.put("count", Math.round(counts[i]));
                points.add(point);
            }
            if (isLookingForOutliers && !hasOutliers)
                return null;
            loessRegressionsResult.data = new HashMap();
            loessRegressionsResult.data.put("values", points);

            loessRegressionsResult.layer = new ArrayList();
            Map<String, Object> layerMap1 = new HashMap();
            layerMap1.put("mark", mark);
            Map encoding1 = new HashMap();
            Map xAttributes1 = new HashMap();
            Map xAxisAttributes1 = new HashMap();
            xAxisAttributes1.put("title", xVariableName);
            xAttributes1.put("field", "x");
            xAttributes1.put("type", "quantitative");
            xAttributes1.put("axis", xAxisAttributes1);
            encoding1.put("x", xAttributes1);
            Map yAttributes1 = new HashMap();
            Map yAxisAttributes1 = new HashMap();
            yAxisAttributes1.put("title", yVariableName);
            yAttributes1.put("field", "y");
            yAttributes1.put("type", "quantitative");
            yAttributes1.put("axis", yAxisAttributes1);
            encoding1.put("y", yAttributes1);
            Map colorAttributes = new HashMap();
            colorAttributes.put("field", "Outliers");
            colorAttributes.put("type", "nominal");
            encoding1.put("color", colorAttributes);
            if (isAggregated) {
                Map sizeAttributes = new HashMap();
                sizeAttributes.put("field", "count");
                sizeAttributes.put("type", "quantitative");
                encoding1.put("size", sizeAttributes);
            }
            layerMap1.put("encoding", encoding1);
            loessRegressionsResult.layer.add(layerMap1);

            Map layerMap2 = new HashMap();
            layerMap2.put("mark", "line");
            Map encoding2 = new HashMap();
            Map xAttributes2 = new HashMap();
            xAttributes2.put("field", "x");
            xAttributes2.put("type", "quantitative");
            encoding2.put("x", xAttributes2);
            Map yAttributes2 = new HashMap();
            yAttributes2.put("field", "z");
            yAttributes2.put("type", "quantitative");
            encoding2.put("y", yAttributes2);
            layerMap2.put("encoding", encoding2);
            loessRegressionsResult.layer.add(layerMap2);
            return loessRegressionsResult;
        }
        return null;
    }

    private void moveWindow(double[] xval, double[] weights, int i, int[] window) {
        int left = window[0];
        int right = window[1];

        int nextRight = nextNonzeroWeight(weights, right);
        if (nextRight < xval.length && xval[nextRight] - xval[i] < xval[i] - xval[left]) {
            int nextLeft = nextNonzeroWeight(weights, window[0]);
            window[0] = nextLeft;
            window[1] = nextRight;
        }
    }

    private int nextNonzeroWeight(double[] weights, int i) {
        int j = i + 1;
        while (j < weights.length && weights[j] == 0) {
            j++;
        }
        return j;
    }

    private double tricube(double x) {
        x = 1.0 - x * x * x;
        return x * x * x;
    }
}