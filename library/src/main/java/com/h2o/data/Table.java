package com.h2o.data;

import com.h2o.Globals;
import com.h2o.util.Sorts;
import com.h2o.util.Statistics;

import java.io.PrintWriter;
import java.util.*;

public class Table {
    private String[] rowNames;
    private Map<String, ArrayList<String>> categories;
    private int countVariableIndex = -1;
    private int nCols;
    private List<Object[]> rowList;
    private String[] colNames;
    private boolean isSeries = false;

    public boolean[] isCategorical; // true for string variable columns, false for others

    public List<ArrayList<Integer>> memberIndices; // indices of exemplar members

    public Table(String[] rowNames, String[] colNames, boolean[] isCategorical, int countVariableIndex) {
        this.rowNames = rowNames;
        this.colNames = colNames;
        this.isCategorical = isCategorical;
        this.countVariableIndex = countVariableIndex;
        rowList = new ArrayList<Object[]>();
        nCols = colNames.length;
        categories = new HashMap<String, ArrayList<String>>();
        for (int j = 0; j < nCols; j++) {
            if (isCategorical[j]) {
                ArrayList<String> cats = new ArrayList<String>();
                categories.put(colNames[j], cats);
            }
            if (colNames[j] != null && colNames[j].equals(Globals.COUNT_COLUMN_NAME))
                this.countVariableIndex = j;
        }
    }

    public void addRow(String[] string) {
        Object[] row = new Object[string.length];
        for (int j = 0; j < string.length; j++) {
            if (isCategorical[j]) {
                if (string[j] == null)
                    string[j] = Globals.MISSING_STRING_VALUE;
                string[j] = string[j].trim();
                row[j] = string[j];
                if (Globals.isMissing(string[j])) {
                    row[j] = Globals.MISSING_STRING_VALUE;
                } else {
                    ArrayList<String> cats = categories.get(colNames[j]);
                    if (!cats.contains(string[j]))
                        cats.add(string[j]);
                }
            } else {
                try {
                    row[j] = Double.valueOf(string[j]);
                } catch (NumberFormatException e) {
                    row[j] = Double.valueOf(Globals.MISSING_DOUBLE_VALUE);
                }
            }
        }
        rowList.add(row);
    }

    public boolean isSeriesColumn(int colIndex) {
        if (Globals.ignoreSeries)
            return false;
        if (isSeries)
            return true;
        int nRows = getNumRows();
        if (isAggregated())
            return false;

        if (!isCategorical[colIndex] && !isIndexVariable(colIndex)) {
            double[] x = new double[nRows];
            for (int i = 0; i < nRows; i++)
                x[i] = getDoubleValue(i, colIndex);
            double[] bg = Statistics.computeBreuschGodfreyStatistic(x, null);
            if (bg[0] > .9 && bg[1] < .01) {
                isSeries = true;
                return isSeries;
            }
        } else {
            isSeries = false;
        }

        return isSeries;
    }

    public boolean isIndexVariable(int col) {
        if (!isIntegerVariable(col))
            return false;
        double xm1 = getDoubleValue(0, col);
        for (int i = 1; i < getNumRows(); i++) {
            double x = getDoubleValue(i, col);
            if ((x - xm1) != 1.0)
                return false;
            xm1 = x;
        }
        return true;
    }

    public void sort(int col) {
        int n = rowList.size();
        int[] index = new int[n];
        if (isCategorical[col]) {
            return;
        } else {
            double[] data = new double[n];
            for (int i = 0; i < n; i++)
                data[i] = getDoubleValue(i, col);
            index = Sorts.indexedDoubleArraySort(data);

        }
        List sortedRowList = new ArrayList();
        String[] sortedRowNames = null;
        if (rowNames != null)
            sortedRowNames = new String[rowNames.length];
        for (int i = 0; i < n; i++) {
            sortedRowList.add(rowList.get(index[i]));
            if (rowNames != null)
                sortedRowNames[i] = rowNames[index[i]];
        }
        rowList = sortedRowList;
        rowNames = sortedRowNames;
    }

    public void addRow(Object[] data) {
        rowList.add(data);
    }

    public void setCategories(String colName, ArrayList<String> values) {
        this.categories.put(colName, values);
    }

    public String[] getColNames() {
        return colNames;
    }

