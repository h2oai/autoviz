package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.ParallelCoordinatesResult;
import com.h2o.util.Cluster;
import com.h2o.util.Statistics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ParallelCoordinates {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String jsonDialect = Parameters.VEGA;
    boolean cluster = true;
    Boolean isTransposed = false;

    public ParallelCoordinates(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public ParallelCoordinatesResult compute(Parameters parameters) {

        /* get parameters */
        boolean isPermuted = true;
        List<String> selectedVariables = null;
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
            if (parameters.permute != null)
                isPermuted = parameters.permute;
            if (parameters.transpose != null)
                isTransposed = parameters.transpose;
            if (parameters.cluster != null)
                cluster = parameters.cluster;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        nCols = dataSource.getNumCols();
        boolean[] isCategorical = dataSource.isCategorical();
        List<Integer> colList = new ArrayList<Integer>();
        if (selectedVariables == null) {
            for (int j = 0; j < nCols; j++) {
                colList.add(j);
            }
        } else {
            for (int j = 0; j < selectedVariables.size(); j++) {
                String varName = selectedVariables.get(j);
                if (varName.equals(Globals.COUNT_COLUMN_NAME))
                    continue;
                int index = dataSource.getColIndex(varName);
                if (index < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
                colList.add(index);
            }
        }

        int nVars = colList.size();
        if (nVars < 1)
            return null;

        int[] colIndices = new int[nVars];
        for (int i = 0; i < nVars; i++)
            colIndices[i] = colList.get(i);

        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null || aggregatedTable.getNumRows() > Globals.AGGREGATED_ROWS || aggregatedTable.getNumCols() > Globals.AGGREGATED_ROWS)
            return null;
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols() - 1; // exclude members_counts
        colIndices = new int[nCols];
        for (int j = 0; j < nCols; j++)
            colIndices[j] = j;
        nVars = nCols;

        double[][] data = new double[nRows][nVars];
        boolean isAllCategorical = true;
        for (int i = 0; i < nRows; i++) {
            for (int jv = 0; jv < nVars; jv++) {
                int j = colIndices[jv];
                if (aggregatedTable.isCategorical[j]) {
                    data[i][jv] = aggregatedTable.getCategoryIndex(j, aggregatedTable.getStringValue(i, j));
                } else {
                    isAllCategorical = false;
                    data[i][jv] = aggregatedTable.getDoubleValue(i, j);
                }
            }
        }

        int[] colPermutationIndices = new int[nVars];
        for (int j = 0; j < nVars; j++)
            colPermutationIndices[j] = j;
        if (isPermuted)
            colPermutationIndices = Statistics.permuteCols(data, isCategorical);

        if (jsonDialect.equals(Parameters.VEGA))
            Statistics.standardize(data, null);

        boolean[] isCategoricalVariable = new boolean[nVars];
        List<String> varNames = new ArrayList<String>();
        List<Object> minmax = new ArrayList<Object>();
        for (int index = 0; index < nVars; index++) {
            int permutedIndex = colIndices[colPermutationIndices[index]];
            isCategoricalVariable[index] = aggregatedTable.isCategorical[permutedIndex];
            varNames.add(aggregatedTable.getColNames()[permutedIndex]);
            minmax.add(aggregatedTable.getDataLimits(permutedIndex));
        }

        List<List<Object>> pcPlot = new ArrayList<List<Object>>();
        List<Long> integerCounts = new ArrayList<Long>();
        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            counts[i] = aggregatedTable.getCount(i);
            integerCounts.add(Math.round(counts[i]));
            List<Object> profile = new ArrayList<Object>();
            for (int index = 0; index < nVars; index++) {
                int permutedIndex = colIndices[colPermutationIndices[index]];
                Double x = data[i][permutedIndex];
                profile.add(Formatter.roundDouble(x, digits));
            }
            pcPlot.add(profile);
        }

        int[] clusterIDs = null;
        if (cluster && !isAllCategorical) {
            /* cluster data (excluding categorical variables and the count variable */
            isCategorical = aggregatedTable.isCategorical;
            int countVariableIndex = aggregatedTable.getCountVariableIndex();
            nVars = 0;
            for (int j = 0; j < colIndices.length; j++) {
                if (j == countVariableIndex || isCategorical[j])
                    continue;
                colIndices[nVars] = j;
                nVars++;
            }
            if (nVars > Globals.MAXCOLUMNS) {
                /* use random projections */
                int nProj = Globals.MAXCOLUMNS;
                data = new double[nRows][nProj];
                double[][] t = aggregatedTable.randomGaussianProjectionMatrix(nVars, nProj);
                for (int i = 0; i < nRows; i++) {
                    for (int j = 0; j < nProj; j++) {
                        for (int k = 0; k < nVars; k++)
                            data[i][j] += aggregatedTable.getDoubleValue(i, colIndices[j]) * t[k][j];
                    }
                }
            } else {
                data = new double[nRows][nVars];
                for (int i = 0; i < nRows; i++) {
                    for (int j = 0; j < nVars; j++) {
                        data[i][j] = aggregatedTable.getDoubleValue(i, colIndices[j]);
                    }
                }
            }

            clusterIDs = Cluster.compute(data, counts);
        }

        if (jsonDialect.equals(Parameters.VEGA)) {
            ParallelCoordinatesResult.Vega parallelCoordinatesResult = new ParallelCoordinatesResult().new Vega();
            parallelCoordinatesResult.schema = Globals.VEGA_LITE_SCHEMA;
            String xField = "x";
            String yField = "y";
            String xType = "nominal";
            String yType = "quantitative";
            String xAxisLabel = "Variable";
            String yAxisLabel = "Standard (z) Score";
            Integer width = 600;
            Integer height = 300;
            Map<String, String> lineType = new HashMap();
            lineType.put("type", "line");
            lineType.put("order", null);
            if (isTransposed) {
                xField = "y";
                yField = "x";
                xType = "quantitative";
                yType = "nominal";
                yAxisLabel = "Variable";
                xAxisLabel = "Standard (z) Score";
                width = 300;
                height = 600;
            }
            List<Object> values = new ArrayList();
            for (int i = 0; i < nRows; i++) {
                List profile = pcPlot.get(i);
                for (int j = 0; j < profile.size(); j++) {
                    Map<String, String> tuple = new HashMap();
                    tuple.put("x", varNames.get(j));
                    Double yValue = (Double) profile.get(j);
                    if (yValue == null)
                        tuple.put("y", null);
                    else
                        tuple.put("y", yValue.toString());
                    tuple.put("index", Integer.valueOf(i).toString());
                    if (cluster && clusterIDs != null && clusterIDs.length > 0)
                        tuple.put("cluster", Integer.valueOf(clusterIDs[i]).toString());
                    tuple.put("count", aggregatedTable.getStringValue(i, aggregatedTable.getCountVariableIndex()));
                    values.add(tuple);
                }
            }
            parallelCoordinatesResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", xAxisLabel);
            xAttributes.put("field", xField);
            xAttributes.put("type", xType);
            xAttributes.put("axis", xAxisAttributes);
            xAttributes.put("sort", varNames);
            Map yAttributes = new HashMap();
            Map yAxisAttributes = new HashMap();
            yAxisAttributes.put("title", yAxisLabel);
            yAttributes.put("field", yField);
            yAttributes.put("type", yType);
            yAttributes.put("axis", yAxisAttributes);
            yAttributes.put("sort", varNames);
            Map detailAttributes = new HashMap();
            detailAttributes.put("field", "index");
            detailAttributes.put("type", "nominal");
            if (cluster) {
                Map colorAttributes = new HashMap();
                colorAttributes.put("field", "cluster");
                colorAttributes.put("type", "nominal");
                parallelCoordinatesResult.encoding.put("color", colorAttributes);
            }
            Map opacityAttributes = new HashMap();
            opacityAttributes.put("value", 0.3);
            parallelCoordinatesResult.encoding.put("x", xAttributes);
            parallelCoordinatesResult.encoding.put("y", yAttributes);
            parallelCoordinatesResult.encoding.put("detail", detailAttributes);
            parallelCoordinatesResult.encoding.put("opacity", opacityAttributes);

            Map lineWidthAttributes = new HashMap();
            lineWidthAttributes.put("field", "count");
            lineWidthAttributes.put("type", "quantitative");
            parallelCoordinatesResult.encoding.put("strokeWidth", lineWidthAttributes);

            parallelCoordinatesResult.data = new HashMap();
            parallelCoordinatesResult.data.put("values", values);
            parallelCoordinatesResult.mark = lineType;

            parallelCoordinatesResult.width = width;
            parallelCoordinatesResult.height = height;
            return parallelCoordinatesResult;
        }
        return null;
    }
}
