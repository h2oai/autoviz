package com.h2o.data;

import com.h2o.Globals;
import com.h2o.util.Correlations;

import java.io.PrintWriter;
import java.util.Set;
import java.util.TreeSet;

public class ColumnReducer {

    private Table workingTable;
    private Table inputTable;
    private boolean[] isCategorical;
    private int nRows, nCols;
    private double[] distancesBetweenRowsOnAllColumns;
    private double[] distancesBetweenRowsOnSelectedColumns;
    private double[] distancesBetweenRowsOnSelectedColumn;
    private int nColumnsToSelect = 7;
    private int nDistances;

    public ColumnReducer(Table inputTable) {
        this.inputTable = inputTable;
        workingTable = inputTable.deepCopy();
        workingTable.unitize();
    }

    public Table compute() {
        nRows = workingTable.getNumRows();
        nCols = workingTable.getNumCols();
        nDistances = nRows * (nRows - 1) / 2;
        isCategorical = workingTable.isCategorical;
        nColumnsToSelect = Math.min(nColumnsToSelect, nCols);

        computeDistancesOnAllColumns();
        Set<Integer> selectedColumns = selectBestColumns();
        computeDistancesOnSelectedColumns(selectedColumns);
        writeDistances();

        return createReducedTable(inputTable, selectedColumns);
    }

    private void computeDistancesOnAllColumns() {
        distancesBetweenRowsOnAllColumns = new double[nDistances];
        for (int k = 0; k < nCols; k++) {
            if (isCategorical[k])
                continue;
            int ij = 0;
            for (int i = 1; i < nRows; i++) {
                double[] ri = new double[]{workingTable.getDoubleValue(i, k)};
                for (int j = 0; j < i; j++) {
                    double[] rj = new double[]{workingTable.getDoubleValue(j, k)};
                    double distance = squaredDistance(ri, rj);
                    if (!Double.isNaN(distance))
                        distancesBetweenRowsOnAllColumns[ij] += distance;
                    ij++;
                }
            }
        }
    }

    private Set<Integer> selectBestColumns() {
        Set<Integer> selectedColumns = new TreeSet();
        int bestColumn = -1;

        distancesBetweenRowsOnSelectedColumn = new double[nDistances];
        distancesBetweenRowsOnSelectedColumns = new double[nDistances];
        double previousBestCorrelation = 0.0;
        for (int j = 0; j < nColumnsToSelect; j++) {
            double bestCorrelation = Double.NEGATIVE_INFINITY;
            for (int k = 0; k < nCols; k++) {
                if (selectedColumns.contains(k) || isCategorical[k])
                    continue;
                computeDistancesOnSelectedColumn(k);
                double r = 0;
                r = Correlations.frobenius(distancesBetweenRowsOnAllColumns, distancesBetweenRowsOnSelectedColumn, null);
                if (r > bestCorrelation) {
                    bestColumn = k;
                    bestCorrelation = r;
                }
            }
            if (bestCorrelation < previousBestCorrelation || bestCorrelation > 1.0)
                break;
            System.out.println("best column " + j + " " + bestColumn + " " + workingTable.getColNames()[bestColumn]+" " +bestCorrelation);
            computeDistancesOnSelectedColumn(bestColumn);
            System.arraycopy(distancesBetweenRowsOnSelectedColumn, 0, distancesBetweenRowsOnSelectedColumns, 0, nDistances);
            selectedColumns.add(bestColumn);
            previousBestCorrelation = bestCorrelation;
        }
        return selectedColumns;
    }

    private void computeDistancesOnSelectedColumn(int column) {
        /* all possible pairs of distinct rows */
        double[] ri = new double[1];
        double[] rj = new double[1];
        int ij = 0;
        for (int i = 1; i < nRows; i++) {
            ri[0] = workingTable.getDoubleValue(i, column);
            for (int j = 0; j < i; j++) {
                rj[0] = workingTable.getDoubleValue(j, column);
                double distance = squaredDistance(ri, rj);
                if (!Double.isNaN(distance))
                    distancesBetweenRowsOnSelectedColumn[ij] = distance + distancesBetweenRowsOnSelectedColumns[ij];
                ij++;
            }
        }
    }

    private void computeDistancesOnSelectedColumns(Set<Integer> selectedColumns) {
        /* all possible pairs of distinct rows */
        distancesBetweenRowsOnSelectedColumns = new double[nDistances];
        int nSelected = selectedColumns.size();
        double[] ri = new double[nSelected];
        double[] rj = new double[nSelected];

        int ij = 0;
        for (int i = 1; i < nRows; i++) {
            int k = 0;
            for (Integer selectedColumn : selectedColumns) {
                ri[k] = workingTable.getDoubleValue(i, selectedColumn);
                k++;
            }
            for (int j = 0; j < i; j++) {
                k = 0;
                for (Integer selectedColumn : selectedColumns) {
                    rj[k] = workingTable.getDoubleValue(j, selectedColumn);
                    k++;
                }
                distancesBetweenRowsOnSelectedColumns[ij] = squaredDistance(ri, rj);
                ij++;
            }
        }
    }

    private Table createReducedTable(Table inputTable, Set<Integer> selectedColumns) {
        int nColumnsSelected = selectedColumns.size();
        boolean[] isCat = new boolean[nColumnsSelected];
        String[] colNames = new String[nColumnsSelected];
        int js = 0;
        for (Integer selectedColumn : selectedColumns) {
            isCat[js] = isCategorical[selectedColumn];
            colNames[js] = inputTable.getColNames()[selectedColumn];
            js++;
        }

        Table outputTable = new Table(inputTable.getRowNames(), colNames, isCat, -1);
        for (int i = 0; i < nRows; i++) {
            String[] row = new String[nColumnsSelected];
            js = 0;
            for (Integer selectedColumn : selectedColumns) {
                row[js] = inputTable.getStringValue(i, selectedColumn);
                js++;
            }
            outputTable.addRow(row);
        }
        return outputTable;
    }

    private void writeDistances() {
        PrintWriter writer = null;
        try {
            writer = new PrintWriter("aggregatedColumns.csv", "UTF-8");
        } catch (Exception e) {
        }

        int ij = 0;
        for (int i = 1; i < nRows; i++) {
            for (int j = 0; j < i; j++) {
                writer.println(i + "," + j + "," + distancesBetweenRowsOnSelectedColumns[ij]);
                ij++;
            }
        }
        writer.close();
    }

    public double squaredDistance(double[] e1, double[] e2) {
        double sum = 0;
        int n = 0;
        for (int j = 0; j < e1.length; j++) {
            double d1 = e1[j];
            double d2 = e2[j];
            if (!Globals.isMissing(d1) && !Globals.isMissing(d2)) {
                sum += (d1 - d2) * (d1 - d2);
                n++;
            }
        }
        sum *= (double) e1.length / n;
        return sum;
    }
}
