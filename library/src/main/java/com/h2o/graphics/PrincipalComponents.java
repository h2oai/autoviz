package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.PrincipalComponentsResult;
import com.h2o.util.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PrincipalComponents {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int nRows, nCols;
    int digits = Globals.DIGITS;
    double[][] eigenvectors;
    double[] eigenvalues;
    boolean cluster;
    String jsonDialect = Parameters.VEGA;

    public PrincipalComponents(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public PrincipalComponentsResult compute(Parameters parameters) {
        int nComponents = 2;
        String[] colNames = dataSource.getColNames();

        /* get parameters */
        List<String> selectedVariables = null;
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.number_of_components > 0)
                nComponents = parameters.number_of_components;
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
            if (parameters.cluster != null)
                cluster = parameters.cluster;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        /* We eliminate categorical variables */
        nCols = dataSource.getNumCols();
        boolean[] isCategorical = dataSource.isCategorical();
        List<Integer> colList = new ArrayList<Integer>();
        if (selectedVariables == null) {
            for (int j = 0; j < nCols; j++) {
                if (!isCategorical[j])
                    colList.add(j);
            }
        } else {
            for (int j = 0; j < selectedVariables.size(); j++) {
                String varName = selectedVariables.get(j);
                int index = dataSource.getColIndex(varName);
                if (index < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
                if (isCategorical[index])
                    throw new IllegalArgumentException("cannot use categorical variable in principal components");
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
        nCols = aggregatedTable.getNumCols();
        for (int j = 0; j < colIndices.length; j++)
            colIndices[j] = j;

        boolean isAggregated = aggregatedTable.isAggregated();
        nComponents = Math.min(nVars, nComponents);
        double[][] data = new double[nRows][nVars];
        for (int i = 0; i < nRows; i++) {
            for (int j = 0; j < nVars; j++) {
                data[i][j] = aggregatedTable.getDoubleValue(i, colList.get(j));
            }
        }
        double[] counts = aggregatedTable.getCounts();
        computeEigenDecomposition(data, counts, nComponents);
        if (Globals.isMissing(eigenvalues[0]) || eigenvalues[0] <= 0)
            return null;

        double[][] loadings = computeLoadings(nComponents);
        double[][] scores = computeScores(data, counts, loadings, nComponents);

        List<String> varNames = new ArrayList<String>();
        for (int j = 0; j < nVars; j++) {
            varNames.add(colNames[colList.get(j)]);
        }

        int[] clusterIDs = null;
        if (cluster) {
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
            PrincipalComponentsResult.Vega principalComponentsResult = new PrincipalComponentsResult().new Vega();
            if (nComponents != 2)
                return principalComponentsResult;
            principalComponentsResult.schema = Globals.VEGA_LITE_SCHEMA;
            List<Map<String, Object>> points = new ArrayList();
            double[] dataLimits = new double[2];
            dataLimits[0] = Double.POSITIVE_INFINITY;
            dataLimits[1] = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < nRows; i++) {
                Map<String, Object> point = new HashMap();
                point.put("x", Formatter.roundDouble(scores[0][i], digits));
                point.put("y", Formatter.roundDouble(scores[1][i], digits));
                point.put("count", Math.round(counts[i]));
                if (cluster)
                    point.put("cluster", Integer.valueOf(clusterIDs[i]).toString());
                points.add(point);
                dataLimits[0] = Math.min(dataLimits[0], scores[0][i]);
                dataLimits[0] = Math.min(dataLimits[0], scores[1][i]);
                dataLimits[1] = Math.max(dataLimits[1], scores[0][i]);
                dataLimits[1] = Math.max(dataLimits[1], scores[1][i]);
            }
            Map<String, Double> bestScale = LinearScale.compute(dataLimits, 3, .8);
            Double[] domain = new Double[]{bestScale.get("scaleMin"), bestScale.get("scaleMax")};

            principalComponentsResult.data = new HashMap();
            principalComponentsResult.data.put("values", points);
            principalComponentsResult.mark = "point";
            principalComponentsResult.encoding = new HashMap();
            principalComponentsResult.variable_names = varNames;
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            Map xScaleAttributes = new HashMap();
            xAxisAttributes.put("title", "First Component");
            xScaleAttributes.put("domain", domain);
            xAttributes.put("field", "x");
            xAttributes.put("type", "quantitative");
            xAttributes.put("axis", xAxisAttributes);
            xAttributes.put("scale", xScaleAttributes);
            principalComponentsResult.encoding.put("x", xAttributes);
            Map yAttributes = new HashMap();
            Map yAxisAttributes = new HashMap();
            Map yScaleAttributes = new HashMap();
            yAxisAttributes.put("title", "Second Component");
            yScaleAttributes.put("domain", domain);
            yAttributes.put("field", "y");
            yAttributes.put("type", "quantitative");
            yAttributes.put("axis", yAxisAttributes);
            yAttributes.put("scale", yScaleAttributes);
            principalComponentsResult.encoding.put("y", yAttributes);
            if (cluster) {
                Map colorAttributes = new HashMap();
                colorAttributes.put("field", "cluster");
                colorAttributes.put("type", "nominal");
                principalComponentsResult.encoding.put("color", colorAttributes);
            }
            if (isAggregated) {
                Map sizeAttributes = new HashMap();
                sizeAttributes.put("field", "count");
                sizeAttributes.put("type", "quantitative");
                principalComponentsResult.encoding.put("size", sizeAttributes);
            }
            return principalComponentsResult;
        }
        return null;
    }

    private void computeEigenDecomposition(double[][] data, double[] counts, int nComponents) {
        int p = data[0].length;
        double[][] correlations = Correlations.compute(data, counts, null, Parameters.JSON_PEARSON);
        Statistics.imputeMissingElementsInSymmetricMatrix(correlations);
        eigenvectors = new double[p][p];
        eigenvalues = new double[p];
        EigenSystems.symmetric(correlations, eigenvectors, eigenvalues);
    }

    private double[][] computeLoadings(int nComponents) {
        int nVars = eigenvectors.length;
        double[][] loadings = new double[nComponents][nVars];
        for (int j = 0; j < nComponents; j++) {
            for (int k = 0; k < nVars; k++) {
                loadings[j][k] = eigenvectors[k][j] * Math.sqrt(eigenvalues[j]);
            }
        }
        return loadings;
    }

    private double[][] computeScores(double[][] data, double[] counts, double[][] loadings, int nComponents) {
        int nRows = data.length;
        int nVars = data[0].length;
        Statistics.standardize(data, counts);
        double[][] temp = new double[nRows][nComponents];
        for (int i = 0; i < nRows; i++) {
            for (int j = 0; j < nComponents; j++) {
                for (int k = 0; k < nVars; k++) {
                    temp[i][j] += data[i][k] * loadings[j][k];
                }
            }
        }
        Statistics.standardize(temp, counts);
        /* format scores */
        double[][] scores = new double[nComponents][nRows];
        for (int i = 0; i < nRows; i++) {
            for (int j = 0; j < nComponents; j++) {
                Double x = temp[i][j];
                if (Globals.isMissing(x)) {
                    x = null;
                } else {
                    x = Formatter.roundDouble(x, digits);
                    scores[j][i] = x;
                }
            }
        }
        /* format loadings (we don't need high accuracy on loadings after computing scores) */
        for (int j = 0; j < nComponents; j++) {
            for (int k = 0; k < nVars; k++) {
                if (!Globals.isMissing(loadings[j][k])) {
                    String s = Formatter.formatDoubleToString(((Double) loadings[j][k]).doubleValue(), digits);
                    loadings[j][k] = Double.parseDouble(s);
                }
            }
        }
        return scores;
    }
}