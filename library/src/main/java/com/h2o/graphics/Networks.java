package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.NetworksResult;
import com.h2o.util.Correlations;

import java.util.ArrayList;
import java.util.List;

public class Networks {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    boolean isAggregated;

    public Networks(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public NetworksResult compute(Parameters parameters) {
        NetworksResult network = new NetworksResult();
        nCols = dataSource.getNumCols();
        if (nCols > Globals.MAXCOLUMNS)
            return network;
        String[] colNames = dataSource.getColNames();

        /* get parameters */
        List<String> selectedVariables = null;
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        boolean[] isCategorical = dataSource.isCategorical();
        int nVars = nCols;
        int[] colIndices = new int[nVars];
        if (selectedVariables == null) {
            selectedVariables = new ArrayList();
            int nc = 0;
            for (int j = 0; j < nCols; j++) {
                if (colNames[j].equals(Globals.COUNT_COLUMN_NAME))
                    continue;
                colIndices[nc] = j;
                selectedVariables.add(colNames[j]);
                nc++;
            }
        } else {
            nVars = selectedVariables.size();
            for (int j = 0; j < nVars; j++) {
                String varName = selectedVariables.get(j);
                colIndices[j] = dataSource.getColIndex(varName);
                if (colIndices[j] < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
            }
        }

        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null)
            return null;
        /* aggregated categorical variables can't be used in networks) */
        if (aggregatedTable.isAggregated()) {
            List varIndices = new ArrayList<Integer>();
            for (int j = 0; j < nVars; j++) {
                if (isCategorical[j] || aggregatedTable.isIndexVariable(j))
                    continue;
                String varName = selectedVariables.get(j);
                varIndices.add(dataSource.getColIndex(varName));
            }
            nVars = varIndices.size();
            colIndices = new int[varIndices.size()];
            for (int j = 0; j < varIndices.size(); j++) {
                colIndices[j] = (int) varIndices.get(j);
            }
        }

        double[][] matrix = new double[nVars][nVars];
        for (int j = 1; j < nVars; j++) {
            for (int k = 0; k < j; k++) {
                aggregatedTable = dataSource.getAggregatedTable(new int[]{colIndices[j], colIndices[k]});
                isCategorical = aggregatedTable.isCategorical;
                nRows = aggregatedTable.getNumRows();
                nCols = aggregatedTable.getNumCols();
                double[][] xy = new double[nRows][2];
                double[] counts = new double[nRows];
                for (int i = 0; i < nRows; i++) {
                    counts[i] = aggregatedTable.getCount(i);
                    if (isCategorical[1])
                        xy[i][1] = aggregatedTable.getCategoryIndex(0, aggregatedTable.getStringValue(i, 1));
                    else
                        xy[i][1] = aggregatedTable.getDoubleValue(i, 1);
                    if (isCategorical[0])
                        xy[i][0] = aggregatedTable.getCategoryIndex(0, aggregatedTable.getStringValue(i, 0));
                    else
                        xy[i][0] = aggregatedTable.getDoubleValue(i, 0);
                }
                double[][] pre = Correlations.compute(xy, counts, isCategorical, Parameters.JSON_PRE);
                matrix[j][k] = pre[0][1];
                matrix[k][j] = matrix[j][k];
            }
        }

        List<Object> nodes = new ArrayList<Object>();
        for (int j = 0; j < nVars; j++)
            nodes.add(colNames[colIndices[j]]);

        List<Object> edges = new ArrayList<Object>();
        List<Double> edgeWeights = new ArrayList<Double>();
        for (int j = 1; j < nVars; j++) {
            for (int k = 0; k < j; k++) {
                Double wt = matrix[j][k];
                wt = Formatter.roundDouble(wt, digits);
                List<Object> edge = new ArrayList<Object>();
                edge.add(j);
                edge.add(k);
                edges.add(edge);
                edgeWeights.add(wt);
            }
        }
        network.nodes = nodes;
        network.edges = edges;
        network.edge_weights = edgeWeights;
        return network;
    }
}