    public String[] getRowNames() {
        if (rowNames == null) {
            rowNames = new String[getNumRows()];
            for (int i = 0; i < getNumRows(); i++)
                rowNames[i] = Integer.toString(i);

        }
        return rowNames;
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

    public List<ArrayList<Integer>> getMemberIndices() {
        if (memberIndices == null) {
            memberIndices = new ArrayList<>();
            for (int i = 0; i < getNumRows(); i++) {
                ArrayList<Integer> members = new ArrayList<>();
                members.add(i);
                memberIndices.add(members);
            }
        }
        return memberIndices;
    }

    public int getCategoryIndex(int col, String cat) {
        ArrayList<String> cats = categories.get(colNames[col]);
        if (cats == null)
            return 0;
        else
            return cats.indexOf(cat);
    }

    public Map getCategories() {
        return categories;
    }

    public void setCategories(Map categories) {
        this.categories = categories;
    }

    public String[] getCategories(int col) {
        if (col < 0 || col > colNames.length)
            return null;
        ArrayList<String> cats = categories.get(colNames[col]);
        if (cats == null)
            return null;
        String[] catStringArray = cats.toArray(new String[0]);
        return catStringArray;
    }

    public Object[] getRow(int row) {
        Object[] r = rowList.get(row);
        Object[] result = new Object[r.length];
        System.arraycopy(r, 0, result, 0, r.length);
        return result;
    }

    public void setRow(int i, String[] row) {
        rowList.set(i, row);
    }

    public Object[] getColumn(int col) {
        Object[] result = new Object[rowList.size()];
        for (int i = 0; i < rowList.size(); i++)
            result[i] = (rowList.get(i))[col];
        return result;
    }

    public double[] getDoubleColumn(int col) {
        if (col < 0 || (col < nCols && isCategorical[col]))
            return null;
        else {
            double[] column = new double[getNumRows()];
            for (int i = 0; i < getNumRows(); i++) {
                Object[] o = rowList.get(i);
                if (col < 0 || col > o.length - 1)
                    return null;
                try {
                    column[i] = ((Double) o[col]).doubleValue();
                } catch (Exception e) {
                    column[i] = Globals.MISSING_DOUBLE_VALUE;
                }
            }
            return column;
        }
    }

    public String getRawStringValue(int row, int col) {
        Object[] r = (Object[]) rowList.get(row);
        if (r == null || r[col] == null)
            return "";
        else
            return r[col].toString();
    }

    public boolean isIntegerVariable(int col) {
        for (int i = 0; i < getNumRows(); i++) {
            double x = getDoubleValue(i, col);
            if (!Double.isNaN(x)) {
                if (Math.floor(x) != x)
                    return false;
            }
        }
        return true;
    }

    public double getDoubleValue(int row, int col) {
        if (col < 0 || (col < nCols && isCategorical[col]))
            return Globals.MISSING_DOUBLE_VALUE;
        else {
            Object[] o = rowList.get(row);
            if (col < 0 || col > o.length - 1)
                return Globals.MISSING_DOUBLE_VALUE;
            try {
                if (o[col] instanceof String) {
                    String value = (String) o[col];
                    return Double.parseDouble(value);
                } else
                    return ((Double) o[col]).doubleValue();

            } catch (Exception e) {
                return Globals.MISSING_DOUBLE_VALUE;
            }
        }
    }

    public String getStringValue(int row, int col) {
        Object[] r = rowList.get(row);
        if (r == null || col < 0 || col > r.length - 1 || r[col] == null)
            return "";
        else
            return r[col].toString();
    }

    public void setDoubleValue(double value, int row, int col) {
        if (col < 0 || (col < nCols && isCategorical[col]))
            return;
        else {
            Object[] o = rowList.get(row);
            o[col] = Double.valueOf(value);
        }
    }

    public boolean[] isCategorical() {
        return isCategorical;
    }

    public boolean isAggregated() {
        if (countVariableIndex < 0)
            return false;
        for (int i = 0; i < getNumRows(); i++) {
            if (getCount(i) > 1)
                return true;
        }
        return false;
    }

    public boolean isIntegerColumn(int col) {
        if (isCategorical[col])
            return false;
        for (int i = 0; i < getNumRows(); i++) {
            double x = getDoubleValue(i, col);
            if (!Globals.isMissing(x)) {
                if ((x % 1) != 0)
                    return false;
            }
        }
        return true;
    }

    public int getCountVariableIndex() {
        return countVariableIndex;
    }

    public void setCountVariableIndex(int index) {
        countVariableIndex = index;
    }

    public double getCount(int row) {
        if (countVariableIndex < 0)
            return 1;
        else {
            return getDoubleValue(row, countVariableIndex);
        }
    }

    public double[] getCounts() {
        double[] counts = new double[getNumRows()];
        for (int i = 0; i < getNumRows(); i++) {
            counts[i] = getCount(i);
        }
        return counts;
    }

    public int getNumCols() {
        return nCols;
    }

    public int getNumRows() {
        return rowList.size();
    }

    public double getFrequencyWeightedNumMissing(int col) {
        /* total number of missing values in colIndex column */
        double nMissing = 0;
        for (int i = 0; i < getNumRows(); i++) {
            double count = getCount(i);
            double value = getDoubleValue(i, col);
            if (count > 0 && Globals.isMissing(value))
                nMissing += count;
        }
        return nMissing;
    }

    public double getFrequencyWeightedNumZeros(int col) {
        /* total number of zeros in first column */
        double nZeros = 0;
        for (int i = 0; i < getNumRows(); i++) {
            double count = getCount(i);
            double value = getDoubleValue(i, col);
            if (count > 0 && value == 0.0)
                nZeros += count;
        }
        return nZeros;
    }

    public double getFrequencyWeightedNumRows() {
        double numRows = 0;
        for (int i = 0; i < getNumRows(); i++) {
            double count = getCount(i);
            if (count > 0)
                numRows += count;
        }
        return numRows;
    }

    public double[] getDataLimits(int col) {
        double min, max;
        if (isCategorical[col]) {
            min = 0;
            max = 0;
        } else {
            min = Double.POSITIVE_INFINITY;
            max = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < getNumRows(); i++) {
                double count = getCount(i);
                double x = getDoubleValue(i, col);
                if (count > 0 && !Globals.isMissing(x)) {
                    if (x < min)
                        min = x;
                    if (x > max)
                        max = x;
                }
            }
        }
        return new double[]{min, max};
    }

