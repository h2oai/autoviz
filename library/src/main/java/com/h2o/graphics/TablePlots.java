package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.TablePlotsResult;
import com.h2o.util.Correlations;
import com.h2o.util.EigenSystems;
import com.h2o.util.Sorts;
import com.h2o.util.Statistics;

import java.util.*;

public class TablePlots {
    /* Martijn Tennekes, Edwin de Jonge, and Piet Daas
     * Visual Profiling of Large Statistical Datasets
     * https://www.researchgate.net/publication/228776940_Visual_Profiling_of_Large_Statistical_Datasets
     */

	/*	1. Choose column in table t to sort.
		2. Sort t on selected column.
		3. Divide the table into n row bins by assigning each row to a bin using the order of the sorted table t.
		4. Calculate for each column i
		     a. If numeric:
		       i. the mean per bin b : m[i][b]
		       ii. the fraction of missing values per bin b : c[i][b]
		     b. If categorical:
		       i. the frequency of each category j (including missing values) per bin
		5. Plot for each column i:
		     a. If numeric: a bar per bin b with a length equal to its mean m[i][b], 
		        The fraction of missing values c[i][b] is used to determine the lightness of the bar color. 
		        The lighter the color, the more missing values occur in b. 
		        If all values are missing, a light red bar of full length is shown.
		     b. If categorical: a filled stacked bar per bin b representing the frequency fractions of categories in each bin b. 
		        Each category of a categorical variable is shown in a distinct color. 
		        If there are missing values, they are depicted by a red color.
	*/

    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;

