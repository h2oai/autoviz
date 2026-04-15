package com.h2o.graphics;

import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Table;
import com.h2o.results.TransformationsResult;
import com.h2o.util.Statistics;

import java.io.PrintWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Transformations {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int nRows, nCols;
    TransformationsResult result = new TransformationsResult();

    public Transformations(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public TransformationsResult compute(Parameters parameters) {
        /* get parameters */
        List<String> selectedVariables = null;
        if (parameters != null) {
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
        }

        int[] continuousVariableIndices = dataSource.chooseContinuousVariables(selectedVariables);

        Map<String, String> transforms = new HashMap<String, String>();
        if (continuousVariableIndices == null) {
            result.transforms = transforms;
            return result;
        }

        String[] colNames = dataSource.getColNames();
        int nVars = continuousVariableIndices.length;

        for (int j = 0; j < nVars; j++) {
            aggregatedTable = dataSource.getAggregatedTable(new int[]{continuousVariableIndices[j]});
            if (aggregatedTable == null)
                return result;
            int colIndex = 0;    // because we aggregated on only one column
            double[] limits = aggregatedTable.getDataLimits(colIndex);
            if (aggregatedTable.isIntegerColumn(0) && limits[1] - limits[0] < 10)
                continue;
            nRows = aggregatedTable.getNumRows();
            nCols = aggregatedTable.getNumCols();
            double n = aggregatedTable.getFrequencyWeightedNumRows();
            double[] x = new double[nRows];
            double[] counts = new double[nRows];
            String colName = colNames[continuousVariableIndices[j]];
            for (int i = 0; i < nRows; i++) {
                x[i] = aggregatedTable.getDoubleValue(i, colIndex);
                counts[i] = aggregatedTable.getCount(i);
            }
            double trySkewness = tryTransform(x, counts, "none");
            double skewnessBound = .2;
//            System.out.println("skewness "+colName+" "+skewness);
            if (Math.abs(trySkewness) > skewnessBound) {
//                System.out.println("raw "+colName+" "+skewness+" bound "+skewnessBound);
                double minSkewness = Double.POSITIVE_INFINITY;
                String bestTransform = "none";

                String transform = "log";
                if (limits[0] > 0) {
                    trySkewness = tryTransform(x, counts, transform);
                    if (Math.abs(trySkewness) < minSkewness && Math.abs(trySkewness) < skewnessBound) {
                        minSkewness = Math.abs(trySkewness);
                        bestTransform = transform;
                    }
                }
                transform = "square_root";
                if (limits[0] >= 0) {
                    trySkewness = tryTransform(x, counts, transform);
//                    System.out.println("square_root "+trySkewness);
                    if (Math.abs(trySkewness) < minSkewness && Math.abs(trySkewness) < skewnessBound) {
                        minSkewness = Math.abs(trySkewness);
                        bestTransform = transform;
                    }
                }
                transform = "inverse";
                if (limits[0] > 0) {
                    trySkewness = tryTransform(x, counts, transform);
//                    System.out.println("inverse "+trySkewness);
                    if (Math.abs(trySkewness) < minSkewness && Math.abs(trySkewness) < skewnessBound) {
                        minSkewness = Math.abs(trySkewness);
                        bestTransform = transform;
                    }
                }
                transform = "yeo_johnson_square_root";
                if (limits[0] < 0 && limits[1] > 0) {
                    trySkewness = tryTransform(x, counts, transform);
//                    System.out.println("yeo_johnson_square_root "+colName+" "+trySkewness);
                    if (Math.abs(trySkewness) < minSkewness && Math.abs(trySkewness) < skewnessBound) {
                        minSkewness = Math.abs(trySkewness);
                        bestTransform = transform;
                    }
                }
                transform = "yeo_johnson_log";
                if (limits[0] < 0 && limits[1] > 0) {
                    trySkewness = tryTransform(x, counts, transform);
//                    System.out.println("yeo_johnson_log "+colName+" "+trySkewness);
                    if (Math.abs(trySkewness) < minSkewness && Math.abs(trySkewness) < skewnessBound) {
                        minSkewness = Math.abs(trySkewness);
                        bestTransform = transform;
                    }
                }
                transform = "yeo_johnson_inverse";
                if (limits[0] < 0 && limits[1] > 0) {
                    trySkewness = tryTransform(x, counts, transform);
//                    System.out.println("yeo_johnson_inverse "+colName+" "+trySkewness);
                    if (Math.abs(trySkewness) < minSkewness && Math.abs(trySkewness) < skewnessBound) {
                        bestTransform = transform;
                    }
                }
//                System.out.println("bestTransform "+bestTransform);
                if (!bestTransform.equals("none"))
                    transforms.put(colName, bestTransform);
            }
        }

        result.transforms = transforms;
        return result;
    }

    private double tryTransform(double[] x, double[] counts, String transform) {
        double[] y = Statistics.transform(x, counts, transform);
        double[] statistics = Statistics.compute(y, counts);
        double coefficientOfVariation = statistics[Statistics.SD] / statistics[Statistics.MEAN];
        if (Math.abs(coefficientOfVariation) < .1)
            return Double.NaN;
        else
            return (Statistics.BowleySkewness(y, counts));
    }

    public void save(String name, double[] x, double[] counts) {
        PrintWriter writer;
        try {
            writer = new PrintWriter(name, "UTF-8");
        } catch (Exception e) {
            return;
        }
        double[] xSmall = new double[x.length];
        double[] xNeg = new double[x.length];
        double[] xTrans = new double[x.length];
        double[] xSmallTrans = new double[x.length];
        double[] xNegTrans = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            xSmall[i] =  x[i] / 250000.0;
            xNeg[i] = x[i] - 250000.0;
        }
        xTrans = Statistics.transform(x, null, "square_root");
        xSmallTrans = Statistics.transform(xSmall, null, "square_root");
        xNegTrans = Statistics.transform(xNeg, null, "yeo_johnson_square_root");
        writer.println("x, xSmall, xNeg, xTrans, xSmallTrans, xNegTrans, count");
        for (int i = 0; i < x.length; i++) {
            writer.println(x[i] +", " +xSmall[i] + ", " + xNeg[i]+ ", " + xTrans[i] + ", " + xSmallTrans[i] + ", "+xNegTrans[i]+", "+counts[i]);
        }

        writer.close();
    }

}