    public static double[] getLimits(double[] x, double[] count) {
        double min, max;
        min = Double.POSITIVE_INFINITY;
        max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < x.length; i++) {
            double c = 1;
            if (count != null)
                c = count[i];
            if (c > 0 && !Globals.isMissing(x[i])) {
                if (x[i] < min)
                    min = x[i];
                if (x[i] > max)
                    max = x[i];
            }
        }
        return new double[]{min, max};
    }

    public void unitize() {
        for (int j = 0; j < getNumCols(); j++) {
            if (isCategorical()[j]) continue;
            double[] limits = getDataLimits(j);
            for (int i = 0; i < getNumRows(); i++) {
                double value = (getDoubleValue(i, j) - limits[0]) / (limits[1] - limits[0]);
                setDoubleValue(value, i, j);
            }
        }
    }

    public void standardize() {
        for (int j = 0; j < getNumCols(); j++) {
            if (isCategorical()[j])
                continue;
            double[] data = getDoubleColumn(j);
            double[] weights = getCounts();
            double[] stats = Statistics.compute(data, weights);
            for (int i = 0; i < data.length; i++) {
                if (weights == null || weights[i] > 0)
                    data[i] = (data[i] - stats[Statistics.MEAN]) / stats[Statistics.SD];
                else
                    data[i] = Globals.MISSING_DOUBLE_VALUE;
                setDoubleValue(data[i], i, j);
            }
        }
    }

    public boolean isMissing(int row, int col) {
        if (isCategorical[col]) {
            String s = getStringValue(row, col);
            if (Globals.isMissing(s))
                return true;
        } else {
            double x = getDoubleValue(row, col);
            if (Globals.isMissing(x))
                return true;
        }
        return false;
    }

    public int getNumValues(int col) {
        if (isCategorical[col])
            return 0;
        Set<Double> values = new HashSet<Double>();
        int nRows = getNumRows();
        for (int i = 0; i < nRows; i++) {
            double z = getDoubleValue(i, col);
            values.add(z);
        }
        return values.size();
    }

    public static double[][] randomGaussianProjectionMatrix(int nd, int ns) {
        /* nd = number of dimensions in full space, ns = number of dimensions in subspace */
        if (nd < ns)
            return null;
        Globals.random = new Random(Globals.seed);
        double[][] wts = new double[nd][ns];
        for (int j = 0; j < ns; j++) {
            for (int i = 0; i < nd; i++) {
                wts[i][j] = Globals.random.nextGaussian();
            }
        }
        return wts;
    }

    public void save(String name) {
        PrintWriter writer;
        try {
            writer = new PrintWriter(name, "UTF-8");
        } catch (Exception e) {
            return;
        }
        String[] colNames = getColNames();
        for (int j = 0; j < colNames.length; j++)
            writer.print(colNames[j] + ",");
        writer.println();
        for (int i = 0; i < rowList.size(); i++) {
            Object[] row = getRow(i);
            for (int j = 0; j < row.length; j++)
                writer.print(row[j].toString() + ",");
            writer.println();
        }

        writer.close();
    }

    public Table deepCopy() {
        /* deep copy of this Table */
        Table newTable = new Table(getRowNames(), getColNames(), isCategorical(), getCountVariableIndex());
        for (int i = 0; i < getNumRows(); i++) {
            Object[] row = getRow(i);
            newTable.addRow(row);
        }
        newTable.categories = categories;
        return newTable;
    }
}