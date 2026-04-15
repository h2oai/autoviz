package com.h2o.data;

import com.h2o.Globals;

import java.io.File;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

public class DatatableDataSource extends CSVDataSource {
    private String rootDirPath;

    public DatatableDataSource(String uri) {
        super(uri);
        this.rootDirPath = Paths.get(uri).getParent().toString();
        nCols = getNumCols();
        nRows = getNumRows();
    }

    public void initialize() {
    }

    public int getNumRows() {
        return table.getNumRows();
    }

    public String[] getFileHeader() {
        return table.getColNames();
    }

    public int getNumCols() {
        List<String> _colNames = new LinkedList<>(Arrays.asList(table.getColNames()));
        _colNames.remove(Globals.COUNT_COLUMN_NAME);
        return _colNames.size();
    }

    public boolean[] isCategorical() {
        return table.isCategorical;
    }

    public List getNextRow() {
        Object[] row = table.getRow(rowIndex);
        List<String> result = new ArrayList();
        for (int j = 0; j < colIndices.length; j++) {
            result.add(row[colIndices[j]].toString());
        }
        rowIndex++;
        return result;
    }

    public String[] getColNames() {
        return colNames;
    }

    public String[] getRowNames() {
        return this.getRowNames();
    }

    public int getNumValues(int col) {
        return table.getNumValues(col);
    }

    public double[] getDataLimits(int col) {
        return table.getDataLimits(col);
    }

    public int getColIndex(String colName) {
        if (colName == null || colName.isEmpty())
            return -1;
        for (int j = 0; j < nCols; j++) {
            if (colName.equals(colNames[j])) {
                return j;
            }
        }
        return -1;
    }

    public void close() {
        this.rowIndex = 0;
    }

    public String getUri() {
        return uri;
    }

    public Table getAggregatedTable(int[] variableIndices) {
        // This particular DataSource type counts with the fact that the files were preaggregated.
        // Namely this means, provided uri should point to folder containing .agg files containing:
        //  1. ND-aggregated file
        //  2. All 1D-aggregated files for all numeric columns
        //  3. All 2D-aggregated files for all combinations of numeric columns
        //
        // When some visualization requests an aggregated transposedTable for just 2 variables, it assumes we need to find
        // corresponding aggregation file and load it
        DataSource dataSource = this;
        int[] _varIndices = variableIndices;
        if (variableIndices.length == 1) {
            // Looking for 1D aggregation in rootDir
            String expectedFilename = String.format("aggregated_C%d.agg", variableIndices[0]);
            File f = new File(Paths.get(this.rootDirPath, expectedFilename).toString());
            if (f.exists()) {
                dataSource = new DatatableDataSource(f.getPath());
                _varIndices = new int[]{0};
            }
        } else if (variableIndices.length == 2) {
            // Looking for 2D aggregation in rootDir, the order of numbers could be arbitrary
            String expectedFilename1 = String.format("aggregated_C%d_C%d.agg", variableIndices[0], variableIndices[1]);
            File f = new File(Paths.get(this.rootDirPath, expectedFilename1).toString());
            if (f.exists()) {
                dataSource = new DatatableDataSource(f.getPath());
                _varIndices = new int[]{0, 1};
            }

            String expectedFilename2 = String.format("aggregated_C%d_C%d.agg", variableIndices[1], variableIndices[0]);
            f = new File(Paths.get(this.rootDirPath, expectedFilename2).toString());
            if (f.exists()) {
                dataSource = new DatatableDataSource(f.getPath());
                _varIndices = new int[]{0, 1};
            }
        }

        Aggregator aggregator = new Aggregator(dataSource);
        Table aggregatedTable = aggregator.compute(_varIndices, true);
        return aggregatedTable;
    }
}