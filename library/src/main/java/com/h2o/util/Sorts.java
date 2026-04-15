package com.h2o.util;

import java.util.Arrays;
import java.util.Comparator;

import com.h2o.Globals;

public class Sorts {

	private Sorts() {
	}

	public static void doubleArraySort(double[] x) {
		Arrays.sort(x);
	}

	public static int[] indexedDoubleArraySort(final double[] x) {
		Integer[] sortOrder = new Integer[x.length];
		for (int i = 0; i < x.length; i++)
			sortOrder[i] = Integer.valueOf(i);

		Arrays.sort(sortOrder, new Comparator<Integer>() {
			public int compare(Integer index1, Integer index2) {
				return Double.compare(x[index1], x[index2]);
			}
		});

		int[] result = new int[sortOrder.length];
		for (int i = 0; i < result.length; i++)
			result[i] = sortOrder[i].intValue();

		return result;
	}

	public static void stringArraySort(String[] s) {
		Arrays.sort(s);
	}

	public static int[] indexedStringArraySort(final String[] s) {
		Integer[] sortOrder = new Integer[s.length];
		for (int i = 0; i < sortOrder.length; i++)
			sortOrder[i] = Integer.valueOf(i);

		Arrays.sort(sortOrder, new Comparator<Integer>() {
			public int compare(Integer index1, Integer index2) {
				return s[index1].compareTo(s[index2]);
			}
		});

		int[] result = new int[sortOrder.length];
		for (int i = 0; i < result.length; i++)
			result[i] = sortOrder[i].intValue();

		return result;
	}

	public static double[] rankWithTies(double[] a) {
		/* averages ranks for tied values */

		int n = a.length;
		double[] ranks = new double[n];
		int[] index = indexedDoubleArraySort(a);

		int lind = index[0];
		double am = a[lind];
		int k1 = 0;
		int k2 = 0;
		double ak = 1.0;
		/* kms allows for missing data */
		int kms = 1;
		for (int k = 1; k < n; k++) {
			int kind = index[k];
			boolean insert = true;
			if (!Globals.isMissing(am)) {
				kms++;
				if (a[kind] == am) {
					k2 = k;
					ak += 0.5;
					if (k < n - 1)
						insert = false;
				}
				if (insert) {
					for (int l = k1; l <= k2; l++) {
						lind = index[l];
						ranks[lind] = ak;
					}
					if (k2 != n - 1 && k == n - 1)
						ranks[kind] = kms;
				}
			}
			if (insert) {
				k1 = k;
				k2 = k;
				ak = kms;
				am = a[kind];
			}
		}
		return ranks;
	}

	public static int[] rankIgnoringTies(double[] a) {
		/* arbitrarily orders tied values */

		int[] index = indexedDoubleArraySort(a);
		return index;
	}
}
