package com.h2o.util;

import com.h2o.Globals;
import com.h2o.Parameters;

import java.util.Arrays;
import java.util.Random;

public class Statistics {
    public static final int COUNT = 0, WEIGHTEDCOUNT = 1, MIN = 2, MAX = 3, RANGE = 4, SUM = 5, MEAN = 6, MEDIAN = 7,
            SD = 8, SE = 9, VARIANCE = 10;
    public static final String SQUARED_EUCLIDEAN = "squared_euclidean";

    private Statistics() {
    }

    public static double[] compute(double[] data, double[] weights) {

        int nRows = data.length;
        double xCount = 0;
        double xWeightedCount = 0;
        double xMin = Double.POSITIVE_INFINITY;
        double xMax = Double.NEGATIVE_INFINITY;
        double xRange;
        double xSE;
        double xVariance;
        double xSum;
        double xMean;
        double xSD;
        double xMedian;

        double wt = 1.0;
        xSum = 0;
        xMean = 0;
        xVariance = 0;
        for (int i = 0; i < nRows; i++) {
            if (weights != null)
                wt = weights[i];
            if (wt > 0) {
                if (!Globals.isMissing(data[i])) {
                    double xi = data[i];
                    xCount++;
                    xWeightedCount += wt;
                    xSum += xi * wt;
                    double xd = (xi - xMean) * wt;
                    xMean += xd / xWeightedCount;
                    xVariance += (xi - xMean) * xd;
                    if (xMin > xi)
                        xMin = xi;
                    if (xMax < xi)
                        xMax = xi;
                }
            }
        }

        if (xWeightedCount <= 0.0) {
            xMin = Globals.MISSING_DOUBLE_VALUE;
            xMax = Globals.MISSING_DOUBLE_VALUE;
            xRange = Globals.MISSING_DOUBLE_VALUE;
            xSum = Globals.MISSING_DOUBLE_VALUE;
            xMean = Globals.MISSING_DOUBLE_VALUE;
            xSD = Globals.MISSING_DOUBLE_VALUE;
            xSE = Globals.MISSING_DOUBLE_VALUE;
            xVariance = Globals.MISSING_DOUBLE_VALUE;
        } else if (xWeightedCount <= 1.0) {
            xRange = xMax - xMin;
            xSD = Globals.MISSING_DOUBLE_VALUE;
            xSE = Globals.MISSING_DOUBLE_VALUE;
            xVariance = Globals.MISSING_DOUBLE_VALUE;
        } else {
            xRange = xMax - xMin;
            xVariance = xVariance / (xWeightedCount - 1.0);
            xSD = Math.sqrt(xVariance);
            xSE = xSD / Math.sqrt(xWeightedCount);
        }
        double[] d = new double[data.length];
        System.arraycopy(data, 0, d, 0, data.length);
        xMedian = EDA.letterValues(d, weights, 1)[0][0];
        return new double[]{xCount, xWeightedCount, xMin, xMax, xRange, xSum, xMean, xMedian, xSD, xSE, xVariance};
    }

    public static void standardize(double[] data, double[] weights) {
        double[] stats = compute(data, weights);
        for (int i = 0; i < data.length; i++) {
            if (weights == null || weights[i] > 0)
                data[i] = (data[i] - stats[MEAN]) / stats[SD];
            else
                data[i] = Globals.MISSING_DOUBLE_VALUE;
        }
    }

    public static void standardize(double[][] data, double[] weights) {
        int nRows = data.length;
        int nCols = data[0].length;
        for (int j = 0; j < nCols; j++) {
            double[] xx = new double[nRows];
            for (int i = 0; i < nRows; i++)
                xx[i] = data[i][j];
            Statistics.standardize(xx, weights);
            for (int i = 0; i < nRows; i++)
                data[i][j] = xx[i];
        }
    }

