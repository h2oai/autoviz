package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.ScatterplotsResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Scatterplots {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String jsonDialect = Parameters.VEGA;

    public Scatterplots(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public ScatterplotsResult compute(Parameters parameters) {

        /* get parameters */
        int xColIndex = -1;
        int yColIndex = -1;
        String mark = "point";

        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.x_variable_name != null)
                xColIndex = dataSource.getColIndex(parameters.x_variable_name);
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
            if (parameters.y_variable_name != null)
                yColIndex = dataSource.getColIndex(parameters.y_variable_name);
            if (parameters.mark != null && (parameters.mark.equals("point") || parameters.mark.equals("square")))
                mark = parameters.mark;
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

        if (aggregatedTable.isCategorical[xColIndex])
            throw new IllegalArgumentException(Parameters.JSON_X_VARIABLE_NAME + " is categorical. Should be a bar chart");
        if (aggregatedTable.isCategorical[yColIndex])
            throw new IllegalArgumentException(Parameters.JSON_Y_VARIABLE_NAME + " is categorical. Should be a bar chart.");

        String[] colNames = aggregatedTable.getColNames();

        boolean isAggregated = false;
        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            double count = aggregatedTable.getCount(i);
            if (count > 1)
                isAggregated = true;
            counts[i] = count;
        }

        List<Object> xValues = new ArrayList<Object>();
        List<Object> yValues = new ArrayList<Object>();
        for (int i = 0; i < nRows; i++) {
            if (aggregatedTable.isCategorical[xColIndex]) {
                String s = aggregatedTable.getStringValue(i, xColIndex);
                xValues.add(s);
            } else {
                Double x = aggregatedTable.getDoubleValue(i, xColIndex);
                x = Formatter.roundDouble(x, digits);
                xValues.add(x);
            }
            if (aggregatedTable.isCategorical[yColIndex]) {
                String s = aggregatedTable.getStringValue(i, yColIndex);
                yValues.add(s);
            } else {
                double y = aggregatedTable.getDoubleValue(i, yColIndex);
                if (!Globals.isMissing(y)) {
                    String s = Formatter.formatDoubleToString(y, digits);
                    y = Double.parseDouble(s);
                }
                yValues.add(y);
            }
        }

        String xVariableName = colNames[xColIndex];
        String yVariableName = colNames[yColIndex];
        if (jsonDialect.equals(Parameters.VEGA)) {
            ScatterplotsResult.Vega scatterplotsResult = new ScatterplotsResult().new Vega();
            scatterplotsResult.schema = Globals.VEGA_LITE_SCHEMA;
            List<Map<String, Object>> points = new ArrayList();
            for (int i = 0; i < nRows; i++) {
                Map<String, Object> point = new HashMap();
                Double xv = null;
                if (xValues != null)
                    xv = (Double) xValues.get(i);
                Double yv = null;
                if (yValues != null)
                    yv = (Double) yValues.get(i);
                point.put("x", Formatter.roundDouble(xv, digits));
                point.put("y", Formatter.roundDouble(yv, digits));
                point.put("count", Math.round(counts[i]));
                points.add(point);
            }
            scatterplotsResult.data = new HashMap();
            scatterplotsResult.data.put("values", points);
            scatterplotsResult.mark = mark;
            scatterplotsResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", xVariableName);
            xAttributes.put("field", "x");
            xAttributes.put("type", "quantitative");
            xAttributes.put("axis", xAxisAttributes);
            scatterplotsResult.encoding.put("x", xAttributes);
            Map yAttributes = new HashMap();
            Map yAxisAttributes = new HashMap();
            yAxisAttributes.put("title", yVariableName);
            yAttributes.put("field", "y");
            yAttributes.put("type", "quantitative");
            yAttributes.put("axis", yAxisAttributes);
            scatterplotsResult.encoding.put("y", yAttributes);
            if (isAggregated) {
                Map sizeAttributes = new HashMap();
                sizeAttributes.put("field", "count");
                sizeAttributes.put("type", "quantitative");
                scatterplotsResult.encoding.put("size", sizeAttributes);
            }
            return scatterplotsResult;
        }
        return null;
    }
}