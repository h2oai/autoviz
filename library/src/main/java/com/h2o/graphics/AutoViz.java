package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Table;
import com.h2o.results.*;
import com.h2o.util.*;

import java.util.*;

public class AutoViz {
    DataSource dataSource;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int maxplots = 50; // maximum number of plots produced for each type
    AutoVizResult result = new AutoVizResult();
    int nRows, nCols;
    String jsonDialect = Parameters.VEGA;

    public AutoViz(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public AutoVizResult compute(Parameters parameters) {
        double time1 = System.currentTimeMillis();
        /* get parameters */
        List<String> selectedVariables = null;
        if (parameters != null) {
            if (parameters.digits != null)
                digits = parameters.digits;
            if (parameters.maximum_number_of_plots > 0)
                maxplots = parameters.maximum_number_of_plots;
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        int[] continuousVariableIndices = dataSource.chooseContinuousVariables(selectedVariables);
        int[] categoricalVariableIndices = dataSource.chooseCategoricalVariables(selectedVariables);

//        System.out.println("Histograms");
        inspectHistograms(continuousVariableIndices);
//        System.out.println("Scatterplots");
        inspectScatterplots(continuousVariableIndices);
//        System.out.println("Boxplots");
        inspectBoxplots(continuousVariableIndices, categoricalVariableIndices);
//        System.out.println("BarCharts");
        inspectBarCharts(categoricalVariableIndices);
//        System.out.println("Biplot");
        computeBiplot(continuousVariableIndices);
//        System.out.println("Transformations");
        computeAutocorrelations(continuousVariableIndices);
//        System.out.println("Series");
        computeTransformations(continuousVariableIndices);

        double time2 = System.currentTimeMillis();
        System.out.println("duration "+(time2 - time1)/1000 + " seconds");

        return result;
    }

    private void inspectHistograms(int[] continuousVariableIndices) {
        Map<String, List<String>> histograms = new HashMap<String, List<String>>();
        if (continuousVariableIndices == null) {
            histograms.put(Parameters.JSON_UNUSUAL, new ArrayList<String>());
            histograms.put(Parameters.JSON_SKEWED, new ArrayList<String>());
            histograms.put(Parameters.JSON_SPIKES, new ArrayList<String>());
            histograms.put(Parameters.JSON_GAPS, new ArrayList<String>());
            result.histograms = histograms;
            return;
        }

        inspectOutliers(continuousVariableIndices);

        /* compute all histograms and average histogram */
        Map<Double, String> unusualHistograms = new TreeMap<Double, String>();
        Map<Double, String> skewedHistograms = new TreeMap<Double, String>(Collections.reverseOrder());
        Map<Double, String> spikedHistograms = new TreeMap<Double, String>(Collections.reverseOrder());
        Map<Double, String> gapHistograms = new TreeMap<Double, String>(Collections.reverseOrder());
        String[] colNames = dataSource.getColNames();
        int nVars = continuousVariableIndices.length;

        for (int j = 0; j < nVars; j++) {
            aggregatedTable = dataSource.getAggregatedTable(new int[]{continuousVariableIndices[j]});
            if (aggregatedTable == null) {
                continue;
            }
            int colIndex = 0;    // because we aggregated on only one column
            nRows = aggregatedTable.getNumRows();
            nCols = aggregatedTable.getNumCols();
            int nBins = (int) (3 + Math.log(nRows) / Math.log(2) * Math.log(nRows) / Math.log(10));
            if (nBins > nRows)
                nBins = nRows;
            double[] minmax = aggregatedTable.getDataLimits(colIndex);
            if (minmax[0] == minmax[1]) {
                continue;
            }
            if (aggregatedTable.getNumValues(colIndex) < 10) {
                continue;
            }
            double[] x = new double[nRows];
            double[] counts = new double[nRows];
            String colName = colNames[continuousVariableIndices[j]];

            double[] bins = new double[nBins];
            for (int i = 0; i < nRows; i++) {
                int binIndex = 0;
                x[i] = aggregatedTable.getDoubleValue(i, colIndex);
                counts[i] = aggregatedTable.getCount(i);
                if (!Globals.isMissing(x[i])) {
                    binIndex = (int) (nBins * (Globals.ONE_MINUS_EPSILON * (x[i] - minmax[0]) / (minmax[1] - minmax[0])));
                    bins[binIndex] += (int) counts[i];
                }
            }

            double skewness = Statistics.PearsonS2Skewness(x, counts);
            double[] binStats = Statistics.compute(bins, counts);
            double coefficientOfVariation = binStats[Statistics.SD] / binStats[Statistics.MEAN];
            if (Math.abs(coefficientOfVariation) < .1)
                skewness = 0.;
            double n = aggregatedTable.getFrequencyWeightedNumRows();
            double skewnessBound = .4 * Math.sqrt(.0379 + 9.953593 / n); // 1% approximation from Doane & Seward 5% points
            if (Math.abs(skewness) > skewnessBound) {
                skewedHistograms.put(skewness, colName);
            } else {
                double spikeRatio = searchForSpikes(x, counts);
                if (spikeRatio > 1.0)
                    spikedHistograms.put(spikeRatio, colName);
            }

            double gapsBound = 2.0;
            double upperGapsBound = 3.0;
            double gaps = searchForGaps(x);
            if (Math.abs(gaps) > upperGapsBound || (Math.abs(gaps) > gapsBound && Math.abs(skewness) < skewnessBound && !result.outliers.containsKey(colName))) {
                gapHistograms.put(gaps, colNames[continuousVariableIndices[j]]);
            }
        }

        List<String> unusualResults = new ArrayList<String>();
        for (Double key : unusualHistograms.keySet()) {
            unusualResults.add(unusualHistograms.get(key));
            if (unusualResults.size() == maxplots)
                break;
        }
        List<String> skewedResults = new ArrayList<String>();
        for (Double key : skewedHistograms.keySet()) {
            skewedResults.add(skewedHistograms.get(key));
            if (skewedResults.size() == maxplots)
                break;
        }
        List<String> spikedResults = new ArrayList<String>();
        for (Double key : spikedHistograms.keySet()) {
            spikedResults.add(spikedHistograms.get(key));
            if (spikedResults.size() == maxplots)
                break;
        }
        List<String> gapResults = new ArrayList<String>();
        for (Double key : gapHistograms.keySet()) {
            gapResults.add(gapHistograms.get(key));
            if (gapResults.size() == maxplots)
                break;
        }
        histograms.put(Parameters.JSON_UNUSUAL, unusualResults);
        histograms.put(Parameters.JSON_SKEWED, skewedResults);
        histograms.put(Parameters.JSON_SPIKES, spikedResults);
        histograms.put(Parameters.JSON_GAPS, gapResults);

        result.histograms = histograms;
    }

    private void inspectScatterplots(int[] continuousVariableIndices) {
        Map<String, List<String[]>> scatterplots = new HashMap<String, List<String[]>>();
        if (continuousVariableIndices == null || continuousVariableIndices.length < 2) {
            scatterplots.put(Parameters.JSON_CORRELATED, new ArrayList<String[]>());
            result.scatterplots = scatterplots;
            return;
        }

        List<String[]> correlated = identifyCorrelatedPlots(continuousVariableIndices);
        scatterplots.put(Parameters.JSON_CORRELATED, correlated);

        result.scatterplots = scatterplots;
    }

    private void inspectBarCharts(int[] categoricalVariableIndices) {
        Map<String, List<String>> barcharts = new HashMap<String, List<String>>();
        if (categoricalVariableIndices == null) {
            barcharts.put(Parameters.JSON_UNBALANCED, new ArrayList<String>());
            result.barcharts = barcharts;
            return;
        }

        int nVars = categoricalVariableIndices.length;

        List<String> unbalanced = new ArrayList<String>();
        for (int j = 0; j < nVars; j++) {
            if (j > maxplots)
                break;
            int colIndex = categoricalVariableIndices[j];
            aggregatedTable = dataSource.getAggregatedTable(new int[]{colIndex});
            if (aggregatedTable == null)
                continue;
            int nRows = aggregatedTable.getNumRows();
            colIndex = 0;

            Map<String, Integer> counts = new TreeMap<String, Integer>();

            double totalCount = 0;
            for (int i = 0; i < nRows; i++) {
                String key = aggregatedTable.getStringValue(i, colIndex);
                if (key.length() == 0)
                    continue;
                if (counts.containsKey(key)) {
                    Integer count = counts.get(key);
                    count++;
                    counts.put(key, count);
                } else {
                    Integer count = Integer.valueOf(1);
                    counts.put(key, count);
                }
                totalCount++;
            }
            double expected = totalCount / counts.size();
            double chisq = 0;

            for (String key : counts.keySet()) {
                int count = counts.get(key);
                if (count > 0) {
                    chisq += (count - expected) * (count - expected) / expected;
                }
            }
            double pvalue = 1 - Distributions.cdf(chisq, (counts.size() - 1), 0, Distributions.CHISQUARE, false);

            if (pvalue < Globals.ALPHA001) {
                String[] colNames = aggregatedTable.getColNames();
                unbalanced.add(colNames[colIndex]);
            }
        }
        barcharts.put(Parameters.JSON_UNBALANCED, unbalanced);
        result.barcharts = barcharts;
    }

    private void inspectBoxplots(int[] continuousVariableIndices, int[] categoricalVariableIndices) {
        Map<String, List<String[]>> boxplots = new HashMap<String, List<String[]>>();
        if (continuousVariableIndices == null || categoricalVariableIndices == null) {
            boxplots.put(Parameters.JSON_HETEROSCEDASTIC, new ArrayList<String[]>());
            boxplots.put(Parameters.JSON_DISPARATE, new ArrayList<String[]>());
            result.boxplots = boxplots;
            return;
        }

        List<String[]> heteroscedastic = identifyHeteroscedasticPlots(categoricalVariableIndices,
                continuousVariableIndices);

        List<String[]> disparate = identifyDisparatePlots(categoricalVariableIndices, continuousVariableIndices);

        /* don't include heteroscedastic plots in disparate list because that would violate assumptions of ANOVA */
        for (int j = 0; j < heteroscedastic.size(); j++) {
            String[] heteroscedasticPlot = heteroscedastic.get(j);
            for (int k = 0; k < disparate.size(); k++) {
                String[] disparatePlot = disparate.get(k);
                if (heteroscedasticPlot[0].equals(disparatePlot[0]) && heteroscedasticPlot[1].equals(disparatePlot[1]))
                    disparate.remove(disparatePlot);
            }
        }

        boxplots.put(Parameters.JSON_HETEROSCEDASTIC, heteroscedastic);
        boxplots.put(Parameters.JSON_DISPARATE, disparate);
        result.boxplots = boxplots;
    }

    private void inspectOutliers(int[] continuousVariableIndices) {
        if (continuousVariableIndices == null) {
            result.outliers = null;
            return;
        }

        Map<String, OutliersResult> outliersMap = new HashMap<String, OutliersResult>();
        Outliers outliers = new Outliers(dataSource); // Outliers will do its own aggregation, so don't do it here
        for (int j = 0; j < continuousVariableIndices.length; j++) {
            String variableName = dataSource.getColNames()[continuousVariableIndices[j]];
            Parameters parms = new Parameters();
            parms.variable_names = new ArrayList<String>();
            parms.variable_names.add(variableName);
            parms.json_dialect = jsonDialect;
            // TODO: Add Vega support for uni/multi-variate outliers
//            OutliersResult outliersResult = outliers.compute(parms);
//            if (outliersResult != null)
//                outliersMap.put(variableName, outliersResult);
        }
        result.outliers = outliersMap;
    }

    private void computeBiplot(int[] continuousVariableIndices) {
        result.biplot = null;
        if (continuousVariableIndices == null)
            return;
        Parameters parms = new Parameters();
        parms.variable_names = new ArrayList<String>();
        for (int j = 0; j < continuousVariableIndices.length; j++) {
            String variableName = dataSource.getColNames()[continuousVariableIndices[j]];
            parms.variable_names.add(variableName);
        }
        PrincipalComponents pc = new PrincipalComponents(dataSource); // PrincipalComponents will do its own aggregation
        PrincipalComponentsResult pcResult = pc.compute(parms);
        result.biplot = pcResult;
    }

    private void computeAutocorrelations(int[] continuousVariableIndices) {
        /* Aggregation not allowed */
        Map<String, AutocorrelationsResult> autocorrelationsMap = new HashMap();
        result.autocorrelations = autocorrelationsMap;
        if (continuousVariableIndices == null || Globals.ignoreSeries)
            return;

        Autocorrelations autocorrelations = new Autocorrelations(dataSource);
        for (int j = 0; j < continuousVariableIndices.length; j++) {
            aggregatedTable = dataSource.getAggregatedTable(continuousVariableIndices);
            if (!aggregatedTable.isSeriesColumn(continuousVariableIndices[j]))
                continue;
            String variableName = aggregatedTable.getColNames()[j];
            Parameters parms = new Parameters();
            parms.x_variable_name = variableName;
            parms.subtype = "acf";
            AutocorrelationsResult autocorrelationsResult = autocorrelations.compute(parms);
            if (autocorrelationsResult != null)
                autocorrelationsMap.put(variableName, autocorrelationsResult);
        }
        result.autocorrelations = autocorrelationsMap;
    }

    private void computeTransformations(int[] continuousVariableIndices) {
        result.transformations = null;
        if (continuousVariableIndices == null)
            return;
        Parameters parms = new Parameters();
        parms.variable_names = new ArrayList<String>();
        for (int j = 0; j < continuousVariableIndices.length; j++) {
            String variableName = dataSource.getColNames()[continuousVariableIndices[j]];
            parms.variable_names.add(variableName);
        }
        Transformations tr = new Transformations(dataSource);
        TransformationsResult trResult = tr.compute(parms);
        result.transformations = trResult;
    }

    private List<String[]> identifyHeteroscedasticPlots(int[] categoricalVariableIndices, int[] continuousVariableIndices) {

        if (categoricalVariableIndices == null || continuousVariableIndices == null)
            return new ArrayList<String[]>();

        int nVars = continuousVariableIndices.length;
        int nCats = categoricalVariableIndices.length;

        Map<Double, String[]> plots = new TreeMap<Double, String[]>();
        int kj = 0;
        for (int k = 0; k < nCats; k++) {
            for (int j = 0; j < nVars; j++) {
                aggregatedTable = dataSource.getAggregatedTable(new int[]{categoricalVariableIndices[k], continuousVariableIndices[j]});
                if (aggregatedTable == null)
                    break;
                nRows = aggregatedTable.getNumRows();
                nCols = aggregatedTable.getNumCols();

                Map<String, List<Double>> data = new HashMap<String, List<Double>>();
                Map<String, List<Double>> counts = new HashMap<String, List<Double>>();
                List<Double> dataValues;
                List<Double> countValues;
                for (int i = 0; i < nRows; i++) {
                    String key = aggregatedTable.getStringValue(i, 0);
                    if (data.containsKey(key))
                        dataValues = data.get(key);
                    else
                        dataValues = new ArrayList<Double>();
                    if (counts.containsKey(key))
                        countValues = counts.get(key);
                    else
                        countValues = new ArrayList<Double>();
                    dataValues.add(aggregatedTable.getDoubleValue(i, 1));
                    countValues.add(aggregatedTable.getCount(i));
                    data.put(key, dataValues);
                    counts.put(key, countValues);
                }
                if (aggregatedTable.getNumValues(1) < 10 || data.keySet().size() > 25)
                    continue;
                String[] colNames = aggregatedTable.getColNames();
                double heteroscedasticity = computeHeteroscedasticity(data, counts);
                if (heteroscedasticity < Globals.ALPHA001) {
                    plots.put(heteroscedasticity, new String[]{colNames[0], colNames[1]});
                    kj++;
                    if (kj > maxplots)
                        break;
                }
            }
            if (kj > maxplots)
                break;
        }
        List<String[]> results = new ArrayList<String[]>();
        for (Double key : plots.keySet()) {
            results.add(plots.get(key));
            if (results.size() == maxplots)
                break;
        }
        return results;
    }

    private List<String[]> identifyDisparatePlots(int[] categoricalVariableIndices, int[] continuousVariableIndices) {

        if (categoricalVariableIndices == null || continuousVariableIndices == null)
            return new ArrayList<String[]>();

        int nVars = continuousVariableIndices.length;
        int nCats = categoricalVariableIndices.length;

        Map<Double, String[]> plots = new TreeMap<Double, String[]>();
        int kj = 0;
        for (int k = 0; k < nCats; k++) {
            for (int j = 0; j < nVars; j++) {
                aggregatedTable = dataSource.getAggregatedTable(new int[]{categoricalVariableIndices[k], continuousVariableIndices[j]});
                if (aggregatedTable == null)
                    break;
                int nRows = aggregatedTable.getNumRows();
                Map<String, List<Double>> data = new HashMap<String, List<Double>>();
                Map<String, List<Double>> counts = new HashMap<String, List<Double>>();
                List<Double> dataValues;
                List<Double> countValues;
                for (int i = 0; i < nRows; i++) {
                    String key = aggregatedTable.getStringValue(i, categoricalVariableIndices[k]);
                    if (data.containsKey(key))
                        dataValues = data.get(key);
                    else
                        dataValues = new ArrayList<Double>();
                    if (counts.containsKey(key))
                        countValues = counts.get(key);
                    else
                        countValues = new ArrayList<Double>();
                    dataValues.add(aggregatedTable.getDoubleValue(i, continuousVariableIndices[j]));
                    countValues.add(aggregatedTable.getCount(i));
                    data.put(key, dataValues);
                    counts.put(key, countValues);
                }
                if (aggregatedTable.getNumValues(1) < 10 || data.keySet().size() > 25)
                    continue;
                double disparity = computeVariability(data, counts);
                if (disparity < Globals.ALPHA001) {
                    String[] colNames = aggregatedTable.getColNames();
                    plots.put(disparity, new String[]{colNames[0], colNames[1]});
                    kj++;
                    if (kj > maxplots)
                        break;
                }
            }
            if (kj > maxplots)
                break;
        }
        List<String[]> results = new ArrayList<String[]>();
        for (Double key : plots.keySet()) {
            results.add(plots.get(key));
            if (results.size() == maxplots)
                break;
        }
        return results;
    }

    private List<String[]> identifyCorrelatedPlots(int[] continuousVariableIndices) {
        if (continuousVariableIndices == null)
            return new ArrayList<String[]>();

        int nVars = continuousVariableIndices.length;

        Map<Double, String[]> plots = new TreeMap<Double, String[]>(Collections.reverseOrder());

        double criticalValue = .95;
        int kj = 0;
        for (int j = 1; j < nVars; j++) {
            for (int k = 0; k < j; k++) {
                aggregatedTable = dataSource.getAggregatedTable(new int[]{continuousVariableIndices[j], continuousVariableIndices[k]});
                int nRows = aggregatedTable.getNumRows();
                double[][] xy = new double[nRows][2];
                double[] counts = new double[nRows];
                for (int i = 0; i < nRows; i++) {
                    xy[i][0] = aggregatedTable.getDoubleValue(i, 0);
                    xy[i][1] = aggregatedTable.getDoubleValue(i, 1);
                    counts[i] = aggregatedTable.getCount(i);
                }
                String[] colNames = aggregatedTable.getColNames();
                double r2 = Correlations.pearsonSquared(xy, counts, 0, 1);
                if (Globals.isMissing(r2))
                    continue;

                if (r2 > criticalValue * criticalValue) {
                    plots.put(r2, new String[]{colNames[0], colNames[1]});
                    kj++;
                    if (kj > maxplots)
                        break;
                }
            }
        }
        List<String[]> results = new ArrayList<String[]>();
        for (Double key : plots.keySet()) {
            results.add(plots.get(key));
            if (results.size() == maxplots)
                break;
        }
        return results;
    }

    private double searchForSpikes(double[] data, double[] counts) {
        int nRows = data.length;
        Map<Double, Double> values = new HashMap<Double, Double>();
        for (int i = 0; i < nRows; i++) {
            double key = data[i];
            if (Globals.isMissing(key))
                key = Double.NaN;
            if (values.containsKey(key)) {
                double count = values.get(key) + counts[i];
                values.put(key, count);
            } else {
                values.put(key, counts[i]);
            }
        }
        if (values.size() < 2)
            return Double.NaN;
        double maxCount = 0;
        double avgCount = 0;
        Set<Double> keySet = values.keySet();
        for (Double key : keySet) {
            double value = values.get(key);
            maxCount = Math.max(value, maxCount);
            avgCount += value;
        }
        avgCount /= values.size();
        return maxCount / (10 * avgCount);
    }

    private double searchForGaps(double[] data) {
        /* Tukey gapping */
        int n = data.length;
        double[] x = new double[n];
        System.arraycopy(data, 0, x, 0, n);
        Sorts.doubleArraySort(x);
        double maxZ = Double.NEGATIVE_INFINITY;
        double tmean = 0;
        int nn = 0;
        for (int i = 1; i < n; i++) {
            double w = (x[i] - x[i - 1]);
            if (w == 0)
                continue;
            double z = Math.sqrt(i * (n - i) * (x[i] - x[i - 1]));
            maxZ = Math.max(maxZ, z);
            nn++;
            tmean += z;
        }
        tmean /= nn;
        double gap = maxZ / tmean;
        if (Double.isInfinite(gap))
            return Double.NaN;
        else
            return gap;
    }

    private double computeHeteroscedasticity(Map<String, List<Double>> data, Map<String, List<Double>> counts) {
        /*
         * Brown, Morton B. and Forsythe, Alan B. (1974), Robust Tests for Equality of Variances. Journal of the American
         * Statistical Association, 69, 364-367.
         */
        double pvalue = 1;
        int nGroups = data.keySet().size();
        if (nGroups > 10)
            return pvalue;
        double[][] z = new double[nGroups][];
        double[][] w = new double[nGroups][];
        int k = 0;
        for (String key : data.keySet()) {
            List<Double> dataValues = data.get(key);
            int nObs = dataValues.size();
            z[k] = new double[nObs];
            List<Double> countValues = counts.get(key);
            w[k] = new double[nObs];
            for (int i = 0; i < nObs; i++) {
                z[k][i] = dataValues.get(i);
                w[k][i] = countValues.get(i);
            }
            double[] stats = Statistics.compute(z[k], w[k]);
            double median = stats[Statistics.MEDIAN];
            for (int i = 0; i < nObs; i++)
                z[k][i] = z[k][i] - median;
            k++;
        }
        double[] results = ANOVA.compute(z, w);
        pvalue = results[3];
        return pvalue;
    }

    private double computeVariability(Map<String, List<Double>> data, Map<String, List<Double>> counts) {
        /*
         * One-way ANOVA
         */
        double pvalue = 1;
        int nGroups = data.keySet().size();
        if (nGroups > 10)
            return pvalue;
        double[][] z = new double[nGroups][];
        double[][] w = new double[nGroups][];
        int k = 0;
        for (String key : data.keySet()) {
            List<Double> dataValues = data.get(key);
            int nObs = dataValues.size();
            z[k] = new double[nObs];
            List<Double> countValues = counts.get(key);
            w[k] = new double[nObs];
            for (int i = 0; i < nObs; i++) {
                z[k][i] = dataValues.get(i);
                w[k][i] = countValues.get(i);
            }
            k++;
        }
        double[] results = ANOVA.compute(z, w);
        pvalue = results[3];
        return pvalue;
    }
}