    public static void unitize(double[][] data) {
        int nRows = data.length;
        int nCols = data[0].length;
        for (int j = 0; j < nCols; j++) {
            double[] x = new double[nRows];
            for (int i = 0; i < nRows; i++)
                x[i] = data[i][j];
            unitize(x);
            for (int i = 0; i < nRows; i++)
                data[i][j] = x[i];
        }
    }

    public static void unitize(double[] data) {
        int n = data.length;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            if (!Globals.isMissing(data[i])) {
                min = Math.min(min, data[i]);
                max = Math.max(max, data[i]);
            }
        }
        if (min == max)
            return;
        for (int i = 0; i < n; i++) {
            data[i] = (data[i] - min) / (max - min);
        }
    }

    public static double[][] autoCorrelationFunction(double[] x, double[] weights, int nLags) {
        /* computes ACF (standard errors in acf[.][1]) */
        int n = x.length;
        double[] xStats = Statistics.compute(x, weights);
        double xMean = xStats[Statistics.MEAN];
        double xVariance = xStats[Statistics.VARIANCE];
        double xN = xStats[Statistics.COUNT];

        double[][] acf = new double[nLags][2];
        double sum = 0;
        for (int j = 1; j < nLags; j++) {
            acf[j - 1][0] = 0;
            for (int i = 0; i < n - j; i++) {
                if (!Globals.isMissing(x[i]) && !Globals.isMissing(x[i + j]))
                    acf[j - 1][0] += (x[i] - xMean) * (x[i + j] - xMean);
            }
            acf[j - 1][0] /= xVariance * xN;
            acf[j - 1][1] = Math.sqrt((1 + 2 * sum) / xN);
            sum = 0;
            for (int k = 0; k < j; k++)
                sum += acf[k][0] * acf[k][0];
        }

        return acf;
    }

    public static double[][] partialAutoCorrelationFunction(double[][] acf, int n, int nLags) {
        double[] wk = new double[nLags];
        double[][] pacf = new double[nLags][2];
        pacf[0] = acf[0];
        for (int j = 1; j < nLags; j++) {
            wk[j - 1] = pacf[j - 1][0];
            if (j > 1) {
                for (int k = 0; k < j / 2; k++) {
                    double t1 = wk[k] - wk[j - k - 2] * pacf[j - 1][0];
                    double t2 = wk[j - k - 2] - wk[k] * pacf[j - 1][0];
                    wk[k] = t1;
                    wk[j - k - 2] = t2;
                }
            }
            double sum1 = 0;
            double sum2 = 0;
            for (int i = 0; i < j; i++) {
                sum1 += acf[j - i - 1][0] * wk[i];
                sum2 += acf[i][0] * wk[i];
            }
            pacf[j][0] = (acf[j][0] - sum1) / (1.0 - sum2);
            pacf[j][1] = 1.0 / Math.sqrt(n);
        }
        return pacf;
    }

    public static double[][] crossCorrelationFunction(double[] x, double[] y, double[] weights, int nLags) {
        int nx = x.length;
        int ny = y.length;
        int nxy = Math.min(nx, ny);
        if (nLags == 0)
            nLags = nxy;
        double[] xStats = Statistics.compute(x, weights);
        double xMean = xStats[Statistics.MEAN];
        double xStd = xStats[Statistics.SD];
        double[] yStats = Statistics.compute(y, weights);
        double yMean = yStats[Statistics.MEAN];
        double yStd = yStats[Statistics.SD];

        double[][] ccf = new double[nxy][1];
        int k2 = nLags / 2;
        double denom = xStd * yStd * nxy;
        for (int j = 0; j < k2; j++) {
            int jp = k2 + j;
            int jm = k2 - j;
            int nmj = nxy - j;
            if (jp < nLags)
                ccf[jp][0] = 0;
            ccf[jm][0] = 0;
            for (int i = 0; i < nmj; i++) {
                int ipj = i + j;
                if (jp < nLags)
                    ccf[jp][0] += (x[i] - xMean) * (y[i] - yMean);
                if (jp != jm)
                    ccf[jm][0] += (y[i] - yMean) * (x[ipj] - xMean);

            }
            if (jp < nLags)
                ccf[jp][0] /= denom;
            if (jp != jm)
                ccf[jm][0] /= denom;
        }
        return ccf;
    }

    public static double[] computeBreuschGodfreyStatistic(double[] xData, double[] weights) {
        int nR = xData.length;
        double[][] x = new double[nR][3];
        x[0][0] = Double.NaN;
        x[1][0] = Double.NaN;
        for (int i = 2; i < nR; i++) {
            x[i][0] = 1;
            x[i][1] = xData[i - 1];
            x[i][2] = xData[i - 2];
        }
        double[] coefficients = computeOLSRegression(x, xData, weights);
        double rsq = computeRSQ(x, xData, weights, coefficients);
        double chisq = (nR - 2) * rsq;
        double[] bg = new double[2];
        bg[0] = rsq;
        bg[1] = 1 - Distributions.cdf(chisq, 2, 1, Distributions.CHISQUARE, false);
        return bg;
    }

    public static double[] computeOLSRegression(double[][] xData, double[] yData, double[] weights) {
        /* xData is stored row-wise */
        int nRows = xData.length;
        int nD = 0;
        for (int i = 0; i < nRows; i++) {
            if (xData[i] != null) {
                nD = xData[i].length;
                break;
            }
        }
        double[] xmean = new double[nD];
        double[][] xx = new double[nD][nD];
        double[] xxDiag = new double[nD];
        double[] xy = new double[nD];
        double ymean = 0;
        double sumwt = 0;
        for (int i = 0; i < nRows; i++) {
            double wi = 1;
            if (weights != null)
                wi = weights[i];
            if (!Double.isNaN(yData[i]) && isComplete(wi, xData[i])) {
                double y = yData[i];
                sumwt += wi;
                double yd = wi * (y - ymean);
                ymean += yd / sumwt;
                for (int j = 1; j < nD; j++) {
                    double xd = wi * (xData[i][j] - xmean[j]);
                    xmean[j] += xd / sumwt;
                    xy[j] += xd * (y - ymean);
                    for (int k = 1; k <= j; k++) {
                        xx[k][j] += xd * (xData[i][k] - xmean[k]);
                    }
                }
            }
        }
        for (int j = 0; j < nD; j++)
            xxDiag[j] = xx[j][j];
        xx[0][0] = sumwt;
        int pivot = Solver.symdet(xx);
        if (pivot >= 0)
            return null;

        for (int j = 1; j < nD; j++)
            xx[j][0] = xmean[j];

        double[] coefficients = new double[nD];
        Solver.symsol(xx, xy, coefficients);

        coefficients[0] = ymean;
        for (int j = 1; j < nD; j++)
            coefficients[0] -= xmean[j] * coefficients[j];

        return coefficients;
    }

    private static double computeRSQ(double[][] xData, double[] yData, double[] weights, double[] coefficients) {
        if (coefficients == null)
            return Double.NaN;
        int nRows = xData.length;
        int nD = 0;
        for (int i = 0; i < nRows; i++) {
            if (xData[i] != null) {
                nD = xData[i].length;
                break;
            }
        }
        double sst = 0;
        double sse = 0;
        double ymean = 0;
        double sumwt = 0;
        for (int i = 0; i < nRows; i++) {
            double wi = 1;
            if (weights != null)
                wi = weights[i];
            if (!Double.isNaN(yData[i]) && isComplete(wi, xData[i])) {
                sumwt += wi;
                double yd = wi * (yData[i] - ymean);
                ymean += yd / sumwt;
                sst += (yData[i] - ymean) * yd;
                double yhat = 0;
                for (int j = 0; j < nD; j++) {
                    yhat += coefficients[j] * xData[i][j];
                }
                double residual = yData[i] - yhat;
                if (!Double.isNaN(residual))
                    sse += wi * residual*residual;
            }
        }
        return (sst - sse) / sst;
    }

    private static boolean isComplete(double wi, double[] x) {
        if (x == null || Double.isNaN(wi) || wi <= 0)
            return false;
        for (int j = 0; j < x.length; j++) {
            if (Double.isNaN(x[j]))
                return false;
        }
        return true;
    }

    public static void imputeMissingElementsInSymmetricMatrix(double[][] x) {
        /* replace missing elements with average of all off-diagonal nonmissing elements */
        double average = 0;
        int n = 0;
        for (int i = 1; i < x.length; i++) {
            for (int j = 0; j < i; j++) {
                if (!Globals.isMissing(x[i][j])) {
                    average += x[i][j];
                    n++;
                }
            }
        }
        average /= n;
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < x[0].length; j++) {
                if (i != j && Globals.isMissing(x[i][j]))
                    x[i][j] = average;
            }
        }
    }

    public static double distance(double[] e1, double[] e2, String type) {
        double sum = 0;
        int n = 0;
        for (int j = 0; j < e1.length; j++) {
            double d1 = e1[j];
            double d2 = e2[j];
            if (!Globals.isMissing(d1) && !Globals.isMissing(d2)) {
                if (type.equals(SQUARED_EUCLIDEAN))
                    sum += (d1 - d2) * (d1 - d2);
                n++;
            }
        }
        sum *= (double) e1.length / n;
        return sum;
    }

    public static double PearsonS2Skewness(double[] data, double[] weights) {
        /*
         * Pearson's S2
         * Doane, D.P. and Seward, L.E. (2011), "Measuring Skewness: A Forgotten Statistic?" Journal of Statistics Education, 19, 1-18.
            double skewnessBound = .4 * Math.sqrt(.0379 + 9.953593 / n) : .1% approximation from Doane & Seward 5% points
         */
        if (weights == null) {
            weights = new double[data.length];
            Arrays.fill(weights, 1);
        }
        double[] stats = compute(data, weights);
        double median = stats[MEDIAN];
        double mean = stats[MEAN];
        double numerator = mean - median;
        double denominator = stats[SD];
        return numerator / denominator;
    }

    public static double BowleySkewness(double[] data, double[] weights) {
        /*
         * Bowley skewness measure
         */
        if (weights == null) {
            weights = new double[data.length];
            Arrays.fill(weights, 1);
        }
        double[][] quantiles = EDA.letterValues(data, weights, 3);
        double q1 = quantiles[0][1];
        double q2 = quantiles[0][0];
        double q3 = quantiles[1][1];
        return (q1 + q3 - 2.0 * q2) / (q3 - q1);
    }

    public static double computeGeneralizedESDTest(double[] data, double[] weights, double alpha) {
        /* Generalized Extreme Studentized Outlier Test */
        /* See https://www.itl.nist.gov/div898/handbook/eda/section3/eda35h3.htm */
        int n = data.length;
        int m = Math.min(n / 2, Math.max(n / 50, 10));   // number of tests
        double[] y = new double[n];
        System.arraycopy(data, 0, y, 0, n);
        if (weights == null) {
            weights = new double[n];
            Arrays.fill(weights, 1);
        }
        Arrays.sort(y);
        double cutoff = Double.NaN;
        for (int i = 0; i < m; i++) {
            int ni = n - i;
            double[] x = new double[ni];
            System.arraycopy(y, 0, x, 0, ni);
            double[] stats = compute(x, weights);
            double r = (x[ni - 1] - stats[MEAN]) / stats[SD];
            double pAlpha = 1.0 - alpha / (2.0 * ni);
            double t = Distributions.cdfinv(pAlpha, (double) ni - 1, 1.0, Distributions.T);
            double lambda = (ni - 1) * t / Math.sqrt((ni - 2 + t * t) * ni);
            if (r > lambda)
                cutoff = y[ni - 2];
        }
        return cutoff;
    }

    public static int[] permuteRows(double[][] data, boolean[] isCategorical) {
        int n = data.length;
        int p = data[0].length;
        double[][] d = new double[p][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < p; j++) {
                d[j][i] = data[i][j];
            }
        }
        boolean[] isCat = new boolean[n];
        double[][] pre = Correlations.compute(d, null, isCat, Parameters.JSON_COVARIANCE);
        Statistics.imputeMissingElementsInSymmetricMatrix(pre);
        double[][] eigenvectors = new double[n][n];
        double[] eigenvalues = new double[n];
        EigenSystems.symmetric(pre, eigenvectors, eigenvalues);
        double[] eigvec = new double[n];
        for (int i = 0; i < n; i++)
            eigvec[i] = eigenvectors[i][0];
        int[] indices = Sorts.rankIgnoringTies(eigvec);
        return indices;
    }

    public static int[] permuteCols(double[][] data, boolean[] isCategorical) {
        int p = data[0].length;
        double[][] pre = Correlations.compute(data, null, isCategorical, Parameters.JSON_COVARIANCE);
        Statistics.imputeMissingElementsInSymmetricMatrix(pre);
        double[][] eigenvectors = new double[p][p];
        double[] eigenvalues = new double[p];
        EigenSystems.symmetric(pre, eigenvectors, eigenvalues);
        double[] eigvec = new double[p];
        for (int i = 0; i < p; i++)
            eigvec[i] = eigenvectors[i][0];
        int[] indices = Sorts.rankIgnoringTies(eigvec);
        return indices;
    }

    public static int[] sampleElementsWithoutReplacement(int[] data, int nSamp) {
        /* uniform random sample of size nSamp */
        if (data.length <= nSamp)
            return data;
        Globals.random = new Random(Globals.seed);
        int visited = 0;
        int nr = data.length;
        int ns = nSamp;
        boolean[] isSampled = new boolean[nr];
        for (int i = 0; i < nr; i++) {
            if (Globals.random.nextDouble() < (double) ns / (nr - visited)) {
                isSampled[i] = true;
                ns--;
            }
            visited++;
        }
        int[] sample = new int[nSamp];
        int n = 0;
        for (int i = 0; i < nr; i++) {
            if (isSampled[i]) {
                sample[n] = data[i];
                n++;
            }
        }
        return sample;
    }

    public static void shuffleIntArray(int[] x) {
        for (int i = x.length - 1; i > 0; i--) {
            int index = Globals.random.nextInt(i + 1);
            int a = x[index];
            x[index] = x[i];
            x[i] = a;
        }
    }

    public static double[] transform(double[] x, double[] counts, String transform) {
        /* The first 3 transformations are the classic Tukey ladder of powers transformations.
        The Yeo-Johnson transformations have the same symmetrizing properties, but work for negative domains.
        See Yeo, I-K. and Johnson, R. (1999). A new family of power transformations to improve normality or symmetry.
        Biometrika, 87, 954-959.
        See https://ir.lib.uwo.ca/cgi/viewcontent.cgi?article=7276&context=etd to get formulas for the inverses of these
         transformations
        */

        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            if (transform.equals("log")) {
                y[i] = Math.log(x[i]);
            } else if (transform.equals("square_root")) {
                y[i] = Math.sqrt(x[i]);
            } else if (transform.equals("inverse")) {
                y[i] = 1.0 / x[i];
            } else if (transform.equals("yeo_johnson_log")) {
                if (x[i] >= 0.0)
                    y[i] = Math.log(x[i] + 1.0);
                else
                    y[i] = -(Math.pow(1.0 - x[i], 2.0) - 1.0) / 2.0;
            } else if (transform.equals("yeo_johnson_square_root")) {
                if (x[i] >= 0.0)
                    y[i] = (Math.sqrt(x[i] + 1.0) - 1.0) / .5;
                else
                    y[i] = -(Math.pow(1.0 - x[i], 1.5) - 1.0) / 1.5;
            } else if (transform.equals("yeo_johnson_inverse")) {
                if (x[i] >= 0.0)
                    y[i] = -(1.0 / (x[i] + 1.0) - 1.0);
                else
                    y[i] = -(Math.pow(1.0 - x[i], 3.0) - 1.0) / 3.0;
            } else {
                y[i] = x[i];
            }

        }
        return y;
    }
}
