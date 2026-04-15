package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.LinearRegressionsResult;
import com.h2o.util.Solver;
import com.h2o.util.Sorts;

import java.util.*;

public class LinearRegressions {
	/*
	 * Simple Linear Regression
	 */
	DataSource dataSource;
	Table table;
	Table aggregatedTable;
	int digits = Globals.DIGITS;
    int nRows, nCols;
	String jsonDialect = Parameters.VEGA;

	public LinearRegressions(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	public LinearRegressionsResult compute(Parameters parameters) {
		/* get parameters */
		int yColIndex = -1;
		int xColIndex = -1;
		String mark = "point";
		if (parameters != null) {
			if (parameters.digits > 0)
				digits = parameters.digits;
			if (parameters.y_variable_name != null)
				yColIndex = dataSource.getColIndex(parameters.y_variable_name);
			if (parameters.x_variable_name != null)
				xColIndex = dataSource.getColIndex(parameters.x_variable_name);
			if (parameters.mark != null && (parameters.mark.equals("point") || parameters.mark.equals("square")))
                mark = parameters.mark;
			if (parameters.json_dialect != null)
				jsonDialect = parameters.json_dialect;
		}

		if (digits < 0 || digits > 10)
			throw new IllegalArgumentException("illegal number of digits requested");

		if (xColIndex < 0)
			throw new IllegalArgumentException(Parameters.JSON_X_VARIABLE_NAME + " not found");

		if (yColIndex < 0)
			throw new IllegalArgumentException(Parameters.JSON_Y_VARIABLE_NAME + " not found");

		aggregatedTable = dataSource.getAggregatedTable(new int[]{xColIndex, yColIndex});
		if (aggregatedTable == null)
			return null;
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();
		xColIndex = 0;
		yColIndex = 1;
		String[] colNames = aggregatedTable.getColNames();

		double[] counts = new double[nRows];
		double[] xdata = new double[nRows];
		double[] ydata = new double[nRows];
		Arrays.fill(counts, 1);
		boolean isAggregated = false;
		for (int i = 0; i < nRows; i++) {
			double count = aggregatedTable.getCount(i);
			if (count > 1)
				isAggregated = true;
			counts[i] = count;
			ydata[i] = aggregatedTable.getDoubleValue(i, yColIndex);
			xdata[i] = aggregatedTable.getDoubleValue(i, xColIndex);
		}
		if (xdata == null || ydata == null || xdata.length < 3 || ydata.length < 3 || xdata.length != ydata.length)
			return null;

		int[] indices = Sorts.indexedDoubleArraySort(xdata);

		int nX = 2;
		double[][] x = new double[nRows][nX];
		double[] y = new double[nRows];
		double[] w = new double[nRows];
		for (int i = 0; i < x.length; i++) {
			x[i][0] = 1;
			x[i][1] = xdata[indices[i]];
			y[i] = ydata[indices[i]];
			w[i] = counts[indices[i]];
		}
		double[] xmean = new double[nX];
		double[][] xx = new double[nX][nX];
		double[] xxDiag = new double[nX];
		double[] xy = new double[nX];
		double ymean = 0;
		double sumwt = 0;
		for (int i = 0; i < nRows; i++) {
			double wi = 1;
			if (w != null)
				wi = w[i];
			if (!Globals.isMissing(y[i]) && Globals.isComplete(x[i], wi)) {
				double yi = y[i];
				sumwt += wi;
				double yd = wi * (yi - ymean);
				ymean += yd / sumwt;
				for (int j = 1; j < nX; j++) {
					double xd = wi * (x[i][j] - xmean[j]);
					xmean[j] += xd / sumwt;
					xy[j] += xd * (yi - ymean);
					for (int k = 1; k <= j; k++) {
						xx[k][j] += xd * (x[i][k] - xmean[k]);
					}
				}
			}
		}
		for (int j = 0; j < nX; j++)
			xxDiag[j] = xx[j][j];
		xx[0][0] = sumwt;
		int pivot = Solver.symdet(xx);
		if (pivot >= 0)
			return null;

		for (int j = 1; j < nX; j++)
			xx[j][0] = xmean[j];

		double[] coefficients = new double[nX];
		Solver.symsol(xx, xy, coefficients);

		coefficients[0] = ymean - coefficients[1] * xmean[1];

		List<Double> xValues = new ArrayList<Double>();
		List<Double> yValues = new ArrayList<Double>();
		List<Double> predicted = new ArrayList<Double>();
		for (int i = 0; i < nRows; i++) {
			xValues.add(x[i][1]);
			yValues.add(y[i]);
			double yhat = coefficients[1] * x[i][1] + coefficients[0];
			predicted.add(yhat);
		}
		Formatter.roundDoubles(xValues, digits);
		Formatter.roundDoubles(yValues, digits);
		Formatter.roundDoubles(predicted, digits);

		String xVariableName = colNames[xColIndex];
		String yVariableName = colNames[yColIndex];
		if (jsonDialect.equals(Parameters.VEGA)) {
			LinearRegressionsResult.Vega linearRegressionsResult = new LinearRegressionsResult().new Vega();
			linearRegressionsResult.schema = Globals.VEGA_LITE_SCHEMA;
			List<Map<String, Object>> points = new ArrayList();
			for (int i = 0; i < nRows; i++) {
				Map<String, Object> point = new HashMap();
				Double xv = null;
				if (xValues != null)
					xv = xValues.get(i);
				Double yv = null;
				if (yValues != null)
					yv = yValues.get(i);
				Double pred = null;
				if (predicted != null)
					pred = predicted.get(i);
				point.put("x", Formatter.roundDouble(xv, digits));
				point.put("y", Formatter.roundDouble(yv, digits));
				point.put("z", Formatter.roundDouble(pred, digits));
				point.put("count", Math.round(counts[i]));
				points.add(point);
			}
			linearRegressionsResult.data = new HashMap();
			linearRegressionsResult.data.put("values", points);

			linearRegressionsResult.layer = new ArrayList();
			Map<String, Object> layerMap1 = new HashMap();
			layerMap1.put("mark", mark);
			Map encoding1 = new HashMap();
			Map xAttributes1 = new HashMap();
			Map xAxisAttributes1 = new HashMap();
			xAxisAttributes1.put("title", xVariableName);
			xAttributes1.put("field", "x");
			xAttributes1.put("type", "quantitative");
			xAttributes1.put("axis", xAxisAttributes1);
			encoding1.put("x", xAttributes1);
			Map yAttributes1 = new HashMap();
			Map yAxisAttributes1 = new HashMap();
			yAxisAttributes1.put("title", yVariableName);
			yAttributes1.put("field", "y");
			yAttributes1.put("type", "quantitative");
			yAttributes1.put("axis", yAxisAttributes1);
			encoding1.put("y", yAttributes1);
			if (isAggregated) {
				Map sizeAttributes = new HashMap();
				sizeAttributes.put("field", "count");
				sizeAttributes.put("type", "quantitative");
				encoding1.put("size", sizeAttributes);
			}
			layerMap1.put("encoding", encoding1);
			linearRegressionsResult.layer.add(layerMap1);

			Map layerMap2 = new HashMap();
			layerMap2.put("mark", "line");
			Map encoding2 = new HashMap();
			Map xAttributes2 = new HashMap();
			Map xAxisAttributes2 = new HashMap();
			xAxisAttributes2.put("title", xVariableName);
			xAttributes2.put("field", "x");
			xAttributes2.put("type", "quantitative");
			xAttributes2.put("axis", xAxisAttributes2);
			encoding2.put("x", xAttributes2);
			Map yAttributes2 = new HashMap();
			Map yAxisAttributes2 = new HashMap();
			yAxisAttributes2.put("title", yVariableName);
			yAttributes2.put("field", "z");
			yAttributes2.put("type", "quantitative");
			yAttributes2.put("axis", yAxisAttributes2);
			encoding2.put("y", yAttributes2);
			layerMap2.put("encoding", encoding2);
			linearRegressionsResult.layer.add(layerMap2);
			return linearRegressionsResult;
		}

		return null;
	}
}
