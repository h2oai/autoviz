package com.h2o.data;

import com.h2o.Globals;
import com.h2o.util.Statistics;

import java.util.ArrayList;
import java.util.List;

public abstract class DataSource {
    public String uri;
    public String[] colNames;
    public ArrayList<String> subsetColumns;
    public int[] colIndices;
    public int numRowsRead;

    public abstract void initialize() throws Exception;
    public abstract boolean[] isCategorical();
    public abstract int getNumRows();
    public abstract int getNumCols();
    public abstract String[] getColNames();
    public abstract String[] getRowNames();
    public abstract List<String> getNextRow();
    public abstract double[] getDataLimits(int col);
    public abstract int getNumValues(int col);
    public abstract int getColIndex(String colName);
    public abstract void close();
    public abstract String getUri();
    public abstract String[] getFileHeader();

    public Table getAggregatedTable(int[] variableIndices) {
        Aggregator aggregator = new Aggregator(this);
        Table aggregatedTable = aggregator.compute(variableIndices, false);
        return aggregatedTable;
    }

    public int[] chooseContinuousVariables(List<String> selectedVariables) {
        int nCols = getNumCols();
        int nVars = 0;
        int[] colIndices = null;
        if (selectedVariables == null) {
            nVars = nCols;
            for (int j = 0; j < nCols; j++) {
                String varName = colNames[j];
                if (isCategorical()[j] || varName.equalsIgnoreCase(Globals.COUNT_COLUMN_NAME))
                    nVars--;
            }
            if (nVars <= 0)
                return null;
            colIndices = new int[nVars];
            int nc = 0;
            for (int j = 0; j < nCols; j++) {
                String varName = colNames[j];
                /* exclude categorical variables and count variable */
                if (isCategorical()[j] || varName.equalsIgnoreCase(Globals.COUNT_COLUMN_NAME))
                    continue;
                colIndices[nc] = j;
                nc++;
            }
        } else {
            nVars = selectedVariables.size();
            for (int j = 0; j < selectedVariables.size(); j++) {
                String varName = selectedVariables.get(j);
                int index = getColIndex(varName);
                if (index < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
                /* exclude categorical variables and count variable */
                if (isCategorical()[index] || varName.equalsIgnoreCase(Globals.COUNT_COLUMN_NAME))
                    nVars--;
            }
            colIndices = new int[nVars];
            int nc = 0;
            for (int j = 0; j < selectedVariables.size(); j++) {
                String varName = selectedVariables.get(j);
                int index = getColIndex(varName);
                /* exclude categorical variables and count variable */
                if (isCategorical()[index] || varName.equalsIgnoreCase(Globals.COUNT_COLUMN_NAME))
                    continue;
                colIndices[nc] = index;
                nc++;
            }
        }
        colIndices = Statistics.sampleElementsWithoutReplacement(colIndices, Globals.MAXCOLUMNS);
        if (colIndices.length < 1)
            colIndices = null;
        return colIndices;
    }

    public int[] chooseCategoricalVariables(List<String> selectedVariables) {
        int nCols = getNumCols();
        int nVars = nCols;
        int[] colIndices = null;
        if (selectedVariables == null) {
            for (int j = 0; j < nCols; j++) {
                if (!isCategorical()[j])
                    nVars--;
            }
            if (nVars <= 0)
                return null;
            colIndices = new int[nVars];
            int nc = 0;
            for (int j = 0; j < nCols; j++) {
                /* exclude continuous variables and count variable */
                if (!isCategorical()[j])
                    continue;
                colIndices[nc] = j;
                nc++;
            }
        } else {
            nVars = selectedVariables.size();
            for (int j = 0; j < nVars; j++) {
                String varName = (String) selectedVariables.get(j);
                int index = getColIndex(varName);
                if (index < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
                /* exclude continuous variables */
                if (!isCategorical()[index])
                    nVars--;
            }
            colIndices = new int[nVars];
            int nc = 0;
            for (int j = 0; j < nVars; j++) {
                if (isCategorical()[j])
                    continue;
                String varName = selectedVariables.get(j);
                colIndices[nc] = getColIndex(varName);
                nc++;
            }
        }
        colIndices = Statistics.sampleElementsWithoutReplacement(colIndices, Globals.MAXCOLUMNS);
        if (colIndices.length < 1)
            colIndices = null;
        return colIndices;
    }
}