    public TablePlots(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public TablePlotsResult compute(Parameters parameters) {
        nRows = dataSource.getNumRows();
        nCols = dataSource.getNumCols();
        String[] colNames = dataSource.getColNames();

        /* get parameters */
        boolean permute = false; // permute columns via first column eigenvector
        List<String> selectedVariables = null;
        String sortVariableName = dataSource.getColNames()[0];
        /* default nBins derived from histogram */
        int nBins = (int) (3 + Math.log(nRows) / Math.log(2) * Math.log(nRows) / Math.log(10));
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
            if (parameters.permute != null)
                permute = parameters.permute;
            if (parameters.sort_variable_name != null)
                sortVariableName = parameters.sort_variable_name;
            if (parameters.number_of_bars > 0)
                nBins = parameters.number_of_bars;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        boolean[] isCategorical = dataSource.isCategorical();
        int sortVariableIndex = -1;
        int nVars = 0;
        /* selectedIndices and isCategoricalList point to columns of input table */
        List<Integer> colList = new ArrayList<Integer>();
        List<Boolean> isCategoricalList = new ArrayList<Boolean>();
        List<String> varNames = new ArrayList<String>();
        if (selectedVariables == null) {
            for (int j = 0; j < nCols; j++) {
                String varName = colNames[j];
                varNames.add(varName);
                if (varName.equals(sortVariableName))
                    sortVariableIndex = j;
                colList.add(j);
                isCategoricalList.add(isCategorical[j]);
            }
        } else {
            for (int j = 0; j < selectedVariables.size(); j++) {
                String varName = selectedVariables.get(j);
                int index = dataSource.getColIndex(varName);
                if (index < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
                varNames.add(varName);
                if (varName.equals(sortVariableName))
                    sortVariableIndex = j;
                colList.add(index);
                isCategoricalList.add(isCategorical[index]);
            }
        }
        if (sortVariableIndex < 0)
            throw new IllegalArgumentException("unable to locate sort column in dataset");

        nVars = colList.size();

        int[] colIndices = new int[nVars];
        for (int j = 0; j < nVars; j++)
            colIndices[j] = colList.get(j);

        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null)
            return null;
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();
        isCategorical = aggregatedTable.isCategorical;

        for (int j = 0; j < colIndices.length; j++)
            colIndices[j] = j;

        double nTot = 0;
        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            double count = aggregatedTable.getCount(i);
            counts[i] = count;
            nTot += count;
        }

        /* colIndices point to (possibly permuted) columns of input table */
        if (permute) {
            double[][] data = new double[nRows][nVars];
            for (int i = 0; i < nRows; i++) {
                for (int j = 0; j < nVars; j++) {
                    /* We score categorical variables as integers in order to enable permuting cols */
                    if (isCategorical[j])
                        data[i][j] = table.getCategoryIndex(colList.get(j),
                                aggregatedTable.getStringValue(i, colIndices[j]));
                    else
                        data[i][j] = aggregatedTable.getDoubleValue(i, colIndices[j]);
                }
            }
            colIndices = permuteCols(data, counts, colIndices);
        }

        /* put selected sort column to first (left) position */
        for (int j = 0; j < nVars; j++) {
            if (colIndices[j] == sortVariableIndex) {
                int tempIndex = colIndices[0];
                colIndices[0] = sortVariableIndex;
                colIndices[sortVariableIndex] = tempIndex;
                String v = varNames.get(0);
                varNames.set(0, varNames.get(sortVariableIndex));
                varNames.set(sortVariableIndex, v);
                break;
            }
        }

        /* sort on selected column */
        int[] rowIndices;
        if (isCategorical[sortVariableIndex]) {
            String[] sortColumn = new String[nRows];
            for (int i = 0; i < nRows; i++)
                sortColumn[i] = aggregatedTable.getStringValue(i, sortVariableIndex);
            rowIndices = Sorts.indexedStringArraySort(sortColumn);
        } else {
            double[] sortColumn = new double[nRows];
            for (int i = 0; i < nRows; i++)
                sortColumn[i] = aggregatedTable.getDoubleValue(i, sortVariableIndex);
            rowIndices = Sorts.indexedDoubleArraySort(sortColumn);
        }

        /* bin values */
        List<Object> columns;
        columns = computeTablePlot(rowIndices, colIndices, isCategorical, counts, nTot, nBins, nRows, nVars);

        TablePlotsResult tablePlotsResult = new TablePlotsResult();
        tablePlotsResult.columns = columns;
        tablePlotsResult.number_of_rows = nRows;
        tablePlotsResult.number_of_columns = nVars;
        tablePlotsResult.column_names = varNames;
        tablePlotsResult.is_categorical_column = isCategoricalList;

        List<Long> integerCounts = new ArrayList<Long>();
        for (int i = 0; i < nBins; i++)
            integerCounts.add(Math.round(nTot / nBins));
        tablePlotsResult.counts = integerCounts;
        return tablePlotsResult;
    }

