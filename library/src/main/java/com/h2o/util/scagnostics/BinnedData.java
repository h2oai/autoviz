package com.h2o.util.scagnostics;

public class BinnedData {
	private int[] x = null;
	private int[] y = null;
	private long[] counts = null;

	private static final double RESOLUTION = 1000;

	public BinnedData(double[][] coordArray, long[] countArray) {
		this.counts = countArray;
		integerize(coordArray);
	}

	private void integerize(double[][] coordArray) {
		int n = coordArray.length;
		x = new int[n];
		y = new int[n];
		for (int i = 0; i < n; i++) {
			x[i] = (int) (RESOLUTION * coordArray[i][0]);
			y[i] = (int) (RESOLUTION * coordArray[i][1]);
		}
	}

	protected int[] getXData() {
		return x;
	}

	protected int[] getYData() {
		return y;
	}

	protected long[] getCounts() {
		return counts;
	}
}