package com.h2o.util;

import com.h2o.Globals;

public class EDA {

	private EDA() {
	}

	public static double[][] letterValues(double[] data, double[] weights, int depth) {
		/*
		 * Tukey letter values returned after m successive splits. If depth==1, median is returned after one split.
		 * adapted from Velleman & Hoaglin, Applications, Basics, and Computing of Exploratory Data Analysis.
		 */
		double[][] letterValues = new double[2][depth];

		int weightedN = sumOfFrequencies(data, weights);
		int aggregatedN = data.length;
		if (aggregatedN < 1)
			return letterValues;
		double[] x = new double[aggregatedN];
		for (int i = 0; i < aggregatedN; i++) {
			x[i] = data[i];
			if (Double.isInfinite(x[i]))
				x[i] = Double.NaN;
		}
		int[] indices = Sorts.indexedDoubleArraySort(x);

		int k = weightedN;
		for (int i = 0; i < depth; i++) {
			int j = k / 2;
			int m1 = j;
			int m2 = k - j - 1;
			double d1 = valueAtFrequencyWeightedIndex(x, weights, indices, m1);
			double d2 = valueAtFrequencyWeightedIndex(x, weights, indices, m2);
			letterValues[0][i] = (d1 + d2) / 2.;
			m1 = weightedN - k + j;
			m2 = weightedN - j - 1;
			d1 = valueAtFrequencyWeightedIndex(x, weights, indices, m1);
			d2 = valueAtFrequencyWeightedIndex(x, weights, indices, m2);
			letterValues[1][i] = (d1 + d2) / 2.;
			k = (k + 1) / 2;
		}

		return letterValues;
	}

	private static int sumOfFrequencies(double[] data, double[] frequencies) {
		double freq = 1.0;
		double n = 0.0;
		for (int i = 0; i < data.length; i++) {
			if (frequencies != null)
				freq = frequencies[i];
			if (!Globals.isMissing(data[i]) && freq > 0)
				n += freq;
		}
		return (int) n;
	}

	private static double valueAtFrequencyWeightedIndex(double[] x, double[] frequencies, int[] indices, int index) {
		/* indices contains sort indices on x */
		double freq = 1.0;
		double n = 0.0;
		double nPrevious = 0;
		int i;
		for (i = 0; i < indices.length - 1; i++) {
			if (frequencies != null && indices[i] >= 0)
				freq = frequencies[indices[i]];
			nPrevious = n;
			if (freq > 0)
				n += freq;
			if (n > index) {
				return x[indices[i]] + ((index - nPrevious) / (freq)) * (x[indices[i + 1]] - x[indices[i]]);
			}
		}
		return x[indices[i]];
	}
}