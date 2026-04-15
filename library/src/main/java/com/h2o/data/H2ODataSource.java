package com.h2o.data;

import com.h2o.Processor;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class H2ODataSource extends DataSource {
    Table table;
    int rowIndex = 0;

    public H2ODataSource(String fileName) {
        this.uri = fileName;
        this.table = getDataTable();
    }

    private boolean[] isCategorical;

    public void initialize() {
    }

    public int getNumRows() {
        rowIndex = 0;
        return table.getNumRows();
    }

    public String[] getFileHeader() {
        return new String[0]; // dummy initialization
    }

    public int getNumCols() {
        return table.getNumCols();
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
        return table.getColNames();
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
        return table.getColIndex(colName);
    }

    public void close() {}

    public String getUri(){
        return uri;
    }

    private Table getDataTable() {
        rowIndex = 0;
        BufferedReader h2oJSONText = null;
        try {
            h2oJSONText = new BufferedReader(new FileReader(uri));
        } catch (FileNotFoundException e1) {
            e1.printStackTrace();
        }
        String record = null;
        try {
            record = h2oJSONText.readLine();
        } catch (IOException e) {
            // nothing left to read;
        }
        Map<String, Object> h2oJSONMap = Processor.parseJSON(record);
        List<Map<String, Object>> frames = (List<Map<String, Object>>) h2oJSONMap.get("frames");
        Map<String, Object> frame = (Map<String, Object>) frames.get(0);
        List<Map<String, Object>> columns = (List<Map<String, Object>>) frame.get("columns");
        int nRows = 0;
        int nCols = columns.size();
        List[] data = new ArrayList[nCols];
        isCategorical = new boolean[nCols];
        colNames = new String[nCols];
        for (int j = 0; j < nCols; j++) {
            Map column = (Map) columns.get(j);
            String name = (String) column.get("label");
            String type = (String) column.get("type");
            if (type.equals("string")) {
                data[j] = (ArrayList) column.get("string_data");
            } else {
                data[j] = (ArrayList) column.get("data");
            }
            if (data[j] == null) {
                data[j] = new ArrayList();
                for (int i = 0; i < nRows; i++) {
                    data[j].add(Double.NaN);
                }
            }
            nRows = data[j].size();
            if (type.equals("real") || type.equals("int") || type.equals("time"))
                isCategorical[j] = false;
            else
                isCategorical[j] = true;
            colNames[j] = name;
        }

        Table table = new Table(null, colNames, isCategorical, colNames.length - 1);
        for (int i = 0; i < nRows; i++) {
            String[] row = new String[nCols];
            for (int j = 0; j < nCols; j++)
                row[j] = (String) (data[j].get(i)).toString();
            table.addRow(row);
        }
        return table;
    }
}