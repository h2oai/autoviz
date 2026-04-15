package com.h2o.util;

import com.h2o.Globals;
import com.h2o.Parameters;

public class Correlations {

	public static double[][] compute(double[][] data, double[] weights, boolean[] isCategorical, String type) {
		if (type == null)
			return null;

		if (type.equals(Parameters.JSON_PRE)) {
			return proportionalReductionInError(data, weights, isCategorical);
		}

		double[][] x = data;
		if (type.equals(Parameters.JSON_SPEARMAN))
			x = rankCols(data);

		double wt = 1.0;
		int n = data.length;
		int p = data[0].length;
		double[] wcounts = new double[p];
		double[] means = new double[p];
		double[][] r = new double[p][p];

		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0) {
				for (int j = 0; j < p; j++) {
					if (!Globals.isMissing(x[i][j])) {
						wcounts[j] += wt;
						double xj = wt * (x[i][j] - means[j]);
						means[j] += xj / wcounts[j];
						for (int k = 0; k <= j; k++) {
							if (!Globals.isMissing(x[i][k])) {
								double xk = x[i][k] - means[k];
								r[j][k] += xj * xk * wt;
								r[k][j] = r[j][k];
							}
						}
					}
				}
			}
		}
		if (type.equals(Parameters.JSON_COVARIANCE)) {
			return r;
		}
		for (int j = 1; j < p; j++) {
			for (int k = 0; k < j; k++) {
				r[j][k] = normalize(r[j][k], wcounts[j], r[j][j], r[k][k]);
				r[k][j] = r[j][k];
			}
		}
		for (int j = 0; j < p; j++)
			r[j][j] = normalize(r[j][j], wcounts[j], r[j][j], r[j][j]);

		return r;
	}

	public static final double normalize(double x, double sumwt, double s1, double s2) {
		if (s1 <= 0 || s2 <= 0)
			return Globals.MISSING_DOUBLE_VALUE;
		else
			return x / Math.sqrt(s1 * s2);
	}

	private static double[][] rankCols(double[][] data) {
		int n = data.length;
		int p = data[0].length;
		double[][] x = new double[n][p];
		for (int j = 0; j < p; j++) {
			double[] xr = new double[n];
			for (int i = 0; i < n; i++)
				xr[i] = data[i][j];
			xr = Sorts.rankWithTies(xr);
			for (int i = 0; i < n; i++)
				x[i][j] = xr[i];
		}
		return x;
	}

	private static double[][] proportionalReductionInError(double[][] data, double[] weights, boolean[] isCategorical) {
		int p = data[0].length;
		double[][] xx = new double[p][p];
		for (int j = 0; j < p; j++) {
			xx[j][j] = 1;
			for (int k = 0; k < j; k++) {
				if (isCategorical[j] && isCategorical[k])
					xx[j][k] = cramerVSquared(data, weights, j, k);
				else if (isCategorical[j])
					xx[j][k] = intraclassCorrelationSquared(data, weights, j, k);
				else if (isCategorical[k])
					xx[j][k] = intraclassCorrelationSquared(data, weights, k, j);
				else
					xx[j][k] = pearsonSquared(data, weights, j, k);

				xx[k][j] = xx[j][k];
			}
		}
		return xx;
	}

	public static double frobenius(double[] x, double[] y, double[] weights) {
		if (x.length != y.length)
			return Double.NaN;
		double f = 0;
		double x2 = 0;
		double y2 = 0;
		double xy = 0;
		for (int i = 0; i < x.length; i++) {
			x2 += x[i] * x[i];
			y2 += y[i] * y[i];
			xy += x[i] * y[i];
		}
		x2 = Math.sqrt(x2);
		y2 = Math.sqrt(y2);
		f = xy / (x2 * y2);
		return f;
	}

	public static double pearsonSquared(double[] x, double[] y, double[] weights) {
		int n = x.length;
		double wt = 1.0;
		double wcount = 0;
		double prod = 0;
		double[] means = new double[2];
		double[] sds = new double[2];
		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(x[i]) && !Globals.isMissing(y[i])) {
				wcount += wt;
				means[0] += wt * x[i];
				means[1] += wt * y[i];
			}
		}
		means[0] /= wcount;
		means[1] /= wcount;
		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(x[i]) && !Globals.isMissing(y[i])) {
				prod += wt * (x[i] - means[0]) * (y[i] - means[1]);
				sds[0] += wt * (x[i] - means[0]) * (x[i] - means[0]);
				sds[1] += wt * (y[i] - means[1]) * (y[i] - means[1]);
			}
		}
		if (sds[0] == 0 || sds[1] == 0)
			return Double.NaN;
		else
			return prod * prod / (sds[0] * sds[1]);
	}

	public static double pearsonSquared(double[][] data, double[] weights, int j, int k) {
		int n = data.length;
		double wt = 1.0;
		double wcount = 0;
		double prod = 0;
		double[] means = new double[2];
		double[] sds = new double[2];
		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(data[i][j]) && !Globals.isMissing(data[i][k])) {
				wcount += wt;
				means[0] += wt * data[i][j];
				means[1] += wt * data[i][k];
			}
		}
		means[0] /= wcount;
		means[1] /= wcount;
		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(data[i][j]) && !Globals.isMissing(data[i][k])) {
				prod += wt * (data[i][j] - means[0]) * (data[i][k] - means[1]);
				sds[0] += wt * (data[i][j] - means[0]) * (data[i][j] - means[0]);
				sds[1] += wt * (data[i][k] - means[1]) * (data[i][k] - means[1]);
			}
		}
		if (sds[0] == 0 || sds[1] == 0)
			return Double.NaN;
		else
			return prod * prod / (sds[0] * sds[1]);
	}

	private static double intraclassCorrelationSquared(double[][] data, double[] weights, int j, int k) {
		/* data[.][j] is categorical and data[.][k] is continuous */
		int n = data.length;
		double wt = 1.0;
		int maxCat = 0;
		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(data[i][j]) && !Globals.isMissing(data[i][k]))
				maxCat = (int) Math.max(maxCat, data[i][j]);
		}
		maxCat++;

		double wcount = 0;
		double sst = 0;
		double ssw = 0;
		double[] counts = new double[maxCat];
		double[] means = new double[maxCat];
		double grandMean = 0;

		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(data[i][j]) && !Globals.isMissing(data[i][k])) {
				int cat = (int) data[i][j];
				if (cat < 0)
					continue;
				means[cat] += wt * data[i][k];
				counts[cat] += wt;
				wcount += wt;
				grandMean += wt * data[i][k];
			}
		}
		grandMean /= wcount;
		for (int i = 0; i < maxCat; i++)
			means[i] /= counts[i];

		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(data[i][j]) && !Globals.isMissing(data[i][k])) {
				int cat = (int) data[i][j];
				if (cat < 0)
					continue;
				ssw += wt * (data[i][k] - means[cat]) * (data[i][k] - means[cat]);
				sst += wt * (data[i][k] - grandMean) * (data[i][k] - grandMean);
			}
		}
		double g = maxCat;
		double msb = (sst - ssw) / (g - 1);
		double msw = ssw / (wcount - g);
		double icc = (msb - msw) / (msb + (g - 1) * msw);
		return icc * icc;
	}

	private static double cramerVSquared(double[][] data, double[] weights, int j, int k) {
		/* data[.][j] is categorical and data[.][k] is categorical */
		int n = data.length;
		double wt = 1.0;
		int nj = 0;
		int nk = 0;
		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(data[i][j]) && !Globals.isMissing(data[i][k])) {
				nj = (int) Math.max(nj, data[i][j]);
				nk = (int) Math.max(nk, data[i][k]);
			}
		}
		nj++;
		nk++;

		double total = 0;
		double[][] crosstab = new double[nj][nk];
		double[] sumj = new double[nj];
		double[] sumk = new double[nk];

		for (int i = 0; i < n; i++) {
			if (weights != null)
				wt = weights[i];
			if (wt > 0 && !Globals.isMissing(data[i][j]) && !Globals.isMissing(data[i][k])) {
				int catj = (int) data[i][j];
				if (catj < 0)
					continue;
				int catk = (int) data[i][k];
				if (catk < 0)
					continue;
				crosstab[catj][catk] += wt;
				sumj[catj] += wt;
				sumk[catk] += wt;
				total += wt;
			}
		}

		double chisq = 0;
		for (int jj = 0; jj < nj; jj++) {
			for (int kk = 0; kk < nk; kk++) {
				double obs = crosstab[jj][kk];
				double exp = sumj[jj] * sumk[kk] / total;
				chisq += (obs - exp) * (obs - exp) / exp;
			}
		}
		double vsq = chisq / total;
		return vsq / Math.min(nj, nk);
	}
}
