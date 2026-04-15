package com.h2o;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Random;

public abstract class Globals {
	public static final boolean ignoreSeries = true;
	public static final double EPSILON = 1.0e-15;
	public static final double ONE_PLUS_EPSILON = 1.0 + EPSILON;
	public static final double ONE_MINUS_EPSILON = 1.0 - EPSILON;
	public static final double FUZZ = 1.0e-7;
	public static final double ONE_PLUS_FUZZ = 1.0 + FUZZ;
	public static final double ONE_MINUS_FUZZ = 1.0 - FUZZ;
	public static final double BIG = 1.0e12;
	public static final double MAXLOG = 7.09782712893383996732E2;
	public static final double ALPHA001 = .001; // critical value for statistical tests
	public static final double ALPHA01 = .01; // critical value for statistical tests
	public static final double ALPHA05 = .05; // critical value for statistical tests
	public static final String VEGA_LITE_SCHEMA =  "https://vega.github.io/schema/vega-lite/v3.json";
	public static final String COUNT_COLUMN_NAME = "members_count";
	public static int DIGITS = 2;
	public static int MAXDIGITS = 9;
	public static int MAXCOLUMNS = 50;
	public static int MAXCATEGORIES = 100;
	public static int AGGREGATED_ROWS = 500;
	public static int NUMBER_1D_BINS = 100;
	public static int NUMBER_2D_BINS = 25;
	public static int MAXDIMENSIONS = 25;
	public static int seed = 4123;
	public static Random random = new Random(seed);
	public static Locale locale = Locale.getDefault();
	public static final NumberFormat numberFormat = NumberFormat.getInstance(locale);


	public static final double MISSING_DOUBLE_VALUE = Double.NaN;
	public static final String MISSING_STRING_VALUE = "";

	public static final boolean isMissing(double x) {
		return Double.isNaN(x) || Double.isInfinite(x);
	}

	public static final boolean isMissing(String s) {
		if (s == null)
			return true;
		else
			return s.trim().length() == 0;
	}

	public static boolean isComplete(double[] x, double wt) {
		if (isMissing(wt) || wt <= 0 || x == null)
			return false;
		for (int j = 0; j < x.length; j++) {
			if (isMissing(x[j])) {
				return false;
			}
		}
		return true;
	}
}
