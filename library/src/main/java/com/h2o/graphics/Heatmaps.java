package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.HeatmapsResult;
import com.h2o.util.Correlations;
import com.h2o.util.Statistics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Heatmaps {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String jsonDialect = Parameters.VEGA;
    Boolean isTransposed = false;
    int[] rowPermutationIndices;
    int[] colPermutationIndices ;
    int[] rowIndices;
    int[] colIndices;

    public Heatmaps(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public HeatmapsResult compute(Parameters parameters) {

        nCols = dataSource.getNumCols();
        String[] colNames = dataSource.getColNames();

        /* get parameters */
        boolean isNormalized = false; // normalize (unitize) columns of rectangular data matrix
        boolean isPermuted = true; // permute rows and columns via first row/col eigenvector
        boolean isMissingValueHeatmap = false;
        List<String> selectedVariables = null;
        String type = Parameters.JSON_RECTANGULAR;
        if (parameters != null) {
            if (parameters.digits != null)
                digits = parameters.digits;
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
            if (parameters.matrix_type != null)
                type = parameters.matrix_type;
            if (parameters.normalize == true)
                isNormalized = parameters.normalize;
            if (parameters.permute != null)
                isPermuted = parameters.permute;
            if (parameters.missing != null)
                isMissingValueHeatmap = parameters.missing;
            if (parameters.transpose != null)
                isTransposed = parameters.transpose;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        if (!type.equals(Parameters.JSON_RECTANGULAR) && !type.equals(Parameters.JSON_SYMMETRIC))
            throw new IllegalArgumentException("wrong type of matrix requested");

        if (isMissingValueHeatmap) {
            type = Parameters.JSON_RECTANGULAR;
            isNormalized = false;
        }

        /* We score categorical variables as integers in order to enable permuting rows/cols */
        boolean[] isCategorical = dataSource.isCategorical();
        int nVars = nCols;
        boolean[] isCat = new boolean[nVars];
        colIndices = null;
        if (selectedVariables == null) {
            colIndices = new int[nVars];
            int nc = 0;
            for (int j = 0; j < nCols; j++) {
                if (colNames[j].equals(Globals.COUNT_COLUMN_NAME))
                    continue;
                colIndices[nc] = j;
                isCat[nc] = isCategorical[colIndices[j]];
                nc++;
            }
        } else {
            nVars = selectedVariables.size();
            colIndices = new int[nVars];
            for (int j = 0; j < nVars; j++) {
                String varName = selectedVariables.get(j);
                colIndices[j] = dataSource.getColIndex(varName);
                if (colIndices[j] < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
                isCat[j] = isCategorical[colIndices[j]];
            }
        }
        isCategorical = isCat;

        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null || aggregatedTable.getNumRows() > Globals.AGGREGATED_ROWS || aggregatedTable.getNumCols() > Globals.AGGREGATED_ROWS)
            return null;
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();

        if (nRows > Globals.AGGREGATED_ROWS || nCols > Globals.MAXCOLUMNS)
            isPermuted = false;

        for (int j = 0; j < colIndices.length; j++)
            colIndices[j] = j;

        boolean isAggregated = false;
        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            double count = aggregatedTable.getCount(i);
            if (count > 1)
                isAggregated = true;
            counts[i] = count;
        }

        double[][] data = new double[nRows][nVars];
        for (int i = 0; i < nRows; i++) {
            for (int j = 0; j < nVars; j++) {
                if (isMissingValueHeatmap) {
                    data[i][j] = 0;
                    if (aggregatedTable.isMissing(i, j)) {
                        data[i][j] = 1;
                    }
                } else if (isCategorical[j]) {
                    data[i][j] = aggregatedTable.getCategoryIndex(colIndices[j], aggregatedTable.getStringValue(i, colIndices[j]));
                } else {
                    data[i][j] = aggregatedTable.getDoubleValue(i, colIndices[j]);
                }
            }
        }
        double[][] matrix;
        rowPermutationIndices = new int[nRows];
        colPermutationIndices = new int[nVars];
        rowIndices = new int[nRows];
        for (int i = 0; i < nRows; i++) {
            rowPermutationIndices[i] = i;
            rowIndices[i] = i;
        }
        for (int j = 0; j < nVars; j++)
            colPermutationIndices[j] = j;

        if (type.equals(Parameters.JSON_RECTANGULAR)) {
            matrix = data;
            if (isNormalized)
                Statistics.unitize(matrix);
        } else {
            matrix = Correlations.compute(data, counts, isCategorical, Parameters.JSON_PEARSON);
        }
        if (isPermuted) {
            if (type.equals(Parameters.JSON_RECTANGULAR)) {
                rowPermutationIndices = Statistics.permuteRows(matrix, isCategorical);
                colPermutationIndices = Statistics.permuteCols(matrix, isCategorical);
            } else {
                colPermutationIndices = Statistics.permuteCols(matrix, isCategorical);
                isTransposed = false;
            }
        }

        List<String> rowNames = new ArrayList();
        for (int i = 0; i < nRows; i++)
            rowNames.add(String.valueOf(rowIndices[rowPermutationIndices[i]]));
        List<String> varNames = new ArrayList<>();
        for (int j = 0; j < nVars; j++)
            varNames.add(aggregatedTable.getColNames()[colIndices[colPermutationIndices[j]]]);

        List<Object> heatmapData;
        if (type.equals(Parameters.JSON_RECTANGULAR)) {
            if (jsonDialect.equals(Parameters.VEGA))
                heatmapData = rectangularRows(matrix);
            else
                heatmapData = rectangularColumns(matrix);
        } else {
            heatmapData = symmetric(matrix);
        }

        List<Double> reorderedCounts = new ArrayList<>();
        if (type.equals(Parameters.JSON_RECTANGULAR)) {
            for (int i = 0; i < nRows; i++)
                reorderedCounts.add(counts[rowPermutationIndices[i]]);
        }

        if (jsonDialect.equals(Parameters.VEGA)) {
            HeatmapsResult.Vega heatmapsResult = new HeatmapsResult().new Vega();
            heatmapsResult.schema = Globals.VEGA_LITE_SCHEMA;
            String xField = "y";
            String yField = "x";
            String xAxisLabel = "Column";
            String yAxisLabel = "Row";
            if (isTransposed) {
                xField = "x";
                yField = "y";
                xAxisLabel = "Row";
                yAxisLabel = "Column";
            }
            List<Object> values = new ArrayList();
            for (int i = 0; i < heatmapData.size(); i++) {
                List row = (ArrayList) heatmapData.get(i);
                for (int j = 0; j < row.size(); j++) {
                    Map<String, String> tuple = new HashMap();
                    if (type.equals(Parameters.JSON_RECTANGULAR))
                        tuple.put("x", Integer.toString(rowIndices[rowPermutationIndices[i]]));
                    else
                        tuple.put("x", varNames.get(i));
                    tuple.put("y", varNames.get(j));
                    Object element = row.get(j);
                    if (element == null)
                        tuple.put("z", null);
                    else
                        tuple.put("z", element.toString());
                    values.add(tuple);
                }
            }
            heatmapsResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", xAxisLabel);
            xAttributes.put("field", xField);
            xAttributes.put("type", "ordinal");
            xAttributes.put("axis", xAxisAttributes);
            xAttributes.put("sort", varNames);
            Map yAttributes = new HashMap();
            Map yAxisAttributes = new HashMap();
            yAxisAttributes.put("title", yAxisLabel);
            yAttributes.put("field", yField);
            yAttributes.put("type", "nominal");
            yAttributes.put("axis", yAxisAttributes);
            yAttributes.put("sort", rowNames);
            if (type.equals("symmetric"))
                yAttributes.put("sort", varNames);
            Map colorAttributes = new HashMap();
            colorAttributes.put("aggregate", "mean");
            colorAttributes.put("field", "z");
            colorAttributes.put("type", "quantitative");
            Map legendAttributes = new HashMap();
            legendAttributes.put("title", null);
            colorAttributes.put("legend", legendAttributes);
            heatmapsResult.encoding.put("x", xAttributes);
            heatmapsResult.encoding.put("y", yAttributes);
            heatmapsResult.encoding.put("color", colorAttributes);

            heatmapsResult.data = new HashMap();
            heatmapsResult.data.put("values", values);
            heatmapsResult.mark = "rect";
            return heatmapsResult;
        }
        return null;
    }

    private List<Object> rectangularColumns(double[][] data) {
        List<Object> matrix = new ArrayList<>();
        for (int j = 0; j < data[0].length; j++) {
            List<Object> column = new ArrayList<>();
            for (int i = 0; i < data.length; i++) {
                Double d = data[rowIndices[rowPermutationIndices[i]]][colIndices[colPermutationIndices[j]]];
                d = Formatter.roundDouble(d, digits);
                column.add(d);
            }
            matrix.add(column);
        }
        return matrix;
    }

    private List<Object> rectangularRows(double[][] data) {
        List<Object> matrix = new ArrayList<>();
        for (int i = 0; i < data.length; i++) {
            List<Object> row = new ArrayList<>();
            for (int j = 0; j < data[0].length; j++) {
                Double d = data[rowIndices[rowPermutationIndices[i]]][colIndices[colPermutationIndices[j]]];
                d = Formatter.roundDouble(d, digits);
                row.add(d);
            }
            matrix.add(row);
        }
        return matrix;
    }

    private List<Object> symmetric(double[][] data) {
        List<Object> matrix = new ArrayList<Object>();
        for (int i = 0; i < data.length; i++) {
            List<Object> row = new ArrayList<>();
            for (int j = 0; j < data.length; j++) {
                Double d = data[colIndices[colPermutationIndices[i]]][colIndices[colPermutationIndices[j]]];
                if (d != null)
                    d = Formatter.roundDouble(d, digits);
                row.add(d);
            }
            matrix.add(row);
        }
        return matrix;
    }
}
