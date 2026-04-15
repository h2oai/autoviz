package com.h2o.util;

import com.h2o.Globals;

import java.util.ArrayList;
import java.util.List;

public class Cluster {
    static double totalCount = 0;

    public static int[] compute(double[][] data, double[] weights) {
        int nRows = data.length;
        int nVars = data[0].length;
        if (nVars < 1)
            return null;

        int maxClusters = 25;

        int maxIterations = 10;
        double[] point = new double[nVars];

        double[][] center = new double[maxClusters][nVars];
        double[][] count = new double[maxClusters][nVars];
        double[][] mean = new double[maxClusters][nVars];
        double[][] min = new double[maxClusters][nVars];
        double[][] max = new double[maxClusters][nVars];
        double[] ssb = new double[maxClusters];
        double[] ssw = new double[maxClusters];
        double[] ch = new double[maxClusters];

        int[][] cIndices = new int[maxClusters][nRows];

        double maxVariance = Double.NEGATIVE_INFINITY;
        double minVariance = Double.POSITIVE_INFINITY;
        for (int j = 0; j < nVars; j++) {
            double[] dat = new double[nRows];
            for (int i = 0; i < nRows; i++)
                dat[i] = data[i][j];
            double[] stats = Statistics.compute(dat, weights);
            maxVariance = Math.max(stats[Statistics.VARIANCE], maxVariance);
            minVariance = Math.min(stats[Statistics.VARIANCE], minVariance);
        }
        if (maxVariance/minVariance > 25)
            Statistics.unitize(data);

        for (int k = 0; k < maxClusters; k++) {
            /* find best assignments for current number of clusters */
            for (int iter = 0; iter < maxIterations; iter++) {
                boolean reassigned = false;
                for (int m = 0; m <= k; m++) {
                    for (int j = 0; j < nVars; j++) {
                        if (iter == 0 || center[m][j] != mean[m][j]) {
                            reassign(k, data, weights, center, cIndices[k], count, mean, min, max, ssb, ssw, point);
                            reassigned = true;
                            break;
                        }
                    }
                    if (reassigned)
                        break;
                }
                if (!reassigned || k == 0 || count[k][0] == 0)
                    break;
            }

            /* compute between sum-of-squares */
            double[] centroid = new double[nVars];
            for (int m = 0; m <= k; m++) {
                for (int j = 0; j < nVars; j++) {
                    centroid[j] += count[m][j] * mean[m][j] / totalCount;
                }
            }
            for (int j = 0; j < nVars; j++) {
                for (int m = 0; m <= k; m++) {
                    double between = mean[m][j] - centroid[j];
                    ssb[k] += count[m][j] * between * between;
                }
            }

            if (k > 0)
                ch[k] = (ssb[k] / ssw[k]) * (totalCount - k - 1) / k;

            /* now split cluster to increment number of clusters */

            if (k < maxClusters - 1) {
                int kn = k + 1;
                double dmax = 0;
                int jm = 0;
                int km = 0;
                double cutpoint = 0;
                for (int m = 0; m <= k; m++) {
                    for (int j = 0; j < nVars; j++) {
                        double dm = max[m][j] - min[m][j];
                        if (dm > dmax) {
                            cutpoint = mean[m][j];
                            dmax = dm;
                            jm = j;
                            km = m;
                        }
                    }
                }
                for (int i = 0; i < nRows; i++) {
                    if (cIndices[k][i] == km && data[i][jm] > cutpoint) {
                        for (int j = 0; j < nVars; j++) {
                            count[km][j]--;
                            count[kn][j]++;
                            mean[km][j] -= (data[i][j] - mean[km][j]) / count[km][j];
                            mean[kn][j] += (data[i][j] - mean[kn][j]) / count[kn][j];
                        }
                        cIndices[k][i] = kn;
                    }
                }
            }
        }

        /* find max Calinski-Harabasz statistic */
        double maxch = 0;
        int maxk = 0;

        for (int k = 0; k < maxClusters; k++)
            if (ch[k] > maxch) {
                maxch = ch[k];
                maxk = k;
            }

            if (maxk > 0)
        return cIndices[maxk - 1];
        else
            return null;
    }

    private static void reassign(int nClusters, double[][] data, double[] weights, double[][] center, int[] cIndices,
                                 double[][] count, double[][] mean, double[][] min, double[][] max, double[] ssb, double[] ssw, double[] point) {

        /* initialize cluster statistics */

        int nRows = data.length;
        int nVars = data[0].length;
        List[] dists = new ArrayList[nClusters + 1];

        for (int k = 0; k <= nClusters; k++) {
            dists[k] = new ArrayList<Double>();
            for (int j = 0; j < nVars; j++) {
                center[k][j] = mean[k][j];
                mean[k][j] = 0;
                count[k][j] = 0;
                min[k][j] = Double.POSITIVE_INFINITY;
                max[k][j] = Double.NEGATIVE_INFINITY;
            }
        }

        /* assign each point to closest cluster and update statistics */

        totalCount = 0;
        ssw[nClusters] = 0;
        for (int i = 0; i < nRows; i++) {
            /* find closest cluster */
            double dmin = Double.POSITIVE_INFINITY;
            int kmin = -1;
            double weight = 1;
            if (weights != null)
                weight = weights[i];
            if (weight > 0)
                totalCount += weight;
            double dd;
            for (int k = 0; k <= nClusters; k++) {
                System.arraycopy(data[i], 0, point, 0, nVars);
                dd = Statistics.distance(point, center[k], Statistics.SQUARED_EUCLIDEAN);
                if (dd < dmin) {
                    dmin = dd;
                    kmin = k;
                }
            }
            if (weight <= 0 || kmin < 0) {
                cIndices[i] = 0;
                kmin = 0;
            } else {
                cIndices[i] = kmin;
                dists[kmin].add(Double.valueOf(dmin));
            }

            /* update cluster statistics */

            for (int j = 0; j < nVars; j++) {
                if (!Globals.isMissing(data[i][j])) {
                    count[kmin][j] += weight;
                    double xn = count[kmin][j];
                    double xi = data[i][j];
                    double xd = (xi - mean[kmin][j]) * weight;
                    mean[kmin][j] += xd / xn;
                    ssw[nClusters] += xd * (xi - mean[kmin][j]);
                    if (min[kmin][j] > xi)
                        min[kmin][j] = xi;
                    if (max[kmin][j] < xi)
                        max[kmin][j] = xi;
                }
            }
        }
    }
}
