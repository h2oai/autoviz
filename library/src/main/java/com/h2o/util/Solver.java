package com.h2o.util;

import com.h2o.Globals;

public class Solver {

	private Solver() {
	}

	public static int symdet(double[][] a) {
		/*
		 * LDL' Cholesky decomposition of symmetric matrix. Upper half of matrix is input. 
		 * This remains unaltered. 
		 * Lower half of matrix is output. 
		 * Algorithm adapted from Wilkinson and Reinsch Algol routine SYMDET. 
		 * Use symsol() to solve systems of linear equations.
		 */
		int n = a.length;
		for (int i = 0; i < n; i++) {
			for (int j = 0; j <= i; j++) {
				double x = a[j][i];
				if (i == j) {
					for (int k = j - 1; k >= 0; k--) {
						double y = a[i][k];
						double z = y * a[k][k];
						a[i][k] = z;
						x -= y * z;
					}
					if (x < Globals.EPSILON)
						return i;
					a[i][i] = 1.0 / x;
				} else {
					for (int k = j - 1; k >= 0; k--)
						x -= a[i][k] * a[j][k];
					a[i][j] = x;
				}
			}
		}
		return -1;
	}

	public static void symsol(double[][] a, double[] b, double[] x) {
		/*
		 * Solution to linear system Ax = b using decomposed matrix a. 
		 * This algorithm adapted from Wilkinson and Reinsch Algol routine SYMSOL. 
		 * Use symdet() to decompose matrix a. 
		 * High accuracy: no square roots on diagonal
		 */
		int n = a.length;
		for (int i = 0; i < n; i++) {
			double y = b[i];
			for (int k = i - 1; k >= 0; k--)
				y -= a[i][k] * x[k];
			x[i] = y;
		}
		for (int i = n - 1; i >= 0; i--) {
			double y = x[i] * a[i][i];
			for (int k = i + 1; k < n; k++)
				y -= a[k][i] * x[k];
			x[i] = y;
		}
	}
}
