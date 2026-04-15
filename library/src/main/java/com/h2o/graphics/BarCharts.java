package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.BarChartsResult;
import com.h2o.util.Sorts;

import java.util.*;

public class BarCharts {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    Boolean isTransposed = false;
    String mark = Parameters.JSON_BAR;
    String jsonDialect = Parameters.VEGA;

    public BarCharts(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public BarChartsResult compute(Parameters parameters) {
        boolean sort = false;
        /* get parameters */
        int xColIndex = -1;
        int yColIndex = -1;
        int groupColIndex = -1;
        String xVariableName = "";
        String yVariableName = "";
        String groupVariableName = "";
        if (parameters != null) {
            sort = parameters.sort;
            if (parameters.x_variable_name != null) {
                xVariableName = parameters.x_variable_name;
                xColIndex = dataSource.getColIndex(parameters.x_variable_name);
            }
            if (parameters.y_variable_name != null) {
                yVariableName = parameters.y_variable_name;
                yColIndex = dataSource.getColIndex(parameters.y_variable_name);
            }
            if (parameters.group_variable_name != null) {
                groupVariableName = parameters.group_variable_name;
                groupColIndex = dataSource.getColIndex(parameters.group_variable_name);
            }
            if (parameters.transpose != null) {
                isTransposed = parameters.transpose;
            }
            if (parameters.mark != null)
                mark = parameters.mark;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (xColIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_VARIABLE_NAME + " not found");

        int[] colIndices = new int[] {xColIndex};
        if (yColIndex >= 0)
            colIndices = new int[] {xColIndex, yColIndex};
        if (groupColIndex >= 0)
            colIndices = new int[] {xColIndex, yColIndex, groupColIndex};

        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null)
            return null;

        int nRows = aggregatedTable.getNumRows();
        int nCols = aggregatedTable.getNumCols();
        for (int j = 0; j < colIndices.length; j++)
            colIndices[j] = j;

        String[] xCategories = aggregatedTable.getCategories(colIndices[0]);
        String[] groupCategories = null;
        if (colIndices.length == 3)
            groupCategories = aggregatedTable.getCategories(colIndices[2]);
        if (xCategories == null)
            throw new IllegalArgumentException("x variable is not categorical");

        /* clusters contains bars for each value of xCol. Simple bar chart clusters have only 1 bar per cluster. */
        Map<String, double[]> clusters = new TreeMap<String, double[]>();
        Map<String, double[]> counts = new TreeMap<String, double[]>();
        List<double[]> yValues = new ArrayList();

        int numBarsInCluster = 1;
        if (groupCategories != null)
                numBarsInCluster = groupCategories.length;
        boolean hasCountBars = (yColIndex  < 0);
        for (int i = 0; i < nRows; i++) {
            String s = aggregatedTable.getStringValue(i, colIndices[0]);
            if (s.length() == 0)
                continue;
            double[] cluster = null;
            double[] count = null;
            if (clusters.containsKey(s)) {
                cluster = clusters.get(s);
                count = counts.get(s);
            } else {
                cluster = new double[numBarsInCluster];
                count = new double[numBarsInCluster];
            }
            for (int j = 0; j < numBarsInCluster; j++) {
                count[j] += aggregatedTable.getCount(i);
                if (!hasCountBars)
                    cluster[j] += aggregatedTable.getDoubleValue(i, colIndices[1]);
            }
            clusters.put(s, cluster);
            counts.put(s, count);
        }

        for (String key : clusters.keySet()) {
            double[] cluster = clusters.get(key);
            double[] count = counts.get(key);
            for (int j = 0; j < cluster.length; j++) {
                if (hasCountBars)
                    cluster[j] = count[j];
                else
                    cluster[j] /= count[j];
                cluster[j] = Formatter.roundDouble(cluster[j], digits);
            }
            yValues.add(cluster);
        }

        List<String> barLabels = new ArrayList<String>();
        for (String key : clusters.keySet())
            barLabels.add(key);
        if (sort) {
            double[] values = new double[xCategories.length];
            int i = 0;
            for (String key : clusters.keySet()) {
                double[] cluster = clusters.get(key);
                double sum = 0.0;
                for (int j = 0; j < cluster.length; j++)
                    sum += cluster[j];
                values[i] = sum;
                i++;
            }
            int[] indices = Sorts.indexedDoubleArraySort(values);
            List<double[]> yv = new ArrayList<double[]>();
            List<String> bl = new ArrayList<String>();
            for (int j = indices.length - 1; j >= 0; j--) {
                yv.add(yValues.get(indices[j]));
                bl.add(barLabels.get(indices[j]));
            }
            yValues = yv;
            barLabels = bl;
        }

        if (jsonDialect.equals(Parameters.VEGA)) {
            BarChartsResult.Vega barChartsResult = new BarChartsResult().new Vega();
            barChartsResult.schema = Globals.VEGA_LITE_SCHEMA;
            List<Map<String, String>> barCluster = new ArrayList();
            for (int k = 0; k < barLabels.size(); k++) {
                Map<String, String> barValues = new HashMap();
                barValues.put("x", barLabels.get(k));
                for (int j = 0; j < numBarsInCluster; j++) {
                    barValues.put("y", yValues.get(k)[j] + "");
                }
                barCluster.add(barValues);
            }
            String xField = "x";
            String yField = "y";
            String xType = "nominal";
            String yType = "quantitative";
            String xAxisLabel = xVariableName;
            String yAxisLabel = "count";
            if (!yVariableName.equals(""))
                yAxisLabel = yVariableName;
            if (isTransposed) {
                xField = "y";
                yField = "x";
                xType = "quantitative";
                yType = "nominal";
                xAxisLabel = "count";
                if (!yVariableName.equals(""))
                    xAxisLabel = yVariableName;
                yAxisLabel = xVariableName;
                if (!xVariableName.equals(""))
                    yAxisLabel = xVariableName;
            }
            barChartsResult.data = new HashMap();
            barChartsResult.data.put("values", barCluster);
            barChartsResult.mark = mark;
            barChartsResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", xAxisLabel);
            xAttributes.put("field", xField);
            xAttributes.put("type", xType);
            xAttributes.put("axis", xAxisAttributes);
            if (sort && !isTransposed)
                xAttributes.put("sort", false);
            barChartsResult.encoding.put("x", xAttributes);
            Map yAttributes = new HashMap();
            Map yAxisAttributes = new HashMap();
            yAxisAttributes.put("title", yAxisLabel);
            yAttributes.put("field", yField);
            yAttributes.put("type", yType);
            yAttributes.put("axis", yAxisAttributes);
            if (sort && isTransposed)
                yAttributes.put("sort", false);
            if (numBarsInCluster == 1) {
                barChartsResult.encoding.put("y", yAttributes);
            } else {
                barChartsResult.encoding.put("y", yAttributes);
            }
            return barChartsResult;
        }

        return null;
    }
}