    private List<Object> computeTablePlot(int[] rowIndices, int[] colIndices, boolean[] isCategorical,
                                          double[] counts, double nTot, int nBins, int nRows, int nVars) {
        List<Object> columns = new ArrayList<Object>();
        double countPerBin = nTot/nBins;
        for (int j = 0; j < nVars; j++) {
            double binCount = 0;
            double minEntry = Double.POSITIVE_INFINITY;
            double maxEntry = Double.NEGATIVE_INFINITY;
            /* categorical variable */
            if (isCategorical[colIndices[j]]) {
                List<Object> column = new ArrayList<Object>();
                Set<String> keyset = new TreeSet<String>();
                for (int i = 0; i < nRows; i++) {
                    String s = aggregatedTable.getStringValue(i, colIndices[j]);
                    keyset.add(s);
                }
                TreeMap<String, Double> frequencyMap = new TreeMap<String, Double>();
                for (String key : keyset)
                    frequencyMap.put(key, 0.);
                for (int i = 0; i < nRows; i++) {
                    int rowIndex = rowIndices[i];
                    String s = aggregatedTable.getStringValue(rowIndex, colIndices[j]);
                    binCount += counts[i];
                    if (binCount >= countPerBin) {
                        /* close out bin */
                        frequencyMap.put(s, binCount);
                        minEntry = Math.min(binCount, minEntry);
                        maxEntry = Math.max(binCount, maxEntry);
                        List<Double> bin = new ArrayList<Double>();
                        for (String key : keyset)
                            bin.add(frequencyMap.get(key));
                        column.add(bin);
                        binCount = 0;
                        frequencyMap = new TreeMap<String, Double>();
                        for (String key : keyset)
                            frequencyMap.put(key, 0.);
//                        if (rowIndex == nRows - 1) {
//                            freq = Formatter.roundDouble(freq, digits);
//                            map.put(s, freq);
//                            bin = new ArrayList<Double>();
//                            for (String key : keyset)
//                                bin.add(map.get(key));
//                            column.add(bin);
//                            map = new TreeMap<String, Double>();
//                            for (String key : keyset)
//                                map.put(key, 0.);
//                        }
                    } else {
                        /* update bin */
                        binCount += counts[rowIndex];
                        frequencyMap.put(s, binCount);
                    }
                }
                Map<String, Set> labels = new HashMap<String, Set>();
                labels.put("value_names", keyset);
                column.add(labels);
                columns.add(column);
            } else {
                /* continuous variable */
                List<Object> column = new ArrayList<Object>();
                double[] bin = new double[2];
                double numMissing = 0.;
                for (int i = 0; i < nRows; i++) {
                    int rowIndex = rowIndices[i];
                    double x = aggregatedTable.getDoubleValue(rowIndex, colIndices[j]);
                    if (Globals.isMissing(x)) {
                        numMissing++;
                        continue;
                    }
                    binCount += counts[i];
                    bin[0] += x * counts[i];
                    bin[1] = numMissing;
                    if (binCount >= countPerBin) {
                        /* close out bin */
                        bin[0] /= binCount;
                        minEntry = Math.min(bin[0], minEntry);
                        maxEntry = Math.max(bin[0], maxEntry);
                        column.add(bin);
                        bin = new double[2];
                        numMissing = 0;
                        binCount = 0;
//                        if (rowIndex == nRows - 1) {
//                            mean = bin.get(meanEntry);
//                            mean /= countPerBin;
//                            mean = Formatter.roundDouble(mean, digits);
//                            min = Math.min(mean, min);
//                            max = Math.max(mean, max);
//                            bin.set(meanEntry, mean);
//                            bin.set(missingEntry, missing);
//                            column.add(bin);
//                        }
                    }
                }
                /* format values */
                for (int k = 0; k < column.size(); k++) {
                    bin = (double[])column.get(k);
                    bin[0] = Formatter.roundDouble(bin[0], digits);
                    column.set(j, bin);
                }
                Map<String, List> labels = new HashMap<String, List>();
                List<String> valueLabels = new ArrayList<String>();
                valueLabels.add("mean");
                valueLabels.add("missing");
                labels.put("value_names", valueLabels);
                column.add(labels);
                columns.add(column);
            }
        }
        return columns;
    }

    private int[] permuteCols(double[][] data, double[] counts, int[] colIndices) {
        int p = data[0].length;
        double[][] corr = Correlations.compute(data, counts, null, Parameters.JSON_PEARSON);
        Statistics.imputeMissingElementsInSymmetricMatrix(corr);
        double[][] eigenvectors = new double[p][p];
        double[] eigenvalues = new double[p];
        EigenSystems.symmetric(corr, eigenvectors, eigenvalues);
        double[] eigvec = new double[p];
        for (int i = 0; i < p; i++)
            eigvec[i] = eigenvectors[i][0];
        int[] indices = Sorts.rankIgnoringTies(eigenvectors[0]);
        int[] permutedColIndices = new int[indices.length];
        for (int j = 0; j < indices.length; j++)
            permutedColIndices[j] = colIndices[indices[j]];
        return permutedColIndices;
    }
}