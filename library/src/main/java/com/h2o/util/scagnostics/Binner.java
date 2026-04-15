package com.h2o.util.scagnostics;

import com.h2o.Globals;

public class Binner {
	long[] countArray;
	double[][] coordArray;

	public Binner() {
	}

	public final BinnedData compute(double[] x, double[] y, long[] counts) {
		/* x and y assumed to be normalized on [0,1] */

		int n = x.length;
		int nGrid = 50;
		long[][] binCounts = new long[nGrid][nGrid];
		double[][][] bins = new double[nGrid][nGrid][2];
		int nBins = 0;
		for (int i = 0; i < n; i++) {
			if (Globals.isMissing(x[i]) || Globals.isMissing(y[i]) || counts[i] < 1)
				continue;
			nBins++;
			int xIndex = (int) (Globals.ONE_MINUS_EPSILON * nGrid * x[i]);
			int yIndex = (int) (Globals.ONE_MINUS_EPSILON * nGrid * y[i]);
			bins[xIndex][yIndex][0] += x[i] * counts[i];
			bins[xIndex][yIndex][1] += y[i] * counts[i];
			binCounts[xIndex][yIndex] += counts[i];
		}

		return deleteEmptyBins(bins, binCounts, nBins, nGrid);
	}

	private BinnedData deleteEmptyBins(double[][][] bins, long[][] binCounts, int nBins, int nGrid) {
		countArray = new long[nBins];
		coordArray = new double[nBins][2];
		int n = 0;
		for (int j = 0; j < nGrid; j++) {
			for (int k = 0; k < nGrid; k++) {
				if (binCounts[j][k] > 0) {
					countArray[n] = binCounts[j][k];
					coordArray[n][0] = bins[j][k][0] / binCounts[j][k];
					coordArray[n][1] = bins[j][k][1] / binCounts[j][k];
					n++;
				}
			}
		}
		return new BinnedData(coordArray, countArray);
	}
}