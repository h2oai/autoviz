package com.h2o.util;

import com.h2o.Globals;

public class EigenSystems {

	private EigenSystems() {
	}

	public static void symmetric(double[][] a, double[][] eigenvectors, double[] eigenvalues) {
		/*
		 * eigenvalues and eigenvectors for dense system (A-lambda*I)X = 0
		 * returns eigenvectors in COLUMNS
		 * adapted from Eispack
		 */
		double[] e = new double[eigenvalues.length];
		tred2(a, eigenvectors, eigenvalues, e);
		imtql2(eigenvectors, eigenvalues, e);
	}

	private static void tred2(double[][] a, double[][] z, double[] d, double[] e) {
		/*
		 * Tridiagonalization of symmetric matrix. This generateMethod is a
		 * translation of the Algol procedure tred2(), Wilkinson and Reinsch,
		 * Handbook for Auto. Comp., Vol II-Linear Algebra, (1971).
		 * adapted from Eispack
		 */

		int n = d.length;
		for (int i = 0; i < n; i++) {
			for (int j = 0; j <= i; j++)
				z[i][j] = a[i][j];
		}
		if (n > 1) {
			for (int i = n - 1; i > 0; i--) {
				int im1 = i - 1;
				double h = 0.0;
				double scale = 0.0;
				if (im1 > 0) {
					for (int k = 0; k <= im1; k++)
						scale += Math.abs(z[i][k]);
				}
				if (scale == 0.0)
					e[i] = z[i][im1];
				else {
					for (int k = 0; k <= im1; k++) {
						z[i][k] /= scale;
						h += z[i][k] * z[i][k];
					}
					double f = z[i][im1];
					double g = f < 0.0 ? Math.sqrt(h) : -Math.sqrt(h);
					e[i] = scale * g;
					h -= f * g;
					z[i][im1] = f - g;
					f = 0.0;
					for (int j = 0; j <= im1; j++) {
						z[j][i] = z[i][j] / (scale * h);
						g = 0.0;
						for (int k = 0; k <= j; k++)
							g += z[j][k] * z[i][k];
						int jp1 = j + 1;
						if (im1 >= jp1) {
							for (int k = jp1; k <= im1; k++)
								g += z[k][j] * z[i][k];
						}
						e[j] = g / h;
						f += e[j] * z[i][j];
					}
					double hh = f / (h + h);
					for (int j = 0; j <= im1; j++) {
						f = z[i][j];
						g = e[j] - hh * f;
						e[j] = g;
						for (int k = 0; k <= j; k++)
							z[j][k] = z[j][k] - f * e[k] - g * z[i][k];
					}
					for (int k = 0; k <= im1; k++)
						z[i][k] *= scale;
				}
				d[i] = h;
			}
		}
		d[0] = 0.0;
		e[0] = 0.0;
		for (int i = 0; i < n; i++) {
			int im1 = i - 1;
			if (d[i] != 0.0) {
				for (int j = 0; j <= im1; j++) {
					double g = 0.0;
					for (int k = 0; k <= im1; k++)
						g += z[i][k] * z[k][j];
					for (int k = 0; k <= im1; k++)
						z[k][j] -= g * z[k][i];
				}
			}
			d[i] = z[i][i];
			z[i][i] = 1.0;
			if (im1 >= 0) {
				for (int j = 0; j <= im1; j++) {
					z[i][j] = 0.0;
					z[j][i] = 0.0;
				}
			}
		}
	}

	private static int imtql2(double[][] z, double[] d, double[] e) {
		/*
		 * Implicit QL iterations on tridiagonalized matrix. This method
		 * is a translation of the Algol procedure imtql2(), Wilkinson and
		 * Reinsch, Handbook for Auto. Comp., Vol II-Linear Algebra, (1971).
		 * adapted from Eispack
		 */
		double EPSILON = 1.0e-15;
		int n = d.length;
		if (n == 1)
			return 0;
		for (int i = 1; i < n; i++)
			e[i - 1] = e[i];
		e[n - 1] = 0.0;
		int mm = 0;

		for (int l = 0; l < n; l++) {
			int lp1 = l + 1;
			int j = 0;
			for (;;) {
				for (int m = l; m < n; m++) {
					mm = m;
					if (m == n - 1)
						break;
					if (Math.abs(e[m]) <= EPSILON * (Math.abs(d[m]) + Math.abs(d[m + 1])))
						break;
				}
				int m = mm;
				double p = d[l];
				if (m == l)
					break;
				if (j == 30)
					return l;
				j++;
				double g = (d[lp1] - p) / (2.0 * e[l]);
				double r = Math.sqrt(g * g + 1.0);
				g = d[m] - p + e[l] / (g + (g < 0.0 ? -r : r));
				double s = 1.0;
				double c = 1.0;
				p = 0.0;
				int mml = m - l;
				for (int ii = 1; ii <= mml; ii++) {
					int i = m - ii;
					int ip1 = i + 1;
					double f = s * e[i];
					double b = c * e[i];
					if (Math.abs(f) >= Math.abs(g)) {
						c = g / f;
						r = Math.sqrt(c * c + 1.0);
						e[ip1] = f * r;
						s = 1.0 / r;
						c *= s;
					} else {
						s = f / g;
						r = Math.sqrt(s * s + 1.0);
						e[ip1] = g * r;
						c = 1.0 / r;
						s *= c;
					}
					g = d[ip1] - p;
					r = (d[i] - g) * s + 2.0 * c * b;
					p = s * r;
					d[ip1] = g + p;
					g = c * r - b;
					for (int k = 0; k < n; k++) {
						f = z[k][ip1];
						z[k][ip1] = s * z[k][i] + c * f;
						z[k][i] = c * z[k][i] - s * f;
					}
				}
				d[l] -= p;
				e[l] = g;
				e[m] = 0.0;
			}
		}
		eigsort(d, z);
		return 0;
	}

	private static final void eigsort(double[] a, double[][] u) {
		/* sort eigenvalues and associated eigenvectors */
		int l;
		int n = a.length;
		for (l = 1; l <= n; l = 3 * l + 1)
			;
		while (l > 2) {
			l = l / 3;
			int k = n - l;
			for (int j = 0; j < k; j++) {
				int i = j;
				while (i >= 0) {
					int ip1 = i + l;
					if (a[i] < a[ip1] || Globals.isMissing(a[i])) {
						double p = a[i];
						a[i] = a[ip1];
						a[ip1] = p;
						if (u != null) {
							for (int ii = 0; ii < n; ii++) {
								p = u[ii][i];
								u[ii][i] = u[ii][ip1];
								u[ii][ip1] = p;
							}
						}
						i = i - l;
					} else
						break;
				}
			}
		}
	}
}
