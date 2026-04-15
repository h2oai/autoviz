package com.h2o.data;

import com.h2o.Globals;
import com.h2o.util.Statistics;

import java.io.*;
import java.util.*;

public class CSVDataSource extends DataSource {
    Table table;
    int rowIndex = 0;

    public CSVDataSource(String uri) {
        this.uri = uri;
        this.table = getDataTable();
    }

    protected int nRows, nCols;
    protected int nFileCols, nTableCols;
    protected boolean isUnformatted;
    protected boolean hasHeader;
    protected boolean[] isCategorical;
    protected String separator;
    protected String[] separators = new String[]{"\t", ",", ";", ":", "|", " "};

    public void initialize() {
    }

    public int getNumRows() {
        rowIndex = 0;
        if (table == null)
            return 0;
        else
        return table.getNumRows();
    }

    public String[] getFileHeader() {
        return new String[0]; // dummy initialization
    }

    public int getNumCols() {
        if (table == null)
            return 0;
        else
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
        return table.getRowNames();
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

    public void close() {
    }

    public String getUri() {
        return uri;
    }

    protected Table getDataTable() {
        rowIndex = 0;
        nFileCols = findSeparator(uri);
        nTableCols = nFileCols;
        if (nTableCols < 1) {
            System.err.println("no columns passed to parseCsv()");
            return null;
        }

        if (isUnformatted)
            return null;
        processColumnNames(uri);
        if (isCategorical == null)
            return null;

        BufferedReader fileReader;
        String record;
        try {
            fileReader = new BufferedReader(new FileReader(uri));
            if (hasHeader)
                getHeader(fileReader);
            Table table = new Table(null, colNames, isCategorical, -1);
            int row = 0;
            while ((record = getRecord(fileReader)) != null) {
                String[] dataRow = Formatter.splitRecord(record, true, separator, nTableCols);
                if (dataRow.length < 1)
                    break;
                String[] tableRow = processRecord(dataRow);
                if (tableRow != null && tableRow.length > 0) {
                    table.addRow(tableRow);
                }
                row++;
            }
            fileReader.close();
            return table;

        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }

    }

    public Table getAggregatedTable(int[] variableIndices) {
        Aggregator aggregator = new Aggregator(this);
        Table aggregatedTable = aggregator.compute(variableIndices, false);
        return aggregatedTable;
    }

    private int findSeparator(String fileName) {
        separator = ",";
        String record;
        int nSeparators = separators.length;
        int nrows = Math.min(100, (int) countRecords(fileName));
        int ncols = 0;
        double[][] sepCounts = new double[nSeparators][nrows];
        BufferedReader fin;
        try {
            fin = new BufferedReader(new FileReader(fileName));
            String header = getHeader(fin);
            int nRows = 0;
            Set<Integer> numBlanks = new HashSet<Integer>(); // to identify blank-separated word (text) fields
            while ((record = getRecord(fin)) != null) {
                record = Formatter.compressSpaces(record);
                record = record.replaceAll("\".*?\"", "~"); // separate quoted strings
                if (record.length() == 0) {
                    for (int j = 0; j < nSeparators; j++)
                        sepCounts[j][nRows] = 0;
                    continue;
                }
                String[] blanks = record.split(" ");
                numBlanks.add(blanks.length);
                for (int j = 0; j < blanks.length; j++) {
                    try {
                        Double.parseDouble(blanks[j]);
                    } catch (NumberFormatException e2) {
                    }
                }
                for (int j = 0; j < nSeparators; j++) {
                    String key = separators[j];
                    String token = "[^" + key + "]";
                    sepCounts[j][nRows] = record.replaceAll(token, "").length();
                }
                nRows++;
                if (nRows >= nrows)
                    break;
            }
            double[] x = new double[nRows];
            separator = "";
            double minRange = Double.POSITIVE_INFINITY;
            int bestSeparator = -1;
            for (int j = 0; j < nSeparators; j++) {
                System.arraycopy(sepCounts[j], 0, x, 0, nRows);
                double[] stats = Statistics.compute(x, null);
                ncols = 1 + (int) stats[Statistics.MEAN];
                double range = stats[Statistics.RANGE];
                if (ncols > 1 && range < minRange) {
                    bestSeparator = j;
                    minRange = range;
                }
            }
            if (bestSeparator >= 0 && minRange < 3)
                separator = separators[bestSeparator];

            if (!header.contains(separator))
                isUnformatted = true;
            else if (separator.equals("")) { // text file has blanks separating words
                if (numBlanks.size() == 0 || numBlanks.size() > 1) {
                    isUnformatted = true;
                } else {
                    isUnformatted = false;
                    ncols = 1;
                }
            } else {
                isUnformatted = false;
            }
            fin.close();
            /* check if there are more variable names than fields */
            fin = new BufferedReader(new FileReader(fileName));
            record = getHeader(fin);
            record = Formatter.compressSpaces(record);
            record = record.replaceAll("\".*?\"", "~"); // separate quoted strings
            String token = "[^" + separator + "]";
            int nFields = 1;
            if (!separator.equals(""))
                nFields = 1 + record.replaceAll(token, "").length();
            if (nFields > ncols)
                ncols = nFields;
            fin.close();
        } catch (IOException ie) {
            System.err.println("I/O exception in identifySeparator");
        }
        return ncols;
    }

    private String getHeader(BufferedReader reader) {
        return getRecord(reader);
    }

    private void processColumnNames(String fileName) {
        long nRecords = countRecords(fileName);
        int mRows = (int) Math.min(100L, nRecords);
        isCategorical = new boolean[nTableCols];
        int[] categorical = new int[nTableCols];
        int[] numerical = new int[nTableCols];
        boolean[] isZip = new boolean[nTableCols];
        Arrays.fill(isZip, true);
        hasHeader = true;

        BufferedReader fin;
        try {
            fin = new BufferedReader(new FileReader(fileName));
            String record = getHeader(fin);
            colNames = Formatter.splitRecord(record, true, separator, nTableCols);
            int nrows = 0;
            while ((record = getRecord(fin)) != null) {
                String[] row = Formatter.splitRecord(record, false, separator, nTableCols);
                for (int j = 0; j < row.length; j++) {
                    if (Formatter.parseNumber(row[j]).equals("categorical"))
                        categorical[j]++;
                    else
                        numerical[j]++;
                }
                nrows++;
                if (nrows > mRows)
                    break;
            }
            fin.close();
            int cutoff = nrows / 4;
            if (nrows < 10)
                cutoff = nrows / 2;
            for (int j = 0; j < nTableCols; j++) {
                if (categorical[j] > 0 && numerical[j] < cutoff) {
                    isCategorical[j] = true;
                }
            }
        } catch (IOException ie) {
            System.err.println("I/O exception in computeVariableTypes");
            isCategorical = null;
        }
    }

    private String getRecord(BufferedReader reader) {
        String record = "";
        while (countQuotationMarks(record) % 2 != 0) {
            String rec = "";
            try {
                rec = reader.readLine();
            } catch (IOException e) {
                return null;
            }
            if (rec == null)
                return null;
            record = record + " " + rec;
        }
        if (record.length() > 0)
            return record;
        else
            return null;
    }

    private int countQuotationMarks(String record) {
        if (record == "")
            return -1;
        char[] r = record.toCharArray();
        int count = 0;
        for (int i = 0; i < r.length; i++) {
            if (r[i] == '"')
                count++;
        }
        return count;
    }

    private String[] processRecord(String[] s) {
        String[] result = new String[nTableCols];
        Arrays.fill(result, " ");
        for (int j = 0; j < nTableCols; j++) {
            if (isCategorical[j]) {
                result[j] = s[j];
                result[j] = result[j].replaceAll("\"\"", "\"");
                if (Formatter.isMissingValueSymbol(result[j]))
                    result[j] = Globals.MISSING_STRING_VALUE;
            } else {
                result[j] = Formatter.parseNumber(s[j]);
            }
        }
        return result;
    }

    private static long countRecords(String fileName) {
        FileReader fr = null;
        try {
            fr = new FileReader(fileName);
        } catch (FileNotFoundException e) {
            System.err.println("File " + fileName + " not found.");
        }
        LineNumberReader lnr = new LineNumberReader(fr);
        try {
            lnr.skip(Long.MAX_VALUE);
        } catch (IOException e) {
            e.printStackTrace();
        }
        return 1 + lnr.getLineNumber();
    }
}
