package com.h2o.data;

import com.h2o.Globals;
import com.h2o.util.Statistics;

import java.util.*;

public class Aggregator {
    /* This Aggregator is used locally in autoviz to perform tests
    For DAI, this function is provided by datatable
     */
    public DataSource getDataSource() {
        return dataSource;
    }

    private DataSource dataSource;
    private int nRows, nCols;
    private int n1DBins = Globals.NUMBER_1D_BINS;
    private int n2DBins = Globals.NUMBER_2D_BINS;
    private String[] colNames;
    private String[] rowNames;
    private int[] colIndices;
    private double delta, radius;
    private List<double[]> unitizedExemplars;
    private List<List<String>> rawExemplars;
    private boolean[] isCategorical;
    private ArrayList<ArrayList<Integer>> memberIndices;
    private Table outputTable;

    private class Bins {
        ArrayList[] memberBins;
        String[] exemplarBins;
    }

    public Aggregator(DataSource dataSource) {
        this.dataSource = dataSource;
        this.radius = 0;
    }

    public void setRadius(double radius) {
        this.radius = radius;
    }

    public Table compute(int[] colIndices, boolean doNotAggregate) {
        /*
         * an exemplar is a case that is used to represent its close members
         */
        String uri = dataSource.getUri();
        if (uri.endsWith(".bin/")) {
            try {
                dataSource.close();
                dataSource = null;
                System.gc();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        try {
            if (uri.endsWith(".bin/")) {
                dataSource = new NFFDataSource(uri);
                dataSource.initialize();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        outputTable = null;
        nRows = dataSource.getNumRows();
        nCols = colIndices.length;
        this.colIndices = colIndices;
        isCategorical = dataSource.isCategorical();
        dataSource.subsetColumns = new ArrayList();
        dataSource.colIndices = colIndices;
        colNames = dataSource.getColNames();
        if (nRows < Globals.AGGREGATED_ROWS)
            doNotAggregate = true;

        if (nCols == 2) {
            if (isCategorical[colIndices[1]]) {
                int temp = colIndices[0];
                colIndices[0] = colIndices[1];
                colIndices[1] = temp;
            }
        }

        for (int j = 0; j < colIndices.length; j++)
            dataSource.subsetColumns.add(colNames[colIndices[j]]);

        if (doNotAggregate) {
            outputTable = computeRaw(dataSource);
        } else if (nCols == 1) {
            if (nRows < Globals.AGGREGATED_ROWS)
                outputTable = computeRaw(dataSource);
            else if (isCategorical[colIndices[0]]) {
                outputTable = compute1DCategorical(dataSource);
            } else {
                outputTable = compute1DContinuous(dataSource);
            }
        } else if (nCols == 2) {
            if (nRows < Globals.AGGREGATED_ROWS)
                outputTable = computeRaw(dataSource);
            else if (!isCategorical[colIndices[0]] && !isCategorical[colIndices[1]])
                outputTable = compute2DContinuous(dataSource);
            else if (isCategorical[colIndices[0]] && isCategorical[colIndices[1]])
                outputTable = compute2DCategorical(dataSource);
            else if (isCategorical[colIndices[0]])
                outputTable = compute2DMixed(dataSource);
        } else {
            if (nRows < Globals.AGGREGATED_ROWS)
                outputTable = computeRaw(dataSource);
            else
                outputTable = computeND(dataSource);
        }
        System.out.println("nRows, nCols, nAggRows, nAggCols " + nRows + " " + nCols + " " + outputTable.getNumRows() + " " + outputTable.getNumCols());
        dataSource.close();
        return outputTable;
    }

    private Table computeRaw(DataSource dataSource) {
        /*
         * returns selected columns of transposedTable with no aggregation
         */
        initializeParameters();
        int nNewCols = colIndices.length + 1;
        ArrayList<String> origColNames = new ArrayList(Arrays.asList(this.colNames));
        boolean preAggregated = origColNames.contains(Globals.COUNT_COLUMN_NAME);

        if (preAggregated) {
            int[] _colIndices = Arrays.copyOf(this.colIndices, this.colIndices.length + 1);
            _colIndices[_colIndices.length - 1] = origColNames.indexOf(Globals.COUNT_COLUMN_NAME);
            dataSource.subsetColumns.add(Globals.COUNT_COLUMN_NAME);
            dataSource.colIndices = _colIndices;
            colIndices = _colIndices;
        }

        boolean[] isCat = new boolean[nNewCols];
        String[] colNames = new String[nNewCols];
        for (int j = 0; j < colIndices.length; j++) {
            colNames[j] = dataSource.getColNames()[colIndices[j]];
            isCat[j] = dataSource.isCategorical()[colIndices[j]];

        }

        if (!preAggregated) {
            isCat[nNewCols - 1] = false;
            colNames[nNewCols - 1] = Globals.COUNT_COLUMN_NAME;
        }

        nRows = dataSource.getNumRows();
        Table aggregatedTable = new Table(null, colNames, isCat, nNewCols);
        for (int i = 0; i < nRows; i++) {
            List<String> inputRow = dataSource.getNextRow();
            if (!preAggregated) {
                // Add members count == 1, if no previous aggregation
                inputRow.add(Integer.toString(1));
            }

            String[] row = inputRow.toArray(new String[0]);
            for (int j = 0; j < row.length; j++)
                row[j] = row[j].replaceAll("^\"|\"$", "");
            aggregatedTable.addRow(row);
            memberIndices.add(new ArrayList<Integer>());
            memberIndices.get(i).add(i);
        }
//        if (colIndices.length == 1)
//            aggregatedTable.sort(0);
        aggregatedTable.memberIndices = memberIndices;
        aggregatedTable.setCountVariableIndex(nNewCols - 1);
        return aggregatedTable;
    }

    private Table compute1DCategorical(DataSource dataSource) {
        initializeParameters();
        Map<String, ArrayList> categoryMap = new HashMap<>();
        ArrayList members = null;
        for (int i = 0; i < nRows; i++) {
            List<String> inputRow = dataSource.getNextRow();
            if (inputRow.size() == 0)
                continue;
            String key = inputRow.get(0);
            if (key == null || key.length() == 0)
                continue;
            if (categoryMap.containsKey(key)) {
                members = categoryMap.get(key);
            } else {
                members = new ArrayList();
            }
            if (categoryMap.size() > Globals.MAXCATEGORIES)
                break;
            members.add(i);
            categoryMap.put(key, members);
        }

        if (categoryMap.keySet().size() == 0)
            return null;

        int nNewCols = 2;
        boolean[] isCategorical = new boolean[nNewCols];
        String[] colNames = new String[nNewCols];
        isCategorical[0] = true;
        isCategorical[1] = false;
        colNames[0] = dataSource.getColNames()[0];
        colNames[1] = Globals.COUNT_COLUMN_NAME;

        Table aggregatedTable = new Table(null, colNames, isCategorical, nNewCols);
        for (String key : categoryMap.keySet()) {
            members = categoryMap.get(key);
            memberIndices.add(members);
            String[] row = new String[nNewCols];
            row[0] = key;
            row[1] = Integer.toString(members.size());
            aggregatedTable.addRow(row);
        }
        aggregatedTable.memberIndices = memberIndices;
        aggregatedTable.setCountVariableIndex(1);
        return aggregatedTable;
    }

    private Table compute1DContinuous(DataSource dataSource) {
        initializeParameters();

        ArrayList[] memberBins = new ArrayList[n1DBins];
        String[] exemplarBins = new String[n1DBins];
        double[] limits = dataSource.getDataLimits(colIndices[0]);
        for (int i = 0; i < nRows; i++) {
            List<String> inputRow = dataSource.getNextRow();
            double x = getDoubleValue(inputRow, 0);
            if (Double.isNaN(x))
                continue;
            int binIndex = (int) (n1DBins * (Globals.ONE_MINUS_EPSILON * (x - limits[0]) / (limits[1] - limits[0])));
            if (binIndex < 0)
                binIndex = 0;
            if (binIndex >= memberBins.length)
                binIndex = memberBins.length - 1;
            if (memberBins[binIndex] == null) {
                /* add to empty bin */
                memberBins[binIndex] = new ArrayList<Integer>();
                memberBins[binIndex].add(i);
                exemplarBins[binIndex] = String.valueOf(x);
            } else {
                /* otherwise add to nonempty bin */
                memberBins[binIndex].add(i);
            }
        }

        int nNewCols = 2;
        boolean[] isCategorical = new boolean[nNewCols];
        String[] colNames = new String[nNewCols];
        isCategorical[0] = false;
        isCategorical[1] = false;
        colNames[0] = dataSource.getColNames()[colIndices[0]];
        colNames[1] = Globals.COUNT_COLUMN_NAME;

        Table aggregatedTable = new Table(null, colNames, isCategorical, nNewCols);
        for (int i = 0; i < n1DBins; i++) {
            if (memberBins[i] == null)
                continue;
            memberIndices.add(memberBins[i]);
            String[] row = new String[nNewCols];
            row[0] = exemplarBins[i];
            row[1] = Integer.toString(memberBins[i].size());
            aggregatedTable.addRow(row);
        }
        aggregatedTable.memberIndices = memberIndices;
        aggregatedTable.setCountVariableIndex(1);
        return aggregatedTable;
    }

    private Table compute2DContinuous(DataSource dataSource) {
        initializeParameters();
        ArrayList[] memberBins = new ArrayList[n2DBins * n2DBins];
        String[] xExemplarBins = new String[n2DBins * n2DBins];
        String[] yExemplarBins = new String[n2DBins * n2DBins];
        double[] xLimits = dataSource.getDataLimits(colIndices[0]);
        double[] yLimits = dataSource.getDataLimits(colIndices[1]);
        for (int i = 0; i < nRows; i++) {
            List<String> inputRow = dataSource.getNextRow();
            double x = getDoubleValue(inputRow, 0);
            double y = getDoubleValue(inputRow, 1);
            if (Globals.isMissing(x) || Globals.isMissing(y))
                continue;
            int xIndex = (int) (n2DBins * (Globals.ONE_MINUS_EPSILON * (x - xLimits[0]) / (xLimits[1] - xLimits[0])));
            int yIndex = (int) (n2DBins * (Globals.ONE_MINUS_EPSILON * (y - yLimits[0]) / (yLimits[1] - yLimits[0])));
            int binIndex = xIndex * n2DBins + yIndex;
            if (memberBins[binIndex] == null) {
                /* add to empty bin */
                memberBins[binIndex] = new ArrayList<Integer>();
                memberBins[binIndex].add(i);
                xExemplarBins[binIndex] = String.valueOf(x);
                yExemplarBins[binIndex] = String.valueOf(y);
            } else {
                /* otherwise add to nonempty bin */
                memberBins[binIndex].add(i);
            }
        }

        int nNewCols = 3;
        boolean[] isCat = new boolean[nNewCols];
        String[] colNames = new String[nNewCols];
        isCat[0] = isCategorical[colIndices[0]];
        isCat[1] = isCategorical[colIndices[1]];
        isCat[2] = false;
        colNames[0] = dataSource.getColNames()[colIndices[0]];
        colNames[1] = dataSource.getColNames()[colIndices[1]];
        colNames[2] = Globals.COUNT_COLUMN_NAME;

        Table aggregatedTable = new Table(null, colNames, isCat, nNewCols);
        for (int i = 0; i < n2DBins * n2DBins; i++) {
            if (memberBins[i] == null)
                continue;
            memberIndices.add(memberBins[i]);
            String[] row = new String[nNewCols];
            row[0] = xExemplarBins[i];
            row[1] = yExemplarBins[i];
            row[2] = Integer.toString(memberBins[i].size());
            aggregatedTable.addRow(row);
        }
        aggregatedTable.memberIndices = memberIndices;
        aggregatedTable.setCountVariableIndex(2);
        return aggregatedTable;
    }

    private Table compute2DCategorical(DataSource dataSource) {
        initializeParameters();
        Map<String, Map<String, ArrayList<Integer>>> category0Map = new HashMap<>();
        Map<String, ArrayList<Integer>> category1Map = new HashMap<>();
        ArrayList<Integer> members = null;
        for (int i = 0; i < nRows; i++) {
            List<String> inputRow = dataSource.getNextRow();
            String key0 = inputRow.get(0);
            String key1 = inputRow.get(1);
            if (key0 == null || key0.length() == 0 || key1 == null || key1.length() == 0)
                continue;
            if (category0Map.containsKey(key0)) {
                category1Map = category0Map.get(key0);
                if (category1Map.containsKey(key1)) {
                    members = category1Map.get(key1);
                } else {
                    members = new ArrayList();
                }
                members.add(i);
                category1Map.put(key1, members);
            } else {
                category1Map = new HashMap();
                members = new ArrayList();
                members.add(i);
                category1Map.put(key1, members);
            }
            category0Map.put(key0, category1Map);
            if (category0Map.size() > Globals.MAXCATEGORIES || category1Map.size() > Globals.MAXCATEGORIES)
                return null;
        }

        if (category0Map.keySet().size() == 0 || category1Map.keySet().size() == 0)
            return null;

        int nNewCols = 3;
        boolean[] isCategorical = new boolean[nNewCols];
        String[] colNames = new String[nNewCols];
        isCategorical[0] = true;
        isCategorical[1] = true;
        isCategorical[2] = false;
        colNames[0] = dataSource.getColNames()[colIndices[0]];
        colNames[1] = dataSource.getColNames()[colIndices[1]];
        colNames[2] = Globals.COUNT_COLUMN_NAME;

        Table aggregatedTable = new Table(null, colNames, isCategorical, nNewCols);
        for (String key0 : category0Map.keySet()) {
            category1Map = category0Map.get(key0);
            for (String key1 : category1Map.keySet()) {
                members = category1Map.get(key1);
                memberIndices.add(members);
                String[] row = new String[nNewCols];
                row[0] = key0;
                row[1] = key1;
                row[2] = Integer.toString(members.size());
                aggregatedTable.addRow(row);
            }
        }
        aggregatedTable.memberIndices = memberIndices;
        aggregatedTable.setCountVariableIndex(2);
        return aggregatedTable;
    }

    private Table compute2DMixed(DataSource dataSource) {
        /* categorical column must be first */
        initializeParameters();
        Map<String, Bins> categoryMap = new HashMap();
        Bins bins = null;
        int categoricalColumn = 0;
        int continuousColumn = 1;
        double[] limits = dataSource.getDataLimits(colIndices[continuousColumn]);
        for (int i = 0; i < nRows; i++) {
            List<String> inputRow = dataSource.getNextRow();
            String key = inputRow.get(categoricalColumn);
            if (key == null || key.length() == 0)
                continue;
            double value = getDoubleValue(inputRow, continuousColumn);
            if (Globals.isMissing(value))
                continue;
            int binIndex = (int) (n2DBins * (Globals.ONE_MINUS_EPSILON * (value - limits[0]) / (limits[1] - limits[0])));
            if (categoryMap.containsKey(key)) {
                bins = categoryMap.get(key);
            } else {
                bins = new Bins();
                bins.memberBins = new ArrayList[n2DBins];
                bins.exemplarBins = new String[n2DBins];
            }
            if (bins.memberBins[binIndex] == null) {
                /* add to empty bin */
                bins.memberBins[binIndex] = new ArrayList<Integer>();
                bins.memberBins[binIndex].add(i);
                bins.exemplarBins[binIndex] = String.valueOf(value);
            } else {
                /* otherwise add to nonempty bin */
                bins.memberBins[binIndex].add(i);
            }
            if (categoryMap.size() > Globals.MAXCATEGORIES || bins == null)
                return null;
            categoryMap.put(key, bins);
        }
        int nNewCols = 3;
        boolean[] isCat = new boolean[nNewCols];
        String[] colNames = new String[nNewCols];
        isCat[0] = true;
        isCat[1] = false;
        isCat[2] = false;
        colNames[0] = dataSource.getColNames()[colIndices[0]];
        colNames[1] = dataSource.getColNames()[colIndices[1]];
        colNames[2] = Globals.COUNT_COLUMN_NAME;

        if (categoryMap.keySet().size() == 0)
            return null;
        Table aggregatedTable = new Table(null, colNames, isCat, nNewCols);
        for (String key : categoryMap.keySet()) {
            Bins bin = categoryMap.get(key);
            for (int i = 0; i < n2DBins; i++) {
                if (bin.memberBins[i] == null)
                    continue;
                memberIndices.add(bin.memberBins[i]);
                String[] row = new String[nNewCols];
                row[0] = key;
                row[1] = bin.exemplarBins[i];
                row[2] = Integer.toString(bin.memberBins[i].size());
                aggregatedTable.addRow(row);
            }
        }
        aggregatedTable.memberIndices = memberIndices;
        aggregatedTable.setCountVariableIndex(2);
        return aggregatedTable;
    }

    private Table computeND(DataSource dataSource) {
        /*
         * uses Leader algorithm (Hartigan, Clustering Algorithms, 1975)
         */
        initializeParameters();
        memberIndices.add(new ArrayList<Integer>());
        memberIndices.get(0).add(0);
        double[][] limits = new double[nCols][2];
        int nContinuousCols = 0;
        for (int j = 0; j < nCols; j++) {
            if (!isCategorical[j])
                nContinuousCols++;
            limits[j] = dataSource.getDataLimits(colIndices[j]);
        }

        double[][] t = null;
        int mCols = nContinuousCols;
        /*
        See Doug Jungreis solution at
        https://mathoverflow.net/questions/308018/coverage-of-balls-on-random-points-in-euclidean-space?answertab=active#tab-top
        */
        boolean isHighDimensional = mCols > Globals.MAXDIMENSIONS;
        if (isHighDimensional) {
            mCols = Globals.MAXDIMENSIONS;
            t = Table.randomGaussianProjectionMatrix(nCols, mCols);
        }
        if (radius <= 0) {
            double rsquare = (mCols / 6.0) - 1.744 * Math.sqrt(7.0 * mCols / 180.0);
            radius = .5 * Math.sqrt(rsquare);
            if (Double.isNaN(radius))
                radius = .5 / Math.pow(100, 1.0 / mCols);
        }
//        radius = .0065;
//        radius = .5 / Math.pow(Math.log((double)nRows), 1.0/(double) nCols);
//        radius = 1.2;
        delta = radius * radius; // because we are using squared Euclidean distances to save time
        System.out.println("radius " + radius);

        ArrayList<String> rowLabels = new ArrayList();
        rowLabels.add(dataSource.getRowNames()[0]);
        for (int i = 0; i < nRows; i++) {
            List<String> inputRow = dataSource.getNextRow();
            double[] row = new double[nCols];
            int nMiss = 0;
            for (int j = 0; j < nCols; j++) {
                row[j] = (getDoubleValue(inputRow, j) - limits[j][0]) / (limits[j][1] - limits[j][0]);
                if (Double.isNaN(row[j]))
                    nMiss++;
            }
            if (mCols < 3)
                continue;
            if (isHighDimensional)
                row = randomProjection(row, t);
            /* find closest exemplar and assign this row to it or start new exemplar */
            double distanceToNearestExemplar = Double.POSITIVE_INFINITY;
            int closestExemplarIndex = 0;
            int numExemplars = unitizedExemplars.size();
            int[] indices = new int[numExemplars];
            for (int k = 0; k < numExemplars; k++) {
                indices[k] = k;
            }
            Statistics.shuffleIntArray(indices);    // shuffle order in which exemplars are examined
            for (int k = 0; k < numExemplars; k++) {
                int nextIndex = indices[k];
                double[] e = unitizedExemplars.get(nextIndex);
                double d = distance(e, row);
                if (d < distanceToNearestExemplar) {
                    distanceToNearestExemplar = d;
                    closestExemplarIndex = nextIndex;
                }
                if (distanceToNearestExemplar < delta)  // near enough, so escape
                    break;
            }
            if (distanceToNearestExemplar < delta) {
//                System.out.println("add to cluster "+dataSource.getRowNames()[closestExemplarIndex]+" "+dataSource.getRowNames()[i]+" "+distanceToNearestExemplar+" "+delta);
                /* found a close exemplar, so add to cluster */
                memberIndices.get(closestExemplarIndex).add(i);
            } else {
                /* otherwise, form a new cluster */
                unitizedExemplars.add(row);
                rawExemplars.add(inputRow);
                ArrayList<Integer> member = new ArrayList<Integer>();
                member.add(i);
                memberIndices.add(member);
                rowLabels.add(dataSource.getRowNames()[i]);
//                System.out.println("new cluster "+dataSource.getRowNames()[i]+" "+distanceToNearestExemplar+" "+delta);
            }
        }
        rowNames = rowLabels.toArray(new String[0]);
        int nNewCols = nCols + 1;
        boolean[] isCat = new boolean[nNewCols];
        String[] colNames = new String[nNewCols];
        System.arraycopy(dataSource.isCategorical(), 0, isCat, 0, nCols);
        System.arraycopy(dataSource.getColNames(), 0, colNames, 0, nCols);
        isCat[nNewCols - 1] = false;
        colNames[nNewCols - 1] = Globals.COUNT_COLUMN_NAME;
//        System.out.println(unitizedExemplars.size() + " " + nRows + " " + nCols + " " + radius);

        Table aggregatedTable = new Table(rowNames, colNames, isCat, nNewCols);
        for (int i = 0; i < rawExemplars.size(); i++) {
            rawExemplars.get(i).add(Integer.toString(memberIndices.get(i).size()));
            String[] row = rawExemplars.get(i).toArray(new String[0]);
            aggregatedTable.addRow(row);
        }
        aggregatedTable.memberIndices = memberIndices;
        aggregatedTable.setCountVariableIndex(nNewCols - 1);
        return aggregatedTable;
    }

    private void initializeParameters() {
        rawExemplars = new ArrayList<List<String>>();
        unitizedExemplars = new ArrayList<double[]>();
        memberIndices = new ArrayList<ArrayList<Integer>>();
    }

    public double distance(double[] e1, double[] e2) {
        double sum = 0;
        int n = 0;
        for (int j = 0; j < e1.length; j++) {
            double d1 = e1[j];
            double d2 = e2[j];
            if (!Globals.isMissing(d1) && !Globals.isMissing(d2)) {
                sum += (d1 - d2) * (d1 - d2);
                n++;
            }
            if (sum > delta) // escape if distance is too large
                return sum;
        }
        sum *= (double) e1.length / n;
        if (n < (e1.length / 2.0))
            return Double.NaN;
        return sum;
    }

    private double getDoubleValue(List<String> inputRow, int col) {
        if (col < 0 || (col < inputRow.size() && isCategorical[colIndices[col]]) || col >= inputRow.size())
            return Globals.MISSING_DOUBLE_VALUE;
        else {
            try {
                return Double.parseDouble(inputRow.get(col));
            } catch (Exception e) {
                return Globals.MISSING_DOUBLE_VALUE;
            }
        }
    }

    private double[] randomProjection(double[] row, double[][] projectionMatrix) {
        int nProj = projectionMatrix[0].length;
        double[] r = new double[nProj];
        for (int j = 0; j < nProj; j++) {
            double n = 0;
            for (int k = 0; k < nCols; k++) {
                if (!Globals.isMissing(row[k])) {
                    r[j] += row[k] * projectionMatrix[k][j];
                    n++;
                }
            }
            r[j] /= n;
        }
        return r;
    }
}
