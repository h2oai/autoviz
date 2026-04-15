package com.h2o.util;

import com.h2o.Globals;

import java.util.Arrays;

public class Distributions {

	private Distributions() {
	}

	public static final int UNIFORM = 1, NORMAL = 2, T = 3, F = 4, CHISQUARE = 5, GAMMA = 6, BETA = 7, EXPONENTIAL = 8,
			LOGISTIC = 9, BINOMIAL = 10, POISSON = 11;

	public static double random(double p, double q, int itype) {
		/*
		 * Random number generator. Uses an iteration counter to trap probability
		 * functions that always return missing
		 */
		int nn = 0;
		double rand = Globals.MISSING_DOUBLE_VALUE;
		do {
			double x = Globals.random.nextDouble();
			/*
			 * in the event that a given distribution always returns missing,
			 * give up rather than looping forever
			 */
			nn = nn + 1;
			if (nn > 20)
				return rand;
			rand = x;
			if (itype == UNIFORM) {
				rand = x * (q - p) + p;
				return rand;
			}
			rand = cdfinv(rand, p, q, itype);
		} while (Globals.isMissing(rand));
		return rand;
	}

	public static double cdf(double x, double p, double q, int itype, boolean density) {
		/*
		 * Cumulative distribution functions 
		 * Adapted from algorithms in Applied Statistics and CACM
		 */
		double result = Globals.MISSING_DOUBLE_VALUE;
		if (Globals.isMissing(x))
			return Globals.MISSING_DOUBLE_VALUE;

		int ityp = Math.abs(itype);
		boolean isDice = ityp == BINOMIAL || ityp == POISSON;
		boolean isRepeat;
		double xl = Globals.MISSING_DOUBLE_VALUE;
		double yl = xl;
		double xm = x;
		double xx = x;
		double delta = 0.0;
		if (density) {
			delta = Math.max(Math.abs(x) / 1.0e5, Globals.FUZZ);
			if (isDice)
				delta = 1.0;
			if (xm >= delta || !isDice)
				xm = xm - delta;
		}

		do {
			result = 0.0;
			if (itype == UNIFORM) {
				if (q <= p || x < p || x > q)
					return Globals.MISSING_DOUBLE_VALUE;
				xx = (x - p) / (q - p);
				if (density) {
					result = 1.0 / (q - p);
				} else {
					result = Math.max(Math.min(1.0, xx), 0.0);
				}
				return result;
			} else if (itype == NORMAL) {
				if (q <= 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				xx = (x - p) / q;
				if (density) {
					result = Math.exp(-xx * xx / 2.0) / (2.5066282746 * q);
				} else {
					result = gauss(xx);
				}
				return result;
			} else if (itype == T) {
				if (p <= 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				if (p > 1.0e7) {
					if (density) {
						result = Math.exp(-xx * xx / 2.0) / (2.5066282746 * q);
					} else {
						result = gauss(xm);
					}
					return result;
				}
				xx = xm * xm;
				if (Math.abs(xx) < p / 1.0e9) {
					xx = p / 1.0e9;
					double xm2 = Math.sqrt(xx);
					double xm1 = -xm2;
					double cdt1 = incompleteBeta(p / (p + xx), p / 2.0, 0.5) / 2.0;
					double cdt2 = 1.0 - cdt1;
					result = cdt1 + (cdt2 - cdt1) * (xm - xm1) / (xm2 - xm1);
				} else {
					result = incompleteBeta(p / (p + xx), p / 2.0, 0.5) / 2.0;
					if (xm > 0.0)
						result = 1.0 - result;
				}
			} else if (itype == F) {
				if (p <= 0.0 || q <= 0.0 || xm < 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				result = incompleteBeta(q / (q + p * xm), q / 2.0, p / 2.0);
			} else if (itype == CHISQUARE) {
				if (p <= 0.0 || xm < 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				result = incompleteGamma(xm / 2.0, p / 2.0);
			} else if (itype == GAMMA) {
				if (p <= 0.0 || xm < 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				result = incompleteGamma(xm, p);
			} else if (itype == BETA) {
				if (p <= 0.0 || q <= 0.0 || xm < 0.0 || xm > 1.0)
					return Globals.MISSING_DOUBLE_VALUE;
				result = incompleteBeta(xm, p, q);
			} else if (itype == EXPONENTIAL) {
				if (q <= 0.0 || p > x)
					return Globals.MISSING_DOUBLE_VALUE;
				xx = (x - p) / q;
				if (density) {
					result = Math.exp(-xx) / q;
				} else {
					result = 1.0 - Math.exp(-xx);
				}
				return result;
			} else if (itype == LOGISTIC) {
				if (q <= 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				xx = (x - p) / q;
				if (xx < -100) {
					result = 0.0;
				} else if (xx > 100) {
					result = 1.0;
				} else {
					if (density) {
						result = Math.exp(xx) / (Math.pow(1.0 + Math.exp(xx), 2) * q);
					} else {
						result = Math.exp(xx) / (1.0 + Math.exp(xx));
					}
				}
				return result;
			} else if (itype == BINOMIAL) {
				double pp = Math.floor(xm * Globals.ONE_PLUS_EPSILON);
				double qq = Math.floor(p * Globals.ONE_PLUS_EPSILON);
				if (qq < 0.0 || pp > qq || q < 0.0 || q > 1.0 || xm < 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				result = incompleteBeta(q, pp + 1.0, qq - pp);
			} else if (itype == POISSON) {
				if (xm < 0.0)
					return Globals.MISSING_DOUBLE_VALUE;
				xx = Math.floor(xm * Globals.ONE_PLUS_EPSILON) + 1.0;
				result = incompleteGamma(p, xx);
			}

			if (Globals.isMissing(result))
				return Globals.MISSING_DOUBLE_VALUE;
			if (result < 0 && itype == POISSON)
				result = 0;
			if (ityp == F || isDice)
				result = 1.0 - result;
			if (result > Globals.ONE_MINUS_EPSILON)
				result = Globals.ONE_MINUS_EPSILON;
			if (result < Globals.EPSILON)
				result = Globals.EPSILON;

			/* perturb and calculate again if doing density */
			isRepeat = false;
			if (density) {
				if (Globals.isMissing(xl)) {
					isRepeat = true;
					if (isDice && x < 1.0)
						return result;
					xl = xm;
					yl = result;
					if (isDice) {
						xm = xm + delta;
					} else {
						xm = x + delta;
						if (ityp == T) {
							if (xl < 1.0 && xm > 1.0)
								xm = (xl + 1.0) / 2.0;
							if (xl < -1.0 && xm > -1.0)
								xm = (xl - 1.0) / 2.0;
						}
					}
				} else {
					result = (result - yl) / (xm - xl);
				}
			}
		} while (isRepeat);

		return result;
	}

	public static double cdfinv(double alpha, double p, double q, int itype) {
		/*
		 * Inverse cumulative distribution functions 
		 * Adapted from algorithms in Applied Statistics and CACM
		 */
		if (Globals.isMissing(alpha) || Globals.isMissing(p) || Globals.isMissing(q))
			return Globals.MISSING_DOUBLE_VALUE;
		if (itype == UNIFORM && p >= q)
			return Globals.MISSING_DOUBLE_VALUE;
		if (itype == NORMAL && q <= 0.0)
			return Globals.MISSING_DOUBLE_VALUE;
		if (itype >= T && itype != EXPONENTIAL && itype != LOGISTIC && itype < BINOMIAL && p <= 0.0)
			return Globals.MISSING_DOUBLE_VALUE;
		if ((itype == F || itype == BETA || itype == LOGISTIC) && q <= 0.0)
			return Globals.MISSING_DOUBLE_VALUE;
		if (itype == BINOMIAL && (q < 0.0 || q > 1.0))
			return Globals.MISSING_DOUBLE_VALUE;
		if (alpha <= 0.0 || alpha >= 1.0)
			return Globals.MISSING_DOUBLE_VALUE;
		if ((itype == NORMAL || itype == T || itype == LOGISTIC) && alpha < Globals.EPSILON)
			return Globals.MISSING_DOUBLE_VALUE;
		if (itype != UNIFORM && itype != BETA && itype != BINOMIAL && alpha > Globals.ONE_MINUS_EPSILON)
			return Globals.MISSING_DOUBLE_VALUE;
		if (itype != NORMAL && itype != T && itype != LOGISTIC && alpha < Globals.EPSILON)
			return 0.0;

		double alph = alpha;
		double a = Globals.EPSILON;
		double b = Globals.BIG;
		double fa = Globals.EPSILON;
		double fb = Globals.ONE_MINUS_EPSILON;
		int n = 0;
		int ity = 0;
		double dt, u, v;
		double pp = p;
		double qq = q;
		boolean isDone = false;
		boolean doBisect = false;

		double result = Globals.MISSING_DOUBLE_VALUE;
		if (itype == UNIFORM) {
			result = alpha * (q - p) + p;
			return result;
		} else if (itype == NORMAL) {
			result = p + q * inverseGaussian(alpha);
			return result;
		} else if (itype == T) {
			pp = p / 2.0;
			qq = 1.0 / 2.0;
			alph = alpha * 2.0;
			if (alpha > 0.5)
				alph = (1.0 - alpha) * 2.0;
			b = Globals.ONE_MINUS_EPSILON;
			ity = 2;
		} else if (itype == F) {
			pp = q / 2.0;
			qq = p / 2.0;
			alph = 1.0 - alpha;
			b = Globals.ONE_MINUS_EPSILON;
			ity = 2;
		} else if (itype == CHISQUARE) {
			pp = p / 2.0;
			ity = 1;
		} else if (itype == GAMMA) {
			pp = p;
			ity = 1;
		} else if (itype == BETA) {
			pp = p;
			qq = q;
			b = Globals.ONE_MINUS_EPSILON;
			ity = 2;
		} else if (itype == EXPONENTIAL) {
			result = -Math.log(1.0 - alpha);
			result = result * q + p;
			return result;
		} else if (itype == LOGISTIC) {
			result = Math.log(alpha / (1.0 - alpha));
			result = result * q + p;
			return result;
		} else if (itype == BINOMIAL) {
			result = 0.0;
			if (q < Globals.EPSILON)
				return result;
			result = Math.floor(p * Globals.ONE_PLUS_EPSILON);
			if (q > Globals.ONE_MINUS_EPSILON)
				return result;
			pp = p;
			qq = q;
			a = 0;
			b = pp;
			ity = 4;
		} else if (itype == POISSON) {
			pp = p;
			a = 0;
			b = Globals.BIG;
			ity = 5;
		}

		// first step

		do {
			double c = a;
			double fc = fa;
			double d = b - a;
			double e = d;
			do {
				if (Math.abs(fc) < Math.abs(fb)) {
					a = b;
					b = c;
					c = a;
					fa = fb;
					fb = fc;
					fc = fa;
				}

				// compare for convergence

				double x = 0.5 * (c - b);
				n++;
				if (n > 1000)
					return Globals.MISSING_DOUBLE_VALUE;
				double db = Math.max(1.0, Math.abs(b));

				if (Math.abs((c - b) / db) <= Globals.FUZZ || Math.abs(fb) < Globals.EPSILON) {
					isDone = true;
					break;
				}

				double r, s;
				if (Math.abs(e) > Globals.EPSILON && Math.abs(fa) > Math.abs(fb)) {
					if (a == c) { // linear interpolation
						s = fb / fa;
						u = (c - b) * s;
						v = 1.0 - s;
					} else { // quadratic interpolation
						v = fa / fc;
						r = fb / fc;
						s = fb / fa;
						u = s * ((c - b) * v * (v - r) - (b - a) * (r - 1.0));
						v = (v - 1.0) * (r - 1.0) * (s - 1.0);
					}

					// adjust signs

					if (u > 0.0)
						v = -v;
					u = Math.abs(u);

					// compare if interpolation acceptable

					if (u + u > 3.0 * x * v - Math.abs(Globals.EPSILON * v) || u >= Math.abs(0.5 * e * v)) {
						doBisect = true;
					} else {
						e = d;
						d = u / v;
						doBisect = false;
					}
				}

				// bisection

				if (doBisect) {
					d = x;
					e = d;
				}

				// complete step

				a = b;
				fa = fb;
				dt = d;
				if (Math.abs(dt) <= Globals.EPSILON)
					dt = x < 0.0 ? -Globals.EPSILON : Globals.EPSILON;
				b = b + dt;
				if (ity == 1)
					fb = incompleteGamma(b, pp) - alph;
				if (ity == 2)
					fb = incompleteBeta(b, pp, qq) - alph;
				if (ity == 3)
					fb = cdf(b, pp, qq, itype, false) - alph;
				if (ity == 4)
					fb = 1.0 - incompleteBeta(qq, b + 1.0, pp - b) - alph;
				if (ity == 5)
					fb = 1.0 - incompleteGamma(pp, b) - alph;

				if (isDone)
					break;

			} while (fb * fc <= 0.0);

			if (isDone)
				break;

		} while (true);

		// isDone

		result = b;
		if (itype == T) {
			if (b == 0.0)
				return Globals.MISSING_DOUBLE_VALUE;
			result = Math.sqrt(p * (1.0 - b) / b);
		}
		if (itype == T && alpha < 0.5)
			result = -result;
		if (itype == F) {
			if (b == 0.0 || p == 0.0)
				return Globals.MISSING_DOUBLE_VALUE;
			result = q * (1.0 - b) / (b * p);
		}
		if (itype == CHISQUARE)
			result = 2.0 * b;
		if (itype == BINOMIAL)
			result = Math.floor((1.0 + b) * (1.0 - Globals.FUZZ));
		if (itype == POISSON)
			result = Math.floor(b * (1.0 - Globals.FUZZ));
		if (result < Globals.BIG) {
			return result;
		} else {
			return Globals.MISSING_DOUBLE_VALUE;
		}
	}

	private static double gauss(double x) {
		/*
		 * Normal cumulative distribution function (lower tail). 
		 * From Collected Algorithms of the ACM, Number 209.
		 */
		double result;
		double w, y, z = 0.0;
		if (x != 0.0) {
			z = Globals.ONE_MINUS_EPSILON;
			y = Math.abs(x) / 2.0;
			if (y < 1.0) { // central approximation (0<abs(z)<2)
				w = y * y;
				z = ((((((((.000124818987 * w - .001075204047) * w + .005198775019) * w - .019198292004) * w
						+ .059054035642) * w - .151968751364) * w + .319152932694) * w - .5319230073) * w
						+ .797884560593) * y * 2.0;
			} else if (y < 2.0) { // tail approximation (2<abs(z)<4)
				y = y - 2.0;
				z = (((((((((((((-.000045255659 * y + .00015252929) * y - .000019538132) * y - .000676904986) * y
						+ .001390604284) * y - .00079462082) * y - .002034254874) * y + .006549791214) * y
						- .010557625006) * y + .011630447319) * y - .009279453341) * y + .005353579108) * y
						- .002141268741) * y + .000535310849) * y + .999936657524;
			} else if (y < 4.0) { // extreme tail approximation (4<abs(z)<8) */
				y = y * 2.0;
				w = -.560159336 - .139082759 * y - .21143111 * y * y;
				z = 1.0 - 2.0 * Math.pow(10.0, w);
			}
		}
		if (x < 0.0) {
			result = (1.0 - z) / 2.0;
		} else {
			result = (1.0 + z) / 2.0;
		}
		if (result < 0.0)
			result = 0.0;
		if (result > 1.0)
			result = 1.0;
		return result;
	}

	private static double incompleteBeta(double x, double p1, double q1) {
		/*
		 * Incomplete beta integral (lower tail) adapted from 
		 * Majumder and Bhattacharjee, AS63, Applied Statistics
		 */
		double p = Math.max(p1, 0.001);
		double q = Math.max(q1, 0.001);
		double result = Globals.MISSING_DOUBLE_VALUE;
		if (Globals.isMissing(x))
			return result;
		if (p > 1.0e8 || q > 1.0e8)
			return result;
		result = 0.0;
		if (x <= 0.0 || q <= 0.0)
			return result;
		result = 1.0;
		if (x >= 1.0 || p <= 0.0)
			return result;

		double e = 1.0e-8;
		double beta = logGamma(p) + logGamma(q) - logGamma(p + q);
		boolean done = false;
		boolean reverse = false;
		boolean upper = p < (p + q) * x;

		double xx, cx, pp, qq, pq, term, ai, rx;
		do {
			if (upper) { // upper tail
				xx = 1.0 - x;
				cx = x;
				pp = q;
				qq = p;
				reverse = true;
			} else { // lower tail
				xx = x;
				cx = 1.0 - x;
				pp = p;
				qq = q;
				reverse = false;
			}

			term = 1.0; // setup
			ai = 1.0;
			result = 1.0;
			pq = p + q;
			int ns = (int) (qq + cx * pq);
			rx = xx / cx;
			double temp = qq - ai;
			if (ns == 0)
				rx = xx;

			do { // accumulate terms
				term *= temp * rx / (pp + ai);
				temp = Math.abs(term);
				if (temp < Globals.BIG) {
					result = result + term;
					if (temp <= e * result || ns < -100000) {
						done = true;
						break;
					}
					ai += 1.0;
					ns--;
					if (ns < 0) {
						temp = pq;
						pq += 1.0;
					} else {
						temp = qq - ai;
						if (ns == 0)
							rx = xx;
					}
				} else {
					upper = !reverse;
					break;
				}
			} while (true);
			if (done)
				break;
		} while (true);

		result = 1.0 - result * Math.exp(pp * Math.log(xx) + (qq - 1.0) * Math.log(cx) - beta) / pp;
		if (!reverse)
			result = 1.0 - result;
		return result;
	}

	private static double incompleteGamma(double x, double a) throws ArithmeticException {

		if (x <= 0 || a <= 0)
			return 0.0;

		if (x > 1.0 && x > a)
			return 1.0 - incompleteGammaComplement(x, a);

		/* Compute x**a * exp(-x) / gamma(a) */
		double ax = a * Math.log(x) - x - logGamma(a);
		if (ax < -Globals.MAXLOG)
			return 0;

		ax = Math.exp(ax);

		/* power series */
		double r = a;
		double c = 1.0;
		double sum = 1.0;

		do {
			r += 1.0;
			c *= x / r;
			sum += c;
		} while (c / sum > Globals.EPSILON);

		return sum * ax / a;

	}

	private static double incompleteGammaComplement(double x, double a) {
		double big = 4.503599627370496e15;
		double biginv = 2.22044604925031308085e-16;

		if (x <= 0 || a <= 0)
			return 1.0;

		if (x < 1.0 || x < a)
			return 1.0 - incompleteGamma(x, a);

		double ax = a * Math.log(x) - x - logGamma(a);
		if (ax < -Globals.MAXLOG)
			return 0.0;

		ax = Math.exp(ax);

		/* continued fraction */
		double y = 1.0 - a;
		double z = x + y + 1.0;
		double c = 0.0;
		double pkm2 = 1.0;
		double qkm2 = x;
		double pkm1 = x + 1.0;
		double qkm1 = z * x;
		double ans = pkm1 / qkm1;
		double t = 1.0;

		do {
			c += 1.0;
			y += 1.0;
			z += 2.0;
			double yc = y * c;
			double pk = pkm1 * z - pkm2 * yc;
			double qk = qkm1 * z - qkm2 * yc;
			if (qk == 0)
				t = 1.0;
			else {
				double r = pk / qk;
				t = Math.abs((ans - r) / r);
				ans = r;
			}

			pkm2 = pkm1;
			pkm1 = pk;
			qkm2 = qkm1;
			qkm1 = qk;
			if (Math.abs(pk) > big) {
				pkm2 *= biginv;
				pkm1 *= biginv;
				qkm2 *= biginv;
				qkm1 *= biginv;
			}
		} while (t > Globals.EPSILON);

		return ans * ax;
	}

	private static double inverseGaussian(double p) {
		/*
		 * Inverse normal distribution from Odeh and Evans Algorithm as70, Applied Statistics, 1974.
		 */
		double pp, x, y;
		if (p <= Globals.EPSILON || p >= Globals.ONE_MINUS_EPSILON)
			return Globals.MISSING_DOUBLE_VALUE;
		if (p == 0.5)
			return 0.;
		pp = p;
		if (p > 0.5)
			pp = 1.0 - p;
		y = Math.sqrt(Math.log(1.0 / (pp * pp)));
		x = y + ((((-y * .45364221e-4 - .02042312) * y - .34224209) * y - 1.0) * y - .32223243)
				/ ((((y * .00385607 + .10353775) * y + .53110346) * y + .58858157) * y + .09934846);

		if (p < 0.5)
			x = -x;
		return x;
	}

	private static double logGamma(double x) {
		double[] cof = { 76.18009172947146, -86.50532032941677, 24.01409824083091, -1.231739572450155,
				0.1208650973866179e-2, -0.5395239384953e-5 };
		double y = x;
		double tmp = x + 5.5;
		tmp -= (x + 0.5) * Math.log(tmp);
		double sum = 1.000000000190015;
		for (int j = 0; j < 6; j++)
			sum += cof[j] / ++y;
		return -tmp + Math.log(2.5066282746310005 * sum / x);
	}

	public static boolean[] isSignificantBenjaminiHochberg(double[] pValues) {
		/*
		 * Benjamini, Yoav; Hochberg, Yosef (1995). 
		 * Controlling the false discovery rate: a practical and powerful approach to multiple testing. 
		 * Journal of the Royal Statistical Society, Series B (Methodological) 57 (1): 289-300.
		 */
		int p = pValues.length;
		int[] indices = Sorts.indexedDoubleArraySort(pValues);
		boolean[] isSignificant = new boolean[p];
		for (int j = 0; j < p; j++) {
			double bh = .05 * (p - j) / p; // Benjamini-Hochberg p value
			if (pValues[indices[j]] < bh)
				isSignificant[indices[j]] = true;
		}
		return isSignificant;
	}

	public static double outlierUpperBound(double[] y, double[] weights, double alpha) {
		/*
		 * Upper tail gaps between values measured against exponential distribution. 
		 * Burridge, P. and Taylor, A.M.R. (2006).
		 * Additive outlier detection via extreme-value theory. 
		 * Journal of Time Series Analysis, 27, 685-701.
		 * Improvements due to K.T. Schwarz (2008). 
		 * Wind Dispersion of Carbon Dioxide Leaking from Underground Sequestration, 
		 * and Outlier Detection in Eddy Covariance Data using Extreme Value Theory.
		 * Dissertation, Physics, UC Berkeley.
		 */
		if (y == null)
			return Double.NaN;
		int n = y.length;
		double[] x = new double[n];
		double[] gaps = new double[n];
		System.arraycopy(y, 0, x, 0, n); // copy y so as not to change it when called
		Arrays.sort(x);
		n = 0;
		for (int i = 0; i < x.length; i++) {
			if (!Double.isNaN(x[i]))
				n++;
		}
		for (int i = 1; i < n; i++)
			gaps[i] = x[i] - x[i - 1];

		int n4 = Math.min(50, n / 4);
		int start = (int) Math.max(n / 2, 1);
		double[] ghat = new double[n];
		for (int i = start; i < n; i++) {
			int nn = 0;
			for (int j = 0; j < n4; j++) {
				ghat[i] += (j + 1) * gaps[i - j];
				if (gaps[i - j] > 0)
					nn++;
			}
			if (nn > 0)
				ghat[i] /= nn;
		}
		double minGap = .01; // minimum gap prevents masking
		double logAlpha = Math.log(1.0 / alpha);
		for (int i = start; i < n; i++) {
			if (gaps[i] > logAlpha * ghat[i] && gaps[i] > minGap)
				return x[i - 1];
		}
		return Double.NaN;
	}

	public static double[] orderStatistics(int distribution, int n, double p, double q) {
		double[] orders = new double[n];
		for (int i = 1; i < n - 1; i++)
			orders[i] = (i - 0.3175) / (n + 0.365);
		orders[n - 1] = Math.pow(0.5, 1.0 / n);
		orders[0] = 1 - orders[n - 1];
		for (int i = 0; i < n; i++)
			orders[i] = cdfinv(orders[i], p, q, distribution);
		return orders;
	}
}
